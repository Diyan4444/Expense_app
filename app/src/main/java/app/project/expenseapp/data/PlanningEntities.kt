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
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Monthly spending limit. [category] == "" is the overall monthly budget.
 * [userId] is the owner's uid, or "fam:<familyId>" for family budgets.
 */
@Entity(tableName = "budgets", indices = [Index(value = ["userId", "category"], unique = true)])
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val category: String,
    val limitPaise: Long,
)

/**
 * Something that repeats: a bill, EMI, insurance premium, rent, subscription ([type] DEBIT),
 * or expected income such as salary, pocket money, rent received or pension ([type] CREDIT).
 * [userId] is the owner's uid, or "fam:<familyId>" when shared with a family.
 */
@Entity(tableName = "commitments", indices = [Index(value = ["userId"]), Index(value = ["uuid"], unique = true)])
data class CommitmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val title: String,
    val category: String,
    val amountPaise: Long,
    val method: String,
    val frequency: String,
    /** Next due date (millis). Moves forward each time it is marked paid / received. */
    val nextDue: Long,
    /** Payments left (e.g. EMIs); null = no end date. */
    val remainingCount: Int? = null,
    /** Lender / insurer / employer, optional. */
    val lender: String? = null,
    val active: Boolean = true,
    val lastPaidAt: Long? = null,
    // ---------- v3 ----------
    val uuid: String = newUuid(),
    /** DEBIT = payment to make, CREDIT = income expected. */
    val type: String = TxnType.DEBIT,
    val updatedAt: Long = 0,
    // ---------- v4 ----------
    /** A subscription (OTT, music, apps...): listed in the reminder every 2 weeks so forgotten ones get cancelled. */
    val subscription: Boolean = false,
)

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE userId = :owner ORDER BY category")
    fun observe(owner: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE userId = :owner")
    suspend fun list(owner: String): List<BudgetEntity>

    /** Insert or replace the limit for (owner, category). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Query("DELETE FROM budgets WHERE id = :id AND userId = :owner")
    suspend fun delete(id: Long, owner: String)

    @Query("DELETE FROM budgets WHERE userId = :owner")
    suspend fun deleteAll(owner: String)

    @Query("UPDATE OR IGNORE budgets SET userId = :newOwner WHERE userId = :oldOwner")
    suspend fun reassign(oldOwner: String, newOwner: String)
}

@Dao
interface CommitmentDao {
    @Query("SELECT * FROM commitments WHERE userId = :owner AND active = 1 ORDER BY nextDue")
    fun observeActive(owner: String): Flow<List<CommitmentEntity>>

    @Query("SELECT * FROM commitments WHERE userId = :owner")
    suspend fun list(owner: String): List<CommitmentEntity>

    @Query("SELECT * FROM commitments WHERE userId = :owner AND active = 1 AND nextDue < :before ORDER BY nextDue")
    suspend fun dueBefore(owner: String, before: Long): List<CommitmentEntity>

    @Query("SELECT * FROM commitments WHERE userId = :owner AND active = 1 AND type = :type AND amountPaise = :amount")
    suspend fun activeWithAmount(owner: String, type: String, amount: Long): List<CommitmentEntity>

    @Query("SELECT * FROM commitments WHERE uuid = :uuid")
    suspend fun getByUuid(uuid: String): CommitmentEntity?

    @Query("SELECT * FROM commitments WHERE id = :id")
    suspend fun get(id: Long): CommitmentEntity?

    @Insert
    suspend fun insert(c: CommitmentEntity): Long

    @Update
    suspend fun update(c: CommitmentEntity)

    @Query("DELETE FROM commitments WHERE id = :id AND userId = :owner")
    suspend fun delete(id: Long, owner: String)

    @Query("DELETE FROM commitments WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("DELETE FROM commitments WHERE userId = :owner")
    suspend fun deleteAll(owner: String)

    @Query("UPDATE OR IGNORE commitments SET userId = :newOwner WHERE userId = :oldOwner")
    suspend fun reassign(oldOwner: String, newOwner: String)
}
