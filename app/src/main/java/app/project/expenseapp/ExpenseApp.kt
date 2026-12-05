package app.project.expenseapp

import android.app.Application
import app.project.expenseapp.notify.Notifications
import app.project.expenseapp.notify.ReminderScheduler

class ExpenseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        ReminderScheduler.scheduleAll(this)
    }
}
