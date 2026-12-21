package com.example.sonicdialer.theme

import com.example.sonicdialer.data.model.SonicSettings
import org.json.JSONArray
import org.json.JSONObject

enum class AnimationTarget(val label: String, val subtitle: String) {
  INCOMING_CALL("Incoming Call Screen", "Animated halo / pulse behind incoming call card"),
  OUTGOING_CALL("Outgoing Call Screen", "Connecting wave around outgoing dial state"),
  ACCEPT_BUTTON("Accept Call Button", "Subtle living ring or glow around Answer control"),
  DECLINE_BUTTON("Decline Call Button", "Visual cue accent around Decline control"),
  DYNAMIC_ISLAND("Dynamic Island Popup", "Floating capsule rim pulse during calls"),
  MINIMIZE_EXPAND("Minimize & Expand", "Smooth card expand / pinch-to-pill transition"),
  LIQUID_GLASS("Liquid Glass Highlights", "Specular light shimmer along glass edges"),
  LOADING("Loading & Lookup", "Caller ID & AI lookup shimmer indicator"),
  UI_INTERACTIONS("UI Button Interactions", "Spring ripple on keypad and navigation highlights")
}

enum class AnimationEffectStyle(val label: String) {
  NONE("Disabled / Static"),
  PULSE_GLOW("Pulse Glow"),
  RIPPLE_WAVE("Ripple Wave"),
  ORBIT_SHIMMER("Orbit Shimmer"),
  BREATHING_HALO("Breathing Halo"),
  SPRING_BOUNCE("Spring Bounce")
}

data class AnimationPackItem(
  val id: String,
  val name: String,
  val version: Int = 1,
  val author: String = "SONIC Studio",
  val description: String = "",
  val style: AnimationEffectStyle = AnimationEffectStyle.PULSE_GLOW,
  val targets: Set<AnimationTarget> = setOf(AnimationTarget.INCOMING_CALL),
  val primaryColorArgb: Long = 0xFF64D2FFL,
  val intensity: Float = 0.65f,
  val periodMs: Int = 1800,
  val sizeBytes: Long = 1024L,
  val downloadUrl: String = "",
  val isBuiltIn: Boolean = false,
  val isDownloaded: Boolean = false
)

fun shouldRunSonicAnimations(settings: SonicSettings): Boolean {
  if (settings.lowRamMode) return false
  if (settings.perfReduceMotion) return false
  if (settings.gameModeEnabled && settings.gameModePauseHeavyAnimations) return false
  return true
}

/**
 * Pure non-executable JSON manifest serializer & security validator for Animation Store packs.
 * Enforces HTTPS URLs, <=128 KB payload limits, and blocks any script/code/executable keys.
 */
object AnimationManifestSerializer {
  const val SCHEMA_VERSION = 1
  const val MAX_MANIFEST_BYTES = 131_072

  private val FORBIDDEN_KEYS = setOf(
    "script", "code", "eval", "dex", "jar", "class", "js", "wasm", "executable", "command"
  )

  fun toJson(pack: AnimationPackItem): String {
    val root = JSONObject().apply {
      put("schemaVersion", SCHEMA_VERSION)
      put("id", pack.id)
      put("name", pack.name)
      put("version", pack.version)
      put("author", pack.author)
      put("description", pack.description)
      put("style", pack.style.name)
      put("primaryColor", ThemeJsonSerializer.argbToHex(pack.primaryColorArgb))
      put("intensity", pack.intensity.toDouble())
      put("periodMs", pack.periodMs)
      put("sizeBytes", pack.sizeBytes)
      if (pack.downloadUrl.isNotBlank()) put("downloadUrl", pack.downloadUrl)
      val arr = JSONArray()
      pack.targets.forEach { arr.put(it.name) }
      put("targets", arr)
    }
    return root.toString(2)
  }

  fun parsePackJson(rawJson: String, isBuiltIn: Boolean = false): Result<AnimationPackItem> {
    if (rawJson.isBlank()) {
      return Result.failure(IllegalArgumentException("Animation pack JSON is empty."))
    }
    val bytes = rawJson.toByteArray(Charsets.UTF_8).size
    if (bytes > MAX_MANIFEST_BYTES) {
      return Result.failure(IllegalArgumentException("Animation pack exceeds 128 KB safety limit."))
    }
    return runCatching {
      val obj = JSONObject(rawJson.trim())
      validateNoForbiddenKeys(obj)
      val schema = obj.optInt("schemaVersion", 1)
      require(schema in 1..SCHEMA_VERSION) { "Unsupported animation schema v$schema." }

      val name = obj.optString("name", "").trim().take(42)
      require(name.isNotBlank()) { "Animation pack must include a non-empty name." }

      val rawId = obj.optString("id", name.lowercase().replace(Regex("[^a-z0-9]+"), "_"))
        .trim()
        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
        .take(48)
        .ifBlank { "anim_pack" }

      val style = runCatching {
        AnimationEffectStyle.valueOf(obj.optString("style", AnimationEffectStyle.PULSE_GLOW.name))
      }.getOrDefault(AnimationEffectStyle.PULSE_GLOW)

      val targets = LinkedHashSet<AnimationTarget>()
      val tArray = obj.optJSONArray("targets")
      if (tArray != null) {
        for (i in 0 until tArray.length()) {
          val t = runCatching { AnimationTarget.valueOf(tArray.optString(i)) }.getOrNull()
          if (t != null) targets.add(t)
        }
      }
      if (targets.isEmpty()) targets.add(AnimationTarget.INCOMING_CALL)

      val downloadUrl = obj.optString("downloadUrl", "").trim()
      if (downloadUrl.isNotBlank() && !downloadUrl.startsWith("https://", ignoreCase = true)) {
        throw IllegalArgumentException("Animation pack URLs must use https://.")
      }

      AnimationPackItem(
        id = rawId,
        name = name,
        version = obj.optInt("version", 1).coerceIn(1, 999),
        author = obj.optString("author", "Community").trim().take(32).ifBlank { "Community" },
        description = obj.optString("description", "").trim().take(120),
        style = style,
        targets = targets,
        primaryColorArgb = ThemeJsonSerializer.parseHexColor(
          obj.optString("primaryColor", ""),
          0xFF64D2FFL
        ),
        intensity = obj.optDouble("intensity", 0.65).toFloat().coerceIn(0.1f, 1.0f),
        periodMs = obj.optInt("periodMs", 1800).coerceIn(600, 5000),
        sizeBytes = obj.optLong("sizeBytes", bytes.toLong()).coerceIn(64L, MAX_MANIFEST_BYTES.toLong()),
        downloadUrl = downloadUrl,
        isBuiltIn = isBuiltIn,
        isDownloaded = isBuiltIn
      )
    }
  }

  fun parseCatalogueJson(rawJson: String): Result<List<AnimationPackItem>> {
    if (rawJson.isBlank()) {
      return Result.failure(IllegalArgumentException("Animation catalogue JSON is empty."))
    }
    if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_MANIFEST_BYTES) {
      return Result.failure(IllegalArgumentException("Animation catalogue exceeds 128 KB limit."))
    }
    return runCatching {
      val trimmed = rawJson.trim()
      val arr = when {
        trimmed.startsWith("[") -> JSONArray(trimmed)
        trimmed.startsWith("{") -> {
          val obj = JSONObject(trimmed)
          validateNoForbiddenKeys(obj)
          obj.optJSONArray("animations") ?: obj.optJSONArray("packs") ?: JSONArray()
        }
        else -> throw IllegalArgumentException("Invalid JSON root.")
      }
      val out = ArrayList<AnimationPackItem>(arr.length())
      for (i in 0 until arr.length()) {
        val entry = arr.optJSONObject(i) ?: continue
        parsePackJson(entry.toString(), isBuiltIn = false).getOrNull()?.let { out.add(it) }
      }
      out
    }
  }

  private fun validateNoForbiddenKeys(obj: JSONObject) {
    val keys = obj.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      if (k.lowercase() in FORBIDDEN_KEYS) {
        throw IllegalArgumentException("Blocked unsafe key '$k' in animation pack JSON.")
      }
      val childObj = obj.optJSONObject(k)
      if (childObj != null) validateNoForbiddenKeys(childObj)
      val childArr = obj.optJSONArray(k)
      if (childArr != null) {
        for (i in 0 until childArr.length()) {
          childArr.optJSONObject(i)?.let { validateNoForbiddenKeys(it) }
        }
      }
    }
  }
}
