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

package app.project.expenseapp.data

/**
 * Fixed category lists. A transaction has exactly one category (what it was for) and any number of
 * optional tags (extra labels). Income and expense have different lists.
 */
object Categories {
    const val OTHER_EXPENSE = "Other"
    const val OTHER_INCOME = "Other income"

    val EXPENSE = listOf(
        "Groceries", "Vegetables", "Fruits", "Snacks", "Food & Dining", "Fuel", "Transport",
        "Bills & Utilities", "Rent", "Household", "Shopping", "Clothes", "Health", "Education",
        "EMI & Loans", "Insurance", "Entertainment", "Travel", "Gifts", "Personal care", OTHER_EXPENSE,
    )

    const val PAID_BACK = "Paid back to me"
    const val REFUND = "Refund"
    const val SELF_TRANSFER = "Self-transfer"
    const val BORROWED = "Borrowed money"

    /** Money coming back: lowers spending, never counts as income. */
    val MONEY_BACK = listOf(PAID_BACK, REFUND, "Reimbursement", "Cashback", "Deposit returned")

    /** Real income. */
    val EARNINGS = listOf(
        "Salary", "Stipend", "Pocket money", "Business", "Freelance", "Interest", "Investments",
        "Rent received", "Gift received", "Sold something", "Prize & scholarship", OTHER_INCOME,
    )

    /** Money in that is neither income nor spending: moving my own money, or a loan I took. */
    val NOT_COUNTED = listOf(SELF_TRANSFER, BORROWED)

    /** Every money-in category, in the order the grid shows them. */
    val INCOME = MONEY_BACK + EARNINGS + NOT_COUNTED

    /** Money-in categories in labelled groups, for the category picker. */
    val INCOME_GROUPS = listOf(
        "Money coming back (lowers your spending)" to MONEY_BACK,
        "Income" to EARNINGS,
        "Not counted (own money, loans)" to NOT_COUNTED,
    )

    fun forType(type: String): List<String> = if (type == TxnType.CREDIT) INCOME else EXPENSE

    fun isMoneyBack(category: String) = resolve(category) in MONEY_BACK
    fun isNotCounted(category: String) = resolve(category) in NOT_COUNTED

    /** Other words people use, mapped to one category. Used for search and for older entries. */
    private val synonyms: Map<String, String> = mapOf(
        "grocery" to "Groceries", "kirana" to "Groceries", "ration" to "Groceries", "supermarket" to "Groceries",
        "vegetable" to "Vegetables", "veggies" to "Vegetables", "sabzi" to "Vegetables",
        "fruit" to "Fruits",
        "biscuits" to "Snacks", "chips" to "Snacks", "namkeen" to "Snacks",
        "food" to "Food & Dining", "restaurant" to "Food & Dining", "lunch" to "Food & Dining",
        "dinner" to "Food & Dining", "swiggy" to "Food & Dining", "zomato" to "Food & Dining", "cafe" to "Food & Dining",
        "petrol" to "Fuel", "diesel" to "Fuel", "cng" to "Fuel",
        "cab" to "Transport", "uber" to "Transport", "ola" to "Transport", "auto" to "Transport",
        "bus" to "Transport", "metro" to "Transport", "train" to "Transport", "parking" to "Transport", "toll" to "Transport",
        "bills" to "Bills & Utilities", "bill" to "Bills & Utilities", "electricity" to "Bills & Utilities",
        "recharge" to "Bills & Utilities", "wifi" to "Bills & Utilities", "internet" to "Bills & Utilities",
        "phone" to "Bills & Utilities", "gas" to "Bills & Utilities", "water" to "Bills & Utilities",
        "maid" to "Household", "cleaning" to "Household", "repairs" to "Household",
        "clothing" to "Clothes",
        "medicine" to "Health", "doctor" to "Health", "hospital" to "Health", "pharmacy" to "Health",
        "school" to "Education", "fees" to "Education", "tuition" to "Education", "books" to "Education",
        "emi" to "EMI & Loans", "loan" to "EMI & Loans",
        "premium" to "Insurance",
        "movie" to "Entertainment", "netflix" to "Entertainment", "subscription" to "Entertainment",
        "trip" to "Travel", "flight" to "Travel", "hotel" to "Travel",
        "gift" to "Gifts",
        "salon" to "Personal care", "haircut" to "Personal care",
        "chai" to "Food & Dining", "tea" to "Food & Dining", "coffee" to "Food & Dining", "breakfast" to "Food & Dining",
        "milk" to "Groceries", "doodh" to "Groceries", "bread" to "Groceries", "eggs" to "Groceries",
        "rickshaw" to "Transport", "rapido" to "Transport", "fuel" to "Fuel",
        "rent" to "Rent", "wifi bill" to "Bills & Utilities", "ott" to "Entertainment",
        "office" to "Salary",
        "paid back" to PAID_BACK, "payback" to PAID_BACK, "returned" to PAID_BACK, "repaid" to PAID_BACK,
        "reimbursed" to "Reimbursement", "cash back" to "Cashback", "deposit" to "Deposit returned",
        "self transfer" to SELF_TRANSFER, "own account" to SELF_TRANSFER, "borrowed" to BORROWED,
        "scholarship" to "Prize & scholarship", "prize" to "Prize & scholarship", "dividend" to "Investments",
        "stipend" to "Stipend", "sold" to "Sold something",
    )

    /** The known category [raw] means (by name or synonym), or null if it isn't one. */
    fun find(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        (EXPENSE + INCOME).firstOrNull { it.equals(text, ignoreCase = true) }?.let { return it }
        return synonyms[text.lowercase()]
    }

    /** Canonical name for [raw], or [raw] trimmed if it is a custom category. Empty stays empty. */
    fun resolve(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return ""
        (EXPENSE + INCOME).firstOrNull { it.equals(text, ignoreCase = true) }?.let { return it }
        return synonyms[text.lowercase()] ?: text
    }
}

object Frequency {
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    const val QUARTERLY = "QUARTERLY"
    const val YEARLY = "YEARLY"
    val ALL = listOf(WEEKLY, MONTHLY, QUARTERLY, YEARLY)

    fun label(f: String) = when (f) {
        WEEKLY -> "Weekly"
        MONTHLY -> "Monthly"
        QUARTERLY -> "Every 3 months"
        YEARLY -> "Yearly"
        else -> f
    }

    fun next(from: Long, frequency: String): Long = java.util.Calendar.getInstance().apply {
        timeInMillis = from
        when (frequency) {
            WEEKLY -> add(java.util.Calendar.WEEK_OF_YEAR, 1)
            QUARTERLY -> add(java.util.Calendar.MONTH, 3)
            YEARLY -> add(java.util.Calendar.YEAR, 1)
            else -> add(java.util.Calendar.MONTH, 1)
        }
    }.timeInMillis
}
