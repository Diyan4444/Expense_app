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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Background art drawn in code instead of images: it stays sharp on every screen size, works in
 * light and dark mode, and adds nothing to the app's size. Echoes the neon-wallet icon: a soft glow,
 * thin rings and waves.
 */

/** Glow, rings and a wave on the warm hero cards. Put it right after the card's background. */
fun Modifier.heroPattern(ink: Color = Color.White): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    // soft glow, top right
    drawCircle(
        Brush.radialGradient(listOf(ink.copy(alpha = 0.30f), Color.Transparent), center = Offset(w * 0.92f, h * 0.05f), radius = w * 0.55f),
        radius = w * 0.55f,
        center = Offset(w * 0.92f, h * 0.05f),
    )
    // thin rings
    listOf(0.22f, 0.34f, 0.46f).forEach { r ->
        drawCircle(ink.copy(alpha = 0.10f), radius = w * r, center = Offset(w * 0.98f, h * 0.02f), style = Stroke(width = 1.5f * density))
    }
    // two waves along the bottom
    listOf(0.82f to 0.10f, 0.9f to 0.07f).forEach { (base, alpha) ->
        val y = h * base
        val wave = Path().apply {
            moveTo(0f, y)
            cubicTo(w * 0.25f, y - h * 0.10f, w * 0.45f, y + h * 0.10f, w * 0.7f, y)
            cubicTo(w * 0.85f, y - h * 0.06f, w * 0.95f, y - h * 0.02f, w, y - h * 0.04f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(wave, ink.copy(alpha = alpha))
    }
}

/** A different arrangement of circles per report card, so each story card has its own look. */
fun Modifier.storyPattern(seed: Int, ink: Color = Color.White): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    val spots = listOf(
        Offset(0.85f, 0.12f), Offset(0.1f, 0.9f), Offset(0.95f, 0.75f), Offset(0.2f, 0.18f),
    )
    val a = spots[Math.floorMod(seed, spots.size)]
    val b = spots[Math.floorMod(seed + 1, spots.size)]
    drawCircle(
        Brush.radialGradient(listOf(ink.copy(alpha = 0.28f), Color.Transparent), center = Offset(w * a.x, h * a.y), radius = w * 0.6f),
        radius = w * 0.6f,
        center = Offset(w * a.x, h * a.y),
    )
    listOf(0.18f, 0.3f).forEach { r ->
        drawCircle(ink.copy(alpha = 0.12f), radius = w * r, center = Offset(w * b.x, h * b.y), style = Stroke(width = 2f * density))
    }
    drawCircle(ink.copy(alpha = 0.10f), radius = w * 0.08f, center = Offset(w * b.x, h * b.y))
}

/** Slowly breathing rings behind an empty-state icon. */
@Composable
fun Modifier.pulseRings(color: Color): Modifier {
    val transition = rememberInfiniteTransition(label = "rings")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "ringPhase",
    )
    return drawBehind {
        val base = size.minDimension / 2
        repeat(2) { i ->
            val p = (t + i * 0.5f) % 1f
            drawCircle(color.copy(alpha = 0.22f * (1f - p)), radius = base * (1f + p * 0.9f), style = Stroke(width = 2f * density))
        }
    }
}
