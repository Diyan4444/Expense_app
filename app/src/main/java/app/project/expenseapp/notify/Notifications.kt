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
import app.project.expenseapp.data.BudgetLevel
import app.project.expenseapp.data.BudgetUsage
import app.project.expenseapp.data.SmsLogResult
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.util.Money

object Notifications {
    const val CHANNEL_AUTO_LOGGED = "auto_logged"
    const val CHANNEL_REMINDERS = "reminders"

    /** Extra on the MainActivity intent: open this transaction's edit screen. */
    const val EXTRA_OPEN_TXN_ID = "open_txn_id"

    private const val REMINDER_NOTIFICATION_ID = 1

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_AUTO_LOGGED, "Auto-logged payments", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A UPI, card or bank payment was logged from SMS and needs details." },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "3 pm and 9 pm reminders to log cash spends." },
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

    /** "Food & Dining budget: 82% used" / "Monthly budget crossed". */
    fun showBudgetAlert(context: Context, usage: BudgetUsage) {
        val name = usage.budget.category.ifEmpty { "Monthly" }
        val title = if (usage.level == BudgetLevel.OVER) {
            "$name budget crossed"
        } else {
            "$name budget: ${(usage.fraction * 100).toInt()}% used"
        }
        val text = "Spent ${Money.format(usage.spentPaise)} of ${Money.format(usage.budget.limitPaise)} this month."
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_expense)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context, null))
            .setAutoCancel(true)
            .build()
        post(context, 2000 + (usage.budget.category.hashCode() and 0xFFFF), notification)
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
