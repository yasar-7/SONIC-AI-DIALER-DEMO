package com.example.sonicdialer.theme

import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

data class ParsedFontMetadata(
  val formatType: String, // "TTF" or "OTF"
  val familyName: String,
  val subfamilyName: String,
  val fullName: String,
  val supportedWeights: List<Int>,
  val supportsItalic: Boolean,
  val sha256: String,
  val fileSizeBytes: Long
)

/**
 * Zero-dependency OpenType / TrueType binary sfnt inspector.
 * Safely validates sfnt magic bytes, bounds-checks table directory, and extracts
 * 'name' and 'OS/2' / 'head' metadata without trusting arbitrary extensions.
 */
object OpenTypeFontParser {
  const val MAX_FONT_FILE_BYTES: Long = 16L * 1024L * 1024L
  private const val MIN_SFNT_BYTES = 32

  fun parseFile(file: File, fallbackName: String = file.nameWithoutExtension): Result<ParsedFontMetadata> {
    if (!file.exists() || !file.isFile) {
      return Result.failure(IllegalArgumentException("Font file does not exist."))
    }
    if (file.length() <= 0L) {
      return Result.failure(IllegalArgumentException("Font file is empty."))
    }
    if (file.length() > MAX_FONT_FILE_BYTES) {
      return Result.failure(IllegalArgumentException("Font exceeds 16 MB safety limit for 4 GB RAM devices."))
    }
    return runCatching {
      val bytes = file.readBytes()
      parseBytes(bytes, fallbackName).getOrThrow()
    }
  }

  fun parseBytes(bytes: ByteArray, fallbackName: String = "Custom Font"): Result<ParsedFontMetadata> {
    if (bytes.size < MIN_SFNT_BYTES) {
      return Result.failure(IllegalArgumentException("File is too small to be a valid OpenType/TrueType font."))
    }
    if (bytes.size.toLong() > MAX_FONT_FILE_BYTES) {
      return Result.failure(IllegalArgumentException("Font exceeds 16 MB safety limit."))
    }

    val sfntTag = readUInt32BE(bytes, 0)
    val formatType = when (sfntTag) {
      0x00010000L, 0x74727565L /* 'true' */, 0x74797031L /* 'typ1' */ -> "TTF"
      0x4F54544FL /* 'OTTO' */ -> "OTF"
      0x774F4646L /* 'wOFF' */, 0x774F4632L /* 'wOF2' */ -> {
        return Result.failure(IllegalArgumentException("WOFF/WOFF2 web fonts are not supported by Android Compose; please import an uncompressed .ttf or .otf file."))
      }
      0x74746366L /* 'ttcf' */ -> {
        return Result.failure(IllegalArgumentException("Font collections (.ttc) are not supported; please extract individual .ttf or .otf files."))
      }
      else -> {
        return Result.failure(IllegalArgumentException("Unsupported or corrupted font header (not a valid TTF/OTF sfnt binary)."))
      }
    }

    val numTables = readUInt16BE(bytes, 4)
    if (numTables <= 0 || numTables > 128) {
      return Result.failure(IllegalArgumentException("Invalid sfnt table directory count ($numTables)."))
    }
    val dirEnd = 12 + numTables * 16
    if (dirEnd > bytes.size) {
      return Result.failure(IllegalArgumentException("Truncated sfnt table directory."))
    }

    val tables = LinkedHashMap<String, Pair<Int, Int>>()
    for (i in 0 until numTables) {
      val entryOffset = 12 + i * 16
      val tag = String(bytes, entryOffset, 4, StandardCharsets.US_ASCII)
      val offsetLong = readUInt32BE(bytes, entryOffset + 8)
      val lengthLong = readUInt32BE(bytes, entryOffset + 12)
      if (offsetLong < 12L || lengthLong <= 0L || offsetLong + lengthLong > bytes.size.toLong()) {
        return Result.failure(IllegalArgumentException("Corrupted '$tag' table bounds in font file."))
      }
      tables[tag] = offsetLong.toInt() to lengthLong.toInt()
    }

    // Require fundamental sfnt tables ('head', 'maxp', and either 'glyf'/'loca' or 'CFF '/'CFF2')
    if (!tables.containsKey("head") || !tables.containsKey("name")) {
      return Result.failure(IllegalArgumentException("Font file is missing required OpenType 'head' or 'name' table."))
    }
    val hasOutlines = tables.containsKey("glyf") || tables.containsKey("CFF ") || tables.containsKey("CFF2")
    if (!hasOutlines) {
      return Result.failure(IllegalArgumentException("Font contains no TrueType ('glyf') or OpenType CFF outlines."))
    }

    val nameMap = tables["name"]?.let { (off, len) -> parseNameTable(bytes, off, len) }.orEmpty()
    val family = nameMap[16]?.takeIf { it.isNotBlank() }
      ?: nameMap[1]?.takeIf { it.isNotBlank() }
      ?: sanitizeFallbackName(fallbackName)
    val subfamily = nameMap[17]?.takeIf { it.isNotBlank() }
      ?: nameMap[2]?.takeIf { it.isNotBlank() }
      ?: "Regular"
    val fullName = nameMap[4]?.takeIf { it.isNotBlank() } ?: "$family $subfamily".trim()

    var weight = 400
    var isItalic = subfamily.contains("italic", ignoreCase = true) || subfamily.contains("oblique", ignoreCase = true)

    tables["OS/2"]?.let { (off, len) ->
      if (len >= 64) {
        val usWeight = readUInt16BE(bytes, off + 4)
        if (usWeight in 100..950) {
          weight = ((usWeight + 50) / 100) * 100
          weight = weight.coerceIn(100, 900)
        }
        val fsSelection = readUInt16BE(bytes, off + 62)
        if ((fsSelection and 0x0001) != 0) isItalic = true
        if ((fsSelection and 0x0020) != 0 && weight < 600) weight = 700
      }
    }

    tables["head"]?.let { (off, len) ->
      if (len >= 46) {
        val macStyle = readUInt16BE(bytes, off + 44)
        if ((macStyle and 0x01) != 0 && weight == 400) weight = 700
        if ((macStyle and 0x02) != 0) isItalic = true
      }
    }

    val weights = linkedSetOf(weight)
    if (subfamily.contains("Variable", ignoreCase = true) || tables.containsKey("fvar")) {
      weights.addAll(listOf(300, 400, 500, 600, 700, 800))
    }

    return Result.success(
      ParsedFontMetadata(
        formatType = formatType,
        familyName = family.take(64),
        subfamilyName = subfamily.take(40),
        fullName = fullName.take(80),
        supportedWeights = weights.sorted(),
        supportsItalic = isItalic,
        sha256 = sha256Hex(bytes),
        fileSizeBytes = bytes.size.toLong()
      )
    )
  }

  fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun parseNameTable(bytes: ByteArray, offset: Int, length: Int): Map<Int, String> {
    if (length < 6) return emptyMap()
    val count = readUInt16BE(bytes, offset + 2)
    val stringOffset = readUInt16BE(bytes, offset + 4)
    val storageStart = offset + stringOffset
    if (storageStart >= offset + length) return emptyMap()

    val result = LinkedHashMap<Int, String>()
    for (i in 0 until count) {
      val recOff = offset + 6 + i * 12
      if (recOff + 12 > offset + length) break
      val platformId = readUInt16BE(bytes, recOff)
      val nameId = readUInt16BE(bytes, recOff + 6)
      val strLen = readUInt16BE(bytes, recOff + 8)
      val strRel = readUInt16BE(bytes, recOff + 10)
      val absStart = storageStart + strRel
      if (strLen <= 0 || absStart + strLen > offset + length || absStart + strLen > bytes.size) continue

      val decoded = when (platformId) {
        3, 0 -> String(bytes, absStart, strLen, StandardCharsets.UTF_16BE)
        1 -> String(bytes, absStart, strLen, StandardCharsets.ISO_8859_1)
        else -> null
      }?.replace("\u0000", "")?.trim()

      if (!decoded.isNullOrBlank()) {
        // Prefer Windows Unicode (platform 3) over MacRoman (platform 1)
        if (!result.containsKey(nameId) || platformId == 3) {
          result[nameId] = decoded
        }
      }
    }
    return result
  }

  private fun sanitizeFallbackName(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9 _-]"), " ").replace(Regex("\\s+"), " ").trim()
    return cleaned.take(40).ifBlank { "Custom Font" }
  }

  private fun readUInt16BE(b: ByteArray, off: Int): Int {
    return ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)
  }

  private fun readUInt32BE(b: ByteArray, off: Int): Long {
    return ((b[off].toLong() and 0xFFL) shl 24) or
      ((b[off + 1].toLong() and 0xFFL) shl 16) or
      ((b[off + 2].toLong() and 0xFFL) shl 8) or
      (b[off + 3].toLong() and 0xFFL)
  }
}
