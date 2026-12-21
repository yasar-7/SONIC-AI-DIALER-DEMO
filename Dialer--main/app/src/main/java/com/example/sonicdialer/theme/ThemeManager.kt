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
import java.io.IOException

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonic_theme_studio")

class ThemeManager(private val context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private object Keys {
    val ACTIVE_THEME_JSON = stringPreferencesKey("active_theme_json")
    val PREVIOUS_THEME_JSON = stringPreferencesKey("previous_theme_json")
    val SAVED_THEMES_JSON = stringPreferencesKey("saved_themes_json")
  }

  private val _activeTheme = MutableStateFlow(SonicThemePresets.LIQUID_GLASS)
  val activeTheme: StateFlow<SonicThemeConfig> = _activeTheme.asStateFlow()

  private val _previousTheme = MutableStateFlow<SonicThemeConfig?>(null)
  val previousTheme: StateFlow<SonicThemeConfig?> = _previousTheme.asStateFlow()

  private val _savedThemes = MutableStateFlow<List<SonicThemeConfig>>(emptyList())
  val savedThemes: StateFlow<List<SonicThemeConfig>> = _savedThemes.asStateFlow()

  private val undoStack = ArrayDeque<SonicThemeConfig>()
  private val redoStack = ArrayDeque<SonicThemeConfig>()

  private val _canUndo = MutableStateFlow(false)
  val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

  private val _canRedo = MutableStateFlow(false)
  val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

  val builtInThemes: List<SonicThemeConfig> = SonicThemePresets.builtIns

  init {
    scope.launch {
      context.themeDataStore.data
        .catch { e ->
          if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
        }
        .collect { prefs ->
          val active = prefs[Keys.ACTIVE_THEME_JSON]?.let {
            ThemeJsonSerializer.fromJson(it).getOrNull()
          } ?: SonicThemePresets.LIQUID_GLASS
          val prev = prefs[Keys.PREVIOUS_THEME_JSON]?.let {
            ThemeJsonSerializer.fromJson(it).getOrNull()
          }
          val saved = prefs[Keys.SAVED_THEMES_JSON]?.let {
            ThemeJsonSerializer.listFromJson(it)
          } ?: emptyList()

          _activeTheme.value = active
          _previousTheme.value = prev
          _savedThemes.value = saved
        }
    }
  }

  @Synchronized
  fun applyTheme(theme: SonicThemeConfig, recordHistory: Boolean = true) {
    val sanitized = SonicThemeConfig.sanitize(theme)
    val old = _activeTheme.value
    if (recordHistory && old != sanitized) {
      undoStack.addLast(old)
      if (undoStack.size > 25) undoStack.removeFirst()
      redoStack.clear()
      syncHistoryFlags()
    }
    _previousTheme.value = old
    _activeTheme.value = sanitized
    persistActiveAndPrevious(sanitized, old)
  }

  @Synchronized
  fun undoThemeChange(): Boolean {
    if (undoStack.isEmpty()) return false
    val prev = undoStack.removeLast()
    val current = _activeTheme.value
    redoStack.addLast(current)
    syncHistoryFlags()
    _previousTheme.value = current
    _activeTheme.value = prev
    persistActiveAndPrevious(prev, current)
    return true
  }

  @Synchronized
  fun redoThemeChange(): Boolean {
    if (redoStack.isEmpty()) return false
    val next = redoStack.removeLast()
    val current = _activeTheme.value
    undoStack.addLast(current)
    syncHistoryFlags()
    _previousTheme.value = current
    _activeTheme.value = next
    persistActiveAndPrevious(next, current)
    return true
  }

  @Synchronized
  fun rollbackPreviousTheme(): Boolean {
    val prev = _previousTheme.value ?: return false
    val current = _activeTheme.value
    _activeTheme.value = prev
    _previousTheme.value = current
    persistActiveAndPrevious(prev, current)
    return true
  }

  fun updateScreenOverride(
    screen: ThemeTargetScreen,
    transform: (ScreenThemeOverride) -> ScreenThemeOverride
  ) {
    val current = _activeTheme.value
    val existing = current.screenOverrides[screen] ?: ScreenThemeOverride()
    val updated = ScreenThemeOverride.sanitize(transform(existing))
    val nextMap = current.screenOverrides.toMutableMap().apply {
      put(screen, updated)
    }
    applyTheme(current.copy(isBuiltIn = false, screenOverrides = nextMap))
  }

  fun resetScreenOverride(screen: ThemeTargetScreen) {
    val current = _activeTheme.value
    if (!current.screenOverrides.containsKey(screen)) return
    val nextMap = current.screenOverrides.toMutableMap().apply { remove(screen) }
    applyTheme(current.copy(isBuiltIn = false, screenOverrides = nextMap))
  }

  fun updateButtonConfig(
    screen: ThemeTargetScreen,
    buttonId: String,
    transform: (ButtonStyleConfig) -> ButtonStyleConfig
  ) {
    updateScreenOverride(screen) { ov ->
      val currentBtn = ov.buttons[buttonId] ?: ButtonStyleConfig(id = buttonId)
      val nextBtn = ButtonStyleConfig.sanitize(transform(currentBtn).copy(id = buttonId))
      val nextBtns = ov.buttons.toMutableMap().apply { put(buttonId, nextBtn) }
      ov.copy(buttons = nextBtns)
    }
  }

  fun updateCallLayout(
    slot: CallScreenSlot,
    transform: (CallScreenLayoutConfig) -> CallScreenLayoutConfig
  ) {
    val current = _activeTheme.value
    val existing = current.resolveCallLayout(slot)
    val updated = CallScreenLayoutConfig.sanitize(transform(existing))
    val nextMap = current.callLayouts.toMutableMap().apply {
      put(slot, updated)
    }
    applyTheme(current.copy(isBuiltIn = false, callLayouts = nextMap))
  }

  fun resetCallLayout(slot: CallScreenSlot) {
    val current = _activeTheme.value
    if (!current.callLayouts.containsKey(slot)) return
    val nextMap = current.callLayouts.toMutableMap().apply { remove(slot) }
    applyTheme(current.copy(isBuiltIn = false, callLayouts = nextMap))
  }

  fun applyScreenOverrideGlobally(sourceScreen: ThemeTargetScreen) {
    val current = _activeTheme.value
    val sourceOv = current.screenOverrides[sourceScreen] ?: return
    val updatedGlobal = ScreenThemeOverride.sanitize(sourceOv)
    val nextMap = current.screenOverrides.toMutableMap().apply {
      put(ThemeTargetScreen.GLOBAL, updatedGlobal)
    }
    applyTheme(
      current.copy(
        isBuiltIn = false,
        backgroundColorArgb = updatedGlobal.bgColorArgb ?: current.backgroundColorArgb,
        surfaceColorArgb = updatedGlobal.surfaceColorArgb ?: current.surfaceColorArgb,
        accentColorArgb = updatedGlobal.accentColorArgb ?: current.accentColorArgb,
        textPrimaryArgb = updatedGlobal.textPrimaryArgb ?: current.textPrimaryArgb,
        glassOpacity = updatedGlobal.glassOpacity ?: current.glassOpacity,
        blurRadiusDp = updatedGlobal.blurIntensity ?: current.blurRadiusDp,
        cornerRadiusDp = updatedGlobal.cornerRadiusDp ?: current.cornerRadiusDp,
        globalBgImage = updatedGlobal.bgImage ?: current.globalBgImage,
        screenOverrides = nextMap
      )
    )
  }

  @Synchronized
  fun saveCustomTheme(theme: SonicThemeConfig, applyImmediately: Boolean = true): SonicThemeConfig {
    val sanitized = SonicThemeConfig.sanitize(
      theme.copy(isBuiltIn = false)
    )
    val currentSaved = _savedThemes.value.toMutableList()
    val existingIdx = currentSaved.indexOfFirst {
      it.id.equals(sanitized.id, ignoreCase = true) ||
        it.name.equals(sanitized.name, ignoreCase = true)
    }
    val stored = if (existingIdx >= 0) {
      val prev = currentSaved[existingIdx]
      val bumped = sanitized.copy(id = prev.id, version = maxOf(prev.version + 1, sanitized.version))
      currentSaved[existingIdx] = bumped
      bumped
    } else {
      val uniqueId = if (builtInThemes.any { it.id == sanitized.id }) {
        "${sanitized.id}_${System.currentTimeMillis() % 10000}"
      } else {
        sanitized.id
      }
      val entry = sanitized.copy(id = uniqueId)
      currentSaved.add(0, entry)
      entry
    }
    _savedThemes.value = currentSaved
    persistSavedThemes(currentSaved)
    if (applyImmediately) {
      applyTheme(stored)
    }
    return stored
  }

  fun duplicateTheme(source: SonicThemeConfig): SonicThemeConfig {
    val copy = source.copy(
      id = "${source.id}_copy_${System.currentTimeMillis() % 10000}",
      name = "${source.name} Copy".take(40),
      isBuiltIn = false,
      sourceLabel = "Duplicated"
    )
    return saveCustomTheme(copy, applyImmediately = true)
  }

  fun renameSavedTheme(themeId: String, newName: String): Boolean {
    val cleanName = newName.trim().take(40)
    if (cleanName.isBlank()) return false
    val currentSaved = _savedThemes.value.toMutableList()
    val idx = currentSaved.indexOfFirst { it.id == themeId }
    if (idx < 0) return false
    val updated = currentSaved[idx].copy(name = cleanName)
    currentSaved[idx] = updated
    _savedThemes.value = currentSaved
    persistSavedThemes(currentSaved)
    if (_activeTheme.value.id == themeId) {
      applyTheme(updated, recordHistory = false)
    }
    return true
  }

  fun deleteSavedTheme(themeId: String) {
    val next = _savedThemes.value.filterNot { it.id == themeId }
    _savedThemes.value = next
    persistSavedThemes(next)
    if (_activeTheme.value.id == themeId) {
      applyTheme(SonicThemePresets.LIQUID_GLASS)
    }
  }

  fun importThemeJson(json: String, saveToLibrary: Boolean = true): Result<SonicThemeConfig> {
    val parsed = ThemeJsonSerializer.fromJson(json)
    parsed.onSuccess { theme ->
      val prepared = theme.copy(isBuiltIn = false, sourceLabel = theme.sourceLabel.ifBlank { "Imported" })
      if (saveToLibrary) {
        saveCustomTheme(prepared, applyImmediately = true)
      } else {
        applyTheme(prepared)
      }
    }
    return parsed
  }

  fun exportActiveThemeJson(): String = ThemeJsonSerializer.toJson(_activeTheme.value)

  fun resetToDefault() {
    applyTheme(SonicThemePresets.LIQUID_GLASS)
  }

  private fun syncHistoryFlags() {
    _canUndo.value = undoStack.isNotEmpty()
    _canRedo.value = redoStack.isNotEmpty()
  }

  private fun persistActiveAndPrevious(active: SonicThemeConfig, old: SonicThemeConfig) {
    scope.launch(Dispatchers.IO) {
      context.themeDataStore.edit { prefs ->
        prefs[Keys.PREVIOUS_THEME_JSON] = ThemeJsonSerializer.toJson(old)
        prefs[Keys.ACTIVE_THEME_JSON] = ThemeJsonSerializer.toJson(active)
      }
    }
  }

  private fun persistSavedThemes(list: List<SonicThemeConfig>) {
    scope.launch(Dispatchers.IO) {
      context.themeDataStore.edit { prefs ->
        prefs[Keys.SAVED_THEMES_JSON] = ThemeJsonSerializer.listToJson(list)
      }
    }
  }
}
