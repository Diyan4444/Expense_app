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

package app.project.expenseapp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.project.expenseapp.family.InviteLinks
import app.project.expenseapp.notify.Notifications
import app.project.expenseapp.security.AppLock
import app.project.expenseapp.ui.AppRoot
import app.project.expenseapp.ui.LoadingScene
import app.project.expenseapp.ui.LockScreen
import app.project.expenseapp.ui.MainViewModel
import app.project.expenseapp.ui.theme.ExpenseTheme
import app.project.expenseapp.ui.theme.ThemeSettings
import app.project.expenseapp.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** FragmentActivity (a ComponentActivity) because the fingerprint prompt needs it. */
class MainActivity : FragmentActivity() {

    /** Screen to open ("edit/12", "report", "bills"), set when the app is launched from a notification or quick add. */
    private val openRoute = MutableStateFlow<String?>(null)
    private val locked = MutableStateFlow(false)

    /** The branded loading scene, shown once per app start. */
    private val intro = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.load(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readOpenRequest(intent)
        if (!introShownThisProcess) {
            introShownThisProcess = true
            intro.value = true
            lifecycleScope.launch {
                delay(INTRO_MS)
                intro.value = false
            }
        }
        setContent {
            val showIntro by intro.collectAsStateWithLifecycle()
            val dark = isAppInDarkTheme() || showIntro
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
                Crossfade(targetState = showIntro, animationSpec = tween(450), label = "intro") { introVisible ->
                    if (introVisible) LoadingScene() else MainContent(isLocked)
                }
            }
        }
    }

    @Composable
    private fun MainContent(isLocked: Boolean) {
        if (isLocked) {
            LaunchedEffect(Unit) { unlock() }
            LockScreen(onUnlock = ::unlock)
        } else {
            val vm: MainViewModel = viewModel()
            AppRoot(vm, openRoute) { openRoute.value = null }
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
        val screen = intent?.getStringExtra(Notifications.EXTRA_OPEN_SCREEN)
        when {
            id > 0 -> openRoute.value = "edit/$id"
            screen == Notifications.SCREEN_REPORT -> openRoute.value = "report"
            screen == Notifications.SCREEN_BILLS -> openRoute.value = "bills"
            screen == Notifications.SCREEN_INSIGHTS -> openRoute.value = "insights"
        }
        // Invite link (https://<project>.web.app/join/CODE or familyexpenses://join/CODE):
        // keep the code until the person is signed in; AppRoot then offers to join.
        InviteLinks.codeFrom(intent?.data)?.let { code ->
            InviteLinks.setPending(this, code)
            openRoute.value = "family"
            intent?.data = null
        }
        intent?.removeExtra(Notifications.EXTRA_OPEN_TXN_ID)
        intent?.removeExtra(Notifications.EXTRA_OPEN_SCREEN)
    }

    private companion object {
        // Kept for the whole process so rotating the screen doesn't ask again.
        var unlockedThisProcess = false
        var introShownThisProcess = false
        const val INTRO_MS = 1600L
        var lastStoppedAt: Long? = null
    }
}
