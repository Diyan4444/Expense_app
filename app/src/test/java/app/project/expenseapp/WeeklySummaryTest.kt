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

package app.project.expenseapp

import app.project.expenseapp.data.WeeklySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WeeklySummaryTest {
    @Test
    fun saysMoreOrLessThanLastWeek() {
        val less = WeeklySummary.Summary(spent = 80_00, previous = 100_00, payments = 3, topCategory = "Food", topPaise = 50_00)
        assertTrue(WeeklySummary.text(less).endsWith("20% less than last week."))
        val more = less.copy(spent = 150_00)
        assertTrue(WeeklySummary.text(more).endsWith("50% more than last week."))
    }

    @Test
    fun noComparisonWithoutLastWeek() {
        val s = WeeklySummary.Summary(spent = 10_00, previous = 0, payments = 1, topCategory = null, topPaise = 0)
        assertEquals("1 payment.", WeeklySummary.text(s))
    }

    @Test
    fun weekStartsOnMonday() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 27, 21, 0) } // a Sunday
        assertTrue(WeeklySummary.isSunday(cal.timeInMillis))
        val start = Calendar.getInstance().apply { timeInMillis = WeeklySummary.weekStart(cal.timeInMillis) }
        assertEquals(Calendar.MONDAY, start.get(Calendar.DAY_OF_WEEK))
        assertEquals(21, start.get(Calendar.DAY_OF_MONTH))
    }
}
