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

import app.project.expenseapp.data.BackupData
import app.project.expenseapp.data.BackupFormat
import app.project.expenseapp.data.BackupFormatException
import app.project.expenseapp.data.BudgetEntity
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.History
import app.project.expenseapp.data.HistoryEntry
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Family permissions, backup restore validation and edit history. */
class FamilyAndBackupTest {

    // ---------- Permissions (mirror firestore.rules) ----------

    @Test
    fun onlyOwnerAndAdminsManage() {
        assertTrue(FamilyPermissions.canInvite(Role.OWNER, 3))
        assertTrue(FamilyPermissions.canInvite(Role.ADMIN, 3))
        assertFalse(FamilyPermissions.canInvite(Role.MEMBER, 3))
        assertFalse(FamilyPermissions.canManageBudgets(Role.MEMBER))
        assertTrue(FamilyPermissions.canManageBills(Role.MEMBER))
        assertFalse(FamilyPermissions.canManageBills(Role.VIEWER))
    }

    @Test
    fun fifteenMemberLimit() {
        assertTrue(FamilyPermissions.canInvite(Role.OWNER, 14))
        assertFalse(FamilyPermissions.canInvite(Role.OWNER, 15))
        assertFalse(FamilyPermissions.canApprove(Role.ADMIN, 15))
    }

    @Test
    fun editingEntries() {
        assertTrue(FamilyPermissions.canEditEntry(Role.MEMBER, isCreator = true))
        assertFalse(FamilyPermissions.canEditEntry(Role.MEMBER, isCreator = false))
        assertFalse(FamilyPermissions.canEditEntry(Role.ADMIN, isCreator = false))
        assertFalse(FamilyPermissions.canEditEntry(Role.OWNER, isCreator = false))
        assertTrue(FamilyPermissions.canEditEntry(Role.ADMIN, isCreator = true))
        assertFalse(FamilyPermissions.canEditEntry(Role.VIEWER, isCreator = true))
        assertFalse(FamilyPermissions.canShareEntries(Role.VIEWER))
    }

    @Test
    fun roleChanges() {
        assertTrue(FamilyPermissions.canChangeRole(Role.OWNER, Role.MEMBER, Role.ADMIN))
        assertFalse(FamilyPermissions.canChangeRole(Role.ADMIN, Role.MEMBER, Role.ADMIN))
        assertTrue(FamilyPermissions.canChangeRole(Role.ADMIN, Role.MEMBER, Role.VIEWER))
        assertFalse(FamilyPermissions.canChangeRole(Role.ADMIN, Role.ADMIN, Role.MEMBER))
        assertFalse(FamilyPermissions.canChangeRole(Role.OWNER, Role.OWNER, Role.MEMBER))
        assertFalse(FamilyPermissions.canChangeRole(Role.OWNER, Role.MEMBER, Role.OWNER))
    }

    @Test
    fun removingAndLeaving() {
        assertFalse(FamilyPermissions.canRemove(Role.ADMIN, Role.OWNER))
        assertFalse(FamilyPermissions.canRemove(Role.ADMIN, Role.ADMIN))
        assertTrue(FamilyPermissions.canRemove(Role.OWNER, Role.ADMIN))
        assertFalse(FamilyPermissions.canLeave(Role.OWNER))
        assertTrue(FamilyPermissions.canLeave(Role.VIEWER))
        assertTrue(FamilyPermissions.canDeleteFamily(Role.OWNER))
        assertFalse(FamilyPermissions.canDeleteFamily(Role.ADMIN))
    }

    // ---------- Backup ----------

    private val sample = BackupData(
        transactions = listOf(
            TransactionEntity(userId = "a", amountPaise = 12_345, type = TxnType.DEBIT, method = "UPI", timestamp = 42L, category = "Fuel", tags = "Petrol", counterparty = "HP"),
            TransactionEntity(userId = "a", amountPaise = 500, type = TxnType.CREDIT, method = "BANK", timestamp = 43L, category = "Refund", refundOf = "abc"),
        ),
        budgets = listOf(BudgetEntity(userId = "a", category = "", limitPaise = 2_000_000)),
        commitments = listOf(
            CommitmentEntity(userId = "a", title = "Salary", category = "Salary", amountPaise = 5_000_000, method = "BANK", frequency = Frequency.MONTHLY, nextDue = 99L, type = TxnType.CREDIT),
        ),
    )

    @Test
    fun backupRoundTripKeepsEverythingAndAssignsOwner() {
        val text = BackupFormat.encode(sample, exportedAt = 1L)
        val back = BackupFormat.decode(text, owner = "restorer")
        assertEquals(2, back.transactions.size)
        assertEquals(12_345L, back.transactions[0].amountPaise)
        assertEquals("Fuel", back.transactions[0].category)
        assertEquals(sample.transactions[0].uuid, back.transactions[0].uuid)
        assertEquals("abc", back.transactions[1].refundOf)
        assertTrue(back.transactions.all { it.userId == "restorer" })
        assertEquals(2_000_000L, back.budgets[0].limitPaise)
        assertEquals(TxnType.CREDIT, back.commitments[0].type)
    }

    @Test
    fun rejectsOtherFilesAndNewerVersions() {
        expectFailure("""{"hello": 1}""")
        expectFailure("not json at all")
        expectFailure("""{"app":"family-expenses","version":99,"transactions":[]}""")
        expectFailure("""{"app":"family-expenses","version":3,"transactions":[{"amountPaise":-5,"timestamp":1}]}""")
    }

    private fun expectFailure(text: String) {
        try {
            BackupFormat.decode(text, "x")
            fail("Should have rejected: $text")
        } catch (e: BackupFormatException) {
            // expected
        }
    }

    // ---------- History ----------

    @Test
    fun historyKeepsNewestTwenty() {
        var json = "[]"
        repeat(25) { json = History.append(json, HistoryEntry(it.toLong(), "u", "Diyan", History.EDITED, "#$it")) }
        val list = History.parse(json)
        assertEquals(History.MAX, list.size)
        assertEquals("#24", list.last().detail)
    }

    @Test
    fun describeChangeListsWhatChanged() {
        val before = TransactionEntity(userId = "u", amountPaise = 2_000, type = TxnType.DEBIT, method = "CASH", timestamp = 1L)
        val after = before.copy(amountPaise = 2_500, category = "Fuel")
        val text = History.describeChange(before, after)
        assertTrue(text.contains("₹20 → ₹25"))
        assertTrue(text.contains("category Fuel"))
    }
}
