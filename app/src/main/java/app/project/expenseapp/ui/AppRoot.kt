package app.project.expenseapp.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.StateFlow

/** Signed out -> sign-in; password account not verified -> verify email; otherwise the app. */
@Composable
fun AppRoot(vm: MainViewModel, openTxnId: StateFlow<Long?>, onOpenHandled: () -> Unit) {
    val user by vm.user.collectAsStateWithLifecycle()
    val verifiedTick by vm.verifiedTick.collectAsStateWithLifecycle()
    val needsVerification = remember(user, verifiedTick) { user != null && vm.needsEmailVerificationNow() }

    val current = user
    when {
        current == null -> AuthScreen(vm)
        needsVerification -> VerifyEmailScreen(vm, current.email ?: "your email")
        else -> MainShell(vm, openTxnId, onOpenHandled)
    }
}

@Composable
private fun MainShell(vm: MainViewModel, openTxnId: StateFlow<Long?>, onOpenHandled: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val pending by vm.pendingTransactions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resumeTick = rememberResumeTick()
    val setupMissing = remember(resumeTick) { !Permissions.hasSms(context) || !Permissions.hasNotifications(context) }
    val showBar = BottomTab.entries.any { it.route == route }

    // Tapping an "add details" notification opens that transaction.
    val openId by openTxnId.collectAsStateWithLifecycle()
    LaunchedEffect(openId) {
        openId?.let {
            nav.navigate("edit/$it") { launchSingleTop = true }
            onOpenHandled()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavHost(
            navController = nav,
            startDestination = BottomTab.HOME.route,
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
        ) {
            composable(BottomTab.HOME.route) {
                HomeScreen(
                    vm = vm,
                    setupMissing = setupMissing,
                    onOpen = { nav.navigate("edit/$it") },
                    onSetup = { nav.switchTab(BottomTab.SETTINGS.route) },
                    onPending = { nav.switchTab(BottomTab.PENDING.route) },
                )
            }
            composable(BottomTab.INSIGHTS.route) { InsightsScreen(vm) }
            composable(BottomTab.PENDING.route) { PendingScreen(vm) { nav.navigate("edit/$it") } }
            composable(BottomTab.SETTINGS.route) { SettingsScreen(vm) }
            composable(
                route = "edit/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                Box(Modifier.navigationBarsPadding()) { EditTransactionScreen(vm, id) { nav.popBackStack() } }
            }
        }

        if (showBar) {
            Box(Modifier.align(Alignment.BottomCenter)) {
                AppBottomBar(
                    current = route,
                    pendingCount = pending.size,
                    onTab = { nav.switchTab(it.route) },
                    onAdd = { nav.navigate("edit/0") },
                )
            }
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
