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

package app.project.expenseapp.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.project.expenseapp.MainActivity
import app.project.expenseapp.R
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.SmsLogResult
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.util.Money

object Notifications {
    const val CHANNEL_AUTO_LOGGED = "auto_logged"
    const val CHANNEL_REMINDERS = "reminders"

    /** Extra on the MainActivity intent: open this transaction's edit screen. */
    const val EXTRA_OPEN_TXN_ID = "open_txn_id"

    /** Extra on the MainActivity intent: open a screen ("report" or "bills"). */
    const val EXTRA_OPEN_SCREEN = "open_screen"
    const val SCREEN_REPORT = "report"
    const val SCREEN_BILLS = "bills"
    const val SCREEN_INSIGHTS = "insights"

    private const val REMINDER_NOTIFICATION_ID = 1
    private const val REPORT_NOTIFICATION_ID = 2
    private const val SUBSCRIPTIONS_NOTIFICATION_ID = 3
    private const val WEEKLY_NOTIFICATION_ID = 4

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_AUTO_LOGGED, "Auto-logged payments", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A UPI, card or bank payment was logged from SMS and needs details." },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Daily reminders, the monthly report and the subscription reminder." },
        )
    }

    fun canPost(context: Context): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** "Logged ₹20 debit (UPI) — add details". Tapping opens that transaction. */
    fun showAutoLogged(context: Context, result: SmsLogResult) {
        val txn = result.txn
        val direction = if (txn.type == TxnType.DEBIT) "debit" else "credit"
        val who = txn.counterparty?.let { " · $it" } ?: ""
        val bill = result.matchedBill
        val dup = result.possibleDuplicate
        val (title, text) = when {
            bill != null && txn.type == TxnType.DEBIT ->
                "${bill.title} paid: ${Money.format(txn.amountPaise)}" to "Matched to your bill and marked paid. Tap to check."
            bill != null ->
                "${bill.title} received: ${Money.format(txn.amountPaise)}" to "Matched to your expected income. Tap to check."
            result.paybackFor != null -> {
                val forWhat = result.paybackFor.note.ifBlank { result.paybackFor.category }
                "${Money.format(txn.amountPaise)}$who: paid back?" to "Looks like money back for $forWhat. Tap to confirm."
            }
            result.rememberedCategory != null && dup == null ->
                "${result.rememberedCategory}: ${Money.format(txn.amountPaise)}$who" to "Filled in like last time. Tap to change it."
            dup != null ->
                "Logged ${Money.format(txn.amountPaise)} $direction$who" to "Looks like an entry you already added. Tap to review it."
            txn.category.isNotEmpty() ->
                "Refund of ${Money.format(txn.amountPaise)}$who" to "Tap to link it to the original purchase."
            else ->
                "Logged ${Money.format(txn.amountPaise)} $direction (${txn.method})$who" to "Choose a category and add details. Tap to open."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_AUTO_LOGGED)
            .setSmallIcon(R.drawable.ic_stat_expense)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context, txn.id))
            .setAutoCancel(true)
            .build()
        post(context, notificationIdFor(txn.id), notification)
    }

    fun showReminder(context: Context, pendingCount: Int, billsDue: List<String> = emptyList()) {
        val parts = mutableListOf<String>()
        if (billsDue.isNotEmpty()) parts += "Due soon: " + billsDue.joinToString(", ") + "."
        parts += if (pendingCount > 0) {
            "$pendingCount auto-logged payment${if (pendingCount == 1) "" else "s"} need details. Any cash spends to add?"
        } else {
            "Any cash spends today? Add them now so nothing is missed."
        }
        val text = parts.joinToString(" ")
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_expense)
            .setContentTitle("Log today's expenses")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context, null))
            .setAutoCancel(true)
            .build()
        post(context, REMINDER_NOTIFICATION_ID, notification)
    }

    /** "Your November report is ready": opens the report. */
    fun showReport(context: Context, monthStart: Long) {
        val month = java.text.SimpleDateFormat("MMMM", java.util.Locale.getDefault()).format(java.util.Date(monthStart))
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_expense)
            .setContentTitle("Your $month report is ready")
            .setContentText("Who spent the most, where it went and how the month compares. Tap to see it.")
            .setContentIntent(openScreenIntent(context, SCREEN_REPORT, REPORT_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()
        post(context, REPORT_NOTIFICATION_ID, notification)
    }

    /** Sunday evening: what this week cost. Opens Insights. */
    fun showWeekly(context: Context, summary: app.project.expenseapp.data.WeeklySummary.Summary) {
        val text = app.project.expenseapp.data.WeeklySummary.text(summary)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_expense)
            .setContentTitle(app.project.expenseapp.data.WeeklySummary.title(summary))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openScreenIntent(context, SCREEN_INSIGHTS, WEEKLY_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()
        post(context, WEEKLY_NOTIFICATION_ID, notification)
    }

    /** Every 2 weeks: the subscriptions still running, so forgotten ones get cancelled. */
    fun showSubscriptions(context: Context, subscriptions: List<CommitmentEntity>) {
        if (subscriptions.isEmpty()) return
        val total = subscriptions.sumOf { app.project.expenseapp.data.MonthlyReport.perMonth(it) }
        val names = subscriptions.joinToString(", ") { "${it.title} ${Money.format(it.amountPaise)}" }
        val text = "Still running: $names. About ${Money.format(total)} a month. Not using one? Cancel it before it renews."
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_expense)
            .setContentTitle("${subscriptions.size} subscription${if (subscriptions.size == 1) "" else "s"} still active")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openScreenIntent(context, SCREEN_BILLS, SUBSCRIPTIONS_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()
        post(context, SUBSCRIPTIONS_NOTIFICATION_ID, notification)
    }

    private fun openScreenIntent(context: Context, screen: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SCREEN, screen)
        }
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openAppIntent(context: Context, txnId: Long?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (txnId != null) putExtra(EXTRA_OPEN_TXN_ID, txnId)
        }
        val requestCode = txnId?.let { notificationIdFor(it) } ?: REMINDER_NOTIFICATION_ID
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Keeps transaction notification ids away from the fixed reminder id. */
    private fun notificationIdFor(txnId: Long): Int = 1000 + (txnId % 1_000_000).toInt()

    @SuppressLint("MissingPermission") // checked in canPost()
    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call.
        }
    }
}
