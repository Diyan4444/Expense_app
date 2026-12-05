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

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date

/** A message that can be shown to the user as it is. */
class FamilyError(message: String) : Exception(message)

/**
 * Family groups in Firestore:
 *
 *   users/{uid}                      { email, displayName, familyId }
 *   families/{fid}                   { name, ownerId, memberCount, createdAt }
 *   families/{fid}/members/{uid}     { uid, displayName, email, role, status, label, inviteCode }
 *   families/{fid}/transactions/...  shared entries      (see FamilySync)
 *   families/{fid}/budgets/...       family budgets
 *   families/{fid}/commitments/...   bills and recurring income
 *   invites/{code}                   { familyId, familyName, createdBy, expiresAt, used, usedBy, label }
 *
 * Every write here is also checked by the security rules in firestore.rules.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyRepository {

    private val fs get() = FirebaseFirestore.getInstance()
    private fun userDoc(uid: String) = fs.collection("users").document(uid)
    private fun familyDoc(fid: String) = fs.collection("families").document(fid)
    private fun memberDoc(fid: String, uid: String) = familyDoc(fid).collection("members").document(uid)
    private fun inviteDoc(code: String) = fs.collection("invites").document(code)

    /** Creates or refreshes users/{uid}. Never touches familyId. */
    suspend fun ensureUserDoc(user: FirebaseUser) {
        val data = mapOf("email" to (user.email ?: ""), "displayName" to displayNameOf(user))
        userDoc(user.uid).set(data, SetOptions.merge()).await()
    }

    fun displayNameOf(user: FirebaseUser): String =
        user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore('@')?.replaceFirstChar { it.uppercase() } ?: "Member"

    // ---------- Live state ----------

    fun state(user: FirebaseUser): Flow<FamilyState> =
        userDoc(user.uid).asFlow().flatMapLatest<DocumentSnapshot?, FamilyState> { userSnap ->
            val fid = userSnap?.getString("familyId")
            if (userSnap == null || (!userSnap.exists() && userSnap.metadata.isFromCache)) {
                // Not known yet (offline, nothing cached). Never treat "unknown" as "no family".
                flowOf<FamilyState>(FamilyState.Loading)
            } else if (fid.isNullOrEmpty()) {
                flowOf<FamilyState>(FamilyState.None)
            } else {
                memberDoc(fid, user.uid).asFlow().flatMapLatest<DocumentSnapshot?, FamilyState> { mine ->
                    when {
                        mine == null || (!mine.exists() && mine.metadata.isFromCache) -> flowOf<FamilyState>(FamilyState.Loading)
                        !mine.exists() -> {
                            // Request rejected or removed: clear the pointer so the user can join another family.
                            clearMyFamilyPointer(user.uid, fid)
                            flowOf<FamilyState>(FamilyState.None)
                        }
                        mine.getString("status") != MemberStatus.ACTIVE -> familyDoc(fid).asFlow().flatMapLatest<DocumentSnapshot?, FamilyState> { fam ->
                            flowOf<FamilyState>(FamilyState.Pending(fid, fam?.getString("name") ?: mine.getString("familyName") ?: "the family"))
                        }
                        else -> combine<DocumentSnapshot?, List<FamilyMember>, FamilyState>(familyDoc(fid).asFlow(), membersFlow(fid)) { fam, members ->
                            val me = mine.toMember() ?: return@combine FamilyState.None
                            FamilyState.Active(
                                familyId = fid,
                                name = fam?.getString("name") ?: "Family",
                                ownerId = fam?.getString("ownerId") ?: "",
                                memberCount = fam?.getLong("memberCount")?.toInt() ?: members.count { it.status == MemberStatus.ACTIVE },
                                me = members.firstOrNull { it.uid == me.uid } ?: me,
                                members = members.sortedWith(compareBy({ roleOrder(it.role) }, { it.displayName.lowercase() })),
                            )
                        }
                    }
                }
            }
        }

    private fun roleOrder(role: String) = listOf(Role.OWNER, Role.ADMIN, Role.MEMBER, Role.VIEWER).indexOf(role)

    private fun membersFlow(fid: String): Flow<List<FamilyMember>> =
        familyDoc(fid).collection("members").asQueryFlow().flatMapLatest { snap ->
            flowOf(snap?.documents?.mapNotNull { it.toMember() } ?: emptyList())
        }

    private fun clearMyFamilyPointer(uid: String, fid: String) {
        userDoc(uid).get().addOnSuccessListener { snap ->
            if (snap.getString("familyId") == fid) userDoc(uid).update("familyId", null)
        }
    }

    // ---------- Actions ----------

    suspend fun createFamily(user: FirebaseUser, name: String) {
        requireNoFamily(user.uid)
        val fid = fs.collection("families").document().id
        val batch = fs.batch()
        batch.set(
            familyDoc(fid),
            mapOf("name" to name.trim(), "ownerId" to user.uid, "memberCount" to 1, "createdAt" to FieldValue.serverTimestamp()),
        )
        batch.set(memberDoc(fid, user.uid), memberData(user, Role.OWNER, MemberStatus.ACTIVE, inviteCode = null))
        batch.set(userDoc(user.uid), mapOf("familyId" to fid), SetOptions.merge())
        commit(batch.commit())
    }

    /** Creates a one-time code valid for 48 hours. Returns the code to share. */
    suspend fun createInvite(user: FirebaseUser, family: FamilyState.Active, label: String): String {
        if (!FamilyPermissions.canInvite(family.me.role, family.memberCount)) {
            throw FamilyError("The family already has ${FamilyPermissions.MAX_MEMBERS} members.")
        }
        val code = randomCode()
        val expires = Timestamp(Date(System.currentTimeMillis() + 48L * 60 * 60 * 1000))
        commit(
            inviteDoc(code).set(
                mapOf(
                    "familyId" to family.familyId,
                    "familyName" to family.name,
                    "createdBy" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "expiresAt" to expires,
                    "used" to false,
                    "label" to label.trim(),
                ),
            ),
        )
        return code
    }

    /** Sends a join request; an admin must approve it before any family data is visible. */
    suspend fun joinWithCode(user: FirebaseUser, rawCode: String) {
        requireNoFamily(user.uid)
        val code = rawCode.trim().uppercase()
        if (code.length != CODE_LENGTH) throw FamilyError("Invite codes have $CODE_LENGTH letters and numbers.")
        val invite = try {
            inviteDoc(code).get().await()
        } catch (e: Exception) {
            throw FamilyError("Couldn't check the code. Check your internet connection.")
        }
        if (!invite.exists()) throw FamilyError("That code doesn't exist. Check it and try again.")
        if (invite.getBoolean("used") == true) throw FamilyError("That code was already used. Ask for a new one.")
        val expires = invite.getTimestamp("expiresAt")
        if (expires == null || expires.toDate().before(Date())) throw FamilyError("That code has expired. Ask for a new one.")
        val fid = invite.getString("familyId") ?: throw FamilyError("That code is broken. Ask for a new one.")

        val batch = fs.batch()
        batch.set(
            memberDoc(fid, user.uid),
            memberData(user, Role.MEMBER, MemberStatus.PENDING, inviteCode = code) + ("familyName" to (invite.getString("familyName") ?: "")),
        )
        batch.update(inviteDoc(code), mapOf("used" to true, "usedBy" to user.uid))
        batch.set(userDoc(user.uid), mapOf("familyId" to fid), SetOptions.merge())
        commit(batch.commit(), denied = "The family is full or the code is no longer valid.")
    }

    suspend fun cancelRequest(user: FirebaseUser, fid: String) {
        val batch = fs.batch()
        batch.delete(memberDoc(fid, user.uid))
        batch.update(userDoc(user.uid), "familyId", null)
        commit(batch.commit())
    }

    suspend fun approve(family: FamilyState.Active, member: FamilyMember) {
        if (!FamilyPermissions.canApprove(family.me.role, family.memberCount)) {
            throw FamilyError("The family already has ${FamilyPermissions.MAX_MEMBERS} members.")
        }
        val batch = fs.batch()
        batch.update(memberDoc(family.familyId, member.uid), "status", MemberStatus.ACTIVE)
        batch.update(familyDoc(family.familyId), "memberCount", FieldValue.increment(1))
        commit(batch.commit())
    }

    suspend fun reject(family: FamilyState.Active, member: FamilyMember) {
        commit(memberDoc(family.familyId, member.uid).delete())
    }

    suspend fun setRole(family: FamilyState.Active, member: FamilyMember, role: String) {
        if (!FamilyPermissions.canChangeRole(family.me.role, member.role, role)) throw FamilyError("You can't change this member's role.")
        commit(memberDoc(family.familyId, member.uid).update("role", role))
    }

    suspend fun remove(family: FamilyState.Active, member: FamilyMember) {
        if (!FamilyPermissions.canRemove(family.me.role, member.role)) throw FamilyError("You can't remove this member.")
        val batch = fs.batch()
        batch.delete(memberDoc(family.familyId, member.uid))
        if (member.status == MemberStatus.ACTIVE) batch.update(familyDoc(family.familyId), "memberCount", FieldValue.increment(-1))
        commit(batch.commit())
    }

    suspend fun leave(user: FirebaseUser, family: FamilyState.Active) {
        if (!FamilyPermissions.canLeave(family.me.role)) {
            throw FamilyError("As the owner, make someone else the owner first, or delete the family.")
        }
        val batch = fs.batch()
        batch.delete(memberDoc(family.familyId, user.uid))
        batch.update(familyDoc(family.familyId), "memberCount", FieldValue.increment(-1))
        batch.update(userDoc(user.uid), "familyId", null)
        commit(batch.commit())
    }

    suspend fun transferOwnership(user: FirebaseUser, family: FamilyState.Active, to: FamilyMember) {
        if (!FamilyPermissions.canTransferOwnership(family.me.role) || to.status != MemberStatus.ACTIVE || to.uid == user.uid) {
            throw FamilyError("Choose another active member.")
        }
        val batch = fs.batch()
        batch.update(memberDoc(family.familyId, to.uid), "role", Role.OWNER)
        batch.update(memberDoc(family.familyId, user.uid), "role", Role.ADMIN)
        batch.update(familyDoc(family.familyId), "ownerId", to.uid)
        commit(batch.commit())
    }

    suspend fun rename(family: FamilyState.Active, name: String) {
        if (name.isBlank()) throw FamilyError("Give the family a name.")
        commit(familyDoc(family.familyId).update("name", name.trim()))
    }

    suspend fun updateMyProfile(user: FirebaseUser, family: FamilyState.Active, displayName: String, label: String) {
        commit(memberDoc(family.familyId, user.uid).update(mapOf("displayName" to displayName.trim(), "label" to label.trim())))
    }

    /** Owner only: deletes all shared data, every membership and the family itself. */
    suspend fun deleteFamily(user: FirebaseUser, family: FamilyState.Active) {
        if (!FamilyPermissions.canDeleteFamily(family.me.role)) throw FamilyError("Only the owner can delete the family.")
        val fid = family.familyId
        for (sub in listOf("transactions", "budgets", "commitments")) {
            while (true) {
                val page = familyDoc(fid).collection(sub).limit(400).get().await()
                if (page.isEmpty) break
                val batch = fs.batch()
                page.documents.forEach { batch.delete(it.reference) }
                commit(batch.commit())
            }
        }
        val members = familyDoc(fid).collection("members").get().await()
        val batch = fs.batch()
        members.documents.forEach { batch.delete(it.reference) }
        batch.delete(familyDoc(fid))
        batch.update(userDoc(user.uid), "familyId", null)
        commit(batch.commit())
    }

    /** Part of account deletion: removes users/{uid}. Must be called after leaving any family. */
    suspend fun deleteUserDoc(uid: String) {
        commit(userDoc(uid).delete())
    }

    // ---------- Helpers ----------

    private suspend fun requireNoFamily(uid: String) {
        val snap = userDoc(uid).get().await()
        if (!snap.getString("familyId").isNullOrEmpty()) throw FamilyError("You're already in a family. Leave it first.")
    }

    private fun memberData(user: FirebaseUser, role: String, status: String, inviteCode: String?): Map<String, Any?> = mapOf(
        "uid" to user.uid,
        "displayName" to displayNameOf(user),
        "email" to (user.email ?: ""),
        "role" to role,
        "status" to status,
        "label" to "",
        "inviteCode" to inviteCode,
        "joinedAt" to FieldValue.serverTimestamp(),
    )

    private fun DocumentSnapshot.toMember(): FamilyMember? {
        if (!exists()) return null
        return FamilyMember(
            uid = getString("uid") ?: id,
            displayName = getString("displayName") ?: "",
            email = getString("email") ?: "",
            role = getString("role") ?: Role.MEMBER,
            status = getString("status") ?: MemberStatus.PENDING,
            label = getString("label") ?: "",
        )
    }

    private suspend fun commit(task: com.google.android.gms.tasks.Task<*>, denied: String = "You don't have permission to do that.") {
        try {
            task.await()
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            throw FamilyError(
                when (e.code) {
                    com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> denied
                    com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE -> "No internet connection. Try again when you're online."
                    else -> e.message ?: "Something went wrong."
                },
            )
        }
    }

    private fun randomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O or 1/I confusion
        val random = SecureRandom()
        return (1..CODE_LENGTH).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    companion object {
        const val CODE_LENGTH = 6
    }
}

/** Errors (offline, permission) are skipped rather than sent as "missing", so data is never wiped by mistake. */
private fun DocumentReference.asFlow(): Flow<DocumentSnapshot?> = callbackFlow {
    val reg = addSnapshotListener { snap, error -> if (error == null && snap != null) trySend(snap) }
    awaitClose { reg.remove() }
}

private fun Query.asQueryFlow(): Flow<QuerySnapshot?> = callbackFlow {
    val reg = addSnapshotListener { snap, error -> trySend(if (error != null) null else snap) }
    awaitClose { reg.remove() }
}
