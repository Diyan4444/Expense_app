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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.project.expenseapp.R
import app.project.expenseapp.ui.theme.Palette

private val Night = Color(0xFF050303)

/**
 * Launch scene, in the icon's style: the neon wallet glowing on near-black, slow orange waves in
 * the corners, and three mint bars growing like the chart on the wallet while the app gets ready.
 * Always dark, whatever the app theme, so it follows the system launch screen without a flash.
 */
@Composable
fun LoadingScene() {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }

    val loop = rememberInfiniteTransition(label = "loading")
    val glow by loop.animateFloat(0.35f, 0.75f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")
    val drift by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    val bars by loop.animateFloat(0f, 3f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "bars")

    Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
        // Orange waves, top-left and bottom-right, like the icon's background.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shift = (drift - 0.5f) * 40f
            fun wave(path: Path, alpha: Float) = drawPath(
                path,
                Brush.linearGradient(listOf(Palette.Tangerine.copy(alpha = alpha), Palette.TangerineDeep.copy(alpha = 0f))),
                style = Stroke(width = 3.dp.toPx()),
            )
            wave(
                Path().apply {
                    moveTo(0f, h * 0.34f + shift)
                    cubicTo(w * 0.25f, h * 0.22f + shift, w * 0.35f, h * 0.12f, w * 0.48f, -10f)
                },
                0.9f,
            )
            wave(
                Path().apply {
                    moveTo(w, h * 0.62f - shift)
                    cubicTo(w * 0.78f, h * 0.78f - shift, w * 0.62f, h * 0.86f, w * 0.5f, h + 10f)
                },
                0.9f,
            )
            drawCircle(
                Brush.radialGradient(listOf(Palette.Tangerine.copy(alpha = 0.18f), Color.Transparent), Offset(0f, 0f), w * 0.7f),
                radius = w * 0.7f, center = Offset(0f, 0f),
            )
            drawCircle(
                Brush.radialGradient(listOf(Palette.Tangerine.copy(alpha = 0.14f), Color.Transparent), Offset(w, h), w * 0.8f),
                radius = w * 0.8f, center = Offset(w, h),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = enter.value
                val s = 0.85f + 0.15f * enter.value
                scaleX = s
                scaleY = s
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Pulsing glow behind the wallet.
                Canvas(Modifier.size(260.dp)) {
                    drawCircle(
                        Brush.radialGradient(listOf(Palette.Tangerine.copy(alpha = glow * 0.55f), Color.Transparent)),
                        radius = size.minDimension / 2,
                    )
                }
                Image(
                    painter = painterResource(R.drawable.brand_logo),
                    contentDescription = null,
                    modifier = Modifier.size(168.dp).clip(RoundedCornerShape(40.dp)),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Family Expenses",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text("Every rupee, together.", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(32.dp))

            // Three bars growing one after another, like the chart on the wallet.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(30.dp)) {
                listOf(0.45f, 0.7f, 1f).forEachIndexed { i, full ->
                    val grow = (bars - i).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .width(9.dp)
                            .height(30.dp * full * (0.25f + 0.75f * grow))
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.verticalGradient(listOf(Palette.Mint, Palette.MintDeep))),
                    )
                }
            }
        }
    }
}
