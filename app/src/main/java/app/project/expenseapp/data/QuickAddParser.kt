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

package app.project.expenseapp.data

import app.project.expenseapp.util.Money

/** What a quick-add line like "50 chai cash" means. */
data class QuickEntry(
    val amountPaise: Long,
    val type: String,
    val method: String,
    /** Known category, or "" when none was recognised (the entry then waits in Pending). */
    val category: String,
    val note: String,
)

/**
 * Reads one short line typed in the widget / quick-settings tile:
 *   "200 petrol"          -> ₹200, Fuel, cash
 *   "50 chai cash"        -> ₹50, Food & Dining, cash
 *   "₹1,250 groceries upi"-> ₹1,250, Groceries, UPI
 *   "1.5k electricity card" -> ₹1,500, Bills & Utilities, card
 *   "received 500 pocket money" -> income ₹500, Pocket money
 * Cash is assumed unless a method is named. Pure, so it is unit-tested.
 */
object QuickAddParser {

    private val amountRegex = Regex("""(?i)(?:₹|rs\.?|inr)?\s*(\d[\d,]*(?:\.\d{1,2})?)\s*(k)?\b""")

    private val methodWords = mapOf(
        "cash" to PayMethod.CASH,
        "upi" to PayMethod.UPI, "gpay" to PayMethod.UPI, "phonepe" to PayMethod.UPI, "paytm" to PayMethod.UPI, "bhim" to PayMethod.UPI,
        "card" to PayMethod.CARD, "credit" to PayMethod.CARD, "debit" to PayMethod.CARD,
        "bank" to PayMethod.BANK, "neft" to PayMethod.BANK, "imps" to PayMethod.BANK, "transfer" to PayMethod.BANK,
    )

    private val incomeWords = setOf("received", "receive", "got", "income", "earned")
    private val fillerWords = setOf("for", "on", "of", "rs", "rupees", "paid", "spent", "via", "by", "in", "at")

    fun parse(text: String): QuickEntry? {
        val match = amountRegex.find(text) ?: return null
        val number = match.groupValues[1].replace(",", "")
        val base = Money.parseToPaise(number) ?: return null
        val amount = if (match.groupValues[2].isNotEmpty()) base * 1000 else base
        if (amount <= 0) return null

        // A space, not nothing: "received 500 pocket money" must not become "receivedpocket money".
        val rest = text.replaceRange(match.range, " ").replace("₹", " ")
        val words = rest.split(Regex("""\s+""")).map { it.trim(',', '.', '-') }.filter { it.isNotEmpty() }

        var method = PayMethod.CASH
        var income = false
        val leftover = mutableListOf<String>()
        words.forEach { w ->
            val lower = w.lowercase()
            when {
                lower in methodWords -> method = methodWords.getValue(lower)
                lower in incomeWords -> income = true
                lower in fillerWords -> Unit
                else -> leftover += w
            }
        }

        // Longest known phrase wins: "pocket money" before "money", "wifi bill" before "bill".
        var category = ""
        loop@ for (size in leftover.size downTo 1) {
            for (start in 0..leftover.size - size) {
                Categories.find(leftover.subList(start, start + size).joinToString(" "))?.let {
                    category = it
                    break@loop
                }
            }
        }

        val type = if (income || category in Categories.INCOME) TxnType.CREDIT else TxnType.DEBIT
        if (type == TxnType.DEBIT && category in Categories.INCOME) category = ""
        if (type == TxnType.CREDIT && category.isNotEmpty() && category !in Categories.INCOME) category = ""
        val note = leftover.joinToString(" ").takeUnless { it.equals(category, ignoreCase = true) } ?: ""
        return QuickEntry(amount, type, method, category, note)
    }
}
