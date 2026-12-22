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

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import app.project.expenseapp.data.Search as TxnSearch
import app.project.expenseapp.data.Tags
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.util.Money
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.Palette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalLocale

/** Entries per page on the All transactions screen. */
const val PAGE_SIZE = 20

/** Which entries are on [page] (1-based), and how many pages there are. */
internal fun <T> pageOf(items: List<T>, page: Int, size: Int = PAGE_SIZE): Pair<List<T>, Int> {
    val pages = maxOf(1, (items.size + size - 1) / size)
    val p = page.coerceIn(1, pages)
    return items.subList((p - 1) * size, minOf(items.size, p * size)) to pages
}

/** Page numbers to show: always first and last, the current one and its neighbours; 0 = "…". */
internal fun pageButtons(current: Int, pages: Int): List<Int> {
    if (pages <= 7) return (1..pages).toList()
    val keep = sortedSetOf(1, pages, current - 1, current, current + 1).filter { it in 1..pages }
    val out = mutableListOf<Int>()
    keep.forEachIndexed { i, n ->
        if (i > 0 && n - keep[i - 1] > 1) out += 0
        out += n
    }
    return out
}

/** Every transaction, newest first, 20 per page, with search and a day filter. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllTransactionsScreen(vm: MainViewModel, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val list by vm.shownTransactions.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val scope by vm.scope.collectAsStateWithLifecycle()
    val names by vm.memberNames.collectAsStateWithLifecycle()
    val inFamily = family is FamilyState.Active
    val showPayer = inFamily && scope == Scope.FAMILY

    var query by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableLongStateOf(0L) } // 0 = any day
    var direction by rememberSaveable { mutableStateOf("") } // "" = both, else TxnType
    val recentSearches by vm.recentSearches.collectAsStateWithLifecycle()
    // Remember the search when leaving the screen.
    val latestQuery = rememberUpdatedState(query)
    DisposableEffect(Unit) { onDispose { vm.rememberSearch(latestQuery.value) } }
    var page by rememberSaveable { mutableIntStateOf(1) }
    var showCalendar by remember { mutableStateOf(false) }

    val parsed = remember(query) { TxnSearch.parse(query) }
    val filtered = remember(list, parsed, day, direction) {
        list.filter {
            (day == 0L || startOfDay(it.timestamp) == day) &&
                (direction.isEmpty() || it.type == direction) &&
                TxnSearch.matches(it, parsed)
        }
    }
    val popularTags = remember(list) { Tags.popular(list) }
    val filtering = !parsed.isEmpty || day != 0L || direction.isNotEmpty()
    val (pageItems, pages) = remember(filtered, page) { pageOf(filtered, page) }
    val current = page.coerceIn(1, pages)
    val grouped = remember(pageItems) { pageItems.groupBy { startOfDay(it.timestamp) } }
    val listState = rememberLazyListState()
    val coroutines = rememberCoroutineScope()
    fun goTo(p: Int) {
        page = p
        coroutines.launch { listState.scrollToItem(0) }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            ScreenTitle(
                "All transactions",
                subtitle = "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"}",
                onBack = onBack,
                trailing = { if (inFamily) ScopeToggle(scope, onChange = { vm.scope.value = it; page = 1 }) },
            )
        }
        item {
            SearchField(query, onChange = { query = it; page = 1 }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (query.isEmpty() && recentSearches.isNotEmpty()) {
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.History, contentDescription = "Recent searches", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    recentSearches.forEach { r -> IconPill(null, r, false, Palette.Tangerine) { query = r; page = 1 } }
                    TextButton(onClick = { vm.clearSearches() }) { Text("Clear") }
                }
            }
        }
        if (popularTags.isNotEmpty()) {
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    popularTags.forEach { tag ->
                        val on = tag in parsed.tags
                        IconPill(null, "#$tag", on, Palette.Mint) {
                            query = if (on) {
                                query.split(Regex("""\s+""")).filterNot { it.equals("#$tag", ignoreCase = true) }.joinToString(" ")
                            } else {
                                (query.trim() + " #$tag").trim()
                            }
                            page = 1
                        }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconPill(null, "Money out", direction == TxnType.DEBIT, Palette.Tangerine) {
                    direction = if (direction == TxnType.DEBIT) "" else TxnType.DEBIT; page = 1
                }
                IconPill(null, "Money in", direction == TxnType.CREDIT, Palette.Tangerine) {
                    direction = if (direction == TxnType.CREDIT) "" else TxnType.CREDIT; page = 1
                }
                if (day == 0L) {
                    IconPill(Icons.Rounded.CalendarMonth, "Pick a day", false, Palette.Tangerine) { showCalendar = true }
                } else {
                    IconPill(Icons.Rounded.CalendarMonth, SimpleDateFormat("EEE, d MMM yyyy", LocalLocale.current.platformLocale).format(Date(day)), true, Palette.Tangerine) {
                        showCalendar = true
                    }
                    IconPill(Icons.Rounded.Close, "Any day", false, Palette.Tangerine) { day = 0L; page = 1 }
                }
            }
        }

        if (filtering && filtered.isNotEmpty()) {
            item {
                val out = Totals.spent(filtered)
                val inn = Totals.income(filtered)
                Text(
                    buildString {
                        append("These entries: ")
                        append(Money.format(out)).append(" spent")
                        if (inn > 0) append(" · ").append(Money.format(inn)).append(" income")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Search,
                    title = if (list.isEmpty()) "Nothing logged yet" else "No matches",
                    text = if (list.isEmpty()) "Entries show up here as they're logged." else "Try another word, tag or day. You can also search >500, <200, #tag or a month like march.",
                )
            }
        }

        transactionGroups(grouped, showPayer, names, onOpen, canDelete = { vm.canEdit(it) }, onDelete = { vm.delete(it.id) {} })

        if (pages > 1) {
            item { Pager(current, pages, ::goTo) }
        }
    }

    if (showCalendar) {
        val state = rememberDatePickerState(initialSelectedDateMillis = localDayToUtcPicker(if (day != 0L) day else startOfDay(System.currentTimeMillis())))
        DatePickerDialog(
            onDismissRequest = { showCalendar = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { day = utcPickerToLocalDay(it); page = 1 }
                    showCalendar = false
                }) { Text("Show") }
            },
            dismissButton = { TextButton(onClick = { showCalendar = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

/** ‹ 1 … 4 5 6 … 12 › */
@Composable
private fun Pager(page: Int, pages: Int, onPage: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onPage(page - 1) }, enabled = page > 1) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
        }
        pageButtons(page, pages).forEach { n ->
            if (n == 0) {
                Text("…", modifier = Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val selected = n == page
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (selected) Palette.Tangerine else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { onPage(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$n",
                        color = if (selected) Color(0xFF1E0E02) else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
        IconButton(onClick = { onPage(page + 1) }, enabled = page < pages) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
        }
    }
}
