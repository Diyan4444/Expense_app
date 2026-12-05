package app.project.expenseapp.notify

import android.content.Context
import app.project.expenseapp.data.BudgetLevel
import app.project.expenseapp.data.BudgetMath
import app.project.expenseapp.data.TransactionRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * After an expense is saved or auto-logged, warns once per month per budget when spending passes
 * 80% and again at 100%. In a family, the family budgets and family spending are used.
 */
object BudgetAlerts {
    private const val PREFS = "budget_alerts"

    suspend fun check(context: Context, me: String) {
        val repo = TransactionRepository(context)
        val owner = repo.planningOwner(me)
        val budgets = repo.listBudgets(owner)
        if (budgets.isEmpty()) return
        val month = repo.listForBudgets(me, BudgetMath.monthStart(), BudgetMath.nextMonthStart())
        val monthKey = SimpleDateFormat("yyyyMM", Locale.US).format(Date())
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        BudgetMath.usage(budgets, month).forEach { usage ->
            if (usage.level == BudgetLevel.OK) return@forEach
            val key = "${monthKey}_${owner}_${usage.budget.category}_${usage.level}"
            if (prefs.getBoolean(key, false)) return@forEach
            prefs.edit().putBoolean(key, true).apply()
            Notifications.showBudgetAlert(context, usage)
        }
    }
}
