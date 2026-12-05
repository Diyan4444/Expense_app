package app.project.expenseapp.data

import android.content.Context
import app.project.expenseapp.sms.ParsedSms
import com.google.firebase.auth.FirebaseAuth
import java.security.MessageDigest

/** Single place that reads and writes transactions. Every query is scoped to one user id. */
class TransactionRepository(context: Context) {

    private val dao = AppDatabase.get(context).transactions()

    fun currentUserId(): String = FirebaseAuth.getInstance().currentUser?.uid ?: LOCAL_USER_ID

    fun observeVisible(userId: String) = dao.observeVisible(userId)
    fun observePending(userId: String) = dao.observePending(userId)

    suspend fun get(id: Long, userId: String) = dao.get(id, userId)
    suspend fun pendingCount(userId: String) = dao.pendingCount(userId)
    suspend fun delete(id: Long, userId: String) = dao.delete(id, userId)
    suspend fun claimLocalEntries(userId: String) = dao.reassign(LOCAL_USER_ID, userId)

    /** Inserts when id == 0, otherwise updates. Returns the row id. */
    suspend fun save(txn: TransactionEntity): Long =
        if (txn.id == 0L) dao.insert(txn) else {
            dao.update(txn)
            txn.id
        }

    /**
     * Logs a parsed SMS under whoever is signed in on this phone, with empty tags and
     * status PENDING_DETAILS. Returns the new row, or null if this SMS / reference was already logged.
     */
    suspend fun logFromSms(sender: String, body: String, timestamp: Long, parsed: ParsedSms): TransactionEntity? {
        val dedupeKey = parsed.reference?.let { "ref:$it" } ?: ("sms:" + sha256(sender.uppercase() + "|" + body))
        val txn = TransactionEntity(
            userId = currentUserId(),
            amountPaise = parsed.amountPaise,
            type = parsed.type,
            method = parsed.method,
            timestamp = timestamp,
            counterparty = parsed.counterparty,
            accountLast4 = parsed.accountLast4,
            reference = parsed.reference,
            source = TxnSource.SMS,
            status = TxnStatus.PENDING_DETAILS,
            dedupeKey = dedupeKey,
        )
        val id = dao.insert(txn)
        return if (id > 0) txn.copy(id = id) else null
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
