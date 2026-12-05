package app.project.expenseapp.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.project.expenseapp.data.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val hour = intent.getIntExtra(ReminderScheduler.EXTRA_HOUR, -1)
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (ReminderScheduler.isEnabled(appContext)) {
                    val repo = TransactionRepository(appContext)
                    val me = repo.currentUserId()
                    // Bills, EMIs and expected income due by the end of tomorrow (or overdue).
                    val twoDays = System.currentTimeMillis() + 2L * 24 * 60 * 60 * 1000
                    val dueSoon = repo.dueBefore(repo.planningOwner(me), twoDays).map { it.title }
                    Notifications.showReminder(appContext, repo.pendingCount(me), dueSoon)
                    repo.purgeOldDeleted()
                }
                if (hour in ReminderScheduler.REMINDER_HOURS) ReminderScheduler.schedule(appContext, hour)
            } finally {
                pending.finish()
            }
        }
    }
}
