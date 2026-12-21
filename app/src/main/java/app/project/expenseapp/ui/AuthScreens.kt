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

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalInspectionMode
import app.project.expenseapp.ui.theme.ExpenseTheme
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import app.project.expenseapp.ui.theme.LocalIsDark
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ripple
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import app.project.expenseapp.R
import androidx.compose.foundation.layout.heightIn
import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.ui.theme.Palette

/**
 * Colour-graded background for the sign-in screens: a warm wash at the top fading into the app's
 * background, with tangerine, amber and mint glows that drift slowly. No blue or purple.
 */
@Composable
private fun GlowBackground() {
    val dark = LocalIsDark.current
    val base = MaterialTheme.colorScheme.background
    val top = if (dark) Color(0xFF2A1408) else Color(0xFFFFE9D6)
    val drift = rememberInfiniteTransition(label = "glow")
    val t by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "glowDrift",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(0f to top, 0.55f to base, 1f to base))
        fun glow(color: Color, alpha: Float, cx: Float, cy: Float, r: Float) {
            val c = Offset(size.width * cx, size.height * cy)
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = c, radius = size.width * r), radius = size.width * r, center = c)
        }
        glow(Palette.Tangerine, if (dark) 0.30f else 0.22f, 0.80f + 0.06f * t, 0.10f, 0.75f)
        glow(Palette.Amber, if (dark) 0.14f else 0.16f, 0.15f - 0.05f * t, 0.22f + 0.03f * t, 0.55f)
        glow(Palette.Mint, if (dark) 0.10f else 0.08f, 0.05f + 0.08f * t, 0.62f, 0.60f)
    }
}

/** The neon-wallet app icon, the same one as the launcher and the loading scene, with a soft ring. */
@Composable
private fun AppMark(size: Dp = 96.dp) {
    Box(Modifier.pulseRings(Palette.Tangerine), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.brand_logo),
            contentDescription = "Family Expenses",
            modifier = Modifier
                .shadow(24.dp, RoundedCornerShape(size * 0.28f), spotColor = Palette.Tangerine, ambientColor = Palette.Tangerine)
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f)),
        )
    }
}

/** One reason to use the app: icon, title and a short line. */
@Composable
private fun Perk(icon: ImageVector, tint: Color, title: String, text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, tint, size = 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
)

@Composable
fun AuthScreen(vm: MainViewModel) {
    val ui by vm.authUi.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pendingInvite by vm.pendingInvite.collectAsStateWithLifecycle()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    AuthContent(ui, hasInvite = pendingInvite != null, version = version) {
        (context as? Activity)?.let { vm.signInWithGoogle(it) }
    }
}

/** The sign-in screen without the view model, so Android Studio can preview it. */
@Composable
private fun AuthContent(ui: AuthUiState, hasInvite: Boolean, version: String?, onGoogle: () -> Unit) {

    // Google sign-in only. Email + password was removed on purpose: keep the
    // Email/Password provider switched off in the Firebase console too.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GlowBackground()
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // At least the screen's height: brand and perks on top, the sign-in card at the bottom.
            // Scrolls on short phones or with a large font size.
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    .heightIn(min = maxHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(40.dp))
                    Box(Modifier.fillMaxWidth().appearOnce(0), contentAlignment = Alignment.Center) { AppMark() }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        "FAMILY EXPENSES",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().appearOnce(1),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Your family's money,\nin one place",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().appearOnce(2),
                    )
                    Spacer(Modifier.height(28.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Perk(Icons.Rounded.Sms, Palette.Tangerine, "Logs itself", "UPI, card and bank payments are read from bank SMS.", Modifier.appearOnce(3))
                        Perk(Icons.Rounded.Groups, Palette.Mint, "Made for families", "Share spending, budgets and bills with up to 15 people.", Modifier.appearOnce(4))
                        Perk(Icons.Rounded.Lock, Palette.Amber, "Private by design", "SMS text never leaves your phone. \"Only me\" entries stay yours.", Modifier.appearOnce(5))
                    }
                }

                // Sign-in card, anchored to the bottom.
                Column(
                    Modifier
                        .padding(top = 28.dp)
                        .fillMaxWidth()
                        .appearOnce(6)
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Grab handle, so the card reads as a sheet.
                    Box(Modifier.size(width = 36.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                    Spacer(Modifier.height(18.dp))
                    if (hasInvite) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(Palette.Mint.copy(alpha = 0.14f))
                                .border(1.dp, Palette.Mint.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconTile(Icons.Rounded.Groups, Palette.Mint, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "You have a family invite. Sign in and you'll be asked to join.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    } else {
                        Text("Get started", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Sign in to start tracking, or to join your family.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                    ui.error?.let { Message(it, isError = true) }
                    ui.info?.let { Message(it, isError = false) }
                    GoogleButton(busy = ui.busy, onClick = onGoogle)
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Only your Google name and email are used to sign you in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (version != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Version $version · open source",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * "Continue with Google". Google's sign-in branding rules ask for their official "G" logo: download it
 * from Google's sign-in branding page and save it as res/drawable/ic_google_logo (PNG, WebP or vector).
 * Until that file exists, a plain "G" is shown instead.
 */
@Composable
private fun GoogleButton(busy: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val press = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val preview = LocalInspectionMode.current
    val logo = remember {
        if (preview) 0 else runCatching { context.resources.getIdentifier("ic_google_logo", "drawable", context.packageName) }.getOrDefault(0)
    }
    // The colours Google's sign-in button guidelines give for light and dark themes.
    val dark = LocalIsDark.current
    val fill = if (dark) Color(0xFF131314) else Color.White
    val stroke = if (dark) Color(0xFF8E918F) else Color(0xFF747775)
    val ink = if (dark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressScale(press)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, stroke, CircleShape)
            .clickable(interactionSource = press, indication = ripple(), enabled = !busy) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = Palette.Tangerine)
            Spacer(Modifier.width(12.dp))
            Text("Signing in…", fontWeight = FontWeight.Medium, color = ink, style = MaterialTheme.typography.titleMedium)
        } else {
            if (logo != 0) {
                Image(painterResource(logo), contentDescription = null, modifier = Modifier.size(20.dp))
            } else {
                Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White).border(1.dp, Color(0xFFDADCE0), CircleShape), contentAlignment = Alignment.Center) {
                    Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text("Continue with Google", fontWeight = FontWeight.Medium, color = ink, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Message(text: String, isError: Boolean) {
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(MaterialTheme.shapes.small)
            .background(color.copy(alpha = 0.12f))
            .padding(12.dp),
    )
}

@Composable
fun VerifyEmailScreen(vm: MainViewModel, email: String) {
    val ui by vm.authUi.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GlowBackground()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            IconTile(Icons.Rounded.MarkEmailUnread, Palette.Tangerine, size = 72.dp)
            Spacer(Modifier.height(24.dp))
            Text("Check your inbox", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "We sent a verification link to $email. Open it, then come back and tap the button below.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            ui.error?.let { Message(it, isError = true) }
            ui.info?.let { Message(it, isError = false) }
            Spacer(Modifier.height(8.dp))
            GradientButton("I've verified", onClick = { vm.checkVerified() }, busy = ui.busy)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { vm.resendVerification() }, enabled = !ui.busy) { Text("Send link again") }
                TextButton(onClick = { vm.signOut() }) { Text("Use another account") }
            }
        }
    }
}

@Preview(name = "Sign in - dark", showBackground = true, widthDp = 384, heightDp = 832)
@Composable
private fun AuthDarkPreview() {
    ExpenseTheme(dark = true) { AuthContent(AuthUiState(), hasInvite = false, version = "0.2.0") {} }
}

@Preview(name = "Sign in - light", showBackground = true, widthDp = 384, heightDp = 832)
@Composable
private fun AuthLightPreview() {
    ExpenseTheme(dark = false) { AuthContent(AuthUiState(), hasInvite = true, version = "0.2.0") {} }
}

@Preview(name = "Sign in - small phone", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun AuthSmallPreview() {
    ExpenseTheme(dark = true) { AuthContent(AuthUiState(error = "Couldn't sign in. Check your internet."), hasInvite = false, version = "0.2.0") {} }
}
