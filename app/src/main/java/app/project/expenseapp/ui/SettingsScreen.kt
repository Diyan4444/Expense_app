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

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Explore
import app.project.expenseapp.ui.theme.readable
import app.project.expenseapp.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Info
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.family.Role
import app.project.expenseapp.notify.ReminderScheduler
import app.project.expenseapp.security.AppLock
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.ui.theme.ThemeMode
import app.project.expenseapp.ui.theme.ThemeSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.net.toUri

object Permissions {
    fun hasSms(context: Context) = granted(context, Manifest.permission.RECEIVE_SMS)

    fun hasNotifications(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(context, Manifest.permission.POST_NOTIFICATIONS)

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun appDetailsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
}

/** Re-reads permission state whenever the user comes back from system settings. */
@Composable
fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return tick
}

@Composable
fun SettingsScreen(vm: MainViewModel, onBudgets: () -> Unit, onFamily: () -> Unit, onDeleted: () -> Unit) {
    val context = LocalContext.current
    val user by vm.user.collectAsStateWithLifecycle()
    val themeMode by ThemeSettings.mode.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    val resumeTick = rememberResumeTick()

    val hasSms = remember(refresh, resumeTick) { Permissions.hasSms(context) }
    val hasNotifications = remember(refresh, resumeTick) { Permissions.hasNotifications(context) }
    val exact = remember(refresh, resumeTick) { ReminderScheduler.canBeExact(context) }
    val lockAvailable = remember(resumeTick) { AppLock.isAvailable(context) }
    var remindersOn by remember { mutableStateOf(ReminderScheduler.isEnabled(context)) }
    var weeklyOn by remember { mutableStateOf(ReminderScheduler.isWeeklyEnabled(context)) }
    var lockOn by remember { mutableStateOf(AppLock.isEnabled(context)) }
    var showRestrictedHelp by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    val family by vm.family.collectAsStateWithLifecycle()
    val deletedCount = vm.deletedTransactions.collectAsStateWithLifecycle().value.size

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh++
        ReminderScheduler.scheduleAll(context)
        if (result[Manifest.permission.RECEIVE_SMS] == false) showRestrictedHelp = true
    }
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.exportJson(it) }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { vm.exportCsv(it) }
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importJson(it) }
    }

    fun requestMissing() {
        val wanted = buildList {
            if (!hasSms) add(Manifest.permission.RECEIVE_SMS)
            if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (wanted.isNotEmpty()) permissionLauncher.launch(wanted.toTypedArray())
    }

    val name = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email?.substringBefore('@') ?: "You"
    val busy by vm.busy.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp),
    ) {
        ScreenTitle("Settings")

        // Account
        SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(name, size = 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        user?.email ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        SectionLabel("Family")
        SettingsGroup {
            val f = family
            SettingRow(
                Icons.Rounded.Groups, Palette.Teal,
                when (f) {
                    is FamilyState.Active -> f.name
                    is FamilyState.Pending -> "Waiting to join ${f.familyName}"
                    else -> "Family group"
                },
                when (f) {
                    is FamilyState.Active -> "${f.activeMembers.size} of ${FamilyPermissions.MAX_MEMBERS} members · you're ${Role.label(f.me.role).lowercase()}"
                    is FamilyState.Pending -> "An admin needs to approve your request"
                    else -> "Create a family or join one with a code"
                },
                trailing = { Chevron() },
                onClick = onFamily,
            )
        }

        SectionLabel("Automation")
        SettingsGroup {
            SettingRow(
                Icons.Rounded.Sms, Palette.Teal, "Read bank SMS",
                if (hasSms) "UPI, card and bank payments log themselves" else "Off: tap to allow",
                trailing = { StatusPill(hasSms) },
                onClick = { if (!hasSms) requestMissing() },
            )
            if (!hasSms) {
                RowDivider()
                SettingRow(
                    Icons.Rounded.GppMaybe, Palette.Coral, "SMS blocked by Android?", "How to allow restricted settings",
                    trailing = { Chevron() }, onClick = { showRestrictedHelp = true },
                )
            }
        }
        Text(
            "Bank SMS are read on this phone only. The SMS text is never saved or uploaded.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )

        SectionLabel("Notifications & reminders")
        SettingsGroup {
            SettingRow(
                Icons.Rounded.NotificationsActive, Palette.Amber, "Notifications", "Auto-logged payments, reminders and the monthly report",
                trailing = { StatusPill(hasNotifications) },
                onClick = { if (!hasNotifications) requestMissing() else context.startActivity(Permissions.appDetailsIntent(context)) },
            )
            RowDivider()
            SettingRow(
                Icons.Rounded.Alarm, Palette.Tangerine, "Daily reminders", "3:00 pm and 9:00 pm, with bills due",
                trailing = {
                    Switch(
                        checked = remindersOn,
                        onCheckedChange = {
                            remindersOn = it
                            ReminderScheduler.setEnabled(context, it)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                    )
                },
                onClick = null,
            )
            RowDivider()
            SettingRow(
                Icons.Rounded.DateRange, Palette.Sky, "Weekly summary", "Sundays at 9:00 pm: what the week cost and where it went",
                trailing = {
                    Switch(
                        checked = weeklyOn,
                        onCheckedChange = {
                            weeklyOn = it
                            ReminderScheduler.setWeeklyEnabled(context, it)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                    )
                },
                onClick = null,
            )
            if (remindersOn && !exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RowDivider()
                SettingRow(
                    Icons.Rounded.Timer, Palette.Mint, "Exact timing", "Without this, reminders may be up to 10 minutes late",
                    trailing = { Chevron() },
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()))
                    },
                )
            }
        }

        SectionLabel("Money")
        SettingsGroup {
            SettingRow(Icons.Rounded.Savings, Palette.Mint, "Budgets", "Monthly budget and category limits", trailing = { Chevron() }, onClick = onBudgets)
        }

        SectionLabel("Appearance")
        SettingsGroup {
            SettingRow(
                Icons.Rounded.DarkMode, Palette.Pink, "Theme", null,
                trailing = {
                    Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == themeMode
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { ThemeSettings.set(context, mode) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "Auto"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                },
                onClick = null,
            )
        }

        SectionLabel("Security")
        SettingsGroup {
            SettingRow(
                Icons.Rounded.Fingerprint, Palette.Sky, "App lock",
                if (lockAvailable) "Fingerprint, face or phone PIN to open" else "Set a screen lock on your phone first",
                trailing = {
                    Switch(
                        checked = lockOn && lockAvailable,
                        enabled = lockAvailable,
                        onCheckedChange = {
                            lockOn = it
                            AppLock.setEnabled(context, it)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                    )
                },
                onClick = null,
            )
        }

        SectionLabel("Data & backup")
        SettingsGroup {
            SettingRow(
                Icons.Rounded.Backup, Palette.Tangerine, "Back up to a file", "Save everything as a backup file (JSON)",
                trailing = { Chevron() }, onClick = { exportJson.launch("family-expenses-backup-$today.json") },
            )
            RowDivider()
            SettingRow(
                Icons.Rounded.Restore, Palette.Teal, "Restore from a backup", "Adds entries from a backup file; nothing is deleted",
                trailing = { Chevron() }, onClick = { confirmRestore = true },
            )
            RowDivider()
            SettingRow(
                Icons.Rounded.DeleteSweep, Palette.Coral, "Recently deleted",
                if (deletedCount == 0) "Nothing deleted" else "$deletedCount entr${if (deletedCount == 1) "y" else "ies"} · restorable for 30 days",
                trailing = { Chevron() }, onClick = onDeleted,
            )
            RowDivider()
            SettingRow(
                Icons.Rounded.TableChart, Palette.Mint, "Export spreadsheet", "All entries as CSV, opens in Excel or Sheets",
                trailing = { Chevron() }, onClick = { exportCsv.launch("family-expenses-$today.csv") },
            )
        }
        Text(
            "Personal and private entries live on this phone. Family entries are also kept in your family's cloud space. Back up before changing phones.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )

        SectionLabel("Account")
        SettingsGroup {
            SettingRow(
                Icons.AutoMirrored.Rounded.Logout, Palette.Coral, "Sign out", "Entries stay on this phone",
                trailing = { Chevron() }, onClick = { confirmSignOut = true },
            )
            RowDivider()
            SettingRow(
                Icons.Rounded.PersonRemove, Palette.Coral, "Delete account",
                "Removes your sign-in and your data from this app",
                trailing = { Chevron() }, onClick = { confirmDeleteAccount = true },
            )
        }

        SectionLabel("About")
        SettingsGroup {
            SettingRow(
                Icons.Rounded.Info, Palette.Teal, "About & licences",
                "Version, Apache License 2.0, open-source libraries",
                trailing = { Chevron() }, onClick = { showAbout = true },
            )
            SettingRow(
                Icons.Rounded.Explore, Palette.Pink, "Show the app tour",
                "Auto-logging, money in, tags and search, families",
                trailing = { Chevron() }, onClick = { vm.replayTour() },
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Family Expenses · open source under the Apache License 2.0",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
    }
        // Backup, restore and export run in the background: a moving bar shows it's working.
        AnimatedVisibility(
            visible = busy,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().semantics { contentDescription = "Working" },
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (showAbout) {
        val version = remember {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
        }
        val notice = remember {
            runCatching { context.resources.openRawResource(R.raw.notice).bufferedReader().use { it.readText() } }.getOrDefault("")
        }
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Family Expenses $version") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "Licensed under the Apache License, Version 2.0. You may not use this app except in compliance " +
                            "with the License. Unless required by applicable law or agreed to in writing, it is provided " +
                            "\"AS IS\", WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Full licence: apache.org/licenses/LICENSE-2.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, "https://www.apache.org/licenses/LICENSE-2.0".toUri()),
                                )
                            }
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } },
        )
    }

    if (showRestrictedHelp) {
        AlertDialog(
            onDismissRequest = { showRestrictedHelp = false },
            title = { Text("Allow SMS access") },
            text = {
                Text(
                    "Android blocks SMS access for apps installed outside the Play Store.\n\n" +
                        "1. Tap Open App info.\n2. Tap the ⋮ menu (top right).\n3. Choose \"Allow restricted settings\".\n" +
                        "4. Come back and turn on \"Read bank SMS\".",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRestrictedHelp = false
                    context.startActivity(Permissions.appDetailsIntent(context))
                }) { Text("Open App info") }
            },
            dismissButton = { TextButton(onClick = { showRestrictedHelp = false }) { Text("Later") } },
        )
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore from a backup?") },
            text = { Text("Entries, budgets and bills from the file are added to this account. Entries already here are skipped, so nothing is duplicated or deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    importJson.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                }) { Text("Choose file") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } },
        )
    }

    if (confirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAccount = false },
            title = { Text("Delete your account?") },
            text = {
                Text(
                    "This signs you out for good and deletes your entries, budgets and bills from this phone. " +
                        "You'll leave your family; entries you shared stay with the family. If you own a family with other " +
                        "members, make someone else the owner first. Back up first if you want a copy. This can't be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAccount = false
                    vm.deleteAccount {}
                }) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAccount = false }) { Text("Cancel") } },
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You can sign back in any time with the same email or Google account.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    vm.signOut()
                }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { content() }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 74.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Chevron() {
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatusPill(on: Boolean) {
    val color = if (on) Palette.Mint else Palette.Coral
    Text(
        if (on) "On" else "Off",
        color = color.readable(),
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String?,
    trailing: @Composable () -> Unit,
    onClick: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(icon, tint, size = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}
