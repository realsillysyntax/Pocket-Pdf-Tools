package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [RewardBalanceEntity::class, RewardTransactionEntity::class, ManagedPdfEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class PocketPdfDatabase : RoomDatabase() {
  abstract fun rewardDao(): RewardDao

  abstract fun managedPdfDao(): ManagedPdfDao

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

    fun getInstance(context: Context): PocketPdfDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                PocketPdfDatabase::class.java,
                "pocket_pdf_tools.db",
              )
              .addMigrations(MIGRATION_1_2)
              .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
              .build()
              .also { instance = it }
        }
    }
  }
}
