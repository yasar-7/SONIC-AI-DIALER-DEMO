package com.example.sonicdialer.data.model

import android.telecom.PhoneAccountHandle

enum class SonicThemeMode(val label: String) {
  SUPER_AMOLED("Super AMOLED"),
  CLASSIC_DARK("Classic Dark"),
  LIGHT("Light")
}

enum class KeypadButtonSize(val label: String, val heightDp: Int) {
  COMPACT("Compact", 58),
  STANDARD("Standard", 68),
  LARGE("Large", 78)
}

enum class KeypadSpacing(val label: String, val gapDp: Int) {
  TIGHT("Tight", 6),
  BALANCED("Balanced", 12),
  GENEROUS("Generous", 18)
}

enum class FontChoice(val label: String) {
  PLUS_JAKARTA("Plus Jakarta Sans"),
  INTER("Inter"),
  SPACE_GROTESK("Space Grotesk"),
  JETBRAINS_MONO("JetBrains Mono"),
  OUTFIT("Outfit"),
  SYSTEM("System Default")
}

enum class CallDisplayMode(val label: String, val description: String) {
  FULL_SCREEN("Full-Screen", "Classic edge-to-edge incoming and ongoing call screens"),
  DYNAMIC_ISLAND("Dynamic Island", "Compact floating call pill that keeps games and apps clear")
}

enum class IncomingCallLayout(val label: String, val description: String) {
  COMPACT_FLOATING("Compact Floating", "Game-friendly card that keeps your active app visible"),
  HEADS_UP("Heads-Up Banner", "Minimal top pill banner for quick non-intrusive actions"),
  FULL_SCREEN("Full-Screen", "Classic edge-to-edge incoming call screen")
}

enum class OngoingCallLayout(val label: String) {
  MINIMAL_PILL("Compact Bar"),
  CLASSIC_GRID("Classic Controls"),
  EXPANDED_CARD("Expanded Card")
}

enum class AvatarShapeOption(val label: String) {
  CIRCLE("Circle"),
  SQUIRCLE("Squircle"),
  ROUNDED_SQUARE("Rounded")
}

enum class NavLayoutOption(val label: String) {
  BOTTOM_BAR("Bottom Bar"),
  COMPACT_TOP_TABS("Top Tabs")
}

enum class IconStyleOption(val label: String) {
  ROUNDED_MINIMAL("Minimal"),
  OUTLINED_CLASSIC("Outlined"),
  FILLED_BOLD("Filled")
}

enum class AnimationSpeedOption(val label: String, val durationMs: Int) {
  INSTANT("Instant", 0),
  SNAPPY("Snappy", 150),
  NATURAL("Natural", 260)
}

enum class AnswerGestureMode(val label: String) {
  SWIPE("Swipe to Answer"),
  PRESS_AND_HOLD("Press & Hold"),
  DOUBLE_CONFIRM("Tap + Confirm")
}

enum class DeclineGestureMode(val label: String) {
  SWIPE("Swipe to Decline"),
  PRESS_AND_HOLD("Press & Hold"),
  TAP_CONFIRM("Tap + Confirm")
}

enum class DualSimMode(val label: String) {
  ASK_EVERY_TIME("Ask Every Time"),
  SIM_1("Always SIM 1"),
  SIM_2("Always SIM 2"),
  LAST_USED("Last Used SIM")
}

enum class VibrationPatternOption(val label: String, val timings: LongArray) {
  STANDARD("Standard", longArrayOf(0, 450, 450)),
  HEARTBEAT("Heartbeat", longArrayOf(0, 140, 110, 220, 650)),
  SHORT_PULSE("Short Pulse", longArrayOf(0, 90, 120, 90, 500)),
  SILENT("Off", longArrayOf())
}

enum class RecordingQualityOption(val label: String, val bitRate: Int, val sampleRate: Int) {
  VOICE_OPTIMIZED("Voice Optimized (Low Size)", 48_000, 16_000),
  STANDARD_AAC("Standard AAC", 96_000, 32_000),
  HIGH_AAC("High Clarity AAC", 160_000, 44_100)
}

enum class AiProviderOption(
  val label: String,
  val defaultBaseUrl: String,
  val defaultModel: String,
  val supportsVision: Boolean,
  val supportsFreeTier: Boolean
) {
  GEMINI(
    label = "Google Gemini",
    defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
    defaultModel = "gemini-2.5-flash",
    supportsVision = true,
    supportsFreeTier = true
  ),
  GROQ(
    label = "Groq",
    defaultBaseUrl = "https://api.groq.com/openai/v1",
    defaultModel = "llama-3.3-70b-versatile",
    supportsVision = true,
    supportsFreeTier = true
  ),
  OPENROUTER(
    label = "OpenRouter",
    defaultBaseUrl = "https://openrouter.ai/api/v1",
    defaultModel = "google/gemini-2.0-flash-exp:free",
    supportsVision = true,
    supportsFreeTier = true
  ),
  CLOUDFLARE_WORKERS_AI(
    label = "Cloudflare Workers AI",
    defaultBaseUrl = "https://api.cloudflare.com/client/v4/accounts",
    defaultModel = "@cf/meta/llama-3.1-8b-instruct",
    supportsVision = true,
    supportsFreeTier = true
  ),
  OPENAI_COMPATIBLE(
    label = "OpenAI-Compatible",
    defaultBaseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o-mini",
    supportsVision = true,
    supportsFreeTier = false
  ),
  CUSTOM(
    label = "Custom Endpoint",
    defaultBaseUrl = "",
    defaultModel = "custom-model",
    supportsVision = true,
    supportsFreeTier = false
  )
}

enum class AiLanguageOption(val label: String) {
  AUTO("Auto (EN / TA / Tanglish)"),
  ENGLISH("English"),
  TAMIL("தமிழ் (Tamil)"),
  TANGLISH("Tanglish")
}

enum class PhysicalButton(
  val label: String,
  val isSupportedByAndroid: Boolean,
  val supportNote: String
) {
  VOLUME_UP(
    label = "Volume Up",
    isSupportedByAndroid = true,
    supportNote = "Supported while Sonic AI Dialer or the call screen is visible."
  ),
  VOLUME_DOWN(
    label = "Volume Down",
    isSupportedByAndroid = true,
    supportNote = "Supported while Sonic AI Dialer or the call screen is visible."
  ),
  POWER(
    label = "Power Button",
    isSupportedByAndroid = false,
    supportNote = "Android OS forbids intercepting KEYCODE_POWER directly; Sonic AI Dialer listens for screen-off while ringing to silence alerts via TelecomManager."
  )
}

enum class ButtonPressType(val label: String) {
  SINGLE_PRESS("Single Press"),
  DOUBLE_PRESS("Double Press"),
  TRIPLE_PRESS("Triple Press"),
  LONG_PRESS("Long Press")
}

enum class PhysicalButtonAction(val label: String, val category: String) {
  ANSWER_CALL("Answer Incoming Call", "Call Actions"),
  DECLINE_CALL("Decline Incoming Call", "Call Actions"),
  END_CALL("End Active Call", "Call Actions"),
  TOGGLE_MUTE("Mute / Unmute Microphone", "Call Actions"),
  TOGGLE_SPEAKER("Speaker On / Off", "Call Actions"),
  REJECT_WITH_SMS("Reject with Quick SMS", "Call Actions"),
  SILENCE_RINGER("Silence Ring & Vibration", "Call Actions"),
  OPEN_FULL_CALL_SCREEN("Open Full Call Screen", "Interface Actions"),
  EXPAND_DYNAMIC_ISLAND("Expand Dynamic Island Popup", "Interface Actions"),
  COLLAPSE_DYNAMIC_ISLAND("Collapse Dynamic Island Popup", "Interface Actions"),
  OPEN_DIALPAD("Open / Toggle Dial Pad", "Interface Actions"),
  TOGGLE_CALL_INTERFACE("Toggle Call Interface", "Interface Actions"),
  TOGGLE_CALL_CONTROLS("Show / Hide Call Controls", "Interface Actions"),
  NO_ACTION("No Action", "Other"),
  RESTORE_DEFAULT_BEHAVIOR("System Volume Default", "Other")
}

object PhysicalButtonDefaults {
  fun defaultMappings(): Map<String, PhysicalButtonAction> = mapOf(
    mappingKey(PhysicalButton.VOLUME_UP, ButtonPressType.SINGLE_PRESS) to PhysicalButtonAction.ANSWER_CALL,
    mappingKey(PhysicalButton.VOLUME_DOWN, ButtonPressType.SINGLE_PRESS) to PhysicalButtonAction.DECLINE_CALL,
    mappingKey(PhysicalButton.VOLUME_UP, ButtonPressType.DOUBLE_PRESS) to PhysicalButtonAction.TOGGLE_SPEAKER,
    mappingKey(PhysicalButton.VOLUME_DOWN, ButtonPressType.LONG_PRESS) to PhysicalButtonAction.TOGGLE_MUTE,
    mappingKey(PhysicalButton.VOLUME_UP, ButtonPressType.TRIPLE_PRESS) to PhysicalButtonAction.EXPAND_DYNAMIC_ISLAND
  )

  fun mappingKey(button: PhysicalButton, pressType: ButtonPressType): String =
    "${button.name}:${pressType.name}"

  fun encodeMappings(map: Map<String, PhysicalButtonAction>): String =
    map.entries.joinToString(";") { "${it.key}=${it.value.name}" }

  fun decodeMappings(raw: String?): Map<String, PhysicalButtonAction> {
    if (raw.isNullOrBlank()) return defaultMappings()
    val parsed = LinkedHashMap<String, PhysicalButtonAction>()
    raw.split(";").forEach { entry ->
      val parts = entry.split("=")
      if (parts.size == 2) {
        val action = runCatching { PhysicalButtonAction.valueOf(parts[1]) }.getOrNull()
        if (action != null && parts[0].contains(":")) {
          parsed[parts[0]] = action
        }
      }
    }
    return parsed.ifEmpty { defaultMappings() }
  }
}

enum class CallWallpaperOption(val label: String) {
  PURE_BLACK("Pure AMOLED Black"),
  MINIMAL_CHARCOAL("Minimal Charcoal"),
  SUBTLE_EMERALD_GLOW("Subtle Emerald Tint"),
  CONTACT_PHOTO_DIM("Dimmed Contact Photo")
}

enum class CallerIdSource(val label: String) {
  CONTACTS("Contacts"),
  TRUECALLER("Truecaller"),
  GOOGLE_CARRIER("Google / Carrier ID"),
  EXTERNAL_LOOKUP("External Lookup"),
  UNKNOWN("Unknown")
}

enum class SpamStatus(val label: String) {
  CLEAN("Verified / Known"),
  UNKNOWN("Unknown"),
  SUSPICIOUS("Suspicious"),
  REPORTED_SPAM("Reported Spam"),
  BLOCKED("Blocked")
}

enum class BlockRuleType(val label: String) {
  EXACT_NUMBER("Exact Number"),
  SERIES_PREFIX("Number Series / Prefix"),
  CONTAINS("Contains Digits"),
  COUNTRY_CODE("Country Code"),
  NAME_MATCH("Caller Name")
}

enum class CallLogFilter(val label: String) {
  ALL("All"),
  INCOMING("Incoming"),
  OUTGOING("Outgoing"),
  MISSED("Missed"),
  REJECTED("Rejected"),
  BLOCKED("Blocked")
}

data class ContactPhotoCustomization(
  val customPhotoPath: String = "",
  val shape: AvatarShapeOption = AvatarShapeOption.CIRCLE,
  val zoom: Float = 1.0f,
  val offsetX: Float = 0.0f,
  val offsetY: Float = 0.0f,
  val cornerRadiusDp: Int = 14
) {
  val hasCustomPhoto: Boolean get() = customPhotoPath.isNotBlank()
}

data class SonicSettings(
  val themeMode: SonicThemeMode = SonicThemeMode.SUPER_AMOLED,
  val accentColorArgb: Long = 0xFF00C853L,
  val callButtonColorArgb: Long = 0xFF00C853L,
  val declineButtonColorArgb: Long = 0xFFD32F2FL,
  val keypadButtonSize: KeypadButtonSize = KeypadButtonSize.STANDARD,
  val keypadSpacing: KeypadSpacing = KeypadSpacing.BALANCED,
  val numberFont: FontChoice = FontChoice.SPACE_GROTESK,
  val contactFont: FontChoice = FontChoice.PLUS_JAKARTA,
  val callDisplayMode: CallDisplayMode = CallDisplayMode.FULL_SCREEN,
  val incomingCallLayout: IncomingCallLayout = IncomingCallLayout.FULL_SCREEN,
  val ongoingCallLayout: OngoingCallLayout = OngoingCallLayout.EXPANDED_CARD,
  val floatingCallPillEnabled: Boolean = true,
  val dynamicIslandCompactDefault: Boolean = true,
  val avatarShape: AvatarShapeOption = AvatarShapeOption.CIRCLE,
  val navLayout: NavLayoutOption = NavLayoutOption.BOTTOM_BAR,
  val iconStyle: IconStyleOption = IconStyleOption.ROUNDED_MINIMAL,
  val animationSpeed: AnimationSpeedOption = AnimationSpeedOption.SNAPPY,
  val answerGestureMode: AnswerGestureMode = AnswerGestureMode.SWIPE,
  val declineGestureMode: DeclineGestureMode = DeclineGestureMode.SWIPE,
  val gestureSensitivity: Float = 0.72f,
  val preventBackgroundDismiss: Boolean = true,
  val lockControlsInGame: Boolean = true,
  val lowRamMode: Boolean = false,
  val flipToSilence: Boolean = true,
  val silenceRingerOnScreenOff: Boolean = true,
  val silenceRingerOnButtonPress: Boolean = true,
  val smartCallScreening: Boolean = false,
  val externalLookupEnabled: Boolean = true,
  val externalLookupUrlTemplate: String = "",
  val dualSimMode: DualSimMode = DualSimMode.ASK_EVERY_TIME,
  val sim1Label: String = "SIM 1",
  val sim2Label: String = "SIM 2",
  val sim1ColorArgb: Long = 0xFF00C853L,
  val sim2ColorArgb: Long = 0xFF42A5F5L,
  val lastUsedSimSlot: Int = 0,
  val vibrationPattern: VibrationPatternOption = VibrationPatternOption.STANDARD,
  val highImportanceCallNotifications: Boolean = true,
  val recordingQuality: RecordingQualityOption = RecordingQualityOption.STANDARD_AAC,
  val callRecordingEnabled: Boolean = true,
  val autoRecordAllCalls: Boolean = false,
  val recordingConsentBanner: Boolean = true,
  val physicalButtonsEnabled: Boolean = true,
  val longPressDurationMs: Int = 650,
  val rejectWithSmsTemplate: String = "In a call right now, I'll call you back soon.",
  val physicalButtonMappings: Map<String, PhysicalButtonAction> = PhysicalButtonDefaults.defaultMappings(),
  val callWallpaper: CallWallpaperOption = CallWallpaperOption.PURE_BLACK,
  val wakeScreenForCalls: Boolean = true,
  val customRingtoneUri: String = "",
  val customRingtoneTitle: String = "System Default",
  val groupRingtoneUri: String = "",
  val groupRingtoneTitle: String = "Same as Default",
  val hapticDialPad: Boolean = true,
  val savedPlaybackRecordingId: Long = -1L,
  val savedPlaybackPositionMs: Int = 0,
  val savedPlaybackSpeed: Float = 1.0f,
  val aiEnabled: Boolean = true,
  val aiOfflineFallbackEnabled: Boolean = true,
  val aiProvider: AiProviderOption = AiProviderOption.GEMINI,
  val aiBaseUrl: String = AiProviderOption.GEMINI.defaultBaseUrl,
  val aiModel: String = AiProviderOption.GEMINI.defaultModel,
  val aiTemperature: Float = 0.3f,
  val aiMaxTokens: Int = 600,
  val aiDailyRequestsCount: Int = 0,
  val aiDailyRequestsDate: String = "",
  val aiTotalTokensEstimate: Long = 0L,
  val aiDailyRequestLimit: Int = 60,
  val aiPreferredLanguage: AiLanguageOption = AiLanguageOption.AUTO,
  val aiFreeOnlyMode: Boolean = true,
  val aiAutoFailoverEnabled: Boolean = true,
  val aiCloudflareAccountId: String = "",
  val remoteThemeCatalogueUrl: String = "",
  val remoteAnimationCatalogueUrl: String = "",
  val storeCacheMaxMb: Int = 32,
  val twoFingerPinchMinimizeEnabled: Boolean = true,
  val longPressCustomizationEnabled: Boolean = true,
  val liquidGlassIntensity: Float = 0.85f,
  val voiceHistoryEnabled: Boolean = true,
  val voiceTtsFeedbackEnabled: Boolean = false,
  val confirmBeforeExitDialer: Boolean = false,
  val dialpadSoundEnabled: Boolean = true,
  val dialpadShowRecentCalls: Boolean = true,
  val dialpadShowFavouritesStrip: Boolean = true,
  val showContactPhotosInDialpad: Boolean = true,
  val showContactPhotosInRecents: Boolean = true,
  val showContactPhotosInCalls: Boolean = true,
  val sortContactsByFirstName: Boolean = true,
  val missedCallNotificationsEnabled: Boolean = true,
  val notificationShowCallerId: Boolean = true,
  val notificationPrivacyHideNumberOnLockscreen: Boolean = false,
  val gameModeEnabled: Boolean = false,
  val gameModePauseHeavyAnimations: Boolean = true,
  val gameModePauseBackgroundAi: Boolean = true,
  val gameModeLowerImageCache: Boolean = true,
  val gameModeDisableGlassBlur: Boolean = true,
  val gameModeHideDynamicPillOverlay: Boolean = false,
  val perfReduceMotion: Boolean = false,
  val perfDisableShadows: Boolean = false,
  val perfLimitCallHistoryDepth: Int = 250
)

data class ContactPhoneEntry(
  val number: String,
  val normalizedNumber: String,
  val typeLabel: String
)

data class ContactItem(
  val id: Long,
  val lookupKey: String,
  val displayName: String,
  val photoUri: String?,
  val isStarred: Boolean,
  val phoneNumbers: List<ContactPhoneEntry>,
  val customPhoto: ContactPhotoCustomization? = null
) {
  val primaryNumber: String
    get() = phoneNumbers.firstOrNull()?.number.orEmpty()
}

data class CallLogItem(
  val id: Long,
  val number: String,
  val normalizedNumber: String,
  val cachedName: String?,
  val photoUri: String?,
  val callType: Int,
  val dateMillis: Long,
  val durationSeconds: Long,
  val simSlotIndex: Int?,
  val simDisplayLabel: String?,
  val callerIdSource: CallerIdSource = CallerIdSource.UNKNOWN,
  val spamStatus: SpamStatus = SpamStatus.UNKNOWN,
  val customPhoto: ContactPhotoCustomization? = null
)

data class SimAccountInfo(
  val slotIndex: Int,
  val subscriptionId: Int,
  val displayName: String,
  val carrierName: String,
  val number: String?,
  val colorArgb: Long,
  val phoneAccountHandle: PhoneAccountHandle?
)

data class CallerIdentity(
  val normalizedNumber: String,
  val displayName: String?,
  val businessCategory: String?,
  val source: CallerIdSource,
  val spamStatus: SpamStatus,
  val reportCount: Int = 0,
  val photoUri: String? = null,
  val externalStatusNote: String? = null,
  val confidenceScore: Int = 0,
  val customPhoto: ContactPhotoCustomization? = null
)

data class T9MatchResult(
  val contact: ContactItem,
  val matchedNumber: String,
  val matchScore: Int
)
