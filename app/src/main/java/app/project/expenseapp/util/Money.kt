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

package app.project.expenseapp.util

import java.math.BigDecimal

object Money {

    /** 123456 paise -> "₹1,234.56"; 10234567 -> "₹1,02,345.67"; 2000 -> "₹20". */
    fun format(paise: Long): String {
        val negative = paise < 0
        val abs = if (negative) -paise else paise
        val rupees = abs / 100
        val rest = abs % 100
        val text = "₹" + indianGrouping(rupees) +
            (if (rest > 0) "." + rest.toString().padStart(2, '0') else "")
        return if (negative) "-$text" else text
    }

    /**
     * Indian digit grouping (last 3 digits, then pairs). Done by hand because the laptop's Java and the
     * phone's ICU format "en-IN" differently, and the unit tests run on the laptop.
     */
    private fun indianGrouping(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val head = digits.dropLast(3)
        val pairs = head.reversed().chunked(2).joinToString(",").reversed()
        return "$pairs,$last3"
    }

    /** "1,250.5" -> 125050. Returns null for empty, zero, negative or more than 2 decimals. */
    fun parseToPaise(text: String): Long? {
        val cleaned = text.replace(",", "").trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0 || value.scale() > 2) return null
        if (value >= BigDecimal("100000000")) return null // ₹10 crore: almost certainly a typo
        return value.movePointRight(2).toLong()
    }

    /** 125050 -> "1250.5", for pre-filling an edit field. */
    fun toPlainRupees(paise: Long): String =
        BigDecimal.valueOf(paise).movePointLeft(2).stripTrailingZeros().toPlainString()
}
