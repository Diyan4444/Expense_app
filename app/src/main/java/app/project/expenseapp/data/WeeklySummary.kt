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

package app.project.expenseapp.data

import app.project.expenseapp.util.Money
import java.util.Calendar

/** The Sunday-evening "your week" notification: numbers and wording, kept pure for tests. */
object WeeklySummary {
    data class Summary(
        val spent: Long,
        val previous: Long,
        val payments: Int,
        val topCategory: String?,
        val topPaise: Long,
    )

    fun of(week: List<TransactionEntity>, previousWeek: List<TransactionEntity>): Summary {
        val top = Totals.byCategory(week).maxByOrNull { it.value }
        return Summary(
            spent = Totals.spent(week),
            previous = Totals.spent(previousWeek),
            payments = week.count { it.type == TxnType.DEBIT && it.deletedAt == null && it.status != TxnStatus.IGNORED },
            topCategory = top?.key,
            topPaise = top?.value ?: 0L,
        )
    }

    fun title(s: Summary): String = "This week: ${Money.format(s.spent)} spent"

    fun text(s: Summary): String = buildString {
        append("${s.payments} payment${if (s.payments == 1) "" else "s"}")
        if (s.topCategory != null && s.topPaise > 0) append(", most on ${s.topCategory} (${Money.format(s.topPaise)})")
        append(". ")
        if (s.previous > 0) {
            val change = ((s.spent - s.previous) * 100 / s.previous).toInt()
            append(
                when {
                    change > 0 -> "$change% more than last week."
                    change < 0 -> "${-change}% less than last week."
                    else -> "Same as last week."
                },
            )
        }
    }.trim()

    /** Start (Monday 00:00 local) of the week containing [time]; used so each week is sent once. */
    fun weekStart(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis

    fun isSunday(time: Long): Boolean = Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
}
