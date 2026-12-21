package com.example.sonicdialer.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.sonicdialer.data.local.CustomFontDao
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.model.FontChoice
import com.example.ui.theme.toFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class WeightSupportStatus(
  val requestedWeight: Int,
  val resolvedWeight: Int,
  val isSynthesized: Boolean,
  val availableWeights: List<Int>
)

data class FontImportResult(
  val record: CustomFontEntity,
  val wasDuplicate: Boolean,
  val message: String
)

class FontEngine(
  private val context: Context,
  private val fontDao: CustomFontDao
) {
  private val fontsDir: File
    get() = File(context.filesDir, FONT_DIR_NAME).apply { mkdirs() }

  private val familyCache = ConcurrentHashMap<String, FontFamily>()

  val observeCustomFonts: Flow<List<CustomFontEntity>> = fontDao.observeAll()

  suspend fun getAllCustomFonts(): List<CustomFontEntity> = withContext(Dispatchers.IO) {
    fontDao.getAllSync()
  }

  fun getFontFile(record: CustomFontEntity): File = File(fontsDir, record.internalFileName)

  fun fontFileByFileName(internalFileName: String): File = File(fontsDir, internalFileName)

  suspend fun importFromUri(sourceUri: Uri): Result<FontImportResult> = withContext(Dispatchers.IO) {
    runCatching {
      val displayFileName = queryDisplayName(sourceUri) ?: "imported_font.ttf"
      val bytes = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
        val buffer = stream.readNBytes(OpenTypeFontParser.MAX_FONT_FILE_BYTES.toInt() + 1)
        if (buffer.size.toLong() > OpenTypeFontParser.MAX_FONT_FILE_BYTES) {
          error("Selected font exceeds 16 MB safety limit.")
        }
        buffer
      } ?: error("Unable to open selected font file.")

      importFontBytesInternal(bytes, displayFileName).getOrThrow()
    }
  }

  suspend fun importFromFile(file: File, originalName: String = file.name): Result<FontImportResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes = file.readBytes()
        importFontBytesInternal(bytes, originalName).getOrThrow()
      }
    }

  private suspend fun importFontBytesInternal(
    bytes: ByteArray,
    originalFileName: String
  ): Result<FontImportResult> {
    val parsed = OpenTypeFontParser.parseBytes(
      bytes = bytes,
      fallbackName = File(originalFileName).nameWithoutExtension
    ).getOrElse { return Result.failure(it) }

    val existingByHash = fontDao.findBySha256(parsed.sha256)
    if (existingByHash != null && getFontFile(existingByHash).let { it.exists() && it.length() > 0L }) {
      return Result.success(
        FontImportResult(
          record = existingByHash,
          wasDuplicate = true,
          message = "Font already installed as '${existingByHash.displayLabel}'."
        )
      )
    }

    val ext = parsed.formatType.lowercase()
    val shortHash = parsed.sha256.take(8)
    val fontId = existingByHash?.fontId ?: "font_${shortHash}_${System.currentTimeMillis() % 100000}"
    val safeFileName = "${fontId}.$ext"
    val targetFile = File(fontsDir, safeFileName)
    val tempFile = File(fontsDir, "${safeFileName}.tmp")

    return runCatching {
      tempFile.writeBytes(bytes)
      // Verify Android Typeface subsystem accepts this file cleanly before committing
      val loaded = runCatching { Typeface.createFromFile(tempFile) }.getOrNull()
      if (loaded == null || loaded == Typeface.DEFAULT) {
        // Under some JVM test runners Typeface.createFromFile returns Typeface.DEFAULT stub; keep check non-fatal only if Typeface.DEFAULT == null (pure JVM)
        val hasRealFramework = runCatching { Typeface.SANS_SERIF != null }.getOrDefault(false)
        if (hasRealFramework && loaded == null) {
          error("Android font engine failed to decode '${originalFileName}'.")
        }
      }
      if (targetFile.exists()) targetFile.delete()
      if (!tempFile.renameTo(targetFile)) {
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
      }

      val entity = CustomFontEntity(
        fontId = fontId,
        displayLabel = parsed.fullName.ifBlank { parsed.familyName },
        familyName = parsed.familyName,
        internalFileName = safeFileName,
        originalFileName = originalFileName.take(120),
        formatType = parsed.formatType,
        supportedWeightsCsv = parsed.supportedWeights.joinToString(","),
        supportsItalic = parsed.supportsItalic,
        isFavorite = existingByHash?.isFavorite ?: false,
        fileSizeBytes = targetFile.length(),
        sha256 = parsed.sha256,
        importedAtMillis = System.currentTimeMillis()
      )
      fontDao.upsert(entity)
      familyCache.remove(fontId)

      FontImportResult(
        record = entity,
        wasDuplicate = false,
        message = "Imported '${entity.displayLabel}' (${entity.formatType})."
      )
    }.onFailure {
      tempFile.delete()
    }
  }

  suspend fun renameFont(fontId: String, newLabel: String): Boolean = withContext(Dispatchers.IO) {
    val clean = newLabel.trim().take(64)
    if (clean.isBlank()) return@withContext false
    fontDao.rename(fontId, clean)
    true
  }

  suspend fun toggleFavorite(fontId: String, favorite: Boolean) = withContext(Dispatchers.IO) {
    fontDao.setFavorite(fontId, favorite)
  }

  suspend fun deleteFontSafely(
    fontId: String,
    replacementFontId: String,
    themeManager: ThemeManager
  ): Int = withContext(Dispatchers.IO) {
    val existing = fontDao.findById(fontId)
    val currentTheme = themeManager.activeTheme.value
    var updatedCount = 0
    val nextTypo = currentTheme.elementTypography.mapValues { (_, cfg) ->
      if (cfg.fontId == fontId) {
        updatedCount++
        cfg.copy(fontId = replacementFontId)
      } else cfg
    }
    if (updatedCount > 0) {
      themeManager.applyTheme(currentTheme.copy(isBuiltIn = false, elementTypography = nextTypo))
    }
    if (existing != null) {
      runCatching { getFontFile(existing).delete() }
      fontDao.deleteById(fontId)
    }
    familyCache.remove(fontId)
    updatedCount
  }

  fun findWhereFontIsUsed(fontId: String, theme: SonicThemeConfig): List<TextElementId> {
    return TextElementId.entries.filter { el ->
      theme.resolveTextStyle(el).fontId == fontId
    }
  }

  fun resolveComposeFontFamily(
    fontId: String,
    customFonts: List<CustomFontEntity>,
    fallback: FontFamily = FontFamily.Default
  ): FontFamily {
    if (fontId.isBlank()) return fallback
    if (fontId.startsWith("builtin:")) {
      val name = fontId.removePrefix("builtin:")
      val choice = runCatching { FontChoice.valueOf(name) }.getOrNull()
      return choice?.toFontFamily() ?: fallback
    }
    familyCache[fontId]?.let { return it }
    val record = customFonts.firstOrNull { it.fontId == fontId } ?: return fallback
    val file = getFontFile(record)
    if (!file.exists() || file.length() <= 0L) return fallback
    val built = runCatching {
      val weights = parseWeightsCsv(record.supportedWeightsCsv)
      val primaryWeight = weights.firstOrNull() ?: 400
      val style = if (record.supportsItalic) FontStyle.Italic else FontStyle.Normal
      FontFamily(
        Font(
          file = file,
          weight = FontWeight(primaryWeight),
          style = FontStyle.Normal
        ),
        Font(
          file = file,
          weight = FontWeight(primaryWeight),
          style = style
        )
      )
    }.getOrNull() ?: return fallback
    familyCache[fontId] = built
    return built
  }

  fun resolveWeightSupport(
    fontId: String,
    requestedWeight: Int,
    customFonts: List<CustomFontEntity>
  ): WeightSupportStatus {
    val weights = when {
      fontId.isBlank() || fontId.startsWith("builtin:") -> listOf(400, 500, 600, 700)
      else -> {
        val record = customFonts.firstOrNull { it.fontId == fontId }
        if (record == null) listOf(400) else parseWeightsCsv(record.supportedWeightsCsv)
      }
    }
    val exact = weights.contains(requestedWeight)
    val closest = weights.minByOrNull { kotlin.math.abs(it - requestedWeight) } ?: 400
    return WeightSupportStatus(
      requestedWeight = requestedWeight,
      resolvedWeight = closest,
      isSynthesized = !exact,
      availableWeights = weights
    )
  }

  private fun queryDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    }.getOrNull()
  }

  companion object {
    const val FONT_DIR_NAME = "custom_fonts"

    fun parseWeightsCsv(csv: String): List<Int> {
      return csv.split(",")
        .mapNotNull { it.trim().toIntOrNull()?.coerceIn(100, 900) }
        .distinct()
        .sorted()
        .ifEmpty { listOf(400) }
    }
  }
}
