package app.project.expenseapp.ui

import androidx.compose.ui.graphics.Color
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.ui.theme.Palette

/** Emoji + colour for a tag, so every list, chart and chip looks the same. */
data class TagLook(val emoji: String, val color: Color)

object TagStyle {

    /** Quick tags offered on the add/edit screen. */
    val QUICK_TAGS = listOf(
        "Groceries", "Vegetables", "Fruits", "Snacks", "Food", "Fuel", "Bills", "Shopping",
        "Clothes", "Travel", "Health", "Education", "Rent", "EMI", "Insurance", "Salary",
    )

    private val known: Map<String, TagLook> = mapOf(
        "groceries" to TagLook("🛒", Palette.Mint),
        "vegetables" to TagLook("🥦", Palette.Lime),
        "fruits" to TagLook("🍎", Palette.Coral),
        "snacks" to TagLook("🍪", Palette.Amber),
        "food" to TagLook("🍽️", Palette.Tangerine),
        "fuel" to TagLook("⛽", Palette.Amber),
        "bills" to TagLook("🧾", Palette.Teal),
        "shopping" to TagLook("🛍️", Palette.Pink),
        "clothes" to TagLook("👕", Palette.Pink),
        "travel" to TagLook("🚕", Palette.Sky),
        "health" to TagLook("💊", Palette.Coral),
        "education" to TagLook("📚", Palette.Teal),
        "rent" to TagLook("🏠", Palette.Sand),
        "emi" to TagLook("🏦", Palette.Sky),
        "insurance" to TagLook("🛡️", Palette.Teal),
        "salary" to TagLook("💼", Palette.Mint),
        "office" to TagLook("🏢", Palette.Sky),
        "party" to TagLook("🎉", Palette.Pink),
        "uncategorised" to TagLook("❔", Palette.Sand),
    )

    /** Different words people use for the same thing. Search and styling both use this. */
    private val synonyms: Map<String, String> = mapOf(
        "petrol" to "fuel", "diesel" to "fuel", "cng" to "fuel", "gas" to "fuel",
        "grocery" to "groceries", "kirana" to "groceries", "ration" to "groceries",
        "sabzi" to "vegetables", "veggies" to "vegetables", "vegetable" to "vegetables",
        "fruit" to "fruits", "biscuits" to "snacks", "chips" to "snacks",
        "restaurant" to "food", "lunch" to "food", "dinner" to "food", "swiggy" to "food", "zomato" to "food",
        "electricity" to "bills", "recharge" to "bills", "wifi" to "bills", "phone" to "bills",
        "medicine" to "health", "doctor" to "health", "hospital" to "health",
        "school" to "education", "fees" to "education", "tuition" to "education",
        "clothing" to "clothes", "cab" to "travel", "uber" to "travel", "ola" to "travel", "auto" to "travel",
        "loan" to "emi", "premium" to "insurance",
    )

    fun canonical(tag: String): String = tag.trim().lowercase().let { synonyms[it] ?: it }

    fun lookFor(tag: String): TagLook {
        val key = canonical(tag)
        return known[key] ?: TagLook(
            emoji = "🏷️",
            color = Palette.Categories[(key.hashCode() and Int.MAX_VALUE) % Palette.Categories.size],
        )
    }

    fun tagsOf(txn: TransactionEntity): List<String> =
        txn.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    /** The tag a transaction is charted and coloured under. */
    fun primaryTag(txn: TransactionEntity): String = tagsOf(txn).firstOrNull() ?: "Uncategorised"

    fun lookFor(txn: TransactionEntity): TagLook = when {
        txn.status == TxnStatus.PENDING_DETAILS && txn.tags.isBlank() ->
            TagLook(if (txn.type == TxnType.CREDIT) "💰" else "⏳", Palette.Amber)
        else -> lookFor(primaryTag(txn))
    }

    fun methodEmoji(method: String) = when (method) {
        PayMethod.CASH -> "💵"
        PayMethod.UPI -> "📲"
        PayMethod.CARD -> "💳"
        PayMethod.BANK -> "🏦"
        else -> "🔁"
    }

    fun methodLabel(method: String) = when (method) {
        PayMethod.CASH -> "Cash"
        PayMethod.UPI -> "UPI"
        PayMethod.CARD -> "Card"
        PayMethod.BANK -> "Bank"
        else -> "Other"
    }

    /** True if [query] matches the note, counterparty, amount, or a tag, including its synonyms. */
    fun matches(txn: TransactionEntity, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val canonicalQ = canonical(q)
        return tagsOf(txn).any { it.lowercase().contains(q) || canonical(it) == canonicalQ } ||
            txn.note.lowercase().contains(q) ||
            (txn.counterparty?.lowercase()?.contains(q) == true) ||
            methodLabel(txn.method).lowercase() == q ||
            (txn.amountPaise / 100).toString() == q
    }
}
