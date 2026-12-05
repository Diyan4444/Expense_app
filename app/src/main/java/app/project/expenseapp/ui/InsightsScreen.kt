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

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.AutoGraph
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.Spread
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.LocalMoneyColors
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class CategorySlice(val name: String, val paise: Long, val look: CategoryLook)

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


private data class MonthTotals(val label: String, val spent: Long, val income: Long)

@Composable
fun InsightsScreen(vm: MainViewModel, onReport: () -> Unit) {
    val list by vm.shownTransactions.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val scope by vm.scope.collectAsStateWithLifecycle()
    val names by vm.memberNames.collectAsStateWithLifecycle()
    val bills by vm.commitments.collectAsStateWithLifecycle()
    val inFamily = family is FamilyState.Active
    val familyView = inFamily && scope == Scope.FAMILY
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val money = LocalMoneyColors.current

    val range = remember(monthOffset) { monthRange(monthOffset) }
    val monthTxns = remember(list, range) { Spread.forMonth(list, range.first) }
    val spent = Totals.spent(monthTxns)
    val received = Totals.income(monthTxns)
    val unlinkedRefunds = Totals.unlinkedRefunds(monthTxns)
    val previousSpent = remember(list, monthOffset) {
        val prev = monthRange(monthOffset + 1)
        Totals.spent(Spread.forMonth(list, prev.first))
    }
    val expected = if (monthOffset == 0) Totals.expectedIncome(bills, range.second) else 0L
    val byMember = remember(monthTxns, names) {
        Totals.byPayer(monthTxns).map { (uid, paise) -> Triple(uid, names[uid] ?: "Former member", paise) }.sortedByDescending { it.third }
    }

    val slices = remember(monthTxns, list) {
        val originals = list.filter { it.type == TxnType.DEBIT }.associate { it.uuid to Totals.categoryName(it) }
        Totals.byCategory(monthTxns, originals)
            .map { (name, paise) -> CategorySlice(name, paise, CategoryStyle.lookFor(name)) }
            .sortedByDescending { it.paise }
    }

    val byMethod = remember(monthTxns) {
        monthTxns.filter { it.type == TxnType.DEBIT }.groupBy { it.method }
            .mapValues { (_, v) -> v.sumOf { it.amountPaise } }
            .toList().sortedByDescending { it.second }
    }

    // Last 6 months, oldest first, ending at the selected month.
    val months = remember(list, monthOffset) {
        (5 downTo 0).map { back ->
            val r = monthRange(monthOffset + back)
            val inMonth = Spread.forMonth(list, r.first)
            MonthTotals(
                SimpleDateFormat("MMM", Locale.getDefault()).format(Date(r.first)),
                    Totals.spent(inMonth),
                Totals.income(inMonth),
            )
        }
    }

    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(range.first))

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item {
            ScreenTitle(
                "Insights",
                subtitle = if (familyView) "Where the family's money went" else "Where your money went",
                trailing = { if (inFamily) ScopeToggle(scope, onChange = { vm.scope.value = it }) },
            )
        }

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
                Text(monthName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { if (monthOffset > 0) monthOffset-- }, enabled = monthOffset > 0) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
        }

        item {
            Banner(
                Icons.Rounded.AutoGraph, Palette.Pink, "Monthly report",
                "Your month as story cards: who spent the most, top categories, subscriptions.", "Open", onReport,
            )
        }

        if (monthTxns.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.PieChart,
                    "Nothing logged in $monthName",
                    "Charts fill in as expenses and income are logged. Try the previous month with the arrow.",
                )
            }
        } else {
            // Donut + total
            item {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    // Scales with the screen: 62% of the width, never bigger than 260dp.
                    Donut(slices, Modifier.fillMaxWidth(0.62f).widthIn(max = 260.dp).aspectRatio(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            slices.firstOrNull()?.let {
                                Icon(it.look.icon, contentDescription = null, tint = it.look.color, modifier = Modifier.size(28.dp))
                            }
                            FitText(
                                Money.format(spent),
                                MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                MaterialTheme.colorScheme.onSurface,
                                Modifier.padding(horizontal = 28.dp),
                            )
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
                    StatBox(
                        "Saved",
                        (if (received - spent < 0) "-" else "") + Money.format(kotlin.math.abs(received - spent)),
                        if (received >= spent) money.credit else money.debit,
                        Modifier.weight(1f),
                    )
                }
            }

            if (expected > 0) {
                item {
                    Text(
                        "${Money.format(expected)} more income expected this month (salary, pocket money…)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }

            // Spending by family member
            if (familyView && byMember.isNotEmpty()) {
                item { SectionLabel("By family member") }
                byMember.forEach { (uid, name, paise) ->
                    item(key = "m$uid") {
                        val share = if (spent > 0) paise.toFloat() / spent else 0f
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(name, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(Money.format(paise), style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                UsageBar(share, Palette.Tangerine, height = 6.dp)
                            }
                        }
                    }
                }
            }

            // Categories
            item { SectionLabel("Categories") }
            slices.forEach { slice ->
                item(key = "c" + slice.name) {
                    val share = if (spent > 0) slice.paise.toFloat() / spent else 0f
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(slice.look.icon, slice.look.color, size = 42.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(slice.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(Money.format(slice.paise), style = MaterialTheme.typography.titleSmall)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UsageBar(share, slice.look.color, Modifier.weight(1f), height = 6.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${(share * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.widthIn(min = 36.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (unlinkedRefunds > 0) {
            item {
                Text(
                    "Refunds not linked to a purchase: -${Money.format(unlinkedRefunds)} (already taken off spending)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )
            }
        }

        // Trend
        item { SectionLabel("Spending, last 6 months") }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                TrendChart(months.map { it.label to it.spent }, Modifier.fillMaxWidth().height(180.dp).padding(16.dp))
            }
        }

        // Income vs spending
        item { SectionLabel("Income vs spending") }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendDot(money.credit, "Income")
                        LegendDot(money.debit, "Spending")
                    }
                    Spacer(Modifier.height(12.dp))
                    IncomeSpendBars(months, money.credit, money.debit, Modifier.fillMaxWidth().height(160.dp))
                }
            }
        }

        // Payment methods
        if (byMethod.isNotEmpty()) {
            item { SectionLabel("Payment methods") }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    byMethod.take(4).forEach { (method, paise) ->
                        StatBox(CategoryStyle.methodLabel(method), Money.format(paise), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            for (i in 0..2) {
                val y = size.height * i / 2f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            if (coords.isEmpty()) return@Canvas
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

/** Side-by-side bars per month: income, then spending. */
@Composable
private fun IncomeSpendBars(months: List<MonthTotals>, incomeColor: Color, spendColor: Color, modifier: Modifier) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val max = months.maxOfOrNull { maxOf(it.spent, it.income) }?.coerceAtLeast(1L)?.toFloat() ?: 1f
            val groupWidth = size.width / months.size
            val barWidth = groupWidth * 0.28f
            months.forEachIndexed { i, m ->
                val left = i * groupWidth + groupWidth / 2 - barWidth - 2f
                listOf(m.income to incomeColor, m.spent to spendColor).forEachIndexed { j, (value, color) ->
                    val h = (value / max) * size.height
                    if (h > 0f) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left + j * (barWidth + 4f), size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            months.forEach { m ->
                Text(m.label, style = MaterialTheme.typography.labelMedium, color = labelColor, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}
