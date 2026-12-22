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

import app.project.expenseapp.data.payer
import app.project.expenseapp.data.WeeklySummary
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.project.expenseapp.data.MonthlyReport
import app.project.expenseapp.data.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import androidx.core.content.edit

/**
 * Runs at 3 pm and 9 pm. Shows the daily reminder (if switched on), and when due:
 *  - the monthly report, from the 1st (if the phone was off on the 1st, on the next run);
 *  - the subscription reminder, every 14 days while any subscription is active.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val hour = intent.getIntExtra(ReminderScheduler.EXTRA_HOUR, -1)
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = TransactionRepository(appContext)
                val me = repo.currentUserId()
                val owner = repo.planningOwner(me)
                val now = System.currentTimeMillis()

                if (ReminderScheduler.isEnabled(appContext)) {
                    // Bills, EMIs and expected income due by the end of tomorrow (or overdue).
                    val twoDays = now + 2L * 24 * 60 * 60 * 1000
                    val dueSoon = repo.dueBefore(owner, twoDays).map { it.title }
                    Notifications.showReminder(appContext, repo.pendingCount(me), dueSoon)
                }

                val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val reportMonth = MonthlyReport.lastFinishedMonthStart(now)
                if (prefs.getLong(KEY_REPORT_MONTH, 0L) < reportMonth) {
                    Notifications.showReport(appContext, reportMonth)
                    prefs.edit { putLong(KEY_REPORT_MONTH, reportMonth) }
                }

                val subscriptions = repo.listCommitments(owner).filter { it.active && it.subscription }
                if (subscriptions.isNotEmpty() && now - prefs.getLong(KEY_SUBS_AT, 0L) >= SUBSCRIPTION_EVERY_MS) {
                    Notifications.showSubscriptions(appContext, subscriptions)
                    prefs.edit { putLong(KEY_SUBS_AT, now) }
                }

                // Sundays at 9 pm: this week's spending, once per week.
                if (hour == 21 && WeeklySummary.isSunday(now) && ReminderScheduler.isWeeklyEnabled(appContext)) {
                    val week = WeeklySummary.weekStart(now)
                    if (prefs.getLong(KEY_WEEKLY_AT, 0L) < week) {
                        val day = 24L * 60 * 60 * 1000
                        suspend fun mine(from: Long, to: Long) = repo.listForBudgets(me, from, to).filter { it.payer == me }
                        val summary = WeeklySummary.of(mine(now - 7 * day, now), mine(now - 14 * day, now - 7 * day))
                        if (summary.payments > 0) Notifications.showWeekly(appContext, summary)
                        prefs.edit { putLong(KEY_WEEKLY_AT, week) }
                    }
                }

                repo.purgeOldDeleted()
                if (hour in ReminderScheduler.REMINDER_HOURS) ReminderScheduler.schedule(appContext, hour)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val PREFS = "settings"
        const val KEY_REPORT_MONTH = "report_announced_month"
        const val KEY_SUBS_AT = "subscriptions_reminded_at"
        const val KEY_WEEKLY_AT = "weekly_summary_week"
        const val SUBSCRIPTION_EVERY_MS = 14L * 24 * 60 * 60 * 1000
    }
}
