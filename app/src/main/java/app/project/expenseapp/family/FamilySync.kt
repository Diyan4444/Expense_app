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

package app.project.expenseapp.family

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import app.project.expenseapp.data.AppDatabase
import app.project.expenseapp.data.BudgetEntity
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.data.Visibility
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Date
import androidx.core.content.edit

/**
 * Two-way sync between this phone's Room database and the family's Firestore data.
 *
 *  - Room stays the source the screens read from, so the app works offline.
 *  - Every local change is written to Firestore at once; Firestore queues it while offline.
 *  - Listeners pull other members' changes. Only documents changed since the last sync are read,
 *    to stay within the free plan's daily read limit.
 *  - Conflicts: the newer [TransactionEntity.updatedAt] wins; if this phone's copy is newer, it is
 *    pushed again so every phone ends up the same.
 *  - Private entries are never uploaded.
 */
object FamilySync {
    private const val TAG = "FamilySync"
    private val fs get() = FirebaseFirestore.getInstance()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val applyLock = Mutex()
    private var registrations: List<ListenerRegistration> = emptyList()
    private var runningFor: String? = null

    private fun family(fid: String) = fs.collection("families").document(fid)

    private val _unsynced = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Entries the server refused (for example old security rules, or no permission). Offline is not
     * a failure: Firestore keeps those and sends them later by itself. Shown on Home with "Retry".
     */
    val unsynced: StateFlow<Set<String>> = _unsynced.asStateFlow()

    private fun <T> track(uuids: Collection<String>, task: com.google.android.gms.tasks.Task<T>, what: String) {
        task.addOnSuccessListener { _unsynced.update { it - uuids.toSet() } }
            .addOnFailureListener { e ->
                Log.w(TAG, what, e)
                _unsynced.update { it + uuids }
            }
    }

    // ---------- Start / stop ----------

    fun start(context: Context, fid: String, me: String, role: String) {
        val key = "$fid/$me/$role"
        if (runningFor == key) return
        stop()
        runningFor = key
        val app = context.applicationContext
        scope.launch { shareExistingOnce(app, fid, me, role) }
        registrations = listOf(listenTransactions(app, fid), listenBudgets(app, fid), listenCommitments(app, fid))
    }

    fun stop() {
        _unsynced.value = emptySet()
        registrations.forEach { it.remove() }
        registrations = emptyList()
        runningFor = null
    }

    /** After leaving a family: my entries become personal again; other members' entries leave this phone. */
    suspend fun detach(context: Context, fid: String, me: String) {
        stop()
        val db = AppDatabase.get(context)
        db.withTransaction {
            db.transactions().unshareMine(fid, me)
            db.transactions().deleteOthersInFamily(fid, me)
            db.budgets().deleteAll(FamilyPrefs.ownerKey(fid))
            db.commitments().deleteAll(FamilyPrefs.ownerKey(fid))
        }
    }

    /** First time this account is active in this family: share its existing entries and bills. */
    private suspend fun shareExistingOnce(context: Context, fid: String, me: String, role: String) {
        val prefs = context.getSharedPreferences("family", Context.MODE_PRIVATE)
        val flag = "shared_${fid}_$me"
        if (prefs.getBoolean(flag, false)) return
        val db = AppDatabase.get(context)
        if (FamilyPermissions.canShareEntries(role)) {
            val mine = db.transactions().listUnshared(me)
            val now = System.currentTimeMillis()
            // The choice made when joining: all earlier entries, this month's, or none.
            // Entries left out become "Only me", so editing one later doesn't share it by surprise.
            val from = when (FamilyPrefs.sharePast(context)) {
                SharePast.NONE -> Long.MAX_VALUE
                SharePast.MONTH -> java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis
                else -> Long.MIN_VALUE
            }
            val (toShare, toKeep) = mine.partition { it.timestamp >= from }
            val shared = toShare.map { it.copy(familyId = fid, createdBy = it.createdBy ?: me, updatedBy = me, updatedAt = maxOf(it.updatedAt, now)) }
            val kept = toKeep.map { it.copy(visibility = Visibility.PRIVATE, updatedAt = maxOf(it.updatedAt, now)) }
            db.withTransaction {
                shared.forEach { db.transactions().update(it) }
                kept.forEach { db.transactions().update(it) }
            }
            shared.chunked(400).forEach { chunk ->
                val batch = fs.batch()
                chunk.forEach { batch.set(family(fid).collection("transactions").document(it.uuid), it.toRemote(me)) }
                track(chunk.map { it.uuid }, batch.commit(), "Sharing existing entries failed")
            }
        }
        if (FamilyPermissions.canManageBills(role)) {
            val owner = FamilyPrefs.ownerKey(fid)
            val bills = db.commitments().list(me)
            db.withTransaction { bills.forEach { db.commitments().update(it.copy(userId = owner, updatedAt = System.currentTimeMillis())) } }
            bills.forEach { pushCommitment(context, it.copy(userId = owner)) }
        }
        prefs.edit { putBoolean(flag, true) }
    }

    // ---------- Push (local change -> Firestore) ----------

    /** Uploads [txn] if it belongs to the current family and this member may share. */
    fun pushTransaction(context: Context, txn: TransactionEntity) {
        val cur = FamilyPrefs.current(context) ?: return
        if (txn.familyId != cur.familyId || !FamilyPermissions.canShareEntries(cur.role)) return
        // The security rules only let the person who added an entry change it; don't send writes they'd refuse.
        if ((txn.createdBy ?: txn.userId) != cur.myUid) return
        family(cur.familyId).collection("transactions").document(txn.uuid).set(txn.toRemote(cur.myUid))
            .let { track(listOf(txn.uuid), it, "Upload failed for ${txn.uuid}") }
    }

    /** An entry that was shared became private: other phones remove it, this phone keeps it. */
    fun pushUnshare(context: Context, txn: TransactionEntity, fid: String) {
        val cur = FamilyPrefs.current(context) ?: return
        if (cur.familyId != fid) return
        val tombstone = txn.copy(familyId = fid, deletedAt = txn.updatedAt, visibility = Visibility.FAMILY)
        family(fid).collection("transactions").document(txn.uuid).set(tombstone.toRemote(cur.myUid))
    }

    fun pushBudget(context: Context, budget: BudgetEntity) {
        val fid = familyOf(budget.userId) ?: return
        family(fid).collection("budgets").document(budgetDocId(budget.category))
            .set(mapOf("category" to budget.category, "limitPaise" to budget.limitPaise, "syncedAt" to FieldValue.serverTimestamp()))
    }

    fun deleteBudget(context: Context, owner: String, category: String) {
        val fid = familyOf(owner) ?: return
        family(fid).collection("budgets").document(budgetDocId(category)).delete()
    }

    fun pushCommitment(context: Context, c: CommitmentEntity) {
        val fid = familyOf(c.userId) ?: return
        family(fid).collection("commitments").document(c.uuid).set(c.toRemote())
    }

    fun deleteCommitment(context: Context, c: CommitmentEntity) {
        val fid = familyOf(c.userId) ?: return
        family(fid).collection("commitments").document(c.uuid).delete()
    }

    /** "Mark paid": the payment and the bill's new due date reach the server together or not at all. */
    fun pushPaid(context: Context, txn: TransactionEntity, c: CommitmentEntity) {
        val cur = FamilyPrefs.current(context) ?: return
        val fid = familyOf(c.userId) ?: return
        val batch = fs.batch()
        if (txn.familyId == fid && FamilyPermissions.canShareEntries(cur.role)) {
            batch.set(family(fid).collection("transactions").document(txn.uuid), txn.toRemote(cur.myUid))
        }
        batch.set(family(fid).collection("commitments").document(c.uuid), c.toRemote())
        track(listOf(txn.uuid), batch.commit(), "Mark paid upload failed")
    }

    private fun familyOf(owner: String): String? = owner.takeIf { it.startsWith("fam:") }?.removePrefix("fam:")
    private fun budgetDocId(category: String) = category.ifEmpty { "__overall__" }.replace("/", "_")

    // ---------- Pull (Firestore -> local) ----------

    private fun listenTransactions(context: Context, fid: String): ListenerRegistration {
        val since = (FamilyPrefs.lastSync(context, "tx_$fid") - 60_000).coerceAtLeast(0)
        return family(fid).collection("transactions")
            .whereGreaterThan("syncedAt", Timestamp(Date(since)))
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) {
                    if (error != null) Log.w(TAG, "Transactions listener", error)
                    return@addSnapshotListener
                }
                val docs = snap.documentChanges.map { it.document }.filter { !it.metadata.hasPendingWrites() }
                if (docs.isEmpty()) return@addSnapshotListener
                scope.launch { applyTransactions(context, fid, docs) }
            }
    }

    private suspend fun applyTransactions(context: Context, fid: String, docs: List<DocumentSnapshot>) = applyLock.withLock {
        val db = AppDatabase.get(context)
        val dao = db.transactions()
        var newest = FamilyPrefs.lastSync(context, "tx_$fid")
        val toRepush = mutableListOf<TransactionEntity>()
        db.withTransaction {
            docs.forEach { doc ->
                val remote = doc.toTransaction(fid) ?: return@forEach
                doc.getTimestamp("syncedAt")?.toDate()?.time?.let { newest = maxOf(newest, it) }
                val local = dao.getByUuid(remote.uuid)
                when {
                    local == null -> if (remote.deletedAt == null) dao.insert(remote)
                    remote.updatedAt > local.updatedAt -> dao.update(
                        remote.copy(
                            id = local.id,
                            dedupeKey = local.dedupeKey,
                            accountLast4 = local.accountLast4,
                            reference = local.reference,
                            // Receipt photos live only on this phone: an edit from another phone keeps ours.
                            receiptPath = local.receiptPath,
                        ),
                    )
                    remote.updatedAt < local.updatedAt && local.familyId == fid -> toRepush += local
                }
            }
        }
        FamilyPrefs.setLastSync(context, "tx_$fid", newest)
        toRepush.forEach { pushTransaction(context, it) }
    }

    private fun listenBudgets(context: Context, fid: String): ListenerRegistration =
        family(fid).collection("budgets").addSnapshotListener { snap, error ->
            if (error != null || snap == null) return@addSnapshotListener
            val owner = FamilyPrefs.ownerKey(fid)
            val budgets = snap.documents.mapNotNull { d ->
                val limit = d.getLong("limitPaise") ?: return@mapNotNull null
                BudgetEntity(userId = owner, category = d.getString("category") ?: "", limitPaise = limit)
            }
            scope.launch {
                applyLock.withLock {
                    val db = AppDatabase.get(context)
                    db.withTransaction {
                        db.budgets().deleteAll(owner)
                        budgets.forEach { db.budgets().upsert(it) }
                    }
                }
            }
        }

    private fun listenCommitments(context: Context, fid: String): ListenerRegistration =
        family(fid).collection("commitments").addSnapshotListener { snap, error ->
            if (error != null || snap == null) return@addSnapshotListener
            val owner = FamilyPrefs.ownerKey(fid)
            val remote = snap.documents.mapNotNull { it.toCommitment(owner) }
            scope.launch {
                applyLock.withLock {
                    val db = AppDatabase.get(context)
                    val dao = db.commitments()
                    db.withTransaction {
                        val remoteIds = remote.map { it.uuid }.toSet()
                        dao.list(owner).filter { it.uuid !in remoteIds && it.updatedAt < System.currentTimeMillis() - 60_000 }
                            .forEach { dao.deleteByUuid(it.uuid) }
                        remote.forEach { r ->
                            val local = dao.getByUuid(r.uuid)
                            when {
                                local == null -> dao.insert(r)
                                r.updatedAt >= local.updatedAt -> dao.update(r.copy(id = local.id))
                            }
                        }
                    }
                }
            }
        }

    // ---------- Mapping ----------

    private fun TransactionEntity.toRemote(me: String): Map<String, Any?> = mapOf(
        "familyId" to familyId,
        "createdBy" to (createdBy ?: userId),
        "updatedBy" to (updatedBy ?: me),
        "paidBy" to paidBy,
        "amountPaise" to amountPaise,
        "type" to type,
        "method" to method,
        "timestamp" to timestamp,
        "category" to category,
        "tags" to tags,
        "note" to note,
        "counterparty" to counterparty,
        "source" to source,
        "status" to status,
        "visibility" to visibility,
        "refundOf" to refundOf,
        "commitmentUuid" to commitmentUuid,
        "history" to history,
        "spread" to spread,
        "owedBy" to owedBy,
        "owedPaise" to owedPaise,
        "updatedAt" to updatedAt,
        "deletedAt" to deletedAt,
        "syncedAt" to FieldValue.serverTimestamp(),
    )

    private fun DocumentSnapshot.toTransaction(fid: String): TransactionEntity? {
        val createdBy = getString("createdBy") ?: return null
        val amount = getLong("amountPaise") ?: return null
        val type = getString("type")?.takeIf { it == TxnType.DEBIT || it == TxnType.CREDIT } ?: return null
        return TransactionEntity(
            userId = createdBy,
            amountPaise = amount,
            type = type,
            method = getString("method") ?: "OTHER",
            timestamp = getLong("timestamp") ?: return null,
            tags = getString("tags") ?: "",
            note = getString("note") ?: "",
            counterparty = getString("counterparty"),
            source = getString("source") ?: "MANUAL",
            status = getString("status") ?: "COMPLETE",
            category = getString("category") ?: "",
            uuid = id,
            familyId = fid,
            createdBy = createdBy,
            updatedBy = getString("updatedBy"),
            paidBy = getString("paidBy"),
            visibility = Visibility.FAMILY,
            updatedAt = getLong("updatedAt") ?: 0L,
            deletedAt = getLong("deletedAt"),
            refundOf = getString("refundOf"),
            commitmentUuid = getString("commitmentUuid"),
            history = getString("history") ?: "[]",
            spread = getString("spread") ?: "",
            owedBy = getString("owedBy"),
            owedPaise = getLong("owedPaise") ?: 0L,
        )
    }

    private fun CommitmentEntity.toRemote(): Map<String, Any?> = mapOf(
        "title" to title,
        "category" to category,
        "amountPaise" to amountPaise,
        "method" to method,
        "frequency" to frequency,
        "nextDue" to nextDue,
        "remainingCount" to remainingCount,
        "lender" to lender,
        "active" to active,
        "lastPaidAt" to lastPaidAt,
        "type" to type,
        "subscription" to subscription,
        "updatedAt" to updatedAt,
        "syncedAt" to FieldValue.serverTimestamp(),
    )

    private fun DocumentSnapshot.toCommitment(owner: String): CommitmentEntity? {
        return CommitmentEntity(
            userId = owner,
            title = getString("title") ?: return null,
            category = getString("category") ?: "",
            amountPaise = getLong("amountPaise") ?: return null,
            method = getString("method") ?: "OTHER",
            frequency = getString("frequency") ?: "MONTHLY",
            nextDue = getLong("nextDue") ?: return null,
            remainingCount = getLong("remainingCount")?.toInt(),
            lender = getString("lender"),
            active = getBoolean("active") ?: true,
            lastPaidAt = getLong("lastPaidAt"),
            uuid = id,
            type = getString("type") ?: TxnType.DEBIT,
            updatedAt = getLong("updatedAt") ?: 0L,
            subscription = getBoolean("subscription") ?: false,
        )
    }
}
