package app.project.expenseapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    /** Returns the new row id, or -1 when the same SMS / reference was already logged. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(txn: TransactionEntity): Long

    @Update
    suspend fun update(txn: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id AND userId = :userId")
    suspend fun delete(id: Long, userId: String)

    @Query("SELECT * FROM transactions WHERE id = :id AND userId = :userId")
    suspend fun get(id: Long, userId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE userId = :userId AND status != 'IGNORED' ORDER BY timestamp DESC")
    fun observeVisible(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND status = 'PENDING_DETAILS' ORDER BY timestamp DESC")
    fun observePending(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE userId = :userId AND status = 'PENDING_DETAILS'")
    suspend fun pendingCount(userId: String): Int

    /** Attach entries logged before sign-in to the signed-in account. Rows that would clash are left as they are. */
    @Query("UPDATE OR IGNORE transactions SET userId = :newUserId WHERE userId = :oldUserId")
    suspend fun reassign(oldUserId: String, newUserId: String)
}
