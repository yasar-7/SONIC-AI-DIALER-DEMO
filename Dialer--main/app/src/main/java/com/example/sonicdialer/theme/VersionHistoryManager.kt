package com.example.sonicdialer.theme

import android.content.Context
import com.example.sonicdialer.data.local.CustomizationVersionDao
import com.example.sonicdialer.data.local.CustomizationVersionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class RollbackResult(
  val restoredTheme: SonicThemeConfig,
  val missingAssets: List<String>,
  val warningMessage: String?
)

data class VersionDiffItem(
  val section: String,
  val beforeSummary: String,
  val afterSummary: String,
  val changed: Boolean
)

class VersionHistoryManager(
  private val context: Context,
  private val versionDao: CustomizationVersionDao
) {
  val versions: Flow<List<CustomizationVersionEntity>> = versionDao.observeAll()

  suspend fun getRecentVersions(limit: Int = 40): List<CustomizationVersionEntity> =
    withContext(Dispatchers.IO) {
      versionDao.getRecent(limit)
    }

  suspend fun recordVersion(
    theme: SonicThemeConfig,
    category: String,
    label: String,
    settingsSnapshotJson: String = "",
    previousTheme: SonicThemeConfig? = null
  ): Long = withContext(Dispatchers.IO) {
    val sanitized = SonicThemeConfig.sanitize(theme)
    val nextNumber = (versionDao.maxVersionNumber() ?: 0) + 1
    val diffSummary = computeDiffSummary(previousTheme, sanitized)
    val assetRefs = collectReferencedAssetPaths(sanitized)
    val assetJson = JSONArray().apply { assetRefs.forEach { put(it) } }.toString()
    val payloadJson = ThemeJsonSerializer.toJson(sanitized)

    versionDao.clearActiveFlags()
    val insertedId = versionDao.insert(
      CustomizationVersionEntity(
        versionNumber = nextNumber,
        label = label.trim().take(64).ifBlank { "Snapshot v$nextNumber" },
        category = category.trim().take(32).ifBlank { "Manual" },
        changedFieldsSummary = diffSummary,
        themePayloadJson = payloadJson,
        settingsSnapshotJson = settingsSnapshotJson,
        assetRefsJson = assetJson,
        compatibilityStatus = if (sanitized.schemaVersion <= SonicThemeConfig.CURRENT_SCHEMA_VERSION) {
          "COMPATIBLE"
        } else {
          "PARTIAL_SCHEMA"
        },
        isActiveSnapshot = true,
        createdAtMillis = System.currentTimeMillis()
      )
    )
    versionDao.trimToLimit(MAX_SNAPSHOT_HISTORY)
    insertedId
  }

  suspend fun rollbackToVersion(
    versionId: Long,
    themeManager: ThemeManager
  ): Result<RollbackResult> = withContext(Dispatchers.IO) {
    val entity = versionDao.findById(versionId)
      ?: return@withContext Result.failure(IllegalArgumentException("Version snapshot #$versionId not found."))

    val parsed = ThemeJsonSerializer.fromJson(entity.themePayloadJson).getOrElse { err ->
      return@withContext Result.failure(
        IllegalStateException("Snapshot v${entity.versionNumber} payload is corrupted: ${err.message}")
      )
    }

    val (cleanedTheme, missingAssets) = sanitizeMissingAssets(parsed)
    val warning = if (missingAssets.isNotEmpty()) {
      "${missingAssets.size} referenced image asset(s) were missing and safely cleared."
    } else null

    themeManager.applyTheme(cleanedTheme, recordHistory = true)

    recordVersion(
      theme = cleanedTheme,
      category = "Rollback",
      label = "Rolled back to v${entity.versionNumber} (${entity.label})".take(64),
      previousTheme = themeManager.activeTheme.value
    )

    Result.success(
      RollbackResult(
        restoredTheme = cleanedTheme,
        missingAssets = missingAssets,
        warningMessage = warning
      )
    )
  }

  suspend fun deleteSnapshot(versionId: Long): Boolean = withContext(Dispatchers.IO) {
    val target = versionDao.findById(versionId) ?: return@withContext false
    if (target.isActiveSnapshot) return@withContext false
    versionDao.deleteById(versionId)
    true
  }

  fun compareVersions(
    older: CustomizationVersionEntity,
    newer: CustomizationVersionEntity
  ): List<VersionDiffItem> {
    val a = ThemeJsonSerializer.fromJson(older.themePayloadJson).getOrNull() ?: return emptyList()
    val b = ThemeJsonSerializer.fromJson(newer.themePayloadJson).getOrNull() ?: return emptyList()

    return listOf(
      VersionDiffItem(
        section = "Theme & Colors",
        beforeSummary = "${a.name} (${ThemeJsonSerializer.argbToHex(a.primaryColorArgb)})",
        afterSummary = "${b.name} (${ThemeJsonSerializer.argbToHex(b.primaryColorArgb)})",
        changed = a.primaryColorArgb != b.primaryColorArgb ||
          a.backgroundColorArgb != b.backgroundColorArgb ||
          a.accentColorArgb != b.accentColorArgb ||
          a.glassOpacity != b.glassOpacity ||
          a.blurRadiusDp != b.blurRadiusDp
      ),
      VersionDiffItem(
        section = "Typography & Fonts",
        beforeSummary = "${a.typographyPreset.label} (${a.elementTypography.size} custom)",
        afterSummary = "${b.typographyPreset.label} (${b.elementTypography.size} custom)",
        changed = a.typographyPreset != b.typographyPreset || a.elementTypography != b.elementTypography
      ),
      VersionDiffItem(
        section = "Dial Pad & Wallpaper",
        beforeSummary = "${a.dialPadDesign.keyShape.label}, wallpaper=${a.dialPadDesign.wallpaper?.hasImage == true}",
        afterSummary = "${b.dialPadDesign.keyShape.label}, wallpaper=${b.dialPadDesign.wallpaper?.hasImage == true}",
        changed = a.dialPadDesign != b.dialPadDesign
      ),
      VersionDiffItem(
        section = "Incoming Call Modes",
        beforeSummary = a.incomingPresentation.activeMode.label,
        afterSummary = b.incomingPresentation.activeMode.label,
        changed = a.incomingPresentation != b.incomingPresentation
      ),
      VersionDiffItem(
        section = "Appearance & Home Layout",
        beforeSummary = "${a.appAppearance.presetId.label}, tab=${a.appAppearance.homeLayout.defaultOpeningTab.label}",
        afterSummary = "${b.appAppearance.presetId.label}, tab=${b.appAppearance.homeLayout.defaultOpeningTab.label}",
        changed = a.appAppearance.presetId != b.appAppearance.presetId ||
          a.appAppearance.colorPalette != b.appAppearance.colorPalette ||
          a.appAppearance.homeLayout != b.appAppearance.homeLayout
      ),
      VersionDiffItem(
        section = "Logo & Branding",
        beforeSummary = "${a.appAppearance.logoBranding.brandTitle} (${a.appAppearance.logoBranding.presetId})",
        afterSummary = "${b.appAppearance.logoBranding.brandTitle} (${b.appAppearance.logoBranding.presetId})",
        changed = a.appAppearance.logoBranding != b.appAppearance.logoBranding
      ),
      VersionDiffItem(
        section = "Visual Canvas Elements",
        beforeSummary = "${a.visualElements.size} layers",
        afterSummary = "${b.visualElements.size} layers",
        changed = a.visualElements != b.visualElements
      ),
      VersionDiffItem(
        section = "Timeline Animations",
        beforeSummary = "${a.timelineAnimations.size} custom timelines",
        afterSummary = "${b.timelineAnimations.size} custom timelines",
        changed = a.timelineAnimations != b.timelineAnimations
      ),
      VersionDiffItem(
        section = "Global & Screen Wallpapers",
        beforeSummary = "Global=${a.globalBgImage?.hasImage == true}, overrides=${a.screenOverrides.size}",
        afterSummary = "Global=${b.globalBgImage?.hasImage == true}, overrides=${b.screenOverrides.size}",
        changed = a.globalBgImage != b.globalBgImage || a.screenOverrides != b.screenOverrides
      )
    )
  }

  fun validateSnapshotAssets(entity: CustomizationVersionEntity): List<String> {
    val parsed = ThemeJsonSerializer.fromJson(entity.themePayloadJson).getOrNull() ?: return emptyList()
    return collectReferencedAssetPaths(parsed).filterNot { path ->
      ThemeAssetStorage.fileExists(path)
    }
  }

  companion object {
    private const val MAX_SNAPSHOT_HISTORY = 40

    fun computeDiffSummary(previous: SonicThemeConfig?, current: SonicThemeConfig): String {
      if (previous == null) return "Initial snapshot: ${current.name}"
      val changes = mutableListOf<String>()
      if (previous.primaryColorArgb != current.primaryColorArgb ||
        previous.backgroundColorArgb != current.backgroundColorArgb ||
        previous.accentColorArgb != current.accentColorArgb ||
        previous.glassOpacity != current.glassOpacity
      ) {
        changes += "Colors/Glass"
      }
      if (previous.typographyPreset != current.typographyPreset ||
        previous.elementTypography != current.elementTypography
      ) {
        changes += "Typography"
      }
      if (previous.dialPadDesign != current.dialPadDesign) {
        changes += "Dial Pad"
      }
      if (previous.incomingPresentation != current.incomingPresentation) {
        changes += "Incoming Mode"
      }
      if (previous.appAppearance.presetId != current.appAppearance.presetId ||
        previous.appAppearance.colorPalette != current.appAppearance.colorPalette
      ) {
        changes += "App Appearance"
      }
      if (previous.appAppearance.homeLayout != current.appAppearance.homeLayout) {
        changes += "Home Layout"
      }
      if (previous.appAppearance.logoBranding != current.appAppearance.logoBranding) {
        changes += "Branding"
      }
      if (previous.visualElements != current.visualElements) {
        changes += "Canvas Layout"
      }
      if (previous.timelineAnimations != current.timelineAnimations) {
        changes += "Animations"
      }
      if (previous.globalBgImage != current.globalBgImage ||
        previous.screenOverrides != current.screenOverrides
      ) {
        changes += "Wallpapers/Buttons"
      }
      return if (changes.isEmpty()) "Saved '${current.name}'" else "Updated: ${changes.joinToString(", ")}"
    }

    fun collectReferencedAssetPaths(theme: SonicThemeConfig): List<String> {
      val paths = LinkedHashSet<String>()
      theme.globalBgImage?.imagePath?.takeIf { it.isNotBlank() }?.let { paths += it }
      theme.dialPadDesign.wallpaper?.imagePath?.takeIf { it.isNotBlank() }?.let { paths += it }
      theme.appAppearance.homeLayout.homeBackground?.imagePath?.takeIf { it.isNotBlank() }?.let { paths += it }
      theme.appAppearance.logoBranding.customLogoPath.takeIf { it.isNotBlank() }?.let { paths += it }
      theme.visualElements.values.forEach { el ->
        el.bgImage?.imagePath?.takeIf { it.isNotBlank() }?.let { paths += it }
      }
      theme.screenOverrides.values.forEach { ov ->
        ov.bgImage?.imagePath?.takeIf { it.isNotBlank() }?.let { paths += it }
        ov.buttons.values.forEach { btn ->
          btn.bgImage?.imagePath?.takeIf { it.isNotBlank() }?.let { paths += it }
        }
      }
      return paths.toList()
    }

    fun sanitizeMissingAssets(theme: SonicThemeConfig): Pair<SonicThemeConfig, List<String>> {
      val missing = mutableListOf<String>()

      fun cleanImg(img: ImageTransformConfig?): ImageTransformConfig? {
        if (img == null || img.imagePath.isBlank()) return img
        return if (ThemeAssetStorage.fileExists(img.imagePath)) {
          img
        } else {
          missing += img.imagePath
          null
        }
      }

      val cleanLogoPath = theme.appAppearance.logoBranding.customLogoPath.let { p ->
        if (p.isBlank() || ThemeAssetStorage.fileExists(p)) p else {
          missing += p
          ""
        }
      }

      val cleanVisuals = theme.visualElements.mapValues { (_, el) ->
        el.copy(bgImage = cleanImg(el.bgImage))
      }

      val cleanOverrides = theme.screenOverrides.mapValues { (_, ov) ->
        ov.copy(
          bgImage = cleanImg(ov.bgImage),
          buttons = ov.buttons.mapValues { (_, btn) -> btn.copy(bgImage = cleanImg(btn.bgImage)) }
        )
      }

      val cleaned = theme.copy(
        globalBgImage = cleanImg(theme.globalBgImage),
        dialPadDesign = theme.dialPadDesign.copy(wallpaper = cleanImg(theme.dialPadDesign.wallpaper)),
        appAppearance = theme.appAppearance.copy(
          homeLayout = theme.appAppearance.homeLayout.copy(
            homeBackground = cleanImg(theme.appAppearance.homeLayout.homeBackground)
          ),
          logoBranding = theme.appAppearance.logoBranding.copy(
            customLogoPath = cleanLogoPath,
            presetId = if (cleanLogoPath.isBlank() && theme.appAppearance.logoBranding.presetId == "custom") {
              "sonic_default"
            } else {
              theme.appAppearance.logoBranding.presetId
            }
          )
        ),
        visualElements = cleanVisuals,
        screenOverrides = cleanOverrides
      )
      return cleaned to missing.distinct()
    }
  }
}
