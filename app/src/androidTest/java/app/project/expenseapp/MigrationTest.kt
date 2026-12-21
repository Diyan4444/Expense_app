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

package app.project.expenseapp

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.project.expenseapp.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds a database exactly as version 1 of the app created it, then opens it with the current
 * app. Room runs both migrations and checks the result matches the current tables; the test then
 * checks no data was lost. Run on a phone or emulator: right-click > Run 'MigrationTest'.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @Test
    fun version1DataSurvivesUpgradeToCurrent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test.db"
        context.deleteDatabase(name)

        val v1 = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null)
        v1.execSQL(
            "CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`userId` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `type` TEXT NOT NULL, `method` TEXT NOT NULL, " +
                "`timestamp` INTEGER NOT NULL, `tags` TEXT NOT NULL, `note` TEXT NOT NULL, `counterparty` TEXT, " +
                "`accountLast4` TEXT, `reference` TEXT, `source` TEXT NOT NULL, `status` TEXT NOT NULL, `dedupeKey` TEXT)",
        )
        v1.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_userId_dedupeKey` ON `transactions` (`userId`, `dedupeKey`)")
        v1.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_userId_timestamp` ON `transactions` (`userId`, `timestamp`)")
        listOf("Groceries, Vegetables" to 2_000L, "" to 5_000L).forEach { (tags, amount) ->
            v1.insert(
                "transactions", null,
                ContentValues().apply {
                    put("userId", "diyan"); put("amountPaise", amount); put("type", "DEBIT"); put("method", "CASH")
                    put("timestamp", 1_700_000_000_000L); put("tags", tags); put("note", ""); put("source", "MANUAL")
                    put("status", if (tags.isEmpty()) "PENDING_DETAILS" else "COMPLETE")
                },
            )
        }
        v1.version = 1
        v1.close()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .build()
        runBlocking {
            val rows = db.transactions().listAllOwned("diyan")
            assertEquals(2, rows.size)
            val tagged = rows.first { it.amountPaise == 2_000L }
            assertEquals("Groceries", tagged.category)
            assertEquals(32, tagged.uuid.length)
            assertEquals("diyan", tagged.createdBy)
            assertEquals("", tagged.spread)
            assertEquals(null, tagged.owedBy)
            assertEquals(0L, tagged.owedPaise)
            assertEquals(null, tagged.receiptPath)
            assertTrue(rows.map { it.uuid }.toSet().size == 2)
            assertEquals(0, db.budgets().list("diyan").size)
        }
        db.close()
        context.deleteDatabase(name)
    }
}
