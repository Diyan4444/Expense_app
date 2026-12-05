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

import app.project.expenseapp.data.BudgetEntity
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.Matching
import app.project.expenseapp.data.MonthlyReport
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.QuickAddParser
import app.project.expenseapp.data.Spread
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.ui.pageButtons
import app.project.expenseapp.ui.pageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Yearly spreading, quick add, merchant memory, the monthly report and paging. */
class NewFeaturesTest {

    private fun at(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
        clear(); set(year, month, day, 12, 0)
    }.timeInMillis

    private fun monthStart(year: Int, month: Int) = Calendar.getInstance().apply { clear(); set(year, month, 1) }.timeInMillis

    private fun expense(paise: Long, at: Long, category: String = "Groceries", payer: String = "mom") =
        TransactionEntity(userId = payer, amountPaise = paise, type = TxnType.DEBIT, method = "CASH", timestamp = at, category = category)

    // ---------- Yearly spread ----------

    @Test
    fun yearlyInsuranceCountsOneTwelfthEveryMonthOfItsYear() {
        val premium = expense(120_000_000, at(2026, Calendar.JULY, 15), "Insurance").copy(spread = Spread.YEARLY) // ₹12,00,000
        val list = listOf(premium, expense(50_000, at(2026, Calendar.JANUARY, 3)))

        val jan = Spread.forMonth(list, monthStart(2026, Calendar.JANUARY))
        assertEquals(10_000_000L + 50_000L, Totals.spent(jan)) // ₹1,00,000 + ₹500
        assertEquals(10_000_000L, Totals.byCategory(jan)["Insurance"])

        val july = Spread.forMonth(list, monthStart(2026, Calendar.JULY))
        assertEquals(10_000_000L, Totals.spent(july)) // not the full ₹12 lakh in July

        assertTrue(Spread.forMonth(list, monthStart(2027, Calendar.JANUARY)).isEmpty())
        assertTrue(Spread.forMonth(list, monthStart(2025, Calendar.DECEMBER)).isEmpty())
    }

    @Test
    fun yearlySharesAddUpToTheFullAmount() {
        val total = 1_000_001L
        assertEquals(total, (0..11).sumOf { Spread.share(total, it) })
    }

    // ---------- Quick add ----------

    @Test
    fun quickAddReadsAmountCategoryAndMethod() {
        val petrol = QuickAddParser.parse("200 petrol")!!
        assertEquals(20_000L, petrol.amountPaise)
        assertEquals("Fuel", petrol.category)
        assertEquals(PayMethod.CASH, petrol.method)
        assertEquals(TxnType.DEBIT, petrol.type)

        val chai = QuickAddParser.parse("50 chai cash")!!
        assertEquals(5_000L, chai.amountPaise)
        assertEquals("Food & Dining", chai.category)
        assertEquals("chai", chai.note)

        val groceries = QuickAddParser.parse("₹1,250.50 groceries upi")!!
        assertEquals(125_050L, groceries.amountPaise)
        assertEquals("Groceries", groceries.category)
        assertEquals(PayMethod.UPI, groceries.method)

        assertEquals(150_000L, QuickAddParser.parse("1.5k electricity card")!!.amountPaise)
    }

    @Test
    fun quickAddIncomeAndUnknownWords() {
        val pocket = QuickAddParser.parse("received 500 pocket money")!!
        assertEquals(TxnType.CREDIT, pocket.type)
        assertEquals("Pocket money", pocket.category)

        val unknown = QuickAddParser.parse("300 birthday cake")!!
        assertEquals("", unknown.category) // waits in Pending for a category
        assertEquals("birthday cake", unknown.note)

        assertNull(QuickAddParser.parse("petrol"))
        assertNull(QuickAddParser.parse("0 petrol"))
    }

    // ---------- Merchant memory ----------

    @Test
    fun remembersOnlyFixedPurposeMerchantsSeenTwice() {
        assertEquals("Bills & Utilities", Matching.rememberedCategory(listOf("Bills & Utilities", "Bills & Utilities")))
        assertEquals("Entertainment", Matching.rememberedCategory(listOf("Entertainment", "Entertainment")))
        assertNull(Matching.rememberedCategory(listOf("Entertainment")))                      // only once
        assertNull(Matching.rememberedCategory(listOf("Entertainment", "Bills & Utilities"))) // changed
        assertNull(Matching.rememberedCategory(listOf("Food & Dining", "Food & Dining")))     // Swiggy-type shops
    }

    // ---------- Monthly report ----------

    @Test
    fun reportRanksMembersAndCategories() {
        val nov = monthStart(2026, Calendar.NOVEMBER)
        val list = listOf(
            expense(300_000, at(2026, Calendar.NOVEMBER, 2), "Groceries", payer = "mom"),
            expense(100_000, at(2026, Calendar.NOVEMBER, 2), "Fuel", payer = "dad"),
            expense(250_000, at(2026, Calendar.NOVEMBER, 20), "Groceries", payer = "dad"),
            expense(400_000, at(2026, Calendar.OCTOBER, 9), "Fuel", payer = "dad"),
        )
        val netflix = CommitmentEntity(
            userId = "fam", title = "Netflix", category = "Entertainment", amountPaise = 64_900, method = "CARD",
            frequency = Frequency.MONTHLY, nextDue = 0, subscription = true,
        )
        val r = MonthlyReport.build(list, nov, listOf(BudgetEntity(userId = "fam", category = "", limitPaise = 500_000)), listOf(netflix))
        assertEquals(650_000L, r.spent)
        assertEquals(400_000L, r.previousSpent)
        assertEquals(62, r.changePercent)
        assertEquals("dad", r.byMember.first().first)
        assertEquals("Groceries" to 550_000L, r.byCategory.first())
        assertEquals(300_000L, r.biggest!!.amountPaise)
        assertEquals(400_000L, r.busiestDay!!.second)
        assertEquals(3, r.payments)
        assertEquals(64_900L, r.subscriptionsPerMonth)
        assertEquals(1, r.budgets.size)
    }

    @Test
    fun reportIsAboutLastMonth() {
        val dec5 = at(2026, Calendar.DECEMBER, 5)
        assertEquals(monthStart(2026, Calendar.NOVEMBER), MonthlyReport.lastFinishedMonthStart(dec5))
        assertEquals(monthStart(2025, Calendar.DECEMBER), MonthlyReport.lastFinishedMonthStart(at(2026, Calendar.JANUARY, 1)))
    }

    // ---------- Paging ----------

    @Test
    fun twentyPerPage() {
        val items = (1..45).toList()
        val (first, pages) = pageOf(items, 1)
        assertEquals(20, first.size)
        assertEquals(3, pages)
        assertEquals(listOf(41, 42, 43, 44, 45), pageOf(items, 3).first)
        assertEquals(listOf(41, 42, 43, 44, 45), pageOf(items, 9).first) // past the end -> last page
        assertEquals(1, pageOf(emptyList<Int>(), 1).second)
    }

    @Test
    fun pageButtonsCollapseLongRuns() {
        assertEquals(listOf(1, 2, 3), pageButtons(2, 3))
        assertEquals(listOf(1, 0, 5, 6, 7, 0, 12), pageButtons(6, 12))
        assertEquals(listOf(1, 2, 0, 12), pageButtons(1, 12))
    }
}
