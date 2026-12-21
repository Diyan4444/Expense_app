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
 * "Settle up": if a family splits its shared spending equally, who should pay whom.
 * Pure arithmetic in paise, so it can be unit-tested. Nothing here moves money.
 */
object Settle {
    data class Transfer(val from: String, val to: String, val paise: Long)

    data class Result(
        /** Shared spending in the period. */
        val total: Long,
        /** Each member's equal share (rounded down; leftover paise go to the first members). */
        val share: Long,
        /** What each member actually paid. */
        val paid: Map<String, Long>,
        /** Paid minus share: positive = others owe them, negative = they owe. */
        val balance: Map<String, Long>,
        /** Fewest payments that even everyone out. */
        val transfers: List<Transfer>,
    )

    /** [paidBy]: spending per member (see [Totals.byPayer]); [members]: everyone who shares the bill. */
    fun equalSplit(paidBy: Map<String, Long>, members: List<String>): Result {
        val people = members.distinct()
        if (people.isEmpty()) return Result(0, 0, emptyMap(), emptyMap(), emptyList())
        val paid = people.associateWith { (paidBy[it] ?: 0L).coerceAtLeast(0) }
        val total = paid.values.sum()
        val share = total / people.size
        val leftover = total % people.size
        // So the balances add up to exactly zero, the first [leftover] people carry one paisa more.
        val balance = people.mapIndexed { i, p -> p to (paid.getValue(p) - share - if (i < leftover) 1 else 0) }.toMap()

        val owed = balance.filterValues { it > 0 }.map { it.key to it.value }.sortedByDescending { it.second }.toMutableList()
        val owing = balance.filterValues { it < 0 }.map { it.key to -it.value }.sortedByDescending { it.second }.toMutableList()
        val transfers = mutableListOf<Transfer>()
        var i = 0
        var j = 0
        while (i < owing.size && j < owed.size) {
            val (debtor, debt) = owing[i]
            val (creditor, credit) = owed[j]
            val amount = minOf(debt, credit)
            if (amount > 0) transfers += Transfer(debtor, creditor, amount)
            owing[i] = debtor to (debt - amount)
            owed[j] = creditor to (credit - amount)
            if (owing[i].second == 0L) i++
            if (owed[j].second == 0L) j++
        }
        return Result(total, share, paid, balance, transfers)
    }
}
