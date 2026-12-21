package com.example.sonicdialer.theme

import android.content.Context
import com.example.sonicdialer.data.local.MarketplacePackageDao
import com.example.sonicdialer.data.local.MarketplacePackageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class MarketplaceItemType(val label: String) {
  COMPLETE_THEME("Complete Themes"),
  ANIMATION_PACK("Animation Packs"),
  INDIVIDUAL_COMPONENT("Components"),
  CUSTOMIZATION_PRESET("Presets")
}

enum class MarketplaceCategory(val label: String) {
  MINIMAL("Minimal"),
  AMOLED("AMOLED"),
  LIQUID_GLASS("Liquid Glass"),
  NEON("Neon"),
  GAMING("Gaming"),
  CORPORATE("Corporate"),
  PASTEL("Pastel"),
  ANIME_ABSTRACT("Anime / Abstract"),
  NATURE("Nature"),
  ACCESSIBILITY_HIGH_CONTRAST("High Contrast"),
  RETRO("Retro")
}

enum class ComponentSliceTarget(val label: String) {
  DIAL_PAD_DESIGN("Dial Pad Geometry & Colors"),
  TYPOGRAPHY("Typography & Font Pairing"),
  INCOMING_PRESENTATION("Incoming Call Layout"),
  HOME_LAYOUT("Home Screen Layout"),
  BRANDING("Brand Emblem"),
  BUTTON_STYLE("Accept / Decline Button Style")
}

data class MarketplaceCatalogItem(
  val packageId: String,
  val title: String,
  val author: String,
  val itemType: MarketplaceItemType,
  val category: MarketplaceCategory,
  val versionCode: Int,
  val versionLabel: String,
  val description: String,
  val downloadUrl: String = "",
  val expectedSha256: String = "",
  val payloadJson: String,
  val sliceTarget: ComponentSliceTarget? = null,
  val previewPrimaryArgb: Long = 0xFF32D74BL,
  val previewBgArgb: Long = 0xFF040811L,
  val previewAccentArgb: Long = 0xFF64D2FFL,
  val isCurated: Boolean = true
)

class MarketplaceInstallManager(
  private val context: Context,
  private val packageDao: MarketplacePackageDao
) {
  private val stagingDir: File
    get() = File(context.filesDir, "marketplace_staging").apply { mkdirs() }

  private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
  val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

  val installedPackages: Flow<List<MarketplacePackageEntity>> = packageDao.observeAll()

  suspend fun cleanupInterruptedInstalls() = withContext(Dispatchers.IO) {
    stagingDir.listFiles()?.forEach { file ->
      if (file.name.endsWith(".tmp")) {
        runCatching { file.delete() }
      }
    }
  }

  suspend fun downloadAndVerifyPackage(
    item: MarketplaceCatalogItem
  ): Result<MarketplacePackageEntity> = withContext(Dispatchers.IO) {
    val cleanUrl = item.downloadUrl.trim()
    val payloadBytes: ByteArray = if (cleanUrl.isNotEmpty()) {
      if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
        return@withContext Result.failure(
          SecurityException("Blocked non-HTTPS package URL.")
        )
      }
      val partFile = File(stagingDir, "${sanitizeFileName(item.packageId)}.part")
      val downloadRes = downloadHttpsWithResume(item.packageId, cleanUrl, partFile)
      if (downloadRes.isFailure) {
        return@withContext Result.failure(downloadRes.exceptionOrNull()!!)
      }
      val bytes = partFile.readBytes()
      partFile.delete()
      bytes
    } else {
      item.payloadJson.toByteArray(Charsets.UTF_8)
    }

    if (payloadBytes.isEmpty() || payloadBytes.size > MAX_PACKAGE_BYTES) {
      return@withContext Result.failure(
        IllegalArgumentException("Package payload size is invalid (limit 2 MB).")
      )
    }

    val payloadText = payloadBytes.toString(Charsets.UTF_8)
    if (!isPayloadSafe(payloadText)) {
      return@withContext Result.failure(
        SecurityException("Blocked unsafe executable or script payload in package.")
      )
    }

    val actualSha256 = sha256Hex(payloadBytes)
    if (item.expectedSha256.isNotBlank() &&
      !actualSha256.equals(item.expectedSha256.trim(), ignoreCase = true)
    ) {
      return@withContext Result.failure(
        SecurityException("SHA-256 checksum mismatch for '${item.title}'.")
      )
    }

    // Validate JSON parses cleanly before saving to Room
    val entity = MarketplacePackageEntity(
      packageId = item.packageId,
      packageType = item.itemType.name,
      category = item.category.name,
      title = item.title,
      author = item.author,
      versionCode = item.versionCode,
      versionLabel = item.versionLabel,
      sha256 = actualSha256,
      downloadUrl = cleanUrl,
      payloadJson = payloadText,
      assetFilesJson = item.sliceTarget?.name ?: "",
      installState = "INSTALLED",
      installedAtMillis = System.currentTimeMillis(),
      updatedAtMillis = System.currentTimeMillis()
    )

    val dummyPreview = applyPackagePartialOrFull(entity, SonicThemePresets.LIQUID_GLASS)
    if (dummyPreview.isFailure) {
      return@withContext Result.failure(dummyPreview.exceptionOrNull()!!)
    }

    packageDao.upsert(entity)
    _downloadProgress.value = _downloadProgress.value - item.packageId
    Result.success(entity)
  }

  private fun downloadHttpsWithResume(
    packageId: String,
    urlString: String,
    partFile: File
  ): Result<Unit> {
    var conn: HttpURLConnection? = null
    return try {
      val existingLen = if (partFile.exists()) partFile.length() else 0L
      conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "SonicAIDialer/1.1")
        if (existingLen > 0L) {
          setRequestProperty("Range", "bytes=$existingLen-")
        }
      }
      val code = conn.responseCode
      if (code !in 200..299 && code != 206) {
        return Result.failure(IllegalStateException("Download HTTP error $code"))
      }
      val append = code == 206 && existingLen > 0L
      val totalHeader = conn.contentLengthLong
      val totalExpected = if (append && totalHeader > 0L) existingLen + totalHeader else totalHeader
      var downloaded = if (append) existingLen else 0L

      conn.inputStream.use { input ->
        FileOutputStream(partFile, append).use { out ->
          val buffer = ByteArray(8192)
          while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            downloaded += read
            if (downloaded > MAX_PACKAGE_BYTES) {
              partFile.delete()
              return Result.failure(IllegalStateException("Package exceeds 2 MB download limit."))
            }
            out.write(buffer, 0, read)
            if (totalExpected > 0L) {
              _downloadProgress.value = _downloadProgress.value + (
                packageId to (downloaded.toFloat() / totalExpected.toFloat()).coerceIn(0f, 1f)
                )
            }
          }
        }
      }
      _downloadProgress.value = _downloadProgress.value + (packageId to 1f)
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    } finally {
      _downloadProgress.value = _downloadProgress.value - packageId
      conn?.disconnect()
    }
  }

  fun applyPackagePartialOrFull(
    pkg: MarketplacePackageEntity,
    currentTheme: SonicThemeConfig
  ): Result<SonicThemeConfig> {
    if (!isPayloadSafe(pkg.payloadJson)) {
      return Result.failure(SecurityException("Package failed security verification."))
    }
    val itemType = runCatching { MarketplaceItemType.valueOf(pkg.packageType) }
      .getOrDefault(MarketplaceItemType.COMPLETE_THEME)

    return when (itemType) {
      MarketplaceItemType.COMPLETE_THEME -> {
        ExternalThemeJsonConverter.convertToSonicTheme(pkg.payloadJson, pkg.title).map { parsed ->
          parsed.copy(
            id = "pkg_${pkg.packageId}",
            isBuiltIn = false,
            sourceLabel = "Store: ${pkg.author}".take(32)
          )
        }
      }

      MarketplaceItemType.ANIMATION_PACK -> runCatching {
        val root = JSONObject(pkg.payloadJson)
        val merged = currentTheme.timelineAnimations.toMutableMap()
        val mapObj = root.optJSONObject("timelineAnimations")
        if (mapObj != null) {
          val keys = mapObj.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            val animObj = mapObj.optJSONObject(k) ?: continue
            SonicStudioSerializer.timelineFromJson(animObj)?.let { cfg ->
              merged[cfg.targetEvent] = cfg
            }
          }
        }
        val arr = root.optJSONArray("animations")
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val animObj = arr.optJSONObject(i) ?: continue
            SonicStudioSerializer.timelineFromJson(animObj)?.let { cfg ->
              merged[cfg.targetEvent] = cfg
            }
          }
        }
        SonicStudioSerializer.timelineFromJson(root)?.let { single ->
          merged[single.targetEvent] = single
        }
        require(merged.size > currentTheme.timelineAnimations.size || mapObj != null || arr != null) {
          "Animation pack contains no valid timeline entries."
        }
        SonicThemeConfig.sanitize(
          currentTheme.copy(
            isBuiltIn = false,
            timelineAnimations = merged,
            sourceLabel = "Anim: ${pkg.title}".take(32)
          )
        )
      }

      MarketplaceItemType.INDIVIDUAL_COMPONENT -> runCatching {
        val root = JSONObject(pkg.payloadJson)
        val sliceName = root.optString("sliceTarget", pkg.assetFilesJson)
        val slice = runCatching { ComponentSliceTarget.valueOf(sliceName) }
          .getOrDefault(ComponentSliceTarget.DIAL_PAD_DESIGN)

        when (slice) {
          ComponentSliceTarget.DIAL_PAD_DESIGN -> {
            val dialPadObj = root.optJSONObject("dialPadDesign") ?: root
            val parsedDialPad = SonicStudioSerializer.dialPadFromJson(dialPadObj)
            SonicThemeConfig.sanitize(
              currentTheme.copy(
                isBuiltIn = false,
                dialPadDesign = parsedDialPad
              )
            )
          }

          ComponentSliceTarget.TYPOGRAPHY -> {
            val preset = runCatching {
              TypographyPresetId.valueOf(root.optString("typographyPreset", TypographyPresetId.CUSTOM.name))
            }.getOrDefault(TypographyPresetId.CUSTOM)
            val typoObj = root.optJSONObject("elementTypography") ?: JSONObject()
            val merged = currentTheme.elementTypography.toMutableMap()
            val keys = typoObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              val elId = runCatching { TextElementId.valueOf(k) }.getOrNull() ?: continue
              val tObj = typoObj.optJSONObject(k) ?: continue
              merged[elId] = SonicStudioSerializer.typographyFromJson(elId, tObj)
            }
            SonicThemeConfig.sanitize(
              currentTheme.copy(
                isBuiltIn = false,
                typographyPreset = preset,
                elementTypography = merged
              )
            )
          }

          ComponentSliceTarget.INCOMING_PRESENTATION -> {
            val presObj = root.optJSONObject("incomingPresentation") ?: root
            val parsed = SonicStudioSerializer.incomingPresentationFromJson(presObj)
            SonicThemeConfig.sanitize(
              currentTheme.copy(
                isBuiltIn = false,
                incomingPresentation = parsed
              )
            )
          }

          ComponentSliceTarget.HOME_LAYOUT -> {
            val appObj = SonicStudioSerializer.appAppearanceFromJson(
              JSONObject().apply { put("homeLayout", root.optJSONObject("homeLayout") ?: root) }
            )
            SonicThemeConfig.sanitize(
              currentTheme.copy(
                isBuiltIn = false,
                appAppearance = currentTheme.appAppearance.copy(homeLayout = appObj.homeLayout)
              )
            )
          }

          ComponentSliceTarget.BRANDING -> {
            val appObj = SonicStudioSerializer.appAppearanceFromJson(
              JSONObject().apply { put("logoBranding", root.optJSONObject("logoBranding") ?: root) }
            )
            SonicThemeConfig.sanitize(
              currentTheme.copy(
                isBuiltIn = false,
                appAppearance = currentTheme.appAppearance.copy(logoBranding = appObj.logoBranding)
              )
            )
          }

          ComponentSliceTarget.BUTTON_STYLE -> {
            val acceptColor = root.optString("acceptColor", "").takeIf { it.isNotBlank() }
              ?.let { ThemeJsonSerializer.parseHexColor(it, currentTheme.callButtonColorArgb) }
              ?: currentTheme.callButtonColorArgb
            val declineColor = root.optString("declineColor", "").takeIf { it.isNotBlank() }
              ?.let { ThemeJsonSerializer.parseHexColor(it, currentTheme.declineButtonColorArgb) }
              ?: currentTheme.declineButtonColorArgb
            val shapeStr = root.optString("shape", DialpadShapeStyle.PILL.name)
            val shape = runCatching { DialpadShapeStyle.valueOf(shapeStr) }.getOrDefault(DialpadShapeStyle.PILL)

            val nextOv = currentTheme.screenOverrides.toMutableMap()
            val incOv = nextOv[ThemeTargetScreen.INCOMING_CALL] ?: ScreenThemeOverride()
            val nextBtns = incOv.buttons.toMutableMap().apply {
              put(
                "accept",
                (this["accept"] ?: ButtonStyleConfig("accept")).copy(
                  bgColorArgb = acceptColor,
                  shape = shape
                )
              )
              put(
                "decline",
                (this["decline"] ?: ButtonStyleConfig("decline")).copy(
                  bgColorArgb = declineColor,
                  shape = shape
                )
              )
            }
            nextOv[ThemeTargetScreen.INCOMING_CALL] = incOv.copy(buttons = nextBtns)
            SonicThemeConfig.sanitize(
              currentTheme.copy(
                isBuiltIn = false,
                callButtonColorArgb = acceptColor,
                declineButtonColorArgb = declineColor,
                screenOverrides = nextOv
              )
            )
          }
        }
      }

      MarketplaceItemType.CUSTOMIZATION_PRESET -> runCatching {
        val root = JSONObject(pkg.payloadJson)
        val appearance = root.optJSONObject("appAppearance")?.let {
          SonicStudioSerializer.appAppearanceFromJson(it)
        }
        val typoPreset = root.optString("typographyPreset", "").takeIf { it.isNotBlank() }?.let {
          runCatching { TypographyPresetId.valueOf(it) }.getOrNull()
        }
        var next = currentTheme.copy(isBuiltIn = false)
        if (appearance != null) {
          next = next.copy(
            appAppearance = next.appAppearance.copy(
              presetId = appearance.presetId,
              colorPalette = appearance.colorPalette
            )
          )
        }
        if (typoPreset != null) {
          next = next.copy(
            typographyPreset = typoPreset,
            elementTypography = TypographyPresets.build(typoPreset)
          )
        }
        SonicThemeConfig.sanitize(next)
      }
    }
  }

  suspend fun installAndApply(
    item: MarketplaceCatalogItem,
    currentTheme: SonicThemeConfig,
    themeManager: ThemeManager,
    versionHistory: VersionHistoryManager
  ): Result<SonicThemeConfig> {
    val pkgRes = downloadAndVerifyPackage(item)
    val pkg = pkgRes.getOrElse { return Result.failure(it) }
    val appliedRes = applyPackagePartialOrFull(pkg, currentTheme)
    val nextTheme = appliedRes.getOrElse { return Result.failure(it) }

    versionHistory.recordVersion(
      theme = currentTheme,
      category = "Pre-Install",
      label = "Before ${item.title}".take(64)
    )
    withContext(Dispatchers.Main) {
      if (item.itemType == MarketplaceItemType.COMPLETE_THEME) {
        themeManager.saveCustomTheme(nextTheme, applyImmediately = true)
      } else {
        themeManager.applyTheme(nextTheme, recordHistory = true)
      }
    }
    versionHistory.recordVersion(
      theme = nextTheme,
      category = "Marketplace",
      label = "Installed ${item.title}".take(64),
      previousTheme = currentTheme
    )
    return Result.success(nextTheme)
  }

  suspend fun uninstallAndRestorePrevious(
    packageId: String,
    currentTheme: SonicThemeConfig,
    themeManager: ThemeManager,
    versionHistory: VersionHistoryManager
  ): Result<SonicThemeConfig> = withContext(Dispatchers.IO) {
    val existing = packageDao.findById(packageId)
      ?: return@withContext Result.failure(IllegalArgumentException("Package is not installed."))

    packageDao.deleteById(packageId)

    val recent = versionHistory.getRecentVersions(30)
    val preInstall = recent.firstOrNull {
      it.category == "Pre-Install" && it.label.contains(existing.title.take(18), ignoreCase = true)
    } ?: recent.firstOrNull { !it.isActiveSnapshot }

    if (preInstall != null) {
      val rollback = versionHistory.rollbackToVersion(preInstall.id, themeManager)
      if (rollback.isSuccess) {
        return@withContext Result.success(rollback.getOrThrow().restoredTheme)
      }
    }

    val fallback = if (currentTheme.id == "pkg_$packageId") {
      SonicThemePresets.LIQUID_GLASS
    } else {
      currentTheme
    }
    withContext(Dispatchers.Main) {
      themeManager.applyTheme(fallback, recordHistory = true)
    }
    Result.success(fallback)
  }

  companion object {
    private const val MAX_PACKAGE_BYTES = 2 * 1024 * 1024 // 2 MB strict cap

    fun sha256Hex(bytes: ByteArray): String {
      val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
      return digest.joinToString("") { "%02x".format(it) }
    }

    fun isPayloadSafe(raw: String): Boolean {
      val lower = raw.lowercase()
      val blocked = listOf(
        ".dex", ".jar", ".so", ".apk", "\"script\"", "\"eval\"", "\"bytecode\"", "\"dex\""
      )
      return blocked.none { lower.contains(it) }
    }

    private fun sanitizeFileName(raw: String): String =
      raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "pkg" }

    val CURATED_MARKETPLACE_ITEMS: List<MarketplaceCatalogItem> by lazy {
      buildCuratedCatalog()
    }

    private fun curatedItem(
      packageId: String,
      title: String,
      author: String,
      itemType: MarketplaceItemType,
      category: MarketplaceCategory,
      versionCode: Int,
      versionLabel: String,
      description: String,
      payloadJson: String,
      sliceTarget: ComponentSliceTarget? = null,
      primaryArgb: Long = 0xFF32D74BL,
      bgArgb: Long = 0xFF040811L,
      accentArgb: Long = 0xFF64D2FFL
    ): MarketplaceCatalogItem {
      val hash = sha256Hex(payloadJson.toByteArray(Charsets.UTF_8))
      return MarketplaceCatalogItem(
        packageId = packageId,
        title = title,
        author = author,
        itemType = itemType,
        category = category,
        versionCode = versionCode,
        versionLabel = versionLabel,
        description = description,
        downloadUrl = "",
        expectedSha256 = hash,
        payloadJson = payloadJson,
        sliceTarget = sliceTarget,
        previewPrimaryArgb = primaryArgb,
        previewBgArgb = bgArgb,
        previewAccentArgb = accentArgb,
        isCurated = true
      )
    }

    private fun buildCuratedCatalog(): List<MarketplaceCatalogItem> {
      // Complete Themes across diverse categories
      val amoledPro = ThemeJsonSerializer.toJson(
        SonicThemePresets.AMOLED_BLACK.copy(
          id = "mkt_amoled_stealth",
          name = "Stealth OLED Pro",
          isBuiltIn = false,
          primaryColorArgb = 0xFF00E676L,
          accentColorArgb = 0xFF00E676L,
          callButtonColorArgb = 0xFF00C853L
        )
      )
      val neonCyber = ThemeJsonSerializer.toJson(
        SonicThemePresets.LIQUID_GLASS.copy(
          id = "mkt_neon_cyber",
          name = "Cyber Neon Pulse",
          isBuiltIn = false,
          primaryColorArgb = 0xFF00F0FFL,
          secondaryColorArgb = 0xFFFF2A85L,
          accentColorArgb = 0xFF00F0FFL,
          backgroundColorArgb = 0xFF070412L,
          surfaceColorArgb = 0xFF140D28L,
          gradientEnabled = true,
          gradientStartArgb = 0xFF1E0B36L,
          gradientEndArgb = 0xFF04030AL
        )
      )
      val gamingEsports = ThemeJsonSerializer.toJson(
        SonicThemePresets.DARK_LIQUID_GLASS.copy(
          id = "mkt_gaming_nitro",
          name = "Nitro Esports",
          isBuiltIn = false,
          primaryColorArgb = 0xFFFF5722L,
          secondaryColorArgb = 0xFFFFC107L,
          accentColorArgb = 0xFFFF5722L,
          callButtonColorArgb = 0xFF00E676L,
          blurRadiusDp = 4f
        )
      )
      val corporateSlate = ThemeJsonSerializer.toJson(
        SonicThemePresets.LIGHT_GLASS.copy(
          id = "mkt_corporate_slate",
          name = "Executive Slate",
          isBuiltIn = false,
          primaryColorArgb = 0xFF1D4ED8L,
          secondaryColorArgb = 0xFF0F766EL,
          accentColorArgb = 0xFF1D4ED8L
        )
      )
      val pastelBloom = ThemeJsonSerializer.toJson(
        SonicThemePresets.LIGHT_GLASS.copy(
          id = "mkt_pastel_bloom",
          name = "Pastel Blossom",
          isBuiltIn = false,
          primaryColorArgb = 0xFFEC4899L,
          secondaryColorArgb = 0xFF8B5CF6L,
          accentColorArgb = 0xFFF472B6L,
          backgroundColorArgb = 0xFFFFF5F9L,
          gradientStartArgb = 0xFFFCE7F3L,
          gradientEndArgb = 0xFFEDE9FEL
        )
      )
      val animeAbstract = ThemeJsonSerializer.toJson(
        SonicThemePresets.PREMIUM_GRADIENT.copy(
          id = "mkt_anime_prism",
          name = "Astral Sakura",
          isBuiltIn = false,
          primaryColorArgb = 0xFFF43F5EL,
          secondaryColorArgb = 0xFF38BDF8L,
          accentColorArgb = 0xFFF43F5EL,
          gradientStartArgb = 0xFF2D1038L,
          gradientEndArgb = 0xFF090D1AL
        )
      )
      val natureForest = ThemeJsonSerializer.toJson(
        SonicThemePresets.LIQUID_GLASS.copy(
          id = "mkt_nature_forest",
          name = "Emerald Canopy",
          isBuiltIn = false,
          primaryColorArgb = 0xFF10B981L,
          secondaryColorArgb = 0xFFA3E635L,
          accentColorArgb = 0xFF34D399L,
          gradientStartArgb = 0xFF062C22L,
          gradientEndArgb = 0xFF020C09L
        )
      )
      val accessibilityContrast = ThemeJsonSerializer.toJson(
        SonicThemePresets.AMOLED_BLACK.copy(
          id = "mkt_high_contrast",
          name = "WCAG AAA Contrast",
          isBuiltIn = false,
          primaryColorArgb = 0xFFFFFF00L,
          secondaryColorArgb = 0xFF00FFFFL,
          accentColorArgb = 0xFFFFFF00L,
          backgroundColorArgb = 0xFF000000L,
          surfaceColorArgb = 0xFF000000L,
          textPrimaryArgb = 0xFFFFFFFFL,
          textSecondaryArgb = 0xFFFFFFFFL,
          boldTypography = true,
          fontSizeScale = 1.15f
        )
      )
      val retroSynth = ThemeJsonSerializer.toJson(
        SonicThemePresets.PREMIUM_GRADIENT.copy(
          id = "mkt_retro_amber",
          name = "Retro 84 CRT",
          isBuiltIn = false,
          primaryColorArgb = 0xFFFFB000L,
          secondaryColorArgb = 0xFFFF5E3AL,
          accentColorArgb = 0xFFFFB000L,
          backgroundColorArgb = 0xFF120C05L,
          surfaceColorArgb = 0xFF1E1409L,
          gradientStartArgb = 0xFF2C1808L,
          gradientEndArgb = 0xFF080502L
        )
      )

      // Animation Pack (partial merge - preserves colors!)
      val springAnimationPackJson = JSONObject().apply {
        put(
          "timelineAnimations",
          JSONObject().apply {
            val incoming = TimelineAnimationConfig(
              id = "mkt_spring_incoming",
              name = "Elastic Liquid Pop",
              targetEvent = AnimationEventTarget.INCOMING_CALL,
              durationMs = 420,
              curve = AnimationCurveType.SPRING_OVERSHOOT,
              keyframes = listOf(
                KeyframePoint(0f, offsetYDp = 64f, scaleX = 0.84f, scaleY = 0.84f, alpha = 0f, cornerRadiusDp = 36),
                KeyframePoint(0.65f, offsetYDp = -6f, scaleX = 1.04f, scaleY = 1.04f, alpha = 1f, cornerRadiusDp = 26),
                KeyframePoint(1f, offsetYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f, cornerRadiusDp = 24)
              )
            )
            val island = TimelineAnimationConfig(
              id = "mkt_spring_island",
              name = "Fluid Pill Expand",
              targetEvent = AnimationEventTarget.DYNAMIC_ISLAND_EXPAND,
              durationMs = 360,
              curve = AnimationCurveType.SPRING_OVERSHOOT,
              keyframes = listOf(
                KeyframePoint(0f, scaleX = 0.65f, scaleY = 0.70f, alpha = 0.85f, cornerRadiusDp = 38),
                KeyframePoint(1f, scaleX = 1f, scaleY = 1f, alpha = 1f, cornerRadiusDp = 28)
              )
            )
            put(AnimationEventTarget.INCOMING_CALL.name, SonicStudioSerializer.timelineToJson(incoming))
            put(AnimationEventTarget.DYNAMIC_ISLAND_EXPAND.name, SonicStudioSerializer.timelineToJson(island))
          }
        )
      }.toString()

      // Individual Components (apply ONLY their slice!)
      val glassKeypadComponent = JSONObject().apply {
        put("sliceTarget", ComponentSliceTarget.DIAL_PAD_DESIGN.name)
        put(
          "dialPadDesign",
          SonicStudioSerializer.dialPadToJson(
            DialPadDesignConfig(
              keyShape = DialpadShapeStyle.SQUIRCLE,
              keyCornerRadiusDp = 22,
              keyWidthDp = 92,
              keyHeightDp = 64,
              keySpacingDp = 10,
              keyAlpha = 0.76f,
              autoContrastText = true,
              callBtnColorArgb = 0xFF00E676L
            )
          )
        )
      }.toString()

      val islandIncomingComponent = JSONObject().apply {
        put("sliceTarget", ComponentSliceTarget.INCOMING_PRESENTATION.name)
        put(
          "incomingPresentation",
          SonicStudioSerializer.incomingPresentationToJson(
            IncomingCallPresentationConfig(
              activeMode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
              dynamicIsland = IncomingModeProfile(
                mode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
                widthFraction = 0.94f,
                heightDp = 96,
                cornerRadiusDp = 32,
                bgAlpha = 0.92f,
                showCallerPhoto = true,
                showSpamBadge = true
              )
            )
          )
        )
      }.toString()

      val neonButtonSlice = JSONObject().apply {
        put("sliceTarget", ComponentSliceTarget.BUTTON_STYLE.name)
        put("acceptColor", "#FF00E676")
        put("declineColor", "#FFFF1744")
        put("shape", DialpadShapeStyle.PILL.name)
      }.toString()

      // Customization Preset (Typography + Appearance Preset)
      val minimalTypoPreset = JSONObject().apply {
        put("typographyPreset", TypographyPresetId.MINIMAL.name)
        put(
          "appAppearance",
          SonicStudioSerializer.appAppearanceToJson(
            AppAppearanceConfig(
              presetId = AppAppearancePresetId.MINIMAL,
              colorPalette = AppColorPaletteConfig(
                overrideActive = true,
                primaryArgb = 0xFFE5E9F0L,
                secondaryArgb = 0xFF88C0D0L,
                accentArgb = 0xFF88C0D0L,
                backgroundArgb = 0xFF0D1016L,
                surfaceArgb = 0xFF151921L,
                cardArgb = 0xFF1D222DL
              )
            )
          )
        )
      }.toString()

      return listOf(
        curatedItem(
          packageId = "curated_amoled_stealth",
          title = "Stealth OLED Pro",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.AMOLED,
          versionCode = 2,
          versionLabel = "2.0",
          description = "True #000000 AMOLED surface with emerald call highlights.",
          payloadJson = amoledPro,
          primaryArgb = 0xFF00E676L,
          bgArgb = 0xFF000000L,
          accentArgb = 0xFF00E676L
        ),
        curatedItem(
          packageId = "curated_neon_cyber",
          title = "Cyber Neon Pulse",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.NEON,
          versionCode = 1,
          versionLabel = "1.2",
          description = "Electric cyan and magenta neon glass across call & keypad UI.",
          payloadJson = neonCyber,
          primaryArgb = 0xFF00F0FFL,
          bgArgb = 0xFF070412L,
          accentArgb = 0xFFFF2A85L
        ),
        curatedItem(
          packageId = "curated_gaming_nitro",
          title = "Nitro Esports",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.GAMING,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Low-blur high-contrast gaming aesthetic built for Dimensity 700.",
          payloadJson = gamingEsports,
          primaryArgb = 0xFFFF5722L,
          bgArgb = 0xFF000000L,
          accentArgb = 0xFFFFC107L
        ),
        curatedItem(
          packageId = "curated_corporate_slate",
          title = "Executive Slate",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.CORPORATE,
          versionCode = 1,
          versionLabel = "1.1",
          description = "Clean daylight cobalt frosted glass tuned for business calls.",
          payloadJson = corporateSlate,
          primaryArgb = 0xFF1D4ED8L,
          bgArgb = 0xFFEBF2FAL,
          accentArgb = 0xFF0F766EL
        ),
        curatedItem(
          packageId = "curated_pastel_bloom",
          title = "Pastel Blossom",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.PASTEL,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Soft rose and lavender gradient glass with airy cards.",
          payloadJson = pastelBloom,
          primaryArgb = 0xFFEC4899L,
          bgArgb = 0xFFFFF5F9L,
          accentArgb = 0xFF8B5CF6L
        ),
        curatedItem(
          packageId = "curated_anime_prism",
          title = "Astral Sakura",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.ANIME_ABSTRACT,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Vibrant crimson-sky prism gradient inspired by anime cel contrast.",
          payloadJson = animeAbstract,
          primaryArgb = 0xFFF43F5EL,
          bgArgb = 0xFF090D1AL,
          accentArgb = 0xFF38BDF8L
        ),
        curatedItem(
          packageId = "curated_nature_forest",
          title = "Emerald Canopy",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.NATURE,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Deep forest canopy gradients with soft moss highlights.",
          payloadJson = natureForest,
          primaryArgb = 0xFF10B981L,
          bgArgb = 0xFF020C09L,
          accentArgb = 0xFFA3E635L
        ),
        curatedItem(
          packageId = "curated_high_contrast",
          title = "WCAG AAA Contrast",
          author = "SONIC Accessibility",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.ACCESSIBILITY_HIGH_CONTRAST,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Maximum legibility bold typography with pure black & yellow contrast.",
          payloadJson = accessibilityContrast,
          primaryArgb = 0xFFFFFF00L,
          bgArgb = 0xFF000000L,
          accentArgb = 0xFF00FFFFL
        ),
        curatedItem(
          packageId = "curated_retro_amber",
          title = "Retro 84 CRT",
          author = "SONIC Studio",
          itemType = MarketplaceItemType.COMPLETE_THEME,
          category = MarketplaceCategory.RETRO,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Warm phosphor amber monochrome terminal vibe with crisp borders.",
          payloadJson = retroSynth,
          primaryArgb = 0xFFFFB000L,
          bgArgb = 0xFF120C05L,
          accentArgb = 0xFFFF5E3AL
        ),
        curatedItem(
          packageId = "curated_anim_elastic_glass",
          title = "Elastic Liquid Motion Pack",
          author = "SONIC Motion",
          itemType = MarketplaceItemType.ANIMATION_PACK,
          category = MarketplaceCategory.LIQUID_GLASS,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Adds spring incoming & Dynamic Island keyframe curves without changing colors.",
          payloadJson = springAnimationPackJson,
          primaryArgb = 0xFF64D2FFL,
          bgArgb = 0xFF0A1422L,
          accentArgb = 0xFF32D74BL
        ),
        curatedItem(
          packageId = "curated_comp_squircle_keypad",
          title = "Frosted Squircle Dial Pad",
          author = "SONIC Components",
          itemType = MarketplaceItemType.INDIVIDUAL_COMPONENT,
          category = MarketplaceCategory.LIQUID_GLASS,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Installs ONLY dial pad key geometry & translucent squircle surface.",
          payloadJson = glassKeypadComponent,
          sliceTarget = ComponentSliceTarget.DIAL_PAD_DESIGN,
          primaryArgb = 0xFF00E676L,
          bgArgb = 0xFF101928L,
          accentArgb = 0xFF64D2FFL
        ),
        curatedItem(
          packageId = "curated_comp_island_incoming",
          title = "Dynamic Island Call Banner",
          author = "SONIC Components",
          itemType = MarketplaceItemType.INDIVIDUAL_COMPONENT,
          category = MarketplaceCategory.LIQUID_GLASS,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Switches incoming calls to floating Dynamic Island mode with caller badges.",
          payloadJson = islandIncomingComponent,
          sliceTarget = ComponentSliceTarget.INCOMING_PRESENTATION,
          primaryArgb = 0xFF64D2FFL,
          bgArgb = 0xFF0A101AL,
          accentArgb = 0xFF64D2FFL
        ),
        curatedItem(
          packageId = "curated_comp_neon_buttons",
          title = "Neon Pill Call Buttons",
          author = "SONIC Components",
          itemType = MarketplaceItemType.INDIVIDUAL_COMPONENT,
          category = MarketplaceCategory.NEON,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Upgrades Accept & Decline buttons only while keeping your wallpaper & fonts.",
          payloadJson = neonButtonSlice,
          sliceTarget = ComponentSliceTarget.BUTTON_STYLE,
          primaryArgb = 0xFF00E676L,
          bgArgb = 0xFF101928L,
          accentArgb = 0xFFFF1744L
        ),
        curatedItem(
          packageId = "curated_preset_minimal_slate",
          title = "Minimal Nord Typography & Palette",
          author = "SONIC Presets",
          itemType = MarketplaceItemType.CUSTOMIZATION_PRESET,
          category = MarketplaceCategory.MINIMAL,
          versionCode = 1,
          versionLabel = "1.0",
          description = "Applies clean Inter Minimal typography preset + Nord slate color tokens.",
          payloadJson = minimalTypoPreset,
          primaryArgb = 0xFFE5E9F0L,
          bgArgb = 0xFF0D1016L,
          accentArgb = 0xFF88C0D0L
        )
      )
    }
  }
}
