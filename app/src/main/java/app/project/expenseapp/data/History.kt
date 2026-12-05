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

import org.json.JSONArray
import org.json.JSONObject

/** One line in an entry's change history. */
data class HistoryEntry(val at: Long, val by: String, val byName: String, val action: String, val detail: String)

/**
 * Keeps a short "who changed what" log inside each transaction (as JSON), so it syncs with the entry.
 * Only the newest [MAX] changes are kept.
 */
object History {
    const val MAX = 20

    const val CREATED = "created"
    const val EDITED = "edited"
    const val DELETED = "deleted"
    const val RESTORED = "restored"
    const val MATCHED = "matched"

    fun parse(json: String): List<HistoryEntry> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            HistoryEntry(o.optLong("at"), o.optString("by"), o.optString("name"), o.optString("action"), o.optString("detail"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun append(json: String, entry: HistoryEntry): String {
        val list = (parse(json) + entry).takeLast(MAX)
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("at", it.at).put("by", it.by).put("name", it.byName)
                    .put("action", it.action).put("detail", it.detail),
            )
        }
        return arr.toString()
    }

    /** Human summary of what changed between two versions, e.g. "amount ₹20 → ₹25, category Fuel". */
    fun describeChange(before: TransactionEntity, after: TransactionEntity): String {
        val parts = mutableListOf<String>()
        if (before.amountPaise != after.amountPaise) parts += "amount ${rupees(before.amountPaise)} → ${rupees(after.amountPaise)}"
        if (before.category != after.category) parts += "category ${after.category.ifEmpty { "cleared" }}"
        if (before.type != after.type) parts += if (after.type == TxnType.DEBIT) "made an expense" else "made income"
        if (before.method != after.method) parts += "method ${after.method.lowercase()}"
        if (before.timestamp != after.timestamp) parts += "date changed"
        if (before.paidBy != after.paidBy) parts += "paid by changed"
        if (before.tags != after.tags) parts += "tags"
        if (before.note != after.note) parts += "note"
        if (before.visibility != after.visibility) parts += if (after.visibility == Visibility.PRIVATE) "made private" else "shared with family"
        if (before.spread != after.spread) parts += if (after.spread == Spread.YEARLY) "spread over the year" else "counted on its date"
        if (before.status != after.status && after.status == TxnStatus.IGNORED) parts += "marked not an expense"
        return parts.joinToString(", ").ifEmpty { "no changes" }
    }

    private fun rupees(paise: Long): String {
        val r = paise / 100
        val p = paise % 100
        return "₹$r" + if (p > 0) "." + p.toString().padStart(2, '0') else ""
    }
}
