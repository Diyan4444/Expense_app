/*
 * Copyright 2026 Diyan Shah
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.project.expenseapp.sms

import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TxnType
import java.math.BigDecimal
import java.math.RoundingMode

/** What could be read from one bank / UPI / card SMS. Tags are never guessed: the user fills them in. */
data class ParsedSms(
    val amountPaise: Long,
    val type: String,
    val method: String,
    val accountLast4: String?,
    val reference: String?,
    val counterparty: String?,
)

/**
 * Pure Kotlin (no Android classes) so it can be unit-tested on the laptop.
 * Bank formats differ: add new patterns here, with a test in SmsParserTest.
 */
object SmsParser {

    private val IGNORE = setOf(RegexOption.IGNORE_CASE)

    /** Personal numbers can't be trusted: anyone can text "Rs 500 debited". Banks use letter sender IDs. */
    private val phoneNumberSender = Regex("""^\+?[0-9 ]{6,}$""")

    /** Messages that mention money but are not a completed transaction. */
    private val notATransaction = Regex(
        """\botp\b|one[\s-]time password|verification code|has requested|requested money|collect request|""" +
            """payment request|\bfailed\b|\bdeclined\b|unsuccessful|not processed|will be debited|to be debited|""" +
            """will be credited|is due|due on|due date|min(imum)? (amt|amount) due|pre-?approved|eligible for""",
        IGNORE,
    )

    private val debitWords = Regex(
        """\b(debited|debit of|spent|paid|sent|withdrawn|withdrawal|purchase|deducted|dr\.?)(?=\W|$)""",
        IGNORE,
    )
    private val creditWords = Regex(
        """\b(credited|credit of|received|deposited|refund|refunded|reversed|cr\.?)(?=\W|$)""",
        IGNORE,
    )

    private const val NUMBER = """([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    private val currencyAmount = Regex("""(?:\brs\.?|\binr|₹)\s*$NUMBER""", IGNORE)

    /** SBI-style "debited by 20.0" with no currency word. */
    private val bareAmount = Regex("""\b(?:debited|credited)\s+(?:by|with|for)\s+$NUMBER""", IGNORE)

    private val accountNumber = Regex(
        """\b(?:a/?c|acct|account|card)\s*(?:no\.?|number)?\s*(?:ending\s*(?:with|in)?)?\s*[x*#.\s]*([0-9]{3,6})\b""",
        IGNORE,
    )
    private val referenceNumber = Regex(
        """\b(?:ref(?:erence)?|rrn|txn|transaction|upi)\s*(?:no|num|number|id)?\.?\s*[:#-]?\s*([0-9]{6,})""",
        IGNORE,
    )

    /** "UPI/P2A/512345678901/NAME" style. */
    private val upiSlashReference = Regex("""\bupi/[a-z0-9]+/([0-9]{6,})""", IGNORE)

    /** name@handle, but not an email address such as care@bank.com. */
    private val upiId = Regex("""\b([a-z0-9._-]{2,}@[a-z][a-z0-9]+)\b(?!\.[a-z])""", IGNORE)

    private const val NAME = """([A-Za-z0-9&._' ]{2,40}?)"""
    private const val END =
        """(?=\s+(?:on|ref\w*|rrn|via|upi|avl|not|from|to|dated|thru|using|for)\b|\s*[.,;:()\[\]/-]|$)"""
    private val toOrAt = Regex("""\b(?:trf to|to|at|towards)\s+(?:vpa\s+)?$NAME$END""", IGNORE)
    private val fromOrBy = Regex("""\b(?:from|by)\s+(?:vpa\s+)?$NAME$END""", IGNORE)

    private val notAName = setOf("upi", "imps", "neft", "rtgs", "you", "your", "self", "mobile", "net banking")

    fun parse(sender: String, body: String): ParsedSms? {
        if (phoneNumberSender.matches(sender.trim())) return null
        val text = body.replace(Regex("""\s+"""), " ").trim()
        if (text.isEmpty() || notATransaction.containsMatchIn(text)) return null

        val debitAt = debitWords.find(text)?.range?.first
        val creditAt = creditWords.find(text)?.range?.first
        val type = when {
            debitAt == null && creditAt == null -> return null
            creditAt == null -> TxnType.DEBIT
            debitAt == null -> TxnType.CREDIT
            // "debited from your A/c ... credited to X": the earlier word decides.
            debitAt <= creditAt -> TxnType.DEBIT
            else -> TxnType.CREDIT
        }

        val amountPaise = findAmount(text) ?: return null
        val lower = text.lowercase()
        val method = when {
            "upi" in lower || "vpa" in lower || upiId.containsMatchIn(text) -> PayMethod.UPI
            "card" in lower -> PayMethod.CARD
            else -> PayMethod.BANK
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            method = method,
            accountLast4 = accountNumber.find(text)?.groupValues?.get(1)?.takeLast(4),
            reference = (upiSlashReference.find(text) ?: referenceNumber.find(text))?.groupValues?.get(1),
            counterparty = findCounterparty(text, type, lower),
        )
    }

    private fun findAmount(text: String): Long? {
        // Skip balances and limits: "Avl Bal Rs 1,000" is not the transaction amount.
        val candidate = currencyAmount.findAll(text).firstOrNull { match ->
            val before = text.substring(maxOf(0, match.range.first - 20), match.range.first).lowercase()
            "bal" !in before && "limit" !in before
        } ?: bareAmount.find(text)
        return candidate?.groupValues?.get(1)?.let(::toPaise)
    }

    private fun toPaise(number: String): Long? {
        val value = number.replace(",", "").toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0 || value >= BigDecimal("100000000")) return null
        return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()
    }

    private fun findCounterparty(text: String, type: String, lower: String): String? {
        if ("atm" in lower && type == TxnType.DEBIT) return "ATM cash withdrawal"
        val pattern = if (type == TxnType.DEBIT) toOrAt else fromOrBy
        val named = pattern.findAll(text)
            .map { it.groupValues[1].trim() }
            .firstOrNull { candidate ->
                val c = candidate.lowercase()
                c.isNotEmpty() && c !in notAName && !c.startsWith("your ") &&
                    "a/c" !in c && "account" !in c && !c.startsWith("rs") && !c.startsWith("inr") &&
                    c.any { it.isLetter() }
            }
        return named ?: upiId.find(text)?.groupValues?.get(1)
    }
}
