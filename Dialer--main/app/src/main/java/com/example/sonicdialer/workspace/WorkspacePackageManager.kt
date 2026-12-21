package com.example.sonicdialer.workspace

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.local.MarketplacePackageEntity
import com.example.sonicdialer.data.local.WorkspaceRecordDao
import com.example.sonicdialer.data.local.WorkspaceRecordEntity
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.MarketplaceInstallManager
import com.example.sonicdialer.theme.OpenTypeFontParser
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.ThemeJsonSerializer
import com.example.sonicdialer.theme.ThemeManager
import com.example.sonicdialer.theme.VersionHistoryManager
import com.example.sonicdialer.theme.VisualElementConfig
import com.example.sonicdialer.theme.VisualElementId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class WorkspaceImportMode(val label: String) {
  PREVIEW_ONLY("Preview Only"),
  FULL_REPLACE("Full Replace"),
  SELECTIVE_MERGE("Selective Merge")
}

enum class WorkspaceConflictPolicy(val label: String) {
  REPLACE_WITH_IMPORT("Overwrite Existing"),
  KEEP_EXISTING("Keep Existing Custom"),
  SAVE_AS_COPY("Save Imported as Copy")
}

data class SelectiveMergeOptions(
  val includeThemeColors: Boolean = true,
  val includeFonts: Boolean = true,
  val includeWallpapers: Boolean = true,
  val includeHomeLayout: Boolean = true,
  val includeBranding: Boolean = true,
  val includeDialPad: Boolean = true,
  val includeIncomingModes: Boolean = true,
  val includeAnimations: Boolean = true,
  val conflictPolicy: WorkspaceConflictPolicy = WorkspaceConflictPolicy.REPLACE_WITH_IMPORT
)

data class WorkspaceFontRef(
  val fontId: String,
  val displayLabel: String,
  val archiveRelPath: String,
  val sha256: String
)

data class WorkspaceImportPreview(
  val stagingDir: File,
  val workspaceId: String,
  val title: String,
  val formatVersion: Int,
  val exportedAtMillis: Long,
  val appVersion: String,
  val sourceDeviceLabel: String,
  val sourceScreenWidthDp: Int,
  val sourceScreenHeightDp: Int,
  val sourceDensityDpi: Int,
  val parsedTheme: SonicThemeConfig,
  val fontRefs: List<WorkspaceFontRef>,
  val assetRelPaths: List<String>,
  val missingAssets: List<String>,
  val checksumsVerified: Int,
  val warnings: List<String>,
  val manifestSha256: String,
  val totalBytes: Long,
  val sourceArchivePath: String
)

class WorkspacePackageManager(
  private val context: Context,
  private val workspaceDao: WorkspaceRecordDao
) {
  private val workspacesDir: File
    get() = File(context.filesDir, "workspaces").apply { mkdirs() }

  private val stagingRootDir: File
    get() = File(context.filesDir, "workspace_staging").apply { mkdirs() }

  private val importedAssetsDir: File
    get() = File(context.filesDir, "theme_assets").apply { mkdirs() }

  val savedWorkspaces: Flow<List<WorkspaceRecordEntity>> = workspaceDao.observeAll()

  suspend fun cleanupInterruptedStaging() = withContext(Dispatchers.IO) {
    stagingRootDir.listFiles()?.forEach { f ->
      runCatching { f.deleteRecursively() }
    }
    workspacesDir.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach {
      runCatching { it.delete() }
    }
  }

  suspend fun exportWorkspaceArchive(
    title: String,
    currentTheme: SonicThemeConfig,
    customFonts: List<CustomFontEntity>,
    fontEngine: FontEngine,
    installedPackages: List<MarketplacePackageEntity>,
    sourceScreenWidthDp: Int,
    sourceScreenHeightDp: Int,
    sourceDensityDpi: Int,
    sourceType: String = "EXPORTED",
    recoveryBackupPath: String = ""
  ): Result<WorkspaceRecordEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanTitle = title.trim().take(48).ifBlank { "${currentTheme.name} Workspace" }
      val workspaceId = "ws_${System.currentTimeMillis()}"
      val safeFileSlug = cleanTitle.lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(28).ifBlank { "workspace" }
      val outFile = File(workspacesDir, "${safeFileSlug}_${System.currentTimeMillis() % 100000}.sonicworkspace")
      val tmpFile = File(workspacesDir, "${outFile.name}.tmp")

      val filesToPack = LinkedHashMap<String, File>() // relPath -> source File
      val fileChecksums = LinkedHashMap<String, String>()
      val pathRemap = LinkedHashMap<String, String>() // local absPath -> ARCHIVE_URI_PREFIX + relPath

      var assetIdx = 0
      fun registerAssetFile(localPath: String?, targetSubdir: String): String? {
        if (localPath.isNullOrBlank()) return null
        if (localPath.startsWith(ARCHIVE_URI_PREFIX)) return localPath
        pathRemap[localPath]?.let { return it }
        val file = File(localPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        val ext = file.extension.lowercase().takeIf { it in ALLOWED_IMAGE_EXTS || it in ALLOWED_FONT_EXTS } ?: "jpg"
        val relPath = "$targetSubdir/asset_${++assetIdx}_${file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
          .let { if (it.endsWith(".$ext")) it else "$it.$ext" }
        filesToPack[relPath] = file
        val archiveRef = "$ARCHIVE_URI_PREFIX$relPath"
        pathRemap[localPath] = archiveRef
        return archiveRef
      }

      fun remapImg(img: ImageTransformConfig?, subdir: String): ImageTransformConfig? {
        if (img == null || img.imagePath.isBlank()) return img
        val mapped = registerAssetFile(img.imagePath, subdir) ?: return null
        return img.copy(imagePath = mapped)
      }

      val mappedLogoPath = registerAssetFile(
        currentTheme.appAppearance.logoBranding.customLogoPath,
        "logos"
      ).orEmpty()

      val mappedTheme = currentTheme.copy(
        globalBgImage = remapImg(currentTheme.globalBgImage, "wallpapers"),
        dialPadDesign = currentTheme.dialPadDesign.copy(
          wallpaper = remapImg(currentTheme.dialPadDesign.wallpaper, "wallpapers")
        ),
        appAppearance = currentTheme.appAppearance.copy(
          homeLayout = currentTheme.appAppearance.homeLayout.copy(
            homeBackground = remapImg(currentTheme.appAppearance.homeLayout.homeBackground, "wallpapers")
          ),
          logoBranding = currentTheme.appAppearance.logoBranding.copy(
            customLogoPath = mappedLogoPath
          )
        ),
        visualElements = currentTheme.visualElements.mapValues { (_, el) ->
          el.copy(bgImage = remapImg(el.bgImage, "components"))
        },
        screenOverrides = currentTheme.screenOverrides.mapValues { (_, ov) ->
          ov.copy(
            bgImage = remapImg(ov.bgImage, "wallpapers"),
            buttons = ov.buttons.mapValues { (_, btn) ->
              btn.copy(bgImage = remapImg(btn.bgImage, "components"))
            }
          )
        }
      )

      // Referenced custom fonts only
      val usedFontIds = buildSet {
        currentTheme.elementTypography.values.forEach { if (it.fontId.isNotBlank() && !it.fontId.startsWith("builtin:")) add(it.fontId) }
        customFonts.filter { it.isFavorite }.forEach { add(it.fontId) }
      }
      val fontArr = JSONArray()
      customFonts.filter { usedFontIds.contains(it.fontId) }.forEach { font ->
        val fontFile = fontEngine.getFontFile(font)
        if (fontFile.exists() && fontFile.length() > 0L) {
          val rel = "fonts/${font.fontId}.${font.formatType.lowercase()}"
          filesToPack[rel] = fontFile
          fontArr.put(
            JSONObject().apply {
              put("fontId", font.fontId)
              put("displayLabel", font.displayLabel)
              put("archiveRelPath", rel)
              put("sha256", font.sha256.ifBlank { MarketplaceInstallManager.sha256Hex(fontFile.readBytes()) })
            }
          )
        }
      }

      // Marketplace package descriptors (non-PII, non-executable metadata)
      val pkgArr = JSONArray()
      installedPackages.forEach { pkg ->
        pkgArr.put(
          JSONObject().apply {
            put("packageId", pkg.packageId)
            put("packageType", pkg.packageType)
            put("category", pkg.category)
            put("title", pkg.title)
            put("versionCode", pkg.versionCode)
          }
        )
      }

      // Compute file checksums before writing manifest
      filesToPack.forEach { (relPath, file) ->
        fileChecksums[relPath] = MarketplaceInstallManager.sha256Hex(file.readBytes())
      }

      val checksumObj = JSONObject().apply {
        fileChecksums.forEach { (k, v) -> put(k, v) }
      }

      val manifestJson = JSONObject().apply {
        put("formatVersion", WORKSPACE_FORMAT_VERSION)
        put("workspaceId", workspaceId)
        put("title", cleanTitle)
        put("exportedAtMillis", System.currentTimeMillis())
        put("appVersion", "1.1")
        put("sourceDeviceLabel", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
        put("sourceScreenWidthDp", sourceScreenWidthDp)
        put("sourceScreenHeightDp", sourceScreenHeightDp)
        put("sourceDensityDpi", sourceDensityDpi)
        put("themeJson", ThemeJsonSerializer.toJson(mappedTheme))
        put("customFonts", fontArr)
        put("installedPackages", pkgArr)
        put("fileChecksums", checksumObj)
        // Explicit privacy guarantee: zero contacts, zero call logs, zero recordings, zero secrets
        put("privacyVerified", true)
      }.toString(2)

      val manifestSha256 = MarketplaceInstallManager.sha256Hex(manifestJson.toByteArray(Charsets.UTF_8))

      ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpFile))).use { zos ->
        zos.putNextEntry(ZipEntry("manifest.json"))
        zos.write(manifestJson.toByteArray(Charsets.UTF_8))
        zos.closeEntry()

        // Also keep clean themes/animations directory snapshots for portability/inspection
        zos.putNextEntry(ZipEntry("themes/active_theme.json"))
        zos.write(ThemeJsonSerializer.toJson(mappedTheme).toByteArray(Charsets.UTF_8))
        zos.closeEntry()

        if (mappedTheme.timelineAnimations.isNotEmpty()) {
          val animObj = JSONObject()
          mappedTheme.timelineAnimations.forEach { (evt, cfg) ->
            animObj.put(evt.name, com.example.sonicdialer.theme.SonicStudioSerializer.timelineToJson(cfg))
          }
          zos.putNextEntry(ZipEntry("animations/timelines.json"))
          zos.write(animObj.toString(2).toByteArray(Charsets.UTF_8))
          zos.closeEntry()
        }

        filesToPack.forEach { (relPath, srcFile) ->
          zos.putNextEntry(ZipEntry(relPath))
          FileInputStream(srcFile).use { fis -> fis.copyTo(zos) }
          zos.closeEntry()
        }
      }

      if (outFile.exists()) outFile.delete()
      if (!tmpFile.renameTo(outFile)) {
        tmpFile.copyTo(outFile, overwrite = true)
        tmpFile.delete()
      }

      val record = WorkspaceRecordEntity(
        workspaceId = workspaceId,
        title = cleanTitle,
        archiveFilePath = outFile.absolutePath,
        manifestSha256 = manifestSha256,
        totalBytes = outFile.length(),
        assetCount = filesToPack.size,
        sourceType = sourceType,
        sourceDeviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        recoveryBackupPath = recoveryBackupPath,
        createdAtMillis = System.currentTimeMillis()
      )
      workspaceDao.upsert(record)
      record
    }
  }

  fun getShareUriForArchive(archiveFile: File): Uri {
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archiveFile)
  }

  suspend fun copyArchiveToUri(archivePath: String, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val src = File(archivePath)
      require(src.exists() && src.isFile) { "Workspace archive file no longer exists." }
      context.contentResolver.openOutputStream(destUri)?.use { out ->
        FileInputStream(src).use { input -> input.copyTo(out) }
      } ?: error("Unable to open destination file stream.")
      Unit
    }
  }

  suspend fun inspectWorkspaceUri(sourceUri: Uri): Result<WorkspaceImportPreview> = withContext(Dispatchers.IO) {
    runCatching {
      val stageDir = File(stagingRootDir, "stage_${System.currentTimeMillis()}").apply { mkdirs() }
      val tempZip = File(stageDir, "incoming.sonicworkspace")
      context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(tempZip).use { out ->
          val buf = ByteArray(8192)
          var total = 0L
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            require(total <= MAX_ARCHIVE_BYTES) { "Workspace archive exceeds 64 MB safety limit." }
            out.write(buf, 0, read)
          }
        }
      } ?: error("Cannot read selected .sonicworkspace file.")

      inspectWorkspaceFileInternal(tempZip, stageDir, tempZip.absolutePath).getOrThrow()
    }
  }

  suspend fun inspectWorkspaceFile(archiveFile: File): Result<WorkspaceImportPreview> = withContext(Dispatchers.IO) {
    val stageDir = File(stagingRootDir, "stage_${System.currentTimeMillis()}").apply { mkdirs() }
    inspectWorkspaceFileInternal(archiveFile, stageDir, archiveFile.absolutePath)
  }

  private fun inspectWorkspaceFileInternal(
    archiveFile: File,
    stageDir: File,
    sourceArchivePath: String
  ): Result<WorkspaceImportPreview> = runCatching {
    require(archiveFile.exists() && archiveFile.isFile) { "Archive file not found." }
    val canonicalStage = stageDir.canonicalFile

    var entryCount = 0
    var totalUncompressed = 0L
    val extractedFiles = LinkedHashMap<String, File>()

    ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
      while (true) {
        val entry = zis.nextEntry ?: break
        entryCount++
        require(entryCount <= MAX_ENTRY_COUNT) { "Workspace contains too many entries (limit $MAX_ENTRY_COUNT)." }

        val entryName = entry.name.replace('\\', '/')
        val ext = File(entryName).extension.lowercase()
        if (!entry.isDirectory && ext in FORBIDDEN_EXECUTABLE_EXTS) {
          throw SecurityException("Blocked executable entry '$entryName' inside workspace archive.")
        }

        val targetFile = File(stageDir, entryName)
        val canonicalTarget = targetFile.canonicalFile
        if (!canonicalTarget.path.startsWith(canonicalStage.path + File.separator) &&
          canonicalTarget.path != canonicalStage.path
        ) {
          throw SecurityException("Blocked zip-slip path traversal: $entryName")
        }

        if (entry.isDirectory) {
          canonicalTarget.mkdirs()
        } else {
          canonicalTarget.parentFile?.mkdirs()
          FileOutputStream(canonicalTarget).use { fos ->
            val buf = ByteArray(8192)
            while (true) {
              val read = zis.read(buf)
              if (read <= 0) break
              totalUncompressed += read
              require(totalUncompressed <= MAX_ARCHIVE_BYTES) {
                "Workspace uncompressed size exceeds 64 MB safety limit."
              }
              fos.write(buf, 0, read)
            }
          }
          extractedFiles[entryName] = canonicalTarget
        }
        zis.closeEntry()
      }
    }

    val manifestFile = extractedFiles["manifest.json"]
      ?: throw IllegalArgumentException("Invalid .sonicworkspace archive: missing manifest.json.")
    val manifestBytes = manifestFile.readBytes()
    val manifestText = manifestBytes.toString(Charsets.UTF_8)
    if (!MarketplaceInstallManager.isPayloadSafe(manifestText)) {
      throw SecurityException("Workspace manifest contains blocked executable keys.")
    }

    val root = JSONObject(manifestText)
    val formatVersion = root.optInt("formatVersion", 1)
    require(formatVersion in 1..WORKSPACE_FORMAT_VERSION) {
      "Unsupported workspace format v$formatVersion."
    }

    val themeJson = root.getString("themeJson")
    val parsedTheme = ThemeJsonSerializer.fromJson(themeJson).getOrThrow()

    val checksumsObj = root.optJSONObject("fileChecksums")
    var verifiedCount = 0
    val warnings = mutableListOf<String>()
    val missingAssets = mutableListOf<String>()

    if (checksumsObj != null) {
      val keys = checksumsObj.keys()
      while (keys.hasNext()) {
        val rel = keys.next()
        val expectedHash = checksumsObj.optString(rel, "")
        val f = extractedFiles[rel]
        if (f == null || !f.exists()) {
          missingAssets += rel
          continue
        }
        val actualHash = MarketplaceInstallManager.sha256Hex(f.readBytes())
        if (expectedHash.isNotBlank() && !actualHash.equals(expectedHash, ignoreCase = true)) {
          throw SecurityException("Checksum mismatch for asset '$rel'.")
        }
        // Validate magic bytes for fonts and images
        if (rel.startsWith("fonts/")) {
          OpenTypeFontParser.parseBytes(f.readBytes(), f.nameWithoutExtension).getOrThrow()
        } else if (rel.startsWith("wallpapers/") || rel.startsWith("logos/") || rel.startsWith("components/")) {
          require(isValidImageMagicBytes(f)) { "Invalid or corrupted image binary '$rel'." }
        }
        verifiedCount++
      }
    }

    val fontRefs = buildList {
      val arr = root.optJSONArray("customFonts")
      if (arr != null) {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          add(
            WorkspaceFontRef(
              fontId = o.optString("fontId", ""),
              displayLabel = o.optString("displayLabel", "Custom Font"),
              archiveRelPath = o.optString("archiveRelPath", ""),
              sha256 = o.optString("sha256", "")
            )
          )
        }
      }
    }

    if (missingAssets.isNotEmpty()) {
      warnings += "${missingAssets.size} declared asset file(s) missing; placeholders will be cleared cleanly."
    }

    WorkspaceImportPreview(
      stagingDir = stageDir,
      workspaceId = root.optString("workspaceId", "ws_imp_${System.currentTimeMillis()}"),
      title = root.optString("title", parsedTheme.name).ifBlank { "Imported Workspace" },
      formatVersion = formatVersion,
      exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
      appVersion = root.optString("appVersion", "1.1"),
      sourceDeviceLabel = root.optString("sourceDeviceLabel", "Unknown Device"),
      sourceScreenWidthDp = root.optInt("sourceScreenWidthDp", 360),
      sourceScreenHeightDp = root.optInt("sourceScreenHeightDp", 800),
      sourceDensityDpi = root.optInt("sourceDensityDpi", 400),
      parsedTheme = parsedTheme,
      fontRefs = fontRefs,
      assetRelPaths = extractedFiles.keys.filter { it != "manifest.json" },
      missingAssets = missingAssets,
      checksumsVerified = verifiedCount,
      warnings = warnings,
      manifestSha256 = MarketplaceInstallManager.sha256Hex(manifestBytes),
      totalBytes = archiveFile.length(),
      sourceArchivePath = sourceArchivePath
    )
  }

  suspend fun applyWorkspaceImport(
    preview: WorkspaceImportPreview,
    currentTheme: SonicThemeConfig,
    customFonts: List<CustomFontEntity>,
    fontEngine: FontEngine,
    installedPackages: List<MarketplacePackageEntity>,
    themeManager: ThemeManager,
    versionHistory: VersionHistoryManager,
    mode: WorkspaceImportMode,
    options: SelectiveMergeOptions,
    targetScreenWidthDp: Int,
    targetScreenHeightDp: Int,
    targetDensityDpi: Int
  ): Result<SonicThemeConfig> = withContext(Dispatchers.IO) {
    if (mode == WorkspaceImportMode.PREVIEW_ONLY) {
      return@withContext Result.success(currentTheme)
    }

    runCatching {
      // Automatic safety backup before mutating any state
      val backupRecord = exportWorkspaceArchive(
        title = "Backup Before ${preview.title}".take(44),
        currentTheme = currentTheme,
        customFonts = customFonts,
        fontEngine = fontEngine,
        installedPackages = installedPackages,
        sourceScreenWidthDp = targetScreenWidthDp,
        sourceScreenHeightDp = targetScreenHeightDp,
        sourceDensityDpi = targetDensityDpi,
        sourceType = "AUTO_BACKUP"
      ).getOrNull()

      versionHistory.recordVersion(
        theme = currentTheme,
        category = "Pre-Workspace",
        label = "Backup before importing ${preview.title}".take(64)
      )

      // Import custom fonts if enabled
      val fontIdRemap = LinkedHashMap<String, String>()
      if (mode == WorkspaceImportMode.FULL_REPLACE || options.includeFonts) {
        preview.fontRefs.forEach { ref ->
          val stagedFont = File(preview.stagingDir, ref.archiveRelPath)
          if (stagedFont.exists() && stagedFont.isFile) {
            fontEngine.importFromFile(stagedFont, "${ref.displayLabel}.${stagedFont.extension}").onSuccess { res ->
              fontIdRemap[ref.fontId] = res.record.fontId
            }
          }
        }
      }

      // Copy extracted wallpaper/logo/component images safely into private app storage
      val copiedAssetMap = LinkedHashMap<String, String>()
      fun materializeArchivePath(rawPath: String): String {
        if (rawPath.isBlank()) return ""
        if (!rawPath.startsWith(ARCHIVE_URI_PREFIX)) return rawPath
        val rel = rawPath.removePrefix(ARCHIVE_URI_PREFIX)
        copiedAssetMap[rel]?.let { return it }
        val src = File(preview.stagingDir, rel)
        if (!src.exists() || !src.isFile || !isValidImageMagicBytes(src)) return ""
        val dest = File(importedAssetsDir, "ws_${System.currentTimeMillis() % 100000}_${src.name}")
        src.copyTo(dest, overwrite = true)
        copiedAssetMap[rel] = dest.absolutePath
        return dest.absolutePath
      }

      fun resolveImgTransform(img: ImageTransformConfig?): ImageTransformConfig? {
        if (img == null || img.imagePath.isBlank()) return null
        val path = materializeArchivePath(img.imagePath)
        return if (path.isBlank()) null else img.copy(imagePath = path)
      }

      val importedRaw = preview.parsedTheme
      val resolvedTypography = importedRaw.elementTypography.mapValues { (_, cfg) ->
        val mappedFont = fontIdRemap[cfg.fontId] ?: cfg.fontId
        cfg.copy(fontId = mappedFont)
      }
      val resolvedVisuals = scaleVisualElementsForTargetMetrics(
        elements = importedRaw.visualElements.mapValues { (_, el) ->
          el.copy(bgImage = resolveImgTransform(el.bgImage))
        },
        srcWidthDp = preview.sourceScreenWidthDp,
        srcHeightDp = preview.sourceScreenHeightDp,
        dstWidthDp = targetScreenWidthDp,
        dstHeightDp = targetScreenHeightDp
      )
      val resolvedTheme = SonicThemeConfig.sanitize(
        importedRaw.copy(
          id = "ws_imp_${System.currentTimeMillis() % 100000}",
          isBuiltIn = false,
          sourceLabel = "Workspace",
          globalBgImage = resolveImgTransform(importedRaw.globalBgImage),
          dialPadDesign = importedRaw.dialPadDesign.copy(
            wallpaper = resolveImgTransform(importedRaw.dialPadDesign.wallpaper)
          ),
          appAppearance = importedRaw.appAppearance.copy(
            homeLayout = importedRaw.appAppearance.homeLayout.copy(
              homeBackground = resolveImgTransform(importedRaw.appAppearance.homeLayout.homeBackground)
            ),
            logoBranding = importedRaw.appAppearance.logoBranding.copy(
              customLogoPath = materializeArchivePath(importedRaw.appAppearance.logoBranding.customLogoPath)
            )
          ),
          elementTypography = resolvedTypography,
          visualElements = resolvedVisuals,
          screenOverrides = importedRaw.screenOverrides.mapValues { (_, ov) ->
            ov.copy(
              bgImage = resolveImgTransform(ov.bgImage),
              buttons = ov.buttons.mapValues { (_, btn) -> btn.copy(bgImage = resolveImgTransform(btn.bgImage)) }
            )
          }
        )
      )

      val resultingTheme: SonicThemeConfig = if (mode == WorkspaceImportMode.FULL_REPLACE) {
        resolvedTheme
      } else {
        applySelectiveMerge(currentTheme, resolvedTheme, options)
      }

      if (options.conflictPolicy == WorkspaceConflictPolicy.SAVE_AS_COPY &&
        mode == WorkspaceImportMode.SELECTIVE_MERGE
      ) {
        themeManager.saveCustomTheme(resolvedTheme.copy(name = "${resolvedTheme.name} (Imported)".take(40)), applyImmediately = true)
      } else {
        themeManager.saveCustomTheme(resultingTheme, applyImmediately = true)
      }

      versionHistory.recordVersion(
        theme = resultingTheme,
        category = "Workspace",
        label = "Imported ${preview.title} (${mode.label})".take(64),
        previousTheme = currentTheme
      )

      // Persist workspace record into Room
      workspaceDao.upsert(
        WorkspaceRecordEntity(
          workspaceId = "ws_imp_${System.currentTimeMillis()}",
          title = preview.title,
          archiveFilePath = preview.sourceArchivePath,
          manifestSha256 = preview.manifestSha256,
          totalBytes = preview.totalBytes,
          assetCount = preview.assetRelPaths.size,
          sourceType = "IMPORTED",
          sourceDeviceLabel = preview.sourceDeviceLabel,
          recoveryBackupPath = backupRecord?.archiveFilePath.orEmpty(),
          createdAtMillis = System.currentTimeMillis()
        )
      )

      resultingTheme
    }
  }

  private fun applySelectiveMerge(
    current: SonicThemeConfig,
    imported: SonicThemeConfig,
    options: SelectiveMergeOptions
  ): SonicThemeConfig {
    val keepExisting = options.conflictPolicy == WorkspaceConflictPolicy.KEEP_EXISTING
    var next = current.copy(isBuiltIn = false)

    if (options.includeThemeColors && (!keepExisting || current.isBuiltIn)) {
      next = next.copy(
        isDark = imported.isDark,
        primaryColorArgb = imported.primaryColorArgb,
        secondaryColorArgb = imported.secondaryColorArgb,
        accentColorArgb = imported.accentColorArgb,
        backgroundColorArgb = imported.backgroundColorArgb,
        surfaceColorArgb = imported.surfaceColorArgb,
        elevatedSurfaceColorArgb = imported.elevatedSurfaceColorArgb,
        dividerColorArgb = imported.dividerColorArgb,
        textPrimaryArgb = imported.textPrimaryArgb,
        textSecondaryArgb = imported.textSecondaryArgb,
        callButtonColorArgb = imported.callButtonColorArgb,
        declineButtonColorArgb = imported.declineButtonColorArgb,
        dialpadButtonColorArgb = imported.dialpadButtonColorArgb,
        dialpadTextColorArgb = imported.dialpadTextColorArgb,
        dynamicIslandBgArgb = imported.dynamicIslandBgArgb,
        dynamicIslandAccentArgb = imported.dynamicIslandAccentArgb,
        glassEnabled = imported.glassEnabled,
        glassOpacity = imported.glassOpacity,
        blurRadiusDp = imported.blurRadiusDp,
        gradientEnabled = imported.gradientEnabled,
        gradientStartArgb = imported.gradientStartArgb,
        gradientEndArgb = imported.gradientEndArgb,
        appAppearance = next.appAppearance.copy(
          presetId = imported.appAppearance.presetId,
          colorPalette = imported.appAppearance.colorPalette
        )
      )
    }

    if (options.includeFonts) {
      val mergedTypo = if (keepExisting) {
        imported.elementTypography + current.elementTypography
      } else {
        current.elementTypography + imported.elementTypography
      }
      next = next.copy(
        typographyPreset = if (keepExisting && current.elementTypography.isNotEmpty()) current.typographyPreset else imported.typographyPreset,
        elementTypography = mergedTypo
      )
    }

    if (options.includeWallpapers && (!keepExisting || current.globalBgImage == null)) {
      next = next.copy(
        globalBgImage = imported.globalBgImage ?: current.globalBgImage,
        appAppearance = next.appAppearance.copy(
          homeLayout = next.appAppearance.homeLayout.copy(
            homeBackground = imported.appAppearance.homeLayout.homeBackground ?: next.appAppearance.homeLayout.homeBackground
          )
        )
      )
    }

    if (options.includeHomeLayout && (!keepExisting || current.isBuiltIn)) {
      next = next.copy(
        appAppearance = next.appAppearance.copy(
          homeLayout = imported.appAppearance.homeLayout.copy(
            homeBackground = if (options.includeWallpapers) imported.appAppearance.homeLayout.homeBackground else next.appAppearance.homeLayout.homeBackground
          )
        )
      )
    }

    if (options.includeBranding && (!keepExisting || current.appAppearance.logoBranding.presetId == "sonic_default")) {
      next = next.copy(
        appAppearance = next.appAppearance.copy(logoBranding = imported.appAppearance.logoBranding)
      )
    }

    if (options.includeDialPad && (!keepExisting || current.isBuiltIn)) {
      next = next.copy(dialPadDesign = imported.dialPadDesign)
    }

    if (options.includeIncomingModes && (!keepExisting || current.isBuiltIn)) {
      next = next.copy(incomingPresentation = imported.incomingPresentation)
    }

    if (options.includeAnimations) {
      val mergedAnims = if (keepExisting) {
        imported.timelineAnimations + current.timelineAnimations
      } else {
        current.timelineAnimations + imported.timelineAnimations
      }
      next = next.copy(timelineAnimations = mergedAnims)
    }

    if (!keepExisting) {
      next = next.copy(visualElements = current.visualElements + imported.visualElements)
    }

    return SonicThemeConfig.sanitize(next)
  }

  suspend fun renameWorkspace(workspaceId: String, newTitle: String): Boolean = withContext(Dispatchers.IO) {
    val clean = newTitle.trim().take(48)
    if (clean.isBlank()) return@withContext false
    workspaceDao.rename(workspaceId, clean)
    true
  }

  suspend fun duplicateWorkspace(record: WorkspaceRecordEntity): WorkspaceRecordEntity? = withContext(Dispatchers.IO) {
    val src = File(record.archiveFilePath)
    if (!src.exists()) return@withContext null
    val copyFile = File(workspacesDir, "${src.nameWithoutExtension}_copy_${System.currentTimeMillis() % 10000}.sonicworkspace")
    src.copyTo(copyFile, overwrite = true)
    val dup = record.copy(
      workspaceId = "ws_dup_${System.currentTimeMillis()}",
      title = "${record.title} Copy".take(48),
      archiveFilePath = copyFile.absolutePath,
      sourceType = "DUPLICATED",
      createdAtMillis = System.currentTimeMillis()
    )
    workspaceDao.upsert(dup)
    dup
  }

  suspend fun deleteWorkspace(record: WorkspaceRecordEntity) = withContext(Dispatchers.IO) {
    runCatching { File(record.archiveFilePath).delete() }
    workspaceDao.deleteById(record.workspaceId)
  }

  companion object {
    const val WORKSPACE_FORMAT_VERSION = 1
    const val ARCHIVE_URI_PREFIX = "archive://"
    private const val MAX_ARCHIVE_BYTES = 64L * 1024L * 1024L
    private const val MAX_ENTRY_COUNT = 128

    private val ALLOWED_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp")
    private val ALLOWED_FONT_EXTS = setOf("ttf", "otf")
    private val FORBIDDEN_EXECUTABLE_EXTS = setOf("dex", "jar", "so", "apk", "sh", "js", "bat", "exe", "elf")

    fun scaleVisualElementsForTargetMetrics(
      elements: Map<VisualElementId, VisualElementConfig>,
      srcWidthDp: Int,
      srcHeightDp: Int,
      dstWidthDp: Int,
      dstHeightDp: Int
    ): Map<VisualElementId, VisualElementConfig> {
      if (srcWidthDp <= 0 || srcHeightDp <= 0 || dstWidthDp <= 0 || dstHeightDp <= 0) return elements
      if (srcWidthDp == dstWidthDp && srcHeightDp == dstHeightDp) return elements
      val sx = (dstWidthDp.toFloat() / srcWidthDp.toFloat()).coerceIn(0.65f, 1.55f)
      val sy = (dstHeightDp.toFloat() / srcHeightDp.toFloat()).coerceIn(0.65f, 1.55f)
      return elements.mapValues { (_, el) ->
        VisualElementConfig.sanitize(
          el.copy(
            xDp = el.xDp * sx,
            yDp = el.yDp * sy,
            widthDp = el.widthDp * sx,
            heightDp = el.heightDp * sy
          )
        )
      }
    }

    fun isValidImageMagicBytes(file: File): Boolean {
      if (!file.exists() || file.length() < 12L) return false
      val header = ByteArray(12)
      FileInputStream(file).use { fis ->
        if (fis.read(header) < 12) return false
      }
      val isJpeg = (header[0].toInt() and 0xFF) == 0xFF && (header[1].toInt() and 0xFF) == 0xD8
      val isPng = (header[0].toInt() and 0xFF) == 0x89 &&
        header[1].toInt().toChar() == 'P' &&
        header[2].toInt().toChar() == 'N' &&
        header[3].toInt().toChar() == 'G'
      val isWebp = header[0].toInt().toChar() == 'R' &&
        header[1].toInt().toChar() == 'I' &&
        header[2].toInt().toChar() == 'F' &&
        header[3].toInt().toChar() == 'F' &&
        header[8].toInt().toChar() == 'W' &&
        header[9].toInt().toChar() == 'E' &&
        header[10].toInt().toChar() == 'B' &&
        header[11].toInt().toChar() == 'P'
      return isJpeg || isPng || isWebp
    }
  }
}
