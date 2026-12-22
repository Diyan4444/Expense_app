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

package app.project.expenseapp.family

import android.content.Context
import androidx.core.content.edit

object Role {
    const val OWNER = "OWNER"
    const val ADMIN = "ADMIN"
    const val MEMBER = "MEMBER"
    const val VIEWER = "VIEWER"

    fun label(role: String) = when (role) {
        OWNER -> "Owner"
        ADMIN -> "Admin"
        MEMBER -> "Member"
        VIEWER -> "Viewer"
        else -> role
    }

    fun describe(role: String) = when (role) {
        OWNER -> "Created the family. Full control."
        ADMIN -> "Invites, approves and manages members and budgets."
        MEMBER -> "Adds and edits their own entries; sees family spending."
        VIEWER -> "Sees family spending; their own entries stay private."
        else -> ""
    }
}

object MemberStatus {
    const val ACTIVE = "ACTIVE"
    const val PENDING = "PENDING"
}

data class FamilyMember(
    val uid: String,
    val displayName: String,
    val email: String,
    val role: String,
    val status: String,
    /** Household label: "Earner", "Grocery buyer", "Student"… free text. */
    val label: String,
)

sealed interface FamilyState {
    /** Not signed in, or still loading. */
    data object Loading : FamilyState

    data object None : FamilyState

    data class Pending(val familyId: String, val familyName: String) : FamilyState

    data class Active(
        val familyId: String,
        val name: String,
        val ownerId: String,
        val memberCount: Int,
        val me: FamilyMember,
        val members: List<FamilyMember>,
        /** The family's permanent invite code; null until an owner or admin first opens the family screen. */
        val inviteCode: String? = null,
        /** True: people with the code or link join at once. False: an owner or admin approves each request. */
        val autoApprove: Boolean = false,
    ) : FamilyState {
        val activeMembers get() = members.filter { it.status == MemberStatus.ACTIVE }
        val pendingMembers get() = members.filter { it.status == MemberStatus.PENDING }
        fun nameOf(uid: String): String = members.firstOrNull { it.uid == uid }?.displayName?.takeIf { it.isNotBlank() } ?: "Former member"
    }
}

/**
 * What each role may do. The same rules are enforced by the Firestore security rules
 * (firestore.rules); this copy only decides what the app shows.
 */
object FamilyPermissions {
    const val MAX_MEMBERS = 15

    private fun isAdmin(role: String) = role == Role.OWNER || role == Role.ADMIN

    fun canShareEntries(role: String) = role != Role.VIEWER
    /** Only the person who added an entry can edit or delete it, whatever their role. */
    fun canEditEntry(role: String, isCreator: Boolean) = isCreator && role != Role.VIEWER
    fun canManageBudgets(role: String) = isAdmin(role)
    fun canManageBills(role: String) = role != Role.VIEWER
    fun canDeleteBill(role: String) = isAdmin(role)
    fun canInvite(role: String, memberCount: Int) = isAdmin(role) && memberCount < MAX_MEMBERS
    fun canApprove(role: String, memberCount: Int) = isAdmin(role) && memberCount < MAX_MEMBERS
    fun canRename(role: String) = isAdmin(role)
    fun canLeave(role: String) = role != Role.OWNER
    fun canDeleteFamily(role: String) = role == Role.OWNER
    fun canTransferOwnership(role: String) = role == Role.OWNER

    /** Owner can set anyone (except themselves) to Admin/Member/Viewer; admins only switch Member <-> Viewer. */
    fun canChangeRole(actor: String, targetCurrent: String, newRole: String): Boolean = when {
        targetCurrent == Role.OWNER || newRole == Role.OWNER -> false
        actor == Role.OWNER -> newRole in listOf(Role.ADMIN, Role.MEMBER, Role.VIEWER)
        actor == Role.ADMIN -> targetCurrent != Role.ADMIN && newRole in listOf(Role.MEMBER, Role.VIEWER)
        else -> false
    }

    /** Owner removes anyone but themselves; admins remove members and viewers. */
    fun canRemove(actor: String, target: String): Boolean = when {
        target == Role.OWNER -> false
        actor == Role.OWNER -> true
        actor == Role.ADMIN -> target != Role.ADMIN
        else -> false
    }
}

/**
 * The current family, saved on the phone so background work (SMS receiver, reminders) knows where
 * to file things without waiting for the network.
 */
object FamilyPrefs {
    private const val PREFS = "family"

    data class Current(val familyId: String, val role: String, val myUid: String)

    fun current(context: Context): Current? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val fid = p.getString("familyId", null) ?: return null
        val role = p.getString("role", null) ?: return null
        val uid = p.getString("uid", null) ?: return null
        return Current(fid, role, uid)
    }

    fun set(context: Context, value: Current?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (value == null) clear() else putString("familyId", value.familyId).putString("role", value.role).putString("uid", value.myUid)
        }
    }

    fun ownerKey(familyId: String) = "fam:$familyId"

    /** Owner key for budgets and bills: the family's when in one, otherwise the user's own. */
    fun planningOwner(context: Context, myUid: String): String =
        current(context)?.takeIf { it.myUid == myUid }?.let { ownerKey(it.familyId) } ?: myUid

    /** What to share when this account joins a family: "ALL", "MONTH" (this month only) or "NONE". */
    // Kept in its own file: set() clears the "family" file when leaving a family.
    fun setSharePast(context: Context, choice: String) {
        context.getSharedPreferences("invite", Context.MODE_PRIVATE).edit { putString("share_past", choice) }
    }

    fun sharePast(context: Context): String =
        context.getSharedPreferences("invite", Context.MODE_PRIVATE).getString("share_past", null) ?: SharePast.ALL

    fun lastSync(context: Context, key: String): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("sync_$key", 0L)

    fun setLastSync(context: Context, key: String, value: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putLong("sync_$key", value) }
    }
}

/** Which of my earlier entries go to the family when I join. */
object SharePast {
    const val ALL = "ALL"
    const val MONTH = "MONTH"
    const val NONE = "NONE"
}
