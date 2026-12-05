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

/**
 * All money totals in one place, so Home, Insights, budgets and alerts always agree.
 *
 * Rules:
 *  - Refunds (income with category "Refund") are NOT income. They reduce spending.
 *  - A refund linked to its original expense ([TransactionEntity.refundOf]) reduces that expense's
 *    category. An unlinked refund reduces total spending only.
 *  - Ignored entries ("Not an expense") and deleted entries never count.
 *  - Every entry is counted once, whoever paid it, so a shared family expense is never doubled.
 */
object Totals {
    const val REFUND = "Refund"

    private fun counts(t: TransactionEntity) = t.deletedAt == null && t.status != TxnStatus.IGNORED

    fun isRefund(t: TransactionEntity) = t.type == TxnType.CREDIT && Categories.resolve(t.category) == REFUND

    /** Spending after refunds. Can't go below zero. */
    fun spent(list: List<TransactionEntity>): Long {
        val gross = list.filter { counts(it) && it.type == TxnType.DEBIT }.sumOf { it.amountPaise }
        val refunds = list.filter { counts(it) && isRefund(it) }.sumOf { it.amountPaise }
        return (gross - refunds).coerceAtLeast(0)
    }

    /** Real income: credits that are not refunds. */
    fun income(list: List<TransactionEntity>): Long =
        list.filter { counts(it) && it.type == TxnType.CREDIT && !isRefund(it) }.sumOf { it.amountPaise }

    fun refunds(list: List<TransactionEntity>): Long =
        list.filter { counts(it) && isRefund(it) }.sumOf { it.amountPaise }

    /**
     * Spending per category, net of refunds linked to an expense in that category.
     * [originals] lets a refund find an expense from an earlier month (uuid -> category).
     */
    fun byCategory(list: List<TransactionEntity>, originals: Map<String, String> = emptyMap()): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        val categoryOfUuid = list.filter { it.type == TxnType.DEBIT }.associate { it.uuid to categoryName(it) } + originals
        list.filter { counts(it) && it.type == TxnType.DEBIT }.forEach {
            val key = categoryName(it)
            result[key] = (result[key] ?: 0L) + it.amountPaise
        }
        list.filter { counts(it) && isRefund(it) && it.refundOf != null }.forEach { refund ->
            val key = categoryOfUuid[refund.refundOf] ?: return@forEach
            result[key] = ((result[key] ?: 0L) - refund.amountPaise).coerceAtLeast(0)
        }
        return result.filterValues { it > 0 }
    }

    /** Refunds that aren't linked to an expense (shown as their own line). */
    fun unlinkedRefunds(list: List<TransactionEntity>): Long =
        list.filter { counts(it) && isRefund(it) && it.refundOf == null }.sumOf { it.amountPaise }

    /** Spending per family member (by who paid). */
    fun byPayer(list: List<TransactionEntity>): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        list.filter { counts(it) && it.type == TxnType.DEBIT }.forEach {
            result[it.payer] = (result[it.payer] ?: 0L) + it.amountPaise
        }
        list.filter { counts(it) && isRefund(it) }.forEach {
            result[it.payer] = ((result[it.payer] ?: 0L) - it.amountPaise).coerceAtLeast(0)
        }
        return result.filterValues { it > 0 }
    }

    fun categoryName(t: TransactionEntity): String =
        Categories.resolve(t.category).ifEmpty { if (t.type == TxnType.CREDIT) Categories.OTHER_INCOME else "Uncategorised" }

    /**
     * Recurring income still expected before [monthEnd] (salary not yet received, etc.).
     * Overdue items count too, because they haven't arrived yet.
     */
    fun expectedIncome(commitments: List<CommitmentEntity>, monthEnd: Long): Long =
        commitments.filter { it.active && it.type == TxnType.CREDIT && it.nextDue < monthEnd }.sumOf { it.amountPaise }

    /** Bills still to pay before [monthEnd]. */
    fun billsDue(commitments: List<CommitmentEntity>, monthEnd: Long): Long =
        commitments.filter { it.active && it.type == TxnType.DEBIT && it.nextDue < monthEnd }.sumOf { it.amountPaise }
}
