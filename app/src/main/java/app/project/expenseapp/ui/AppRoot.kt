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

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.project.expenseapp.ui.theme.Palette
import kotlinx.coroutines.flow.StateFlow

/** Signed out -> sign-in (Google); otherwise the app (after the first-run tour). */
@Composable
fun AppRoot(vm: MainViewModel, openRoute: StateFlow<String?>, onOpenHandled: () -> Unit) {
    val user by vm.user.collectAsStateWithLifecycle()

    val tour by vm.showTour.collectAsStateWithLifecycle()
    val stage = when {
        user == null -> 0 // sign in
        tour -> 1 // first-run tour
        else -> 2 // the app
    }
    // Sign-in, tour and app fade into each other instead of jumping.
    Crossfade(targetState = stage, animationSpec = tween(Motion.MEDIUM), label = "rootStage") { s ->
        when (s) {
            0 -> AuthScreen(vm)
            1 -> OnboardingTour(onDone = vm::finishTour)
            else -> MainShell(vm, openRoute, onOpenHandled)
        }
    }
}

private const val BUDGETS = "budgets"
private const val FAMILY = "family"
private const val DELETED = "deleted"
private const val REPORT = "report"
private const val ALL = "all"
private const val OWED = "owed"
private const val SETTLE = "settle"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MainShell(vm: MainViewModel, openRoute: StateFlow<String?>, onOpenHandled: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val pending by vm.pendingTransactions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resumeTick = rememberResumeTick()
    val setupMissing = remember(resumeTick) { !Permissions.hasSms(context) || !Permissions.hasNotifications(context) }
    val showBar = BottomTab.entries.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let { m ->
            vm.consumeMessage()
            val result = snackbar.showSnackbar(m.text, actionLabel = m.actionLabel, withDismissAction = m.actionLabel != null)
            if (result == SnackbarResult.ActionPerformed) m.action?.invoke()
        }
    }

    // Tapping a notification opens that transaction, the report or the bills list.
    val requested by openRoute.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        requested?.let {
            if (it == "bills") {
                vm.pendingTab.value = 1
                nav.switchTab(BottomTab.PENDING.route)
            } else if (it == BottomTab.INSIGHTS.route) {
                nav.switchTab(it)
            } else {
                nav.navigate(it) { launchSingleTop = true }
            }
            onOpenHandled()
        }
    }

    val hideAmounts by vm.hideAmounts.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedScope provides this, LocalHideAmounts provides hideAmounts) {
        NavHost(
            navController = nav,
            startDestination = BottomTab.HOME.route,
            // Tablets and phones in landscape: a centred column instead of lines stretched edge to edge.
            modifier = Modifier
                .fillMaxSize()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .statusBarsPadding(),
            enterTransition = { screenEnter() },
            exitTransition = { screenExit() },
            popEnterTransition = { screenPopEnter() },
            popExitTransition = { screenPopExit() },
        ) {
            composable(BottomTab.HOME.route) { Screen {
                HomeScreen(
                    vm = vm,
                    setupMissing = setupMissing,
                    onOpen = { nav.navigate("edit/$it") },
                    onSetup = { nav.switchTab(BottomTab.SETTINGS.route) },
                    onPending = {
                        vm.pendingTab.value = 0
                        nav.switchTab(BottomTab.PENDING.route)
                    },
                    onBills = {
                        vm.pendingTab.value = 1
                        nav.switchTab(BottomTab.PENDING.route)
                    },
                    onBudgets = { nav.navigate(BUDGETS) },
                    onInsights = { nav.switchTab(BottomTab.INSIGHTS.route) },
                    onAllTransactions = { nav.navigate(ALL) },
                    onReport = { nav.navigate(REPORT) },
                    onOwed = { nav.navigate(OWED) },
                    onSettle = { nav.navigate(SETTLE) },
                )
            } }
            composable(BottomTab.INSIGHTS.route) { Screen { InsightsScreen(vm, onReport = { nav.navigate(REPORT) }) } }
            composable(BottomTab.PENDING.route) { Screen { PendingScreen(vm) { nav.navigate("edit/$it") } } }
            composable(BottomTab.SETTINGS.route) {
                SettingsScreen(
                    vm,
                    onBudgets = { nav.navigate(BUDGETS) },
                    onFamily = { nav.navigate(FAMILY) },
                    onDeleted = { nav.navigate(DELETED) },
                )
            }
            composable(FAMILY) {
                Box(Modifier.navigationBarsPadding()) { FamilyScreen(vm) { nav.popBackStack() } }
            }
            composable(DELETED) {
                Box(Modifier.navigationBarsPadding()) { RecentlyDeletedScreen(vm) { nav.popBackStack() } }
            }
            composable(REPORT) {
                Box(Modifier.navigationBarsPadding()) { MonthlyReportScreen(vm) { nav.popBackStack() } }
            }
            composable(ALL) {
                Screen { Box(Modifier.navigationBarsPadding()) { AllTransactionsScreen(vm, onOpen = { nav.navigate("edit/$it") }) { nav.popBackStack() } } }
            }
            composable(OWED) {
                Box(Modifier.navigationBarsPadding()) { OwedScreen(vm, onOpen = { nav.navigate("edit/$it") }) { nav.popBackStack() } }
            }
            composable(SETTLE) {
                Box(Modifier.navigationBarsPadding()) { SettleScreen(vm) { nav.popBackStack() } }
            }
            composable(BUDGETS) {
                Box(Modifier.navigationBarsPadding()) { BudgetsScreen(vm) { nav.popBackStack() } }
            }
            composable(
                route = "edit/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                Screen { Box(Modifier.navigationBarsPadding()) { EditTransactionScreen(vm, id) { nav.popBackStack() } } }
            }
        }
        }
        }

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showBar) 96.dp else 16.dp),
        )

        // The bar slides away on inner screens and back on the tabs.
        AnimatedVisibility(
            visible = showBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate)) { it } + fadeIn(tween(Motion.SHORT)),
            exit = slideOutVertically(tween(Motion.SHORT, easing = Motion.EmphasizedAccelerate)) { it } + fadeOut(tween(Motion.SHORT)),
        ) {
            AppBottomBar(
                current = route,
                pendingCount = pending.size,
                onTab = { nav.switchTab(it.route) },
                onAdd = { nav.navigate("edit/0") },
            )
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Shown instead of the app while the app lock is on and not yet unlocked. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconTile(Icons.Rounded.Lock, Palette.Tangerine, size = 80.dp, circle = true)
        Spacer(Modifier.height(20.dp))
        Text("Family Expenses is locked", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Unlock with your fingerprint, face or phone PIN.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        GradientButton("Unlock", onClick = onUnlock, modifier = Modifier.fillMaxWidth())
    }
}
