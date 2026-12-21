package com.example.sonicdialer.theme

import org.json.JSONArray
import org.json.JSONObject

enum class TextElementId(val label: String, val group: String, val defaultSizeSp: Float, val defaultWeight: Int) {
  CALLER_NAME("Caller Name", "Call Screens", 26f, 700),
  CALLER_NUMBER("Caller Number", "Call Screens", 15f, 400),
  CALL_STATUS("Call Status / Timer", "Call Screens", 13f, 600),
  INCOMING_LABEL("Incoming Call Label", "Call Screens", 14f, 600),
  DIALPAD_NUMBERS("Dial Pad Numbers", "Dial Pad", 28f, 600),
  DIALPAD_LETTERS("Dial Pad Letters", "Dial Pad", 10f, 500),
  BUTTON_LABELS("Action Button Labels", "Controls", 13f, 600),
  HOME_HEADINGS("Home Headings", "App UI", 22f, 700),
  SETTINGS_HEADINGS("Settings Headings", "App UI", 18f, 600),
  NAV_LABELS("Navigation Labels", "App UI", 11f, 600),
  APP_TITLE("App Title & Branding", "App UI", 20f, 700),
  NOTIFICATION_TEXT("Notification Call Text", "Notifications", 14f, 500)
}

enum class TextTransformMode(val label: String) {
  NONE("Normal"),
  UPPERCASE("UPPERCASE"),
  LOWERCASE("lowercase"),
  TITLE("Title Case")
}

enum class ElementTextAlignment(val label: String) {
  START("Left / Start"),
  CENTER("Center"),
  END("Right / End")
}

data class ElementTypographyConfig(
  val elementId: TextElementId,
  val fontId: String = "",
  val weight: Int = elementId.defaultWeight,
  val italic: Boolean = false,
  val sizeSp: Float = elementId.defaultSizeSp,
  val autoFit: Boolean = false,
  val minSizeSp: Float = (elementId.defaultSizeSp * 0.72f).coerceAtLeast(9f),
  val maxSizeSp: Float = (elementId.defaultSizeSp * 1.4f).coerceAtMost(54f),
  val letterSpacingSp: Float = 0f,
  val lineHeightMultiplier: Float = 1.25f,
  val alignment: ElementTextAlignment = ElementTextAlignment.START,
  val textColorArgb: Long? = null,
  val opacity: Float = 1.0f,
  val shadowEnabled: Boolean = false,
  val shadowRadiusDp: Float = 4f,
  val shadowColorArgb: Long = 0x88000000L,
  val outlineEnabled: Boolean = false,
  val outlineWidthDp: Float = 1.5f,
  val outlineColorArgb: Long = 0xFF000000L,
  val textBgColorArgb: Long? = null,
  val textBgAlpha: Float = 0f,
  val transform: TextTransformMode = TextTransformMode.NONE
) {
  companion object {
    fun sanitize(raw: ElementTypographyConfig): ElementTypographyConfig {
      val cleanMin = raw.minSizeSp.coerceIn(8f, 40f)
      val cleanMax = raw.maxSizeSp.coerceIn(cleanMin, 64f)
      return raw.copy(
        fontId = raw.fontId.trim().take(80),
        weight = raw.weight.coerceIn(100, 900),
        sizeSp = raw.sizeSp.coerceIn(8f, 64f),
        minSizeSp = cleanMin,
        maxSizeSp = cleanMax,
        letterSpacingSp = raw.letterSpacingSp.coerceIn(-1.5f, 8f),
        lineHeightMultiplier = raw.lineHeightMultiplier.coerceIn(0.85f, 2.2f),
        opacity = raw.opacity.coerceIn(0.15f, 1.0f),
        shadowRadiusDp = raw.shadowRadiusDp.coerceIn(0f, 18f),
        outlineWidthDp = raw.outlineWidthDp.coerceIn(0.5f, 6f),
        textBgAlpha = raw.textBgAlpha.coerceIn(0f, 1.0f)
      )
    }

    fun applyTransform(text: String, mode: TextTransformMode): String = when (mode) {
      TextTransformMode.NONE -> text
      TextTransformMode.UPPERCASE -> text.uppercase()
      TextTransformMode.LOWERCASE -> text.lowercase()
      TextTransformMode.TITLE -> text.split(" ").joinToString(" ") { token ->
        if (token.isEmpty()) token else token.replaceFirstChar { it.uppercaseChar() }
      }
    }
  }
}

enum class TypographyPresetId(val label: String, val summary: String) {
  PREMIUM("Premium", "Plus Jakarta & Space Grotesk with generous tracking"),
  MINIMAL("Minimal", "Clean Inter weights with crisp hierarchy"),
  AMOLED("AMOLED", "High-contrast white on pure black with Outfit digits"),
  LIQUID_GLASS("Liquid Glass", "Translucent luminous weights with soft shadow"),
  BOLD("Bold", "Heavy punchy display typography across caller & dialpad"),
  MODERN("Modern", "Space Grotesk geometric headings with compact rhythm"),
  CLASSIC("Classic", "Balanced system-familiar dialer proportions"),
  CUSTOM("Custom", "User-customized per-element typography & imported fonts")
}

object TypographyPresets {
  fun build(preset: TypographyPresetId): Map<TextElementId, ElementTypographyConfig> {
    return when (preset) {
      TypographyPresetId.PREMIUM -> mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(TextElementId.CALLER_NAME, fontId = "builtin:PLUS_JAKARTA", weight = 700, sizeSp = 28f, letterSpacingSp = 0.2f),
        TextElementId.DIALPAD_NUMBERS to ElementTypographyConfig(TextElementId.DIALPAD_NUMBERS, fontId = "builtin:SPACE_GROTESK", weight = 600, sizeSp = 29f),
        TextElementId.APP_TITLE to ElementTypographyConfig(TextElementId.APP_TITLE, fontId = "builtin:OUTFIT", weight = 700, sizeSp = 21f, letterSpacingSp = 0.4f)
      )
      TypographyPresetId.MINIMAL -> mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(TextElementId.CALLER_NAME, fontId = "builtin:INTER", weight = 500, sizeSp = 24f),
        TextElementId.DIALPAD_NUMBERS to ElementTypographyConfig(TextElementId.DIALPAD_NUMBERS, fontId = "builtin:INTER", weight = 400, sizeSp = 26f),
        TextElementId.DIALPAD_LETTERS to ElementTypographyConfig(TextElementId.DIALPAD_LETTERS, fontId = "builtin:INTER", weight = 400, sizeSp = 9.5f, letterSpacingSp = 0.8f)
      )
      TypographyPresetId.AMOLED -> mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(TextElementId.CALLER_NAME, fontId = "builtin:OUTFIT", weight = 700, sizeSp = 28f, textColorArgb = 0xFFFFFFFFL),
        TextElementId.DIALPAD_NUMBERS to ElementTypographyConfig(TextElementId.DIALPAD_NUMBERS, fontId = "builtin:OUTFIT", weight = 600, sizeSp = 30f, textColorArgb = 0xFFFFFFFFL),
        TextElementId.CALL_STATUS to ElementTypographyConfig(TextElementId.CALL_STATUS, fontId = "builtin:JETBRAINS_MONO", weight = 600, sizeSp = 13f, textColorArgb = 0xFF00E676L)
      )
      TypographyPresetId.LIQUID_GLASS -> mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(TextElementId.CALLER_NAME, fontId = "builtin:PLUS_JAKARTA", weight = 700, sizeSp = 27f, shadowEnabled = true, shadowRadiusDp = 6f),
        TextElementId.DIALPAD_NUMBERS to ElementTypographyConfig(TextElementId.DIALPAD_NUMBERS, fontId = "builtin:SPACE_GROTESK", weight = 600, sizeSp = 28f, shadowEnabled = true, shadowRadiusDp = 4f),
        TextElementId.INCOMING_LABEL to ElementTypographyConfig(TextElementId.INCOMING_LABEL, fontId = "builtin:SPACE_GROTESK", weight = 600, sizeSp = 13f, letterSpacingSp = 1.1f, transform = TextTransformMode.UPPERCASE)
      )
      TypographyPresetId.BOLD -> TextElementId.entries.associateWith {
        ElementTypographyConfig(it, fontId = "builtin:OUTFIT", weight = 800, sizeSp = (it.defaultSizeSp * 1.12f).coerceAtMost(42f))
      }
      TypographyPresetId.MODERN -> mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(TextElementId.CALLER_NAME, fontId = "builtin:SPACE_GROTESK", weight = 700, sizeSp = 26f, letterSpacingSp = 0.3f),
        TextElementId.HOME_HEADINGS to ElementTypographyConfig(TextElementId.HOME_HEADINGS, fontId = "builtin:SPACE_GROTESK", weight = 700, sizeSp = 22f),
        TextElementId.CALLER_NUMBER to ElementTypographyConfig(TextElementId.CALLER_NUMBER, fontId = "builtin:JETBRAINS_MONO", weight = 500, sizeSp = 15f)
      )
      TypographyPresetId.CLASSIC -> mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(TextElementId.CALLER_NAME, fontId = "builtin:SYSTEM", weight = 600, sizeSp = 24f),
        TextElementId.DIALPAD_NUMBERS to ElementTypographyConfig(TextElementId.DIALPAD_NUMBERS, fontId = "builtin:SYSTEM", weight = 500, sizeSp = 26f)
      )
      TypographyPresetId.CUSTOM -> emptyMap()
    }
  }
}

enum class VisualElementId(val label: String, val defaultW: Float, val defaultH: Float, val defaultX: Float, val defaultY: Float) {
  CALLER_PHOTO("Caller Photo Frame", 104f, 104f, 0f, -150f),
  CALLER_NAME("Caller Name Block", 280f, 48f, 0f, -66f),
  CALLER_NUMBER("Caller Number Block", 240f, 32f, 0f, -28f),
  CALL_STATUS("Call Status / Timer", 180f, 28f, 0f, 6f),
  INCOMING_LABEL("Incoming Call Label", 200f, 28f, 0f, -220f),
  ACCEPT_BUTTON("Accept Call Button", 142f, 60f, 82f, 210f),
  DECLINE_BUTTON("Decline Call Button", 142f, 60f, -82f, 210f),
  DIAL_PAD_GRID("Dial Pad Grid", 320f, 290f, 0f, 70f),
  CALL_BUTTON("Dial Call Button", 120f, 60f, 0f, 240f),
  DELETE_BUTTON("Backspace Button", 56f, 56f, 110f, 240f),
  DYNAMIC_ISLAND("Dynamic Island Pill", 290f, 68f, 0f, -250f),
  NOTIFICATION_BANNER("Notification Card", 320f, 92f, 0f, -210f),
  BACKGROUND_WALLPAPER("Background Wallpaper", 360f, 640f, 0f, 0f)
}

data class VisualElementConfig(
  val id: VisualElementId,
  val xDp: Float = id.defaultX,
  val yDp: Float = id.defaultY,
  val widthDp: Float = id.defaultW,
  val heightDp: Float = id.defaultH,
  val rotationDeg: Float = 0f,
  val marginDp: Float = 0f,
  val paddingDp: Float = 8f,
  val zIndex: Int = if (id == VisualElementId.BACKGROUND_WALLPAPER) -1 else id.ordinal,
  val locked: Boolean = false,
  val visible: Boolean = true,
  val shape: DialpadShapeStyle = if (id == VisualElementId.CALLER_PHOTO) DialpadShapeStyle.CIRCLE else DialpadShapeStyle.SQUIRCLE,
  val cornerRadiusDp: Int = 22,
  val borderWidthDp: Float = 1f,
  val borderColorArgb: Long = 0x3DFFFFFFL,
  val bgColorArgb: Long? = null,
  val alpha: Float = 1.0f,
  val shadowDp: Int = 4,
  val gradientEnabled: Boolean = false,
  val gradientStartArgb: Long = 0xFF1A2A42L,
  val gradientEndArgb: Long = 0xFF0A111DL,
  val blurDp: Float = 0f,
  val bgImage: ImageTransformConfig? = null,
  val iconTintArgb: Long? = null,
  val labelOverride: String = ""
) {
  companion object {
    fun sanitize(raw: VisualElementConfig): VisualElementConfig = raw.copy(
      xDp = raw.xDp.coerceIn(-240f, 240f),
      yDp = raw.yDp.coerceIn(-360f, 360f),
      widthDp = raw.widthDp.coerceIn(36f, 440f),
      heightDp = raw.heightDp.coerceIn(24f, 720f),
      rotationDeg = raw.rotationDeg.coerceIn(-180f, 180f),
      marginDp = raw.marginDp.coerceIn(0f, 40f),
      paddingDp = raw.paddingDp.coerceIn(0f, 32f),
      zIndex = raw.zIndex.coerceIn(-5, 30),
      cornerRadiusDp = raw.cornerRadiusDp.coerceIn(0, 80),
      borderWidthDp = raw.borderWidthDp.coerceIn(0f, 8f),
      alpha = raw.alpha.coerceIn(0.1f, 1.0f),
      shadowDp = raw.shadowDp.coerceIn(0, 24),
      blurDp = raw.blurDp.coerceIn(0f, 30f),
      bgImage = raw.bgImage?.let { ImageTransformConfig.sanitize(it) },
      labelOverride = raw.labelOverride.take(36)
    )
  }
}

enum class DialPadWallpaperPlacement(val label: String) {
  FULL_SCREEN("Behind Full Dialer Screen"),
  DIALPAD_ONLY("Behind Dial Pad Keys Only")
}

data class DialPadDesignConfig(
  val wallpaperPlacement: DialPadWallpaperPlacement = DialPadWallpaperPlacement.DIALPAD_ONLY,
  val wallpaper: ImageTransformConfig? = null,
  val amoledDarken: Float = 0.25f,
  val autoContrastText: Boolean = true,
  val keyShape: DialpadShapeStyle = DialpadShapeStyle.CIRCLE,
  val keyCornerRadiusDp: Int = 28,
  val keyWidthDp: Int = 86,
  val keyHeightDp: Int = 66,
  val keySpacingDp: Int = 12,
  val keyElevationDp: Int = 2,
  val keyBorderWidthDp: Float = 1f,
  val keyBorderColorArgb: Long? = null,
  val keyBgColorArgb: Long? = null,
  val keyAlpha: Float = 0.88f,
  val numberColorArgb: Long? = null,
  val letterColorArgb: Long? = null,
  val callBtnColorArgb: Long? = null,
  val callBtnShape: DialpadShapeStyle = DialpadShapeStyle.PILL,
  val callBtnCornerRadiusDp: Int = 32,
  val callBtnIconTintArgb: Long? = null,
  val deleteBtnColorArgb: Long? = null,
  val deleteBtnIconTintArgb: Long? = null
) {
  companion object {
    fun sanitize(raw: DialPadDesignConfig): DialPadDesignConfig = raw.copy(
      wallpaper = raw.wallpaper?.let { ImageTransformConfig.sanitize(it) },
      amoledDarken = raw.amoledDarken.coerceIn(0f, 0.9f),
      keyCornerRadiusDp = raw.keyCornerRadiusDp.coerceIn(4, 44),
      keyWidthDp = raw.keyWidthDp.coerceIn(52, 120),
      keyHeightDp = raw.keyHeightDp.coerceIn(48, 96),
      keySpacingDp = raw.keySpacingDp.coerceIn(4, 26),
      keyElevationDp = raw.keyElevationDp.coerceIn(0, 16),
      keyBorderWidthDp = raw.keyBorderWidthDp.coerceIn(0f, 5f),
      keyAlpha = raw.keyAlpha.coerceIn(0.2f, 1.0f),
      callBtnCornerRadiusDp = raw.callBtnCornerRadiusDp.coerceIn(6, 44)
    )
  }
}

enum class IncomingCallDisplayMode(val label: String, val description: String) {
  FULL_SCREEN("Full Screen", "Immersive edge-to-edge incoming call presentation"),
  DYNAMIC_ISLAND("Dynamic Island", "Floating liquid-glass pill at the top of screen"),
  NOTIFICATION_STYLE("Notification Style", "Clean compact heads-up call banner")
}

data class IncomingModeProfile(
  val mode: IncomingCallDisplayMode,
  val widthFraction: Float = 0.94f,
  val heightDp: Int = if (mode == IncomingCallDisplayMode.DYNAMIC_ISLAND) 92 else 148,
  val topOffsetDp: Int = if (mode == IncomingCallDisplayMode.DYNAMIC_ISLAND) 16 else 12,
  val cornerRadiusDp: Int = if (mode == IncomingCallDisplayMode.FULL_SCREEN) 0 else 28,
  val marginDp: Int = if (mode == IncomingCallDisplayMode.FULL_SCREEN) 0 else 12,
  val paddingDp: Int = 16,
  val bgColorArgb: Long? = null,
  val accentColorArgb: Long? = null,
  val bgAlpha: Float = 0.92f,
  val blurDp: Float = 16f,
  val showCallerPhoto: Boolean = true,
  val showCallerNumber: Boolean = true,
  val showSimBadge: Boolean = true,
  val showSpamBadge: Boolean = true,
  val showQuickSms: Boolean = true,
  val compactActionsOnly: Boolean = mode == IncomingCallDisplayMode.NOTIFICATION_STYLE,
  val privacyHideNumber: Boolean = false,
  val ringRippleEnabled: Boolean = true,
  val buttonLayoutStyle: String = "SIDE_BY_SIDE"
) {
  companion object {
    fun sanitize(raw: IncomingModeProfile): IncomingModeProfile = raw.copy(
      widthFraction = raw.widthFraction.coerceIn(0.68f, 1.0f),
      heightDp = raw.heightDp.coerceIn(68, 280),
      topOffsetDp = raw.topOffsetDp.coerceIn(4, 220),
      cornerRadiusDp = raw.cornerRadiusDp.coerceIn(0, 44),
      marginDp = raw.marginDp.coerceIn(0, 32),
      paddingDp = raw.paddingDp.coerceIn(6, 28),
      bgAlpha = raw.bgAlpha.coerceIn(0.25f, 1.0f),
      blurDp = raw.blurDp.coerceIn(0f, 30f),
      buttonLayoutStyle = if (raw.buttonLayoutStyle == "STACKED") "STACKED" else "SIDE_BY_SIDE"
    )
  }
}

data class IncomingCallPresentationConfig(
  val activeMode: IncomingCallDisplayMode = IncomingCallDisplayMode.FULL_SCREEN,
  val fullScreen: IncomingModeProfile = IncomingModeProfile(IncomingCallDisplayMode.FULL_SCREEN),
  val dynamicIsland: IncomingModeProfile = IncomingModeProfile(IncomingCallDisplayMode.DYNAMIC_ISLAND),
  val notificationStyle: IncomingModeProfile = IncomingModeProfile(IncomingCallDisplayMode.NOTIFICATION_STYLE)
) {
  fun profileFor(mode: IncomingCallDisplayMode): IncomingModeProfile = when (mode) {
    IncomingCallDisplayMode.FULL_SCREEN -> fullScreen
    IncomingCallDisplayMode.DYNAMIC_ISLAND -> dynamicIsland
    IncomingCallDisplayMode.NOTIFICATION_STYLE -> notificationStyle
  }

  fun withProfile(profile: IncomingModeProfile): IncomingCallPresentationConfig {
    val clean = IncomingModeProfile.sanitize(profile)
    return when (clean.mode) {
      IncomingCallDisplayMode.FULL_SCREEN -> copy(fullScreen = clean)
      IncomingCallDisplayMode.DYNAMIC_ISLAND -> copy(dynamicIsland = clean)
      IncomingCallDisplayMode.NOTIFICATION_STYLE -> copy(notificationStyle = clean)
    }
  }
}

data class AppColorPaletteConfig(
  val overrideActive: Boolean = false,
  val primaryArgb: Long = 0xFF32D74BL,
  val secondaryArgb: Long = 0xFF64D2FFL,
  val accentArgb: Long = 0xFF64D2FFL,
  val backgroundArgb: Long = 0xFF040811L,
  val surfaceArgb: Long = 0xFF101928L,
  val cardArgb: Long = 0xFF1A263BL,
  val textPrimaryArgb: Long = 0xFFF7FAFFL,
  val textSecondaryArgb: Long = 0xFFA6B6CCL,
  val iconArgb: Long = 0xFFF7FAFFL,
  val buttonArgb: Long = 0xFF30D158L,
  val borderArgb: Long = 0xFF2B3A52L,
  val selectedStateArgb: Long = 0xFF64D2FFL,
  val navBarArgb: Long = 0xFF070C14L,
  val statusBarArgb: Long = 0xFF040811L,
  val dialogArgb: Long = 0xFF131D2DL,
  val bottomNavArgb: Long = 0xFF0B1320L,
  val globalOpacity: Float = 1.0f
) {
  companion object {
    fun sanitize(raw: AppColorPaletteConfig): AppColorPaletteConfig = raw.copy(
      globalOpacity = raw.globalOpacity.coerceIn(0.45f, 1.0f)
    )
  }
}

enum class HomeDefaultTab(val route: String, val label: String) {
  DIALER("dialer", "Keypad"),
  RECENTS("recents", "Recents"),
  CONTACTS("contacts", "Contacts"),
  SHIELD("protect", "Shield")
}

enum class HomeSectionId(val label: String, val essential: Boolean) {
  SEARCH_BAR("Search Bar", false),
  SIM_SUMMARY("Dual-SIM Status Pill", false),
  FAVOURITES_STRIP("Speed Dial / Favourites", false),
  QUICK_ACTIONS("Quick Actions Bar", false),
  RECENT_CALLS("Recent Calls List", true),
  DIAL_PAD("Dial Pad Panel", true)
}

data class HomeSectionConfig(
  val id: HomeSectionId,
  val visible: Boolean = true,
  val orderIndex: Int = id.ordinal,
  val heightScale: Float = 1.0f,
  val cornerRadiusDp: Int = 20,
  val cardAlpha: Float = 0.86f,
  val bgColorArgb: Long? = null,
  val offsetXDp: Float = 0f,
  val offsetYDp: Float = 0f,
  val spacingDp: Int = 10,
  val iconSizeDp: Int = 22
) {
  companion object {
    fun sanitize(raw: HomeSectionConfig): HomeSectionConfig = raw.copy(
      visible = if (raw.id.essential) true else raw.visible,
      orderIndex = raw.orderIndex.coerceIn(0, 10),
      heightScale = raw.heightScale.coerceIn(0.75f, 1.5f),
      cornerRadiusDp = raw.cornerRadiusDp.coerceIn(6, 36),
      cardAlpha = raw.cardAlpha.coerceIn(0.35f, 1.0f),
      offsetXDp = raw.offsetXDp.coerceIn(-48f, 48f),
      offsetYDp = raw.offsetYDp.coerceIn(-48f, 48f),
      spacingDp = raw.spacingDp.coerceIn(2, 24),
      iconSizeDp = raw.iconSizeDp.coerceIn(16, 32)
    )
  }
}

data class HomeScreenLayoutConfig(
  val presetName: String = "Balanced Sonic",
  val defaultOpeningTab: HomeDefaultTab = HomeDefaultTab.RECENTS,
  val navStyle: String = "BOTTOM_BAR",
  val showQuickCallAction: Boolean = true,
  val showVoiceAction: Boolean = true,
  val showShieldAction: Boolean = true,
  val showStudioShortcut: Boolean = true,
  val homeBackground: ImageTransformConfig? = null,
  val sections: List<HomeSectionConfig> = defaultSections()
) {
  fun orderedSections(): List<HomeSectionConfig> {
    val existing = sections.associateBy { it.id }
    return HomeSectionId.entries
      .map { id -> HomeSectionConfig.sanitize(existing[id] ?: HomeSectionConfig(id)) }
      .sortedBy { it.orderIndex }
  }

  companion object {
    fun defaultSections(): List<HomeSectionConfig> =
      HomeSectionId.entries.map { HomeSectionConfig(id = it, orderIndex = it.ordinal) }

    fun sanitize(raw: HomeScreenLayoutConfig): HomeScreenLayoutConfig {
      val cleanSections = raw.sections
        .distinctBy { it.id }
        .map { HomeSectionConfig.sanitize(it) }
        .ifEmpty { defaultSections() }
      return raw.copy(
        presetName = raw.presetName.trim().take(36).ifBlank { "Balanced Sonic" },
        navStyle = if (raw.navStyle in listOf("BOTTOM_BAR", "FLOATING_PILL", "TOP_TABS")) raw.navStyle else "BOTTOM_BAR",
        homeBackground = raw.homeBackground?.let { ImageTransformConfig.sanitize(it) },
        sections = cleanSections
      )
    }
  }
}

data class AppLogoBrandingConfig(
  val presetId: String = "sonic_default",
  val customLogoPath: String = "",
  val zoom: Float = 1.0f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val bgColorArgb: Long = 0xFF0A1422L,
  val accentColorArgb: Long = 0xFF00C853L,
  val paddingDp: Int = 8,
  val cornerRadiusDp: Int = 22,
  val showOnSplash: Boolean = true,
  val showInHeader: Boolean = true,
  val brandTitle: String = "SONIC AI DIALER",
  val brandTagline: String = "Intelligent Telecom • Liquid Glass"
) {
  val hasCustomLogo: Boolean get() = customLogoPath.isNotBlank()

  companion object {
    val PRESET_IDS = listOf("sonic_default", "emerald_pulse", "cyber_glass", "minimal_monogram", "custom")

    fun sanitize(raw: AppLogoBrandingConfig): AppLogoBrandingConfig = raw.copy(
      presetId = if (raw.presetId in PRESET_IDS) raw.presetId else "sonic_default",
      customLogoPath = raw.customLogoPath.trim().take(512),
      zoom = raw.zoom.coerceIn(0.6f, 3.0f),
      offsetX = raw.offsetX.coerceIn(-120f, 120f),
      offsetY = raw.offsetY.coerceIn(-120f, 120f),
      paddingDp = raw.paddingDp.coerceIn(0, 24),
      cornerRadiusDp = raw.cornerRadiusDp.coerceIn(0, 40),
      brandTitle = raw.brandTitle.trim().take(32).ifBlank { "SONIC AI DIALER" },
      brandTagline = raw.brandTagline.trim().take(48)
    )
  }
}

enum class AppAppearancePresetId(val label: String) {
  LIQUID_GLASS("Liquid Glass"),
  AMOLED("AMOLED"),
  CLASSIC("Classic"),
  MINIMAL("Minimal"),
  MODERN("Modern"),
  CUSTOM("Custom")
}

data class AppAppearanceConfig(
  val presetId: AppAppearancePresetId = AppAppearancePresetId.LIQUID_GLASS,
  val colorPalette: AppColorPaletteConfig = AppColorPaletteConfig(),
  val homeLayout: HomeScreenLayoutConfig = HomeScreenLayoutConfig(),
  val logoBranding: AppLogoBrandingConfig = AppLogoBrandingConfig()
)

enum class AnimationEventTarget(val label: String) {
  INCOMING_CALL("Incoming Call"),
  OUTGOING_CALL("Outgoing Call"),
  ANSWER_CALL("Answer Call"),
  DECLINE_CALL("Decline Call"),
  DYNAMIC_ISLAND_EXPAND("Dynamic Island Expand"),
  DYNAMIC_ISLAND_COLLAPSE("Dynamic Island Collapse"),
  CALL_SCREEN_OPEN("Call Screen Open"),
  CALL_SCREEN_CLOSE("Call Screen Close")
}

enum class AnimationCurveType(val label: String) {
  LINEAR("Linear"),
  EASE_OUT_CUBIC("Ease Out"),
  EASE_IN_OUT("Ease In-Out"),
  SPRING_OVERSHOOT("Spring Bounce"),
  SPRING_SOFT("Gentle Spring")
}

data class KeyframePoint(
  val fraction: Float,
  val offsetXDp: Float = 0f,
  val offsetYDp: Float = 0f,
  val scaleX: Float = 1.0f,
  val scaleY: Float = 1.0f,
  val rotationDeg: Float = 0f,
  val alpha: Float = 1.0f,
  val cornerRadiusDp: Int = 24
) {
  companion object {
    fun sanitize(raw: KeyframePoint): KeyframePoint = raw.copy(
      fraction = raw.fraction.coerceIn(0f, 1f),
      offsetXDp = raw.offsetXDp.coerceIn(-240f, 240f),
      offsetYDp = raw.offsetYDp.coerceIn(-320f, 320f),
      scaleX = raw.scaleX.coerceIn(0.25f, 2.5f),
      scaleY = raw.scaleY.coerceIn(0.25f, 2.5f),
      rotationDeg = raw.rotationDeg.coerceIn(-360f, 360f),
      alpha = raw.alpha.coerceIn(0f, 1.0f),
      cornerRadiusDp = raw.cornerRadiusDp.coerceIn(0, 64)
    )
  }
}

data class TimelineAnimationConfig(
  val id: String,
  val name: String,
  val targetEvent: AnimationEventTarget,
  val durationMs: Int = 340,
  val delayMs: Int = 0,
  val speedMultiplier: Float = 1.0f,
  val curve: AnimationCurveType = AnimationCurveType.EASE_OUT_CUBIC,
  val repeatCount: Int = 0,
  val targetComponent: VisualElementId? = null,
  val keyframes: List<KeyframePoint> = defaultKeyframesFor(targetEvent)
) {
  fun effectiveDurationMs(): Int =
    (durationMs / speedMultiplier.coerceIn(0.25f, 3.0f)).toInt().coerceIn(80, 4000)

  companion object {
    fun defaultKeyframesFor(event: AnimationEventTarget): List<KeyframePoint> = when (event) {
      AnimationEventTarget.INCOMING_CALL -> listOf(
        KeyframePoint(0f, offsetYDp = 42f, scaleX = 0.92f, scaleY = 0.92f, alpha = 0f, cornerRadiusDp = 32),
        KeyframePoint(0.6f, offsetYDp = -4f, scaleX = 1.02f, scaleY = 1.02f, alpha = 1f, cornerRadiusDp = 26),
        KeyframePoint(1f, offsetYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f, cornerRadiusDp = 24)
      )
      AnimationEventTarget.OUTGOING_CALL -> listOf(
        KeyframePoint(0f, scaleX = 0.94f, scaleY = 0.94f, alpha = 0.2f),
        KeyframePoint(1f, scaleX = 1f, scaleY = 1f, alpha = 1f)
      )
      AnimationEventTarget.ANSWER_CALL -> listOf(
        KeyframePoint(0f, scaleX = 1f, scaleY = 1f, alpha = 1f),
        KeyframePoint(0.5f, scaleX = 1.12f, scaleY = 1.12f, rotationDeg = -6f, alpha = 1f),
        KeyframePoint(1f, scaleX = 1f, scaleY = 1f, rotationDeg = 0f, alpha = 1f)
      )
      AnimationEventTarget.DECLINE_CALL -> listOf(
        KeyframePoint(0f, offsetYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f),
        KeyframePoint(1f, offsetYDp = 36f, scaleX = 0.88f, scaleY = 0.88f, alpha = 0f)
      )
      AnimationEventTarget.DYNAMIC_ISLAND_EXPAND -> listOf(
        KeyframePoint(0f, scaleX = 0.72f, scaleY = 0.78f, alpha = 0.8f, cornerRadiusDp = 34),
        KeyframePoint(1f, scaleX = 1f, scaleY = 1f, alpha = 1f, cornerRadiusDp = 28)
      )
      AnimationEventTarget.DYNAMIC_ISLAND_COLLAPSE -> listOf(
        KeyframePoint(0f, scaleX = 1f, scaleY = 1f, alpha = 1f, cornerRadiusDp = 28),
        KeyframePoint(1f, scaleX = 0.72f, scaleY = 0.78f, alpha = 0.9f, cornerRadiusDp = 34)
      )
      AnimationEventTarget.CALL_SCREEN_OPEN -> listOf(
        KeyframePoint(0f, offsetYDp = 30f, scaleX = 0.96f, scaleY = 0.96f, alpha = 0f),
        KeyframePoint(1f, offsetYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f)
      )
      AnimationEventTarget.CALL_SCREEN_CLOSE -> listOf(
        KeyframePoint(0f, offsetYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f),
        KeyframePoint(1f, offsetYDp = 30f, scaleX = 0.96f, scaleY = 0.96f, alpha = 0f)
      )
    }

    fun sanitize(raw: TimelineAnimationConfig): TimelineAnimationConfig {
      val cleanFrames = raw.keyframes
        .map { KeyframePoint.sanitize(it) }
        .sortedBy { it.fraction }
        .ifEmpty { defaultKeyframesFor(raw.targetEvent) }
      return raw.copy(
        id = raw.id.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "anim_${raw.targetEvent.name.lowercase()}" },
        name = raw.name.trim().take(40).ifBlank { raw.targetEvent.label },
        durationMs = raw.durationMs.coerceIn(80, 3000),
        delayMs = raw.delayMs.coerceIn(0, 1500),
        speedMultiplier = raw.speedMultiplier.coerceIn(0.25f, 3.0f),
        repeatCount = raw.repeatCount.coerceIn(-1, 10),
        keyframes = cleanFrames
      )
    }
  }
}

object SonicStudioSerializer {
  fun typographyToJson(cfg: ElementTypographyConfig): JSONObject = JSONObject().apply {
    put("elementId", cfg.elementId.name)
    put("fontId", cfg.fontId)
    put("weight", cfg.weight)
    put("italic", cfg.italic)
    put("sizeSp", cfg.sizeSp.toDouble())
    put("autoFit", cfg.autoFit)
    put("minSizeSp", cfg.minSizeSp.toDouble())
    put("maxSizeSp", cfg.maxSizeSp.toDouble())
    put("letterSpacingSp", cfg.letterSpacingSp.toDouble())
    put("lineHeightMultiplier", cfg.lineHeightMultiplier.toDouble())
    put("alignment", cfg.alignment.name)
    cfg.textColorArgb?.let { put("textColor", ThemeJsonSerializer.argbToHex(it)) }
    put("opacity", cfg.opacity.toDouble())
    put("shadowEnabled", cfg.shadowEnabled)
    put("shadowRadiusDp", cfg.shadowRadiusDp.toDouble())
    put("shadowColor", ThemeJsonSerializer.argbToHex(cfg.shadowColorArgb))
    put("outlineEnabled", cfg.outlineEnabled)
    put("outlineWidthDp", cfg.outlineWidthDp.toDouble())
    put("outlineColor", ThemeJsonSerializer.argbToHex(cfg.outlineColorArgb))
    cfg.textBgColorArgb?.let { put("textBgColor", ThemeJsonSerializer.argbToHex(it)) }
    put("textBgAlpha", cfg.textBgAlpha.toDouble())
    put("transform", cfg.transform.name)
  }

  fun typographyFromJson(elementId: TextElementId, obj: JSONObject): ElementTypographyConfig {
    val align = runCatching { ElementTextAlignment.valueOf(obj.optString("alignment", ElementTextAlignment.START.name)) }
      .getOrDefault(ElementTextAlignment.START)
    val transform = runCatching { TextTransformMode.valueOf(obj.optString("transform", TextTransformMode.NONE.name)) }
      .getOrDefault(TextTransformMode.NONE)
    return ElementTypographyConfig.sanitize(
      ElementTypographyConfig(
        elementId = elementId,
        fontId = obj.optString("fontId", ""),
        weight = obj.optInt("weight", elementId.defaultWeight),
        italic = obj.optBoolean("italic", false),
        sizeSp = obj.optDouble("sizeSp", elementId.defaultSizeSp.toDouble()).toFloat(),
        autoFit = obj.optBoolean("autoFit", false),
        minSizeSp = obj.optDouble("minSizeSp", (elementId.defaultSizeSp * 0.72f).toDouble()).toFloat(),
        maxSizeSp = obj.optDouble("maxSizeSp", (elementId.defaultSizeSp * 1.4f).toDouble()).toFloat(),
        letterSpacingSp = obj.optDouble("letterSpacingSp", 0.0).toFloat(),
        lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.25).toFloat(),
        alignment = align,
        textColorArgb = obj.optString("textColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFFFFFFFFL) },
        opacity = obj.optDouble("opacity", 1.0).toFloat(),
        shadowEnabled = obj.optBoolean("shadowEnabled", false),
        shadowRadiusDp = obj.optDouble("shadowRadiusDp", 4.0).toFloat(),
        shadowColorArgb = ThemeJsonSerializer.parseHexColor(obj.optString("shadowColor", ""), 0x88000000L),
        outlineEnabled = obj.optBoolean("outlineEnabled", false),
        outlineWidthDp = obj.optDouble("outlineWidthDp", 1.5).toFloat(),
        outlineColorArgb = ThemeJsonSerializer.parseHexColor(obj.optString("outlineColor", ""), 0xFF000000L),
        textBgColorArgb = obj.optString("textBgColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF000000L) },
        textBgAlpha = obj.optDouble("textBgAlpha", 0.0).toFloat(),
        transform = transform
      )
    )
  }

  fun visualElementToJson(cfg: VisualElementConfig): JSONObject = JSONObject().apply {
    put("id", cfg.id.name)
    put("xDp", cfg.xDp.toDouble())
    put("yDp", cfg.yDp.toDouble())
    put("widthDp", cfg.widthDp.toDouble())
    put("heightDp", cfg.heightDp.toDouble())
    put("rotationDeg", cfg.rotationDeg.toDouble())
    put("marginDp", cfg.marginDp.toDouble())
    put("paddingDp", cfg.paddingDp.toDouble())
    put("zIndex", cfg.zIndex)
    put("locked", cfg.locked)
    put("visible", cfg.visible)
    put("shape", cfg.shape.name)
    put("cornerRadiusDp", cfg.cornerRadiusDp)
    put("borderWidthDp", cfg.borderWidthDp.toDouble())
    put("borderColor", ThemeJsonSerializer.argbToHex(cfg.borderColorArgb))
    cfg.bgColorArgb?.let { put("bgColor", ThemeJsonSerializer.argbToHex(it)) }
    put("alpha", cfg.alpha.toDouble())
    put("shadowDp", cfg.shadowDp)
    put("gradientEnabled", cfg.gradientEnabled)
    put("gradientStart", ThemeJsonSerializer.argbToHex(cfg.gradientStartArgb))
    put("gradientEnd", ThemeJsonSerializer.argbToHex(cfg.gradientEndArgb))
    put("blurDp", cfg.blurDp.toDouble())
    cfg.bgImage?.let { put("bgImage", ThemeJsonSerializer.imageTransformToJson(it)) }
    cfg.iconTintArgb?.let { put("iconTint", ThemeJsonSerializer.argbToHex(it)) }
    put("labelOverride", cfg.labelOverride)
  }

  fun visualElementFromJson(id: VisualElementId, obj: JSONObject): VisualElementConfig {
    val shape = runCatching { DialpadShapeStyle.valueOf(obj.optString("shape", DialpadShapeStyle.SQUIRCLE.name)) }
      .getOrDefault(DialpadShapeStyle.SQUIRCLE)
    return VisualElementConfig.sanitize(
      VisualElementConfig(
        id = id,
        xDp = obj.optDouble("xDp", id.defaultX.toDouble()).toFloat(),
        yDp = obj.optDouble("yDp", id.defaultY.toDouble()).toFloat(),
        widthDp = obj.optDouble("widthDp", id.defaultW.toDouble()).toFloat(),
        heightDp = obj.optDouble("heightDp", id.defaultH.toDouble()).toFloat(),
        rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
        marginDp = obj.optDouble("marginDp", 0.0).toFloat(),
        paddingDp = obj.optDouble("paddingDp", 8.0).toFloat(),
        zIndex = obj.optInt("zIndex", id.ordinal),
        locked = obj.optBoolean("locked", false),
        visible = obj.optBoolean("visible", true),
        shape = shape,
        cornerRadiusDp = obj.optInt("cornerRadiusDp", 22),
        borderWidthDp = obj.optDouble("borderWidthDp", 1.0).toFloat(),
        borderColorArgb = ThemeJsonSerializer.parseHexColor(obj.optString("borderColor", ""), 0x3DFFFFFFL),
        bgColorArgb = obj.optString("bgColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF101824L) },
        alpha = obj.optDouble("alpha", 1.0).toFloat(),
        shadowDp = obj.optInt("shadowDp", 4),
        gradientEnabled = obj.optBoolean("gradientEnabled", false),
        gradientStartArgb = ThemeJsonSerializer.parseHexColor(obj.optString("gradientStart", ""), 0xFF1A2A42L),
        gradientEndArgb = ThemeJsonSerializer.parseHexColor(obj.optString("gradientEnd", ""), 0xFF0A111DL),
        blurDp = obj.optDouble("blurDp", 0.0).toFloat(),
        bgImage = ThemeJsonSerializer.imageTransformFromJson(obj.optJSONObject("bgImage")),
        iconTintArgb = obj.optString("iconTint", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFFFFFFFFL) },
        labelOverride = obj.optString("labelOverride", "")
      )
    )
  }

  fun dialPadToJson(cfg: DialPadDesignConfig): JSONObject = JSONObject().apply {
    put("wallpaperPlacement", cfg.wallpaperPlacement.name)
    cfg.wallpaper?.let { put("wallpaper", ThemeJsonSerializer.imageTransformToJson(it)) }
    put("amoledDarken", cfg.amoledDarken.toDouble())
    put("autoContrastText", cfg.autoContrastText)
    put("keyShape", cfg.keyShape.name)
    put("keyCornerRadiusDp", cfg.keyCornerRadiusDp)
    put("keyWidthDp", cfg.keyWidthDp)
    put("keyHeightDp", cfg.keyHeightDp)
    put("keySpacingDp", cfg.keySpacingDp)
    put("keyElevationDp", cfg.keyElevationDp)
    put("keyBorderWidthDp", cfg.keyBorderWidthDp.toDouble())
    cfg.keyBorderColorArgb?.let { put("keyBorderColor", ThemeJsonSerializer.argbToHex(it)) }
    cfg.keyBgColorArgb?.let { put("keyBgColor", ThemeJsonSerializer.argbToHex(it)) }
    put("keyAlpha", cfg.keyAlpha.toDouble())
    cfg.numberColorArgb?.let { put("numberColor", ThemeJsonSerializer.argbToHex(it)) }
    cfg.letterColorArgb?.let { put("letterColor", ThemeJsonSerializer.argbToHex(it)) }
    cfg.callBtnColorArgb?.let { put("callBtnColor", ThemeJsonSerializer.argbToHex(it)) }
    put("callBtnShape", cfg.callBtnShape.name)
    put("callBtnCornerRadiusDp", cfg.callBtnCornerRadiusDp)
    cfg.callBtnIconTintArgb?.let { put("callBtnIconTint", ThemeJsonSerializer.argbToHex(it)) }
    cfg.deleteBtnColorArgb?.let { put("deleteBtnColor", ThemeJsonSerializer.argbToHex(it)) }
    cfg.deleteBtnIconTintArgb?.let { put("deleteBtnIconTint", ThemeJsonSerializer.argbToHex(it)) }
  }

  fun dialPadFromJson(obj: JSONObject?): DialPadDesignConfig {
    if (obj == null) return DialPadDesignConfig()
    val placement = runCatching { DialPadWallpaperPlacement.valueOf(obj.optString("wallpaperPlacement", DialPadWallpaperPlacement.DIALPAD_ONLY.name)) }
      .getOrDefault(DialPadWallpaperPlacement.DIALPAD_ONLY)
    val keyShape = runCatching { DialpadShapeStyle.valueOf(obj.optString("keyShape", DialpadShapeStyle.CIRCLE.name)) }
      .getOrDefault(DialpadShapeStyle.CIRCLE)
    val callShape = runCatching { DialpadShapeStyle.valueOf(obj.optString("callBtnShape", DialpadShapeStyle.PILL.name)) }
      .getOrDefault(DialpadShapeStyle.PILL)
    return DialPadDesignConfig.sanitize(
      DialPadDesignConfig(
        wallpaperPlacement = placement,
        wallpaper = ThemeJsonSerializer.imageTransformFromJson(obj.optJSONObject("wallpaper")),
        amoledDarken = obj.optDouble("amoledDarken", 0.25).toFloat(),
        autoContrastText = obj.optBoolean("autoContrastText", true),
        keyShape = keyShape,
        keyCornerRadiusDp = obj.optInt("keyCornerRadiusDp", 28),
        keyWidthDp = obj.optInt("keyWidthDp", 86),
        keyHeightDp = obj.optInt("keyHeightDp", 66),
        keySpacingDp = obj.optInt("keySpacingDp", 12),
        keyElevationDp = obj.optInt("keyElevationDp", 2),
        keyBorderWidthDp = obj.optDouble("keyBorderWidthDp", 1.0).toFloat(),
        keyBorderColorArgb = obj.optString("keyBorderColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0x33FFFFFFL) },
        keyBgColorArgb = obj.optString("keyBgColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF131D2DL) },
        keyAlpha = obj.optDouble("keyAlpha", 0.88).toFloat(),
        numberColorArgb = obj.optString("numberColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFFFFFFFFL) },
        letterColorArgb = obj.optString("letterColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFFA4B3C8L) },
        callBtnColorArgb = obj.optString("callBtnColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF30D158L) },
        callBtnShape = callShape,
        callBtnCornerRadiusDp = obj.optInt("callBtnCornerRadiusDp", 32),
        callBtnIconTintArgb = obj.optString("callBtnIconTint", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFFFFFFFFL) },
        deleteBtnColorArgb = obj.optString("deleteBtnColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF1C2738L) },
        deleteBtnIconTintArgb = obj.optString("deleteBtnIconTint", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFFFFFFFFL) }
      )
    )
  }

  private fun incomingProfileToJson(p: IncomingModeProfile): JSONObject = JSONObject().apply {
    put("mode", p.mode.name)
    put("widthFraction", p.widthFraction.toDouble())
    put("heightDp", p.heightDp)
    put("topOffsetDp", p.topOffsetDp)
    put("cornerRadiusDp", p.cornerRadiusDp)
    put("marginDp", p.marginDp)
    put("paddingDp", p.paddingDp)
    p.bgColorArgb?.let { put("bgColor", ThemeJsonSerializer.argbToHex(it)) }
    p.accentColorArgb?.let { put("accentColor", ThemeJsonSerializer.argbToHex(it)) }
    put("bgAlpha", p.bgAlpha.toDouble())
    put("blurDp", p.blurDp.toDouble())
    put("showCallerPhoto", p.showCallerPhoto)
    put("showCallerNumber", p.showCallerNumber)
    put("showSimBadge", p.showSimBadge)
    put("showSpamBadge", p.showSpamBadge)
    put("showQuickSms", p.showQuickSms)
    put("compactActionsOnly", p.compactActionsOnly)
    put("privacyHideNumber", p.privacyHideNumber)
    put("ringRippleEnabled", p.ringRippleEnabled)
    put("buttonLayoutStyle", p.buttonLayoutStyle)
  }

  private fun incomingProfileFromJson(mode: IncomingCallDisplayMode, obj: JSONObject?): IncomingModeProfile {
    if (obj == null) return IncomingModeProfile(mode)
    return IncomingModeProfile.sanitize(
      IncomingModeProfile(
        mode = mode,
        widthFraction = obj.optDouble("widthFraction", 0.94).toFloat(),
        heightDp = obj.optInt("heightDp", if (mode == IncomingCallDisplayMode.DYNAMIC_ISLAND) 92 else 148),
        topOffsetDp = obj.optInt("topOffsetDp", 16),
        cornerRadiusDp = obj.optInt("cornerRadiusDp", if (mode == IncomingCallDisplayMode.FULL_SCREEN) 0 else 28),
        marginDp = obj.optInt("marginDp", if (mode == IncomingCallDisplayMode.FULL_SCREEN) 0 else 12),
        paddingDp = obj.optInt("paddingDp", 16),
        bgColorArgb = obj.optString("bgColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF0A101AL) },
        accentColorArgb = obj.optString("accentColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF64D2FFL) },
        bgAlpha = obj.optDouble("bgAlpha", 0.92).toFloat(),
        blurDp = obj.optDouble("blurDp", 16.0).toFloat(),
        showCallerPhoto = obj.optBoolean("showCallerPhoto", true),
        showCallerNumber = obj.optBoolean("showCallerNumber", true),
        showSimBadge = obj.optBoolean("showSimBadge", true),
        showSpamBadge = obj.optBoolean("showSpamBadge", true),
        showQuickSms = obj.optBoolean("showQuickSms", true),
        compactActionsOnly = obj.optBoolean("compactActionsOnly", mode == IncomingCallDisplayMode.NOTIFICATION_STYLE),
        privacyHideNumber = obj.optBoolean("privacyHideNumber", false),
        ringRippleEnabled = obj.optBoolean("ringRippleEnabled", true),
        buttonLayoutStyle = obj.optString("buttonLayoutStyle", "SIDE_BY_SIDE")
      )
    )
  }

  fun incomingPresentationToJson(cfg: IncomingCallPresentationConfig): JSONObject = JSONObject().apply {
    put("activeMode", cfg.activeMode.name)
    put("fullScreen", incomingProfileToJson(cfg.fullScreen))
    put("dynamicIsland", incomingProfileToJson(cfg.dynamicIsland))
    put("notificationStyle", incomingProfileToJson(cfg.notificationStyle))
  }

  fun incomingPresentationFromJson(obj: JSONObject?): IncomingCallPresentationConfig {
    if (obj == null) return IncomingCallPresentationConfig()
    val mode = runCatching { IncomingCallDisplayMode.valueOf(obj.optString("activeMode", IncomingCallDisplayMode.FULL_SCREEN.name)) }
      .getOrDefault(IncomingCallDisplayMode.FULL_SCREEN)
    return IncomingCallPresentationConfig(
      activeMode = mode,
      fullScreen = incomingProfileFromJson(IncomingCallDisplayMode.FULL_SCREEN, obj.optJSONObject("fullScreen")),
      dynamicIsland = incomingProfileFromJson(IncomingCallDisplayMode.DYNAMIC_ISLAND, obj.optJSONObject("dynamicIsland")),
      notificationStyle = incomingProfileFromJson(IncomingCallDisplayMode.NOTIFICATION_STYLE, obj.optJSONObject("notificationStyle"))
    )
  }

  fun appAppearanceToJson(cfg: AppAppearanceConfig): JSONObject = JSONObject().apply {
    put("presetId", cfg.presetId.name)
    put("palette", JSONObject().apply {
      val p = cfg.colorPalette
      put("overrideActive", p.overrideActive)
      put("primary", ThemeJsonSerializer.argbToHex(p.primaryArgb))
      put("secondary", ThemeJsonSerializer.argbToHex(p.secondaryArgb))
      put("accent", ThemeJsonSerializer.argbToHex(p.accentArgb))
      put("background", ThemeJsonSerializer.argbToHex(p.backgroundArgb))
      put("surface", ThemeJsonSerializer.argbToHex(p.surfaceArgb))
      put("card", ThemeJsonSerializer.argbToHex(p.cardArgb))
      put("textPrimary", ThemeJsonSerializer.argbToHex(p.textPrimaryArgb))
      put("textSecondary", ThemeJsonSerializer.argbToHex(p.textSecondaryArgb))
      put("icon", ThemeJsonSerializer.argbToHex(p.iconArgb))
      put("button", ThemeJsonSerializer.argbToHex(p.buttonArgb))
      put("border", ThemeJsonSerializer.argbToHex(p.borderArgb))
      put("selectedState", ThemeJsonSerializer.argbToHex(p.selectedStateArgb))
      put("navBar", ThemeJsonSerializer.argbToHex(p.navBarArgb))
      put("statusBar", ThemeJsonSerializer.argbToHex(p.statusBarArgb))
      put("dialog", ThemeJsonSerializer.argbToHex(p.dialogArgb))
      put("bottomNav", ThemeJsonSerializer.argbToHex(p.bottomNavArgb))
      put("globalOpacity", p.globalOpacity.toDouble())
    })
    put("homeLayout", JSONObject().apply {
      val h = cfg.homeLayout
      put("presetName", h.presetName)
      put("defaultOpeningTab", h.defaultOpeningTab.name)
      put("navStyle", h.navStyle)
      put("showQuickCallAction", h.showQuickCallAction)
      put("showVoiceAction", h.showVoiceAction)
      put("showShieldAction", h.showShieldAction)
      put("showStudioShortcut", h.showStudioShortcut)
      h.homeBackground?.let { put("homeBackground", ThemeJsonSerializer.imageTransformToJson(it)) }
      val arr = JSONArray()
      h.orderedSections().forEach { s ->
        arr.put(JSONObject().apply {
          put("id", s.id.name)
          put("visible", s.visible)
          put("orderIndex", s.orderIndex)
          put("heightScale", s.heightScale.toDouble())
          put("cornerRadiusDp", s.cornerRadiusDp)
          put("cardAlpha", s.cardAlpha.toDouble())
          s.bgColorArgb?.let { put("bgColor", ThemeJsonSerializer.argbToHex(it)) }
          put("offsetXDp", s.offsetXDp.toDouble())
          put("offsetYDp", s.offsetYDp.toDouble())
          put("spacingDp", s.spacingDp)
          put("iconSizeDp", s.iconSizeDp)
        })
      }
      put("sections", arr)
    })
    put("logoBranding", JSONObject().apply {
      val l = cfg.logoBranding
      put("presetId", l.presetId)
      put("customLogoPath", l.customLogoPath)
      put("zoom", l.zoom.toDouble())
      put("offsetX", l.offsetX.toDouble())
      put("offsetY", l.offsetY.toDouble())
      put("bgColor", ThemeJsonSerializer.argbToHex(l.bgColorArgb))
      put("accentColor", ThemeJsonSerializer.argbToHex(l.accentColorArgb))
      put("paddingDp", l.paddingDp)
      put("cornerRadiusDp", l.cornerRadiusDp)
      put("showOnSplash", l.showOnSplash)
      put("showInHeader", l.showInHeader)
      put("brandTitle", l.brandTitle)
      put("brandTagline", l.brandTagline)
    })
  }

  fun appAppearanceFromJson(obj: JSONObject?): AppAppearanceConfig {
    if (obj == null) return AppAppearanceConfig()
    val preset = runCatching { AppAppearancePresetId.valueOf(obj.optString("presetId", AppAppearancePresetId.LIQUID_GLASS.name)) }
      .getOrDefault(AppAppearancePresetId.LIQUID_GLASS)
    val pObj = obj.optJSONObject("palette")
    val defP = AppColorPaletteConfig()
    val palette = if (pObj == null) defP else AppColorPaletteConfig.sanitize(
      AppColorPaletteConfig(
        overrideActive = pObj.optBoolean("overrideActive", false),
        primaryArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("primary", ""), defP.primaryArgb),
        secondaryArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("secondary", ""), defP.secondaryArgb),
        accentArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("accent", ""), defP.accentArgb),
        backgroundArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("background", ""), defP.backgroundArgb),
        surfaceArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("surface", ""), defP.surfaceArgb),
        cardArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("card", ""), defP.cardArgb),
        textPrimaryArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("textPrimary", ""), defP.textPrimaryArgb),
        textSecondaryArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("textSecondary", ""), defP.textSecondaryArgb),
        iconArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("icon", ""), defP.iconArgb),
        buttonArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("button", ""), defP.buttonArgb),
        borderArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("border", ""), defP.borderArgb),
        selectedStateArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("selectedState", ""), defP.selectedStateArgb),
        navBarArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("navBar", ""), defP.navBarArgb),
        statusBarArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("statusBar", ""), defP.statusBarArgb),
        dialogArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("dialog", ""), defP.dialogArgb),
        bottomNavArgb = ThemeJsonSerializer.parseHexColor(pObj.optString("bottomNav", ""), defP.bottomNavArgb),
        globalOpacity = pObj.optDouble("globalOpacity", 1.0).toFloat()
      )
    )
    val hObj = obj.optJSONObject("homeLayout")
    val homeLayout = if (hObj == null) HomeScreenLayoutConfig() else {
      val sArr = hObj.optJSONArray("sections")
      val parsedSections = buildList {
        if (sArr != null) {
          for (i in 0 until sArr.length()) {
            val sObj = sArr.optJSONObject(i) ?: continue
            val sId = runCatching { HomeSectionId.valueOf(sObj.optString("id", "")) }.getOrNull() ?: continue
            add(
              HomeSectionConfig(
                id = sId,
                visible = sObj.optBoolean("visible", true),
                orderIndex = sObj.optInt("orderIndex", sId.ordinal),
                heightScale = sObj.optDouble("heightScale", 1.0).toFloat(),
                cornerRadiusDp = sObj.optInt("cornerRadiusDp", 20),
                cardAlpha = sObj.optDouble("cardAlpha", 0.86).toFloat(),
                bgColorArgb = sObj.optString("bgColor", "").takeIf { it.isNotBlank() }?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF101824L) },
                offsetXDp = sObj.optDouble("offsetXDp", 0.0).toFloat(),
                offsetYDp = sObj.optDouble("offsetYDp", 0.0).toFloat(),
                spacingDp = sObj.optInt("spacingDp", 10),
                iconSizeDp = sObj.optInt("iconSizeDp", 22)
              )
            )
          }
        }
      }
      HomeScreenLayoutConfig.sanitize(
        HomeScreenLayoutConfig(
          presetName = hObj.optString("presetName", "Balanced Sonic"),
          defaultOpeningTab = runCatching { HomeDefaultTab.valueOf(hObj.optString("defaultOpeningTab", HomeDefaultTab.RECENTS.name)) }.getOrDefault(HomeDefaultTab.RECENTS),
          navStyle = hObj.optString("navStyle", "BOTTOM_BAR"),
          showQuickCallAction = hObj.optBoolean("showQuickCallAction", true),
          showVoiceAction = hObj.optBoolean("showVoiceAction", true),
          showShieldAction = hObj.optBoolean("showShieldAction", true),
          showStudioShortcut = hObj.optBoolean("showStudioShortcut", true),
          homeBackground = ThemeJsonSerializer.imageTransformFromJson(hObj.optJSONObject("homeBackground")),
          sections = parsedSections.ifEmpty { HomeScreenLayoutConfig.defaultSections() }
        )
      )
    }
    val lObj = obj.optJSONObject("logoBranding")
    val defL = AppLogoBrandingConfig()
    val logo = if (lObj == null) defL else AppLogoBrandingConfig.sanitize(
      AppLogoBrandingConfig(
        presetId = lObj.optString("presetId", defL.presetId),
        customLogoPath = lObj.optString("customLogoPath", ""),
        zoom = lObj.optDouble("zoom", 1.0).toFloat(),
        offsetX = lObj.optDouble("offsetX", 0.0).toFloat(),
        offsetY = lObj.optDouble("offsetY", 0.0).toFloat(),
        bgColorArgb = ThemeJsonSerializer.parseHexColor(lObj.optString("bgColor", ""), defL.bgColorArgb),
        accentColorArgb = ThemeJsonSerializer.parseHexColor(lObj.optString("accentColor", ""), defL.accentColorArgb),
        paddingDp = lObj.optInt("paddingDp", defL.paddingDp),
        cornerRadiusDp = lObj.optInt("cornerRadiusDp", defL.cornerRadiusDp),
        showOnSplash = lObj.optBoolean("showOnSplash", true),
        showInHeader = lObj.optBoolean("showInHeader", true),
        brandTitle = lObj.optString("brandTitle", defL.brandTitle),
        brandTagline = lObj.optString("brandTagline", defL.brandTagline)
      )
    )
    return AppAppearanceConfig(
      presetId = preset,
      colorPalette = palette,
      homeLayout = homeLayout,
      logoBranding = logo
    )
  }

  fun timelineToJson(cfg: TimelineAnimationConfig): JSONObject = JSONObject().apply {
    put("id", cfg.id)
    put("name", cfg.name)
    put("targetEvent", cfg.targetEvent.name)
    put("durationMs", cfg.durationMs)
    put("delayMs", cfg.delayMs)
    put("speedMultiplier", cfg.speedMultiplier.toDouble())
    put("curve", cfg.curve.name)
    put("repeatCount", cfg.repeatCount)
    cfg.targetComponent?.let { put("targetComponent", it.name) }
    val arr = JSONArray()
    cfg.keyframes.forEach { kf ->
      arr.put(JSONObject().apply {
        put("fraction", kf.fraction.toDouble())
        put("offsetXDp", kf.offsetXDp.toDouble())
        put("offsetYDp", kf.offsetYDp.toDouble())
        put("scaleX", kf.scaleX.toDouble())
        put("scaleY", kf.scaleY.toDouble())
        put("rotationDeg", kf.rotationDeg.toDouble())
        put("alpha", kf.alpha.toDouble())
        put("cornerRadiusDp", kf.cornerRadiusDp)
      })
    }
    put("keyframes", arr)
  }

  fun timelineFromJson(obj: JSONObject): TimelineAnimationConfig? {
    val event = runCatching { AnimationEventTarget.valueOf(obj.optString("targetEvent", "")) }.getOrNull() ?: return null
    val curve = runCatching { AnimationCurveType.valueOf(obj.optString("curve", AnimationCurveType.EASE_OUT_CUBIC.name)) }
      .getOrDefault(AnimationCurveType.EASE_OUT_CUBIC)
    val targetComp = obj.optString("targetComponent", "").takeIf { it.isNotBlank() }?.let {
      runCatching { VisualElementId.valueOf(it) }.getOrNull()
    }
    val kArr = obj.optJSONArray("keyframes")
    val frames = buildList {
      if (kArr != null) {
        for (i in 0 until kArr.length()) {
          val f = kArr.optJSONObject(i) ?: continue
          add(
            KeyframePoint(
              fraction = f.optDouble("fraction", 0.0).toFloat(),
              offsetXDp = f.optDouble("offsetXDp", 0.0).toFloat(),
              offsetYDp = f.optDouble("offsetYDp", 0.0).toFloat(),
              scaleX = f.optDouble("scaleX", 1.0).toFloat(),
              scaleY = f.optDouble("scaleY", 1.0).toFloat(),
              rotationDeg = f.optDouble("rotationDeg", 0.0).toFloat(),
              alpha = f.optDouble("alpha", 1.0).toFloat(),
              cornerRadiusDp = f.optInt("cornerRadiusDp", 24)
            )
          )
        }
      }
    }
    return TimelineAnimationConfig.sanitize(
      TimelineAnimationConfig(
        id = obj.optString("id", "anim_${event.name.lowercase()}"),
        name = obj.optString("name", event.label),
        targetEvent = event,
        durationMs = obj.optInt("durationMs", 340),
        delayMs = obj.optInt("delayMs", 0),
        speedMultiplier = obj.optDouble("speedMultiplier", 1.0).toFloat(),
        curve = curve,
        repeatCount = obj.optInt("repeatCount", 0),
        targetComponent = targetComp,
        keyframes = frames
      )
    )
  }
}
