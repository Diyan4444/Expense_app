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

import java.util.Calendar

/**
 * Yearly payments (insurance, annual fees, yearly loan payments...) entered once but counted as
 * 1/12 in every month of the calendar year they were paid in. A ₹12,00,000 premium paid on 15 July
 * shows as ₹1,00,000 in January, February ... December of that year.
 */
object Spread {
    const val NONE = ""
    const val YEARLY = "YEARLY"

    fun isYearly(t: TransactionEntity) = t.spread == YEARLY

    /** The part of [total] counted in month [monthIndex] (0 = January). December takes any leftover paise. */
    fun share(total: Long, monthIndex: Int): Long {
        val base = total / 12
        return if (monthIndex == 11) total - base * 11 else base
    }

    /** Typical monthly share, for labels like "₹1,00,000 a month". */
    fun monthly(total: Long): Long = total / 12

    /**
     * Entries that count in the month starting at [monthStart]: normal entries dated in that month,
     * plus every yearly entry of that year, as a copy whose amount is this month's share.
     */
    fun forMonth(list: List<TransactionEntity>, monthStart: Long): List<TransactionEntity> {
        val cal = Calendar.getInstance().apply { timeInMillis = monthStart }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        cal.add(Calendar.MONTH, 1)
        val monthEnd = cal.timeInMillis
        return list.mapNotNull { t ->
            when {
                isYearly(t) -> if (yearOf(t.timestamp) == year) t.copy(amountPaise = share(t.amountPaise, month)) else null
                t.timestamp >= monthStart && t.timestamp < monthEnd -> t
                else -> null
            }
        }
    }

    private fun yearOf(millis: Long) = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)
}
