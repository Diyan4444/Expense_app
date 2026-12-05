package app.project.expenseapp.ui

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.notify.ReminderScheduler
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.ui.theme.ThemeMode
import app.project.expenseapp.ui.theme.ThemeSettings

object Permissions {
    fun hasSms(context: Context) = granted(context, Manifest.permission.RECEIVE_SMS)

    fun hasNotifications(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(context, Manifest.permission.POST_NOTIFICATIONS)

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun appDetailsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
}

/** Re-reads permission state whenever the user comes back from system settings. */
@Composable
fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return tick
}

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val user by vm.user.collectAsStateWithLifecycle()
    val themeMode by ThemeSettings.mode.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    val resumeTick = rememberResumeTick()

    val hasSms = remember(refresh, resumeTick) { Permissions.hasSms(context) }
    val hasNotifications = remember(refresh, resumeTick) { Permissions.hasNotifications(context) }
    val exact = remember(refresh, resumeTick) { ReminderScheduler.canBeExact(context) }
    var remindersOn by remember { mutableStateOf(ReminderScheduler.isEnabled(context)) }
    var showRestrictedHelp by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh++
        ReminderScheduler.scheduleAll(context)
        if (result[Manifest.permission.RECEIVE_SMS] == false) showRestrictedHelp = true
    }

    fun requestMissing() {
        val wanted = buildList {
            if (!hasSms) add(Manifest.permission.RECEIVE_SMS)
            if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (wanted.isNotEmpty()) launcher.launch(wanted.toTypedArray())
    }

    val name = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email?.substringBefore('@') ?: "You"

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp),
    ) {
        ScreenTitle("Settings")

        // Profile card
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

        SectionLabel("Auto-logging")
        SettingsGroup {
            SettingRow(
                emoji = "📩",
                tint = Palette.Teal,
                title = "Read bank SMS",
                subtitle = if (hasSms) "UPI, card and bank payments log themselves" else "Off: tap to allow",
                trailing = { StatusPill(hasSms) },
                onClick = { if (!hasSms) requestMissing() },
            )
            RowDivider()
            SettingRow(
                emoji = "🔔",
                tint = Palette.Amber,
                title = "Notifications",
                subtitle = "\"Add details\" alerts and reminders",
                trailing = { StatusPill(hasNotifications) },
                onClick = { if (!hasNotifications) requestMissing() else context.startActivity(Permissions.appDetailsIntent(context)) },
            )
            if (!hasSms) {
                RowDivider()
                SettingRow(
                    emoji = "🔓",
                    tint = Palette.Coral,
                    title = "SMS blocked by Android?",
                    subtitle = "How to allow restricted settings",
                    trailing = { Chevron() },
                    onClick = { showRestrictedHelp = true },
                )
            }
        }
        Text(
            "Bank SMS are read on this phone only. The SMS text is never saved or uploaded.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )

        SectionLabel("Reminders")
        SettingsGroup {
            SettingRow(
                emoji = "⏰",
                tint = Palette.Tangerine,
                title = "Daily reminders",
                subtitle = "3:00 pm and 9:00 pm, to log cash spends",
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
            if (remindersOn && !exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RowDivider()
                SettingRow(
                    emoji = "🎯",
                    tint = Palette.Mint,
                    title = "Exact timing",
                    subtitle = "Without this, reminders may be up to 10 minutes late",
                    trailing = { Chevron() },
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                        )
                    },
                )
            }
        }

        SectionLabel("Appearance")
        SettingsGroup {
            SettingRow(
                emoji = "🌙",
                tint = Palette.Pink,
                title = "Theme",
                subtitle = null,
                trailing = {
                    Row(
                        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == themeMode
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { ThemeSettings.set(context, mode) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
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

        SectionLabel("Account")
        SettingsGroup {
            SettingRow(
                emoji = "🚪",
                tint = Palette.Coral,
                title = "Sign out",
                subtitle = "Entries stay on this phone",
                trailing = { Chevron() },
                onClick = { confirmSignOut = true },
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Family Expenses · open source",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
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
        color = color,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun SettingRow(
    emoji: String,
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
        EmojiTile(emoji, tint, size = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}
