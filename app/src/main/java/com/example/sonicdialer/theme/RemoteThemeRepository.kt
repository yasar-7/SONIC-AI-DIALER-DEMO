package com.example.sonicdialer.theme

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class RemoteThemeCatalogueItem(
  val id: String,
  val name: String,
  val version: Int,
  val author: String,
  val description: String,
  val config: SonicThemeConfig,
  val isCuratedBuiltIn: Boolean = false,
  val sourceTag: String = "Online"
)

data class RemoteThemeFetchResult(
  val items: List<RemoteThemeCatalogueItem>,
  val fromCache: Boolean,
  val message: String
)

/**
 * Converts external or third-party palette JSON schemas (Material You token JSON,
 * flat primary/accent/background JSON, or nested `colors` dictionaries) into a
 * validated, safe [SonicThemeConfig].
 */
object ExternalThemeJsonConverter {
  private const val MAX_JSON_BYTES = 131_072

  fun convertToSonicTheme(
    rawJson: String,
    preferredName: String? = null
  ): Result<SonicThemeConfig> {
    if (rawJson.isBlank()) {
      return Result.failure(IllegalArgumentException("JSON input is empty."))
    }
    if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
      return Result.failure(IllegalArgumentException("Theme JSON exceeds 128 KB safety limit."))
    }

    // Reject script/executable payload keys up front
    val lower = rawJson.lowercase()
    val unsafeTokens = listOf("\"script\"", "\"eval\"", "\"dex\"", "\"bytecode\"")
    if (unsafeTokens.any { lower.contains(it) }) {
      return Result.failure(IllegalArgumentException("Unsupported executable keys found in JSON."))
    }

    // 1. Native SONIC schema path (only when native SONIC keys are actually present)
    val rootProbe = runCatching { JSONObject(rawJson.trim()) }.getOrNull()
    val looksLikeNativeSonic = rootProbe != null && (
      rootProbe.has("primaryColor") ||
        rootProbe.has("backgroundColor") ||
        rootProbe.has("screenOverrides") ||
        rootProbe.has("callLayouts")
      )
    if (looksLikeNativeSonic) {
      val native = ThemeJsonSerializer.fromJson(rawJson)
      if (native.isSuccess) {
        val parsed = native.getOrThrow()
        val renamed = preferredName?.trim()?.take(40)?.takeIf { it.isNotBlank() } ?: parsed.name
        return Result.success(
          SonicThemeConfig.sanitize(
            parsed.copy(
              name = renamed,
              isBuiltIn = false,
              sourceLabel = parsed.sourceLabel.ifBlank { "Converted JSON" }
            )
          )
        )
      }
    }

    // 2. External generic/Material palette schema path
    return runCatching {
      val root = JSONObject(rawJson.trim())
      val palette = root.optJSONObject("colors")
        ?: root.optJSONObject("palette")
        ?: root.optJSONObject("tokens")
        ?: root

      fun pickHex(keys: List<String>, fallback: Long): Long {
        for (k in keys) {
          val v = palette.optString(k, "").ifBlank { root.optString(k, "") }
          if (v.isNotBlank()) {
            val parsed = ThemeJsonSerializer.parseHexColor(v, Long.MIN_VALUE)
            if (parsed != Long.MIN_VALUE) return parsed
          }
        }
        return fallback
      }

      val bg = pickHex(
        listOf("background", "bg", "backgroundColor", "surfaceContainerLowest"),
        0xFF050811L
      )
      val surface = pickHex(
        listOf("surface", "card", "surfaceColor", "surfaceContainer"),
        0xFF101928L
      )
      val primary = pickHex(
        listOf("primary", "primaryColor", "brand"),
        0xFF32D74BL
      )
      val secondary = pickHex(
        listOf("secondary", "secondaryColor"),
        0xFF64D2FFL
      )
      val accent = pickHex(
        listOf("accent", "accentColor", "tertiary"),
        secondary
      )
      val textPrimary = pickHex(
        listOf("textPrimary", "onBackground", "onSurface", "text", "foreground"),
        if (isColorDark(bg)) 0xFFF7FAFFL else 0xFF0E1726L
      )
      val textSecondary = pickHex(
        listOf("textSecondary", "onSurfaceVariant", "mutedText"),
        if (isColorDark(bg)) 0xFFA6B6CCL else 0xFF53637AL
      )
      val callBtn = pickHex(
        listOf("callColor", "callButtonColor", "acceptColor", "success"),
        primary
      )
      val declineBtn = pickHex(
        listOf("declineColor", "declineButtonColor", "error", "danger"),
        0xFFFF453AL
      )
      val rawName = preferredName?.trim()?.takeIf { it.isNotBlank() }
        ?: root.optString("name", "").trim()
          .ifBlank { root.optString("title", "").trim() }
          .ifBlank { "Converted Palette" }
      val slug = rawName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "converted_theme" }
      val dark = root.optBoolean("isDark", isColorDark(bg))
      val radius = root.optInt("cornerRadiusDp", root.optInt("borderRadius", 24)).coerceIn(8, 34)
      val glass = root.optBoolean("glassEnabled", true)

      SonicThemeConfig.sanitize(
        SonicThemePresets.LIQUID_GLASS.copy(
          id = "ext_${slug}_${System.currentTimeMillis() % 10000}",
          name = rawName.take(40),
          isBuiltIn = false,
          isDark = dark,
          primaryColorArgb = primary,
          secondaryColorArgb = secondary,
          accentColorArgb = accent,
          backgroundColorArgb = bg,
          surfaceColorArgb = surface,
          elevatedSurfaceColorArgb = surface,
          textPrimaryArgb = textPrimary,
          textSecondaryArgb = textSecondary,
          callButtonColorArgb = callBtn,
          declineButtonColorArgb = declineBtn,
          dialpadButtonColorArgb = surface,
          dialpadTextColorArgb = textPrimary,
          dynamicIslandBgArgb = bg,
          dynamicIslandAccentArgb = accent,
          cornerRadiusDp = radius,
          glassEnabled = glass,
          gradientEnabled = root.optBoolean("gradientEnabled", false),
          gradientStartArgb = surface,
          gradientEndArgb = bg,
          version = root.optInt("version", 1).coerceAtLeast(1),
          sourceLabel = "Converted External"
        )
      )
    }
  }

  private fun isColorDark(argb: Long): Boolean {
    val r = ((argb shr 16) and 0xFF) / 255.0
    val g = ((argb shr 8) and 0xFF) / 255.0
    val b = (argb and 0xFF) / 255.0
    val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
    return luminance < 0.45
  }
}

class RemoteThemeRepository(private val context: Context) {

  private val cacheFile: File
    get() = File(context.filesDir, "remote_themes_cache.json")

  fun loadCachedCatalogue(): List<RemoteThemeCatalogueItem> {
    if (!cacheFile.exists()) return emptyList()
    return runCatching {
      parseManifestJson(cacheFile.readText())
    }.getOrDefault(emptyList())
  }

  suspend fun fetchCatalogue(manifestUrl: String): RemoteThemeFetchResult = withContext(Dispatchers.IO) {
    val normalizedUrl = normalizeCatalogueUrl(manifestUrl)
    if (!normalizedUrl.startsWith("https://", ignoreCase = true)) {
      val cached = loadCachedCatalogue()
      return@withContext RemoteThemeFetchResult(
        items = cached,
        fromCache = true,
        message = if (normalizedUrl.isEmpty()) {
          if (cached.isEmpty()) "Showing built-in Curated Showcase. Enter an HTTPS theme catalogue URL to fetch online themes."
          else "Loaded ${cached.size} cached online theme(s)."
        } else {
          "Blocked non-HTTPS URL. Remote theme catalogues must use https://."
        }
      )
    }

    var connection: HttpURLConnection? = null
    try {
      connection = (URL(normalizedUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 15_000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "SonicAIDialer/1.1")
      }
      val code = connection.responseCode
      if (code !in 200..299) {
        val cached = loadCachedCatalogue()
        return@withContext RemoteThemeFetchResult(
          items = cached,
          fromCache = true,
          message = "Catalogue unavailable (HTTP $code). Showing ${cached.size} cached theme(s)."
        )
      }
      val body = connection.inputStream.bufferedReader().use { reader ->
        val sb = StringBuilder()
        val buf = CharArray(4096)
        var total = 0
        while (true) {
          val read = reader.read(buf)
          if (read <= 0) break
          total += read
          if (total > MAX_MANIFEST_BYTES) {
            throw IllegalStateException("Catalogue exceeds 128 KB limit.")
          }
          sb.append(buf, 0, read)
        }
        sb.toString()
      }
      val trimmed = body.trimStart()
      if (trimmed.startsWith("<")) {
        val cached = loadCachedCatalogue()
        return@withContext RemoteThemeFetchResult(
          items = cached,
          fromCache = true,
          message = "Catalogue URL returned HTML instead of raw JSON (check raw GitHub URL or repo availability)."
        )
      }
      val parsed = parseManifestJson(body)
      if (parsed.isEmpty()) {
        val cached = loadCachedCatalogue()
        return@withContext RemoteThemeFetchResult(
          items = cached,
          fromCache = true,
          message = "Remote JSON contained 0 valid themes."
        )
      }
      cacheFile.writeText(body)
      RemoteThemeFetchResult(
        items = parsed,
        fromCache = false,
        message = "Fetched ${parsed.size} theme(s) from online catalogue."
      )
    } catch (e: Exception) {
      val cached = loadCachedCatalogue()
      RemoteThemeFetchResult(
        items = cached,
        fromCache = true,
        message = "Offline or network error (${e.message ?: "unavailable"}). Using ${cached.size} cached theme(s)."
      )
    } finally {
      connection?.disconnect()
    }
  }

  companion object {
    private const val MAX_MANIFEST_BYTES = 131_072

    fun normalizeCatalogueUrl(rawUrl: String): String {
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

    val CURATED_SHOWCASE_THEMES: List<RemoteThemeCatalogueItem> = listOf(
      RemoteThemeCatalogueItem(
        id = "showcase_arctic_liquid",
        name = "Arctic Liquid Glass",
        version = 1,
        author = "SONIC Design Team",
        description = "Frosted ice cyan glass cards on deep obsidian AMOLED canvas.",
        config = SonicThemePresets.LIQUID_GLASS.copy(
          id = "showcase_arctic_liquid",
          name = "Arctic Liquid Glass",
          isBuiltIn = false,
          primaryColorArgb = 0xFF38BDF8L,
          secondaryColorArgb = 0xFF818CF8L,
          accentColorArgb = 0xFF38BDF8L,
          gradientStartArgb = 0xFF0A243AL,
          gradientEndArgb = 0xFF02040AL,
          sourceLabel = "Curated Showcase"
        ),
        isCuratedBuiltIn = true,
        sourceTag = "Curated Showcase"
      ),
      RemoteThemeCatalogueItem(
        id = "showcase_emerald_stealth",
        name = "Emerald Stealth AMOLED",
        version = 1,
        author = "SONIC Design Team",
        description = "True #000000 pixel-saving black with electric emerald call accents.",
        config = SonicThemePresets.DARK_LIQUID_GLASS.copy(
          id = "showcase_emerald_stealth",
          name = "Emerald Stealth AMOLED",
          isBuiltIn = false,
          primaryColorArgb = 0xFF00E676L,
          accentColorArgb = 0xFF00E676L,
          callButtonColorArgb = 0xFF00C853L,
          gradientEnabled = false,
          blurRadiusDp = 10f,
          sourceLabel = "Curated Showcase"
        ),
        isCuratedBuiltIn = true,
        sourceTag = "Curated Showcase"
      ),
      RemoteThemeCatalogueItem(
        id = "showcase_aurora_violet",
        name = "Aurora Dusk Glass",
        version = 1,
        author = "SONIC Design Team",
        description = "Warm twilight violet & coral gradient with frosted specular rims.",
        config = SonicThemePresets.PREMIUM_GRADIENT.copy(
          id = "showcase_aurora_violet",
          name = "Aurora Dusk Glass",
          isBuiltIn = false,
          primaryColorArgb = 0xFFC084FCL,
          secondaryColorArgb = 0xFFFB7185L,
          accentColorArgb = 0xFFF472B6L,
          gradientStartArgb = 0xFF281048L,
          gradientEndArgb = 0xFF06030DL,
          sourceLabel = "Curated Showcase"
        ),
        isCuratedBuiltIn = true,
        sourceTag = "Curated Showcase"
      ),
      RemoteThemeCatalogueItem(
        id = "showcase_daylight_frost",
        name = "Daylight Frost Light",
        version = 1,
        author = "SONIC Design Team",
        description = "Crisp daylight porcelain frosted glass with crisp cobalt typography.",
        config = SonicThemePresets.LIGHT_GLASS.copy(
          id = "showcase_daylight_frost",
          name = "Daylight Frost Light",
          isBuiltIn = false,
          sourceLabel = "Curated Showcase"
        ),
        isCuratedBuiltIn = true,
        sourceTag = "Curated Showcase"
      ),
      RemoteThemeCatalogueItem(
        id = "showcase_transparent_prism",
        name = "Crystal Prism Glass",
        version = 1,
        author = "SONIC Design Team",
        description = "High-translucency floating glass ideal for photo backgrounds.",
        config = SonicThemePresets.TRANSPARENT_GLASS.copy(
          id = "showcase_transparent_prism",
          name = "Crystal Prism Glass",
          isBuiltIn = false,
          sourceLabel = "Curated Showcase"
        ),
        isCuratedBuiltIn = true,
        sourceTag = "Curated Showcase"
      )
    )

    fun parseManifestJson(rawJson: String): List<RemoteThemeCatalogueItem> {
      if (rawJson.isBlank() || rawJson.length > MAX_MANIFEST_BYTES) return emptyList()
      val trimmed = rawJson.trim()
      val array: JSONArray = when {
        trimmed.startsWith("[") -> JSONArray(trimmed)
        trimmed.startsWith("{") -> {
          val obj = JSONObject(trimmed)
          obj.optJSONArray("themes") ?: obj.optJSONArray("catalogue") ?: JSONArray()
        }
        else -> return emptyList()
      }

      val results = ArrayList<RemoteThemeCatalogueItem>(array.length())
      for (i in 0 until array.length()) {
        val entry = array.optJSONObject(i) ?: continue
        val configObj = entry.optJSONObject("config") ?: entry
        val parsed = ExternalThemeJsonConverter.convertToSonicTheme(configObj.toString()).getOrNull()
          ?: continue
        val version = entry.optInt("version", parsed.version).coerceAtLeast(1)
        val author = entry.optString("author", "Community").trim().take(32).ifBlank { "Community" }
        val desc = entry.optString("description", "").trim().take(120)
        val cleanConfig = parsed.copy(
          isBuiltIn = false,
          version = version,
          sourceLabel = "Online: $author".take(32)
        )
        results.add(
          RemoteThemeCatalogueItem(
            id = cleanConfig.id,
            name = cleanConfig.name,
            version = version,
            author = author,
            description = desc,
            config = cleanConfig,
            isCuratedBuiltIn = false,
            sourceTag = "Online"
          )
        )
      }
      return results
    }
  }
}
