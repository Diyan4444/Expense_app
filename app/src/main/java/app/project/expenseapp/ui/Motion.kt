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

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.navigation.NavBackStackEntry

/**
 * One place for the app's motion, so every screen moves the same way.
 * Compose follows the phone's "Remove animations" setting by itself, so nothing extra is needed for it.
 */
object Motion {
    const val SHORT = 200
    const val MEDIUM = 360
    const val LONG = 700

    /** Material 3 "emphasized" curves: quick start, long gentle finish. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

// ---------- Screen-to-screen transitions (used by the NavHost) ----------

private fun isTab(route: String?) = BottomTab.entries.any { it.route == route }
private fun isEdit(entry: NavBackStackEntry) = entry.destination.route?.startsWith("edit/") == true

/** The add screen ("edit/0") rises from the bottom, where the + button is. */
private fun isAdd(entry: NavBackStackEntry) = isEdit(entry) && (entry.arguments?.getLong("id") ?: 0L) == 0L

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    isTab(initialState.destination.route) && isTab(targetState.destination.route)

/** Opening a screen. Tabs fade through; other screens slide in from the side; a transaction grows out of its card. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.screenEnter(): EnterTransition = when {
    betweenTabs() -> fadeIn(tween(Motion.MEDIUM, delayMillis = 70)) +
        scaleIn(tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate), initialScale = 0.96f)
    isAdd(targetState) -> slideInVertically(tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate)) { it / 6 } +
        fadeIn(tween(Motion.SHORT))
    isEdit(targetState) -> fadeIn(tween(Motion.MEDIUM)) // the card itself grows into the screen
    else -> slideIntoContainer(
        AnimatedContentTransitionScope.SlideDirection.Start,
        tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate),
    ) { it / 4 } + fadeIn(tween(Motion.SHORT, delayMillis = 40))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.screenExit(): ExitTransition = when {
    betweenTabs() -> fadeOut(tween(Motion.SHORT / 2))
    isEdit(targetState) -> fadeOut(tween(Motion.MEDIUM))
    else -> slideOutOfContainer(
        AnimatedContentTransitionScope.SlideDirection.Start,
        tween(Motion.MEDIUM, easing = Motion.Emphasized),
    ) { it / 10 } + fadeOut(tween(Motion.SHORT))
}

/** Going back. Also drives the back gesture: the screen follows the finger and slides away. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.screenPopEnter(): EnterTransition = when {
    betweenTabs() -> fadeIn(tween(Motion.MEDIUM, delayMillis = 70))
    isEdit(initialState) -> fadeIn(tween(Motion.MEDIUM))
    else -> slideIntoContainer(
        AnimatedContentTransitionScope.SlideDirection.End,
        tween(Motion.MEDIUM, easing = Motion.Emphasized),
    ) { it / 10 } + fadeIn(tween(Motion.SHORT))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.screenPopExit(): ExitTransition = when {
    betweenTabs() -> fadeOut(tween(Motion.SHORT / 2))
    isAdd(initialState) -> slideOutVertically(tween(Motion.MEDIUM, easing = Motion.EmphasizedAccelerate)) { it / 6 } +
        fadeOut(tween(Motion.SHORT))
    isEdit(initialState) -> fadeOut(tween(Motion.MEDIUM))
    else -> slideOutOfContainer(
        AnimatedContentTransitionScope.SlideDirection.End,
        tween(Motion.MEDIUM, easing = Motion.Emphasized),
    ) { it / 4 } + fadeOut(tween(Motion.SHORT))
}

// ---------- Shared element: a transaction card grows into its details screen ----------

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Wraps a NavHost screen so cards inside it can take part in shared transitions. */
@Composable
fun AnimatedContentScope.Screen(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavScope provides this, content = content)
}

/** Links a transaction's card and its details screen, so one morphs into the other. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTransaction(id: Long): Modifier {
    if (id == 0L) return this
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedTransaction.sharedBounds(rememberSharedContentState("txn-$id"), nav)
    }
}

// ---------- Small interactions ----------

/** Shrinks a little while pressed, then springs back. Pass the same source to the clickable. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.96f): Modifier {
    val isPressed by source.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(isPressed) {
        scale.animateTo(
            if (isPressed) pressed else 1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        )
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** Rises and fades in once, a little after [index] earlier items, for lists and cards on first show. */
@Composable
fun Modifier.appearOnce(index: Int = 0): Modifier {
    // Android Studio previews are still pictures: show the finished state there.
    val preview = LocalInspectionMode.current
    val progress = remember { Animatable(if (preview) 1f else 0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(Motion.MEDIUM, delayMillis = (index * 45).coerceAtMost(360), easing = Motion.EmphasizedDecelerate))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24f * density
    }
}


/** A money total that counts up to [target] (and between values when it changes). */
@Composable
fun countUp(target: Long): Long {
    val progress = remember { Animatable(1f) }
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(0L) }
    LaunchedEffect(target) {
        // Start from whatever is on screen now, so a change mid-animation doesn't jump.
        from += ((to - from) * progress.value).toLong()
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.LONG, easing = Motion.EmphasizedDecelerate))
    }
    return if (progress.value >= 1f) to else from + ((to - from) * progress.value).toLong()
}
