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

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalLocale

/** "Owed to you": expenses paid for someone, until they pay back. */
@Composable
fun OwedScreen(vm: MainViewModel, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val owed by vm.owedToMe.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var settling by remember { mutableStateOf<Pair<TransactionEntity, Long>?>(null) }
    val context = LocalContext.current
    val total = owed.sumOf { it.second }
    val byPerson = remember(owed) {
        owed.groupBy { it.first.owedBy?.trim().orEmpty() }.mapValues { (_, l) -> l.sumOf { it.second } }
            .toList().sortedByDescending { it.second }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item {
            ScreenTitle(
                "Owed to you",
                subtitle = if (owed.isEmpty()) null else "${Money.format(total)} from ${byPerson.size} " + if (byPerson.size == 1) "person" else "people",
                onBack = onBack,
            )
        }
        if (owed.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.People,
                    "Nobody owes you",
                    "When you pay for someone, turn on \"Paid for someone else\" on that expense. It shows here until they pay you back.",
                )
            }
        } else {
            item { SectionHeader("By person") }
            item {
                SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    byPerson.forEach { (name, paise) ->
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(name, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(Money.format(paise), style = MaterialTheme.typography.titleSmall, color = app.project.expenseapp.ui.theme.LocalMoneyColors.current.credit)
                        }
                    }
                }
            }
            item { SectionHeader("Entries") }
            items(owed, key = { it.first.uuid }) { (t, left) ->
                SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Column(Modifier.clickable { onOpen(t.id) }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val look = CategoryStyle.lookFor(t)
                            IconTile(look.icon, look.color, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.owedBy ?: "", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    t.note.ifBlank { CategoryStyle.categoryOf(t) } + " · " +
                                        SimpleDateFormat("d MMM", LocalLocale.current.platformLocale).format(Date(t.timestamp)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Money.format(left), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (left < t.owedPaise) {
                                    Text(
                                        "of ${Money.format(t.owedPaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconPill(null, "Got it back", false, Palette.Mint) { if (!busy) settling = t to left }
                            IconPill(null, "Remind", false, Palette.Tangerine) {
                                val what = t.note.ifBlank { CategoryStyle.categoryOf(t) }
                                val text = "Hi ${t.owedBy?.substringBefore(',')?.trim().orEmpty()}, a reminder for " +
                                    "${Money.format(left)} for $what on " +
                                    SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(t.timestamp)) + ". Thanks!"
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(send, "Send reminder"))
                            }
                        }
                    }
                }
            }
        }
    }

    settling?.let { (t, left) ->
        var amount by remember(t.uuid) { mutableStateOf(Money.toPlainRupees(left)) }
        var method by remember(t.uuid) { mutableStateOf(PayMethod.UPI) }
        val paise = Money.parseToPaise(amount)
        val valid = paise != null && paise in 1..left
        AlertDialog(
            onDismissRequest = { settling = null },
            title = { Text("${t.owedBy ?: "They"} paid you back") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        isError = !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PayMethod.UPI, PayMethod.CASH).forEach { m ->
                            IconPill(CategoryStyle.methodIcon(m), CategoryStyle.methodLabel(m), method == m, Palette.Tangerine) { method = m }
                        }
                    }
                    Text(
                        "If it came by UPI and was already logged from SMS, open that entry instead and choose \"Paid back to me\", so it isn't counted twice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.settleOwed(t, paise ?: 0L, method)
                    settling = null
                }, enabled = valid && !busy) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { settling = null }) { Text("Cancel") } },
        )
    }
}
