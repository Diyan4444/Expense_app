package app.project.expenseapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.ui.theme.LocalMoneyColors
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class CategorySlice(val tag: String, val paise: Long, val look: TagLook)

/** Month [offset] months before the current one: (start, end) in millis. */
private fun monthRange(offset: Int): Pair<Long, Long> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = startOfMonth(System.currentTimeMillis())
        add(Calendar.MONTH, -offset)
    }
    val start = cal.timeInMillis
    cal.add(Calendar.MONTH, 1)
    return start to cal.timeInMillis
}

private fun inRange(t: TransactionEntity, range: Pair<Long, Long>) = t.timestamp >= range.first && t.timestamp < range.second

@Composable
fun InsightsScreen(vm: MainViewModel) {
    val list by vm.allTransactions.collectAsStateWithLifecycle()
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val money = LocalMoneyColors.current

    val range = remember(monthOffset) { monthRange(monthOffset) }
    val monthTxns = remember(list, range) { list.filter { inRange(it, range) } }
    val spent = monthTxns.filter { it.type == TxnType.DEBIT }.sumOf { it.amountPaise }
    val received = monthTxns.filter { it.type == TxnType.CREDIT }.sumOf { it.amountPaise }
    val previousSpent = remember(list, monthOffset) {
        val prev = monthRange(monthOffset + 1)
        list.filter { it.type == TxnType.DEBIT && inRange(it, prev) }.sumOf { it.amountPaise }
    }

    val slices = remember(monthTxns) {
        monthTxns.filter { it.type == TxnType.DEBIT }
            .groupBy { TagStyle.canonical(TagStyle.primaryTag(it)) }
            .map { (_, txns) ->
                val name = TagStyle.primaryTag(txns.first())
                CategorySlice(name, txns.sumOf { it.amountPaise }, TagStyle.lookFor(name))
            }
            .sortedByDescending { it.paise }
    }

    val byMethod = remember(monthTxns) {
        monthTxns.filter { it.type == TxnType.DEBIT }.groupBy { it.method }
            .mapValues { (_, v) -> v.sumOf { it.amountPaise } }
            .toList().sortedByDescending { it.second }
    }

    // Last 6 months of spending, oldest first, ending at the selected month.
    val trend = remember(list, monthOffset) {
        (5 downTo 0).map { back ->
            val r = monthRange(monthOffset + back)
            val label = SimpleDateFormat("MMM", Locale.getDefault()).format(Date(r.first))
            label to list.filter { it.type == TxnType.DEBIT && inRange(it, r) }.sumOf { it.amountPaise }
        }
    }

    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(range.first))

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item { ScreenTitle("Insights", subtitle = "Where the money went") }

        // Month switcher
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { monthOffset++ }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Text(monthName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { if (monthOffset > 0) monthOffset-- }, enabled = monthOffset > 0) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
        }

        // Donut + total
        item {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Donut(slices, Modifier.size(240.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(slices.firstOrNull()?.look?.emoji ?: "🪙", fontSize = 28.sp)
                        Text(Money.format(spent), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("spent", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (previousSpent > 0) {
                    val change = ((spent - previousSpent) * 100.0 / previousSpent).toInt()
                    val up = change > 0
                    Text(
                        (if (up) "▲ " else "▼ ") + "${kotlin.math.abs(change)}% vs last month",
                        color = if (up) money.debit else money.credit,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("Income", Money.format(received), money.credit, Modifier.weight(1f))
                StatBox("Spent", Money.format(spent), money.debit, Modifier.weight(1f))
                StatBox("Entries", "${monthTxns.size}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
        }

        // Categories
        item { SectionLabel("Categories") }
        if (slices.isEmpty()) {
            item { EmptyState("📊", "No spending this month", "Charts fill in as expenses are logged and tagged.") }
        }
        slices.forEach { slice ->
            item(key = "c" + slice.tag) {
                val share = if (spent > 0) slice.paise.toFloat() / spent else 0f
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EmojiTile(slice.look.emoji, slice.look.color, size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(slice.tag, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(Money.format(slice.paise), style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(share.coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(slice.look.color),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${(share * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(36.dp),
                            )
                        }
                    }
                }
            }
        }

        // Trend
        item { SectionLabel("Last 6 months") }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                TrendChart(trend, Modifier.fillMaxWidth().height(180.dp).padding(16.dp))
            }
        }

        // Payment methods
        if (byMethod.isNotEmpty()) {
            item { SectionLabel("Paid by") }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    byMethod.take(4).forEach { (method, paise) ->
                        StatBox(
                            TagStyle.methodEmoji(method) + " " + TagStyle.methodLabel(method),
                            Money.format(paise),
                            MaterialTheme.colorScheme.onSurface,
                            Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Donut(slices: List<CategorySlice>, modifier: Modifier, center: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.13f
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.paise }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 4f else 0f
            var start = -90f
            slices.forEach { slice ->
                val sweep = 360f * (slice.paise / total) * progress.value
                if (sweep > gap) {
                    drawArc(
                        color = slice.look.color,
                        startAngle = start + gap / 2,
                        sweepAngle = sweep - gap,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                }
                start += sweep
            }
        }
        center()
    }
}

@Composable
private fun TrendChart(points: List<Pair<String, Long>>, modifier: Modifier) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val max = (points.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L).toFloat()
            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
            val coords = points.mapIndexed { i, (_, v) ->
                Offset(i * stepX, size.height - (v / max) * size.height * 0.9f)
            }
            // Grid lines
            for (i in 0..2) {
                val y = size.height * i / 2f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            if (coords.isEmpty()) return@Canvas
            // Smooth line through the points
            val line = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val p0 = coords[i - 1]
                    val p1 = coords[i]
                    val midX = (p0.x + p1.x) / 2
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(Palette.Tangerine.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(line, Palette.Tangerine, style = Stroke(width = 6f, cap = StrokeCap.Round))
            coords.forEach { drawCircle(Palette.Tangerine, radius = 7f, center = it) }
            drawCircle(Color.White, radius = 3.5f, center = coords.last())
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEach { (label, _) -> Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor) }
        }
    }
}
