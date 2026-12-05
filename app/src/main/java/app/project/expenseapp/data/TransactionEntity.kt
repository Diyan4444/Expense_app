package app.project.expenseapp.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Stored as plain strings so the database stays readable and needs no converters. */
object TxnType {
    const val DEBIT = "DEBIT"   // money out (expense)
    const val CREDIT = "CREDIT" // money in (income)
}

object PayMethod {
    const val CASH = "CASH"
    const val UPI = "UPI"
    const val CARD = "CARD"
    const val BANK = "BANK"
    const val OTHER = "OTHER"
    val ALL = listOf(CASH, UPI, CARD, BANK, OTHER)
}

object TxnSource {
    const val MANUAL = "MANUAL"
    const val SMS = "SMS"
}

object TxnStatus {
    const val COMPLETE = "COMPLETE"
    const val PENDING_DETAILS = "PENDING_DETAILS" // logged, but tags/details not filled in yet
    const val IGNORED = "IGNORED"                 // "Not an expense" / self-transfer
}

/** Used for anything logged while nobody is signed in on this phone; re-assigned at sign-in. */
const val LOCAL_USER_ID = "local"

@Entity(
    tableName = "transactions",
    indices = [
        // Same SMS (or same UPI reference) is never logged twice for one user.
        // Manual entries have a null key, and SQLite treats NULLs as distinct.
        Index(value = ["userId", "dedupeKey"], unique = true),
        Index(value = ["userId", "timestamp"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    /** Amount in paise (₹1 = 100), never floating point. Always positive; [type] gives the direction. */
    val amountPaise: Long,
    val type: String,
    val method: String,
    val timestamp: Long,
    /** Comma-separated tags, e.g. "Fuel, Office". Empty = details pending. */
    val tags: String = "",
    val note: String = "",
    val counterparty: String? = null,
    val accountLast4: String? = null,
    val reference: String? = null,
    val source: String = TxnSource.MANUAL,
    val status: String = TxnStatus.COMPLETE,
    val dedupeKey: String? = null,
)
