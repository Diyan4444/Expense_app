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
