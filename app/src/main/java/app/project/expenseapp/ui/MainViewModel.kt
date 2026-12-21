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

package app.project.expenseapp.ui

import kotlinx.coroutines.flow.first
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.project.expenseapp.auth.AuthError
import app.project.expenseapp.auth.AuthRepository
import app.project.expenseapp.data.AlreadyPaidException
import app.project.expenseapp.data.BackupManager
import app.project.expenseapp.data.BudgetEntity
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TransactionRepository
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.data.Categories
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.family.FamilyError
import app.project.expenseapp.family.FamilyMember
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.FamilyPrefs
import app.project.expenseapp.family.FamilyRepository
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.family.FamilySync
import app.project.expenseapp.family.InviteLinks
import app.project.expenseapp.family.SharePast
import app.project.expenseapp.util.UpdateCheck
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AuthUiState(val busy: Boolean = false, val error: String? = null, val info: String? = null)

/** A snackbar message, optionally with an action such as "Undo". */
data class UiMessage(val text: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

enum class Scope { MINE, FAMILY }

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val auth = AuthRepository(app)
    private val repo = TransactionRepository(app)
    private val backup = BackupManager(app)
    private val familyRepo = FamilyRepository()

    val user: StateFlow<FirebaseUser?> =
        auth.userChanges().stateIn(viewModelScope, SharingStarted.Eagerly, auth.currentUser)

    /** Bumped after reload() so the "verify your email" screen re-checks. */
    private val _verifiedTick = MutableStateFlow(0)
    val verifiedTick: StateFlow<Int> = _verifiedTick.asStateFlow()

    private val _authUi = MutableStateFlow(AuthUiState())
    val authUi: StateFlow<AuthUiState> = _authUi.asStateFlow()

    /** Which tab the Pending screen opens on: 0 = needs details, 1 = bills & income. */
    val pendingTab = MutableStateFlow(0)

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()
    fun consumeMessage() { _message.value = null }
    private fun say(text: String) { _message.value = UiMessage(text) }
    fun showMessage(text: String) = say(text)

    /** True while a save / mark-paid is running, so a double tap can't create two entries. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    // ---------- Family ----------

    val family: StateFlow<FamilyState> = user
        .flatMapLatest { u -> if (u == null) flowOf(FamilyState.None) else familyRepo.state(u) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FamilyState.Loading)

    private val activeFamily get() = family.value as? FamilyState.Active

    val scope = MutableStateFlow(Scope.MINE)

    // ---------- Data ----------

    val myTransactions: StateFlow<List<TransactionEntity>> = user
        .flatMapLatest { u -> if (u == null) flowOf(emptyList()) else repo.observeMine(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val familyTransactions: StateFlow<List<TransactionEntity>> = family
        .flatMapLatest { f -> if (f is FamilyState.Active) repo.observeFamily(f.familyId) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What Home and Insights show: mine, or the whole family's. */
    val shownTransactions: StateFlow<List<TransactionEntity>> =
        combine(scope, family, myTransactions, familyTransactions) { s, f, mine, fam ->
            if (s == Scope.FAMILY && f is FamilyState.Active) fam else mine
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Entries budgets are measured against: the family's when in one. */
    val budgetTransactions: StateFlow<List<TransactionEntity>> =
        combine(family, myTransactions, familyTransactions) { f, mine, fam -> if (f is FamilyState.Active) fam else mine }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingTransactions: StateFlow<List<TransactionEntity>> = user
        .flatMapLatest { u -> if (u == null) flowOf(emptyList()) else repo.observePending(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deletedTransactions: StateFlow<List<TransactionEntity>> = user
        .flatMapLatest { u -> if (u == null) flowOf(emptyList()) else repo.observeDeleted(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Budgets and bills belong to the family when in one, otherwise to this account. */
    private val planningOwner = combine(user, family) { u, f ->
        when {
            u == null -> null
            f is FamilyState.Active -> FamilyPrefs.ownerKey(f.familyId)
            else -> u.uid
        }
    }

    val budgets: StateFlow<List<BudgetEntity>> = planningOwner
        .flatMapLatest { o -> if (o == null) flowOf(emptyList()) else repo.observeBudgets(o) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val commitments: StateFlow<List<CommitmentEntity>> = planningOwner
        .flatMapLatest { o -> if (o == null) flowOf(emptyList()) else repo.observeCommitments(o) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---------- Search ----------

    private val searchPrefs = app.getSharedPreferences("search", Context.MODE_PRIVATE)
    private val _recentSearches = MutableStateFlow(
        searchPrefs.getString("recent", "").orEmpty().split('\n').filter { it.isNotBlank() },
    )
    /** Last searches, newest first (at most 6). */
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun rememberSearch(query: String) {
        val q = query.trim()
        if (q.length < 2) return
        val updated = (listOf(q) + _recentSearches.value.filterNot { it.equals(q, ignoreCase = true) }).take(6)
        _recentSearches.value = updated
        searchPrefs.edit().putString("recent", updated.joinToString("\n")).apply()
    }

    fun clearSearches() {
        _recentSearches.value = emptyList()
        searchPrefs.edit().remove("recent").apply()
    }

    /** Entries the family server refused; shown on Home with a Retry button. */
    val unsynced: StateFlow<Set<String>> = FamilySync.unsynced

    fun retrySync() {
        val uid = uid() ?: return
        val ids = unsynced.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.repush(uid, ids)
            say("Trying again…")
        }
    }

    // ---------- Update check ----------

    private val _update = MutableStateFlow<UpdateCheck.Update?>(null)
    /** A newer version on GitHub Releases, if there is one. */
    val update: StateFlow<UpdateCheck.Update?> = _update.asStateFlow()

    init {
        viewModelScope.launch {
            val current = runCatching {
                app.packageManager.getPackageInfo(app.packageName, 0).versionName
            }.getOrNull() ?: return@launch
            _update.value = UpdateCheck.newer(app, current)
        }
    }

    fun dismissUpdate() { _update.value = null }

    // ---------- Hide amounts ----------

    private val _hideAmounts = MutableStateFlow(searchPrefs.getBoolean("hide_amounts", false))
    /** Money figures on Home, cards and charts are masked while this is on. */
    val hideAmounts: StateFlow<Boolean> = _hideAmounts.asStateFlow()

    fun toggleHideAmounts() {
        val on = !_hideAmounts.value
        _hideAmounts.value = on
        searchPrefs.edit().putBoolean("hide_amounts", on).apply()
    }

    // ---------- First-run tour ----------

    private val _showTour = MutableStateFlow(!searchPrefs.getBoolean("tour_done", false))
    /** True until the tour has been finished or skipped once. */
    val showTour: StateFlow<Boolean> = _showTour.asStateFlow()

    fun finishTour() {
        _showTour.value = false
        searchPrefs.edit().putBoolean("tour_done", true).apply()
    }

    fun replayTour() { _showTour.value = true }

    // ---------- Home notices the user closed ----------

    private val _dismissedBanners = MutableStateFlow(searchPrefs.getStringSet("dismissed_banners", null).orEmpty().toSet())
    val dismissedBanners: StateFlow<Set<String>> = _dismissedBanners.asStateFlow()

    fun dismissBanner(key: String) {
        val next = _dismissedBanners.value + key
        _dismissedBanners.value = next
        searchPrefs.edit().putStringSet("dismissed_banners", next).apply()
    }

    /** Entries I paid for someone, with how much is still owed (oldest first). */
    val owedToMe: StateFlow<List<Pair<TransactionEntity, Long>>> = myTransactions
        .map { Totals.owedToMe(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** uid -> display name, for "Paid by" and per-member charts. */
    val memberNames: StateFlow<Map<String, String>> = family
        .map { f -> if (f is FamilyState.Active) f.members.associate { it.uid to it.displayName } else emptyMap() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        viewModelScope.launch {
            user.collect { u ->
                if (u != null) {
                    repo.claimLocalEntries(u.uid)
                    runCatching { familyRepo.ensureUserDoc(u) }
                    repo.purgeOldDeleted()
                }
            }
        }
        // Keep the saved family, and the sync, in step with the live family state.
        viewModelScope.launch {
            var lastFamily: FamilyPrefs.Current? = FamilyPrefs.current(getApplication<Application>())
            family.collect { f ->
                val app = getApplication<Application>()
                val u = user.value
                when (f) {
                    is FamilyState.Active -> {
                        if (u == null) return@collect
                        val now = FamilyPrefs.Current(f.familyId, f.me.role, u.uid)
                        FamilyPrefs.set(app, now)
                        FamilySync.start(app, f.familyId, u.uid, f.me.role)
                        lastFamily = now
                    }
                    FamilyState.None, is FamilyState.Pending -> {
                        val previous = lastFamily
                        if (previous != null) {
                            FamilySync.detach(app, previous.familyId, previous.myUid)
                            FamilyPrefs.set(app, null)
                            lastFamily = null
                            scope.value = Scope.MINE
                        }
                    }
                    FamilyState.Loading -> Unit
                }
            }
        }
    }

    val googleAvailable: Boolean get() = auth.googleWebClientId() != null

    /** Reads the freshest user object, since reload() may not trigger the auth-state listener. */
    fun needsEmailVerificationNow(): Boolean = auth.currentUser?.let { auth.needsEmailVerification(it) } ?: false

    private fun uid(): String? = user.value?.uid
    private fun myName(): String = user.value?.let { familyRepo.displayNameOf(it) } ?: "Me"

    // ---------- Auth ----------

    fun signIn(email: String, password: String) = runAuth { auth.signIn(email, password) }

    fun signUp(email: String, password: String) = runAuth(
        info = "Account created. We sent a verification link to $email.",
    ) { auth.signUp(email, password) }

    fun signInWithGoogle(activityContext: Context) = runAuth { auth.signInWithGoogle(activityContext) }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _authUi.value = AuthUiState(error = "Type your email first, then tap Forgot password.")
            return
        }
        runAuth(info = "Password reset link sent to $email.") { auth.sendPasswordReset(email) }
    }

    fun resendVerification() = runAuth(info = "Verification email sent again.") { auth.resendVerification() }

    fun checkVerified() = runAuth {
        val refreshed = auth.refreshUser()
        _verifiedTick.value++
        if (refreshed != null && auth.needsEmailVerification(refreshed)) {
            throw AuthError("Not verified yet. Open the link in the email, then try again.")
        }
    }

    fun signOut() {
        viewModelScope.launch {
            FamilySync.stop()
            FamilyPrefs.set(getApplication<Application>(), null)
            auth.signOut()
        }
    }

    fun clearAuthMessage() {
        _authUi.value = _authUi.value.copy(error = null, info = null)
    }

    private fun runAuth(info: String? = null, block: suspend () -> Unit) {
        if (_authUi.value.busy) return
        _authUi.value = AuthUiState(busy = true)
        viewModelScope.launch {
            _authUi.value = try {
                block()
                AuthUiState(info = info)
            } catch (e: AuthError) {
                AuthUiState(error = e.message)
            } catch (e: Exception) {
                AuthUiState(error = e.message ?: "Something went wrong.")
            }
        }
    }

    /**
     * Deletes the account: leaves (or, if alone, deletes) the family, removes this account's data
     * from this phone and Firestore, then deletes the sign-in. An owner with other members must hand
     * over ownership first.
     */
    fun deleteAccount(onDone: () -> Unit) {
        val u = user.value ?: return
        guarded {
            try {
                val fam = activeFamily
                when {
                    fam != null && fam.me.role == app.project.expenseapp.family.Role.OWNER && fam.activeMembers.size > 1 ->
                        throw FamilyError("You own a family with other members. Make someone else the owner in Family first.")
                    fam != null && fam.me.role == app.project.expenseapp.family.Role.OWNER -> familyRepo.deleteFamily(u, fam)
                    fam != null -> familyRepo.leave(u, fam)
                    family.value is FamilyState.Pending -> familyRepo.cancelRequest(u, (family.value as FamilyState.Pending).familyId)
                }
                runCatching { familyRepo.deleteUserDoc(u.uid) }
                FamilySync.stop()
                FamilyPrefs.set(getApplication<Application>(), null)
                repo.deleteAllLocalData(u.uid)
                auth.deleteSignInAccount()
                onDone()
            } catch (e: AuthError) {
                say(e.message ?: "Couldn't delete the account.")
            } catch (e: FamilyError) {
                say(e.message ?: "Couldn't delete the account.")
            }
        }
    }

    // ---------- Transactions ----------

    suspend fun load(id: Long): TransactionEntity? {
        val uid = uid() ?: return null
        return repo.get(id, uid)
    }

    suspend fun suggestCategory(txn: TransactionEntity): String? {
        val uid = uid() ?: return null
        return repo.suggestCategory(uid, txn.counterparty, txn.id)
    }

    suspend fun possibleDuplicate(txn: TransactionEntity): TransactionEntity? {
        val uid = uid() ?: return null
        return repo.possibleDuplicateOf(uid, txn)
    }

    suspend fun recentExpenses(): List<TransactionEntity> {
        val uid = uid() ?: return emptyList()
        return repo.recentExpenses(uid, System.currentTimeMillis() - 120L * 24 * 60 * 60 * 1000)
    }

    suspend fun byUuid(uuid: String): TransactionEntity? {
        val uid = uid() ?: return null
        return repo.byUuid(uid, uuid)
    }

    /** "Got it back": logs the money coming back, linked to the expense, so it leaves "Owed to you". */
    fun settleOwed(original: TransactionEntity, amountPaise: Long, method: String) {
        val uid = uid() ?: return
        if (amountPaise <= 0) return
        guarded {
            repo.save(
                TransactionEntity(
                    userId = uid,
                    amountPaise = amountPaise,
                    type = TxnType.CREDIT,
                    method = method,
                    timestamp = System.currentTimeMillis(),
                    category = Categories.PAID_BACK,
                    refundOf = original.uuid,
                    counterparty = original.owedBy,
                    note = "Paid back: " + original.note.ifBlank { Categories.resolve(original.category) },
                    status = TxnStatus.COMPLETE,
                    visibility = original.visibility,
                ),
                uid,
                myName(),
            )
            say("Marked as paid back")
        }
    }

    /** Can this account edit [txn]? Its own entries always; others' only as owner/admin. */
    fun canEdit(txn: TransactionEntity): Boolean {
        val me = uid() ?: return false
        val fam = activeFamily ?: return txn.userId == me
        val isCreator = (txn.createdBy ?: txn.userId) == me
        return if (txn.familyId == null) txn.userId == me else app.project.expenseapp.family.FamilyPermissions.canEditEntry(fam.me.role, isCreator)
    }

    /**
     * Saves the entry. If [repeat] is a [Frequency], also creates a recurring bill (expense) or
     * expected income (income) whose next date is one period after this entry.
     */
    /**
     * After a payment gets a category, offer to give the same category to the other payments to
     * the same person or shop that are still waiting for one.
     */
    private suspend fun offerSameCategory(txn: TransactionEntity, uid: String) {
        val who = txn.counterparty?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (txn.category.isBlank() || txn.status != TxnStatus.COMPLETE) return
        val same = repo.observePending(uid).first().filter {
            it.id != txn.id && it.type == txn.type && it.counterparty?.trim().equals(who, ignoreCase = true)
        }
        if (same.isEmpty()) return
        val n = same.size
        _message.value = UiMessage("Also file $n other payment${if (n == 1) "" else "s"} to $who as ${txn.category}?", "Apply") {
            viewModelScope.launch {
                same.forEach { repo.save(it.copy(category = txn.category, status = TxnStatus.COMPLETE), uid, myName()) }
                say("$n more payment${if (n == 1) "" else "s"} filed as ${txn.category}")
            }
        }
    }

    fun save(txn: TransactionEntity, repeat: String? = null, onDone: () -> Unit) {
        val uid = uid() ?: return
        guarded {
            repo.save(txn, uid, myName())
            if (repeat != null) {
                repo.saveCommitment(
                    CommitmentEntity(
                        userId = repo.planningOwner(uid),
                        title = txn.note.ifBlank { txn.counterparty ?: txn.category },
                        category = txn.category,
                        amountPaise = txn.amountPaise,
                        method = txn.method,
                        frequency = repeat,
                        nextDue = Frequency.next(txn.timestamp, repeat),
                        lender = txn.counterparty,
                        lastPaidAt = txn.timestamp,
                        type = txn.type,
                        subscription = txn.type == TxnType.DEBIT && app.project.expenseapp.data.Categories.resolve(txn.category) == "Entertainment",
                    ),
                )
                say(if (txn.type == TxnType.DEBIT) "Saved. Next payment added under Bills." else "Saved. Next one added under Expected income.")
            } else {
                offerSameCategory(txn, uid)
            }
            onDone()
        }
    }

    /** "Not an expense": hidden from every total and list, so say so and offer Undo. */
    fun markNotExpense(ignored: app.project.expenseapp.data.TransactionEntity, before: app.project.expenseapp.data.TransactionEntity, onDone: () -> Unit) {
        val uid = uid() ?: return
        guarded {
            repo.save(ignored, uid, myName())
            onDone()
            _message.value = UiMessage("Marked as not an expense. It is not counted anywhere.", "Undo") {
                viewModelScope.launch { repo.save(before, uid, myName()) }
            }
        }
    }

    /** Moves to "Recently deleted" and offers Undo. */
    fun delete(id: Long, onDone: () -> Unit) {
        val uid = uid() ?: return
        guarded {
            repo.softDelete(id, uid, myName())
            onDone()
            _message.value = UiMessage("Entry deleted", "Undo") { restore(id) }
        }
    }

    fun restore(id: Long) {
        val uid = uid() ?: return
        viewModelScope.launch {
            repo.restore(id, uid, myName())
            say("Entry restored")
        }
    }

    // ---------- Budgets ----------

    fun setBudget(category: String, limitPaise: Long) {
        val uid = uid() ?: return
        viewModelScope.launch {
            repo.setBudget(repo.planningOwner(uid), category, limitPaise)
            say("Budget saved")
        }
    }

    /** Deletes at once, with Undo in the snackbar (puts the same budget back). */
    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repo.deleteBudget(budget)
            _message.value = UiMessage("Budget deleted", "Undo") {
                viewModelScope.launch { repo.setBudget(budget.userId, budget.category, budget.limitPaise) }
            }
        }
    }

    // ---------- Bills and recurring income ----------

    fun saveCommitment(c: CommitmentEntity) {
        val uid = uid() ?: return
        viewModelScope.launch {
            repo.saveCommitment(if (c.id == 0L) c.copy(userId = repo.planningOwner(uid)) else c)
            say("Saved")
        }
    }

    /** Deletes at once, with Undo in the snackbar (saves the same bill or income again). */
    fun deleteCommitment(c: CommitmentEntity) {
        viewModelScope.launch {
            repo.deleteCommitment(c)
            _message.value = UiMessage("${c.title} deleted", "Undo") {
                viewModelScope.launch { repo.saveCommitment(c.copy(id = 0L)) }
            }
        }
    }

    fun markPaid(c: CommitmentEntity) {
        val uid = uid() ?: return
        guarded {
            try {
                repo.markPaid(c, uid, myName(), System.currentTimeMillis())
                say(if (c.type == TxnType.DEBIT) "${c.title} marked as paid" else "${c.title} marked as received")
            } catch (e: AlreadyPaidException) {
                say("${c.title} was already marked for this date.")
            }
        }
    }

    // ---------- Family actions ----------

    fun createFamily(name: String) {
        FamilyPrefs.setSharePast(getApplication(), SharePast.ALL)
        familyAction("Family created") { u -> familyRepo.createFamily(u, name) }
    }

    /** Joins with a code; [sharePast] decides which earlier entries go to the family. */
    fun joinFamily(code: String, sharePast: String = SharePast.ALL) {
        val u = user.value ?: return
        FamilyPrefs.setSharePast(getApplication(), sharePast)
        // Cleared first: the family screen must not mistake this join for an old invite link.
        InviteLinks.setPending(getApplication(), null)
        guarded {
            try {
                val joinedNow = familyRepo.joinWithCode(u, code)
                say(if (joinedNow) "You joined the family" else "Request sent. An admin needs to approve it.")
            } catch (e: Exception) {
                say(e.message ?: "Something went wrong.")
            }
        }
    }

    /** Code from an invite link, waiting until this person can join. */
    val pendingInvite: StateFlow<String?> = InviteLinks.pending(app)
    fun dismissPendingInvite() = InviteLinks.setPending(getApplication(), null)

    /** Family name behind a code, or null if it doesn't work (shown before joining from a link). */
    suspend fun familyNameForCode(code: String): Result<String?> = runCatching { familyRepo.familyNameForCode(code) }

    /** Makes the family's permanent code if it doesn't exist yet (owners and admins only). */
    fun ensureInviteCode() {
        val u = user.value ?: return
        val f = activeFamily ?: return
        if (f.inviteCode != null || !FamilyPermissions.canInvite(f.me.role, 0)) return
        viewModelScope.launch {
            try {
                familyRepo.ensureInviteCode(u, f)
            } catch (e: Exception) {
                say(
                    "Couldn't make the family code (${e.message ?: "unknown error"}). " +
                        "If you just updated the app, publish the new firestore.rules in Firebase first.",
                )
            }
        }
    }

    fun resetInviteCode() = activeAction("New code made. The old code and links no longer work.") { u, f -> familyRepo.resetInviteCode(u, f) }
    fun setAutoApprove(on: Boolean) = activeAction(
        if (on) "People with the code now join at once" else "New requests now need approval",
    ) { _, f -> familyRepo.setAutoApprove(f, on) }
    fun cancelRequest() = familyAction("Request cancelled") { u ->
        (family.value as? FamilyState.Pending)?.let { familyRepo.cancelRequest(u, it.familyId) }
    }
    fun approve(m: FamilyMember) = activeAction("${m.displayName} joined the family") { _, f -> familyRepo.approve(f, m) }
    fun reject(m: FamilyMember) = activeAction("Request declined") { _, f -> familyRepo.reject(f, m) }
    fun setRole(m: FamilyMember, role: String) = activeAction("Role updated") { _, f -> familyRepo.setRole(f, m, role) }
    fun removeMember(m: FamilyMember) = activeAction("${m.displayName} removed") { _, f -> familyRepo.remove(f, m) }
    fun transferOwnership(m: FamilyMember) = activeAction("${m.displayName} is now the owner") { u, f -> familyRepo.transferOwnership(u, f, m) }
    fun renameFamily(name: String) = activeAction("Name updated") { _, f -> familyRepo.rename(f, name) }
    fun updateMyProfile(name: String, label: String) = activeAction("Profile updated") { u, f -> familyRepo.updateMyProfile(u, f, name, label) }
    fun leaveFamily() = activeAction("You left the family") { u, f -> familyRepo.leave(u, f) }
    fun deleteFamily() = activeAction("Family deleted") { u, f -> familyRepo.deleteFamily(u, f) }

    private fun familyAction(success: String, block: suspend (FirebaseUser) -> Unit) {
        val u = user.value ?: return
        guarded {
            try {
                block(u)
                say(success)
            } catch (e: FamilyError) {
                say(e.message ?: "Something went wrong.")
            } catch (e: Exception) {
                say(e.message ?: "Something went wrong.")
            }
        }
    }

    private fun activeAction(success: String, block: suspend (FirebaseUser, FamilyState.Active) -> Unit) {
        val f = activeFamily ?: return
        familyAction(success) { u -> block(u, f) }
    }

    // ---------- Backup ----------

    fun exportJson(uri: Uri) = runBackup { "Backup saved: ${backup.exportJson(uri, it)} entries" }
    fun exportCsv(uri: Uri) = runBackup { "Spreadsheet saved: ${backup.exportCsv(uri, it)} entries" }
    fun importJson(uri: Uri) = runBackup { me ->
        val r = backup.importJson(uri, me)
        "Restored ${r.transactions} entries, ${r.budgets} budgets, ${r.bills} bills"
    }

    private fun runBackup(block: suspend (String) -> String) {
        val uid = uid() ?: return
        viewModelScope.launch {
            val text = try {
                withContext(Dispatchers.IO) { block(uid) }
            } catch (e: Exception) {
                e.message ?: "Something went wrong."
            }
            say(text)
        }
    }

    /** Runs [block] unless another guarded action is still running (double-tap protection). */
    private fun guarded(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                _busy.value = false
            }
        }
    }
}
