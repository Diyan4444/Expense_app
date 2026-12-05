package app.project.expenseapp.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.project.expenseapp.auth.AuthError
import app.project.expenseapp.auth.AuthRepository
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TransactionRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(val busy: Boolean = false, val error: String? = null, val info: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val auth = AuthRepository(app)
    private val transactions = TransactionRepository(app)

    val user: StateFlow<FirebaseUser?> =
        auth.userChanges().stateIn(viewModelScope, SharingStarted.Eagerly, auth.currentUser)

    /** Bumped after reload() so the "verify your email" screen re-checks. */
    private val _verifiedTick = MutableStateFlow(0)
    val verifiedTick: StateFlow<Int> = _verifiedTick.asStateFlow()

    private val _authUi = MutableStateFlow(AuthUiState())
    val authUi: StateFlow<AuthUiState> = _authUi.asStateFlow()

    val allTransactions: StateFlow<List<TransactionEntity>> = user
        .flatMapLatest { u -> if (u == null) flowOf(emptyList()) else transactions.observeVisible(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingTransactions: StateFlow<List<TransactionEntity>> = user
        .flatMapLatest { u -> if (u == null) flowOf(emptyList()) else transactions.observePending(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Anything auto-logged from SMS before sign-in now belongs to the signed-in person.
        viewModelScope.launch {
            user.collect { u -> if (u != null) transactions.claimLocalEntries(u.uid) }
        }
    }

    val googleAvailable: Boolean get() = auth.googleWebClientId() != null

    /** Reads the freshest user object, since reload() may not trigger the auth-state listener. */
    fun needsEmailVerificationNow(): Boolean = auth.currentUser?.let { auth.needsEmailVerification(it) } ?: false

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
        viewModelScope.launch { auth.signOut() }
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

    // ---------- Transactions ----------

    suspend fun load(id: Long): TransactionEntity? {
        val uid = user.value?.uid ?: return null
        return transactions.get(id, uid)
    }

    fun save(txn: TransactionEntity, onDone: () -> Unit) {
        val uid = user.value?.uid ?: return
        viewModelScope.launch {
            transactions.save(txn.copy(userId = uid))
            onDone()
        }
    }

    fun delete(id: Long, onDone: () -> Unit) {
        val uid = user.value?.uid ?: return
        viewModelScope.launch {
            transactions.delete(id, uid)
            onDone()
        }
    }
}
