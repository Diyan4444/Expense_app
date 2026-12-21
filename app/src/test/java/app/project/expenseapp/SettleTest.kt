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

import app.project.expenseapp.data.Settle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettleTest {
    @Test
    fun twoPeopleOnePaidEverything() {
        val r = Settle.equalSplit(mapOf("a" to 1000L), listOf("a", "b"))
        assertEquals(500L, r.share)
        assertEquals(listOf(Settle.Transfer("b", "a", 500L)), r.transfers)
    }

    @Test
    fun alreadyEvenNeedsNothing() {
        val r = Settle.equalSplit(mapOf("a" to 300L, "b" to 300L, "c" to 300L), listOf("a", "b", "c"))
        assertTrue(r.transfers.isEmpty())
    }

    @Test
    fun balancesAlwaysAddUpToZero() {
        val r = Settle.equalSplit(mapOf("a" to 1001L, "b" to 0L, "c" to 0L), listOf("a", "b", "c"))
        assertEquals(0L, r.balance.values.sum())
        // 1001 / 3 = 333 r 2: "a" carries the extra paisa, so is owed 1001 - 334 = 667.
        assertEquals(667L, r.balance.getValue("a"))
        assertEquals(667L, r.transfers.sumOf { it.paise })
    }

    @Test
    fun threePeopleFewestPayments() {
        // a paid 900, b paid 300, c paid 0: share 400. b owes 100, c owes 400, a is owed 500.
        val r = Settle.equalSplit(mapOf("a" to 900L, "b" to 300L), listOf("a", "b", "c"))
        assertEquals(400L, r.share)
        assertEquals(2, r.transfers.size)
        assertEquals(500L, r.transfers.filter { it.to == "a" }.sumOf { it.paise })
    }

    @Test
    fun nobodyInTheFamily() {
        assertTrue(Settle.equalSplit(mapOf("a" to 10L), emptyList()).transfers.isEmpty())
    }
}
