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

package app.project.expenseapp.ui.theme

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.core.content.edit

// ---------- Palette: warm orange on charcoal, mint for money in, coral for money out ----------

object Palette {
    val Tangerine = Color(0xFFFF8A3D)
    val TangerineDeep = Color(0xFFE8641B)
    val Amber = Color(0xFFFFC145)
    val Mint = Color(0xFF3DD6A3)
    val MintDeep = Color(0xFF15A97A)
    val Coral = Color(0xFFFF6B6B)
    val CoralDeep = Color(0xFFE04848)
    val Pink = Color(0xFFFF7EB6)
    val Teal = Color(0xFF2EC4C4)
    val Lime = Color(0xFFB5E550)
    val Sky = Color(0xFF5AB8FF)
    val Sand = Color(0xFFE9C9A0)

    /** Category colours, used in charts and tag avatars. Deliberately no purple. */
    val Categories = listOf(Tangerine, Mint, Pink, Amber, Teal, Coral, Lime, Sky, Sand)

    val Charcoal = Color(0xFF0F0F11)
    val Graphite = Color(0xFF19191C)
    val Slate = Color(0xFF232327)
    val SlateHigh = Color(0xFF2D2D32)
    val Paper = Color(0xFFFAF6F1)
    val Linen = Color(0xFFF1EBE3)
}

private val DarkColors = darkColorScheme(
    primary = Palette.Tangerine,
    onPrimary = Color(0xFF1E0E02),
    primaryContainer = Color(0xFF4A2410),
    onPrimaryContainer = Color(0xFFFFDBC8),
    secondary = Palette.Mint,
    onSecondary = Color(0xFF00281A),
    tertiary = Palette.Amber,
    error = Palette.Coral,
    errorContainer = Color(0xFF4A1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Palette.Charcoal,
    onBackground = Color(0xFFF2EEEA),
    surface = Palette.Charcoal,
    onSurface = Color(0xFFF2EEEA),
    surfaceVariant = Palette.Slate,
    onSurfaceVariant = Color(0xFFA9A3A0),
    surfaceContainer = Palette.Graphite,
    surfaceContainerHigh = Palette.Slate,
    surfaceContainerHighest = Palette.SlateHigh,
    surfaceContainerLow = Palette.Graphite,
    outline = Color(0xFF3A3A40),
    outlineVariant = Color(0xFF2A2A2F),
)

private val LightColors = lightColorScheme(
    // Burnt orange: the bright tangerine is only 2.4:1 on paper, too faint for links and white text.
    primary = Color(0xFFA8400A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3D2),
    onPrimaryContainer = Color(0xFF3A1A06),
    secondary = Color(0xFF07694B),
    onSecondary = Color.White,
    tertiary = Color(0xFFB7791F),
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFFE1DE),
    onErrorContainer = Color(0xFF410002),
    background = Palette.Paper,
    onBackground = Color(0xFF1D1B1A),
    surface = Palette.Paper,
    onSurface = Color(0xFF1D1B1A),
    surfaceVariant = Palette.Linen,
    onSurfaceVariant = Color(0xFF6B635D),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Palette.Linen,
    surfaceContainerHighest = Color(0xFFE8E0D6),
    surfaceContainerLow = Color.White,
    outline = Color(0xFFD9CFC4),
    outlineVariant = Color(0xFFEAE2D8),
)

/** Money colours that read well on both themes. */
data class MoneyColors(val debit: Color, val credit: Color)

/** WCAG contrast ratio between two colours (1 to 21). */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * [fg], darkened on a light background (or lightened on a dark one) just enough to reach
 * [target] contrast against [bg]. Keeps the hue, so accents still look like themselves.
 */
fun readableOn(fg: Color, bg: Color, target: Float = 4.8f): Color {
    if (contrastRatio(fg, bg) >= target) return fg
    val toward = if (bg.luminance() > 0.5f) Color.Black else Color.White
    var t = 0f
    var c = fg
    while (t < 1f && contrastRatio(c, bg) < target) {
        t += 0.03f
        c = lerp(fg, toward, t.coerceAtMost(1f))
    }
    return c
}

/** This accent colour, adjusted so text drawn in it is readable on the app background. */
@Composable
fun Color.readable(): Color {
    val bg = MaterialTheme.colorScheme.background
    val fg = this
    return remember(fg, bg) { readableOn(fg, bg) }
}

/** Badge colour that keeps white numbers readable (5.6:1) in both themes. */
val BadgeRed = Color(0xFFC62828)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(Palette.Coral, Palette.Mint) }
val LocalIsDark = staticCompositionLocalOf { true }

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val base = Typography()
private val AppTypography = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
)

// ---------- Theme choice (System / Light / Dark), saved on the phone ----------

enum class ThemeMode { SYSTEM, LIGHT, DARK }

object ThemeSettings {
    private const val PREFS = "settings"
    private const val KEY = "theme_mode"
    private val state = MutableStateFlow(ThemeMode.DARK)
    val mode: StateFlow<ThemeMode> = state.asStateFlow()

    fun load(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        state.value = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.DARK
    }

    fun set(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, mode.name) }
        state.value = mode
    }
}

@Composable
fun isAppInDarkTheme(): Boolean {
    val mode by ThemeSettings.mode.collectAsState()
    return when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}

/** Largest font scale the app follows; above this, text stays at 130%. */
/**
 * Largest font scale honoured. Android's own maximum is 2.0, and people who set large text need
 * it, so layouts wrap or shrink-to-fit instead of capping their choice.
 */
const val MAX_FONT_SCALE = 2.0f



/**
 * No dynamic (wallpaper) colours on purpose: they often produce a blue/purple scheme.
 * [fullScreen] = false for floating windows (quick add) that must not paint the whole screen. */
@Composable
fun ExpenseTheme(dark: Boolean = isAppInDarkTheme(), fullScreen: Boolean = true, content: @Composable () -> Unit) {
    // Light theme: deeper red and green so amounts read at 4.5:1 or better, even on tinted cards.
    val money = if (dark) MoneyColors(Palette.Coral, Palette.Mint) else MoneyColors(Color(0xFFB3261E), Color(0xFF07694B))
    val colors = if (dark) DarkColors else LightColors
    // Phones differ in width (Samsung S25 ~384dp, Redmi Note ~393dp, Pixel ~411dp) and in their
    // "display size" and font size settings. Scale the whole interface to the screen's width so
    // every phone shows the same proportions, while honouring the user's font size (big money figures shrink to fit instead).
    val system = LocalDensity.current
    val scale = uiScaleFor(LocalConfiguration.current.smallestScreenWidthDp)
    val density = Density(system.density * scale, system.fontScale.coerceAtMost(MAX_FONT_SCALE))
    CompositionLocalProvider(LocalMoneyColors provides money, LocalIsDark provides dark, LocalDensity provides density) {
        MaterialTheme(colorScheme = colors, shapes = AppShapes, typography = AppTypography) {
            // Default text/icon colour for the whole app: light on dark, dark on light.
            // Without this, text outside a Surface/Scaffold falls back to black.
            Surface(
                modifier = if (fullScreen) Modifier.fillMaxSize() else Modifier,
                color = if (fullScreen) colors.background else Color.Transparent,
                contentColor = colors.onBackground,
            ) {
                content()
            }
        }
    }
}
