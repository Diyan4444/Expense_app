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

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Every list query hides soft-deleted rows (deletedAt set) unless it says otherwise. */
@Dao
interface TransactionDao {

    /** Returns the new row id, or -1 when the same SMS / reference was already logged. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(txn: TransactionEntity): Long

    @Update
    suspend fun update(txn: TransactionEntity)

    /** A row this account may open: its own, or one shared with its family. */
    @Query("SELECT * FROM transactions WHERE id = :id AND (userId = :me OR (familyId IS NOT NULL AND familyId = :familyId))")
    suspend fun get(id: Long, me: String, familyId: String?): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE uuid = :uuid")
    suspend fun getByUuid(uuid: String): TransactionEntity?

    /** "Mine": entries I paid, or that I logged without naming someone else. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND status != 'IGNORED' " +
            "AND (paidBy = :me OR (paidBy IS NULL AND userId = :me)) ORDER BY timestamp DESC",
    )
    fun observeMine(me: String): Flow<List<TransactionEntity>>

    /** Everything shared with the family (private entries are never in here). */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND status != 'IGNORED' " +
            "AND familyId = :familyId AND visibility = 'FAMILY' ORDER BY timestamp DESC",
    )
    fun observeFamily(familyId: String): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE userId = :me AND deletedAt IS NULL AND status = 'PENDING_DETAILS' " +
            "ORDER BY timestamp DESC",
    )
    fun observePending(me: String): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE userId = :me AND deletedAt IS NULL AND status = 'PENDING_DETAILS'")
    suspend fun pendingCount(me: String): Int

    @Query("SELECT * FROM transactions WHERE userId = :me AND deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(me: String): Flow<List<TransactionEntity>>

    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeDeletedBefore(before: Long)

    /** Receipt photos of the entries [purgeDeletedBefore] is about to remove. */
    @Query("SELECT receiptPath FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < :before AND receiptPath IS NOT NULL")
    suspend fun receiptsDeletedBefore(before: Long): List<String>

    @Query("SELECT receiptPath FROM transactions WHERE userId = :me AND receiptPath IS NOT NULL")
    suspend fun receiptsOwned(me: String): List<String>

    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND status != 'IGNORED' AND timestamp >= :from AND timestamp < :to " +
            "AND ((:familyId IS NOT NULL AND familyId = :familyId AND visibility = 'FAMILY') " +
            "OR (:familyId IS NULL AND (paidBy = :me OR (paidBy IS NULL AND userId = :me))))",
    )
    suspend fun listBetween(me: String, familyId: String?, from: Long, to: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE userId = :me ORDER BY timestamp")
    suspend fun listAllOwned(me: String): List<TransactionEntity>

    /** My entries not yet shared, uploaded when I join a family. */
    @Query("SELECT * FROM transactions WHERE userId = :me AND familyId IS NULL AND visibility = 'FAMILY' AND deletedAt IS NULL")
    suspend fun listUnshared(me: String): List<TransactionEntity>

    /** Recent expenses that a refund could belong to. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND type = 'DEBIT' AND timestamp >= :since " +
            "AND (userId = :me OR (familyId IS NOT NULL AND familyId = :familyId)) ORDER BY timestamp DESC LIMIT 50",
    )
    suspend fun recentExpenses(me: String, familyId: String?, since: Long): List<TransactionEntity>

    /** Category used last time this person/shop was paid, to suggest it again. */
    @Query(
        "SELECT category FROM transactions WHERE userId = :me AND counterparty = :counterparty " +
            "AND category != '' AND id != :excludeId AND deletedAt IS NULL ORDER BY timestamp DESC LIMIT 1",
    )
    suspend fun lastCategoryFor(me: String, counterparty: String, excludeId: Long): String?

    /** Categories of the last finished entries for this person/shop, newest first (for merchant memory). */
    @Query(
        "SELECT category FROM transactions WHERE userId = :me AND counterparty = :counterparty AND type = :type " +
            "AND category != '' AND status = 'COMPLETE' AND deletedAt IS NULL ORDER BY timestamp DESC LIMIT 2",
    )
    suspend fun recentCategoriesFor(me: String, counterparty: String, type: String): List<String>

    /** Expenses I paid for someone, and everything linked back to an expense (for "Owed to me"). */
    @Query(
        "SELECT * FROM transactions WHERE userId = :me AND deletedAt IS NULL AND status != 'IGNORED' " +
            "AND ((type = 'DEBIT' AND owedPaise > 0) OR refundOf IS NOT NULL) ORDER BY timestamp",
    )
    suspend fun listOwedAndPaybacks(me: String): List<TransactionEntity>

    /** Same amount and direction within a time window: candidates for "possible duplicate". */
    @Query(
        "SELECT * FROM transactions WHERE userId = :me AND deletedAt IS NULL AND status != 'IGNORED' " +
            "AND amountPaise = :amount AND type = :type AND timestamp BETWEEN :from AND :to AND id != :excludeId",
    )
    suspend fun similar(me: String, amount: Long, type: String, from: Long, to: Long, excludeId: Long): List<TransactionEntity>

    @Query(
        "SELECT COUNT(*) FROM transactions WHERE userId = :me AND timestamp = :timestamp " +
            "AND amountPaise = :amountPaise AND type = :type",
    )
    suspend fun countSame(me: String, timestamp: Long, amountPaise: Long, type: String): Int

    /** Attach entries logged before sign-in to the signed-in account. Rows that would clash are left as they are. */
    @Query("UPDATE OR IGNORE transactions SET userId = :newUserId, createdBy = :newUserId WHERE userId = :oldUserId")
    suspend fun reassign(oldUserId: String, newUserId: String)

    /** After leaving a family: my rows become personal again, other members' rows are removed. */
    @Query("UPDATE transactions SET familyId = NULL WHERE familyId = :familyId AND userId = :me")
    suspend fun unshareMine(familyId: String, me: String)

    @Query("DELETE FROM transactions WHERE familyId = :familyId AND userId != :me")
    suspend fun deleteOthersInFamily(familyId: String, me: String)

    @Query("DELETE FROM transactions WHERE userId = :me")
    suspend fun deleteAllOwned(me: String)
}
