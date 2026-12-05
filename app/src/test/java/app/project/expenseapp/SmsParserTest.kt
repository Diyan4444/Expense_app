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

package app.project.expenseapp

import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.sms.SmsParser
import app.project.expenseapp.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Run with: right-click this file in Android Studio > Run 'SmsParserTest'.
 * The sample messages are written in the style of common Indian bank SMS; add a case whenever a real
 * SMS is missed or read wrongly.
 */
class SmsParserTest {

    @Test
    fun hdfcUpiDebit() {
        val p = SmsParser.parse(
            "VM-HDFCBK",
            "Sent Rs.20.00\nFrom HDFC Bank A/C x1234\nTo RAJU TEA STALL\nOn 05/12/26\nRef 512345678901\n" +
                "Not You?\nCall 18002586161/SMS BLOCK UPI to 7308080808",
        )
        assertNotNull(p)
        assertEquals(2000L, p!!.amountPaise)
        assertEquals(TxnType.DEBIT, p.type)
        assertEquals(PayMethod.UPI, p.method)
        assertEquals("1234", p.accountLast4)
        assertEquals("512345678901", p.reference)
        assertEquals("RAJU TEA STALL", p.counterparty)
    }

    @Test
    fun sbiDebitWithoutCurrencyWord() {
        val p = SmsParser.parse(
            "JD-SBIUPI-S",
            "Dear UPI user A/C X1234 debited by 20.0 on date 05Dec26 trf to RAJU Refno 512345678901. " +
                "If not u? call 1800111109. -SBI",
        )!!
        assertEquals(2000L, p.amountPaise)
        assertEquals(TxnType.DEBIT, p.type)
        assertEquals("RAJU", p.counterparty)
        assertEquals("512345678901", p.reference)
    }

    @Test
    fun debitThenCreditWordsIsADebit() {
        val p = SmsParser.parse(
            "AX-ICICIT",
            "ICICI Bank Acct XX567 debited for Rs 1,250.50 on 05-Dec-26; AMAZON PAY credited. UPI:512345678902.",
        )!!
        assertEquals(125050L, p.amountPaise)
        assertEquals(TxnType.DEBIT, p.type)
        assertEquals("512345678902", p.reference)
    }

    @Test
    fun cardSpendSkipsAvailableLimit() {
        val p = SmsParser.parse(
            "AD-AXISBK",
            "INR 499.00 spent on Axis Bank Card no. XX4321 at NETFLIX on 05-12-26. Avl Lmt: INR 45,000.00.",
        )!!
        assertEquals(49900L, p.amountPaise)
        assertEquals(PayMethod.CARD, p.method)
        assertEquals("4321", p.accountLast4)
        assertEquals("NETFLIX", p.counterparty)
    }

    @Test
    fun salaryCreditSkipsBalance() {
        val p = SmsParser.parse(
            "VK-KOTAKB",
            "Rs 15000.00 credited to your A/c XX9988 on 01-12-26 by NEFT from ACME PVT LTD. Avl bal Rs 1,02,345.67",
        )!!
        assertEquals(1_500_000L, p.amountPaise)
        assertEquals(TxnType.CREDIT, p.type)
        assertEquals("ACME PVT LTD", p.counterparty)
    }

    @Test
    fun upiCreditFromPerson() {
        val p = SmsParser.parse(
            "BZ-SBIINB",
            "Your A/c XX1234 is credited with Rs 500.00 on 05-12-26 by UPI from RAMESH (UPI Ref 512345678903)",
        )!!
        assertEquals(TxnType.CREDIT, p.type)
        assertEquals(PayMethod.UPI, p.method)
        assertEquals("RAMESH", p.counterparty)
    }

    @Test
    fun atmWithdrawalIsLabelled() {
        val p = SmsParser.parse("VM-HDFCBK", "Rs.2000 withdrawn at ATM from A/c XX1234 on 05-12-26. Avl bal Rs 5,000")!!
        assertEquals(200_000L, p.amountPaise)
        assertEquals("ATM cash withdrawal", p.counterparty)
    }

    @Test
    fun vpaIsUsedWhenNoName() {
        val p = SmsParser.parse(
            "VM-HDFCBK",
            "Rs 20 debited from A/c XX1234 to VPA raju123@okaxis on 05-12-26. UPI Ref 512345678904",
        )!!
        assertEquals("raju123@okaxis", p.counterparty)
    }

    @Test
    fun upiSlashReference() {
        val p = SmsParser.parse(
            "VM-HDFCBK",
            "Info: UPI/P2A/512345678905/RAJU TEA debited Rs 20.00 from A/c XX1234. Write to care@hdfcbank.net",
        )!!
        assertEquals("512345678905", p.reference)
    }

    @Test
    fun notTransactionsAreIgnored() {
        assertNull(SmsParser.parse("VM-HDFCBK", "Your OTP for transaction of Rs 500 at AMAZON is 123456. Do not share."))
        assertNull(SmsParser.parse("VM-PAYTMB", "RAMESH has requested Rs 200 from you on Paytm. Pay now."))
        assertNull(SmsParser.parse("VM-ICICIB", "Payment of Rs 3,500 is due on 10-12-26 for your credit card XX1111."))
        assertNull(SmsParser.parse("VM-AIRTEL", "Your bill of Rs 299 has been generated. Pay by 10 Dec."))
    }

    @Test
    fun personalNumbersAreNeverTrusted() {
        assertNull(SmsParser.parse("+919876543210", "Rs 5000 debited from your A/c. Call this number"))
    }

    @Test
    fun moneyFormatting() {
        assertEquals("₹20", Money.format(2000))
        assertEquals("₹1,02,345.67", Money.format(10_234_567))
        assertEquals(125050L, Money.parseToPaise("1,250.50"))
        assertNull(Money.parseToPaise("0"))
        assertNull(Money.parseToPaise("12.345"))
        assertEquals("1250.5", Money.toPlainRupees(125050))
    }
}
