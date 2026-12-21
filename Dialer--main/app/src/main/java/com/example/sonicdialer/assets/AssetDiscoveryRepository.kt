package com.example.sonicdialer.assets

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.sonicdialer.data.local.ImportedAssetDao
import com.example.sonicdialer.data.local.ImportedAssetEntity
import com.example.sonicdialer.theme.OpenTypeFontParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

enum class AssetCategory(val label: String) {
  PHOTOS("Photos / Images"),
  FONTS("Fonts"),
  BACKGROUNDS("Backgrounds"),
  ANIMATIONS("Animations"),
  THEMES("Themes"),
  COMPONENTS("Components"),
  PRESETS("Presets")
}

data class GitHubRepoEntry(
  val name: String,
  val path: String,
  val type: String, // "file" or "dir"
  val sizeBytes: Long,
  val downloadUrl: String,
  val htmlUrl: String
) {
  val isDirectory: Boolean get() = type == "dir"
}

data class GitHubBrowseResult(
  val owner: String,
  val repo: String,
  val path: String,
  val branch: String,
  val entries: List<GitHubRepoEntry>,
  val statusMessage: String
)

data class AssetImportResult(
  val imported: List<ImportedAssetEntity>,
  val skippedReasons: List<String>,
  val message: String
)

class AssetDiscoveryRepository(
  private val context: Context,
  private val dao: ImportedAssetDao
) {
  private val assetsRoot: File
    get() = File(context.filesDir, "imported_assets").apply { if (!exists()) mkdirs() }

  fun observeAllAssets(): Flow<List<ImportedAssetEntity>> = dao.observeAll()

  suspend fun getAllAssetsSync(): List<ImportedAssetEntity> = withContext(Dispatchers.IO) {
    dao.getAllSync()
  }

  suspend fun renameAsset(assetId: String, newName: String) = withContext(Dispatchers.IO) {
    val clean = newName.trim().take(60)
    if (clean.isNotBlank()) dao.rename(assetId, clean)
  }

  suspend fun moveToFolder(assetId: String, folderName: String) = withContext(Dispatchers.IO) {
    val clean = folderName.trim().take(32).ifBlank { "General" }
    dao.moveToFolder(assetId, clean)
  }

  suspend fun setFavorite(assetId: String, favorite: Boolean) = withContext(Dispatchers.IO) {
    dao.setFavorite(assetId, favorite)
  }

  suspend fun markUsed(assetId: String) = withContext(Dispatchers.IO) {
    dao.markUsed(assetId, System.currentTimeMillis())
  }

  suspend fun deleteAsset(assetId: String) = withContext(Dispatchers.IO) {
    val existing = dao.findById(assetId)
    if (existing != null) {
      runCatching {
        val f = File(existing.localFilePath)
        if (f.exists() && isInsideAssetsRoot(f)) {
          f.delete()
        }
      }
      dao.deleteById(assetId)
    }
  }

  suspend fun totalStorageBytes(): Long = withContext(Dispatchers.IO) {
    dao.getAllSync().sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
  }

  /**
   * Browses a real public GitHub repository via GitHub's REST contents API.
   * No fake results: network/404/rate-limit errors are surfaced honestly.
   */
  suspend fun browseGitHubRepo(
    ownerOrUrl: String,
    repoName: String = "",
    path: String = "",
    branch: String = "main"
  ): Result<GitHubBrowseResult> = withContext(Dispatchers.IO) {
    val parsed = parseGitHubTarget(ownerOrUrl, repoName, path, branch)
      ?: return@withContext Result.failure(
        IllegalArgumentException("Enter a valid public GitHub repository (owner/repo or https://github.com/owner/repo).")
      )
    val apiPath = parsed.path.trim('/')
    val encodedPath = if (apiPath.isEmpty()) "" else "/${apiPath.split('/').joinToString("/") { Uri.encode(it) }}"
    val refQuery = if (parsed.branch.isNotBlank()) "?ref=${Uri.encode(parsed.branch)}" else ""
    val apiUrl = "https://api.github.com/repos/${Uri.encode(parsed.owner)}/${Uri.encode(parsed.repo)}/contents$encodedPath$refQuery"

    var conn: HttpURLConnection? = null
    try {
      conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 15_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "SonicAIDialer/1.2")
      }
      val code = conn.responseCode
      if (code !in 200..299) {
        val hint = when (code) {
          404 -> "Repository or path not found (or private)."
          403 -> "GitHub API rate limit reached or access denied."
          else -> "HTTP $code from GitHub API."
        }
        return@withContext Result.failure(IllegalStateException(hint))
      }
      val body = conn.inputStream.bufferedReader().use { readCappedString(it.readText(), MAX_API_BYTES) }
      val entries = parseGitHubContentsJson(body)
      Result.success(
        GitHubBrowseResult(
          owner = parsed.owner,
          repo = parsed.repo,
          path = apiPath,
          branch = parsed.branch,
          entries = entries,
          statusMessage = if (entries.isEmpty()) "Folder is empty." else "Found ${entries.size} item(s) on GitHub."
        )
      )
    } catch (e: Exception) {
      Result.failure(IllegalStateException("Could not reach GitHub: ${e.message ?: "offline"}"))
    } finally {
      conn?.disconnect()
    }
  }

  /**
   * Imports a single file from any user-provided HTTPS URL (normalizing GitHub blob URLs to raw).
   */
  suspend fun importFromHttpsUrl(
    rawUrl: String,
    preferredCategory: AssetCategory? = null,
    preferredName: String? = null,
    folderName: String = "Online",
    sourceType: String = "HTTPS_URL",
    creator: String = ""
  ): Result<ImportedAssetEntity> = withContext(Dispatchers.IO) {
    val normalized = normalizeToRawHttpsUrl(rawUrl)
    if (!normalized.startsWith("https://", ignoreCase = true)) {
      return@withContext Result.failure(IllegalArgumentException("Only HTTPS URLs are allowed."))
    }
    val fileName = preferredName?.takeIf { it.isNotBlank() }
      ?: normalized.substringBefore('?').substringAfterLast('/').ifBlank { "asset_${System.currentTimeMillis()}" }
    val ext = extractExtension(fileName)
    if (ext in BLOCKED_EXTENSIONS) {
      return@withContext Result.failure(IllegalArgumentException("Blocked unsafe file type: .$ext"))
    }

    var conn: HttpURLConnection? = null
    try {
      conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "SonicAIDialer/1.2")
      }
      val code = conn.responseCode
      if (code !in 200..299) {
        return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)."))
      }
      val contentLen = conn.contentLengthLong
      if (contentLen > MAX_SINGLE_ASSET_BYTES) {
        return@withContext Result.failure(IllegalArgumentException("Asset exceeds 12 MB safe limit."))
      }
      val bytes = readBoundedBytes(conn.inputStream, MAX_SINGLE_ASSET_BYTES)
      val entity = validateAndStoreBytes(
        bytes = bytes,
        originalFileName = fileName,
        sourceType = sourceType,
        sourceUrl = normalized,
        preferredCategory = preferredCategory,
        creator = creator,
        folderName = folderName,
        licenseInfo = "External HTTPS"
      ).getOrElse { return@withContext Result.failure(it) }
      Result.success(entity)
    } catch (e: Exception) {
      Result.failure(IllegalStateException("Download failed: ${e.message ?: "network error"}"))
    } finally {
      conn?.disconnect()
    }
  }

  /**
   * Imports a single file picked via Android Photo Picker or Storage Access Framework (zero broad storage perms).
   */
  suspend fun importFromUri(
    uri: Uri,
    preferredCategory: AssetCategory? = null,
    folderName: String = "Local"
  ): Result<ImportedAssetEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val displayName = resolveDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
      val ext = extractExtension(displayName)
      if (ext == "zip") {
        val zipRes = importZipPackFromUri(uri, folderName).getOrThrow()
        return@runCatching zipRes.imported.firstOrNull()
          ?: throw IllegalStateException(zipRes.message)
      }
      val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Unable to open selected file.")
      val bytes = input.use { readBoundedBytes(it, MAX_SINGLE_ASSET_BYTES) }
      validateAndStoreBytes(
        bytes = bytes,
        originalFileName = displayName,
        sourceType = "LOCAL_SAF",
        sourceUrl = "",
        preferredCategory = preferredCategory,
        creator = "Device Storage",
        folderName = folderName,
        licenseInfo = "User Local File"
      ).getOrThrow()
    }
  }

  /**
   * Safely imports a ZIP asset pack (blocks zip-slip, executable files, and decompression bombs).
   */
  suspend fun importZipPackFromUri(
    uri: Uri,
    folderName: String = "ZIP Packs"
  ): Result<AssetImportResult> = withContext(Dispatchers.IO) {
    runCatching {
      val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Unable to open ZIP archive.")
      input.use { stream ->
        importZipStream(stream, folderName, sourceType = "LOCAL_ZIP", sourceUrl = "")
      }
    }
  }

  internal suspend fun importZipStream(
    stream: InputStream,
    folderName: String,
    sourceType: String,
    sourceUrl: String
  ): AssetImportResult {
    val imported = ArrayList<ImportedAssetEntity>()
    val skipped = ArrayList<String>()
    var entryCount = 0
    var totalUncompressed = 0L

    ZipInputStream(stream).use { zis ->
      while (true) {
        val entry = zis.nextEntry ?: break
        try {
          if (entry.isDirectory) continue
          entryCount++
          if (entryCount > MAX_ZIP_ENTRIES) {
            skipped.add("Reached max $MAX_ZIP_ENTRIES files per ZIP pack.")
            break
          }
          val rawName = entry.name
          if (!isSafeArchiveEntryName(rawName)) {
            skipped.add("Blocked unsafe path: $rawName")
            continue
          }
          val baseName = rawName.substringAfterLast('/')
          if (baseName.isBlank() || baseName.startsWith(".")) continue
          val ext = extractExtension(baseName)
          if (ext in BLOCKED_EXTENSIONS) {
            skipped.add("Blocked executable: $baseName")
            continue
          }
          val remainingBudget = (MAX_ZIP_TOTAL_BYTES - totalUncompressed).coerceAtMost(MAX_SINGLE_ASSET_BYTES.toLong())
          if (remainingBudget <= 0L) {
            skipped.add("Archive exceeded 24 MB uncompressed limit.")
            break
          }
          val bytes = runCatching { readBoundedBytes(zis, remainingBudget.toInt(), closeStream = false) }
            .getOrElse {
              skipped.add("Skipped $baseName (${it.message})")
              continue
            }
          totalUncompressed += bytes.size
          val stored = validateAndStoreBytes(
            bytes = bytes,
            originalFileName = baseName,
            sourceType = sourceType,
            sourceUrl = sourceUrl,
            preferredCategory = null,
            creator = "ZIP Pack",
            folderName = folderName,
            licenseInfo = "Imported Pack"
          )
          stored.onSuccess { imported.add(it) }
            .onFailure { skipped.add("Skipped $baseName: ${it.message}") }
        } finally {
          zis.closeEntry()
        }
      }
    }

    val msg = when {
      imported.isEmpty() && skipped.isEmpty() -> "ZIP archive contained no supported assets."
      imported.isEmpty() -> "No compatible assets imported (${skipped.size} skipped)."
      skipped.isEmpty() -> "Imported ${imported.size} asset(s) from ZIP pack."
      else -> "Imported ${imported.size} asset(s); skipped ${skipped.size}."
    }
    return AssetImportResult(imported = imported, skippedReasons = skipped, message = msg)
  }

  internal suspend fun validateAndStoreBytes(
    bytes: ByteArray,
    originalFileName: String,
    sourceType: String,
    sourceUrl: String,
    preferredCategory: AssetCategory?,
    creator: String,
    folderName: String,
    licenseInfo: String
  ): Result<ImportedAssetEntity> {
    if (bytes.isEmpty()) {
      return Result.failure(IllegalArgumentException("File is empty."))
    }
    val safeName = sanitizeDisplayName(originalFileName)
    val ext = extractExtension(safeName)
    if (ext in BLOCKED_EXTENSIONS) {
      return Result.failure(IllegalArgumentException("Blocked unsafe file extension: .$ext"))
    }
    if (bytes.size > MAX_SINGLE_ASSET_BYTES) {
      return Result.failure(IllegalArgumentException("File exceeds 12 MB limit."))
    }

    val validation = validateFileBytes(bytes, ext)
    if (!validation.valid) {
      return Result.failure(IllegalArgumentException(validation.reason))
    }

    val category = preferredCategory ?: validation.inferredCategory
    val sha256 = sha256Hex(bytes)
    val existing = dao.findBySha256(sha256)
    if (existing != null && File(existing.localFilePath).exists()) {
      dao.markUsed(existing.assetId)
      return Result.success(existing)
    }

    val assetId = "asset_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val finalExt = ext.ifBlank { validation.defaultExt }
    val targetFile = File(assetsRoot, "$assetId.$finalExt")
    FileOutputStream(targetFile).use { it.write(bytes) }

    val entity = ImportedAssetEntity(
      assetId = assetId,
      name = safeName.substringBeforeLast('.').ifBlank { safeName }.take(60),
      category = category.name,
      mimeOrExt = finalExt.uppercase(),
      sourceType = sourceType,
      sourceUrl = sourceUrl.take(512),
      creator = creator.take(40),
      licenseInfo = licenseInfo.take(48),
      compatibilityStatus = validation.compatibilityStatus,
      fileSizeBytes = bytes.size.toLong(),
      sha256 = sha256,
      localFilePath = targetFile.absolutePath,
      folderName = folderName.trim().take(32).ifBlank { "General" },
      isFavorite = false,
      importedAtMillis = System.currentTimeMillis(),
      lastUsedAtMillis = 0L
    )
    dao.upsert(entity)
    return Result.success(entity)
  }

  private fun isInsideAssetsRoot(file: File): Boolean {
    return runCatching {
      file.canonicalPath.startsWith(assetsRoot.canonicalPath + File.separator)
    }.getOrDefault(false)
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
  }

  internal data class ParsedGitHubTarget(
    val owner: String,
    val repo: String,
    val branch: String,
    val path: String
  )

  internal data class FileValidationResult(
    val valid: Boolean,
    val reason: String = "",
    val inferredCategory: AssetCategory = AssetCategory.COMPONENTS,
    val defaultExt: String = "bin",
    val compatibilityStatus: String = "COMPATIBLE"
  )

  companion object {
    const val MAX_SINGLE_ASSET_BYTES = 12 * 1024 * 1024
    const val MAX_ZIP_TOTAL_BYTES = 24L * 1024L * 1024L
    const val MAX_ZIP_ENTRIES = 60
    private const val MAX_API_BYTES = 524_288

    val BLOCKED_EXTENSIONS = setOf(
      "dex", "jar", "so", "apk", "aab", "sh", "bash", "js", "mjs",
      "bat", "cmd", "exe", "dll", "elf", "msi", "class", "py", "php", "vbs", "ps1"
    )

    fun normalizeToRawHttpsUrl(rawUrl: String): String {
      val trimmed = rawUrl.trim()
      val blobMatch = Regex("^https://github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$", RegexOption.IGNORE_CASE)
        .matchEntire(trimmed)
      return if (blobMatch != null) {
        val (owner, repo, branch, path) = blobMatch.destructured
        "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
      } else {
        trimmed
      }
    }

    internal fun parseGitHubTarget(
      ownerOrUrl: String,
      repoName: String = "",
      path: String = "",
      branch: String = "main"
    ): ParsedGitHubTarget? {
      val cleanInput = ownerOrUrl.trim()
      if (cleanInput.isBlank()) return null

      // Full URL forms: https://github.com/owner/repo[/tree/branch/path]
      val urlMatch = Regex(
        "^https://github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)(?:/(?:tree|blob)/([^/]+)(?:/(.*))?)?/?$",
        RegexOption.IGNORE_CASE
      ).matchEntire(cleanInput)
      if (urlMatch != null) {
        val (o, r, b, p) = urlMatch.destructured
        return ParsedGitHubTarget(
          owner = o,
          repo = r.removeSuffix(".git"),
          branch = b.ifBlank { branch.ifBlank { "main" } },
          path = p.ifBlank { path }.trim('/')
        )
      }

      // Short form: "owner/repo"
      if (cleanInput.contains("/") && repoName.isBlank()) {
        val parts = cleanInput.split("/").filter { it.isNotBlank() }
        if (parts.size >= 2) {
          return ParsedGitHubTarget(
            owner = parts[0],
            repo = parts[1].removeSuffix(".git"),
            branch = branch.ifBlank { "main" },
            path = parts.drop(2).joinToString("/").ifBlank { path.trim('/') }
          )
        }
      }

      // Separate owner + repo inputs
      if (repoName.isNotBlank() && cleanInput.matches(Regex("^[A-Za-z0-9_.-]+$"))) {
        return ParsedGitHubTarget(
          owner = cleanInput,
          repo = repoName.trim().removeSuffix(".git"),
          branch = branch.ifBlank { "main" },
          path = path.trim('/')
        )
      }
      return null
    }

    fun parseGitHubContentsJson(jsonStr: String): List<GitHubRepoEntry> {
      if (jsonStr.isBlank()) return emptyList()
      val trimmed = jsonStr.trim()
      if (trimmed.startsWith("<")) return emptyList()
      val array = when {
        trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.getOrNull() ?: return emptyList()
        trimmed.startsWith("{") -> {
          val single = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
          JSONArray().put(single)
        }
        else -> return emptyList()
      }
      return buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val name = obj.optString("name", "").trim()
          val type = obj.optString("type", "")
          if (name.isBlank() || (type != "file" && type != "dir")) continue
          val ext = extractExtension(name)
          if (type == "file" && ext in BLOCKED_EXTENSIONS) continue
          add(
            GitHubRepoEntry(
              name = name,
              path = obj.optString("path", name),
              type = type,
              sizeBytes = obj.optLong("size", 0L),
              downloadUrl = obj.optString("download_url", ""),
              htmlUrl = obj.optString("html_url", "")
            )
          )
        }
      }.sortedWith(compareBy<GitHubRepoEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    fun isSafeArchiveEntryName(rawName: String): Boolean {
      if (rawName.isBlank()) return false
      if (rawName.startsWith("/") || rawName.startsWith("\\")) return false
      if (rawName.contains("..") || rawName.contains(":")) return false
      return true
    }

    internal fun validateFileBytes(bytes: ByteArray, ext: String): FileValidationResult {
      if (bytes.size < 4) {
        return FileValidationResult(false, "File too small or corrupted.")
      }
      // Reject HTML error pages mistakenly saved as assets
      val headText = String(bytes, 0, bytes.size.coerceAtMost(64), Charsets.UTF_8).trimStart().lowercase()
      if (headText.startsWith("<!doctype html") || headText.startsWith("<html")) {
        return FileValidationResult(false, "Received an HTML web page instead of a raw asset file.")
      }

      // Images
      if (isPng(bytes)) {
        return FileValidationResult(true, inferredCategory = AssetCategory.BACKGROUNDS, defaultExt = "png")
      }
      if (isJpeg(bytes)) {
        return FileValidationResult(true, inferredCategory = AssetCategory.PHOTOS, defaultExt = "jpg")
      }
      if (isWebp(bytes)) {
        return FileValidationResult(true, inferredCategory = AssetCategory.BACKGROUNDS, defaultExt = "webp")
      }
      if (isGif(bytes)) {
        return FileValidationResult(true, inferredCategory = AssetCategory.ANIMATIONS, defaultExt = "gif")
      }

      // OpenType / TrueType Fonts
      if (ext == "ttf" || ext == "otf" || isSfntHeader(bytes)) {
        val parsed = OpenTypeFontParser.parseBytes(bytes = bytes, fallbackName = "font").getOrNull()
        return if (parsed != null) {
          FileValidationResult(true, inferredCategory = AssetCategory.FONTS, defaultExt = if (ext == "otf") "otf" else "ttf")
        } else if (isSfntHeader(bytes)) {
          FileValidationResult(true, inferredCategory = AssetCategory.FONTS, defaultExt = if (ext == "otf") "otf" else "ttf", compatibilityStatus = "PARTIAL")
        } else {
          FileValidationResult(false, "Invalid or corrupted TTF/OTF font header.")
        }
      }

      // JSON themes / animations / presets / components
      if (ext == "json" || ext == "lottie" || headText.startsWith("{") || headText.startsWith("[")) {
        val text = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull()
          ?: return FileValidationResult(false, "Invalid UTF-8 JSON file.")
        val lower = text.lowercase()
        val forbidden = listOf("\"bytecode\"", "\"dex\"", "\"eval(", "<script")
        if (forbidden.any { lower.contains(it) }) {
          return FileValidationResult(false, "Blocked unsupported script/executable JSON payload.")
        }
        val obj = runCatching { JSONObject(text.trim()) }.getOrNull()
        val arr = if (obj == null) runCatching { JSONArray(text.trim()) }.getOrNull() else null
        if (obj == null && arr == null) {
          return FileValidationResult(false, "Malformed JSON content.")
        }
        val category = when {
          obj != null && (obj.has("layers") || obj.has("keyframes") || obj.has("fr")) -> AssetCategory.ANIMATIONS
          obj != null && (obj.has("primaryColor") || obj.has("backgroundColor") || obj.has("themes")) -> AssetCategory.THEMES
          obj != null && obj.has("callExperience") -> AssetCategory.PRESETS
          else -> AssetCategory.COMPONENTS
        }
        return FileValidationResult(true, inferredCategory = category, defaultExt = if (ext == "lottie") "lottie" else "json")
      }

      return FileValidationResult(false, "Unsupported file format (use PNG/JPG/WebP/GIF, TTF/OTF, JSON/Lottie, or ZIP).")
    }

    private fun isPng(b: ByteArray): Boolean =
      b.size >= 8 && b[0] == 0x89.toByte() && b[1] == 0x50.toByte() && b[2] == 0x4E.toByte() && b[3] == 0x47.toByte()

    private fun isJpeg(b: ByteArray): Boolean =
      b.size >= 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte()

    private fun isWebp(b: ByteArray): Boolean =
      b.size >= 12 && b[0] == 'R'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte() &&
        b[3] == 'F'.code.toByte() && b[8] == 'W'.code.toByte() && b[9] == 'E'.code.toByte() &&
        b[10] == 'B'.code.toByte() && b[11] == 'P'.code.toByte()

    private fun isGif(b: ByteArray): Boolean =
      b.size >= 6 && b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte() &&
        b[3] == '8'.code.toByte() && (b[4] == '7'.code.toByte() || b[4] == '9'.code.toByte()) && b[5] == 'a'.code.toByte()

    private fun isSfntHeader(b: ByteArray): Boolean {
      if (b.size < 4) return false
      val isTtf = b[0] == 0x00.toByte() && b[1] == 0x01.toByte() && b[2] == 0x00.toByte() && b[3] == 0x00.toByte()
      val isOtf = b[0] == 'O'.code.toByte() && b[1] == 'T'.code.toByte() && b[2] == 'T'.code.toByte() && b[3] == 'O'.code.toByte()
      val isTrue = b[0] == 't'.code.toByte() && b[1] == 'r'.code.toByte() && b[2] == 'u'.code.toByte() && b[3] == 'e'.code.toByte()
      return isTtf || isOtf || isTrue
    }

    private fun extractExtension(fileName: String): String =
      fileName.substringAfterLast('.', "").lowercase().trim()

    private fun sanitizeDisplayName(name: String): String =
      name.substringAfterLast('/').substringAfterLast('\\')
        .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        .trim()
        .ifBlank { "asset_${System.currentTimeMillis()}" }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int, closeStream: Boolean = true): ByteArray {
      val out = ByteArrayOutputStream()
      val buffer = ByteArray(8192)
      var total = 0
      try {
        while (true) {
          val read = stream.read(buffer)
          if (read <= 0) break
          total += read
          if (total > maxBytes) {
            throw IllegalArgumentException("File exceeds ${maxBytes / (1024 * 1024)} MB safety limit.")
          }
          out.write(buffer, 0, read)
        }
      } finally {
        if (closeStream) runCatching { stream.close() }
      }
      return out.toByteArray()
    }

    private fun readCappedString(input: String, maxChars: Int): String =
      if (input.length > maxChars) throw IllegalStateException("GitHub API response exceeds safe size limit.") else input

    fun sha256Hex(bytes: ByteArray): String {
      val md = MessageDigest.getInstance("SHA-256")
      return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }
  }
}
