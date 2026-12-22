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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import app.project.expenseapp.data.ReportPdf
import app.project.expenseapp.data.Spread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.BudgetLevel
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.MonthlyReport
import app.project.expenseapp.data.ReportData
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalLocale

private val Ink = Color(0xFF1E0E02)

/**
 * The month as swipeable story cards: total, who spent the most, where it went, biggest spend,
 * budgets and subscriptions. In a family it covers the family's shared entries; otherwise your own.
 * Opens on last month (the report announced on the 1st); arrows switch month.
 */
@Composable
fun MonthlyReportScreen(vm: MainViewModel, onBack: () -> Unit) {
    val list by vm.budgetTransactions.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val bills by vm.commitments.collectAsStateWithLifecycle()
    val names by vm.memberNames.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val inFamily = family is FamilyState.Active

    val currentMonth = remember { startOfMonth(System.currentTimeMillis()) }
    var monthStart by rememberSaveable { mutableLongStateOf(MonthlyReport.lastFinishedMonthStart(System.currentTimeMillis())) }
    val report = remember(list, budgets, bills, monthStart) { MonthlyReport.build(list, monthStart, budgets, bills) }
    val monthName = SimpleDateFormat("MMMM yyyy", LocalLocale.current.platformLocale).format(Date(monthStart))
    val context = LocalContext.current
    val coroutines = rememberCoroutineScope()
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val title = (if (inFamily) "Family report " else "Report ") + monthName
            val entries = Spread.forMonth(list, monthStart)
            coroutines.launch {
                val message = try {
                    val count = withContext(Dispatchers.IO) {
                        ReportPdf.write(context, uri, title, report, entries) { uid -> names[uid] ?: "Former member" }
                    }
                    "PDF saved with $count entries"
                } catch (e: Exception) {
                    "Couldn't save the PDF: ${e.message ?: "unknown error"}"
                }
                vm.showMessage(message)
            }
        }
    }
    val isCurrent = monthStart == currentMonth
    fun nameOf(uid: String) = if (uid == user?.uid) "You" else names[uid] ?: "Former member"

    val pages = buildList<@Composable () -> Unit> {
        add { TotalPage(report, monthName, isCurrent) }
        if (report.spent > 0) {
            if (inFamily && report.byMember.isNotEmpty()) add { MembersPage(report, ::nameOf) } else add { MethodsPage(report) }
            if (report.byCategory.isNotEmpty()) add { CategoriesPage(report) }
            if (report.biggest != null) add { BiggestPage(report) }
        }
        if (report.budgets.isNotEmpty()) add { BudgetsPage(report) }
        if (report.subscriptions.isNotEmpty()) add { SubscriptionsPage(report) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(if (inFamily) "Family report" else "Monthly report", onBack = onBack) {
            IconButton(onClick = { savePdf.launch("Report ${monthName}.pdf") }) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Save as PDF")
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { monthStart = MonthlyReport.shiftMonth(monthStart, -1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                if (isCurrent) "$monthName (so far)" else monthName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = { if (!isCurrent) monthStart = MonthlyReport.shiftMonth(monthStart, 1) }, enabled = !isCurrent) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
        Spacer(Modifier.height(12.dp))

        val pagerState = rememberPagerState(pageCount = { pages.size })
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            key = { "$monthStart-$it" },
        ) { page ->
            // Cards shrink and fade a little as they slide away, so swiping feels like flipping stories.
            Box(
                Modifier.graphicsLayer {
                    val offset = kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                    val scale = 1f - 0.08f * offset
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - 0.35f * offset
                },
            ) { pages[page]() }
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(pages.size) { i ->
                val selected = pagerState.currentPage == i
                val dot by animateDpAsState(if (selected) 22.dp else 7.dp, tween(Motion.MEDIUM, easing = Motion.Emphasized), label = "dot")
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .height(7.dp)
                        .width(dot)
                        .clip(CircleShape)
                        .background(if (selected) Palette.Tangerine else MaterialTheme.colorScheme.outline),
                )
            }
        }
    }
}

// ---------- Pages ----------

@Composable
private fun StoryCard(color: Color, eyebrow: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(color)
            .storyPattern(title.hashCode())
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text(eyebrow.uppercase(), color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(title, color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
private fun InkBar(label: String, value: String, fraction: Float, highlight: Boolean) {
    Column(Modifier.padding(vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, color = Ink, style = MaterialTheme.typography.titleMedium,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(value, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(Ink.copy(alpha = 0.12f))) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0.03f, 1f)).height(12.dp).clip(CircleShape)
                    .background(if (highlight) Ink else Ink.copy(alpha = 0.55f)),
            )
        }
    }
}

@Composable
private fun TotalPage(r: ReportData, monthName: String, isCurrent: Boolean) {
    StoryCard(Palette.Tangerine, monthName, if (isCurrent) "Your month so far" else "Your month in money") {
        if (!r.hasData) {
            Text("Nothing was logged this month.", color = Ink, style = MaterialTheme.typography.titleMedium)
            return@StoryCard
        }
        Text("Spent", color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.titleMedium)
        FitText(Money.format(r.spent), MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), Ink)
        r.changePercent?.let { change ->
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    change > 0 -> "▲ $change% more than last month"
                    change < 0 -> "▼ ${-change}% less than last month"
                    else -> "Same as last month"
                },
                color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniStat("Income", Money.format(r.income), Modifier.weight(1f))
            MiniStat("Payments", "${r.payments}", Modifier.weight(1f))
        }
        if (r.yearly.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(
                "Includes ${r.yearly.size} yearly payment${if (r.yearly.size == 1) "" else "s"} counted at 1/12: " +
                    r.yearly.joinToString(", ") { "${CategoryStyle.categoryOf(it)} ${Money.format(it.amountPaise)}" },
                color = Ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("Swipe for the rest →", color = Ink.copy(alpha = 0.6f), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(Color.White.copy(alpha = 0.3f)).padding(14.dp)) {
        Text(label, color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
        Text(value, color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun MembersPage(r: ReportData, nameOf: (String) -> String) {
    val top = r.byMember.first()
    val max = top.second.toFloat()
    StoryCard(Palette.Mint, "Who spent the most", "${nameOf(top.first)} led the way") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Ink, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "${Money.format(top.second)}, ${percentOf(top.second, r.spent)} of the family's spending",
                color = Ink, style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(Modifier.height(18.dp))
        r.byMember.forEachIndexed { i, (uid, paise) ->
            InkBar("${i + 1}. ${nameOf(uid)}", Money.format(paise), paise / max, highlight = i == 0)
        }
    }
}

@Composable
private fun MethodsPage(r: ReportData) {
    val max = r.byMethod.firstOrNull()?.second?.toFloat() ?: 1f
    StoryCard(Palette.Mint, "How you paid", "Mostly ${CategoryStyle.methodLabel(r.byMethod.firstOrNull()?.first ?: "CASH")}") {
        r.byMethod.forEachIndexed { i, (method, paise) ->
            InkBar(CategoryStyle.methodLabel(method), Money.format(paise), paise / max, highlight = i == 0)
        }
    }
}

@Composable
private fun CategoriesPage(r: ReportData) {
    val top = r.byCategory.first()
    val max = top.second.toFloat()
    StoryCard(Palette.Amber, "Where it went", "Top sector: ${top.first}") {
        Text(
            "${Money.format(top.second)}, ${percentOf(top.second, r.spent)} of everything spent",
            color = Ink, style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(18.dp))
        r.byCategory.take(7).forEachIndexed { i, (name, paise) ->
            InkBar(name, Money.format(paise), paise / max, highlight = i == 0)
        }
        if (r.byCategory.size > 7) {
            val rest = r.byCategory.drop(7).sumOf { it.second }
            Text("+ ${r.byCategory.size - 7} more: ${Money.format(rest)}", color = Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun BiggestPage(r: ReportData) {
    val big = r.biggest ?: return
    StoryCard(Palette.Pink, "Biggest single spend", Money.format(big.amountPaise)) {
        Text(
            CategoryStyle.categoryOf(big) + (big.counterparty?.let { " · $it" } ?: "") +
                " on " + SimpleDateFormat("d MMMM", LocalLocale.current.platformLocale).format(Date(big.timestamp)),
            color = Ink, style = MaterialTheme.typography.titleMedium,
        )
        r.busiestDay?.let { (day, paise) ->
            Spacer(Modifier.height(28.dp))
            Text("Busiest day", color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(
                SimpleDateFormat("EEEE, d MMMM", LocalLocale.current.platformLocale).format(Date(day)),
                color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            )
            Text("${Money.format(paise)} spent that day", color = Ink, style = MaterialTheme.typography.titleMedium)
        }
        if (r.payments > 0) {
            Spacer(Modifier.height(28.dp))
            Text("Average payment", color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            val yearlyShare = r.yearly.sumOf { it.amountPaise }
            Text(Money.format((r.spent - yearlyShare).coerceAtLeast(0) / r.payments), color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BudgetsPage(r: ReportData) {
    val over = r.budgets.count { it.level == BudgetLevel.OVER }
    StoryCard(
        Palette.Teal, "Budgets",
        when (over) {
            0 -> "All budgets kept"
            1 -> "1 budget crossed"
            else -> "$over budgets crossed"
        },
    ) {
        r.budgets.forEach { u ->
            val name = u.budget.category.ifEmpty { "Overall" }
            val text = if (u.remainingPaise >= 0) {
                "${Money.format(u.spentPaise)} of ${Money.format(u.budget.limitPaise)}"
            } else {
                "Over by ${Money.format(-u.remainingPaise)}"
            }
            InkBar(name, text, u.fraction, highlight = u.level == BudgetLevel.OVER)
        }
    }
}

@Composable
private fun SubscriptionsPage(r: ReportData) {
    StoryCard(Palette.Lime, "Still subscribed", "${Money.format(r.subscriptionsPerMonth)} a month") {
        Text(
            "${r.subscriptions.size} subscription${if (r.subscriptions.size == 1) " is" else "s are"} running. Not using one? Cancel it before it renews.",
            color = Ink, style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(18.dp))
        r.subscriptions.sortedByDescending { MonthlyReport.perMonth(it) }.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = Ink.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(s.title, color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "${Money.format(s.amountPaise)} ${Frequency.label(s.frequency).lowercase()}",
                    color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun percentOf(part: Long, whole: Long): String = if (whole > 0) "${(part * 100 / whole)}%" else "0%"
