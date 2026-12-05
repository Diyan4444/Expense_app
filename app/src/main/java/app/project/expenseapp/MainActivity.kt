package app.project.expenseapp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.project.expenseapp.notify.Notifications
import app.project.expenseapp.security.AppLock
import app.project.expenseapp.ui.AppRoot
import app.project.expenseapp.ui.LockScreen
import app.project.expenseapp.ui.MainViewModel
import app.project.expenseapp.ui.theme.ExpenseTheme
import app.project.expenseapp.ui.theme.ThemeSettings
import app.project.expenseapp.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow

/** FragmentActivity (a ComponentActivity) because the fingerprint prompt needs it. */
class MainActivity : FragmentActivity() {

    /** Transaction to open, set when the app is launched from an "add details" notification. */
    private val openTxnId = MutableStateFlow<Long?>(null)
    private val locked = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.load(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readOpenRequest(intent)
        setContent {
            val dark = isAppInDarkTheme()
            // Status-bar icons follow the app's theme choice, not only the phone's.
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val isLocked by locked.collectAsStateWithLifecycle()
            ExpenseTheme(dark = dark) {
                if (isLocked) {
                    LaunchedEffect(Unit) { unlock() }
                    LockScreen(onUnlock = ::unlock)
                } else {
                    val vm: MainViewModel = viewModel()
                    AppRoot(vm, openTxnId) { openTxnId.value = null }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!AppLock.isEnabled(this) || !AppLock.isAvailable(this)) {
            locked.value = false
            return
        }
        val now = SystemClock.elapsedRealtime()
        val stoppedAt = lastStoppedAt
        if (!unlockedThisProcess || (stoppedAt != null && now - stoppedAt > AppLock.RELOCK_AFTER_MS)) {
            locked.value = true
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) lastStoppedAt = SystemClock.elapsedRealtime()
    }

    private fun unlock() {
        AppLock.prompt(this) {
            unlockedThisProcess = true
            lastStoppedAt = null
            locked.value = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readOpenRequest(intent)
    }

    private fun readOpenRequest(intent: Intent?) {
        val id = intent?.getLongExtra(Notifications.EXTRA_OPEN_TXN_ID, 0L) ?: 0L
        if (id > 0) {
            openTxnId.value = id
            intent?.removeExtra(Notifications.EXTRA_OPEN_TXN_ID)
        }
    }

    private companion object {
        // Kept for the whole process so rotating the screen doesn't ask again.
        var unlockedThisProcess = false
        var lastStoppedAt: Long? = null
    }
}
