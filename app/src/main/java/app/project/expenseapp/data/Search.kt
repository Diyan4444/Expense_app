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

import java.util.Calendar

/** Tags come from #hashtags in the note: "Dinner #goatrip" is tagged "goatrip". */
object Tags {
    private val HASHTAG = Regex("""#([\p{L}\p{N}_-]{1,30})""")

    /** Hashtags written in [note], lower-case, without the #. */
    fun fromNote(note: String): List<String> =
        HASHTAG.findAll(note).map { it.groupValues[1].lowercase() }.distinct().toList()

    /** Tags stored on an entry (older entries may have tags typed in the old Tags field). */
    fun of(t: TransactionEntity): List<String> =
        t.tags.split(",").map { it.trim().trimStart('#') }.filter { it.isNotEmpty() } // "#tomato" typed in the old Tags field counts as "tomato"

    /** What to store: [kept] (old tags still on the entry) plus the note's hashtags, without repeats. */
    fun merge(kept: List<String>, note: String): String =
        (kept + fromNote(note)).map { it.trim().trimStart('#') }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.joinToString(", ")

    /** Most used tags in [list], most used first. */
    fun popular(list: List<TransactionEntity>, limit: Int = 8): List<String> =
        list.flatMap { t -> of(t).map { it.lowercase() } }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(limit).map { it.key }
}

/**
 * Search box rules. Every word must match. Besides plain words:
 *   #goatrip   entries with that tag
 *   >500 <200  amounts over / under (>= and <= include the amount)
 *   march, mar entries from that month (any year)
 * A plain word matches the category (or another word for it: "petrol" finds Fuel), a tag, the note,
 * the shop or person, who owes me, the payment method, or the exact rupee amount.
 */
object Search {
    data class Query(
        val words: List<String> = emptyList(),
        val tags: List<String> = emptyList(),
        val minPaise: Long? = null,
        val maxPaise: Long? = null,
        /** Calendar.JANUARY..DECEMBER, or null. */
        val month: Int? = null,
    ) {
        val isEmpty get() = words.isEmpty() && tags.isEmpty() && minPaise == null && maxPaise == null && month == null
    }

    private val MONTHS = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )
    private val AMOUNT = Regex("""^(>=|<=|>|<)(\d+(?:\.\d{1,2})?)$""")

    fun parse(text: String): Query {
        var q = Query()
        text.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }.forEach { token ->
            val amount = AMOUNT.matchEntire(token)
            val month = if (token.length >= 3) MONTHS.indexOfFirst { it.startsWith(token) } else -1
            q = when {
                token.startsWith("#") && token.length > 1 -> q.copy(tags = q.tags + token.drop(1))
                amount != null -> {
                    val paise = (amount.groupValues[2].toBigDecimal() * 100.toBigDecimal()).toLong()
                    when (amount.groupValues[1]) {
                        ">" -> q.copy(minPaise = paise + 1)
                        ">=" -> q.copy(minPaise = paise)
                        "<" -> q.copy(maxPaise = paise - 1)
                        else -> q.copy(maxPaise = paise)
                    }
                }
                month >= 0 -> q.copy(month = month)
                else -> q.copy(words = q.words + token)
            }
        }
        return q
    }

    fun matches(t: TransactionEntity, q: Query): Boolean {
        if (q.minPaise != null && t.amountPaise < q.minPaise) return false
        if (q.maxPaise != null && t.amountPaise > q.maxPaise) return false
        if (q.month != null && Calendar.getInstance().apply { timeInMillis = t.timestamp }.get(Calendar.MONTH) != q.month) return false
        val tags = (Tags.of(t) + Tags.fromNote(t.note)).map { it.lowercase() }
        if (!q.tags.all { it in tags }) return false
        return q.words.all { wordMatches(t, it, tags) }
    }

    private fun wordMatches(t: TransactionEntity, word: String, tags: List<String>): Boolean {
        val category = Totals.categoryName(t).lowercase()
        val resolved = Categories.resolve(word).lowercase()
        return category.contains(word) || category == resolved ||
            tags.any { it.contains(word) } ||
            t.note.lowercase().contains(word) ||
            (t.counterparty?.lowercase()?.contains(word) == true) ||
            (t.owedBy?.lowercase()?.contains(word) == true) ||
            t.method.lowercase() == word ||
            (t.amountPaise / 100).toString() == word
    }
}
