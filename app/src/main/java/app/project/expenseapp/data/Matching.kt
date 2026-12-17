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

import kotlin.math.abs

/** Pure rules for linking SMS payments to bills and spotting duplicates. Unit-tested. */
object Matching {
    const val DAY_MS = 24L * 60 * 60 * 1000

    /** An SMS payment can settle a bill due up to 7 days later or 5 days earlier. */
    const val BILL_EARLY_DAYS = 7
    const val BILL_LATE_DAYS = 5

    /** Two entries with the same amount within 3 days may be the same payment logged twice. */
    const val DUPLICATE_WINDOW_DAYS = 3

    /**
     * Categories where one merchant always means the same thing (Wi-Fi, OTT, insurer, lender, landlord).
     * Shops like Swiggy or Amazon are left out on purpose: the same merchant can be food one day and
     * groceries the next.
     */
    val REMEMBERED_CATEGORIES = setOf("Bills & Utilities", "Entertainment", "Insurance", "EMI & Loans", "Rent")

    /**
     * Category to fill in automatically for a new payment to a merchant, given that merchant's last
     * categories (newest first): only when the last two were the same and it's a fixed-purpose category.
     */
    fun rememberedCategory(recent: List<String>): String? {
        if (recent.size < 2) return null
        val a = Categories.resolve(recent[0])
        val b = Categories.resolve(recent[1])
        return a.takeIf { it == b && it in REMEMBERED_CATEGORIES }
    }

    /**
     * The expense a payment from [counterparty] most likely pays back: an entry I paid for someone
     * whose name appears in the sender's name or UPI id, with at least [amountPaise] still owed.
     * [open] is [Totals.owedToMe] (entry, amount still owed), oldest first; the oldest match wins.
     */
    fun paybackFor(counterparty: String?, amountPaise: Long, open: List<Pair<TransactionEntity, Long>>): TransactionEntity? {
        val sender = nameWords(counterparty.orEmpty())
        if (sender.isEmpty()) return null
        return open.firstOrNull { (t, left) ->
            amountPaise <= left && nameWords(t.owedBy.orEmpty()).any { it in sender }
        }?.first
    }

    /** Lower-case name parts of 3+ letters: "RAVI KUMAR" and "ravi.kumar@okaxis" both give ravi, kumar. */
    private fun nameWords(text: String): Set<String> =
        text.lowercase().split(Regex("[^a-z]+")).filter { it.length >= 3 }.toSet()

    /**
     * The bill (or recurring income) this payment most likely settles: same direction and exact
     * amount, due within the window. The closest due date wins.
     */
    fun billFor(amountPaise: Long, type: String, at: Long, candidates: List<CommitmentEntity>): CommitmentEntity? =
        candidates
            .filter { it.active && it.type == type && it.amountPaise == amountPaise }
            .filter { at >= it.nextDue - BILL_EARLY_DAYS * DAY_MS && at <= it.nextDue + BILL_LATE_DAYS * DAY_MS }
            .minByOrNull { abs(it.nextDue - at) }

    /**
     * Another entry that looks like the same payment: same amount and direction, within the window,
     * and logged a different way (for example typed in by hand, then the bank SMS arrived).
     */
    fun possibleDuplicate(txn: TransactionEntity, others: List<TransactionEntity>): TransactionEntity? =
        others
            .filter { it.uuid != txn.uuid && it.deletedAt == null && it.status != TxnStatus.IGNORED }
            .filter { it.amountPaise == txn.amountPaise && it.type == txn.type }
            .filter { abs(it.timestamp - txn.timestamp) <= DUPLICATE_WINDOW_DAYS * DAY_MS }
            .filter { it.source != txn.source || (it.reference != null && it.reference == txn.reference) }
            .minByOrNull { abs(it.timestamp - txn.timestamp) }
}
