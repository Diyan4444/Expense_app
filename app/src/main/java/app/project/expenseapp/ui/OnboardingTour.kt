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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.project.expenseapp.ui.theme.Palette
import kotlinx.coroutines.launch

private class TourPage(val icon: ImageVector, val tint: Color, val title: String, val lines: List<String>)

private val pages = listOf(
    TourPage(
        Icons.Rounded.Sms, Palette.Tangerine, "Payments log themselves",
        listOf(
            "UPI, card and bank SMS become entries on their own. Nothing leaves your phone to read them.",
            "Tap the notification to pick a category. For cash, tap the + button.",
        ),
    ),
    TourPage(
        Icons.Rounded.Savings, Palette.Mint, "Money in, three kinds",
        listOf(
            "Money back (a refund, a friend paying you back) lowers your spending.",
            "Earnings (salary, a sale) count as income. Not counted (moving money between your own accounts, a loan) is neither.",
            "Paid for someone? Turn that on in the entry and it shows under Owed to you until they pay.",
        ),
    ),
    TourPage(
        Icons.Rounded.Search, Palette.Sky, "Find anything",
        listOf(
            "Add #tags in a note, like #goatrip, to group spending across categories.",
            "Search understands #tags, amounts like >500 or <=450, and month names like march.",
            "Swipe an entry left to delete it. Undo is always one tap away.",
        ),
    ),
    TourPage(
        Icons.Rounded.Groups, Palette.Pink, "Better together",
        listOf(
            "Create a family or join one with its code or a WhatsApp link.",
            "Switch between Mine and Family on Home and Insights. \"Only me\" entries stay yours.",
            "Settle up shows who owes whom if you split shared spending equally.",
        ),
    ),
)

/** Four swipeable cards shown once after the first sign-in (and from Settings, any time). */
@Composable
fun OnboardingTour(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            if (last) Spacer(Modifier.height(48.dp)) else TextButton(onClick = onDone) { Text("Skip") }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.padding(24.dp).pulseRings(page.tint)) {
                    IconTile(page.icon, page.tint, size = 96.dp, circle = true)
                }
                Spacer(Modifier.height(16.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                page.lines.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .semantics { contentDescription = "Page ${pager.currentPage + 1} of ${pages.size}" },
            horizontalArrangement = Arrangement.Center,
        ) {
            pages.indices.forEach { i ->
                val selected = i == pager.currentPage
                val w by animateDpAsState(if (selected) 22.dp else 8.dp, label = "dot")
                val c by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    label = "dotColor",
                )
                Box(Modifier.padding(horizontal = 4.dp).size(width = w, height = 8.dp).clip(CircleShape).background(c))
            }
        }
        Box(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            GradientButton(
                text = if (last) "Start using the app" else "Next",
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            )
        }
    }
}
