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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.Settle
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.Visibility
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.LocalMoneyColors
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * "Settle up": this month's shared family spending split equally, and the fewest payments that
 * even it out. Only a suggestion: the app never moves money.
 */
@Composable
fun SettleScreen(vm: MainViewModel, onBack: () -> Unit) {
    val family by vm.family.collectAsStateWithLifecycle()
    val all by vm.familyTransactions.collectAsStateWithLifecycle()
    val names by vm.memberNames.collectAsStateWithLifecycle()
    val money = LocalMoneyColors.current
    val context = LocalContext.current
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val fam = family as? FamilyState.Active

    val (start, end) = remember(monthOffset) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -monthOffset)
        }
        val s = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        s to cal.timeInMillis
    }
    val members = fam?.activeMembers?.map { it.uid }.orEmpty()
    val result = remember(all, members, start) {
        val shared = all.filter { it.timestamp in start until end && it.visibility != Visibility.PRIVATE }
        Settle.equalSplit(Totals.byPayer(shared).filterKeys { it in members }, members)
    }
    fun nameOf(uid: String) = names[uid]?.takeIf { it.isNotBlank() } ?: "Member"
    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(start))

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item { ScreenTitle("Settle up", subtitle = "If shared spending is split equally", onBack = onBack) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthOffset++ }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Text(monthName, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(onClick = { if (monthOffset > 0) monthOffset-- }, enabled = monthOffset > 0) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
        }
        if (fam == null || members.size < 2) {
            item {
                EmptyState(Icons.Rounded.Groups, "Needs a family", "Settle up works when two or more people share spending in a family.")
            }
            return@LazyColumn
        }
        if (result.total <= 0L) {
            item { EmptyState(Icons.Rounded.Balance, "Nothing shared yet", "Family spending in $monthName shows up here.") }
            return@LazyColumn
        }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Shared spending", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(masked(Money.format(result.total)), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.hiddenAmountLabel())
                    Text(
                        masked(Money.format(result.share)) + " each for ${members.size} people",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { SectionHeader("Who paid what") }
        items(members, key = { "m-$it" }) { uid ->
            val paid = result.paid[uid] ?: 0L
            val bal = result.balance[uid] ?: 0L
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(nameOf(uid), size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(nameOf(uid), style = MaterialTheme.typography.titleSmall)
                    Text("Paid " + masked(Money.format(paid)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    when {
                        bal > 0 -> "gets " + masked(Money.format(bal))
                        bal < 0 -> "owes " + masked(Money.format(-bal))
                        else -> "even"
                    },
                    color = when {
                        bal > 0 -> money.credit
                        bal < 0 -> money.debit
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        item { SectionHeader("To settle") }
        if (result.transfers.isEmpty()) {
            item { Text("Everyone is even. Nothing to pay.", modifier = Modifier.padding(horizontal = 24.dp)) }
        }
        items(result.transfers, key = { "t-${it.from}-${it.to}" }) { t ->
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(nameOf(t.from), style = MaterialTheme.typography.titleSmall)
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "pays",
                        tint = Palette.Tangerine, modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Text(nameOf(t.to), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(masked(Money.format(t.paise)), fontWeight = FontWeight.Bold, modifier = Modifier.hiddenAmountLabel())
                }
            }
        }
        if (result.transfers.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = {
                        val text = "Settling up $monthName (${Money.format(result.total)} shared, ${Money.format(result.share)} each):\n" +
                            result.transfers.joinToString("\n") { "• ${nameOf(it.from)} pays ${nameOf(it.to)} ${Money.format(it.paise)}" }
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        context.startActivity(Intent.createChooser(send, "Share settle-up"))
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                ) { Text("Share with the family") }
            }
        }
        item {
            Text(
                "Private entries and money people paid back are left out. This is only a suggestion: the app never moves money.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}
