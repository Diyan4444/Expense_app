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

import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import app.project.expenseapp.data.Receipts
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.foundation.Image
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.wrapContentHeight
import app.project.expenseapp.ui.theme.readable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.BudgetMath
import app.project.expenseapp.data.Categories
import app.project.expenseapp.data.Tags
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.History
import app.project.expenseapp.data.Visibility
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnSource
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.Spread
import app.project.expenseapp.data.MonthlyReport
import app.project.expenseapp.data.payer
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.LocalMoneyColors
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// ---------- Date helpers ----------

private const val DAY_MS = 24L * 60 * 60 * 1000

internal fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun startOfMonth(millis: Long): Long = BudgetMath.monthStart(millis)

/** The date picker returns UTC midnight of the chosen day; turn it into local midnight. */
internal fun utcPickerToLocalDay(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/** Local day -> UTC midnight, for pre-selecting a day in the date picker. */
internal fun localDayToUtcPicker(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

internal fun dayHeader(dayStart: Long): String {
    val today = startOfDay(System.currentTimeMillis())
    return when (dayStart) {
        today -> "Today"
        startOfDay(today - DAY_MS / 2) -> "Yesterday"
        else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(dayStart))
    }
}

private fun timeOf(millis: Long) = SimpleDateFormat("h:mm\na", Locale.getDefault()).format(Date(millis))

/** "Due today", "Due in 3 days", "Overdue by 2 days". */
internal fun dueText(nextDue: Long): Pair<String, Color> {
    val days = ((startOfDay(nextDue) - startOfDay(System.currentTimeMillis())) / DAY_MS).toInt()
    return when {
        days < 0 -> "Overdue by ${-days} day${if (days == -1) "" else "s"}" to Palette.Coral
        days == 0 -> "Due today" to Palette.Amber
        days == 1 -> "Due tomorrow" to Palette.Amber
        days <= 7 -> "Due in $days days" to Palette.Tangerine
        else -> "Due " + SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(nextDue)) to Palette.Mint
    }
}

// ---------- Transaction card (time on the left, tinted card on the right) ----------

@Composable
fun TransactionCard(txn: TransactionEntity, payerName: String? = null, onClick: () -> Unit) {
    val look = CategoryStyle.lookFor(txn)
    val money = LocalMoneyColors.current
    val pending = txn.status == TxnStatus.PENDING_DETAILS
    val title = if (pending && txn.category.isBlank()) {
        txn.counterparty ?: "${CategoryStyle.methodLabel(txn.method)} payment"
    } else {
        CategoryStyle.categoryOf(txn)
    }
    val subtitle = buildString {
        if (payerName != null) append(payerName).append(" · ")
        append(CategoryStyle.methodLabel(txn.method))
        if (Spread.isYearly(txn)) {
            append(" · Yearly, ").append(Money.format(Spread.monthly(txn.amountPaise))).append("/month · paid ")
            append(SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(txn.timestamp)))
            return@buildString
        }
        if (txn.owedPaise > 0 && txn.owedBy != null) append(" · Owed by ").append(txn.owedBy)
        val extra = listOfNotNull(
            CategoryStyle.tagsOf(txn).takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" },
            txn.counterparty?.takeIf { !pending },
            txn.note.takeIf { it.isNotBlank() },
        ).firstOrNull()
        if (extra != null) append(" · ").append(extra)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            timeOf(txn.timestamp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 48.dp),
        )
        Spacer(Modifier.width(10.dp))
        val press = remember { MutableInteractionSource() }
        Row(
            Modifier
                .weight(1f)
                .sharedTransaction(txn.id)
                .pressScale(press, pressed = 0.98f)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.background)
                .background(look.color.copy(alpha = 0.10f))
                .border(1.dp, look.color.copy(alpha = if (pending) 0.55f else 0.14f), MaterialTheme.shapes.large)
                .clickable(interactionSource = press, indication = ripple(), onClick = onClick)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(look.icon, look.color, size = 42.dp, circle = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (txn.receiptPath != null) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Rounded.Receipt, contentDescription = "Has a receipt photo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    if (pending) "Tap to choose a category" else subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pending) Palette.Amber.readable() else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                masked((if (txn.type == TxnType.DEBIT) "-" else "+") + Money.format(txn.amountPaise)),
                color = if (txn.type == TxnType.DEBIT) money.debit else money.credit,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.hiddenAmountLabel(),
            )
        }
    }
}

// ---------- Home ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainViewModel,
    setupMissing: Boolean,
    onOpen: (Long) -> Unit,
    onSetup: () -> Unit,
    onPending: () -> Unit,
    onBills: () -> Unit,
    onBudgets: () -> Unit,
    onInsights: () -> Unit,
    onAllTransactions: () -> Unit,
    onReport: () -> Unit,
    onOwed: () -> Unit,
    onSettle: () -> Unit = {},
) {
    val list by vm.shownTransactions.collectAsStateWithLifecycle()
    val owed by vm.owedToMe.collectAsStateWithLifecycle()
    val unsynced by vm.unsynced.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val dismissed by vm.dismissedBanners.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val budgetList by vm.budgetTransactions.collectAsStateWithLifecycle()
    val pending by vm.pendingTransactions.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val bills by vm.commitments.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val scope by vm.scope.collectAsStateWithLifecycle()
    val names by vm.memberNames.collectAsStateWithLifecycle()
    val inFamily = family is FamilyState.Active
    val showPayer = inFamily && scope == Scope.FAMILY
    val money = LocalMoneyColors.current

    val monthStart = remember { startOfMonth(System.currentTimeMillis()) }
    // Yearly payments count as 1/12 in every month of their year.
    val thisMonth = remember(list) { Spread.forMonth(list, monthStart) }
    val spent = Totals.spent(thisMonth)
    val received = Totals.income(thisMonth)
    val nextMonth = remember { BudgetMath.nextMonthStart() }
    val expectedIncome = remember(bills) { Totals.expectedIncome(bills, nextMonth) }
    val usage = remember(budgets, budgetList) { BudgetMath.usage(budgets, Spread.forMonth(budgetList, monthStart)) }
    val overall = usage.firstOrNull { it.budget.category.isEmpty() }

    val topCategories = remember(thisMonth) {
        Totals.byCategory(thisMonth.filter { it.category.isNotBlank() })
            .toList()
            .sortedByDescending { it.second }
            .take(3)
    }
    val dueSoon = remember(bills) {
        val weekAhead = System.currentTimeMillis() + 7 * DAY_MS
        bills.filter { it.nextDue < weekAhead }.take(3)
    }

    val recent = remember(list) { list.take(HOME_RECENT) }
    val grouped = remember(recent) { recent.groupBy { startOfDay(it.timestamp) } }
    val lastReport = remember { MonthlyReport.lastFinishedMonthStart(System.currentTimeMillis()) }

    val firstName = (user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email?.substringBefore('@') ?: "there")
        .substringBefore(' ').replaceFirstChar { it.uppercase() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(firstName, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Hi, $firstName", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        (family as? FamilyState.Active)?.name ?: SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val hidden by vm.hideAmounts.collectAsStateWithLifecycle()
                IconButton(onClick = { vm.toggleHideAmounts() }) {
                    Icon(
                        if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (hidden) "Show amounts" else "Hide amounts",
                    )
                }
                IconButton(onClick = onAllTransactions) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search transactions")
                }
            }
        }
        // On its own line, so the header never gets crowded on narrow phones.
        if (inFamily) {
            item {
                ScopeToggle(
                    scope,
                    onChange = { vm.scope.value = it },
                    modifier = Modifier.padding(start = 20.dp, bottom = 12.dp),
                )
            }
        }

        // Hero card
        item {
            val ink = Color(0xFF1E0E02)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(HeroBrush)
                    .heroPattern()
                    .padding(20.dp),
            ) {
                Text(
                    (if (showPayer) "Family spent in " else "Spent in ") + SimpleDateFormat("MMMM", Locale.getDefault()).format(Date()),
                    color = ink.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelLarge,
                )
                FitText(masked(Money.format(countUp(spent))), MaterialTheme.typography.displaySmall, ink)
                if (overall != null) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f)),
                    ) {
                        val barFraction by animateFloatAsState(
                            overall.fraction.coerceIn(0.02f, 1f),
                            tween(Motion.LONG, easing = Motion.EmphasizedDecelerate),
                            label = "budgetBar",
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(barFraction)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(if (overall.fraction >= 1f) Palette.CoralDeep else ink),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (overall.remainingPaise >= 0) {
                            masked("${Money.format(overall.remainingPaise)} left of ${Money.format(overall.budget.limitPaise)} budget")
                        } else {
                            masked("Over budget by ${Money.format(-overall.remainingPaise)}")
                        },
                        color = ink,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onBudgets)
                            .heightIn(min = 48.dp)
                            .wrapContentHeight()
                            .padding(end = 8.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroStat(
                        if (expectedIncome > 0) "Income (+${Money.format(expectedIncome)} due)" else "Income",
                        masked(Money.format(received)),
                        Modifier.weight(1f),
                    )
                    HeroStat(
                        "Net",
                        masked((if (received - spent < 0) "-" else "") + Money.format(kotlin.math.abs(received - spent))),
                        Modifier.weight(1f),
                    )
                }
            }
        }

        // At most two notices, most urgent first, so recent transactions stay near the top.
        val notices = buildList {
            if (unsynced.isNotEmpty()) add(
                HomeNotice(
                    "unsynced", Icons.Rounded.CloudOff, Palette.Coral,
                    "${unsynced.size} entr${if (unsynced.size == 1) "y" else "ies"} didn't reach your family",
                    "Check your internet connection, then tap Retry.", "Retry", dismissible = false,
                ) { vm.retrySync() },
            )
            if (setupMissing) add(
                HomeNotice(
                    "setup", Icons.Rounded.Sms, Palette.Coral, "Auto-logging is off",
                    "Allow SMS and notifications so UPI, card and bank payments log themselves.", "Set up",
                    dismissible = false, onClick = onSetup,
                ),
            )
            if (pending.isNotEmpty()) add(
                HomeNotice(
                    "pending", Icons.Rounded.MarkEmailUnread, Palette.Amber,
                    "${pending.size} payment${if (pending.size == 1) "" else "s"} need a category",
                    "So your charts and budgets stay accurate.", "Review", dismissible = false, onClick = onPending,
                ),
            )
            update?.let { u ->
                add(
                    HomeNotice(
                        "update-${u.version}", Icons.Rounded.SystemUpdate, Palette.Mint, "Version ${u.version} is available",
                        "Download the new APK from GitHub and install it over this one. Your data stays.", "Get it",
                    ) {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u.url)))
                        vm.dismissUpdate()
                    },
                )
            }
            if (overall == null) add(
                HomeNotice(
                    "budget", Icons.Rounded.Tune, Palette.Mint, "Set a monthly budget",
                    "See how much is left as you spend.", "Set", onClick = onBudgets,
                ),
            )
        }.filter { it.key !in dismissed }.take(2)
        items(notices, key = { "n-" + it.key }) { n ->
            Banner(
                n.icon, n.tint, n.title, n.text, n.action, n.onClick,
                onDismiss = if (n.dismissible) ({ vm.dismissBanner(n.key) }) else null,
            )
        }

        // Shortcuts to the screens that used to hide behind banners and Settings.
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (owed.isNotEmpty()) {
                    ShortcutChip(Icons.Rounded.People, Palette.Mint, "Owed " + masked(Money.format(owed.sumOf { it.second })), onOwed)
                }
                ShortcutChip(
                    Icons.Rounded.AutoGraph, Palette.Pink,
                    SimpleDateFormat("MMMM", Locale.getDefault()).format(Date(lastReport)) + " report", onReport,
                )
                if (inFamily) ShortcutChip(Icons.Rounded.Balance, Palette.Sky, "Settle up", onSettle)
                ShortcutChip(Icons.Rounded.Tune, Palette.Amber, "Budgets", onBudgets)
                ShortcutChip(Icons.Rounded.Event, Palette.Teal, "Bills", onBills)
            }
        }

        if (dueSoon.isNotEmpty()) {
            item { SectionHeader("Coming up", "See all", onBills) }
            items(dueSoon, key = { "b" + it.id }) { bill -> BillRow(bill, onClick = onBills) }
        }

        if (topCategories.isNotEmpty()) {
            item { SectionHeader("Top categories this month", "Insights", onInsights) }
            item {
                SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    topCategories.forEachIndexed { index, (name, paise) ->
                        val look = CategoryStyle.lookFor(name)
                        val share = if (spent > 0) paise.toFloat() / spent else 0f
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconTile(look.icon, look.color, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(masked(Money.format(paise)), style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                UsageBar(share, look.color, height = 6.dp)
                            }
                        }
                        if (index < topCategories.lastIndex) Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }


        item { SectionHeader("Recent transactions", if (list.isNotEmpty()) "See all" else null, onAllTransactions) }

        if (list.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Notifications,
                    title = "Nothing logged yet",
                    text = "Tap + for cash spends. UPI, card and bank payments show up here by themselves.",
                )
            }
        }

        transactionGroups(grouped, showPayer, names, onOpen, canDelete = { vm.canEdit(it) }, onDelete = { vm.delete(it.id) {} })

        if (list.size > HOME_RECENT) {
            item {
                TextButton(onClick = onAllTransactions, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("See all ${list.size} transactions")
                }
            }
        }
    }
}

private const val HOME_RECENT = 10

/** Day headers with that day's spending, then the entries. Shared by Home and All transactions. */
internal fun androidx.compose.foundation.lazy.LazyListScope.transactionGroups(
    grouped: Map<Long, List<TransactionEntity>>,
    showPayer: Boolean,
    names: Map<String, String>,
    onOpen: (Long) -> Unit,
    /** Swipe left to delete (with Undo). Null, or false for an entry, = no swipe. */
    canDelete: ((TransactionEntity) -> Boolean)? = null,
    onDelete: (TransactionEntity) -> Unit = {},
) {
    grouped.forEach { (day, entries) ->
        item(key = "h$day") {
            val money = LocalMoneyColors.current
            val daySpent = entries.filter { it.type == TxnType.DEBIT }.sumOf { it.amountPaise }
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(dayHeader(day), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (daySpent > 0) {
                    Text(masked("-" + Money.format(daySpent)), style = MaterialTheme.typography.labelLarge, color = money.debit)
                }
            }
        }
        items(entries, key = { it.id }) { txn ->
            Box(Modifier.animateItem()) {
                val card = @Composable {
                    TransactionCard(txn, payerName = if (showPayer) names[txn.payer] ?: "Member" else null) { onOpen(txn.id) }
                }
                if (canDelete != null && canDelete(txn)) SwipeToDelete(onDelete = { onDelete(txn) }, content = card) else card()
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(Color.White.copy(alpha = 0.28f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(label, color = Color(0xFF1E0E02).copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium, maxLines = 2)
        // Shrinks instead of cutting the amount off ("₹1,23,…") on narrow phones or with large text.
        FitText(value, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), Color(0xFF1E0E02))
    }
}

/** A thing Home may show at the top. Only the two most urgent are shown. */
private class HomeNotice(
    val key: String,
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val text: String,
    val action: String,
    val dismissible: Boolean = true,
    val onClick: () -> Unit,
)

/** Small pill that opens a screen: Owed, Report, Budgets, Bills. */
@Composable
private fun ShortcutChip(icon: ImageVector, tint: Color, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint.readable(), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun DayChip(top: String, bottom: String, selected: Boolean, dot: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    Column(
        Modifier
            .widthIn(min = 56.dp)
            .heightIn(min = 76.dp)
            .clip(MaterialTheme.shapes.large)
            .then(
                if (selected) Modifier.background(HeroBrush)
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val color = if (selected) Color(0xFF1E0E02) else MaterialTheme.colorScheme.onSurface
        Text(top, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.75f), maxLines = 1)
        if (icon != null) {
            Icon(icon, contentDescription = "Pick a date", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        } else if (bottom.isNotEmpty()) {
            Text(bottom, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(if (dot) (if (selected) Color(0xFF1E0E02) else Palette.Tangerine) else Color.Transparent),
        )
    }
}

/** One bill / EMI row, used on Home and in the Bills tab. */
@Composable
fun BillRow(bill: CommitmentEntity, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val look = CategoryStyle.lookFor(bill.category)
    val (due, dueColor) = dueText(bill.nextDue)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, dueColor.copy(alpha = 0.35f), MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(look.icon, look.color, size = 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(bill.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(due)
                    append(" · ").append(Frequency.label(bill.frequency))
                    if (bill.subscription) append(" · Subscription")
                    bill.remainingCount?.let { append(" · ").append(it).append(" left") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = dueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            val money = LocalMoneyColors.current
            Text(
                masked((if (bill.type == TxnType.CREDIT) "+" else "") + Money.format(bill.amountPaise)),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = if (bill.type == TxnType.CREDIT) money.credit else MaterialTheme.colorScheme.onSurface,
            )
            trailing()
        }
    }
}

@Composable
fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search: swiggy, #goatrip, >500, march…", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") }
        }
    }
}

/**
 * Tinted notice. With an [action] it is one big button; without one it is plain information and
 * doesn't react to taps. [onDismiss] adds a close button.
 */
@Composable
fun Banner(
    icon: ImageVector,
    tint: Color,
    title: String,
    text: String,
    action: String,
    onClick: () -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    val actionable = action.isNotEmpty()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .clip(MaterialTheme.shapes.large)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), MaterialTheme.shapes.large)
            .then(if (actionable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = if (onDismiss != null) 4.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionable) {
            Spacer(Modifier.width(8.dp))
            Text(action, color = tint.readable(), fontWeight = FontWeight.Bold)
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.padding(16.dp).pulseRings(Palette.Tangerine)) {
            IconTile(icon, Palette.Tangerine, size = 64.dp, circle = true)
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- Add / edit ----------

/** id == 0 adds a new (usually cash) entry; otherwise edits one, e.g. from the SMS notification. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionScreen(vm: MainViewModel, id: Long, onClose: () -> Unit) {
    val family by vm.family.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val fam = family as? FamilyState.Active
    val me = user?.uid ?: ""

    var original by remember { mutableStateOf<TransactionEntity?>(null) }
    var duplicate by remember { mutableStateOf<TransactionEntity?>(null) }
    var refundChoices by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var initialized by rememberSaveable { mutableStateOf(id == 0L) }
    var amount by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(TxnType.DEBIT) }
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var category by rememberSaveable { mutableStateOf("") }
    var suggested by rememberSaveable { mutableStateOf(false) }
    var tags by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var timestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var repeat by rememberSaveable { mutableStateOf("") } // "" = does not repeat
    var paidBy by rememberSaveable { mutableStateOf("") } // "" = me
    var isPrivate by rememberSaveable { mutableStateOf(false) }
    var refundOf by rememberSaveable { mutableStateOf("") }
    var yearly by rememberSaveable { mutableStateOf(false) }
    var owedOn by rememberSaveable { mutableStateOf(false) }
    var owedBy by rememberSaveable { mutableStateOf("") }
    var owedAmount by rememberSaveable { mutableStateOf("") }
    var receipt by rememberSaveable { mutableStateOf("") } // file name of the receipt photo, "" = none
    val screenContext = LocalContext.current
    var owedError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    val money = LocalMoneyColors.current

    LaunchedEffect(id) {
        if (id == 0L) return@LaunchedEffect
        val txn = vm.load(id)
        if (txn == null) {
            onClose()
            return@LaunchedEffect
        }
        original = txn
        duplicate = vm.possibleDuplicate(txn)
        if (!initialized) {
            amount = Money.toPlainRupees(txn.amountPaise)
            type = txn.type
            method = txn.method
            category = Categories.resolve(txn.category)
            // Old tags stay; tags that came from the note's #hashtags are rebuilt from the note on save.
            val fromNote = Tags.fromNote(txn.note)
            tags = CategoryStyle.tagsOf(txn).filterNot { it.lowercase() in fromNote }.joinToString(", ")
            note = txn.note
            timestamp = txn.timestamp
            paidBy = txn.paidBy ?: ""
            isPrivate = txn.visibility == Visibility.PRIVATE
            refundOf = txn.refundOf ?: ""
            yearly = Spread.isYearly(txn)
            owedOn = txn.owedPaise > 0
            owedBy = txn.owedBy ?: ""
            owedAmount = if (txn.owedPaise > 0) Money.toPlainRupees(txn.owedPaise) else ""
            receipt = txn.receiptPath ?: ""
            if (category.isEmpty()) {
                vm.suggestCategory(txn)?.let {
                    category = Categories.resolve(it)
                    suggested = true
                }
            }
            initialized = true
        }
    }
    // Any money coming back (refund, paid back, reimbursement…) can be linked to the expense it belongs to.
    val isRefund = type == TxnType.CREDIT && Categories.isMoneyBack(category)
    LaunchedEffect(isRefund) {
        if (isRefund && refundChoices.isEmpty()) {
            var choices = vm.recentExpenses()
            // Keep the linked expense in the list even if it is older than the recent ones.
            if (refundOf.isNotEmpty() && choices.none { it.uuid == refundOf }) {
                vm.byUuid(refundOf)?.let { choices = listOf(it) + choices }
            }
            // Expenses someone still owes me for come first.
            refundChoices = choices.sortedByDescending { it.owedPaise > 0 }
        }
    }

    val editable = original?.let { vm.canEdit(it) } ?: true
    val canShare = fam != null && FamilyPermissions.canShareEntries(fam.me.role)
    val canRepeat = editable && (original == null || original?.status == TxnStatus.PENDING_DETAILS) && !isRefund

    fun buildTxn(status: String?): TransactionEntity? {
        val paise = Money.parseToPaise(amount)
        if (paise == null) {
            error = "Enter an amount like 20 or 1250.50"
            return null
        }
        val cleanTags = Tags.merge(tags.split(","), note)
        var owedPaise = 0L
        var owedName: String? = null
        if (owedOn && type == TxnType.DEBIT && !isRefund) {
            owedName = owedBy.trim().ifEmpty { null }
            if (owedName == null) {
                owedError = "Say who owes you, e.g. Ravi"
                return null
            }
            owedPaise = if (owedAmount.isBlank()) paise else Money.parseToPaise(owedAmount) ?: run {
                owedError = "Enter how much they owe, like 250"
                return null
            }
            if (owedPaise <= 0) {
                owedError = "Enter how much they owe, like 250"
                return null
            }
            if (owedPaise > paise) {
                owedError = "They can't owe more than the amount you paid"
                return null
            }
        }
        val base = original ?: TransactionEntity(
            userId = "",
            amountPaise = paise,
            type = type,
            method = method,
            timestamp = timestamp,
            source = TxnSource.MANUAL,
        )
        return base.copy(
            amountPaise = paise,
            type = type,
            method = method,
            timestamp = timestamp,
            category = category,
            tags = cleanTags,
            note = note.trim(),
            paidBy = paidBy.ifEmpty { null }?.takeIf { it != me },
            visibility = if (isPrivate) Visibility.PRIVATE else Visibility.FAMILY,
            refundOf = refundOf.ifEmpty { null }?.takeIf { isRefund },
            spread = if (yearly && type == TxnType.DEBIT) Spread.YEARLY else Spread.NONE,
            owedBy = owedName,
            owedPaise = owedPaise,
            receiptPath = receipt.ifEmpty { null },
            status = status ?: if (category.isEmpty()) TxnStatus.PENDING_DETAILS else TxnStatus.COMPLETE,
        )
    }

    // Unsaved changes: going back asks before throwing them away.
    val snapshot = listOf(
        amount, type, method, category, tags, note, timestamp, repeat, paidBy,
        isPrivate, refundOf, yearly, owedOn, owedBy, owedAmount, receipt,
    ).toString()
    var baseline by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialized) { if (initialized && baseline == null) baseline = snapshot }
    val dirty = editable && baseline != null && baseline != snapshot
    // A new entry starts with the keyboard open on the amount.
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (id == 0L) {
            delay(400) // after the screen's enter animation
            runCatching { amountFocus.requestFocus() }
        }
    }
    var confirmDiscard by remember { mutableStateOf(false) }
    val close: () -> Unit = { if (dirty) confirmDiscard = true else onClose() }
    BackHandler(enabled = dirty) { confirmDiscard = true }

    Column(
        Modifier
            .fillMaxSize()
            .sharedTransaction(id)
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
      // Everything scrolls except the Save bar at the bottom.
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        ScreenTitle(
            when {
                id == 0L -> "New entry"
                !editable -> "Entry details"
                else -> "Payment details"
            },
            onBack = close,
        )
        if (id != 0L && original == null) {
            LoadingSkeleton()
            return@Column
        }

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (!editable) {
                Banner(
                    Icons.Rounded.Lock, Palette.Sky, "View only",
                    "Added by ${fam?.nameOf(original?.createdBy ?: original?.userId ?: "") ?: "another member"}. Only they can change or delete it.",
                    "", {},
                )
            }

            duplicate?.let { d ->
                Banner(
                    Icons.Rounded.ContentCopy, Palette.Amber, "Possible duplicate",
                    "You already have ${Money.format(d.amountPaise)} on " +
                        SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(d.timestamp)) +
                        " (${CategoryStyle.methodLabel(d.method)}). If it's the same payment, mark this one \"Not an expense\".",
                    "", {},
                )
            }

            // Expense / Income toggle
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .selectableGroup()
                    .padding(4.dp),
            ) {
                listOf(TxnType.DEBIT to "Expense", TxnType.CREDIT to "Income").forEach { (value, label) ->
                    val selected = type == value
                    val color = if (value == TxnType.DEBIT) money.debit else money.credit
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(CircleShape)
                            .background(if (selected) color.copy(alpha = 0.2f) else Color.Transparent)
                            .selectable(selected = selected, enabled = editable, role = Role.RadioButton) {
                                if (type != value) {
                                    type = value
                                    // Categories differ for income and expense.
                                    if (category !in Categories.forType(value)) category = ""
                                    suggested = false
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Amount
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Amount", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Shrinks as digits are added so ₹1,00,00,000 still fits a narrow phone.
                val amountStyle = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = MaterialTheme.typography.displayMedium.fontSize * when {
                        amount.length <= 6 -> 1f
                        amount.length <= 9 -> 0.8f
                        else -> 0.65f
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(0.85f)) {
                    Text("₹", style = amountStyle.copy(fontSize = amountStyle.fontSize * 0.8f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }; error = null },
                        enabled = editable,
                        singleLine = true,
                        textStyle = amountStyle.copy(color = if (type == TxnType.DEBIT) money.debit else money.credit),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        decorationBox = { inner ->
                            Box {
                                if (amount.isEmpty()) Text("0", style = amountStyle, color = MaterialTheme.colorScheme.outline)
                                inner()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(amountFocus)
                            .semantics { contentDescription = "Amount in rupees" },
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }

            // SMS details
            original?.takeIf { it.source == TxnSource.SMS }?.let { o ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Sms, Palette.Teal, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Logged from a bank SMS", style = MaterialTheme.typography.titleSmall)
                            val details = listOfNotNull(
                                o.counterparty?.let { "To/from $it" },
                                o.accountLast4?.let { "A/c ••$it" },
                                o.reference?.let { "Ref $it" },
                            ).joinToString(" · ")
                            if (details.isNotEmpty()) {
                                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Category grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Category", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (suggested && category.isNotEmpty()) {
                        Text("Suggested from last time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                val pick: (String) -> Unit = {
                    if (editable) {
                        category = if (category == it) "" else it
                        suggested = false
                    }
                }
                if (type == TxnType.CREDIT) {
                    // Money in comes in three kinds, and each is counted differently.
                    Categories.INCOME_GROUPS.forEach { (label, names) ->
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CategoryGrid(names, selected = category, onSelect = pick)
                    }
                } else {
                    CategoryGrid(Categories.forType(type), selected = category, onSelect = pick)
                }
            }

            // Refund: which purchase it belongs to
            if (isRefund) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (category == Categories.PAID_BACK) "Paid back for" else "Money back for", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Linking it takes the money off that purchase's category. Money coming back never counts as income.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconPill(null, "Not linked", refundOf.isEmpty(), Palette.Tangerine) { if (editable) refundOf = "" }
                        refundChoices.forEach { e ->
                            IconPill(
                                CategoryStyle.lookFor(e).icon,
                                (e.owedBy?.let { "$it · " } ?: "") +
                                    "${e.note.ifBlank { CategoryStyle.categoryOf(e) }} · ${Money.format(e.amountPaise)} · " +
                                    SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(e.timestamp)),
                                refundOf == e.uuid,
                                Palette.Tangerine,
                            ) { if (editable) refundOf = e.uuid }
                        }
                    }
                }
            }

            // Date (the time is taken automatically: now, or when the bank SMS arrived)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Date", style = MaterialTheme.typography.titleSmall)
                IconPill(Icons.Rounded.Event, SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(timestamp)), false, Palette.Tangerine) {
                    if (editable) showDate = true
                }
            }

            // Yearly payment: counted as 1/12 in every month of its year
            if (type == TxnType.DEBIT) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Yearly payment", style = MaterialTheme.typography.titleSmall)
                        val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(timestamp))
                        val perMonth = Money.parseToPaise(amount)?.let { Spread.monthly(it) }
                        Text(
                            if (yearly && perMonth != null) {
                                "Counted as ${Money.format(perMonth)} in every month, Jan to Dec $year"
                            } else {
                                "For insurance, yearly fees and similar: split equally across Jan to Dec $year"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = yearly, onCheckedChange = { if (editable) yearly = it }, enabled = editable)
                }
            }

            // Paid for someone: they owe me, shown under "Owed to you" until paid back
            if (type == TxnType.DEBIT) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Paid for someone else", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "They owe you. It stays under \"Owed to you\" until they pay you back.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = owedOn, onCheckedChange = { if (editable) { owedOn = it; owedError = null } }, enabled = editable)
                    }
                    if (owedOn) {
                        val owedColors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        )
                        OutlinedTextField(
                            value = owedBy,
                            onValueChange = { owedBy = it; owedError = null },
                            enabled = editable,
                            singleLine = true,
                            label = { Text("Who owes you, e.g. Ravi, Amit") },
                            shape = MaterialTheme.shapes.medium,
                            colors = owedColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = owedAmount,
                            onValueChange = { owedAmount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }; owedError = null },
                            enabled = editable,
                            singleLine = true,
                            label = { Text("How much they owe (blank = all of it)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = MaterialTheme.shapes.medium,
                            colors = owedColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        owedError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }

            // Who paid (family only)
            if (fam != null && canShare && !isPrivate) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (type == TxnType.DEBIT) "Paid by" else "Received by", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fam.activeMembers.forEach { m ->
                            val selected = (paidBy.ifEmpty { original?.payer ?: me }) == m.uid
                            IconPill(Icons.Rounded.Person, if (m.uid == me) "Me" else m.displayName, selected, Palette.Tangerine) {
                                if (editable) paidBy = m.uid
                            }
                        }
                    }
                }
            }

            // Payment method
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Payment method", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PayMethod.ALL.forEach { m ->
                        IconPill(CategoryStyle.methodIcon(m), CategoryStyle.methodLabel(m), method == m, Palette.Tangerine) { if (editable) method = m }
                    }
                }
            }

            // Shared or private (family only)
            if (fam != null && canShare) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Who can see it", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconPill(Icons.Rounded.Groups, "Family", !isPrivate, Palette.Tangerine) { if (editable) isPrivate = false }
                        IconPill(Icons.Rounded.Lock, "Only me", isPrivate, Palette.Tangerine) { if (editable) isPrivate = true }
                    }
                }
            }

            // Repeat
            if (canRepeat) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Repeats", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconPill(null, "Never", repeat.isEmpty(), Palette.Tangerine) { repeat = "" }
                        Frequency.ALL.forEach { f ->
                            IconPill(Icons.Rounded.Repeat, Frequency.label(f), repeat == f, Palette.Tangerine) { repeat = f }
                        }
                    }
                    if (repeat.isNotEmpty()) {
                        Text(
                            if (type == TxnType.DEBIT) "The next payment will appear under Pending > Bills & income with a reminder."
                            else "The next one will appear as expected income under Pending > Bills & income.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Note (tags are no longer asked for; any old tags on an entry are kept as they are)
            val fieldColors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                enabled = editable,
                label = { Text("Note (optional), add #tags like #goatrip") },
                shape = MaterialTheme.shapes.medium,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            ReceiptSection(receipt, editable) { receipt = it }


            original?.let { o ->
                if (editable && o.source == TxnSource.SMS) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable(enabled = !busy) { buildTxn(TxnStatus.IGNORED)?.let { vm.markNotExpense(it, o, onClose) } },
                        contentAlignment = Alignment.Center,
                    ) { Text("Not an expense: don't count it (self-transfer, duplicate…)", fontWeight = FontWeight.SemiBold) }
                }

                val history = History.parse(o.history)
                if (history.isNotEmpty()) {
                    TextButton(onClick = { showHistory = !showHistory }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (showHistory) "Hide history" else "Show history (${history.size})")
                    }
                    if (showHistory) {
                        SoftCard(Modifier.fillMaxWidth()) {
                            history.reversed().forEach { h ->
                                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(
                                        "${h.byName} ${h.action}" + if (h.detail.isNotBlank()) ": ${h.detail}" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(h.at)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (editable) {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Delete entry", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
      }

        // Save stays in reach however long the form gets (and sits above the keyboard).
        if (editable && !(id != 0L && original == null)) {
            Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 10.dp) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    GradientButton(
                        text = if (category.isEmpty()) "Save (category pending)" else "Save",
                        busy = busy,
                        onClick = {
                            buildTxn(null)?.let { t ->
                                // A replaced or removed photo is deleted once the change is saved.
                                original?.receiptPath?.takeIf { it != t.receiptPath }?.let { Receipts.delete(screenContext, it) }
                                vm.save(t, repeat.takeIf { r -> r.isNotEmpty() && canRepeat }, onClose)
                            }
                        },
                    )
                }
            }
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = localDayToUtcPicker(timestamp))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        // Keep the time of day, change the date.
                        val time = Calendar.getInstance().apply { timeInMillis = timestamp }
                        timestamp = Calendar.getInstance().apply {
                            timeInMillis = utcPickerToLocalDay(picked)
                            set(Calendar.HOUR_OF_DAY, time.get(Calendar.HOUR_OF_DAY))
                            set(Calendar.MINUTE, time.get(Calendar.MINUTE))
                        }.timeInMillis
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this entry?") },
            text = { Text("It moves to Recently deleted in Settings, where you can restore it for 30 days.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(id, onClose)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("What you changed on this screen hasn't been saved.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onClose()
                }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
}

/** Optional receipt photo: take one or pick one; it stays in this phone's private storage. */
@Composable
internal fun ReceiptSection(name: String, editable: Boolean, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val store: (Uri) -> Unit = { uri ->
        working = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) { Receipts.save(context, uri) }
            working = false
            if (saved != null) onChange(saved)
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(store) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cameraUri?.let(store) }
    val thumb by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) { Receipts.thumbnail(context, name)?.asImageBitmap() }
    }
    if (name.isEmpty() && !editable) return

    SoftCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            val t = thumb
            if (t != null) {
                Image(
                    t,
                    contentDescription = "Receipt photo, tap to open",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.medium).clickable { viewing = true },
                )
            } else {
                IconTile(Icons.Rounded.Receipt, Palette.Teal, size = 44.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Receipt", style = MaterialTheme.typography.titleSmall)
                Text(
                    when {
                        working -> "Saving photo…"
                        name.isEmpty() -> "Optional. Kept on this phone only."
                        else -> "Kept on this phone only"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (editable) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 6.dp, end = 6.dp, bottom = 6.dp)) {
                TextButton(
                    onClick = {
                        runCatching {
                            val target = Receipts.cameraTarget(context)
                            cameraUri = target
                            camera.launch(target)
                        }
                    },
                    enabled = !working,
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Take photo")
                }
                TextButton(
                    onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !working,
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Choose photo")
                }
                if (name.isNotEmpty()) {
                    TextButton(onClick = { onChange("") }, enabled = !working) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (viewing) {
        val full by produceState<ImageBitmap?>(null, name) {
            value = withContext(Dispatchers.IO) { Receipts.thumbnail(context, name, side = 2000)?.asImageBitmap() }
        }
        Dialog(onDismissRequest = { viewing = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).clickable { viewing = false },
                contentAlignment = Alignment.Center,
            ) {
                (full ?: thumb)?.let {
                    Image(it, contentDescription = "Receipt photo", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** Swipe an entry to the left to delete it; the snackbar then offers Undo. */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val currentOnDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(start = 74.dp, end = 16.dp, top = 5.dp, bottom = 5.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(Modifier.padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Delete", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        },
    ) { content() }
}

/** Grey placeholder blocks, gently pulsing, while an entry loads. */
@Composable
private fun LoadingSkeleton() {
    val pulse = rememberInfiniteTransition(label = "skeleton")
    val alpha by pulse.animateFloat(
        0.45f, 0.9f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .semantics { contentDescription = "Loading entry" },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        listOf(48.dp, 72.dp, 120.dp, 56.dp).forEach { h ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(h)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)),
            )
        }
    }
}

/** Grid of category tiles, 4 per row. */
@Composable
fun CategoryGrid(categories: List<String>, selected: String, onSelect: (String) -> Unit) {
    BoxWithConstraints {
    // Each tile needs about 80dp, more when the phone's font size is bigger.
    val tile = 80.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val columns = (maxWidth / tile).toInt().coerceIn(3, 5)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { name ->
                    val look = CategoryStyle.lookFor(name)
                    val isSelected = name == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (isSelected) look.color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer)
                            .border(
                                1.dp,
                                if (isSelected) look.color else MaterialTheme.colorScheme.outlineVariant,
                                MaterialTheme.shapes.medium,
                            )
                            .clickable { onSelect(name) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconTile(look.icon, look.color, size = 36.dp, circle = true)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            name,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    }
}

/** Rounded pill with an optional leading icon. */
@Composable
fun IconPill(icon: ImageVector?, text: String, selected: Boolean, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (selected) tint.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, if (selected) tint else Color.Transparent, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
