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
import app.project.expenseapp.data.BudgetLevel
import app.project.expenseapp.data.BudgetMath
import app.project.expenseapp.data.Categories
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.Matching
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnSource
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.data.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Financial correctness: totals, refunds, budgets, recurring dates and duplicate/bill matching. */
class MoneyLogicTest {

    private val day = 24L * 60 * 60 * 1000

    private fun expense(paise: Long, category: String = "Groceries", payer: String = "mom", at: Long = 1_000_000L) =
        TransactionEntity(userId = payer, amountPaise = paise, type = TxnType.DEBIT, method = "CASH", timestamp = at, category = category)

    private fun income(paise: Long, category: String = "Salary", at: Long = 1_000_000L) =
        TransactionEntity(userId = "dad", amountPaise = paise, type = TxnType.CREDIT, method = "BANK", timestamp = at, category = category)

    // ---------- Totals ----------

    @Test
    fun refundsReduceSpendingAndAreNotIncome() {
        val shirt = expense(200_000, "Clothes")
        val refund = income(50_000, "Refund").copy(refundOf = shirt.uuid)
        val list = listOf(shirt, refund, income(5_000_000))
        assertEquals(150_000L, Totals.spent(list))
        assertEquals(5_000_000L, Totals.income(list))
        assertEquals(150_000L, Totals.byCategory(list)["Clothes"])
    }

    @Test
    fun unlinkedRefundReducesTotalButNoCategory() {
        val list = listOf(expense(100_000, "Food & Dining"), income(30_000, "Refund"))
        assertEquals(70_000L, Totals.spent(list))
        assertEquals(100_000L, Totals.byCategory(list)["Food & Dining"])
        assertEquals(30_000L, Totals.unlinkedRefunds(list))
    }

    @Test
    fun ignoredAndDeletedNeverCount() {
        val list = listOf(
            expense(10_000),
            expense(20_000).copy(status = TxnStatus.IGNORED),
            expense(40_000).copy(deletedAt = 5L),
        )
        assertEquals(10_000L, Totals.spent(list))
    }

    @Test
    fun sharedExpenseCountedOnceRegardlessOfPayer() {
        val list = listOf(expense(10_000, payer = "mom"), expense(20_000, payer = "dad").copy(paidBy = "mom"))
        assertEquals(30_000L, Totals.spent(list))
        assertEquals(mapOf("mom" to 30_000L), Totals.byPayer(list))
    }

    @Test
    fun spendingNeverGoesNegative() {
        assertEquals(0L, Totals.spent(listOf(income(10_000, "Refund"))))
    }

    @Test
    fun synonymsResolveToCategories() {
        assertEquals("Fuel", Categories.resolve("petrol"))
        assertEquals("Food & Dining", Categories.resolve("Food"))
        assertEquals("Groceries", Categories.resolve("groceries"))
        assertEquals("My custom", Categories.resolve(" My custom "))
        assertEquals("", Categories.resolve(""))
    }

    // ---------- Budgets ----------

    @Test
    fun budgetLevels() {
        val budgets = listOf(
            BudgetEntity(userId = "u", category = "", limitPaise = 100_000),
            BudgetEntity(userId = "u", category = "Groceries", limitPaise = 10_000),
            BudgetEntity(userId = "u", category = "Fuel", limitPaise = 50_000),
        )
        val month = listOf(expense(8_500, "Groceries"), expense(60_000, "Fuel"))
        val usage = BudgetMath.usage(budgets, month).associateBy { it.budget.category }
        assertEquals(68_500L, usage[""]!!.spentPaise)
        assertEquals(BudgetLevel.OK, usage[""]!!.level)
        assertEquals(BudgetLevel.NEAR, usage["Groceries"]!!.level)
        assertEquals(BudgetLevel.OVER, usage["Fuel"]!!.level)
        assertEquals(-10_000L, usage["Fuel"]!!.remainingPaise)
    }

    @Test
    fun overallBudgetIsListedFirst() {
        val budgets = listOf(
            BudgetEntity(userId = "u", category = "Fuel", limitPaise = 1),
            BudgetEntity(userId = "u", category = "", limitPaise = 1),
        )
        assertEquals("", BudgetMath.usage(budgets, emptyList()).first().budget.category)
    }

    // ---------- Recurring ----------

    @Test
    fun monthlyAdvanceKeepsDayOfMonth() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 15, 9, 0, 0) }
        val next = Calendar.getInstance().apply { timeInMillis = Frequency.next(cal.timeInMillis, Frequency.MONTHLY) }
        assertEquals(Calendar.FEBRUARY, next.get(Calendar.MONTH))
        assertEquals(15, next.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun yearlyAndQuarterlyAdvance() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 1, 9, 0, 0) }
        val q = Calendar.getInstance().apply { timeInMillis = Frequency.next(cal.timeInMillis, Frequency.QUARTERLY) }
        val y = Calendar.getInstance().apply { timeInMillis = Frequency.next(cal.timeInMillis, Frequency.YEARLY) }
        assertEquals(Calendar.JUNE, q.get(Calendar.MONTH))
        assertEquals(2027, y.get(Calendar.YEAR))
    }

    @Test
    fun expectedIncomeCountsOnlyActiveCreditsDueThisMonth() {
        val end = 100 * day
        val list = listOf(
            CommitmentEntity(userId = "u", title = "Salary", category = "Salary", amountPaise = 5_000_000, method = "BANK", frequency = Frequency.MONTHLY, nextDue = 90 * day, type = TxnType.CREDIT),
            CommitmentEntity(userId = "u", title = "Rent in", category = "Rent received", amountPaise = 1_000_000, method = "BANK", frequency = Frequency.MONTHLY, nextDue = 110 * day, type = TxnType.CREDIT),
            CommitmentEntity(userId = "u", title = "EMI", category = "EMI & Loans", amountPaise = 900_000, method = "BANK", frequency = Frequency.MONTHLY, nextDue = 95 * day),
            CommitmentEntity(userId = "u", title = "Old", category = "Salary", amountPaise = 7, method = "BANK", frequency = Frequency.MONTHLY, nextDue = 10 * day, type = TxnType.CREDIT, active = false),
        )
        assertEquals(5_000_000L, Totals.expectedIncome(list, end))
        assertEquals(900_000L, Totals.billsDue(list, end))
    }

    // ---------- Matching ----------

    @Test
    fun smsMatchesBillDueNearby() {
        val emi = CommitmentEntity(userId = "u", title = "Car EMI", category = "EMI & Loans", amountPaise = 1_250_000, method = "BANK", frequency = Frequency.MONTHLY, nextDue = 100 * day)
        assertEquals(emi, Matching.billFor(1_250_000, TxnType.DEBIT, 98 * day, listOf(emi)))
        assertNull(Matching.billFor(1_250_000, TxnType.DEBIT, 80 * day, listOf(emi)))   // too early
        assertNull(Matching.billFor(1_250_100, TxnType.DEBIT, 100 * day, listOf(emi)))  // different amount
        assertNull(Matching.billFor(1_250_000, TxnType.CREDIT, 100 * day, listOf(emi))) // wrong direction
    }

    @Test
    fun manualThenSmsIsFlaggedAsDuplicate() {
        val manual = expense(20_000, at = 10 * day).copy(source = TxnSource.MANUAL)
        val sms = expense(20_000, at = 11 * day).copy(source = TxnSource.SMS)
        assertEquals(manual, Matching.possibleDuplicate(sms, listOf(manual)))
        val farAway = manual.copy(timestamp = 30 * day)
        assertNull(Matching.possibleDuplicate(sms, listOf(farAway)))
    }

    @Test
    fun twoDifferentSmsPaymentsAreNotDuplicates() {
        val a = expense(2_000, at = 10 * day).copy(source = TxnSource.SMS, reference = "111")
        val b = expense(2_000, at = 10 * day + 60_000).copy(source = TxnSource.SMS, reference = "222")
        assertNull(Matching.possibleDuplicate(b, listOf(a)))
        assertTrue(Matching.possibleDuplicate(b, listOf(a.copy(reference = "222"))) != null)
    }
}
