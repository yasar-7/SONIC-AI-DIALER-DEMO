package com.example.sonicdialer.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.ContactPhotoCustomization
import com.example.sonicdialer.data.model.SpamStatus

@Entity(tableName = "blocked_rules")
data class BlockedRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val ruleType: BlockRuleType,
  val pattern: String,
  val label: String = "",
  val isEnabled: Boolean = true,
  val hitCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "spam_reports")
data class SpamReportEntity(
  @PrimaryKey val normalizedNumber: String,
  val reportCount: Int = 1,
  val category: String = "SPAM",
  val status: SpamStatus = SpamStatus.REPORTED_SPAM,
  val source: String = "LOCAL",
  val notes: String = "",
  val lastReportedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "caller_id_cache")
data class CallerIdCacheEntity(
  @PrimaryKey val normalizedNumber: String,
  val displayName: String?,
  val businessCategory: String?,
  val source: CallerIdSource,
  val spamStatus: SpamStatus,
  val externalStatusNote: String? = null,
  val fetchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_recordings")
data class CallRecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val phoneNumber: String,
  val contactName: String?,
  val filePath: String,
  val fileName: String,
  val durationMs: Long,
  val fileSizeBytes: Long,
  val audioSourceInfo: String,
  val qualityLabel: String,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "contact_preferences")
data class ContactPreferenceEntity(
  @PrimaryKey val contactLookupKey: String,
  val phoneNumber: String,
  val preferredSimSlot: Int = -1,
  val customRingtoneUri: String = "",
  val customRingtoneTitle: String = "",
  val speedDialDigit: Int? = null,
  val autoRecordAllowed: Boolean = false,
  val vipBypassProtection: Boolean = false,
  val customPhotoPath: String = "",
  val customPhotoShape: String = "CIRCLE",
  val customPhotoZoom: Float = 1.0f,
  val customPhotoOffsetX: Float = 0.0f,
  val customPhotoOffsetY: Float = 0.0f,
  val customPhotoCornerRadiusDp: Int = 14
)

fun ContactPreferenceEntity.toPhotoCustomization(): ContactPhotoCustomization? {
  if (customPhotoPath.isBlank()) return null
  return ContactPhotoCustomization(
    customPhotoPath = customPhotoPath,
    shape = runCatching { AvatarShapeOption.valueOf(customPhotoShape) }.getOrDefault(AvatarShapeOption.CIRCLE),
    zoom = customPhotoZoom.coerceIn(0.6f, 3.0f),
    offsetX = customPhotoOffsetX.coerceIn(-300f, 300f),
    offsetY = customPhotoOffsetY.coerceIn(-300f, 300f),
    cornerRadiusDp = customPhotoCornerRadiusDp.coerceIn(0, 36)
  )
}

@Entity(tableName = "call_reminders")
data class CallReminderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val phoneNumber: String,
  val contactName: String?,
  val note: String = "",
  val triggerAtMillis: Long,
  val isCompleted: Boolean = false,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_notes_summaries")
data class CallNoteSummaryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val callTimestampMillis: Long = System.currentTimeMillis(),
  val phoneNumber: String,
  val contactName: String?,
  val userNotes: String,
  val userTranscript: String = "",
  val hasUserConsent: Boolean = true,
  val aiSummaryText: String = "",
  val aiKeyPointsJson: String = "",
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val triggerType: String,
  val triggerParam: String = "",
  val actionType: String,
  val actionParam: String = "",
  val isEnabled: Boolean = true,
  val lastTriggeredAt: Long = 0L,
  val triggerCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
  @PrimaryKey val fontId: String,
  val displayLabel: String,
  val familyName: String,
  val internalFileName: String,
  val originalFileName: String,
  val formatType: String,
  val supportedWeightsCsv: String = "400",
  val supportsItalic: Boolean = false,
  val isFavorite: Boolean = false,
  val fileSizeBytes: Long = 0L,
  val sha256: String = "",
  val importedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "customization_versions")
data class CustomizationVersionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val versionNumber: Int,
  val label: String,
  val category: String,
  val changedFieldsSummary: String,
  val themePayloadJson: String,
  val settingsSnapshotJson: String = "",
  val assetRefsJson: String = "[]",
  val compatibilityStatus: String = "COMPATIBLE",
  val isActiveSnapshot: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "marketplace_packages")
data class MarketplacePackageEntity(
  @PrimaryKey val packageId: String,
  val packageType: String,
  val category: String,
  val title: String,
  val author: String,
  val versionCode: Int = 1,
  val versionLabel: String = "1.0",
  val sha256: String = "",
  val downloadUrl: String = "",
  val payloadJson: String,
  val assetFilesJson: String = "[]",
  val installState: String = "INSTALLED",
  val installedAtMillis: Long = System.currentTimeMillis(),
  val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "workspace_records")
data class WorkspaceRecordEntity(
  @PrimaryKey val workspaceId: String,
  val title: String,
  val archiveFilePath: String,
  val manifestSha256: String,
  val totalBytes: Long = 0L,
  val assetCount: Int = 0,
  val sourceType: String = "EXPORTED",
  val sourceDeviceLabel: String = "",
  val recoveryBackupPath: String = "",
  val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "imported_assets")
data class ImportedAssetEntity(
  @PrimaryKey val assetId: String,
  val name: String,
  val category: String,
  val mimeOrExt: String,
  val sourceType: String,
  val sourceUrl: String = "",
  val creator: String = "",
  val licenseInfo: String = "User Imported",
  val compatibilityStatus: String = "COMPATIBLE",
  val fileSizeBytes: Long = 0L,
  val sha256: String = "",
  val localFilePath: String,
  val folderName: String = "General",
  val isFavorite: Boolean = false,
  val importedAtMillis: Long = System.currentTimeMillis(),
  val lastUsedAtMillis: Long = 0L
)

