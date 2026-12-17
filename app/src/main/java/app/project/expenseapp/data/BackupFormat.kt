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

/** Contents of a backup file. Pure (no Android Context) so it can be unit-tested. */
data class BackupData(
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val commitments: List<CommitmentEntity>,
)

class BackupFormatException(message: String) : Exception(message)

object BackupFormat {
    const val APP = "family-expenses"
    const val VERSION = 5
    private val SUPPORTED = 2..VERSION

    fun encode(data: BackupData, exportedAt: Long): String = JSONObject()
        .put("app", APP)
        .put("version", VERSION)
        .put("exportedAt", exportedAt)
        .put("transactions", JSONArray().apply { data.transactions.forEach { put(it.toJson()) } })
        .put("budgets", JSONArray().apply { data.budgets.forEach { put(JSONObject().put("category", it.category).put("limitPaise", it.limitPaise)) } })
        .put("commitments", JSONArray().apply { data.commitments.forEach { put(it.toJson()) } })
        .toString(2)

    /** Parses and validates the whole file first; throws [BackupFormatException] before anything is written. */
    fun decode(text: String, owner: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw BackupFormatException("This isn't a Family Expenses backup file.")
        }
        if (root.optString("app") != APP) throw BackupFormatException("This isn't a Family Expenses backup file.")
        val version = root.optInt("version", -1)
        if (version > VERSION) throw BackupFormatException("This backup was made by a newer version of the app. Update the app first.")
        if (version !in SUPPORTED) throw BackupFormatException("This backup's format (version $version) isn't supported.")

        return try {
            BackupData(
                transactions = root.optJSONArray("transactions").objects().map { it.toTransaction(owner) },
                budgets = root.optJSONArray("budgets").objects().map {
                    BudgetEntity(userId = owner, category = it.optString("category"), limitPaise = it.getLong("limitPaise"))
                },
                commitments = root.optJSONArray("commitments").objects().map { it.toCommitment(owner) },
            )
        } catch (e: BackupFormatException) {
            throw e
        } catch (e: Exception) {
            throw BackupFormatException("The backup file is damaged: ${e.message}")
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.str(key: String): String? = if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
    private fun JSONObject.long(key: String): Long? = if (!has(key) || isNull(key)) null else optLong(key)

    private fun TransactionEntity.toJson() = JSONObject()
        .put("uuid", uuid).put("amountPaise", amountPaise).put("type", type).put("method", method).put("timestamp", timestamp)
        .put("category", category).put("tags", tags).put("note", note)
        .put("counterparty", counterparty ?: JSONObject.NULL).put("accountLast4", accountLast4 ?: JSONObject.NULL)
        .put("reference", reference ?: JSONObject.NULL).put("source", source).put("status", status)
        .put("dedupeKey", dedupeKey ?: JSONObject.NULL).put("visibility", visibility)
        .put("paidBy", paidBy ?: JSONObject.NULL).put("refundOf", refundOf ?: JSONObject.NULL)
        .put("commitmentUuid", commitmentUuid ?: JSONObject.NULL).put("updatedAt", updatedAt)
        .put("deletedAt", deletedAt ?: JSONObject.NULL).put("history", history).put("spread", spread)
        .put("owedBy", owedBy ?: JSONObject.NULL).put("owedPaise", owedPaise)

    private fun JSONObject.toTransaction(owner: String): TransactionEntity {
        val amount = getLong("amountPaise")
        if (amount <= 0) throw BackupFormatException("The backup file has an entry with an invalid amount.")
        return TransactionEntity(
            userId = owner,
            amountPaise = amount,
            type = optString("type", TxnType.DEBIT).takeIf { it == TxnType.DEBIT || it == TxnType.CREDIT }
                ?: throw BackupFormatException("The backup file has an entry with an unknown type."),
            method = optString("method", PayMethod.OTHER),
            timestamp = getLong("timestamp"),
            category = optString("category"),
            tags = optString("tags"),
            note = optString("note"),
            counterparty = str("counterparty"),
            accountLast4 = str("accountLast4"),
            reference = str("reference"),
            source = optString("source", TxnSource.MANUAL),
            status = optString("status", TxnStatus.COMPLETE),
            dedupeKey = str("dedupeKey"),
            uuid = str("uuid") ?: newUuid(),
            createdBy = owner,
            updatedBy = owner,
            paidBy = null, // family members differ between families; restored entries belong to the restorer
            visibility = optString("visibility", Visibility.FAMILY),
            updatedAt = long("updatedAt") ?: getLong("timestamp"),
            deletedAt = long("deletedAt"),
            refundOf = str("refundOf"),
            commitmentUuid = str("commitmentUuid"),
            history = optString("history", "[]"),
            spread = optString("spread", ""),
            owedBy = str("owedBy"),
            owedPaise = optLong("owedPaise", 0L).coerceIn(0L, amount),
        )
    }

    private fun CommitmentEntity.toJson() = JSONObject()
        .put("uuid", uuid).put("title", title).put("category", category).put("amountPaise", amountPaise).put("method", method)
        .put("frequency", frequency).put("nextDue", nextDue).put("type", type)
        .put("remainingCount", remainingCount ?: JSONObject.NULL).put("lender", lender ?: JSONObject.NULL)
        .put("active", active).put("lastPaidAt", lastPaidAt ?: JSONObject.NULL).put("subscription", subscription)

    private fun JSONObject.toCommitment(owner: String) = CommitmentEntity(
        userId = owner,
        title = optString("title"),
        category = optString("category"),
        amountPaise = getLong("amountPaise"),
        method = optString("method", PayMethod.OTHER),
        frequency = optString("frequency", Frequency.MONTHLY),
        nextDue = getLong("nextDue"),
        remainingCount = if (!has("remainingCount") || isNull("remainingCount")) null else optInt("remainingCount"),
        lender = str("lender"),
        active = optBoolean("active", true),
        lastPaidAt = long("lastPaidAt"),
        uuid = str("uuid") ?: newUuid(),
        type = optString("type", TxnType.DEBIT),
        subscription = optBoolean("subscription", false),
    )
}
