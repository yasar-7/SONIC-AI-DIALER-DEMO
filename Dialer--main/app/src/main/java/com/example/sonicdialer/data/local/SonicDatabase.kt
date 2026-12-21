package com.example.sonicdialer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    BlockedRuleEntity::class,
    SpamReportEntity::class,
    CallerIdCacheEntity::class,
    CallRecordingEntity::class,
    ContactPreferenceEntity::class,
    CallReminderEntity::class,
    CallNoteSummaryEntity::class,
    AutomationRuleEntity::class,
    CustomFontEntity::class,
    CustomizationVersionEntity::class,
    MarketplacePackageEntity::class,
    WorkspaceRecordEntity::class,
    ImportedAssetEntity::class
  ],
  version = 5,
  exportSchema = false
)
@TypeConverters(SonicTypeConverters::class)
abstract class SonicDatabase : RoomDatabase() {
  abstract fun blockedRuleDao(): BlockedRuleDao
  abstract fun spamReportDao(): SpamReportDao
  abstract fun callerIdCacheDao(): CallerIdCacheDao
  abstract fun callRecordingDao(): CallRecordingDao
  abstract fun contactPreferenceDao(): ContactPreferenceDao
  abstract fun callReminderDao(): CallReminderDao
  abstract fun callNoteSummaryDao(): CallNoteSummaryDao
  abstract fun automationRuleDao(): AutomationRuleDao
  abstract fun customFontDao(): CustomFontDao
  abstract fun customizationVersionDao(): CustomizationVersionDao
  abstract fun marketplacePackageDao(): MarketplacePackageDao
  abstract fun workspaceRecordDao(): WorkspaceRecordDao
  abstract fun importedAssetDao(): ImportedAssetDao

  companion object {
    @Volatile
    private var INSTANCE: SonicDatabase? = null

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `call_notes_summaries` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `callTimestampMillis` INTEGER NOT NULL,
            `phoneNumber` TEXT NOT NULL,
            `contactName` TEXT,
            `userNotes` TEXT NOT NULL,
            `userTranscript` TEXT NOT NULL,
            `hasUserConsent` INTEGER NOT NULL,
            `aiSummaryText` TEXT NOT NULL,
            `aiKeyPointsJson` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `automation_rules` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name` TEXT NOT NULL,
            `triggerType` TEXT NOT NULL,
            `triggerParam` TEXT NOT NULL,
            `actionType` TEXT NOT NULL,
            `actionParam` TEXT NOT NULL,
            `isEnabled` INTEGER NOT NULL,
            `lastTriggeredAt` INTEGER NOT NULL,
            `triggerCount` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `contact_preferences` ADD COLUMN `customPhotoPath` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `contact_preferences` ADD COLUMN `customPhotoShape` TEXT NOT NULL DEFAULT 'CIRCLE'")
        db.execSQL("ALTER TABLE `contact_preferences` ADD COLUMN `customPhotoZoom` REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE `contact_preferences` ADD COLUMN `customPhotoOffsetX` REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE `contact_preferences` ADD COLUMN `customPhotoOffsetY` REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE `contact_preferences` ADD COLUMN `customPhotoCornerRadiusDp` INTEGER NOT NULL DEFAULT 14")
      }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `custom_fonts` (
            `fontId` TEXT NOT NULL PRIMARY KEY,
            `displayLabel` TEXT NOT NULL,
            `familyName` TEXT NOT NULL,
            `internalFileName` TEXT NOT NULL,
            `originalFileName` TEXT NOT NULL,
            `formatType` TEXT NOT NULL,
            `supportedWeightsCsv` TEXT NOT NULL,
            `supportsItalic` INTEGER NOT NULL,
            `isFavorite` INTEGER NOT NULL,
            `fileSizeBytes` INTEGER NOT NULL,
            `sha256` TEXT NOT NULL,
            `importedAtMillis` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `customization_versions` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `versionNumber` INTEGER NOT NULL,
            `label` TEXT NOT NULL,
            `category` TEXT NOT NULL,
            `changedFieldsSummary` TEXT NOT NULL,
            `themePayloadJson` TEXT NOT NULL,
            `settingsSnapshotJson` TEXT NOT NULL,
            `assetRefsJson` TEXT NOT NULL,
            `compatibilityStatus` TEXT NOT NULL,
            `isActiveSnapshot` INTEGER NOT NULL,
            `createdAtMillis` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `marketplace_packages` (
            `packageId` TEXT NOT NULL PRIMARY KEY,
            `packageType` TEXT NOT NULL,
            `category` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `author` TEXT NOT NULL,
            `versionCode` INTEGER NOT NULL,
            `versionLabel` TEXT NOT NULL,
            `sha256` TEXT NOT NULL,
            `downloadUrl` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `assetFilesJson` TEXT NOT NULL,
            `installState` TEXT NOT NULL,
            `installedAtMillis` INTEGER NOT NULL,
            `updatedAtMillis` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `workspace_records` (
            `workspaceId` TEXT NOT NULL PRIMARY KEY,
            `title` TEXT NOT NULL,
            `archiveFilePath` TEXT NOT NULL,
            `manifestSha256` TEXT NOT NULL,
            `totalBytes` INTEGER NOT NULL,
            `assetCount` INTEGER NOT NULL,
            `sourceType` TEXT NOT NULL,
            `sourceDeviceLabel` TEXT NOT NULL,
            `recoveryBackupPath` TEXT NOT NULL,
            `createdAtMillis` INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `imported_assets` (
            `assetId` TEXT NOT NULL PRIMARY KEY,
            `name` TEXT NOT NULL,
            `category` TEXT NOT NULL,
            `mimeOrExt` TEXT NOT NULL,
            `sourceType` TEXT NOT NULL,
            `sourceUrl` TEXT NOT NULL,
            `creator` TEXT NOT NULL,
            `licenseInfo` TEXT NOT NULL,
            `compatibilityStatus` TEXT NOT NULL,
            `fileSizeBytes` INTEGER NOT NULL,
            `sha256` TEXT NOT NULL,
            `localFilePath` TEXT NOT NULL,
            `folderName` TEXT NOT NULL,
            `isFavorite` INTEGER NOT NULL,
            `importedAtMillis` INTEGER NOT NULL,
            `lastUsedAtMillis` INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    fun getInstance(context: Context): SonicDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          SonicDatabase::class.java,
          "sonic_dialer.db"
        )
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
