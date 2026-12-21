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

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Alarms at 3 pm and 9 pm (phone's local time). They always run: the daily "log your spends"
 * reminder can be switched off, but the monthly report and the subscription reminder still use them.
 */
object ReminderScheduler {
    val REMINDER_HOURS = listOf(15, 21)
    const val EXTRA_HOUR = "hour"

    private const val PREFS = "settings"
    private const val KEY_ENABLED = "reminders_enabled"

    private const val KEY_WEEKLY = "weekly_summary"

    /** The Sunday 9 pm "your week" notification (rides on the 9 pm reminder alarm). */
    fun isWeeklyEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WEEKLY, true)

    fun setWeeklyEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_WEEKLY, enabled).apply()
        scheduleAll(context)
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        scheduleAll(context)
    }

    /** True when Android lets this app ring exactly on time; otherwise reminders may be up to 10 minutes late. */
    fun canBeExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun scheduleAll(context: Context) {
        // The 9 pm alarm also carries the weekly summary, so keep it while either is on.
        REMINDER_HOURS.forEach { schedule(context, it) }
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        REMINDER_HOURS.forEach { alarmManager.cancel(pendingIntent(context, it)) }
    }

    /** Sets the next alarm for [hour]; the receiver calls this again after each reminder. */
    fun schedule(context: Context, hour: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val intent = pendingIntent(context, hour)
        try {
            if (canBeExact(context)) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, intent)
            } else {
                alarmManager.setWindow(AlarmManager.RTC_WAKEUP, next, 10 * 60 * 1000L, intent)
            }
        } catch (_: SecurityException) {
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, next, 10 * 60 * 1000L, intent)
        }
    }

    private fun pendingIntent(context: Context, hour: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            100 + hour,
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_HOUR, hour),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
