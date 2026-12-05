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

package app.project.expenseapp.quickadd

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.project.expenseapp.MainActivity
import app.project.expenseapp.data.QuickAddParser
import app.project.expenseapp.data.QuickEntry
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TransactionRepository
import app.project.expenseapp.data.TxnSource
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.family.FamilyRepository
import app.project.expenseapp.ui.CategoryStyle
import app.project.expenseapp.ui.GradientButton
import app.project.expenseapp.ui.theme.ExpenseTheme
import app.project.expenseapp.ui.theme.LocalMoneyColors
import app.project.expenseapp.ui.theme.ThemeSettings
import app.project.expenseapp.ui.theme.isAppInDarkTheme
import app.project.expenseapp.util.Money
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * Small floating box opened from the home-screen widget or the quick-settings tile.
 * Type "200 petrol" or "50 chai cash" and save. It only adds entries and shows nothing else,
 * so it opens without the app lock.
 */
class QuickAddActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.load(this)
        super.onCreate(savedInstanceState)
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(this, "Sign in to Family Expenses first.", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        setContent {
            ExpenseTheme(dark = isAppInDarkTheme(), fullScreen = false) {
                QuickAddBox(onDismiss = ::finish, onSave = ::save)
            }
        }
    }

    private var saving = false

    private fun save(entry: QuickEntry) {
        val user = FirebaseAuth.getInstance().currentUser ?: return finish()
        if (saving) return
        saving = true
        lifecycleScope.launch {
            val txn = TransactionEntity(
                userId = user.uid,
                amountPaise = entry.amountPaise,
                type = entry.type,
                method = entry.method,
                timestamp = System.currentTimeMillis(),
                category = entry.category,
                note = entry.note,
                source = TxnSource.MANUAL,
                status = if (entry.category.isEmpty()) TxnStatus.PENDING_DETAILS else TxnStatus.COMPLETE,
            )
            TransactionRepository(applicationContext).save(txn, user.uid, FamilyRepository().displayNameOf(user))
            Toast.makeText(
                applicationContext,
                "Saved ${Money.format(entry.amountPaise)}" + if (entry.category.isEmpty()) " (choose a category in Pending)" else " · ${entry.category}",
                Toast.LENGTH_SHORT,
            ).show()
            finish()
        }
    }
}

@Composable
private fun QuickAddBox(onDismiss: () -> Unit, onSave: (QuickEntry) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val parsed = remember(text) { QuickAddParser.parse(text) }
    val focus = remember { FocusRequester() }
    val money = LocalMoneyColors.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    // Tapping the dimmed area closes it.
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .imePadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
        ) {
            Text("Quick add", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("200 petrol  ·  50 chai cash  ·  1200 groceries upi") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { parsed?.let(onSave) }),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    text.isBlank() -> "Amount and what it was for. Cash unless you add upi, card or bank."
                    parsed == null -> "Start with an amount, like 200"
                    else -> buildString {
                        append(if (parsed.type == TxnType.DEBIT) "Expense " else "Income ")
                        append(Money.format(parsed.amountPaise))
                        append(" · ").append(parsed.category.ifEmpty { "category later" })
                        append(" · ").append(CategoryStyle.methodLabel(parsed.method))
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    parsed == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    parsed.type == TxnType.DEBIT -> money.debit
                    else -> money.credit
                },
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                GradientButton("Save", onClick = { parsed?.let(onSave) }, modifier = Modifier.weight(1f), enabled = parsed != null)
            }
        }
    }
}
