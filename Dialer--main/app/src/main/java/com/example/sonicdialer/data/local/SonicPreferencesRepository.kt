package com.example.sonicdialer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sonicdialer.data.model.AiLanguageOption
import com.example.sonicdialer.data.model.AiProviderOption
import com.example.sonicdialer.data.model.AnimationSpeedOption
import com.example.sonicdialer.data.model.AnswerGestureMode
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.data.model.CallWallpaperOption
import com.example.sonicdialer.data.model.DeclineGestureMode
import com.example.sonicdialer.data.model.DualSimMode
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.data.model.IconStyleOption
import com.example.sonicdialer.data.model.IncomingCallLayout
import com.example.sonicdialer.data.model.KeypadButtonSize
import com.example.sonicdialer.data.model.KeypadSpacing
import com.example.sonicdialer.data.model.NavLayoutOption
import com.example.sonicdialer.data.model.OngoingCallLayout
import com.example.sonicdialer.data.model.PhysicalButtonDefaults
import com.example.sonicdialer.data.model.RecordingQualityOption
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SonicThemeMode
import com.example.sonicdialer.data.model.VibrationPatternOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.sonicDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonic_settings")

class SonicPreferencesRepository(private val context: Context) {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ACCENT_COLOR = longPreferencesKey("accent_color")
    val CALL_BTN_COLOR = longPreferencesKey("call_btn_color")
    val DECLINE_BTN_COLOR = longPreferencesKey("decline_btn_color")
    val KEYPAD_SIZE = stringPreferencesKey("keypad_size")
    val KEYPAD_SPACING = stringPreferencesKey("keypad_spacing")
    val NUMBER_FONT = stringPreferencesKey("number_font")
    val CONTACT_FONT = stringPreferencesKey("contact_font")
    val CALL_DISPLAY_MODE = stringPreferencesKey("call_display_mode")
    val INCOMING_LAYOUT = stringPreferencesKey("incoming_layout")
    val ONGOING_LAYOUT = stringPreferencesKey("ongoing_layout")
    val FLOATING_PILL = booleanPreferencesKey("floating_pill_enabled")
    val DYNAMIC_ISLAND_COMPACT_DEFAULT = booleanPreferencesKey("dynamic_island_compact_default")
    val AVATAR_SHAPE = stringPreferencesKey("avatar_shape")
    val NAV_LAYOUT = stringPreferencesKey("nav_layout")
    val ICON_STYLE = stringPreferencesKey("icon_style")
    val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
    val ANSWER_GESTURE = stringPreferencesKey("answer_gesture")
    val DECLINE_GESTURE = stringPreferencesKey("decline_gesture")
    val GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")
    val PREVENT_BG_DISMISS = booleanPreferencesKey("prevent_bg_dismiss")
    val LOCK_IN_GAME = booleanPreferencesKey("lock_in_game")
    val LOW_RAM_MODE = booleanPreferencesKey("low_ram_mode")
    val FLIP_TO_SILENCE = booleanPreferencesKey("flip_to_silence")
    val SILENCE_RINGER_SCREEN_OFF = booleanPreferencesKey("silence_ringer_screen_off")
    val SILENCE_RINGER_BUTTON_PRESS = booleanPreferencesKey("silence_ringer_button_press")
    val SMART_SCREENING = booleanPreferencesKey("smart_screening")
    val EXTERNAL_LOOKUP = booleanPreferencesKey("external_lookup")
    val EXTERNAL_URL_TEMPLATE = stringPreferencesKey("external_url_template")
    val DUAL_SIM_MODE = stringPreferencesKey("dual_sim_mode")
    val SIM1_LABEL = stringPreferencesKey("sim1_label")
    val SIM2_LABEL = stringPreferencesKey("sim2_label")
    val SIM1_COLOR = longPreferencesKey("sim1_color")
    val SIM2_COLOR = longPreferencesKey("sim2_color")
    val LAST_USED_SIM = intPreferencesKey("last_used_sim")
    val VIBRATION_PATTERN = stringPreferencesKey("vibration_pattern")
    val HIGH_IMPORTANCE_NOTIF = booleanPreferencesKey("high_importance_notif")
    val RECORDING_QUALITY = stringPreferencesKey("recording_quality")
    val CALL_RECORDING_ENABLED = booleanPreferencesKey("call_recording_enabled")
    val AUTO_RECORD_ALL_CALLS = booleanPreferencesKey("auto_record_all_calls")
    val RECORDING_CONSENT_BANNER = booleanPreferencesKey("recording_consent_banner")
    val PHYSICAL_BUTTONS_ENABLED = booleanPreferencesKey("physical_buttons_enabled")
    val LONG_PRESS_DURATION_MS = intPreferencesKey("long_press_duration_ms")
    val REJECT_SMS_TEMPLATE = stringPreferencesKey("reject_sms_template")
    val PHYSICAL_BUTTON_MAPPINGS = stringPreferencesKey("physical_button_mappings")
    val CALL_WALLPAPER = stringPreferencesKey("call_wallpaper")
    val WAKE_SCREEN = booleanPreferencesKey("wake_screen")
    val CUSTOM_RINGTONE_URI = stringPreferencesKey("custom_ringtone_uri")
    val CUSTOM_RINGTONE_TITLE = stringPreferencesKey("custom_ringtone_title")
    val GROUP_RINGTONE_URI = stringPreferencesKey("group_ringtone_uri")
    val GROUP_RINGTONE_TITLE = stringPreferencesKey("group_ringtone_title")
    val HAPTIC_DIALPAD = booleanPreferencesKey("haptic_dialpad")
    val SAVED_PLAYBACK_ID = longPreferencesKey("saved_playback_id")
    val SAVED_PLAYBACK_POS_MS = intPreferencesKey("saved_playback_pos_ms")
    val SAVED_PLAYBACK_SPEED = floatPreferencesKey("saved_playback_speed")
    val AI_ENABLED = booleanPreferencesKey("ai_enabled")
    val AI_OFFLINE_FALLBACK = booleanPreferencesKey("ai_offline_fallback")
    val AI_PROVIDER = stringPreferencesKey("ai_provider")
    val AI_BASE_URL = stringPreferencesKey("ai_base_url")
    val AI_MODEL = stringPreferencesKey("ai_model")
    val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
    val AI_MAX_TOKENS = intPreferencesKey("ai_max_tokens")
    val AI_DAILY_REQUESTS = intPreferencesKey("ai_daily_requests")
    val AI_DAILY_DATE = stringPreferencesKey("ai_daily_date")
    val AI_TOTAL_TOKENS = longPreferencesKey("ai_total_tokens")
    val AI_DAILY_LIMIT = intPreferencesKey("ai_daily_limit")
    val AI_LANGUAGE = stringPreferencesKey("ai_language")
    val REMOTE_THEME_CATALOGUE_URL = stringPreferencesKey("remote_theme_catalogue_url")
    val TWO_FINGER_PINCH_MINIMIZE = booleanPreferencesKey("two_finger_pinch_minimize")
    val LONG_PRESS_CUSTOMIZATION = booleanPreferencesKey("long_press_customization")
    val LIQUID_GLASS_INTENSITY = floatPreferencesKey("liquid_glass_intensity")
    val VOICE_HISTORY_ENABLED = booleanPreferencesKey("voice_history_enabled")
    val VOICE_TTS_FEEDBACK_ENABLED = booleanPreferencesKey("voice_tts_feedback_enabled")
    val AI_FREE_ONLY_MODE = booleanPreferencesKey("ai_free_only_mode")
    val AI_AUTO_FAILOVER_ENABLED = booleanPreferencesKey("ai_auto_failover_enabled")
    val AI_CLOUDFLARE_ACCOUNT_ID = stringPreferencesKey("ai_cloudflare_account_id")
    val REMOTE_ANIMATION_CATALOGUE_URL = stringPreferencesKey("remote_animation_catalogue_url")
    val STORE_CACHE_MAX_MB = intPreferencesKey("store_cache_max_mb")
    val CONFIRM_BEFORE_EXIT_DIALER = booleanPreferencesKey("confirm_before_exit_dialer")
    val DIALPAD_SOUND_ENABLED = booleanPreferencesKey("dialpad_sound_enabled")
    val DIALPAD_SHOW_RECENT_CALLS = booleanPreferencesKey("dialpad_show_recent_calls")
    val DIALPAD_SHOW_FAVOURITES_STRIP = booleanPreferencesKey("dialpad_show_favourites_strip")
    val SHOW_CONTACT_PHOTOS_DIKPAD = booleanPreferencesKey("show_contact_photos_dialpad")
    val SHOW_CONTACT_PHOTOS_RECENTS = booleanPreferencesKey("show_contact_photos_recents")
    val SHOW_CONTACT_PHOTOS_CALLS = booleanPreferencesKey("show_contact_photos_calls")
    val SORT_CONTACTS_FIRST_NAME = booleanPreferencesKey("sort_contacts_first_name")
    val MISSED_CALL_NOTIFS_ENABLED = booleanPreferencesKey("missed_call_notifs_enabled")
    val NOTIF_SHOW_CALLER_ID = booleanPreferencesKey("notif_show_caller_id")
    val NOTIF_HIDE_NUMBER_LOCKSCREEN = booleanPreferencesKey("notif_hide_number_lockscreen")
    val GAME_MODE_ENABLED = booleanPreferencesKey("game_mode_enabled")
    val GAME_MODE_PAUSE_HEAVY_ANIMS = booleanPreferencesKey("game_mode_pause_heavy_anims")
    val GAME_MODE_PAUSE_BG_AI = booleanPreferencesKey("game_mode_pause_bg_ai")
    val GAME_MODE_LOWER_IMAGE_CACHE = booleanPreferencesKey("game_mode_lower_image_cache")
    val GAME_MODE_DISABLE_GLASS_BLUR = booleanPreferencesKey("game_mode_disable_glass_blur")
    val GAME_MODE_HIDE_DYNAMIC_PILL = booleanPreferencesKey("game_mode_hide_dynamic_pill")
    val PERF_REDUCE_MOTION = booleanPreferencesKey("perf_reduce_motion")
    val PERF_DISABLE_SHADOWS = booleanPreferencesKey("perf_disable_shadows")
    val PERF_LIMIT_CALL_HISTORY_DEPTH = intPreferencesKey("perf_limit_call_history_depth")
  }

  val settingsFlow: Flow<SonicSettings> = context.sonicDataStore.data
    .catch { e ->
      if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
    }
    .map { prefs -> readFromPreferences(prefs) }

  suspend fun update(transform: (SonicSettings) -> SonicSettings) {
    context.sonicDataStore.edit { prefs ->
      val current = readFromPreferences(prefs)
      val next = transform(current)
      prefs[Keys.THEME_MODE] = next.themeMode.name
      prefs[Keys.ACCENT_COLOR] = next.accentColorArgb
      prefs[Keys.CALL_BTN_COLOR] = next.callButtonColorArgb
      prefs[Keys.DECLINE_BTN_COLOR] = next.declineButtonColorArgb
      prefs[Keys.KEYPAD_SIZE] = next.keypadButtonSize.name
      prefs[Keys.KEYPAD_SPACING] = next.keypadSpacing.name
      prefs[Keys.NUMBER_FONT] = next.numberFont.name
      prefs[Keys.CONTACT_FONT] = next.contactFont.name
      prefs[Keys.CALL_DISPLAY_MODE] = next.callDisplayMode.name
      prefs[Keys.INCOMING_LAYOUT] = next.incomingCallLayout.name
      prefs[Keys.ONGOING_LAYOUT] = next.ongoingCallLayout.name
      prefs[Keys.FLOATING_PILL] = next.floatingCallPillEnabled
      prefs[Keys.DYNAMIC_ISLAND_COMPACT_DEFAULT] = next.dynamicIslandCompactDefault
      prefs[Keys.AVATAR_SHAPE] = next.avatarShape.name
      prefs[Keys.NAV_LAYOUT] = next.navLayout.name
      prefs[Keys.ICON_STYLE] = next.iconStyle.name
      prefs[Keys.ANIMATION_SPEED] = next.animationSpeed.name
      prefs[Keys.ANSWER_GESTURE] = next.answerGestureMode.name
      prefs[Keys.DECLINE_GESTURE] = next.declineGestureMode.name
      prefs[Keys.GESTURE_SENSITIVITY] = next.gestureSensitivity
      prefs[Keys.PREVENT_BG_DISMISS] = next.preventBackgroundDismiss
      prefs[Keys.LOCK_IN_GAME] = next.lockControlsInGame
      prefs[Keys.LOW_RAM_MODE] = next.lowRamMode
      prefs[Keys.FLIP_TO_SILENCE] = next.flipToSilence
      prefs[Keys.SILENCE_RINGER_SCREEN_OFF] = next.silenceRingerOnScreenOff
      prefs[Keys.SILENCE_RINGER_BUTTON_PRESS] = next.silenceRingerOnButtonPress
      prefs[Keys.SMART_SCREENING] = next.smartCallScreening
      prefs[Keys.EXTERNAL_LOOKUP] = next.externalLookupEnabled
      prefs[Keys.EXTERNAL_URL_TEMPLATE] = next.externalLookupUrlTemplate
      prefs[Keys.DUAL_SIM_MODE] = next.dualSimMode.name
      prefs[Keys.SIM1_LABEL] = next.sim1Label
      prefs[Keys.SIM2_LABEL] = next.sim2Label
      prefs[Keys.SIM1_COLOR] = next.sim1ColorArgb
      prefs[Keys.SIM2_COLOR] = next.sim2ColorArgb
      prefs[Keys.LAST_USED_SIM] = next.lastUsedSimSlot
      prefs[Keys.VIBRATION_PATTERN] = next.vibrationPattern.name
      prefs[Keys.HIGH_IMPORTANCE_NOTIF] = next.highImportanceCallNotifications
      prefs[Keys.RECORDING_QUALITY] = next.recordingQuality.name
      prefs[Keys.CALL_RECORDING_ENABLED] = next.callRecordingEnabled
      prefs[Keys.AUTO_RECORD_ALL_CALLS] = next.autoRecordAllCalls
      prefs[Keys.RECORDING_CONSENT_BANNER] = next.recordingConsentBanner
      prefs[Keys.PHYSICAL_BUTTONS_ENABLED] = next.physicalButtonsEnabled
      prefs[Keys.LONG_PRESS_DURATION_MS] = next.longPressDurationMs.coerceIn(350, 1200)
      prefs[Keys.REJECT_SMS_TEMPLATE] = next.rejectWithSmsTemplate
      prefs[Keys.PHYSICAL_BUTTON_MAPPINGS] = PhysicalButtonDefaults.encodeMappings(next.physicalButtonMappings)
      prefs[Keys.CALL_WALLPAPER] = next.callWallpaper.name
      prefs[Keys.WAKE_SCREEN] = next.wakeScreenForCalls
      prefs[Keys.CUSTOM_RINGTONE_URI] = next.customRingtoneUri
      prefs[Keys.CUSTOM_RINGTONE_TITLE] = next.customRingtoneTitle
      prefs[Keys.GROUP_RINGTONE_URI] = next.groupRingtoneUri
      prefs[Keys.GROUP_RINGTONE_TITLE] = next.groupRingtoneTitle
      prefs[Keys.HAPTIC_DIALPAD] = next.hapticDialPad
      prefs[Keys.SAVED_PLAYBACK_ID] = next.savedPlaybackRecordingId
      prefs[Keys.SAVED_PLAYBACK_POS_MS] = next.savedPlaybackPositionMs.coerceAtLeast(0)
      prefs[Keys.SAVED_PLAYBACK_SPEED] = next.savedPlaybackSpeed.coerceIn(0.5f, 2.0f)
      prefs[Keys.AI_ENABLED] = next.aiEnabled
      prefs[Keys.AI_OFFLINE_FALLBACK] = next.aiOfflineFallbackEnabled
      prefs[Keys.AI_PROVIDER] = next.aiProvider.name
      prefs[Keys.AI_BASE_URL] = next.aiBaseUrl
      prefs[Keys.AI_MODEL] = next.aiModel
      prefs[Keys.AI_TEMPERATURE] = next.aiTemperature.coerceIn(0f, 1.5f)
      prefs[Keys.AI_MAX_TOKENS] = next.aiMaxTokens.coerceIn(100, 4096)
      prefs[Keys.AI_DAILY_REQUESTS] = next.aiDailyRequestsCount.coerceAtLeast(0)
      prefs[Keys.AI_DAILY_DATE] = next.aiDailyRequestsDate
      prefs[Keys.AI_TOTAL_TOKENS] = next.aiTotalTokensEstimate.coerceAtLeast(0L)
      prefs[Keys.AI_DAILY_LIMIT] = next.aiDailyRequestLimit.coerceIn(5, 500)
      prefs[Keys.AI_LANGUAGE] = next.aiPreferredLanguage.name
      prefs[Keys.AI_FREE_ONLY_MODE] = next.aiFreeOnlyMode
      prefs[Keys.AI_AUTO_FAILOVER_ENABLED] = next.aiAutoFailoverEnabled
      prefs[Keys.AI_CLOUDFLARE_ACCOUNT_ID] = next.aiCloudflareAccountId
      prefs[Keys.REMOTE_THEME_CATALOGUE_URL] = next.remoteThemeCatalogueUrl
      prefs[Keys.REMOTE_ANIMATION_CATALOGUE_URL] = next.remoteAnimationCatalogueUrl
      prefs[Keys.STORE_CACHE_MAX_MB] = next.storeCacheMaxMb.coerceIn(8, 256)
      prefs[Keys.TWO_FINGER_PINCH_MINIMIZE] = next.twoFingerPinchMinimizeEnabled
      prefs[Keys.LONG_PRESS_CUSTOMIZATION] = next.longPressCustomizationEnabled
      prefs[Keys.LIQUID_GLASS_INTENSITY] = next.liquidGlassIntensity.coerceIn(0f, 1f)
      prefs[Keys.VOICE_HISTORY_ENABLED] = next.voiceHistoryEnabled
      prefs[Keys.VOICE_TTS_FEEDBACK_ENABLED] = next.voiceTtsFeedbackEnabled
      prefs[Keys.CONFIRM_BEFORE_EXIT_DIALER] = next.confirmBeforeExitDialer
      prefs[Keys.DIALPAD_SOUND_ENABLED] = next.dialpadSoundEnabled
      prefs[Keys.DIALPAD_SHOW_RECENT_CALLS] = next.dialpadShowRecentCalls
      prefs[Keys.DIALPAD_SHOW_FAVOURITES_STRIP] = next.dialpadShowFavouritesStrip
      prefs[Keys.SHOW_CONTACT_PHOTOS_DIKPAD] = next.showContactPhotosInDialpad
      prefs[Keys.SHOW_CONTACT_PHOTOS_RECENTS] = next.showContactPhotosInRecents
      prefs[Keys.SHOW_CONTACT_PHOTOS_CALLS] = next.showContactPhotosInCalls
      prefs[Keys.SORT_CONTACTS_FIRST_NAME] = next.sortContactsByFirstName
      prefs[Keys.MISSED_CALL_NOTIFS_ENABLED] = next.missedCallNotificationsEnabled
      prefs[Keys.NOTIF_SHOW_CALLER_ID] = next.notificationShowCallerId
      prefs[Keys.NOTIF_HIDE_NUMBER_LOCKSCREEN] = next.notificationPrivacyHideNumberOnLockscreen
      prefs[Keys.GAME_MODE_ENABLED] = next.gameModeEnabled
      prefs[Keys.GAME_MODE_PAUSE_HEAVY_ANIMS] = next.gameModePauseHeavyAnimations
      prefs[Keys.GAME_MODE_PAUSE_BG_AI] = next.gameModePauseBackgroundAi
      prefs[Keys.GAME_MODE_LOWER_IMAGE_CACHE] = next.gameModeLowerImageCache
      prefs[Keys.GAME_MODE_DISABLE_GLASS_BLUR] = next.gameModeDisableGlassBlur
      prefs[Keys.GAME_MODE_HIDE_DYNAMIC_PILL] = next.gameModeHideDynamicPillOverlay
      prefs[Keys.PERF_REDUCE_MOTION] = next.perfReduceMotion
      prefs[Keys.PERF_DISABLE_SHADOWS] = next.perfDisableShadows
      prefs[Keys.PERF_LIMIT_CALL_HISTORY_DEPTH] = next.perfLimitCallHistoryDepth.coerceIn(50, 500)
    }
  }

  suspend fun resetAll() {
    context.sonicDataStore.edit { it.clear() }
  }

  private fun readFromPreferences(prefs: Preferences): SonicSettings {
    val provider = enumOrDefault(prefs[Keys.AI_PROVIDER], AiProviderOption.GEMINI)
    return SonicSettings(
      themeMode = enumOrDefault(prefs[Keys.THEME_MODE], SonicThemeMode.SUPER_AMOLED),
      accentColorArgb = prefs[Keys.ACCENT_COLOR] ?: 0xFF00C853L,
      callButtonColorArgb = prefs[Keys.CALL_BTN_COLOR] ?: 0xFF00C853L,
      declineButtonColorArgb = prefs[Keys.DECLINE_BTN_COLOR] ?: 0xFFD32F2FL,
      keypadButtonSize = enumOrDefault(prefs[Keys.KEYPAD_SIZE], KeypadButtonSize.STANDARD),
      keypadSpacing = enumOrDefault(prefs[Keys.KEYPAD_SPACING], KeypadSpacing.BALANCED),
      numberFont = enumOrDefault(prefs[Keys.NUMBER_FONT], FontChoice.SPACE_GROTESK),
      contactFont = enumOrDefault(prefs[Keys.CONTACT_FONT], FontChoice.PLUS_JAKARTA),
      callDisplayMode = enumOrDefault(prefs[Keys.CALL_DISPLAY_MODE], CallDisplayMode.FULL_SCREEN),
      incomingCallLayout = enumOrDefault(prefs[Keys.INCOMING_LAYOUT], IncomingCallLayout.FULL_SCREEN),
      ongoingCallLayout = enumOrDefault(prefs[Keys.ONGOING_LAYOUT], OngoingCallLayout.EXPANDED_CARD),
      floatingCallPillEnabled = prefs[Keys.FLOATING_PILL] ?: true,
      dynamicIslandCompactDefault = prefs[Keys.DYNAMIC_ISLAND_COMPACT_DEFAULT] ?: true,
      avatarShape = enumOrDefault(prefs[Keys.AVATAR_SHAPE], AvatarShapeOption.CIRCLE),
      navLayout = enumOrDefault(prefs[Keys.NAV_LAYOUT], NavLayoutOption.BOTTOM_BAR),
      iconStyle = enumOrDefault(prefs[Keys.ICON_STYLE], IconStyleOption.ROUNDED_MINIMAL),
      animationSpeed = enumOrDefault(prefs[Keys.ANIMATION_SPEED], AnimationSpeedOption.SNAPPY),
      answerGestureMode = enumOrDefault(prefs[Keys.ANSWER_GESTURE], AnswerGestureMode.SWIPE),
      declineGestureMode = enumOrDefault(prefs[Keys.DECLINE_GESTURE], DeclineGestureMode.SWIPE),
      gestureSensitivity = prefs[Keys.GESTURE_SENSITIVITY] ?: 0.72f,
      preventBackgroundDismiss = prefs[Keys.PREVENT_BG_DISMISS] ?: true,
      lockControlsInGame = prefs[Keys.LOCK_IN_GAME] ?: true,
      lowRamMode = prefs[Keys.LOW_RAM_MODE] ?: false,
      flipToSilence = prefs[Keys.FLIP_TO_SILENCE] ?: true,
      silenceRingerOnScreenOff = prefs[Keys.SILENCE_RINGER_SCREEN_OFF] ?: true,
      silenceRingerOnButtonPress = prefs[Keys.SILENCE_RINGER_BUTTON_PRESS] ?: true,
      smartCallScreening = prefs[Keys.SMART_SCREENING] ?: false,
      externalLookupEnabled = prefs[Keys.EXTERNAL_LOOKUP] ?: true,
      externalLookupUrlTemplate = prefs[Keys.EXTERNAL_URL_TEMPLATE] ?: "",
      dualSimMode = enumOrDefault(prefs[Keys.DUAL_SIM_MODE], DualSimMode.ASK_EVERY_TIME),
      sim1Label = prefs[Keys.SIM1_LABEL] ?: "SIM 1",
      sim2Label = prefs[Keys.SIM2_LABEL] ?: "SIM 2",
      sim1ColorArgb = prefs[Keys.SIM1_COLOR] ?: 0xFF00C853L,
      sim2ColorArgb = prefs[Keys.SIM2_COLOR] ?: 0xFF42A5F5L,
      lastUsedSimSlot = prefs[Keys.LAST_USED_SIM] ?: 0,
      vibrationPattern = enumOrDefault(prefs[Keys.VIBRATION_PATTERN], VibrationPatternOption.STANDARD),
      highImportanceCallNotifications = prefs[Keys.HIGH_IMPORTANCE_NOTIF] ?: true,
      recordingQuality = enumOrDefault(prefs[Keys.RECORDING_QUALITY], RecordingQualityOption.STANDARD_AAC),
      callRecordingEnabled = prefs[Keys.CALL_RECORDING_ENABLED] ?: true,
      autoRecordAllCalls = prefs[Keys.AUTO_RECORD_ALL_CALLS] ?: false,
      recordingConsentBanner = prefs[Keys.RECORDING_CONSENT_BANNER] ?: true,
      physicalButtonsEnabled = prefs[Keys.PHYSICAL_BUTTONS_ENABLED] ?: true,
      longPressDurationMs = (prefs[Keys.LONG_PRESS_DURATION_MS] ?: 650).coerceIn(350, 1200),
      rejectWithSmsTemplate = prefs[Keys.REJECT_SMS_TEMPLATE]
        ?: "In a call right now, I'll call you back soon.",
      physicalButtonMappings = PhysicalButtonDefaults.decodeMappings(prefs[Keys.PHYSICAL_BUTTON_MAPPINGS]),
      callWallpaper = enumOrDefault(prefs[Keys.CALL_WALLPAPER], CallWallpaperOption.PURE_BLACK),
      wakeScreenForCalls = prefs[Keys.WAKE_SCREEN] ?: true,
      customRingtoneUri = prefs[Keys.CUSTOM_RINGTONE_URI] ?: "",
      customRingtoneTitle = prefs[Keys.CUSTOM_RINGTONE_TITLE] ?: "System Default",
      groupRingtoneUri = prefs[Keys.GROUP_RINGTONE_URI] ?: "",
      groupRingtoneTitle = prefs[Keys.GROUP_RINGTONE_TITLE] ?: "Same as Default",
      hapticDialPad = prefs[Keys.HAPTIC_DIALPAD] ?: true,
      savedPlaybackRecordingId = prefs[Keys.SAVED_PLAYBACK_ID] ?: -1L,
      savedPlaybackPositionMs = (prefs[Keys.SAVED_PLAYBACK_POS_MS] ?: 0).coerceAtLeast(0),
      savedPlaybackSpeed = (prefs[Keys.SAVED_PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
      aiEnabled = prefs[Keys.AI_ENABLED] ?: true,
      aiOfflineFallbackEnabled = prefs[Keys.AI_OFFLINE_FALLBACK] ?: true,
      aiProvider = provider,
      aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: provider.defaultBaseUrl,
      aiModel = prefs[Keys.AI_MODEL] ?: provider.defaultModel,
      aiTemperature = (prefs[Keys.AI_TEMPERATURE] ?: 0.3f).coerceIn(0f, 1.5f),
      aiMaxTokens = (prefs[Keys.AI_MAX_TOKENS] ?: 600).coerceIn(100, 4096),
      aiDailyRequestsCount = (prefs[Keys.AI_DAILY_REQUESTS] ?: 0).coerceAtLeast(0),
      aiDailyRequestsDate = prefs[Keys.AI_DAILY_DATE] ?: "",
      aiTotalTokensEstimate = (prefs[Keys.AI_TOTAL_TOKENS] ?: 0L).coerceAtLeast(0L),
      aiDailyRequestLimit = (prefs[Keys.AI_DAILY_LIMIT] ?: 60).coerceIn(5, 500),
      aiPreferredLanguage = enumOrDefault(prefs[Keys.AI_LANGUAGE], AiLanguageOption.AUTO),
      aiFreeOnlyMode = prefs[Keys.AI_FREE_ONLY_MODE] ?: true,
      aiAutoFailoverEnabled = prefs[Keys.AI_AUTO_FAILOVER_ENABLED] ?: true,
      aiCloudflareAccountId = prefs[Keys.AI_CLOUDFLARE_ACCOUNT_ID] ?: "",
      remoteThemeCatalogueUrl = prefs[Keys.REMOTE_THEME_CATALOGUE_URL] ?: "",
      remoteAnimationCatalogueUrl = prefs[Keys.REMOTE_ANIMATION_CATALOGUE_URL] ?: "",
      storeCacheMaxMb = (prefs[Keys.STORE_CACHE_MAX_MB] ?: 32).coerceIn(8, 256),
      twoFingerPinchMinimizeEnabled = prefs[Keys.TWO_FINGER_PINCH_MINIMIZE] ?: true,
      longPressCustomizationEnabled = prefs[Keys.LONG_PRESS_CUSTOMIZATION] ?: true,
      liquidGlassIntensity = (prefs[Keys.LIQUID_GLASS_INTENSITY] ?: 0.85f).coerceIn(0f, 1f),
      voiceHistoryEnabled = prefs[Keys.VOICE_HISTORY_ENABLED] ?: true,
      voiceTtsFeedbackEnabled = prefs[Keys.VOICE_TTS_FEEDBACK_ENABLED] ?: false,
      confirmBeforeExitDialer = prefs[Keys.CONFIRM_BEFORE_EXIT_DIALER] ?: false,
      dialpadSoundEnabled = prefs[Keys.DIALPAD_SOUND_ENABLED] ?: true,
      dialpadShowRecentCalls = prefs[Keys.DIALPAD_SHOW_RECENT_CALLS] ?: true,
      dialpadShowFavouritesStrip = prefs[Keys.DIALPAD_SHOW_FAVOURITES_STRIP] ?: true,
      showContactPhotosInDialpad = prefs[Keys.SHOW_CONTACT_PHOTOS_DIKPAD] ?: true,
      showContactPhotosInRecents = prefs[Keys.SHOW_CONTACT_PHOTOS_RECENTS] ?: true,
      showContactPhotosInCalls = prefs[Keys.SHOW_CONTACT_PHOTOS_CALLS] ?: true,
      sortContactsByFirstName = prefs[Keys.SORT_CONTACTS_FIRST_NAME] ?: true,
      missedCallNotificationsEnabled = prefs[Keys.MISSED_CALL_NOTIFS_ENABLED] ?: true,
      notificationShowCallerId = prefs[Keys.NOTIF_SHOW_CALLER_ID] ?: true,
      notificationPrivacyHideNumberOnLockscreen = prefs[Keys.NOTIF_HIDE_NUMBER_LOCKSCREEN] ?: false,
      gameModeEnabled = prefs[Keys.GAME_MODE_ENABLED] ?: false,
      gameModePauseHeavyAnimations = prefs[Keys.GAME_MODE_PAUSE_HEAVY_ANIMS] ?: true,
      gameModePauseBackgroundAi = prefs[Keys.GAME_MODE_PAUSE_BG_AI] ?: true,
      gameModeLowerImageCache = prefs[Keys.GAME_MODE_LOWER_IMAGE_CACHE] ?: true,
      gameModeDisableGlassBlur = prefs[Keys.GAME_MODE_DISABLE_GLASS_BLUR] ?: true,
      gameModeHideDynamicPillOverlay = prefs[Keys.GAME_MODE_HIDE_DYNAMIC_PILL] ?: false,
      perfReduceMotion = prefs[Keys.PERF_REDUCE_MOTION] ?: false,
      perfDisableShadows = prefs[Keys.PERF_DISABLE_SHADOWS] ?: false,
      perfLimitCallHistoryDepth = (prefs[Keys.PERF_LIMIT_CALL_HISTORY_DEPTH] ?: 250).coerceIn(50, 500)
    )
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw == null) return default
    return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
  }
}
