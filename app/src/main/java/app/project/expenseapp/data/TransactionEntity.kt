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

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** Stored as plain strings so the database stays readable and needs no converters. */
object TxnType {
    const val DEBIT = "DEBIT"   // money out (expense)
    const val CREDIT = "CREDIT" // money in (income or refund)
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
    const val BILL = "BILL" // created by "Mark paid / received" on a bill or recurring income
}

object TxnStatus {
    const val COMPLETE = "COMPLETE"
    const val PENDING_DETAILS = "PENDING_DETAILS" // logged, but category not chosen yet
    const val IGNORED = "IGNORED"                 // "Not an expense" / self-transfer
}

object Visibility {
    const val FAMILY = "FAMILY"   // shared with the family (when in one)
    const val PRIVATE = "PRIVATE" // only on this account, never uploaded
}

/** Used for anything logged while nobody is signed in on this phone; re-assigned at sign-in. */
const val LOCAL_USER_ID = "local"

fun newUuid(): String = UUID.randomUUID().toString().replace("-", "")

@Entity(
    tableName = "transactions",
    indices = [
        // Same SMS (or same UPI reference) is never logged twice for one user.
        // Manual entries have a null key, and SQLite treats NULLs as distinct.
        Index(value = ["userId", "dedupeKey"], unique = true),
        Index(value = ["userId", "timestamp"]),
        Index(value = ["uuid"], unique = true),
        Index(value = ["familyId", "timestamp"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Account that created this entry (owner of the row). */
    val userId: String,
    /** Amount in paise (₹1 = 100), never floating point. Always positive; [type] gives the direction. */
    val amountPaise: Long,
    val type: String,
    /** Payment method: CASH / UPI / CARD / BANK / OTHER. */
    val method: String,
    val timestamp: Long,
    /** Optional extra labels, comma-separated, e.g. "Tomatoes, Onions". */
    val tags: String = "",
    val note: String = "",
    val counterparty: String? = null,
    val accountLast4: String? = null,
    val reference: String? = null,
    val source: String = TxnSource.MANUAL,
    val status: String = TxnStatus.COMPLETE,
    val dedupeKey: String? = null,
    /** One of [Categories]. Empty = details pending. (v2) */
    val category: String = "",
    // ---------- v3 ----------
    /** Stable id shared across phones (Firestore document id). */
    val uuid: String = newUuid(),
    /** Family this entry is shared with; null = personal / not in a family. */
    val familyId: String? = null,
    val createdBy: String? = null,
    val updatedBy: String? = null,
    /** Family member who paid (or received). null = [userId]. */
    val paidBy: String? = null,
    val visibility: String = Visibility.FAMILY,
    /** Last change time (millis). Newest change wins when two phones edit the same entry. */
    val updatedAt: Long = 0,
    /** Soft delete: set = in "Recently deleted", restorable for 30 days. */
    val deletedAt: Long? = null,
    /** For refunds: uuid of the original expense. */
    val refundOf: String? = null,
    /** Bill / recurring income this payment settled. */
    val commitmentUuid: String? = null,
    /** JSON list of changes: who did what and when. See [History]. */
    val history: String = "[]",
    // ---------- v4 ----------
    /** "" = counted on its date. [Spread.YEARLY] = a yearly payment counted as 1/12 in every month of its year. */
    val spread: String = "",
    // ---------- v5 ----------
    /** "Paid for someone": who owes me for this expense (free text, e.g. "Ravi, Amit"). */
    val owedBy: String? = null,
    /** How much of this expense they owe me, in paise. 0 = nobody owes me. */
    val owedPaise: Long = 0,
    // ---------- v6 ----------
    /** File name of a receipt photo in this phone's private storage (see Receipts). Never synced. */
    val receiptPath: String? = null,
)

/** Family member who paid (or received) this entry. Kept outside the class so Room ignores it. */
val TransactionEntity.payer: String get() = paidBy ?: createdBy ?: userId
