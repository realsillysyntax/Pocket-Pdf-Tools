package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      RewardBalanceEntity::class,
      RewardTransactionEntity::class,
      ManagedPdfEntity::class,
      AppNotificationEntity::class,
    ],
  version = 5,
  exportSchema = false,
)
abstract class PocketPdfDatabase : RoomDatabase() {
  abstract fun rewardDao(): RewardDao

  abstract fun managedPdfDao(): ManagedPdfDao

  abstract fun appNotificationDao(): AppNotificationDao

  companion object {
    @Volatile private var instance: PocketPdfDatabase? = null

    val MIGRATION_1_2: Migration =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_managed_pdfs_modifiedAtMs` ON `managed_pdfs` (`modifiedAtMs`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_reward_transactions_grantedAtEpochMs` ON `reward_transactions` (`grantedAtEpochMs`)"
          )
        }
      }

    val MIGRATION_2_3: Migration =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_notifications` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `categoryId` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `message` TEXT NOT NULL,
              `destinationType` TEXT NOT NULL,
              `targetPdfId` INTEGER,
              `actionLabel` TEXT,
              `dedupKey` TEXT NOT NULL,
              `isRead` INTEGER NOT NULL DEFAULT 0,
              `deliveredToSystem` INTEGER NOT NULL DEFAULT 0,
              `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_app_notifications_createdAtMs` ON `app_notifications` (`createdAtMs`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_app_notifications_isRead` ON `app_notifications` (`isRead`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_app_notifications_dedupKey` ON `app_notifications` (`dedupKey`)"
          )
        }
      }

    val MIGRATION_3_4: Migration =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `managed_pdfs` ADD COLUMN `mimeType` TEXT NOT NULL DEFAULT 'application/pdf'"
          )
          db.execSQL(
            "ALTER TABLE `managed_pdfs` ADD COLUMN `documentFormat` TEXT NOT NULL DEFAULT 'PDF'"
          )
          db.execSQL("ALTER TABLE `managed_pdfs` ADD COLUMN `sourceUriString` TEXT")
          db.execSQL(
            "ALTER TABLE `managed_pdfs` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `managed_pdfs` ADD COLUMN `lastOpenedAtMs` INTEGER NOT NULL DEFAULT 0"
          )
        }
      }

    val MIGRATION_4_5: Migration =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `reward_balances` ADD COLUMN `unifiedCredits` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `reward_balances` ADD COLUMN `welcomeCreditsGranted` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            """
            UPDATE `reward_balances`
            SET `unifiedCredits` = `batchOcrCredits` + `batchConversionCredits` + `batchDocumentCredits`,
                `welcomeCreditsGranted` = CASE
                  WHEN (`batchOcrCredits` + `batchConversionCredits` + `batchDocumentCredits`) > 0
                    OR EXISTS(SELECT 1 FROM `reward_transactions`) THEN 1
                  ELSE 0
                END
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): PocketPdfDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                PocketPdfDatabase::class.java,
                "pocket_pdf_tools.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
              .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
              .build()
              .also { instance = it }
        }
    }
  }
}
