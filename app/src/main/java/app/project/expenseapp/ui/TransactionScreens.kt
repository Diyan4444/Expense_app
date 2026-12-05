package app.project.expenseapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnSource
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.ui.theme.LocalMoneyColors
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------- Date helpers ----------

internal fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun startOfMonth(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = startOfDay(millis)
    set(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis

private fun dayHeader(dayStart: Long): String {
    val today = startOfDay(System.currentTimeMillis())
    val yesterday = startOfDay(today - 12 * 60 * 60 * 1000L)
    return when (dayStart) {
        today -> "Today"
        yesterday -> "Yesterday"
        else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(dayStart))
    }
}

private fun timeOf(millis: Long) = SimpleDateFormat("h:mm\na", Locale.getDefault()).format(Date(millis))

// ---------- Transaction card (time on the left, tinted card on the right) ----------

@Composable
fun TransactionCard(txn: TransactionEntity, onClick: () -> Unit) {
    val look = TagStyle.lookFor(txn)
    val money = LocalMoneyColors.current
    val pending = txn.status == TxnStatus.PENDING_DETAILS
    val title = TagStyle.tagsOf(txn).joinToString(", ").ifBlank {
        txn.counterparty ?: if (txn.method == PayMethod.CASH) "Cash" else "Payment"
    }
    val subtitle = buildString {
        append(TagStyle.methodEmoji(txn.method)).append(' ').append(TagStyle.methodLabel(txn.method))
        val extra = if (txn.tags.isNotBlank()) txn.counterparty ?: txn.note.takeIf { it.isNotBlank() } else txn.note.takeIf { it.isNotBlank() }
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
            modifier = Modifier.width(48.dp),
        )
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.large)
                .background(look.color.copy(alpha = 0.10f))
                .border(1.dp, look.color.copy(alpha = if (pending) 0.55f else 0.14f), MaterialTheme.shapes.large)
                .clickable(onClick = onClick)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EmojiTile(look.emoji, look.color, size = 42.dp, circle = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (pending) "Tap to add details" else subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pending) Palette.Amber else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                (if (txn.type == TxnType.DEBIT) "-" else "+") + Money.format(txn.amountPaise),
                color = if (txn.type == TxnType.DEBIT) money.debit else money.credit,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

// ---------- Home ----------

@Composable
fun HomeScreen(
    vm: MainViewModel,
    setupMissing: Boolean,
    onOpen: (Long) -> Unit,
    onSetup: () -> Unit,
    onPending: () -> Unit,
) {
    val list by vm.allTransactions.collectAsStateWithLifecycle()
    val pending by vm.pendingTransactions.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val money = LocalMoneyColors.current

    var query by rememberSaveable { mutableStateOf("") }
    var selectedDay by rememberSaveable { mutableLongStateOf(0L) } // 0 = all days

    val monthStart = remember { startOfMonth(System.currentTimeMillis()) }
    val thisMonth = remember(list) { list.filter { it.timestamp >= monthStart } }
    val spent = thisMonth.filter { it.type == TxnType.DEBIT }.sumOf { it.amountPaise }
    val received = thisMonth.filter { it.type == TxnType.CREDIT }.sumOf { it.amountPaise }

    val last7Days = remember {
        val today = startOfDay(System.currentTimeMillis())
        (6 downTo 0).map { startOfDay(today - it * 24L * 60 * 60 * 1000) }
    }
    val daysWithEntries = remember(list) { list.map { startOfDay(it.timestamp) }.toSet() }

    val filtered = remember(list, query, selectedDay) {
        list.filter { (selectedDay == 0L || startOfDay(it.timestamp) == selectedDay) && TagStyle.matches(it, query) }
    }
    val grouped = remember(filtered) { filtered.groupBy { startOfDay(it.timestamp) } }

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
                    Text("Hi, $firstName", style = MaterialTheme.typography.titleLarge)
                    Text(
                        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Hero card
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(HeroBrush)
                    .padding(20.dp),
            ) {
                val ink = Color(0xFF1E0E02)
                Text(
                    "Spent in " + SimpleDateFormat("MMMM", Locale.getDefault()).format(Date()),
                    color = ink.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(Money.format(spent), color = ink, style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroStat("Income", Money.format(received), Modifier.weight(1f))
                    HeroStat("Net", (if (received - spent < 0) "-" else "") + Money.format(kotlin.math.abs(received - spent)), Modifier.weight(1f))
                    HeroStat("Pending", "${pending.size}", Modifier.weight(1f))
                }
            }
        }

        if (setupMissing) {
            item {
                Banner(
                    emoji = "📩",
                    tint = Palette.Coral,
                    title = "Auto-logging is off",
                    text = "Allow SMS and notifications so UPI, card and bank payments log themselves.",
                    action = "Set up",
                    onClick = onSetup,
                )
            }
        }
        if (pending.isNotEmpty()) {
            item {
                Banner(
                    emoji = "⏳",
                    tint = Palette.Amber,
                    title = "${pending.size} payment${if (pending.size == 1) "" else "s"} need details",
                    text = "Add tags so your charts stay accurate.",
                    action = "Review",
                    onClick = onPending,
                )
            }
        }

        // Day strip
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                item { DayChip(top = "All", bottom = "•", selected = selectedDay == 0L, dot = false) { selectedDay = 0L } }
                items(last7Days) { day ->
                    DayChip(
                        top = SimpleDateFormat("EEE", Locale.getDefault()).format(Date(day)).take(2),
                        bottom = SimpleDateFormat("d", Locale.getDefault()).format(Date(day)),
                        selected = selectedDay == day,
                        dot = day in daysWithEntries,
                    ) { selectedDay = if (selectedDay == day) 0L else day }
                }
            }
        }

        // Search
        item {
            SearchField(query, onChange = { query = it }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    emoji = if (list.isEmpty()) "🪙" else "🔍",
                    title = if (list.isEmpty()) "Nothing logged yet" else "No matches",
                    text = if (list.isEmpty()) {
                        "Tap + for cash spends. UPI, card and bank payments show up here by themselves."
                    } else {
                        "Try another word, like a tag (\"petrol\" finds Fuel), a name or an amount."
                    },
                )
            }
        }

        grouped.forEach { (day, entries) ->
            item(key = "h$day") {
                val daySpent = entries.filter { it.type == TxnType.DEBIT }.sumOf { it.amountPaise }
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dayHeader(day), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (daySpent > 0) {
                        Text("-" + Money.format(daySpent), style = MaterialTheme.typography.labelLarge, color = money.debit)
                    }
                }
            }
            items(entries, key = { it.id }) { txn -> TransactionCard(txn) { onOpen(txn.id) } }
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
        Text(label, color = Color(0xFF1E0E02).copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
        Text(value, color = Color(0xFF1E0E02), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DayChip(top: String, bottom: String, selected: Boolean, dot: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(52.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.background(HeroBrush)
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = if (selected) Color(0xFF1E0E02) else MaterialTheme.colorScheme.onSurface
        Text(top, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.7f))
        Text(bottom, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(if (dot) (if (selected) Color(0xFF1E0E02) else Palette.Tangerine) else Color.Transparent),
        )
    }
}

@Composable
fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search: petrol, groceries, Raju, 250…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") }
        }
    }
}

@Composable
fun Banner(emoji: String, tint: Color, title: String, text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .clip(MaterialTheme.shapes.large)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiTile(emoji, tint, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Text(action, color = tint, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EmptyState(emoji: String, title: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 48.sp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- Pending ----------

@Composable
fun PendingScreen(vm: MainViewModel, onOpen: (Long) -> Unit) {
    val list by vm.pendingTransactions.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item {
            ScreenTitle(
                "Needs details",
                subtitle = if (list.isEmpty()) "You're all caught up" else "${list.size} auto-logged payment${if (list.size == 1) "" else "s"}",
            )
        }
        if (list.isEmpty()) {
            item {
                EmptyState("🎉", "All caught up", "When a UPI, card or bank payment is logged from SMS, it waits here until you add tags.")
            }
        }
        items(list, key = { it.id }) { txn -> TransactionCard(txn) { onOpen(txn.id) } }
    }
}

// ---------- Add / edit ----------

/** id == 0 adds a new (usually cash) entry; otherwise edits one, e.g. from the SMS notification. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTransactionScreen(vm: MainViewModel, id: Long, onClose: () -> Unit) {
    var original by remember { mutableStateOf<TransactionEntity?>(null) }
    var initialized by rememberSaveable { mutableStateOf(id == 0L) }
    var amount by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(TxnType.DEBIT) }
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var tags by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val money = LocalMoneyColors.current

    LaunchedEffect(id) {
        if (id == 0L) return@LaunchedEffect
        val txn = vm.load(id)
        if (txn == null) {
            onClose()
            return@LaunchedEffect
        }
        original = txn
        if (!initialized) {
            amount = Money.toPlainRupees(txn.amountPaise)
            type = txn.type
            method = txn.method
            tags = txn.tags
            note = txn.note
            initialized = true
        }
    }

    val currentTags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun buildTxn(status: String?): TransactionEntity? {
        val paise = Money.parseToPaise(amount)
        if (paise == null) {
            error = "Enter an amount like 20 or 1250.50"
            return null
        }
        val cleanTags = currentTags.distinctBy { it.lowercase() }.joinToString(", ")
        val base = original ?: TransactionEntity(
            userId = "",
            amountPaise = paise,
            type = type,
            method = method,
            timestamp = System.currentTimeMillis(),
            source = TxnSource.MANUAL,
        )
        return base.copy(
            amountPaise = paise,
            type = type,
            method = method,
            tags = cleanTags,
            note = note.trim(),
            status = status ?: if (cleanTags.isEmpty()) TxnStatus.PENDING_DETAILS else TxnStatus.COMPLETE,
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenTitle(if (id == 0L) "New entry" else "Payment details", onBack = onClose)
        if (id != 0L && original == null) {
            Text("Loading…", modifier = Modifier.padding(24.dp))
            return@Column
        }

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // Expense / Income toggle
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(4.dp),
            ) {
                listOf(TxnType.DEBIT to "Expense", TxnType.CREDIT to "Income").forEach { (value, label) ->
                    val selected = type == value
                    val color = if (value == TxnType.DEBIT) money.debit else money.credit
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) color.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { type = value }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Big amount
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Amount", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("₹", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }; error = null },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (type == TxnType.DEBIT) money.debit else money.credit,
                            textAlign = TextAlign.Start,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        decorationBox = { inner ->
                            Box {
                                if (amount.isEmpty()) Text("0", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                                inner()
                            }
                        },
                        modifier = Modifier.width(220.dp),
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }

            // SMS details
            original?.takeIf { it.source == TxnSource.SMS }?.let { o ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        EmojiTile("📩", Palette.Teal, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Logged from SMS · " + SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(o.timestamp)),
                                style = MaterialTheme.typography.titleSmall,
                            )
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

            // Method
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Paid by", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PayMethod.ALL.forEach { m ->
                        Pill(
                            text = TagStyle.methodEmoji(m) + "  " + TagStyle.methodLabel(m),
                            selected = method == m,
                            tint = Palette.Tangerine,
                        ) { method = m }
                    }
                }
            }

            // Tags
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tags", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    placeholder = { Text("Type your own, separated by commas") },
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagStyle.QUICK_TAGS.forEach { tag ->
                        val look = TagStyle.lookFor(tag)
                        val selected = currentTags.any { it.equals(tag, ignoreCase = true) }
                        Pill(text = look.emoji + " " + tag, selected = selected, tint = look.color) {
                            tags = if (selected) {
                                currentTags.filterNot { it.equals(tag, ignoreCase = true) }.joinToString(", ")
                            } else {
                                (currentTags + tag).joinToString(", ")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            GradientButton(text = "Save", onClick = { buildTxn(null)?.let { vm.save(it, onClose) } })

            original?.let { o ->
                if (o.source == TxnSource.SMS) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { buildTxn(TxnStatus.IGNORED)?.let { vm.save(it, onClose) } },
                        contentAlignment = Alignment.Center,
                    ) { Text("Not an expense (self-transfer, ATM…)", fontWeight = FontWeight.SemiBold) }
                }
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Delete entry", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this entry?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(id, onClose)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun Pill(text: String, selected: Boolean, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) tint.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, if (selected) tint else Color.Transparent, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
