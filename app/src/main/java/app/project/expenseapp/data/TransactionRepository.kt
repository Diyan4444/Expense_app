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

import android.content.Context
import androidx.room.withTransaction
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.FamilyPrefs
import app.project.expenseapp.family.FamilySync
import app.project.expenseapp.sms.ParsedSms
import com.google.firebase.auth.FirebaseAuth
import java.security.MessageDigest

/** Thrown when a bill was already marked paid (for example on another phone, or a double tap). */
class AlreadyPaidException : Exception("This was already marked as paid.")

/** What happened when an SMS was logged. */
data class SmsLogResult(
    val txn: TransactionEntity,
    /** The bill / recurring income it settled automatically, if any. */
    val matchedBill: CommitmentEntity?,
    /** An existing entry that looks like the same payment, if any. */
    val possibleDuplicate: TransactionEntity?,
    /** Category filled in because this merchant always had it (see [Matching.rememberedCategory]). */
    val rememberedCategory: String? = null,
    /** The expense this credit looks like a payback for ("Paid for someone"), if any. */
    val paybackFor: TransactionEntity? = null,
)

/**
 * Single place that reads and writes the local database, and hands shared changes to [FamilySync].
 * Multi-step changes run inside one database transaction, so they happen completely or not at all.
 */
class TransactionRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = AppDatabase.get(appContext)
    private val dao = db.transactions()
    private val budgetDao = db.budgets()
    private val commitmentDao = db.commitments()

    fun currentUserId(): String = FirebaseAuth.getInstance().currentUser?.uid ?: LOCAL_USER_ID

    /** The active family for this signed-in account, if any. */
    private fun family(me: String) = FamilyPrefs.current(appContext)?.takeIf { it.myUid == me }

    /** Owner key for budgets and bills: the family's when in one, otherwise this account's. */
    fun planningOwner(me: String) = FamilyPrefs.planningOwner(appContext, me)

    // ---------- Reading ----------

    fun observeMine(me: String) = dao.observeMine(me)
    fun observeFamily(familyId: String) = dao.observeFamily(familyId)
    fun observePending(me: String) = dao.observePending(me)
    fun observeDeleted(me: String) = dao.observeDeleted(me)

    suspend fun get(id: Long, me: String) = dao.get(id, me, family(me)?.familyId)
    suspend fun pendingCount(me: String) = dao.pendingCount(me)

    /** This month's entries for budget alerts: the family's when in one, otherwise mine. */
    suspend fun listForBudgets(me: String, from: Long, to: Long) = dao.listBetween(me, family(me)?.familyId, from, to)

    suspend fun recentExpenses(me: String, since: Long) = dao.recentExpenses(me, family(me)?.familyId, since)

    /** An entry by its shared id, if this account may see it. */
    suspend fun byUuid(me: String, uuid: String): TransactionEntity? =
        dao.getByUuid(uuid)?.takeIf { it.userId == me || (it.familyId != null && it.familyId == family(me)?.familyId) }


    /** Sends entries the server refused once more (Home > "Retry"). */
    suspend fun repush(me: String, uuids: Collection<String>) {
        uuids.forEach { uuid -> byUuid(me, uuid)?.let { FamilySync.pushTransaction(appContext, it) } }
    }

    suspend fun suggestCategory(me: String, counterparty: String?, excludeId: Long): String? =
        counterparty?.takeIf { it.isNotBlank() }?.let { dao.lastCategoryFor(me, it, excludeId) }

    suspend fun possibleDuplicateOf(me: String, txn: TransactionEntity): TransactionEntity? {
        val window = Matching.DUPLICATE_WINDOW_DAYS * Matching.DAY_MS
        val similar = dao.similar(me, txn.amountPaise, txn.type, txn.timestamp - window, txn.timestamp + window, txn.id)
        return Matching.possibleDuplicate(txn, similar)
    }

    /** Entries, budgets and bills logged before sign-in now belong to the signed-in person. */
    suspend fun claimLocalEntries(me: String) = db.withTransaction {
        dao.reassign(LOCAL_USER_ID, me)
        budgetDao.reassign(LOCAL_USER_ID, me)
        commitmentDao.reassign(LOCAL_USER_ID, me)
    }

    // ---------- Writing transactions ----------

    /**
     * Inserts (id == 0) or updates an entry, recording who changed what, and shares it with the
     * family when it is family-visible. Returns the saved entry.
     */
    suspend fun save(txn: TransactionEntity, me: String, myName: String): TransactionEntity {
        val fam = family(me)
        val now = System.currentTimeMillis()
        val canShare = fam != null && FamilyPermissions.canShareEntries(fam.role)
        val isNew = txn.id == 0L
        val before = if (isNew) null else dao.get(txn.id, me, fam?.familyId)

        // Viewers' entries, and anything marked private, stay on this account only.
        val visibility = if (fam != null && !canShare) Visibility.PRIVATE else txn.visibility
        val familyId = if (canShare && visibility == Visibility.FAMILY) fam!!.familyId else null
        val action = if (isNew) History.CREATED else History.EDITED
        val detail = if (before == null) "" else History.describeChange(before, txn.copy(visibility = visibility))

        val saved = txn.copy(
            userId = before?.userId ?: me,
            createdBy = before?.createdBy ?: txn.createdBy ?: me,
            updatedBy = me,
            updatedAt = now,
            visibility = visibility,
            familyId = familyId,
            history = History.append(before?.history ?: txn.history, HistoryEntry(now, me, myName, action, detail)),
        )
        val id = if (isNew) dao.insert(saved) else {
            dao.update(saved)
            saved.id
        }
        val result = saved.copy(id = id)

        if (familyId != null) FamilySync.pushTransaction(appContext, result)
        // Was shared, now private: remove it from the other phones.
        if (before?.familyId != null && familyId == null) FamilySync.pushUnshare(appContext, result, before.familyId)
        return result
    }

    /** Moves an entry to "Recently deleted" (restorable for 30 days). */
    suspend fun softDelete(id: Long, me: String, myName: String): TransactionEntity? {
        val txn = dao.get(id, me, family(me)?.familyId) ?: return null
        val now = System.currentTimeMillis()
        val deleted = txn.copy(
            deletedAt = now, updatedAt = now, updatedBy = me,
            history = History.append(txn.history, HistoryEntry(now, me, myName, History.DELETED, "")),
        )
        dao.update(deleted)
        FamilySync.pushTransaction(appContext, deleted)
        return deleted
    }

    suspend fun restore(id: Long, me: String, myName: String) {
        val txn = dao.get(id, me, family(me)?.familyId) ?: return
        val now = System.currentTimeMillis()
        val restored = txn.copy(
            deletedAt = null, updatedAt = now, updatedBy = me,
            history = History.append(txn.history, HistoryEntry(now, me, myName, History.RESTORED, "")),
        )
        dao.update(restored)
        FamilySync.pushTransaction(appContext, restored)
    }

    /** Deleted entries are kept 30 days, then removed for good. */
    /** Entries deleted over 30 days ago go for good, and so do their receipt photos. */
    suspend fun purgeOldDeleted() {
        val before = System.currentTimeMillis() - 30L * Matching.DAY_MS
        dao.receiptsDeletedBefore(before).forEach { Receipts.delete(appContext, it) }
        dao.purgeDeletedBefore(before)
    }

    // ---------- SMS ----------

    /**
     * Logs a parsed SMS under whoever is signed in on this phone, in one database transaction:
     *  1. never twice for the same SMS / UPI reference;
     *  2. if it matches a bill or recurring income due around now, it is filed under that bill and
     *     the bill's due date moves forward (no separate "Mark paid" needed);
     *  3. otherwise it waits in "Needs details" with no category (refunds are pre-filled as "Refund").
     * Returns null if this SMS was already logged.
     */
    suspend fun logFromSms(sender: String, body: String, timestamp: Long, parsed: ParsedSms): SmsLogResult? {
        val me = currentUserId()
        val fam = family(me)
        val owner = planningOwner(me)
        val now = System.currentTimeMillis()
        val isRefund = parsed.type == TxnType.CREDIT && Regex("""\b(refund|refunded|reversed|reversal)\b""", RegexOption.IGNORE_CASE).containsMatchIn(body)
        val canShare = fam != null && FamilyPermissions.canShareEntries(fam.role)

        var base = TransactionEntity(
            userId = me,
            amountPaise = parsed.amountPaise,
            type = parsed.type,
            method = parsed.method,
            timestamp = timestamp,
            counterparty = parsed.counterparty,
            accountLast4 = parsed.accountLast4,
            reference = parsed.reference,
            source = TxnSource.SMS,
            status = TxnStatus.PENDING_DETAILS,
            dedupeKey = parsed.reference?.let { "ref:$it" } ?: ("sms:" + sha256(sender.uppercase() + "|" + body)),
            category = if (isRefund) Totals.REFUND else "",
            createdBy = me,
            updatedBy = me,
            updatedAt = now,
            familyId = if (canShare) fam!!.familyId else null,
            visibility = if (fam != null && !canShare) Visibility.PRIVATE else Visibility.FAMILY,
            history = History.append("[]", HistoryEntry(now, me, "Bank SMS", History.CREATED, "")),
        )

        var matched: CommitmentEntity? = null
        var remembered: String? = null
        var payback: TransactionEntity? = null
        val saved = db.withTransaction {
            if (!isRefund) {
                matched = Matching.billFor(parsed.amountPaise, parsed.type, timestamp, commitmentDao.activeWithAmount(owner, parsed.type, parsed.amountPaise))
            }
            matched?.let { bill ->
                base = base.copy(
                    category = bill.category,
                    note = bill.title,
                    status = TxnStatus.COMPLETE,
                    commitmentUuid = bill.uuid,
                    history = History.append(base.history, HistoryEntry(now, me, "Bank SMS", History.MATCHED, bill.title)),
                )
            }
            // Same Wi-Fi provider / OTT / insurer as the last two times: fill the category in.
            val merchant = parsed.counterparty?.takeIf { it.isNotBlank() }
            if (matched == null && !isRefund && merchant != null) {
                remembered = Matching.rememberedCategory(dao.recentCategoriesFor(me, merchant, parsed.type))
                remembered?.let { cat ->
                    base = base.copy(
                        category = cat,
                        status = TxnStatus.COMPLETE,
                        history = History.append(base.history, HistoryEntry(now, me, "Bank SMS", History.EDITED, "category $cat (same as last time)")),
                    )
                }
            }
            // Money in from someone who owes me: suggest "Paid back to me", linked to that expense.
            // It stays in "Needs details" so the person confirms it.
            if (matched == null && remembered == null && !isRefund && parsed.type == TxnType.CREDIT) {
                payback = Matching.paybackFor(parsed.counterparty, parsed.amountPaise, Totals.owedToMe(dao.listOwedAndPaybacks(me)))
                payback?.let { original ->
                    base = base.copy(
                        category = Categories.PAID_BACK,
                        refundOf = original.uuid,
                        note = "Paid back: " + original.note.ifBlank { Categories.resolve(original.category) },
                    )
                }
            }
            val id = dao.insert(base)
            if (id <= 0) return@withTransaction null
            matched?.let { bill -> commitmentDao.update(advance(bill, timestamp)) }
            base.copy(id = id)
        } ?: return null

        val bill = matched
        if (bill != null) {
            FamilySync.pushPaid(appContext, saved, advance(bill, timestamp))
        } else {
            FamilySync.pushTransaction(appContext, saved)
        }
        val duplicate = if (bill == null) possibleDuplicateOf(me, saved) else null
        return SmsLogResult(saved, bill, duplicate, remembered, payback)
    }

    // ---------- Budgets ----------

    fun observeBudgets(owner: String) = budgetDao.observe(owner)

    suspend fun setBudget(owner: String, category: String, limitPaise: Long) {
        val budget = BudgetEntity(userId = owner, category = category, limitPaise = limitPaise)
        budgetDao.upsert(budget)
        FamilySync.pushBudget(appContext, budget)
    }

    suspend fun deleteBudget(budget: BudgetEntity) {
        budgetDao.delete(budget.id, budget.userId)
        FamilySync.deleteBudget(appContext, budget.userId, budget.category)
    }

    // ---------- Bills and recurring income ----------

    fun observeCommitments(owner: String) = commitmentDao.observeActive(owner)
    suspend fun listCommitments(owner: String) = commitmentDao.list(owner)
    suspend fun dueBefore(owner: String, before: Long) = commitmentDao.dueBefore(owner, before)

    suspend fun saveCommitment(c: CommitmentEntity): CommitmentEntity {
        val stamped = c.copy(updatedAt = System.currentTimeMillis())
        val saved = if (stamped.id == 0L) stamped.copy(id = commitmentDao.insert(stamped)) else {
            commitmentDao.update(stamped)
            stamped
        }
        FamilySync.pushCommitment(appContext, saved)
        return saved
    }

    suspend fun deleteCommitment(c: CommitmentEntity) {
        commitmentDao.delete(c.id, c.userId)
        FamilySync.deleteCommitment(appContext, c)
    }

    private fun advance(c: CommitmentEntity, paidAt: Long): CommitmentEntity {
        val remaining = c.remainingCount?.minus(1)
        return c.copy(
            nextDue = Frequency.next(c.nextDue, c.frequency),
            remainingCount = remaining,
            active = remaining == null || remaining > 0,
            lastPaidAt = paidAt,
            updatedAt = System.currentTimeMillis(),
        )
    }

    /**
     * "Mark paid" (bills) or "Mark received" (income), atomically: the payment is logged and the
     * due date moves forward in ONE database transaction. If a matching bank SMS already logged this
     * payment, that entry is used instead of creating a second one.
     * Throws [AlreadyPaidException] if the due date already moved (double tap or another phone).
     */
    suspend fun markPaid(c: CommitmentEntity, me: String, myName: String, paidAt: Long): TransactionEntity {
        val fam = family(me)
        val canShare = fam != null && FamilyPermissions.canShareEntries(fam.role)
        val now = System.currentTimeMillis()
        var advanced: CommitmentEntity? = null

        val txn = db.withTransaction {
            val current = commitmentDao.get(c.id) ?: throw AlreadyPaidException()
            if (current.nextDue != c.nextDue || !current.active) throw AlreadyPaidException()

            val window = 5 * Matching.DAY_MS
            val smsCopy = dao.similar(me, current.amountPaise, current.type, paidAt - window, paidAt + Matching.DAY_MS, 0)
                .firstOrNull { it.source == TxnSource.SMS && it.status == TxnStatus.PENDING_DETAILS && it.commitmentUuid == null }

            val entry = if (smsCopy != null) {
                smsCopy.copy(
                    category = current.category,
                    note = smsCopy.note.ifBlank { current.title },
                    status = TxnStatus.COMPLETE,
                    commitmentUuid = current.uuid,
                    updatedBy = me,
                    updatedAt = now,
                    history = History.append(smsCopy.history, HistoryEntry(now, me, myName, History.MATCHED, current.title)),
                ).also { dao.update(it) }
            } else {
                val fresh = TransactionEntity(
                    userId = me,
                    amountPaise = current.amountPaise,
                    type = current.type,
                    method = current.method,
                    timestamp = paidAt,
                    note = current.title,
                    counterparty = current.lender,
                    category = current.category,
                    status = TxnStatus.COMPLETE,
                    source = TxnSource.BILL,
                    commitmentUuid = current.uuid,
                    createdBy = me,
                    updatedBy = me,
                    updatedAt = now,
                    familyId = if (canShare) fam!!.familyId else null,
                    visibility = if (fam != null && !canShare) Visibility.PRIVATE else Visibility.FAMILY,
                    history = History.append("[]", HistoryEntry(now, me, myName, History.CREATED, current.title)),
                )
                fresh.copy(id = dao.insert(fresh))
            }
            advanced = advance(current, paidAt).also { commitmentDao.update(it) }
            entry
        }
        advanced?.let { FamilySync.pushPaid(appContext, txn, it) }
        return txn
    }

    // ---------- Account deletion ----------

    /** Removes everything this account stored on this phone. */
    suspend fun deleteAllLocalData(me: String) = db.withTransaction {
        dao.receiptsOwned(me).forEach { Receipts.delete(appContext, it) }
        dao.deleteAllOwned(me)
        budgetDao.deleteAll(me)
        commitmentDao.deleteAll(me)
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
