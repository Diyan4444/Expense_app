package app.project.expenseapp.data

import java.util.Calendar

/** Budget usage for the current month, shared by Home, the Budgets screen and alerts. */
data class BudgetUsage(val budget: BudgetEntity, val spentPaise: Long) {
    val fraction: Float get() = if (budget.limitPaise > 0) spentPaise.toFloat() / budget.limitPaise else 0f
    val remainingPaise: Long get() = budget.limitPaise - spentPaise
    val level: BudgetLevel
        get() = when {
            fraction >= 1f -> BudgetLevel.OVER
            fraction >= 0.8f -> BudgetLevel.NEAR
            else -> BudgetLevel.OK
        }
}

enum class BudgetLevel { OK, NEAR, OVER }

object BudgetMath {
    fun monthStart(now: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun nextMonthStart(now: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
        timeInMillis = monthStart(now)
        add(Calendar.MONTH, 1)
    }.timeInMillis

    /**
     * [monthTxns] = this month's transactions. The overall budget ("" category) counts all spending
     * after refunds; a category budget counts that category net of refunds linked to it.
     */
    fun usage(budgets: List<BudgetEntity>, monthTxns: List<TransactionEntity>): List<BudgetUsage> {
        val total = Totals.spent(monthTxns)
        val perCategory = Totals.byCategory(monthTxns)
        return budgets.map { b ->
            BudgetUsage(b, if (b.category.isEmpty()) total else perCategory[b.category] ?: 0L)
        }.sortedWith(compareBy({ it.budget.category.isNotEmpty() }, { -it.fraction }))
    }
}
