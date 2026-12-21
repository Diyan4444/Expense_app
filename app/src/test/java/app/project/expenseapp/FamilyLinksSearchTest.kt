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

import app.project.expenseapp.data.Categories
import app.project.expenseapp.data.Matching
import app.project.expenseapp.data.Search
import app.project.expenseapp.data.Tags
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.family.InviteLinks
import app.project.expenseapp.util.UpdateCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Invite links, money-in kinds, "Paid for someone", hashtags, search and the update check. */
class FamilyLinksSearchTest {

    private fun expense(paise: Long, category: String, note: String = "", at: Long = 1_000L) =
        TransactionEntity(userId = "me", amountPaise = paise, type = TxnType.DEBIT, method = "UPI", timestamp = at, category = category, note = note)

    private fun credit(paise: Long, category: String) =
        TransactionEntity(userId = "me", amountPaise = paise, type = TxnType.CREDIT, method = "UPI", timestamp = 2_000L, category = category)

    // ---------- Invite links ----------

    @Test
    fun inviteCodeIsReadFromBothLinkForms() {
        assertEquals("K7P2QX", InviteLinks.codeFrom("https", "my-app.web.app", "/join/K7P2QX"))
        assertEquals("K7P2QX", InviteLinks.codeFrom("https", "my-app.web.app", "/join/k7p2qx/"))
        assertEquals("K7P2QX", InviteLinks.codeFrom("familyexpenses", "join", "/K7P2QX"))
        assertNull(InviteLinks.codeFrom("https", "my-app.web.app", "/other/K7P2QX"))
        assertNull(InviteLinks.codeFrom("https", "my-app.web.app", "/join/SHORT"))
        assertNull(InviteLinks.codeFrom("mailto", null, "x"))
    }

    // ---------- Money in ----------

    @Test
    fun paidBackLowersSpendingAndIsNotIncome() {
        val dinner = expense(100_000, "Food & Dining")
        val back = credit(75_000, Categories.PAID_BACK).copy(refundOf = dinner.uuid)
        val list = listOf(dinner, back)
        assertEquals(25_000L, Totals.spent(list))
        assertEquals(0L, Totals.income(list))
        assertEquals(25_000L, Totals.byCategory(list)["Food & Dining"])
    }

    @Test
    fun selfTransferAndBorrowedAreNeitherIncomeNorSpending() {
        val list = listOf(credit(500_000, Categories.SELF_TRANSFER), credit(200_000, Categories.BORROWED), credit(1_000_000, "Salary"))
        assertEquals(1_000_000L, Totals.income(list))
        assertEquals(0L, Totals.spent(list))
    }

    @Test
    fun everyIncomeCategoryIsInExactlyOneGroup() {
        val grouped = Categories.INCOME_GROUPS.flatMap { it.second }
        assertEquals(Categories.INCOME.toSet(), grouped.toSet())
        assertEquals(grouped.size, grouped.toSet().size)
        assertTrue(Categories.isMoneyBack("refund"))
        assertTrue(Categories.isMoneyBack("Paid back to me"))
        assertFalse(Categories.isMoneyBack("Salary"))
    }

    // ---------- Paid for someone ----------

    @Test
    fun owedToMeShrinksAsMoneyComesBack() {
        val dinner = expense(120_000, "Food & Dining", note = "Dinner").copy(owedBy = "Ravi", owedPaise = 80_000)
        assertEquals(80_000L, Totals.owedToMe(listOf(dinner)).single().second)

        val part = credit(30_000, Categories.PAID_BACK).copy(refundOf = dinner.uuid)
        assertEquals(50_000L, Totals.owedToMe(listOf(dinner, part)).single().second)

        val rest = credit(50_000, Categories.PAID_BACK).copy(refundOf = dinner.uuid)
        assertTrue(Totals.owedToMe(listOf(dinner, part, rest)).isEmpty())
    }

    @Test
    fun paybackIsMatchedByNameAndAmount() {
        val dinner = expense(120_000, "Food & Dining").copy(owedBy = "Ravi, Amit", owedPaise = 80_000)
        val open = Totals.owedToMe(listOf(dinner))
        assertEquals(dinner.uuid, Matching.paybackFor("RAVI KUMAR", 40_000, open)?.uuid)
        assertEquals(dinner.uuid, Matching.paybackFor("amit.s@okaxis", 80_000, open)?.uuid)
        assertNull(Matching.paybackFor("RAVI KUMAR", 90_000, open)) // more than is owed
        assertNull(Matching.paybackFor("SWIGGY", 40_000, open))
        assertNull(Matching.paybackFor(null, 40_000, open))
    }

    // ---------- Tags and search ----------

    @Test
    fun hashtagsInTheNoteBecomeTags() {
        assertEquals(listOf("goatrip", "friends"), Tags.fromNote("Dinner #GoaTrip with #friends #goatrip"))
        assertEquals("old, goatrip", Tags.merge(listOf("old", " "), "Beach #goatrip"))
        // Tags typed with a # in the old Tags field are read without it.
        val old = expense(20_000, "Groceries").copy(tags = "#vegetables, #tomato")
        assertEquals(listOf("vegetables", "tomato"), Tags.of(old))
        assertEquals(listOf(old), listOf(old).filter { Search.matches(it, Search.parse("#tomato")) })
    }

    @Test
    fun searchUnderstandsTagsAmountsAndMonths() {
        val march = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 10, 12, 0) }.timeInMillis
        val april = Calendar.getInstance().apply { set(2026, Calendar.APRIL, 10, 12, 0) }.timeInMillis
        val swiggy = expense(45_000, "Food & Dining", note = "Swiggy #goatrip", at = march)
        val petrol = expense(150_000, "Fuel", at = april)
        val list = listOf(swiggy, petrol)
        fun find(q: String) = list.filter { Search.matches(it, Search.parse(q)) }

        assertEquals(listOf(swiggy), find("#goatrip"))
        assertEquals(listOf(petrol), find(">500"))
        assertEquals(listOf(swiggy), find("<=450"))
        assertEquals(listOf(swiggy), find("march"))
        assertEquals(listOf(swiggy), find("swiggy mar"))
        assertEquals(listOf(petrol), find("petrol")) // another word for Fuel
        assertTrue(find("swiggy april").isEmpty())
        assertEquals(list, find(""))
    }

    // ---------- Same layout on every phone ----------

    @Test
    fun interfaceScalesWithScreenWidth() {
        assertEquals(1f, app.project.expenseapp.ui.theme.uiScaleFor(411), 0.001f)
        assertEquals(384f / 411f, app.project.expenseapp.ui.theme.uiScaleFor(384), 0.001f) // Samsung S25
        assertEquals(0.92f, app.project.expenseapp.ui.theme.uiScaleFor(300), 0.001f) // never smaller
        assertEquals(1.12f, app.project.expenseapp.ui.theme.uiScaleFor(500), 0.001f) // never bigger
        assertEquals(1f, app.project.expenseapp.ui.theme.uiScaleFor(800), 0.001f) // tablets unchanged
    }

    // ---------- Update check ----------

    @Test
    fun versionsCompareNumberByNumber() {
        assertTrue(UpdateCheck.isNewer("v0.3.0", "0.2.0"))
        assertTrue(UpdateCheck.isNewer("0.10.0", "0.9.5"))
        assertFalse(UpdateCheck.isNewer("v0.2.0", "0.2.0"))
        assertFalse(UpdateCheck.isNewer("0.1.9", "0.2.0"))
        assertFalse(UpdateCheck.isNewer("latest", "0.2.0"))
    }
}
