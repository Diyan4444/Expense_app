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

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.project.expenseapp.ui.theme.readable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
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
import androidx.compose.ui.platform.LocalLocale

private data class CategorySlice(val name: String, val paise: Long, val look: CategoryLook)

/** Month [offset] months before the current one: (start, end) in millis. */
internal fun monthRange(offset: Int): Pair<Long, Long> {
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

    // Slice picked on the donut or in the category list; cleared when the data changes.
    var selectedSlice by remember(slices) { mutableStateOf<String?>(null) }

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

    val monthName = SimpleDateFormat("MMMM yyyy", LocalLocale.current.platformLocale).format(Date(range.first))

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
                AnimatedContent(
                    targetState = monthOffset,
                    transitionSpec = {
                        // Older months come in from the left, newer ones from the right.
                        val older = targetState > initialState
                        (slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate)) { if (older) -it / 2 else it / 2 } + fadeIn(tween(Motion.SHORT))) togetherWith
                            (slideOutHorizontally(tween(Motion.MEDIUM)) { if (older) it / 2 else -it / 2 } + fadeOut(tween(Motion.SHORT)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "monthName",
                ) { offset ->
                    Text(
                        SimpleDateFormat("MMMM yyyy", LocalLocale.current.platformLocale).format(Date(monthRange(offset).first)),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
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
                    Donut(
                        slices,
                        selected = selectedSlice,
                        onSelect = { selectedSlice = it },
                        modifier = Modifier.fillMaxWidth(0.62f).widthIn(max = 260.dp).aspectRatio(1f),
                    ) {
                        val picked = slices.firstOrNull { it.name == selectedSlice }
                        AnimatedContent(
                            targetState = picked,
                            transitionSpec = {
                                (fadeIn(tween(Motion.SHORT)) + scaleIn(tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate), initialScale = 0.85f)) togetherWith
                                    fadeOut(tween(Motion.SHORT / 2))
                            },
                            label = "donutCenter",
                        ) { slice ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val icon = slice ?: slices.firstOrNull()
                                icon?.let { Icon(it.look.icon, contentDescription = null, tint = it.look.color, modifier = Modifier.size(28.dp)) }
                                FitText(
                                    masked(Money.format(if (slice != null) slice.paise else countUp(spent))),
                                    MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    MaterialTheme.colorScheme.onSurface,
                                    Modifier.padding(horizontal = 28.dp),
                                )
                                Text(
                                    if (slice != null) {
                                        "${slice.name} · ${if (spent > 0) (slice.paise * 100 / spent) else 0}%"
                                    } else {
                                        "spent · tap a slice"
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                )
                            }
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
                    StatBox("Income", masked(Money.format(received)), money.credit, Modifier.weight(1f))
                    StatBox("Spent", masked(Money.format(spent)), money.debit, Modifier.weight(1f))
                    StatBox(
                        "Saved",
                        masked((if (received - spent < 0) "-" else "") + Money.format(kotlin.math.abs(received - spent))),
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
                    val isPicked = selectedSlice == slice.name
                    val rowColor by animateColorAsState(
                        if (isPicked) slice.look.color.copy(alpha = 0.14f) else Color.Transparent,
                        tween(Motion.MEDIUM),
                        label = "categoryRow",
                    )
                    // Bars fill from empty when the month changes.
                    val shown by animateFloatAsState(share, tween(Motion.LONG, easing = Motion.EmphasizedDecelerate), label = "categoryBar")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(rowColor)
                            .clickable { selectedSlice = if (isPicked) null else slice.name }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                UsageBar(shown, slice.look.color, Modifier.weight(1f), height = 6.dp)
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
        val dayTxns = list.filter { it.timestamp >= range.first && it.timestamp < range.second }
        if (dayTxns.isNotEmpty()) {
            item { SectionLabel("Day by day") }
            item { SpendCalendar(range.first, dayTxns, Modifier.padding(horizontal = 16.dp)) }
        }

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

/**
 * Spending by category. Slices sweep in; tap one (or a category in the list) to bring it forward
 * and see its amount in the middle. Tap it again, or the middle, to go back to the total.
 */
@Composable
private fun Donut(
    slices: List<CategorySlice>,
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier,
    center: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = Motion.EmphasizedDecelerate))
    }
    val focus by animateFloatAsState(if (selected != null) 1f else 0f, tween(Motion.MEDIUM), label = "donutFocus")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected != null) {
            pop.snapTo(0f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    val haptics = LocalHapticFeedback.current
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val currentSlices by rememberUpdatedState(slices)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    // What TalkBack reads instead of the drawing.
    val summary = remember(slices) {
        val total = slices.sumOf { it.paise }
        if (total <= 0L) "No spending in this month"
        else "Spending by category: " + slices.take(8).joinToString(", ") { "${it.name} ${it.paise * 100 / total} percent" }
    }

    Box(
        modifier.semantics { contentDescription = summary }.pointerInput(Unit) {
            detectTapGestures { tap ->
                val minDim = minOf(size.width, size.height).toFloat()
                val base = minDim * RING
                val ringRadius = (minDim - base * GROW) / 2f
                val d = tap - Offset(size.width / 2f, size.height / 2f)
                val r = hypot(d.x, d.y)
                when {
                    r < ringRadius - base -> currentOnSelect(null) // the middle: back to the total
                    r <= ringRadius + base -> {
                        val total = currentSlices.sumOf { it.paise }.toFloat()
                        if (total > 0f) {
                            // 0° at the top, clockwise, the same way the slices are drawn
                            val angle = ((Math.toDegrees(atan2(d.y, d.x).toDouble()) + 450.0) % 360.0).toFloat()
                            var end = 0f
                            val hit = currentSlices.firstOrNull { s ->
                                end += 360f * s.paise / total
                                angle < end
                            }
                            if (hit != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnSelect(if (currentSelected == hit.name) null else hit.name)
                            }
                        }
                    }
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val base = size.minDimension * RING
            val room = base * GROW
            val arcSize = Size(size.width - room, size.height - room)
            val topLeft = Offset(room / 2, room / 2)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(base))
            val total = slices.sumOf { it.paise }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 4f else 0f
            var start = -90f
            slices.forEach { slice ->
                val sweep = 360f * (slice.paise / total) * progress.value
                if (sweep > gap) {
                    val isSelected = slice.name == selected
                    val width = if (isSelected) base * (1f + (GROW - 1f) * pop.value) else base
                    val alpha = if (selected == null || isSelected) 1f else 1f - 0.65f * focus
                    drawArc(
                        color = slice.look.color.copy(alpha = alpha),
                        startAngle = start + gap / 2,
                        sweepAngle = sweep - gap,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width, cap = StrokeCap.Butt),
                    )
                }
                start += sweep
            }
        }
        center()
    }
}

/** Ring thickness as a share of the donut's size, and how much a selected slice grows. */
private const val RING = 0.13f
private const val GROW = 1.35f

/**
 * Spending per month as a smooth line that draws itself in. Touch or drag along it to read any
 * month; the marker glides to the nearest point.
 */
@Composable
private fun TrendChart(points: List<Pair<String, Long>>, modifier: Modifier) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val haptics = LocalHapticFeedback.current
    var selected by remember(points) { mutableIntStateOf(points.lastIndex) }
    val draw = remember { Animatable(0f) }
    LaunchedEffect(points) {
        draw.snapTo(0f)
        draw.animateTo(1f, tween(900, easing = Motion.EmphasizedDecelerate))
    }
    val marker by animateFloatAsState(
        selected.coerceAtLeast(0).toFloat(),
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "trendMarker",
    )

    Column(modifier) {
        points.getOrNull(selected)?.let { (label, value) ->
            Text(
                "$label · ${Money.format(value)}",
                style = MaterialTheme.typography.titleSmall,
                color = Palette.Tangerine.readable(),
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics {
                    contentDescription = "Spending trend: " + points.joinToString(", ") { "${it.first} ${Money.format(it.second)}" }
                }
                .pointerInput(points) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun pick(x: Float) {
                            if (points.size < 2) return
                            val i = ((x / size.width) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                            if (i != selected) {
                                selected = i
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        pick(down.position.x)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.firstOrNull()?.let { pick(it.position.x) }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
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
            // The line draws itself from left to right.
            clipRect(right = size.width * draw.value) {
                drawPath(area, Brush.verticalGradient(listOf(Palette.Tangerine.copy(alpha = 0.35f), Color.Transparent)))
                drawPath(line, Palette.Tangerine, style = Stroke(width = 6f, cap = StrokeCap.Round))
                coords.forEach { drawCircle(Palette.Tangerine, radius = 7f, center = it) }
            }
            // Marker: a guide line and a ring, gliding between points.
            if (draw.value >= 1f && coords.size > 1) {
                val lo = marker.toInt().coerceIn(0, coords.lastIndex)
                val hi = (lo + 1).coerceAtMost(coords.lastIndex)
                val f = marker - lo
                val at = Offset(coords[lo].x + (coords[hi].x - coords[lo].x) * f, coords[lo].y + (coords[hi].y - coords[lo].y) * f)
                drawLine(Palette.Tangerine.copy(alpha = 0.4f), Offset(at.x, 0f), Offset(at.x, size.height), strokeWidth = 2f)
                drawCircle(Palette.Tangerine.copy(alpha = 0.25f), radius = 18f, center = at)
                drawCircle(Palette.Tangerine, radius = 9f, center = at)
                drawCircle(Color.White, radius = 4f, center = at)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEachIndexed { i, (label, _) ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (i == selected) Palette.Tangerine else labelColor,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** Side-by-side bars per month: income, then spending. Bars grow in; tap a month to read it. */
@Composable
private fun IncomeSpendBars(months: List<MonthTotals>, incomeColor: Color, spendColor: Color, modifier: Modifier) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val haptics = LocalHapticFeedback.current
    var selected by remember(months) { mutableIntStateOf(months.lastIndex) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(months) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(800, easing = Motion.EmphasizedDecelerate))
    }
    val slide by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), tween(Motion.MEDIUM, easing = Motion.Emphasized), label = "barSelection")

    Column(modifier) {
        months.getOrNull(selected)?.let { m ->
            Text(
                "${m.label}: income ${Money.format(m.income)} · spent ${Money.format(m.spent)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics {
                    contentDescription = "Income and spending by month: " + months.joinToString(", ") {
                        "${it.label}: spent ${Money.format(it.spent)}, income ${Money.format(it.income)}"
                    }
                }
                .pointerInput(months) {
                    detectTapGestures { tap ->
                        if (months.isEmpty()) return@detectTapGestures
                        val i = (tap.x / (size.width.toFloat() / months.size)).toInt().coerceIn(0, months.lastIndex)
                        if (i != selected) {
                            selected = i
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
        ) {
            if (months.isEmpty()) return@Canvas
            val max = months.maxOf { maxOf(it.spent, it.income) }.coerceAtLeast(1L).toFloat()
            val groupWidth = size.width / months.size
            val barWidth = groupWidth * 0.28f
            // A soft highlight slides behind the selected month.
            drawRoundRect(
                color = highlight,
                topLeft = Offset(slide * groupWidth + groupWidth * 0.08f, 0f),
                size = Size(groupWidth * 0.84f, size.height),
                cornerRadius = CornerRadius(groupWidth * 0.2f, groupWidth * 0.2f),
            )
            months.forEachIndexed { i, m ->
                val left = i * groupWidth + groupWidth / 2 - barWidth - 2f
                val dim = if (i == selected) 1f else 0.45f
                listOf(m.income to incomeColor, m.spent to spendColor).forEachIndexed { j, (value, color) ->
                    val h = (value / max) * size.height * 0.92f * grow.value
                    if (h > 0f) {
                        drawRoundRect(
                            color = color.copy(alpha = dim),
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
            months.forEachIndexed { i, m ->
                Text(
                    m.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (i == selected) MaterialTheme.colorScheme.onSurface else labelColor,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * The month as a calendar: each day tinted by how much was spent (darker = more). Tap a day to see
 * its total. Uses the phone's first day of the week.
 */
@Composable
internal fun SpendCalendar(monthStart: Long, txns: List<TransactionEntity>, modifier: Modifier = Modifier) {
    val cal = remember(monthStart) { Calendar.getInstance().apply { timeInMillis = monthStart } }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDow = cal.firstDayOfWeek
    val lead = (cal.get(Calendar.DAY_OF_WEEK) - firstDow + 7) % 7
    val perDay = remember(txns) {
        txns.groupBy { Calendar.getInstance().apply { timeInMillis = it.timestamp }.get(Calendar.DAY_OF_MONTH) }
            .mapValues { (_, l) -> Totals.spent(l) to l.count { it.type == TxnType.DEBIT } }
    }
    val max = (perDay.values.maxOfOrNull { it.first } ?: 0L).coerceAtLeast(1L)
    var picked by remember(monthStart) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val weekdayNames = remember(firstDow) {
        // Short names ("Mon"), one line, so they never wrap however narrow the phone.
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        val c = Calendar.getInstance()
        (0 until 7).map { i ->
            c.set(Calendar.DAY_OF_WEEK, ((firstDow - 1 + i) % 7) + 1)
            fmt.format(c.time)
        }
    }
    val heat = Palette.Tangerine
    val ink = MaterialTheme.colorScheme.onSurface

    SoftCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            val p = picked
            val label = if (p == null) {
                "Tap a day to see what was spent"
            } else {
                val (paise, count) = perDay[p] ?: (0L to 0)
                val date = Calendar.getInstance().apply { timeInMillis = monthStart; set(Calendar.DAY_OF_MONTH, p) }.time
                SimpleDateFormat("EEE, d MMM", LocalLocale.current.platformLocale).format(date) + ": " +
                    if (count == 0) "nothing spent" else masked(Money.format(paise)) + " · $count payment" + if (count == 1) "" else "s"
            }
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = if (p == null) MaterialTheme.colorScheme.onSurfaceVariant else ink,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Row(Modifier.fillMaxWidth()) {
                weekdayNames.forEach {
                    Text(
                        it.take(3), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val cells = lead + daysInMonth
            val rows = (cells + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val day = r * 7 + c - lead + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (day in 1..daysInMonth) {
                                val paise = perDay[day]?.first ?: 0L
                                val strength = if (paise <= 0L) 0f else 0.18f + 0.72f * (paise.toFloat() / max)
                                val selected = picked == day
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clip(MaterialTheme.shapes.small)
                                        .background(
                                            if (paise > 0L) heat.copy(alpha = strength)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        )
                                        .then(
                                            if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, MaterialTheme.shapes.small)
                                            else Modifier,
                                        )
                                        .selectable(selected = selected) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            picked = if (selected) null else day
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "$day",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (strength > 0.6f) Color(0xFF1E0E02) else ink,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
