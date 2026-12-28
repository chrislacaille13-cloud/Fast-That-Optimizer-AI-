package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    ScanRecordEntity::class,
    ChecklistStepStateEntity::class,
    AiConversationEntity::class,
    AiMessageEntity::class,
    MalwareScanEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class DeviceGuardDatabase : RoomDatabase() {
  abstract fun deviceGuardDao(): DeviceGuardDao

  companion object {
    @Volatile private var instance: DeviceGuardDatabase? = null

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `ai_conversations` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `title` TEXT NOT NULL,
            `mode` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `ai_messages` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `conversationId` INTEGER NOT NULL,
            `role` TEXT NOT NULL,
            `content` TEXT NOT NULL,
            `imagePath` TEXT,
            `attachmentSummary` TEXT,
            `timestamp` INTEGER NOT NULL,
            FOREIGN KEY(`conversationId`) REFERENCES `ai_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_ai_messages_conversationId` ON `ai_messages` (`conversationId`)"
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `malware_scan_records` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `timestampMillis` INTEGER NOT NULL,
            `targetLabel` TEXT NOT NULL,
            `targetType` TEXT NOT NULL,
            `riskScore` INTEGER NOT NULL,
            `verdict` TEXT NOT NULL,
            `findingsCount` INTEGER NOT NULL,
            `sha256` TEXT NOT NULL,
            `summary` TEXT NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    fun getInstance(context: Context): DeviceGuardDatabase =
      instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          DeviceGuardDatabase::class.java,
          "deviceguard_local.db",
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { instance = it }
      }
  }
}
