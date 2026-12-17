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

/** Soft warm glows behind the auth screens. */
@Composable
private fun GlowBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val warmCenter = Offset(size.width * 0.85f, size.height * 0.05f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Palette.Tangerine.copy(alpha = 0.20f), Color.Transparent),
                center = warmCenter,
                radius = size.width * 0.8f,
            ),
            radius = size.width * 0.8f,
            center = warmCenter,
        )
        val coolCenter = Offset(0f, size.height * 0.45f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Palette.Mint.copy(alpha = 0.10f), Color.Transparent),
                center = coolCenter,
                radius = size.width * 0.7f,
            ),
            radius = size.width * 0.7f,
            center = coolCenter,
        )
    }
}

@Composable
private fun AppMark() {
    Box(
        Modifier.size(64.dp).clip(MaterialTheme.shapes.large).background(HeroBrush),
        contentAlignment = Alignment.Center,
    ) { Text("₹", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color(0xFF1E0E02)) }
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
    var isSignUp by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val pendingInvite by vm.pendingInvite.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GlowBackground()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            AppMark()
            Spacer(Modifier.height(24.dp))
            Text(
                if (isSignUp) "Create your\nfamily account" else "Welcome\nback",
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (pendingInvite != null) {
                    "You have a family invite. Sign in or create an account, and you'll be asked to join."
                } else {
                    "Every rupee your family spends, in one place. UPI and card payments log themselves."
                },
                color = if (pendingInvite != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; vm.clearAuthMessage() },
                label = { Text("Email") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; vm.clearAuthMessage() },
                label = { Text(if (isSignUp) "Password (6+ characters)" else "Password") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = fieldColors(),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPassword = !showPassword }) { Text(if (showPassword) "Hide" else "Show") }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!isSignUp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { vm.sendPasswordReset(email) }, enabled = !ui.busy) { Text("Forgot password?") }
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }

            ui.error?.let { Message(it, isError = true) }
            ui.info?.let { Message(it, isError = false) }

            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = if (isSignUp) "Create account" else "Sign in",
                onClick = { if (isSignUp) vm.signUp(email, password) else vm.signIn(email, password) },
                enabled = email.isNotBlank() && password.length >= 6,
                busy = ui.busy,
            )

            if (vm.googleAvailable) {
                Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(Modifier.weight(1f))
                    Text("  or  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(Modifier.weight(1f))
                }
                GoogleButton(enabled = !ui.busy) { (context as? Activity)?.let { vm.signInWithGoogle(it) } }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isSignUp) "Already have an account?" else "New here?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { isSignUp = !isSignUp; vm.clearAuthMessage() }) {
                    Text(if (isSignUp) "Sign in" else "Create an account", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun GoogleButton(enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Spacer(Modifier.width(12.dp))
        Text("Continue with Google", fontWeight = FontWeight.SemiBold)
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
