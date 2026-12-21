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

import app.project.expenseapp.ui.theme.readable
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import app.project.expenseapp.family.InviteLinks
import app.project.expenseapp.family.SharePast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.Totals
import app.project.expenseapp.data.payer
import app.project.expenseapp.family.FamilyMember
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.FamilyRepository
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.family.MemberStatus
import app.project.expenseapp.family.Role
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
)

@Composable
fun FamilyScreen(vm: MainViewModel, onBack: () -> Unit) {
    val family by vm.family.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    val pendingInvite by vm.pendingInvite.collectAsStateWithLifecycle()
    // Opened from an invite link while already in (or waiting for) a family: say so once.
    LaunchedEffect(pendingInvite, family) {
        if (pendingInvite != null && (family is FamilyState.Active || family is FamilyState.Pending)) {
            vm.dismissPendingInvite()
            vm.showMessage("You're already in a family. Leave it first to join another one.")
        }
    }

    when (val f = family) {
        FamilyState.Loading -> Column(Modifier.fillMaxSize()) {
            ScreenTitle("Family", onBack = onBack)
            Text("Loading… (needs internet the first time)", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FamilyState.None -> NoFamily(vm, busy, onBack)
        is FamilyState.Pending -> Column(Modifier.fillMaxSize()) {
            ScreenTitle("Family", onBack = onBack)
            EmptyState(
                Icons.Rounded.HourglassTop,
                "Waiting to join ${f.familyName}",
                "An owner or admin of the family needs to approve your request. You'll see family spending once they do.",
            )
            TextButton(onClick = { vm.cancelRequest() }, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Cancel request", color = MaterialTheme.colorScheme.error)
            }
        }
        is FamilyState.Active -> ActiveFamily(vm, f, busy, onBack)
    }
}

@Composable
private fun NoFamily(vm: MainViewModel, busy: Boolean, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var sharePast by remember { mutableStateOf(SharePast.ALL) }
    val pendingInvite by vm.pendingInvite.collectAsStateWithLifecycle()
    pendingInvite?.let { JoinFromLinkDialog(vm, it, busy) }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item { ScreenTitle("Family", subtitle = "Share expenses with up to ${FamilyPermissions.MAX_MEMBERS} people", onBack = onBack) }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Groups, Palette.Tangerine)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Start a family", style = MaterialTheme.typography.titleMedium)
                            Text("You'll be the owner and decide who joins.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, label = { Text("Family name, e.g. Shah family") },
                        singleLine = true, shape = MaterialTheme.shapes.medium, colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                    )
                    GradientButton("Create family", onClick = { vm.createFamily(name) }, enabled = name.isNotBlank(), busy = busy)
                }
            }
        }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Login, Palette.Mint)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Join with a code", style = MaterialTheme.typography.titleMedium)
                            Text("Ask a family admin for the family code, or tap their invite link.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(FamilyRepository.CODE_LENGTH) },
                        label = { Text("${FamilyRepository.CODE_LENGTH}-character code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        shape = MaterialTheme.shapes.medium, colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                    )
                    SharePastChoice(sharePast) { sharePast = it }
                    GradientButton(
                        "Join",
                        onClick = { vm.joinFamily(code, sharePast) },
                        enabled = code.length == FamilyRepository.CODE_LENGTH,
                        busy = busy,
                    )
                }
            }
        }
        item {
            Text(
                "One person can be in one family. Only approved members can see the family's spending; " +
                    "entries you mark \"Only me\" are never shared.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveFamily(vm: MainViewModel, f: FamilyState.Active, busy: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val familyTxns by vm.familyTransactions.collectAsStateWithLifecycle()
    val myRole = f.me.role
    var confirmReset by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<FamilyMember?>(null) }
    var editProfile by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Owners and admins: make the family's permanent code the first time it's needed.
    LaunchedEffect(f.familyId, f.inviteCode, myRole) {
        if (f.inviteCode == null && FamilyPermissions.canInvite(myRole, 0)) vm.ensureInviteCode()
    }

    val monthStart = remember { startOfMonth(System.currentTimeMillis()) }
    val spentBy = remember(familyTxns) { Totals.byPayer(familyTxns.filter { it.timestamp >= monthStart }) }
    val householdTotal = remember(familyTxns) { Totals.spent(familyTxns.filter { it.timestamp >= monthStart }) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item {
            ScreenTitle(f.name, subtitle = "${f.activeMembers.size} of ${FamilyPermissions.MAX_MEMBERS} members", onBack = onBack) {
                if (FamilyPermissions.canRename(myRole)) {
                    TextButton(onClick = { renaming = true }) { Text("Rename") }
                }
            }
        }

        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(HeroBrush)
                    .heroPattern()
                    .padding(20.dp),
            ) {
                val ink = Color(0xFF1E0E02)
                Text("Household spending this month", color = ink.copy(alpha = 0.75f), style = MaterialTheme.typography.labelLarge)
                FitText(masked(Money.format(countUp(householdTotal))), MaterialTheme.typography.displaySmall, ink)
                Text(
                    "Each entry counted once, whoever paid.",
                    color = ink.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (FamilyPermissions.canInvite(myRole, f.memberCount)) {
            item { InviteCard(vm, f, busy, onReset = { confirmReset = true }) }
        } else if (FamilyPermissions.canInvite(myRole, 0)) {
            item {
                Text(
                    "The family is full (${FamilyPermissions.MAX_MEMBERS} members).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }

        if (f.pendingMembers.isNotEmpty() && FamilyPermissions.canApprove(myRole, 0)) {
            item { SectionHeader("Join requests") }
            items(f.pendingMembers, key = { "p" + it.uid }) { m ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(m.displayName, size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(m.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.reject(m) }, enabled = !busy) { Text("Decline", color = MaterialTheme.colorScheme.error) }
                    TextButton(
                        onClick = { vm.approve(m) },
                        enabled = !busy && FamilyPermissions.canApprove(myRole, f.memberCount),
                    ) { Text("Approve", fontWeight = FontWeight.Bold) }
                }
            }
        }

        item { SectionHeader("Members") }
        items(f.activeMembers, key = { it.uid }) { m ->
            val isMe = m.uid == f.me.uid
            val canAct = !isMe && (FamilyPermissions.canRemove(myRole, m.role) || FamilyPermissions.canTransferOwnership(myRole))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canAct || isMe) { if (isMe) editProfile = true else selected = m }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(m.displayName, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.displayName + if (isMe) " (you)" else "", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(8.dp))
                        RoleChip(m.role)
                    }
                    Text(
                        listOfNotNull(m.label.takeIf { it.isNotBlank() }, "Spent ${Money.format(spentBy[m.uid] ?: 0L)} this month").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isMe) {
                    androidx.compose.material3.Icon(Icons.Rounded.Edit, contentDescription = "Edit my profile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { SectionHeader("What each role can do") }
        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                listOf(Role.OWNER, Role.ADMIN, Role.MEMBER, Role.VIEWER).forEach { r ->
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoleChip(r)
                        Spacer(Modifier.width(12.dp))
                        Text(Role.describe(r), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (FamilyPermissions.canLeave(myRole)) {
                    TextButton(onClick = { confirmLeave = true }, enabled = !busy) { Text("Leave family", color = MaterialTheme.colorScheme.error) }
                } else {
                    Text(
                        "To leave, first make another member the owner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (FamilyPermissions.canDeleteFamily(myRole)) {
                    TextButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("Delete family", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Make a new code?") },
            text = { Text("The current code and every link already sent stop working. Members already in the family stay.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    vm.resetInviteCode()
                }) { Text("New code") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }

    if (editProfile) {
        var name by remember { mutableStateOf(f.me.displayName) }
        var label by remember { mutableStateOf(f.me.label) }
        AlertDialog(
            onDismissRequest = { editProfile = false },
            title = { Text("Your profile in ${f.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name shown to the family") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Role at home, e.g. Earner, Grocery buyer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateMyProfile(name, label)
                    editProfile = false
                }, enabled = name.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editProfile = false }) { Text("Cancel") } },
        )
    }

    if (renaming) {
        var name by remember { mutableStateOf(f.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename family") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameFamily(name)
                    renaming = false
                }, enabled = name.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }

    selected?.let { m ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var confirmRemove by remember { mutableStateOf(false) }
        var confirmTransfer by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { selected = null }, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(m.displayName, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(m.displayName, style = MaterialTheme.typography.titleLarge)
                        Text(m.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val roles = listOf(Role.ADMIN, Role.MEMBER, Role.VIEWER).filter { FamilyPermissions.canChangeRole(myRole, m.role, it) || it == m.role }
                if (roles.size > 1) {
                    Text("Role", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        roles.forEach { r ->
                            IconPill(null, Role.label(r), m.role == r, Palette.Tangerine) {
                                if (r != m.role) {
                                    vm.setRole(m, r)
                                    selected = null
                                }
                            }
                        }
                    }
                    Text(Role.describe(m.role), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (FamilyPermissions.canTransferOwnership(myRole) && m.status == MemberStatus.ACTIVE) {
                    TextButton(onClick = { confirmTransfer = true }) { Text("Make ${m.displayName} the owner") }
                }
                if (FamilyPermissions.canRemove(myRole, m.role)) {
                    TextButton(onClick = { confirmRemove = true }) { Text("Remove from family", color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (confirmRemove) {
            AlertDialog(
                onDismissRequest = { confirmRemove = false },
                title = { Text("Remove ${m.displayName}?") },
                text = { Text("They'll lose access to the family's spending. Entries they shared stay with the family.") },
                confirmButton = {
                    TextButton(onClick = {
                        vm.removeMember(m)
                        confirmRemove = false
                        selected = null
                    }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
            )
        }
        if (confirmTransfer) {
            AlertDialog(
                onDismissRequest = { confirmTransfer = false },
                title = { Text("Make ${m.displayName} the owner?") },
                text = { Text("You'll become an admin. Only the new owner can undo this.") },
                confirmButton = {
                    TextButton(onClick = {
                        vm.transferOwnership(m)
                        confirmTransfer = false
                        selected = null
                    }) { Text("Make owner") }
                },
                dismissButton = { TextButton(onClick = { confirmTransfer = false }) { Text("Cancel") } },
            )
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave ${f.name}?") },
            text = { Text("Your entries become personal again on this phone. Other members' entries are removed from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    vm.leaveFamily()
                }) { Text("Leave", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${f.name}?") },
            text = { Text("Removes every member and all shared entries, budgets and bills from the cloud. Each person keeps their own entries on their phone. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteFamily()
                }) { Text("Delete family", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RoleChip(role: String) {
    val color = when (role) {
        Role.OWNER -> Palette.Tangerine
        Role.ADMIN -> Palette.Amber
        Role.MEMBER -> Palette.Mint
        else -> Palette.Sand
    }
    Box(Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(Role.label(role), color = color.readable(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

/** The family's permanent code, with WhatsApp / share / copy, reset and the approval setting. */
@Composable
private fun InviteCard(vm: MainViewModel, f: FamilyState.Active, busy: Boolean, onReset: () -> Unit) {
    val context = LocalContext.current
    val code = f.inviteCode
    SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.GroupAdd, Palette.Mint)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Invite people", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "One code for your family. It keeps working until you make a new one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                code?.chunked(3)?.joinToString(" ") ?: "Making your code…",
                fontSize = if (code != null) 34.sp else 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = if (code != null) 4.sp else 0.sp,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (code != null) {
                GradientButton("Send on WhatsApp", onClick = { InviteLinks.shareToWhatsApp(context, f.name, code) })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconPill(Icons.Rounded.Share, "Share link", false, Palette.Tangerine) { InviteLinks.share(context, f.name, code) }
                    IconPill(Icons.Rounded.ContentCopy, "Copy", false, Palette.Tangerine) {
                        copyToClipboard(context, InviteLinks.shareText(f.name, code))
                        vm.showMessage("Invite copied")
                    }
                    IconPill(Icons.Rounded.Refresh, "New code", false, Palette.Tangerine) { if (!busy) onReset() }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Join without approval", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (f.autoApprove) "Anyone with the code or link joins at once. Turn off if the link gets forwarded."
                        else "You approve each person who uses the code or link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = f.autoApprove, onCheckedChange = { vm.setAutoApprove(it) }, enabled = !busy && code != null)
            }
        }
    }
}

/** Which earlier entries to share when joining. */
@Composable
private fun SharePastChoice(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Share my earlier entries with the family", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconPill(null, "All", selected == SharePast.ALL, Palette.Tangerine) { onSelect(SharePast.ALL) }
            IconPill(null, "This month", selected == SharePast.MONTH, Palette.Tangerine) { onSelect(SharePast.MONTH) }
            IconPill(null, "None", selected == SharePast.NONE, Palette.Tangerine) { onSelect(SharePast.NONE) }
        }
        Text(
            "Entries you don't share stay \"Only me\". Entries already marked \"Only me\" are never shared.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Opened from an invite link: confirm the family, choose what to share, join. */
@Composable
private fun JoinFromLinkDialog(vm: MainViewModel, code: String, busy: Boolean) {
    var familyName by remember(code) { mutableStateOf<String?>(null) }
    var problem by remember(code) { mutableStateOf<String?>(null) }
    var sharePast by remember(code) { mutableStateOf(SharePast.ALL) }
    LaunchedEffect(code) {
        vm.familyNameForCode(code)
            .onSuccess { name -> if (name == null) problem = "This invite no longer works. Ask the family for their current link." else familyName = name }
            .onFailure { e -> problem = e.message ?: "Couldn't check the invite. Check your internet connection." }
    }
    AlertDialog(
        onDismissRequest = { vm.dismissPendingInvite() },
        title = { Text(familyName?.let { "Join $it?" } ?: "Family invite") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    problem != null -> Text(problem!!)
                    familyName == null -> Text("Checking the invite…")
                    else -> SharePastChoice(sharePast) { sharePast = it }
                }
            }
        },
        confirmButton = {
            if (familyName != null && problem == null) {
                TextButton(onClick = { vm.joinFamily(code, sharePast) }, enabled = !busy) { Text("Join", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.dismissPendingInvite() }) { Text(if (problem != null) "OK" else "Not now") }
        },
    )
}

private fun copyToClipboard(context: Context, code: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Invite code", code))
}
