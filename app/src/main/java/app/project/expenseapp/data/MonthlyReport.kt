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

import java.util.Calendar

/** Everything the monthly report shows, worked out from the entries. Pure and unit-tested. */
data class ReportData(
    val monthStart: Long,
    val spent: Long,
    val income: Long,
    val previousSpent: Long,
    val payments: Int,
    /** uid -> spent, biggest first. */
    val byMember: List<Pair<String, Long>>,
    /** category -> spent, biggest first. */
    val byCategory: List<Pair<String, Long>>,
    /** method (CASH / UPI / ...) -> spent, biggest first. */
    val byMethod: List<Pair<String, Long>>,
    val biggest: TransactionEntity?,
    /** Day (local midnight) with the most spending, and how much. */
    val busiestDay: Pair<Long, Long>?,
    /** Yearly payments counted in this month (each at its 1/12 share). */
    val yearly: List<TransactionEntity>,
    val budgets: List<BudgetUsage>,
    val subscriptions: List<CommitmentEntity>,
) {
    val hasData: Boolean get() = spent > 0 || income > 0
    /** Change vs the month before, in percent; null when there's nothing to compare with. */
    val changePercent: Int? get() = if (previousSpent > 0) (((spent - previousSpent) * 100.0) / previousSpent).toInt() else null
    val subscriptionsPerMonth: Long get() = subscriptions.sumOf { MonthlyReport.perMonth(it) }
}

object MonthlyReport {

    /** Start of the month before the one [now] is in: the month the report on the 1st is about. */
    fun lastFinishedMonthStart(now: Long): Long = shiftMonth(BudgetMath.monthStart(now), -1)

    fun shiftMonth(monthStart: Long, by: Int): Long = Calendar.getInstance().apply {
        timeInMillis = monthStart
        add(Calendar.MONTH, by)
    }.timeInMillis

    /** A recurring payment's cost per month (a yearly ₹1,200 plan is ₹100 a month). */
    fun perMonth(c: CommitmentEntity): Long = when (c.frequency) {
        Frequency.WEEKLY -> c.amountPaise * 52 / 12
        Frequency.QUARTERLY -> c.amountPaise / 3
        Frequency.YEARLY -> c.amountPaise / 12
        else -> c.amountPaise
    }

    fun build(
        all: List<TransactionEntity>,
        monthStart: Long,
        budgets: List<BudgetEntity>,
        commitments: List<CommitmentEntity>,
    ): ReportData {
        val month = Spread.forMonth(all, monthStart)
        val previous = Spread.forMonth(all, shiftMonth(monthStart, -1))
        val expenses = month.filter { it.type == TxnType.DEBIT && it.deletedAt == null && it.status != TxnStatus.IGNORED }
        val originals = all.filter { it.type == TxnType.DEBIT }.associate { it.uuid to Totals.categoryName(it) }

        val busiest = expenses.filterNot { Spread.isYearly(it) }
            .groupBy { dayStart(it.timestamp) }
            .mapValues { (_, v) -> v.sumOf { it.amountPaise } }
            .maxByOrNull { it.value }
            ?.toPair()

        return ReportData(
            monthStart = monthStart,
            spent = Totals.spent(month),
            income = Totals.income(month),
            previousSpent = Totals.spent(previous),
            payments = expenses.count { !Spread.isYearly(it) },
            byMember = Totals.byPayer(month).toList().sortedByDescending { it.second },
            byCategory = Totals.byCategory(month, originals).toList().sortedByDescending { it.second },
            byMethod = expenses.groupBy { it.method }.mapValues { (_, v) -> v.sumOf { it.amountPaise } }
                .toList().sortedByDescending { it.second },
            biggest = expenses.filterNot { Spread.isYearly(it) }.maxByOrNull { it.amountPaise },
            busiestDay = busiest,
            yearly = expenses.filter { Spread.isYearly(it) },
            budgets = BudgetMath.usage(budgets, month),
            subscriptions = commitments.filter { it.active && it.subscription },
        )
    }

    private fun dayStart(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
