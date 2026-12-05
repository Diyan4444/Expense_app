package app.project.expenseapp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.project.expenseapp.notify.Notifications
import app.project.expenseapp.ui.AppRoot
import app.project.expenseapp.ui.MainViewModel
import app.project.expenseapp.ui.theme.ExpenseTheme
import app.project.expenseapp.ui.theme.ThemeSettings
import app.project.expenseapp.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** Transaction to open, set when the app is launched from an "add details" notification. */
    private val openTxnId = MutableStateFlow<Long?>(null)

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
            ExpenseTheme(dark = dark) {
                val vm: MainViewModel = viewModel()
                AppRoot(vm, openTxnId) { openTxnId.value = null }
            }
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
}
