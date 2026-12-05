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

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Export to / import from a JSON file the user picks, plus a CSV export for spreadsheets. */
class BackupManager(private val context: Context) {

    private val db = AppDatabase.get(context)

    data class ImportResult(val transactions: Int, val budgets: Int, val bills: Int)

    suspend fun exportJson(uri: Uri, me: String): Int {
        val txns = db.transactions().listAllOwned(me)
        val data = BackupData(txns, db.budgets().list(me), db.commitments().list(me))
        write(uri, BackupFormat.encode(data, System.currentTimeMillis()))
        return txns.size
    }

    suspend fun exportCsv(uri: Uri, me: String): Int {
        val txns = db.transactions().listAllOwned(me).filter { it.deletedAt == null }
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val text = buildString {
            appendLine("Date,Time,Type,Amount (INR),Category,Tags,Payment method,To/From,Note,Status")
            txns.forEach { t ->
                val cells = listOf(
                    dateFmt.format(Date(t.timestamp)),
                    timeFmt.format(Date(t.timestamp)),
                    if (t.type == TxnType.DEBIT) "Expense" else if (Totals.isRefund(t)) "Refund" else "Income",
                    BigDecimal.valueOf(t.amountPaise).movePointLeft(2).toPlainString(),
                    t.category, t.tags, t.method, t.counterparty ?: "", t.note, t.status,
                )
                appendLine(cells.joinToString(",") { csv(it) })
            }
        }
        write(uri, text)
        return txns.size
    }

    /**
     * Restores into the signed-in account. The whole file is validated first, then everything is
     * written in ONE database transaction: either all of it is restored or none of it.
     * Entries already here (same id, same SMS, or same time + amount) are skipped.
     */
    suspend fun importJson(uri: Uri, me: String): ImportResult {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw BackupFormatException("Could not open the file.")
        val data = BackupFormat.decode(text, me)

        return db.withTransaction {
            val txDao = db.transactions()
            var txCount = 0
            data.transactions.forEach { t ->
                if (txDao.getByUuid(t.uuid) != null) return@forEach
                if (t.dedupeKey == null && txDao.countSame(me, t.timestamp, t.amountPaise, t.type) > 0) return@forEach
                if (txDao.insert(t.copy(id = 0, familyId = null)) > 0) txCount++
            }
            data.budgets.forEach { db.budgets().upsert(it) }
            val existing = db.commitments().list(me)
            var billCount = 0
            data.commitments.forEach { c ->
                val duplicate = db.commitments().getByUuid(c.uuid) != null ||
                    existing.any { it.title == c.title && it.amountPaise == c.amountPaise && it.frequency == c.frequency }
                if (!duplicate) {
                    db.commitments().insert(c.copy(id = 0))
                    billCount++
                }
            }
            ImportResult(txCount, data.budgets.size, billCount)
        }
    }

    private fun write(uri: Uri, text: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) }
            ?: throw BackupFormatException("Could not write the file.")
    }

    private fun csv(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
}
