package com.example.sonicdialer.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private val Context.animationStorePrefs: DataStore<Preferences> by preferencesDataStore(name = "sonic_animation_store")

class AnimationStoreManager(private val context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val packDir: File
    get() = File(context.filesDir, "animation_packs").apply { mkdirs() }

  private val catalogueCacheFile: File
    get() = File(packDir, "catalogue_cache.json")

  private object Keys {
    val TARGET_ASSIGNMENTS = stringPreferencesKey("target_assignments")
  }

  val builtInPacks: List<AnimationPackItem> = listOf(
    AnimationPackItem(
      id = "sonic_liquid_pulse",
      name = "Liquid Glass Pulse",
      version = 1,
      author = "SONIC Studio",
      description = "Lightweight concentric pulse optimized for AMOLED call screens.",
      style = AnimationEffectStyle.PULSE_GLOW,
      targets = setOf(
        AnimationTarget.INCOMING_CALL,
        AnimationTarget.OUTGOING_CALL,
        AnimationTarget.ACCEPT_BUTTON,
        AnimationTarget.DYNAMIC_ISLAND
      ),
      primaryColorArgb = 0xFF64D2FFL,
      intensity = 0.65f,
      periodMs = 1900,
      sizeBytes = 640L,
      isBuiltIn = true,
      isDownloaded = true
    ),
    AnimationPackItem(
      id = "sonic_emerald_ripple",
      name = "Emerald Call Ripple",
      version = 1,
      author = "SONIC Studio",
      description = "Soft radiating ring wave for Accept Button and Incoming Call cards.",
      style = AnimationEffectStyle.RIPPLE_WAVE,
      targets = setOf(
        AnimationTarget.ACCEPT_BUTTON,
        AnimationTarget.INCOMING_CALL,
        AnimationTarget.UI_INTERACTIONS
      ),
      primaryColorArgb = 0xFF30D158L,
      intensity = 0.70f,
      periodMs = 1700,
      sizeBytes = 720L,
      isBuiltIn = true,
      isDownloaded = true
    ),
    AnimationPackItem(
      id = "sonic_prism_shimmer",
      name = "Glass Specular Shimmer",
      version = 1,
      author = "SONIC Studio",
      description = "Subtle frosted rim sweep across Liquid Glass panels and loading pills.",
      style = AnimationEffectStyle.ORBIT_SHIMMER,
      targets = setOf(
        AnimationTarget.LIQUID_GLASS,
        AnimationTarget.MINIMIZE_EXPAND,
        AnimationTarget.LOADING
      ),
      primaryColorArgb = 0xFF80D8FFL,
      intensity = 0.55f,
      periodMs = 2400,
      sizeBytes = 780L,
      isBuiltIn = true,
      isDownloaded = true
    ),
    AnimationPackItem(
      id = "sonic_stealth_halo",
      name = "Stealth Breathing Halo",
      version = 1,
      author = "SONIC Studio",
      description = "Ultra-low overhead breathing aura for battery-friendly AMOLED displays.",
      style = AnimationEffectStyle.BREATHING_HALO,
      targets = setOf(
        AnimationTarget.DECLINE_BUTTON,
        AnimationTarget.OUTGOING_CALL,
        AnimationTarget.DYNAMIC_ISLAND
      ),
      primaryColorArgb = 0xFFFF6B6BL,
      intensity = 0.50f,
      periodMs = 2600,
      sizeBytes = 580L,
      isBuiltIn = true,
      isDownloaded = true
    )
  )

  private val _downloadedPacks = MutableStateFlow<List<AnimationPackItem>>(emptyList())
  val downloadedPacks: StateFlow<List<AnimationPackItem>> = _downloadedPacks.asStateFlow()

  private val _remoteCatalogue = MutableStateFlow<List<AnimationPackItem>>(emptyList())
  val remoteCatalogue: StateFlow<List<AnimationPackItem>> = _remoteCatalogue.asStateFlow()

  private val _targetAssignments = MutableStateFlow<Map<AnimationTarget, AnimationEffectStyle>>(
    defaultAssignments()
  )
  val targetAssignments: StateFlow<Map<AnimationTarget, AnimationEffectStyle>> = _targetAssignments.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  init {
    refreshLocalCache()
    scope.launch {
      context.animationStorePrefs.data
        .catch { e ->
          if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
        }
        .collect { prefs ->
          _targetAssignments.value = decodeAssignments(prefs[Keys.TARGET_ASSIGNMENTS])
        }
    }
  }

  fun allAvailablePacks(): List<AnimationPackItem> {
    val downloadedById = _downloadedPacks.value.associateBy { it.id }
    val remoteMerged = _remoteCatalogue.value.map { item ->
      if (downloadedById.containsKey(item.id)) item.copy(isDownloaded = true) else item
    }
    return builtInPacks + downloadedById.values.filter { dl ->
      remoteMerged.none { it.id == dl.id } && builtInPacks.none { it.id == dl.id }
    } + remoteMerged.filter { r -> builtInPacks.none { it.id == r.id } }
  }

  fun styleFor(target: AnimationTarget): AnimationEffectStyle {
    return _targetAssignments.value[target] ?: AnimationEffectStyle.NONE
  }

  fun assignStyle(target: AnimationTarget, style: AnimationEffectStyle) {
    val updated = _targetAssignments.value.toMutableMap().apply { put(target, style) }
    _targetAssignments.value = updated
    scope.launch(Dispatchers.IO) {
      context.animationStorePrefs.edit { prefs ->
        prefs[Keys.TARGET_ASSIGNMENTS] = encodeAssignments(updated)
      }
    }
  }

  fun applyPackToTargets(pack: AnimationPackItem, selectedTargets: Set<AnimationTarget> = pack.targets) {
    val updated = _targetAssignments.value.toMutableMap()
    selectedTargets.forEach { target ->
      updated[target] = pack.style
    }
    _targetAssignments.value = updated
    scope.launch(Dispatchers.IO) {
      context.animationStorePrefs.edit { prefs ->
        prefs[Keys.TARGET_ASSIGNMENTS] = encodeAssignments(updated)
      }
    }
    _statusMessage.value = "Applied '${pack.name}' (${pack.style.label}) to ${selectedTargets.size} target(s)."
  }

  fun refreshLocalCache() {
    val dir = packDir
    val downloaded = dir.listFiles()
      ?.filter { it.isFile && it.name.startsWith("pack_") && it.name.endsWith(".json") }
      ?.mapNotNull { file ->
        runCatching {
          AnimationManifestSerializer.parsePackJson(file.readText(), isBuiltIn = false)
            .getOrNull()
            ?.copy(isDownloaded = true, sizeBytes = file.length())
        }.getOrNull()
      }
      .orEmpty()
    _downloadedPacks.value = downloaded

    if (catalogueCacheFile.exists()) {
      val cached = runCatching {
        AnimationManifestSerializer.parseCatalogueJson(catalogueCacheFile.readText()).getOrDefault(emptyList())
      }.getOrDefault(emptyList())
      _remoteCatalogue.value = cached
    }
  }

  suspend fun fetchRemoteCatalogue(manifestUrl: String) {
    val cleanUrl = manifestUrl.trim()
    if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
      refreshLocalCache()
      _statusMessage.value = if (cleanUrl.isBlank()) {
        "Showing built-in lightweight animations. Enter an HTTPS Animation Pack catalogue URL to fetch online packs."
      } else {
        "Blocked non-HTTPS URL. Remote animation packs require https://."
      }
      return
    }

    _isLoading.value = true
    withContext(Dispatchers.IO) {
      var connection: HttpURLConnection? = null
      try {
        connection = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 10_000
          readTimeout = 15_000
          setRequestProperty("Accept", "application/json")
          setRequestProperty("User-Agent", "SonicAIDialer/1.1")
        }
        val code = connection.responseCode
        if (code !in 200..299) {
          _statusMessage.value = "Remote animation catalogue HTTP $code."
          return@withContext
        }
        val body = readLimitedBody(connection)
        val parsed = AnimationManifestSerializer.parseCatalogueJson(body)
        if (parsed.isSuccess) {
          val items = parsed.getOrThrow()
          catalogueCacheFile.writeText(body)
          _remoteCatalogue.value = items
          _statusMessage.value = "Fetched ${items.size} animation pack(s) safely."
        } else {
          _statusMessage.value = parsed.exceptionOrNull()?.message ?: "Invalid animation catalogue JSON."
        }
      } catch (e: Exception) {
        refreshLocalCache()
        _statusMessage.value = "Network error (${e.message ?: "offline"}). Showing cached packs."
      } finally {
        connection?.disconnect()
      }
    }
    _isLoading.value = false
  }

  suspend fun downloadPack(pack: AnimationPackItem): Result<AnimationPackItem> = withContext(Dispatchers.IO) {
    runCatching {
      val resolvedPack = if (pack.downloadUrl.isNotBlank()) {
        require(pack.downloadUrl.startsWith("https://", ignoreCase = true)) {
          "Pack download URL must use https://."
        }
        var conn: HttpURLConnection? = null
        try {
          conn = (URL(pack.downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
          }
          require(conn.responseCode in 200..299) { "Download failed (HTTP ${conn.responseCode})." }
          val body = readLimitedBody(conn)
          AnimationManifestSerializer.parsePackJson(body, isBuiltIn = false).getOrThrow()
        } finally {
          conn?.disconnect()
        }
      } else {
        pack
      }

      val outFile = File(packDir, "pack_${resolvedPack.id}.json")
      val json = AnimationManifestSerializer.toJson(resolvedPack)
      outFile.writeText(json)
      val saved = resolvedPack.copy(isDownloaded = true, sizeBytes = outFile.length())
      refreshLocalCache()
      _statusMessage.value = "Downloaded '${saved.name}' (${saved.sizeBytes} bytes)."
      saved
    }
  }

  fun deleteDownloadedPack(packId: String) {
    val file = File(packDir, "pack_$packId.json")
    if (file.exists()) file.delete()
    refreshLocalCache()
    _statusMessage.value = "Removed downloaded animation pack."
  }

  fun clearAllDownloadedPacks() {
    packDir.listFiles()?.forEach { it.delete() }
    refreshLocalCache()
    _statusMessage.value = "Cleared downloaded animation cache."
  }

  private fun readLimitedBody(connection: HttpURLConnection): String {
    return connection.inputStream.bufferedReader().use { reader ->
      val sb = StringBuilder()
      val buf = CharArray(4096)
      var total = 0
      while (true) {
        val read = reader.read(buf)
        if (read <= 0) break
        total += read
        if (total > AnimationManifestSerializer.MAX_MANIFEST_BYTES) {
          throw IllegalStateException("Response exceeds 128 KB safety limit.")
        }
        sb.append(buf, 0, read)
      }
      sb.toString()
    }
  }

  private fun defaultAssignments(): Map<AnimationTarget, AnimationEffectStyle> = mapOf(
    AnimationTarget.INCOMING_CALL to AnimationEffectStyle.PULSE_GLOW,
    AnimationTarget.OUTGOING_CALL to AnimationEffectStyle.BREATHING_HALO,
    AnimationTarget.ACCEPT_BUTTON to AnimationEffectStyle.RIPPLE_WAVE,
    AnimationTarget.DECLINE_BUTTON to AnimationEffectStyle.NONE,
    AnimationTarget.DYNAMIC_ISLAND to AnimationEffectStyle.PULSE_GLOW,
    AnimationTarget.MINIMIZE_EXPAND to AnimationEffectStyle.ORBIT_SHIMMER,
    AnimationTarget.LIQUID_GLASS to AnimationEffectStyle.ORBIT_SHIMMER,
    AnimationTarget.LOADING to AnimationEffectStyle.ORBIT_SHIMMER,
    AnimationTarget.UI_INTERACTIONS to AnimationEffectStyle.SPRING_BOUNCE
  )

  private fun encodeAssignments(map: Map<AnimationTarget, AnimationEffectStyle>): String {
    return map.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }
  }

  private fun decodeAssignments(raw: String?): Map<AnimationTarget, AnimationEffectStyle> {
    if (raw.isNullOrBlank()) return defaultAssignments()
    val parsed = defaultAssignments().toMutableMap()
    raw.split(";").forEach { entry ->
      val parts = entry.split("=")
      if (parts.size == 2) {
        val target = runCatching { AnimationTarget.valueOf(parts[0]) }.getOrNull()
        val style = runCatching { AnimationEffectStyle.valueOf(parts[1]) }.getOrNull()
        if (target != null && style != null) {
          parsed[target] = style
        }
      }
    }
    return parsed
  }
}
