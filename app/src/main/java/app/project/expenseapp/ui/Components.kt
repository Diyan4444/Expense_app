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

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.wrapContentHeight
import app.project.expenseapp.ui.theme.BadgeRed
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.project.expenseapp.ui.theme.LocalIsDark
import app.project.expenseapp.ui.theme.Palette

/** Bar-chart icon for the Insights tab (not in the core icon set). */
val InsightsIcon: ImageVector by lazy {
    ImageVector.Builder("Insights", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(4f, 13f); lineTo(8f, 13f); lineTo(8f, 20f); lineTo(4f, 20f); close()
            moveTo(10f, 8f); lineTo(14f, 8f); lineTo(14f, 20f); lineTo(10f, 20f); close()
            moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(16f, 20f); close()
        }
    }.build()
}

/** True while "hide amounts" (the eye on Home) is on. */
val LocalHideAmounts = staticCompositionLocalOf { false }

/** [text] (a money figure), or dots while amounts are hidden. */
@Composable
fun masked(text: String): String = if (LocalHideAmounts.current) "₹ ••••" else text

/** While amounts are hidden, TalkBack says "Amount hidden" instead of "rupee bullet bullet…". */
@Composable
fun Modifier.hiddenAmountLabel(): Modifier =
    if (LocalHideAmounts.current) this.semantics { contentDescription = "Amount hidden" } else this

/** Warm gradient used on hero cards and the add button. */
val HeroBrush: Brush
    get() = Brush.linearGradient(listOf(Palette.Tangerine, Color(0xFFFF6A3D), Palette.Amber.copy(alpha = 0.95f)))

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 24.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Rounded card in the surface-container colour, with a hairline border in dark mode. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val border = if (LocalIsDark.current) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(border)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

/** Emoji in a tinted rounded square, like the setting rows in the reference designs. */
@Composable
fun EmojiTile(emoji: String, tint: Color, size: Dp = 44.dp, circle: Boolean = false) {
    Box(
        Modifier
            .size(size)
            .clip(if (circle) CircleShape else RoundedCornerShape(size * 0.32f))
            .background(tint.copy(alpha = if (LocalIsDark.current) 0.18f else 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, fontSize = (size.value * 0.45f).sp)
    }
}

/** Vector icon in a tinted rounded square (or circle). The app's one icon style. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, size: Dp = 44.dp, circle: Boolean = false) {
    Box(
        Modifier
            .size(size)
            .clip(if (circle) CircleShape else RoundedCornerShape(size * 0.32f))
            .background(tint.copy(alpha = if (LocalIsDark.current) 0.18f else 0.20f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

/** Rounded progress bar; colour turns amber near the limit and coral over it. */
@Composable
fun UsageBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(height)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

fun usageColor(fraction: Float): Color = when {
    fraction >= 1f -> Palette.Coral
    fraction >= 0.8f -> Palette.Amber
    else -> Palette.Mint
}

/** "Mine | Family" switch, shown only when the user is in a family. */
@Composable
fun ScopeToggle(scope: Scope, onChange: (Scope) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .selectableGroup()
            .padding(3.dp),
    ) {
        listOf(Scope.MINE to "Mine", Scope.FAMILY to "Family").forEach { (value, label) ->
            val selected = scope == value
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab) { onChange(value) }
                    .heightIn(min = 46.dp)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Section heading with an optional action on the right ("See all"). */
@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 22.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .heightIn(min = 52.dp)
                    .wrapContentHeight()
                    .padding(horizontal = 14.dp),
            )
        }
    }
}

@Composable
fun Avatar(name: String, size: Dp = 48.dp) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        Modifier.size(size).clip(CircleShape).background(HeroBrush),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, color = Color(0xFF1E0E02), fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
    }
}

/** Small stat box: label on top, value below. */
@Composable
fun StatBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * One line of large text (money totals) that shrinks to fit the width instead of wrapping or
 * being cut off, whatever the phone's screen width and font size.
 */
@Composable
fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val max = style.fontSize
    BasicText(
        text = text,
        modifier = modifier.hiddenAmountLabel(),
        style = style.copy(color = color),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = (max.value * 0.5f).sp, maxFontSize = max, stepSize = 1.sp),
    )
}

/** Full-width pill button with the warm gradient. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
    val press = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .pressScale(press)
            .clip(CircleShape)
            .background(if (enabled) HeroBrush else SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest))
            .clickable(interactionSource = press, indication = ripple(), enabled = enabled && !busy) {
                // A light "confirm" tick, not the heavy long-press buzz.
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (enabled) Color(0xFF1E0E02) else MaterialTheme.colorScheme.onSurfaceVariant
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp, color = ink)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                if (busy) "Please wait…" else text,
                color = ink,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ---------- Bottom bar with a raised centre "+" button ----------

enum class BottomTab(val route: String, val label: String) {
    HOME("home", "Home"),
    INSIGHTS("insights", "Insights"),
    PENDING("pending", "Pending"),
    SETTINGS("settings", "Settings"),
}

@Composable
fun AppBottomBar(current: String?, pendingCount: Int, onTab: (BottomTab) -> Unit, onAdd: () -> Unit) {
    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0.dp) }
    val addPress = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().onSizeChanged { barHeight = with(density) { it.height.toDp() } },
        ) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarItem(BottomTab.HOME, Icons.Rounded.Home, current, 0, onTab)
                BarItem(BottomTab.INSIGHTS, InsightsIcon, current, 0, onTab)
                Spacer(Modifier.width(64.dp))
                BarItem(BottomTab.PENDING, Icons.Rounded.PendingActions, current, pendingCount, onTab)
                BarItem(BottomTab.SETTINGS, Icons.Rounded.Settings, current, 0, onTab)
            }
        }
        // Sits on the bar's top edge, measured, so it lines up on every phone.
        Box(
            Modifier
                .padding(bottom = (barHeight - 36.dp).coerceAtLeast(0.dp))
                .pressScale(addPress, pressed = 0.9f)
                .shadow(16.dp, CircleShape, spotColor = Palette.Tangerine)
                .size(62.dp)
                .clip(CircleShape)
                .background(HeroBrush)
                .clickable(interactionSource = addPress, indication = ripple(), onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add cash expense", tint = Color(0xFF1E0E02), modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun BarItem(tab: BottomTab, icon: ImageVector, current: String?, badge: Int, onTab: (BottomTab) -> Unit) {
    val selected = current == tab.route
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(Motion.MEDIUM),
        label = "tabColor",
    )
    val lift by animateDpAsState(if (selected) (-2).dp else 0.dp, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "tabLift")
    Column(
        Modifier
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.Tab) { onTab(tab) }
            .offset(y = lift)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (badge > 0) {
            BadgedBox(badge = { Badge(containerColor = BadgeRed, contentColor = Color.White) { Text(if (badge > 99) "99+" else "$badge") } }) {
                // The label below names the tab; the icon would make TalkBack say it twice.
                Icon(icon, contentDescription = null, tint = color)
            }
        } else {
            Icon(icon, contentDescription = null, tint = color)
        }
        Text(tab.label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false)
    }
}
