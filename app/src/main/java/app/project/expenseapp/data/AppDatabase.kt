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
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, BudgetEntity::class, CommitmentEntity::class],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactions(): TransactionDao
    abstract fun budgets(): BudgetDao
    abstract fun commitments(): CommitmentDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * v1 -> v2: adds a category to every transaction (taken from its first tag, so nothing already
         * tagged becomes "pending" again) and the budgets and commitments tables. Existing data is kept.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `category` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE `transactions` SET `category` = TRIM(CASE WHEN INSTR(`tags`, ',') > 0 " +
                        "THEN SUBSTR(`tags`, 1, INSTR(`tags`, ',') - 1) ELSE `tags` END)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`userId` TEXT NOT NULL, `category` TEXT NOT NULL, `limitPaise` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_budgets_userId_category` ON `budgets` (`userId`, `category`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `commitments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`userId` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                        "`amountPaise` INTEGER NOT NULL, `method` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                        "`nextDue` INTEGER NOT NULL, `remainingCount` INTEGER, `lender` TEXT, " +
                        "`active` INTEGER NOT NULL, `lastPaidAt` INTEGER)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_commitments_userId` ON `commitments` (`userId`)")
            }
        }

        /**
         * v2 -> v3: family sharing, soft delete, refunds, edit history and recurring income.
         * Every existing row gets a random uuid; nothing is removed.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val t = "ALTER TABLE `transactions` ADD COLUMN"
                db.execSQL("$t `uuid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("$t `familyId` TEXT")
                db.execSQL("$t `createdBy` TEXT")
                db.execSQL("$t `updatedBy` TEXT")
                db.execSQL("$t `paidBy` TEXT")
                db.execSQL("$t `visibility` TEXT NOT NULL DEFAULT 'FAMILY'")
                db.execSQL("$t `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("$t `deletedAt` INTEGER")
                db.execSQL("$t `refundOf` TEXT")
                db.execSQL("$t `commitmentUuid` TEXT")
                db.execSQL("$t `history` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("UPDATE `transactions` SET `uuid` = LOWER(HEX(RANDOMBLOB(16))), `createdBy` = `userId`, `updatedAt` = `timestamp`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_uuid` ON `transactions` (`uuid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_familyId_timestamp` ON `transactions` (`familyId`, `timestamp`)")

                val c = "ALTER TABLE `commitments` ADD COLUMN"
                db.execSQL("$c `uuid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("$c `type` TEXT NOT NULL DEFAULT 'DEBIT'")
                db.execSQL("$c `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `commitments` SET `uuid` = LOWER(HEX(RANDOMBLOB(16)))")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_commitments_uuid` ON `commitments` (`uuid`)")
            }
        }

        /** v3 -> v4: yearly payments spread across months, and subscriptions. Nothing is removed. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `spread` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `commitments` ADD COLUMN `subscription` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v4 -> v5: "Paid for someone" (who owes me, and how much). Nothing is removed. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `owedBy` TEXT")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `owedPaise` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v6: receipt photos (kept on the phone). */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `receiptPath` TEXT")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "expenses.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { instance = it }
            }
    }
}
