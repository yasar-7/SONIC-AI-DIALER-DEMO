package com.example.sonicdialer.theme

import org.json.JSONArray
import org.json.JSONObject

enum class DialpadShapeStyle(val label: String) {
  CIRCLE("Circle"),
  SQUIRCLE("Rounded Square"),
  PILL("Soft Pill"),
  OVAL("Oval"),
  CUSTOM("Custom Radius")
}

enum class ButtonContentPosition(val label: String) {
  CENTER("Center"),
  START("Start"),
  TOP("Top"),
  END("End"),
  BOTTOM("Bottom")
}

enum class CallScreenSlot(val label: String, val targetScreen: ThemeTargetScreen) {
  INCOMING_LOCKED("Incoming (Locked Screen)", ThemeTargetScreen.INCOMING_CALL),
  INCOMING_UNLOCKED("Incoming (Unlocked Screen)", ThemeTargetScreen.INCOMING_CALL),
  OUTGOING_CALL("Outgoing Call", ThemeTargetScreen.OUTGOING_CALL),
  ACTIVE_CALL("Ongoing / Active Call", ThemeTargetScreen.ACTIVE_CALL)
}

enum class CallWindowStyle(val label: String) {
  FULL_SCREEN("Full Screen"),
  FLOATING_WINDOW("Floating Card"),
  COMPACT_PILL("Compact Pill"),
  NOTIFICATION_STYLE("Notification Banner")
}

enum class CallWindowVerticalPos(val label: String) {
  TOP("Top"),
  CENTER("Center"),
  BOTTOM("Bottom"),
  CUSTOM("Custom Offset")
}

data class CallScreenLayoutConfig(
  val slot: CallScreenSlot = CallScreenSlot.INCOMING_UNLOCKED,
  val windowStyle: CallWindowStyle = CallWindowStyle.FULL_SCREEN,
  val widthFraction: Float = 0.94f,
  val heightDp: Int = 0, // 0 = wrap content / full
  val verticalPos: CallWindowVerticalPos = CallWindowVerticalPos.CENTER,
  val offsetXDp: Float = 0f,
  val offsetYDp: Float = 0f,
  val marginDp: Int = 14,
  val cornerRadiusDp: Int = 28,
  val bgAlpha: Float = 0.90f,
  val blurDp: Float = 16f,
  val showCallerPhoto: Boolean = true,
  val showCallerName: Boolean = true,
  val showCallerNumber: Boolean = true,
  val showCallStatus: Boolean = true,
  val showExtraInfo: Boolean = true,
  val showAcceptButton: Boolean = true,
  val showDeclineButton: Boolean = true,
  val nameColorArgb: Long? = null,
  val nameSizeSp: Float = 26f,
  val nameBold: Boolean = true,
  val numberColorArgb: Long? = null,
  val numberSizeSp: Float = 15f,
  val numberBold: Boolean = false,
  val statusColorArgb: Long? = null,
  val statusSizeSp: Float = 13f,
  val statusBold: Boolean = true,
  val buttonRowSpacingDp: Int = 24
) {
  companion object {
    fun defaultFor(slot: CallScreenSlot): CallScreenLayoutConfig = when (slot) {
      CallScreenSlot.INCOMING_LOCKED -> CallScreenLayoutConfig(
        slot = slot,
        windowStyle = CallWindowStyle.FULL_SCREEN,
        verticalPos = CallWindowVerticalPos.CENTER,
        marginDp = 0,
        cornerRadiusDp = 0,
        bgAlpha = 0.98f
      )
      CallScreenSlot.INCOMING_UNLOCKED -> CallScreenLayoutConfig(
        slot = slot,
        windowStyle = CallWindowStyle.FULL_SCREEN,
        verticalPos = CallWindowVerticalPos.CENTER,
        marginDp = 14,
        cornerRadiusDp = 28
      )
      CallScreenSlot.OUTGOING_CALL -> CallScreenLayoutConfig(
        slot = slot,
        windowStyle = CallWindowStyle.FULL_SCREEN,
        verticalPos = CallWindowVerticalPos.CENTER
      )
      CallScreenSlot.ACTIVE_CALL -> CallScreenLayoutConfig(
        slot = slot,
        windowStyle = CallWindowStyle.FULL_SCREEN,
        verticalPos = CallWindowVerticalPos.CENTER
      )
    }

    fun sanitize(raw: CallScreenLayoutConfig): CallScreenLayoutConfig {
      val clampedStyle = if (raw.slot == CallScreenSlot.INCOMING_LOCKED) {
        // Android lockscreen calls render inside full-screen lockscreen window; disallow detached floating window there
        CallWindowStyle.FULL_SCREEN
      } else raw.windowStyle
      return raw.copy(
        windowStyle = clampedStyle,
        widthFraction = raw.widthFraction.coerceIn(0.65f, 1.0f),
        heightDp = if (raw.heightDp <= 0) 0 else raw.heightDp.coerceIn(140, 720),
        offsetXDp = raw.offsetXDp.coerceIn(-120f, 120f),
        offsetYDp = raw.offsetYDp.coerceIn(-240f, 240f),
        marginDp = raw.marginDp.coerceIn(0, 36),
        cornerRadiusDp = raw.cornerRadiusDp.coerceIn(0, 44),
        bgAlpha = raw.bgAlpha.coerceIn(0.25f, 1.0f),
        blurDp = raw.blurDp.coerceIn(0f, 30f),
        nameSizeSp = raw.nameSizeSp.coerceIn(16f, 40f),
        numberSizeSp = raw.numberSizeSp.coerceIn(11f, 24f),
        statusSizeSp = raw.statusSizeSp.coerceIn(10f, 20f),
        buttonRowSpacingDp = raw.buttonRowSpacingDp.coerceIn(4, 64)
      )
    }
  }
}

enum class ThemeTargetScreen(val label: String) {
  GLOBAL("Global (All Screens)"),
  HOME_DASHBOARD("Home / Dashboard"),
  DIAL_PAD("Dial Pad"),
  CONTACTS("Contacts"),
  CALL_HISTORY("Call History"),
  INCOMING_CALL("Incoming Call"),
  OUTGOING_CALL("Outgoing Call"),
  ACTIVE_CALL("Active Call"),
  AI_ASSISTANT("AI Assistant"),
  SONIC_SHIELD("SONIC Shield"),
  SETTINGS("Settings"),
  THEME_STUDIO("Theme Studio"),
  DYNAMIC_ISLAND("Dynamic Island & Dustbin"),
  FLOATING_NOTIFS("Floating Notifications"),
  CARDS_POPUPS("Cards & Popups")
}

enum class ImageFitMode(val label: String) {
  FILL("Fill Crop"),
  FIT("Fit Inside"),
  CENTER("Center")
}

enum class ButtonPressAnimStyle(val label: String) {
  SPRING_BOUNCE("Liquid Spring"),
  SOFT_GLOW("Soft Glow"),
  MINIMAL("Minimal")
}

data class ImageTransformConfig(
  val imagePath: String = "",
  val fitMode: ImageFitMode = ImageFitMode.FILL,
  val zoom: Float = 1.0f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val rotationDeg: Float = 0f,
  val blurDp: Float = 0f,
  val brightness: Float = 0f,
  val contrast: Float = 1.0f,
  val saturation: Float = 1.0f,
  val overlayColorArgb: Long = 0xFF000000L,
  val overlayAlpha: Float = 0.35f,
  val opacity: Float = 1.0f
) {
  val hasImage: Boolean get() = imagePath.isNotBlank()

  companion object {
    fun sanitize(raw: ImageTransformConfig): ImageTransformConfig = raw.copy(
      imagePath = raw.imagePath.trim().take(512),
      zoom = raw.zoom.coerceIn(0.5f, 3.0f),
      offsetX = raw.offsetX.coerceIn(-400f, 400f),
      offsetY = raw.offsetY.coerceIn(-400f, 400f),
      rotationDeg = raw.rotationDeg.coerceIn(-180f, 180f),
      blurDp = raw.blurDp.coerceIn(0f, 30f),
      brightness = raw.brightness.coerceIn(-0.6f, 0.6f),
      contrast = raw.contrast.coerceIn(0.4f, 2.0f),
      saturation = raw.saturation.coerceIn(0f, 2.0f),
      overlayAlpha = raw.overlayAlpha.coerceIn(0f, 0.92f),
      opacity = raw.opacity.coerceIn(0f, 1f)
    )
  }
}

data class ButtonStyleConfig(
  val id: String,
  val labelText: String = "",
  val iconName: String = "call",
  val widthScale: Float = 1.0f,
  val widthDp: Int? = null,
  val heightDp: Int = 56,
  val aspectRatio: Float = 0f, // 0 = unset/free
  val cornerRadiusDp: Int = 28,
  val shape: DialpadShapeStyle = DialpadShapeStyle.PILL,
  val offsetXDp: Float = 0f,
  val offsetYDp: Float = 0f,
  val spacingDp: Int = 12,
  val alpha: Float = 0.94f,
  val borderWidthDp: Float = 1.5f,
  val bgColorArgb: Long? = null,
  val textColorArgb: Long? = null,
  val borderColorArgb: Long? = null,
  val bgImage: ImageTransformConfig? = null,
  val shadowDp: Int = 8,
  val fontSizeSp: Float = 14f,
  val fontWeightBold: Boolean = true,
  val letterSpacingSp: Float = 0f,
  val iconVisible: Boolean = true,
  val iconSizeDp: Int = 22,
  val iconPosition: ButtonContentPosition = ButtonContentPosition.START,
  val labelPosition: ButtonContentPosition = ButtonContentPosition.END,
  val pressAnimStyle: ButtonPressAnimStyle = ButtonPressAnimStyle.SPRING_BOUNCE,
  val visible: Boolean = true
) {
  companion object {
    fun sanitize(raw: ButtonStyleConfig): ButtonStyleConfig = raw.copy(
      id = raw.id.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "button" },
      labelText = raw.labelText.take(28),
      iconName = raw.iconName.take(24),
      widthScale = raw.widthScale.coerceIn(0.6f, 2.0f),
      widthDp = raw.widthDp?.coerceIn(48, 280),
      heightDp = raw.heightDp.coerceIn(48, 160),
      aspectRatio = if (raw.aspectRatio <= 0f) 0f else raw.aspectRatio.coerceIn(0.5f, 3.0f),
      cornerRadiusDp = raw.cornerRadiusDp.coerceIn(0, 64),
      offsetXDp = raw.offsetXDp.coerceIn(-160f, 160f),
      offsetYDp = raw.offsetYDp.coerceIn(-240f, 240f),
      spacingDp = raw.spacingDp.coerceIn(0, 40),
      alpha = raw.alpha.coerceIn(0.2f, 1.0f),
      borderWidthDp = raw.borderWidthDp.coerceIn(0f, 6f),
      bgImage = raw.bgImage?.let { ImageTransformConfig.sanitize(it) },
      shadowDp = raw.shadowDp.coerceIn(0, 24),
      fontSizeSp = raw.fontSizeSp.coerceIn(10f, 24f),
      letterSpacingSp = raw.letterSpacingSp.coerceIn(-0.5f, 4f),
      iconSizeDp = raw.iconSizeDp.coerceIn(12, 42)
    )
  }
}

data class ScreenThemeOverride(
  val bgColorArgb: Long? = null,
  val surfaceColorArgb: Long? = null,
  val accentColorArgb: Long? = null,
  val textPrimaryArgb: Long? = null,
  val bgImage: ImageTransformConfig? = null,
  val glassOpacity: Float? = null,
  val blurIntensity: Float? = null,
  val cornerRadiusDp: Int? = null,
  val buttons: Map<String, ButtonStyleConfig> = emptyMap()
) {
  companion object {
    fun sanitize(raw: ScreenThemeOverride): ScreenThemeOverride = raw.copy(
      bgImage = raw.bgImage?.let { ImageTransformConfig.sanitize(it) },
      glassOpacity = raw.glassOpacity?.coerceIn(0.15f, 1.0f),
      blurIntensity = raw.blurIntensity?.coerceIn(0f, 30f),
      cornerRadiusDp = raw.cornerRadiusDp?.coerceIn(4, 40),
      buttons = raw.buttons.entries.take(12).associate { (k, v) ->
        val clean = ButtonStyleConfig.sanitize(v.copy(id = k))
        clean.id to clean
      }
    )
  }
}

data class ResolvedScreenTheme(
  val backgroundColorArgb: Long,
  val surfaceColorArgb: Long,
  val accentColorArgb: Long,
  val textPrimaryArgb: Long,
  val bgImage: ImageTransformConfig?,
  val glassOpacity: Float,
  val blurRadiusDp: Float,
  val cornerRadiusDp: Int,
  val buttons: Map<String, ButtonStyleConfig>
)

data class SonicThemeConfig(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val id: String = "liquid_glass",
  val name: String = "Liquid Glass",
  val isBuiltIn: Boolean = true,
  val isDark: Boolean = true,
  val primaryColorArgb: Long = 0xFF32D74BL,
  val secondaryColorArgb: Long = 0xFF64D2FFL,
  val accentColorArgb: Long = 0xFF64D2FFL,
  val backgroundColorArgb: Long = 0xFF04070CL,
  val surfaceColorArgb: Long = 0xFF101722L,
  val elevatedSurfaceColorArgb: Long = 0xFF182232L,
  val dividerColorArgb: Long = 0xFF283548L,
  val textPrimaryArgb: Long = 0xFFF7FAFFL,
  val textSecondaryArgb: Long = 0xFFA4B3C8L,
  val callButtonColorArgb: Long = 0xFF30D158L,
  val declineButtonColorArgb: Long = 0xFFFF453AL,
  val dialpadButtonColorArgb: Long = 0xFF131C2AL,
  val dialpadTextColorArgb: Long = 0xFFF7FAFFL,
  val dynamicIslandBgArgb: Long = 0xFF0A1019L,
  val dynamicIslandAccentArgb: Long = 0xFF64D2FFL,
  val dynamicIslandCornerRadiusDp: Int = 30,
  val dynamicIslandAlpha: Float = 0.88f,
  val cornerRadiusDp: Int = 24,
  val cardAlpha: Float = 0.84f,
  val dialpadShapeStyle: DialpadShapeStyle = DialpadShapeStyle.CIRCLE,
  val fontStyleName: String = "PLUS_JAKARTA",
  val numberFontStyleName: String = "SPACE_GROTESK",
  val animationSpeedName: String = "NATURAL",
  val gradientEnabled: Boolean = true,
  val gradientStartArgb: Long = 0xFF091A2BL,
  val gradientEndArgb: Long = 0xFF030509L,
  val glassEnabled: Boolean = true,
  val glassOpacity: Float = 0.72f,
  val blurRadiusDp: Float = 16f,
  val specularHighlightAlpha: Float = 0.42f,
  val fontSizeScale: Float = 1.0f,
  val letterSpacingSp: Float = 0.0f,
  val boldTypography: Boolean = false,
  val cardElevationDp: Int = 6,
  val useDynamicSystemColors: Boolean = false,
  val dustbinBgArgb: Long = 0xFF121822L,
  val dustbinAccentArgb: Long = 0xFFFF453AL,
  val dustbinCornerRadiusDp: Int = 28,
  val dustbinSizeDp: Int = 56,
  val globalBgImage: ImageTransformConfig? = null,
  val screenOverrides: Map<ThemeTargetScreen, ScreenThemeOverride> = emptyMap(),
  val callLayouts: Map<CallScreenSlot, CallScreenLayoutConfig> = emptyMap(),
  val typographyPreset: TypographyPresetId = TypographyPresetId.LIQUID_GLASS,
  val elementTypography: Map<TextElementId, ElementTypographyConfig> = emptyMap(),
  val visualElements: Map<VisualElementId, VisualElementConfig> = emptyMap(),
  val dialPadDesign: DialPadDesignConfig = DialPadDesignConfig(),
  val incomingPresentation: IncomingCallPresentationConfig = IncomingCallPresentationConfig(),
  val callExperience: CallExperienceStudioConfig = CallExperienceStudioConfig.fromLegacy(incomingPresentation),
  val appAppearance: AppAppearanceConfig = AppAppearanceConfig(),
  val timelineAnimations: Map<AnimationEventTarget, TimelineAnimationConfig> = emptyMap(),
  val version: Int = 4,
  val sourceLabel: String = "Built-in"
) {
  fun resolveCallLayout(slot: CallScreenSlot): CallScreenLayoutConfig {
    return callLayouts[slot] ?: CallScreenLayoutConfig.defaultFor(slot)
  }

  fun resolveTextStyle(id: TextElementId): ElementTypographyConfig {
    return elementTypography[id]
      ?: TypographyPresets.build(typographyPreset)[id]
      ?: ElementTypographyConfig(elementId = id)
  }

  fun resolveVisualElement(id: VisualElementId): VisualElementConfig {
    return visualElements[id] ?: VisualElementConfig(id = id)
  }

  fun resolveTimelineAnimation(event: AnimationEventTarget): TimelineAnimationConfig {
    return timelineAnimations[event]
      ?: TimelineAnimationConfig(
        id = "default_${event.name.lowercase()}",
        name = event.label,
        targetEvent = event
      )
  }

  fun resolveEffectiveColorPalette(): AppColorPaletteConfig {
    val p = appAppearance.colorPalette
    if (p.overrideActive) return p
    return AppColorPaletteConfig(
      overrideActive = false,
      primaryArgb = primaryColorArgb,
      secondaryArgb = secondaryColorArgb,
      accentArgb = accentColorArgb,
      backgroundArgb = backgroundColorArgb,
      surfaceArgb = surfaceColorArgb,
      cardArgb = elevatedSurfaceColorArgb,
      textPrimaryArgb = textPrimaryArgb,
      textSecondaryArgb = textSecondaryArgb,
      iconArgb = textPrimaryArgb,
      buttonArgb = callButtonColorArgb,
      borderArgb = dividerColorArgb,
      selectedStateArgb = accentColorArgb,
      navBarArgb = backgroundColorArgb,
      statusBarArgb = backgroundColorArgb,
      dialogArgb = elevatedSurfaceColorArgb,
      bottomNavArgb = surfaceColorArgb,
      globalOpacity = cardAlpha
    )
  }

  fun resolveForScreen(target: ThemeTargetScreen): ResolvedScreenTheme {
    val globalOv = screenOverrides[ThemeTargetScreen.GLOBAL]
    val specific = screenOverrides[target]
    val mergedButtons = LinkedHashMap<String, ButtonStyleConfig>().apply {
      globalOv?.buttons?.let { putAll(it) }
      specific?.buttons?.let { putAll(it) }
    }
    val palette = resolveEffectiveColorPalette()
    return ResolvedScreenTheme(
      backgroundColorArgb = specific?.bgColorArgb ?: globalOv?.bgColorArgb ?: palette.backgroundArgb,
      surfaceColorArgb = specific?.surfaceColorArgb ?: globalOv?.surfaceColorArgb ?: palette.surfaceArgb,
      accentColorArgb = specific?.accentColorArgb ?: globalOv?.accentColorArgb ?: palette.accentArgb,
      textPrimaryArgb = specific?.textPrimaryArgb ?: globalOv?.textPrimaryArgb ?: palette.textPrimaryArgb,
      bgImage = specific?.bgImage ?: globalOv?.bgImage ?: globalBgImage,
      glassOpacity = specific?.glassOpacity ?: globalOv?.glassOpacity ?: glassOpacity,
      blurRadiusDp = specific?.blurIntensity ?: globalOv?.blurIntensity ?: blurRadiusDp,
      cornerRadiusDp = specific?.cornerRadiusDp ?: globalOv?.cornerRadiusDp ?: cornerRadiusDp,
      buttons = mergedButtons
    )
  }

  companion object {
    const val CURRENT_SCHEMA_VERSION = 4

    fun sanitize(raw: SonicThemeConfig): SonicThemeConfig {
      val safeId = raw.id.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "custom_theme" }
      val safeName = raw.name.trim().take(40).ifBlank { "Custom Theme" }
      val cleanOverrides = raw.screenOverrides.entries.associate { (k, v) ->
        k to ScreenThemeOverride.sanitize(v)
      }
      val cleanCallLayouts = raw.callLayouts.entries.associate { (k, v) ->
        k to CallScreenLayoutConfig.sanitize(v.copy(slot = k))
      }
      val cleanTypo = raw.elementTypography.entries.associate { (k, v) ->
        k to ElementTypographyConfig.sanitize(v.copy(elementId = k))
      }
      val cleanVisuals = raw.visualElements.entries.associate { (k, v) ->
        k to VisualElementConfig.sanitize(v.copy(id = k))
      }
      val cleanTimelines = raw.timelineAnimations.entries.associate { (k, v) ->
        k to TimelineAnimationConfig.sanitize(v.copy(targetEvent = k))
      }
      val cleanAppearance = raw.appAppearance.copy(
        colorPalette = AppColorPaletteConfig.sanitize(raw.appAppearance.colorPalette),
        homeLayout = HomeScreenLayoutConfig.sanitize(raw.appAppearance.homeLayout),
        logoBranding = AppLogoBrandingConfig.sanitize(raw.appAppearance.logoBranding)
      )
      return raw.copy(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        id = safeId,
        name = safeName,
        dynamicIslandCornerRadiusDp = raw.dynamicIslandCornerRadiusDp.coerceIn(12, 36),
        dynamicIslandAlpha = raw.dynamicIslandAlpha.coerceIn(0.35f, 1.0f),
        cornerRadiusDp = raw.cornerRadiusDp.coerceIn(4, 36),
        cardAlpha = raw.cardAlpha.coerceIn(0.35f, 1.0f),
        glassOpacity = raw.glassOpacity.coerceIn(0.18f, 1.0f),
        blurRadiusDp = raw.blurRadiusDp.coerceIn(0f, 30f),
        specularHighlightAlpha = raw.specularHighlightAlpha.coerceIn(0f, 0.9f),
        fontSizeScale = raw.fontSizeScale.coerceIn(0.85f, 1.35f),
        letterSpacingSp = raw.letterSpacingSp.coerceIn(-0.4f, 3.0f),
        cardElevationDp = raw.cardElevationDp.coerceIn(0, 24),
        dustbinCornerRadiusDp = raw.dustbinCornerRadiusDp.coerceIn(8, 40),
        dustbinSizeDp = raw.dustbinSizeDp.coerceIn(44, 84),
        globalBgImage = raw.globalBgImage?.let { ImageTransformConfig.sanitize(it) },
        screenOverrides = cleanOverrides,
        callLayouts = cleanCallLayouts,
        elementTypography = cleanTypo,
        visualElements = cleanVisuals,
        dialPadDesign = DialPadDesignConfig.sanitize(raw.dialPadDesign),
        incomingPresentation = raw.incomingPresentation.copy(
          fullScreen = IncomingModeProfile.sanitize(raw.incomingPresentation.fullScreen),
          dynamicIsland = IncomingModeProfile.sanitize(raw.incomingPresentation.dynamicIsland),
          notificationStyle = IncomingModeProfile.sanitize(raw.incomingPresentation.notificationStyle)
        ),
        callExperience = CallExperienceStudioConfig.sanitize(raw.callExperience),
        appAppearance = cleanAppearance,
        timelineAnimations = cleanTimelines,
        version = raw.version.coerceAtLeast(1),
        sourceLabel = raw.sourceLabel.trim().take(32).ifBlank { "Custom" }
      )
    }
  }
}

object SonicThemePresets {
  val LIQUID_GLASS = SonicThemeConfig(
    id = "liquid_glass",
    name = "Liquid Glass",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF32D74BL,
    secondaryColorArgb = 0xFF64D2FFL,
    accentColorArgb = 0xFF64D2FFL,
    backgroundColorArgb = 0xFF040811L,
    surfaceColorArgb = 0xFF101928L,
    elevatedSurfaceColorArgb = 0xFF1A263BL,
    dividerColorArgb = 0xFF2B3A52L,
    textPrimaryArgb = 0xFFF7FAFFL,
    textSecondaryArgb = 0xFFA6B6CCL,
    callButtonColorArgb = 0xFF30D158L,
    declineButtonColorArgb = 0xFFFF453AL,
    dialpadButtonColorArgb = 0xFF131D2DL,
    dialpadTextColorArgb = 0xFFF7FAFFL,
    dynamicIslandBgArgb = 0xFF0A111DL,
    dynamicIslandAccentArgb = 0xFF64D2FFL,
    dynamicIslandCornerRadiusDp = 32,
    dynamicIslandAlpha = 0.84f,
    cornerRadiusDp = 26,
    cardAlpha = 0.78f,
    glassEnabled = true,
    glassOpacity = 0.72f,
    blurRadiusDp = 18f,
    specularHighlightAlpha = 0.48f,
    gradientEnabled = true,
    gradientStartArgb = 0xFF09223AL,
    gradientEndArgb = 0xFF03050AL
  )

  val DARK_LIQUID_GLASS = SonicThemeConfig(
    id = "dark_liquid_glass",
    name = "Dark Liquid Glass",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF00E676L,
    secondaryColorArgb = 0xFF40C4FFL,
    accentColorArgb = 0xFF00E676L,
    backgroundColorArgb = 0xFF000000L,
    surfaceColorArgb = 0xFF0B0E14L,
    elevatedSurfaceColorArgb = 0xFF141923L,
    dividerColorArgb = 0xFF252D3AL,
    textPrimaryArgb = 0xFFFFFFFFL,
    textSecondaryArgb = 0xFF98A3B3L,
    callButtonColorArgb = 0xFF00C853L,
    declineButtonColorArgb = 0xFFFF3B30L,
    dialpadButtonColorArgb = 0xFF10141CL,
    dialpadTextColorArgb = 0xFFFFFFFFL,
    dynamicIslandBgArgb = 0xFF07090DL,
    dynamicIslandAccentArgb = 0xFF00E676L,
    dynamicIslandCornerRadiusDp = 30,
    dynamicIslandAlpha = 0.88f,
    cornerRadiusDp = 24,
    cardAlpha = 0.82f,
    glassEnabled = true,
    glassOpacity = 0.78f,
    blurRadiusDp = 16f,
    specularHighlightAlpha = 0.36f,
    gradientEnabled = true,
    gradientStartArgb = 0xFF071522L,
    gradientEndArgb = 0xFF000000L
  )

  val LIGHT_GLASS = SonicThemeConfig(
    id = "light_glass",
    name = "Light Glass",
    isBuiltIn = true,
    isDark = false,
    primaryColorArgb = 0xFF007AFFL,
    secondaryColorArgb = 0xFF34C759L,
    accentColorArgb = 0xFF007AFFL,
    backgroundColorArgb = 0xFFEBF2FAL,
    surfaceColorArgb = 0xFFF7FAFFL,
    elevatedSurfaceColorArgb = 0xFFFFFFFFL,
    dividerColorArgb = 0xFFC8D6E8L,
    textPrimaryArgb = 0xFF0E1726L,
    textSecondaryArgb = 0xFF53637AL,
    callButtonColorArgb = 0xFF28CD41L,
    declineButtonColorArgb = 0xFFFF3B30L,
    dialpadButtonColorArgb = 0xFFFFFFFFL,
    dialpadTextColorArgb = 0xFF0E1726L,
    dynamicIslandBgArgb = 0xFF121822L,
    dynamicIslandAccentArgb = 0xFF64D2FFL,
    dynamicIslandCornerRadiusDp = 30,
    dynamicIslandAlpha = 0.88f,
    cornerRadiusDp = 24,
    cardAlpha = 0.84f,
    glassEnabled = true,
    glassOpacity = 0.76f,
    blurRadiusDp = 16f,
    specularHighlightAlpha = 0.52f,
    gradientEnabled = true,
    gradientStartArgb = 0xFFD9ECFFL,
    gradientEndArgb = 0xFFF2F7FDL
  )

  val AMOLED_BLACK = SonicThemeConfig(
    id = "amoled_black",
    name = "AMOLED Black",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF00C853L,
    secondaryColorArgb = 0xFF00E676L,
    accentColorArgb = 0xFF00C853L,
    backgroundColorArgb = 0xFF000000L,
    surfaceColorArgb = 0xFF0D0E10L,
    elevatedSurfaceColorArgb = 0xFF16181CL,
    dividerColorArgb = 0xFF22252BL,
    textPrimaryArgb = 0xFFFFFFFFL,
    textSecondaryArgb = 0xFF9AA0A6L,
    callButtonColorArgb = 0xFF00C853L,
    declineButtonColorArgb = 0xFFD32F2FL,
    dialpadButtonColorArgb = 0xFF0D0E10L,
    dialpadTextColorArgb = 0xFFFFFFFFL,
    dynamicIslandBgArgb = 0xFF0A0C0EL,
    dynamicIslandAccentArgb = 0xFF00C853L,
    glassEnabled = true,
    glassOpacity = 0.90f,
    blurRadiusDp = 8f,
    specularHighlightAlpha = 0.22f,
    gradientEnabled = false
  )

  val MINIMAL = SonicThemeConfig(
    id = "minimal",
    name = "Minimal",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFFE5E9F0L,
    secondaryColorArgb = 0xFF88C0D0L,
    accentColorArgb = 0xFF88C0D0L,
    backgroundColorArgb = 0xFF0E1014L,
    surfaceColorArgb = 0xFF16191FL,
    elevatedSurfaceColorArgb = 0xFF1F232BL,
    dividerColorArgb = 0xFF2C323DL,
    textPrimaryArgb = 0xFFF4F6FAL,
    textSecondaryArgb = 0xFF949CA8L,
    callButtonColorArgb = 0xFF2ECC71L,
    declineButtonColorArgb = 0xFFE74C3CL,
    dialpadButtonColorArgb = 0xFF191D24L,
    dialpadTextColorArgb = 0xFFF4F6FAL,
    dynamicIslandBgArgb = 0xFF14181FL,
    dynamicIslandAccentArgb = 0xFF88C0D0L,
    cornerRadiusDp = 16,
    glassEnabled = false,
    glassOpacity = 0.96f,
    blurRadiusDp = 0f,
    specularHighlightAlpha = 0.14f,
    gradientEnabled = false
  )

  val PREMIUM_GRADIENT = SonicThemeConfig(
    id = "premium_gradient",
    name = "Premium Gradient",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFFB388FFL,
    secondaryColorArgb = 0xFF64D2FFL,
    accentColorArgb = 0xFFEA80FCL,
    backgroundColorArgb = 0xFF0B0618L,
    surfaceColorArgb = 0xFF17102BL,
    elevatedSurfaceColorArgb = 0xFF221840L,
    dividerColorArgb = 0xFF392864L,
    textPrimaryArgb = 0xFFFAF7FFL,
    textSecondaryArgb = 0xFFB8A9D4L,
    callButtonColorArgb = 0xFF00E676L,
    declineButtonColorArgb = 0xFFFF4081L,
    dialpadButtonColorArgb = 0xFF1C1334L,
    dialpadTextColorArgb = 0xFFFAF7FFL,
    dynamicIslandBgArgb = 0xFF150D27L,
    dynamicIslandAccentArgb = 0xFFB388FFL,
    dialpadShapeStyle = DialpadShapeStyle.SQUIRCLE,
    glassEnabled = true,
    glassOpacity = 0.74f,
    blurRadiusDp = 18f,
    specularHighlightAlpha = 0.44f,
    gradientEnabled = true,
    gradientStartArgb = 0xFF26124AL,
    gradientEndArgb = 0xFF080411L
  )

  val CLASSIC_DIALER = SonicThemeConfig(
    id = "classic_dialer",
    name = "Classic Dialer",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF1E88E5L,
    secondaryColorArgb = 0xFF00C853L,
    accentColorArgb = 0xFF1E88E5L,
    backgroundColorArgb = 0xFF0B111AL,
    surfaceColorArgb = 0xFF141D2BL,
    elevatedSurfaceColorArgb = 0xFF1D293CL,
    dividerColorArgb = 0xFF2C3C55L,
    textPrimaryArgb = 0xFFFFFFFFL,
    textSecondaryArgb = 0xFF9EB0C8L,
    callButtonColorArgb = 0xFF00C853L,
    declineButtonColorArgb = 0xFFE53935L,
    dialpadButtonColorArgb = 0xFF182436L,
    dialpadTextColorArgb = 0xFFFFFFFFL,
    dynamicIslandBgArgb = 0xFF101824L,
    dynamicIslandAccentArgb = 0xFF1E88E5L,
    cornerRadiusDp = 18,
    glassEnabled = true,
    glassOpacity = 0.88f,
    blurRadiusDp = 10f,
    specularHighlightAlpha = 0.25f,
    gradientEnabled = false
  )

  val CUSTOM_PHOTO = SonicThemeConfig(
    id = "custom_photo",
    name = "Custom Photo Theme",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF64D2FFL,
    secondaryColorArgb = 0xFF32D74BL,
    accentColorArgb = 0xFF64D2FFL,
    backgroundColorArgb = 0xFF070C14L,
    surfaceColorArgb = 0xFF121C2BL,
    elevatedSurfaceColorArgb = 0xFF1C293DL,
    dividerColorArgb = 0xFF2D405CL,
    textPrimaryArgb = 0xFFFFFFFFL,
    textSecondaryArgb = 0xFFB8C7DCL,
    callButtonColorArgb = 0xFF30D158L,
    declineButtonColorArgb = 0xFFFF453AL,
    dialpadButtonColorArgb = 0xFF142032L,
    dialpadTextColorArgb = 0xFFFFFFFFL,
    dynamicIslandBgArgb = 0xFF0C1420L,
    dynamicIslandAccentArgb = 0xFF64D2FFL,
    glassEnabled = true,
    glassOpacity = 0.64f,
    blurRadiusDp = 18f,
    specularHighlightAlpha = 0.48f,
    gradientEnabled = true,
    gradientStartArgb = 0xFF0B2338L,
    gradientEndArgb = 0xFF05080EL,
    sourceLabel = "Custom Photo"
  )

  val TRANSPARENT_GLASS = SonicThemeConfig(
    id = "transparent_glass",
    name = "Transparent Glass",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF80D8FFL,
    secondaryColorArgb = 0xFF69F0AEL,
    accentColorArgb = 0xFF80D8FFL,
    backgroundColorArgb = 0xFF030810L,
    surfaceColorArgb = 0xFF0D1B2AL,
    elevatedSurfaceColorArgb = 0xFF15293FL,
    dividerColorArgb = 0xFF2D4B6BL,
    textPrimaryArgb = 0xFFFFFFFFL,
    textSecondaryArgb = 0xFFBCD4EAL,
    callButtonColorArgb = 0xFF00E676L,
    declineButtonColorArgb = 0xFFFF5252L,
    dialpadButtonColorArgb = 0xFF102033L,
    dialpadTextColorArgb = 0xFFFFFFFFL,
    dynamicIslandBgArgb = 0xFF0A1624L,
    dynamicIslandAccentArgb = 0xFF80D8FFL,
    dynamicIslandAlpha = 0.68f,
    cornerRadiusDp = 28,
    cardAlpha = 0.58f,
    glassEnabled = true,
    glassOpacity = 0.44f,
    blurRadiusDp = 22f,
    specularHighlightAlpha = 0.58f,
    gradientEnabled = true,
    gradientStartArgb = 0xFF0C2A45L,
    gradientEndArgb = 0xFF040912L
  )

  val DYNAMIC_COLOR = SonicThemeConfig(
    id = "dynamic_color",
    name = "Dynamic Color Theme",
    isBuiltIn = true,
    isDark = true,
    primaryColorArgb = 0xFF64D2FFL,
    secondaryColorArgb = 0xFF30D158L,
    accentColorArgb = 0xFF64D2FFL,
    backgroundColorArgb = 0xFF050910L,
    surfaceColorArgb = 0xFF111824L,
    elevatedSurfaceColorArgb = 0xFF1B2435L,
    dividerColorArgb = 0xFF2D394FL,
    textPrimaryArgb = 0xFFF5F8FFL,
    textSecondaryArgb = 0xFFA2B0C4L,
    callButtonColorArgb = 0xFF30D158L,
    declineButtonColorArgb = 0xFFFF453AL,
    dialpadButtonColorArgb = 0xFF151E2DL,
    dialpadTextColorArgb = 0xFFF5F8FFL,
    dynamicIslandBgArgb = 0xFF0E1520L,
    dynamicIslandAccentArgb = 0xFF64D2FFL,
    glassEnabled = true,
    glassOpacity = 0.76f,
    blurRadiusDp = 16f,
    specularHighlightAlpha = 0.40f,
    useDynamicSystemColors = true,
    gradientEnabled = false,
    sourceLabel = "Android Dynamic"
  )

  val builtIns: List<SonicThemeConfig> = listOf(
    LIQUID_GLASS,
    DARK_LIQUID_GLASS,
    LIGHT_GLASS,
    AMOLED_BLACK,
    MINIMAL,
    PREMIUM_GRADIENT,
    CLASSIC_DIALER,
    CUSTOM_PHOTO,
    TRANSPARENT_GLASS,
    DYNAMIC_COLOR
  )
}

object ThemeJsonSerializer {
  private const val MAX_JSON_BYTES = 524_288

  fun argbToHex(argb: Long): String {
    val unsigned = argb and 0xFFFFFFFFL
    return String.format("#%08X", unsigned)
  }

  fun parseHexColor(raw: String?, fallback: Long): Long {
    if (raw.isNullOrBlank()) return fallback
    val cleaned = raw.trim().removePrefix("#")
    if (!cleaned.matches(Regex("^[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$"))) return fallback
    val value = cleaned.toLongOrNull(16) ?: return fallback
    return if (cleaned.length == 6) (0xFF000000L or value) else value
  }

  fun imageTransformToJson(img: ImageTransformConfig): JSONObject = JSONObject().apply {
    put("imagePath", img.imagePath)
    put("fitMode", img.fitMode.name)
    put("zoom", img.zoom.toDouble())
    put("offsetX", img.offsetX.toDouble())
    put("offsetY", img.offsetY.toDouble())
    put("rotationDeg", img.rotationDeg.toDouble())
    put("blurDp", img.blurDp.toDouble())
    put("brightness", img.brightness.toDouble())
    put("contrast", img.contrast.toDouble())
    put("saturation", img.saturation.toDouble())
    put("overlayColor", argbToHex(img.overlayColorArgb))
    put("overlayAlpha", img.overlayAlpha.toDouble())
    put("opacity", img.opacity.toDouble())
  }

  fun imageTransformFromJson(obj: JSONObject?): ImageTransformConfig? {
    if (obj == null) return null
    val fitStr = obj.optString("fitMode", ImageFitMode.FILL.name)
    val fit = runCatching { ImageFitMode.valueOf(fitStr) }.getOrDefault(ImageFitMode.FILL)
    return ImageTransformConfig.sanitize(
      ImageTransformConfig(
        imagePath = obj.optString("imagePath", ""),
        fitMode = fit,
        zoom = obj.optDouble("zoom", 1.0).toFloat(),
        offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
        offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
        rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
        blurDp = obj.optDouble("blurDp", 0.0).toFloat(),
        brightness = obj.optDouble("brightness", 0.0).toFloat(),
        contrast = obj.optDouble("contrast", 1.0).toFloat(),
        saturation = obj.optDouble("saturation", 1.0).toFloat(),
        overlayColorArgb = parseHexColor(obj.optString("overlayColor", ""), 0xFF000000L),
        overlayAlpha = obj.optDouble("overlayAlpha", 0.35).toFloat(),
        opacity = obj.optDouble("opacity", 1.0).toFloat()
      )
    )
  }

  private fun buttonStyleToJson(btn: ButtonStyleConfig): JSONObject = JSONObject().apply {
    put("id", btn.id)
    put("labelText", btn.labelText)
    put("iconName", btn.iconName)
    put("widthScale", btn.widthScale.toDouble())
    btn.widthDp?.let { put("widthDp", it) }
    put("heightDp", btn.heightDp)
    put("aspectRatio", btn.aspectRatio.toDouble())
    put("cornerRadiusDp", btn.cornerRadiusDp)
    put("shape", btn.shape.name)
    put("offsetXDp", btn.offsetXDp.toDouble())
    put("offsetYDp", btn.offsetYDp.toDouble())
    put("spacingDp", btn.spacingDp)
    put("alpha", btn.alpha.toDouble())
    put("borderWidthDp", btn.borderWidthDp.toDouble())
    btn.bgColorArgb?.let { put("bgColor", argbToHex(it)) }
    btn.textColorArgb?.let { put("textColor", argbToHex(it)) }
    btn.borderColorArgb?.let { put("borderColor", argbToHex(it)) }
    btn.bgImage?.let { put("bgImage", imageTransformToJson(it)) }
    put("shadowDp", btn.shadowDp)
    put("fontSizeSp", btn.fontSizeSp.toDouble())
    put("fontWeightBold", btn.fontWeightBold)
    put("letterSpacingSp", btn.letterSpacingSp.toDouble())
    put("iconVisible", btn.iconVisible)
    put("iconSizeDp", btn.iconSizeDp)
    put("iconPosition", btn.iconPosition.name)
    put("labelPosition", btn.labelPosition.name)
    put("pressAnimStyle", btn.pressAnimStyle.name)
    put("visible", btn.visible)
  }

  private fun buttonStyleFromJson(key: String, obj: JSONObject): ButtonStyleConfig {
    val shape = runCatching {
      DialpadShapeStyle.valueOf(obj.optString("shape", DialpadShapeStyle.PILL.name))
    }.getOrDefault(DialpadShapeStyle.PILL)
    val pressAnim = runCatching {
      ButtonPressAnimStyle.valueOf(obj.optString("pressAnimStyle", ButtonPressAnimStyle.SPRING_BOUNCE.name))
    }.getOrDefault(ButtonPressAnimStyle.SPRING_BOUNCE)
    val iconPos = runCatching {
      ButtonContentPosition.valueOf(obj.optString("iconPosition", ButtonContentPosition.START.name))
    }.getOrDefault(ButtonContentPosition.START)
    val labelPos = runCatching {
      ButtonContentPosition.valueOf(obj.optString("labelPosition", ButtonContentPosition.END.name))
    }.getOrDefault(ButtonContentPosition.END)
    return ButtonStyleConfig.sanitize(
      ButtonStyleConfig(
        id = obj.optString("id", key).ifBlank { key },
        labelText = obj.optString("labelText", ""),
        iconName = obj.optString("iconName", "call"),
        widthScale = obj.optDouble("widthScale", 1.0).toFloat(),
        widthDp = if (obj.has("widthDp")) obj.optInt("widthDp") else null,
        heightDp = obj.optInt("heightDp", 56),
        aspectRatio = obj.optDouble("aspectRatio", 0.0).toFloat(),
        cornerRadiusDp = obj.optInt("cornerRadiusDp", 28),
        shape = shape,
        offsetXDp = obj.optDouble("offsetXDp", 0.0).toFloat(),
        offsetYDp = obj.optDouble("offsetYDp", 0.0).toFloat(),
        spacingDp = obj.optInt("spacingDp", 12),
        alpha = obj.optDouble("alpha", 0.94).toFloat(),
        borderWidthDp = obj.optDouble("borderWidthDp", 1.5).toFloat(),
        bgColorArgb = obj.optString("bgColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, 0xFF00C853L) },
        textColorArgb = obj.optString("textColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, 0xFFFFFFFFL) },
        borderColorArgb = obj.optString("borderColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, 0xFFFFFFFFL) },
        bgImage = imageTransformFromJson(obj.optJSONObject("bgImage")),
        shadowDp = obj.optInt("shadowDp", 8),
        fontSizeSp = obj.optDouble("fontSizeSp", 14.0).toFloat(),
        fontWeightBold = obj.optBoolean("fontWeightBold", true),
        letterSpacingSp = obj.optDouble("letterSpacingSp", 0.0).toFloat(),
        iconVisible = obj.optBoolean("iconVisible", true),
        iconSizeDp = obj.optInt("iconSizeDp", 22),
        iconPosition = iconPos,
        labelPosition = labelPos,
        pressAnimStyle = pressAnim,
        visible = obj.optBoolean("visible", true)
      )
    )
  }

  private fun callLayoutToJson(layout: CallScreenLayoutConfig): JSONObject = JSONObject().apply {
    put("slot", layout.slot.name)
    put("windowStyle", layout.windowStyle.name)
    put("widthFraction", layout.widthFraction.toDouble())
    put("heightDp", layout.heightDp)
    put("verticalPos", layout.verticalPos.name)
    put("offsetXDp", layout.offsetXDp.toDouble())
    put("offsetYDp", layout.offsetYDp.toDouble())
    put("marginDp", layout.marginDp)
    put("cornerRadiusDp", layout.cornerRadiusDp)
    put("bgAlpha", layout.bgAlpha.toDouble())
    put("blurDp", layout.blurDp.toDouble())
    put("showCallerPhoto", layout.showCallerPhoto)
    put("showCallerName", layout.showCallerName)
    put("showCallerNumber", layout.showCallerNumber)
    put("showCallStatus", layout.showCallStatus)
    put("showExtraInfo", layout.showExtraInfo)
    put("showAcceptButton", layout.showAcceptButton)
    put("showDeclineButton", layout.showDeclineButton)
    layout.nameColorArgb?.let { put("nameColor", argbToHex(it)) }
    put("nameSizeSp", layout.nameSizeSp.toDouble())
    put("nameBold", layout.nameBold)
    layout.numberColorArgb?.let { put("numberColor", argbToHex(it)) }
    put("numberSizeSp", layout.numberSizeSp.toDouble())
    put("numberBold", layout.numberBold)
    layout.statusColorArgb?.let { put("statusColor", argbToHex(it)) }
    put("statusSizeSp", layout.statusSizeSp.toDouble())
    put("statusBold", layout.statusBold)
    put("buttonRowSpacingDp", layout.buttonRowSpacingDp)
  }

  private fun callLayoutFromJson(slot: CallScreenSlot, obj: JSONObject): CallScreenLayoutConfig {
    val def = CallScreenLayoutConfig.defaultFor(slot)
    val style = runCatching { CallWindowStyle.valueOf(obj.optString("windowStyle", def.windowStyle.name)) }
      .getOrDefault(def.windowStyle)
    val vpos = runCatching { CallWindowVerticalPos.valueOf(obj.optString("verticalPos", def.verticalPos.name)) }
      .getOrDefault(def.verticalPos)
    return CallScreenLayoutConfig.sanitize(
      CallScreenLayoutConfig(
        slot = slot,
        windowStyle = style,
        widthFraction = obj.optDouble("widthFraction", def.widthFraction.toDouble()).toFloat(),
        heightDp = obj.optInt("heightDp", def.heightDp),
        verticalPos = vpos,
        offsetXDp = obj.optDouble("offsetXDp", def.offsetXDp.toDouble()).toFloat(),
        offsetYDp = obj.optDouble("offsetYDp", def.offsetYDp.toDouble()).toFloat(),
        marginDp = obj.optInt("marginDp", def.marginDp),
        cornerRadiusDp = obj.optInt("cornerRadiusDp", def.cornerRadiusDp),
        bgAlpha = obj.optDouble("bgAlpha", def.bgAlpha.toDouble()).toFloat(),
        blurDp = obj.optDouble("blurDp", def.blurDp.toDouble()).toFloat(),
        showCallerPhoto = obj.optBoolean("showCallerPhoto", true),
        showCallerName = obj.optBoolean("showCallerName", true),
        showCallerNumber = obj.optBoolean("showCallerNumber", true),
        showCallStatus = obj.optBoolean("showCallStatus", true),
        showExtraInfo = obj.optBoolean("showExtraInfo", true),
        showAcceptButton = obj.optBoolean("showAcceptButton", true),
        showDeclineButton = obj.optBoolean("showDeclineButton", true),
        nameColorArgb = obj.optString("nameColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, 0xFFFFFFFFL) },
        nameSizeSp = obj.optDouble("nameSizeSp", def.nameSizeSp.toDouble()).toFloat(),
        nameBold = obj.optBoolean("nameBold", def.nameBold),
        numberColorArgb = obj.optString("numberColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, 0xFFB0BEC5L) },
        numberSizeSp = obj.optDouble("numberSizeSp", def.numberSizeSp.toDouble()).toFloat(),
        numberBold = obj.optBoolean("numberBold", def.numberBold),
        statusColorArgb = obj.optString("statusColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, 0xFF00C853L) },
        statusSizeSp = obj.optDouble("statusSizeSp", def.statusSizeSp.toDouble()).toFloat(),
        statusBold = obj.optBoolean("statusBold", def.statusBold),
        buttonRowSpacingDp = obj.optInt("buttonRowSpacingDp", def.buttonRowSpacingDp)
      )
    )
  }

  fun toJson(theme: SonicThemeConfig): String {
    val clean = SonicThemeConfig.sanitize(theme)
    val root = JSONObject().apply {
      put("schemaVersion", SonicThemeConfig.CURRENT_SCHEMA_VERSION)
      put("id", clean.id)
      put("name", clean.name)
      put("isBuiltIn", clean.isBuiltIn)
      put("isDark", clean.isDark)
      put("primaryColor", argbToHex(clean.primaryColorArgb))
      put("secondaryColor", argbToHex(clean.secondaryColorArgb))
      put("accentColor", argbToHex(clean.accentColorArgb))
      put("backgroundColor", argbToHex(clean.backgroundColorArgb))
      put("surfaceColor", argbToHex(clean.surfaceColorArgb))
      put("elevatedSurfaceColor", argbToHex(clean.elevatedSurfaceColorArgb))
      put("dividerColor", argbToHex(clean.dividerColorArgb))
      put("textPrimary", argbToHex(clean.textPrimaryArgb))
      put("textSecondary", argbToHex(clean.textSecondaryArgb))
      put("callButtonColor", argbToHex(clean.callButtonColorArgb))
      put("declineButtonColor", argbToHex(clean.declineButtonColorArgb))
      put("dialpadButtonColor", argbToHex(clean.dialpadButtonColorArgb))
      put("dialpadTextColor", argbToHex(clean.dialpadTextColorArgb))
      put("dynamicIslandBg", argbToHex(clean.dynamicIslandBgArgb))
      put("dynamicIslandAccent", argbToHex(clean.dynamicIslandAccentArgb))
      put("dynamicIslandCornerRadiusDp", clean.dynamicIslandCornerRadiusDp)
      put("dynamicIslandAlpha", clean.dynamicIslandAlpha.toDouble())
      put("cornerRadiusDp", clean.cornerRadiusDp)
      put("cardAlpha", clean.cardAlpha.toDouble())
      put("dialpadShapeStyle", clean.dialpadShapeStyle.name)
      put("fontStyleName", clean.fontStyleName)
      put("numberFontStyleName", clean.numberFontStyleName)
      put("animationSpeedName", clean.animationSpeedName)
      put("gradientEnabled", clean.gradientEnabled)
      put("gradientStart", argbToHex(clean.gradientStartArgb))
      put("gradientEnd", argbToHex(clean.gradientEndArgb))
      put("glassEnabled", clean.glassEnabled)
      put("glassOpacity", clean.glassOpacity.toDouble())
      put("blurRadiusDp", clean.blurRadiusDp.toDouble())
      put("specularHighlightAlpha", clean.specularHighlightAlpha.toDouble())
      put("fontSizeScale", clean.fontSizeScale.toDouble())
      put("letterSpacingSp", clean.letterSpacingSp.toDouble())
      put("boldTypography", clean.boldTypography)
      put("cardElevationDp", clean.cardElevationDp)
      put("useDynamicSystemColors", clean.useDynamicSystemColors)
      put("dustbinBg", argbToHex(clean.dustbinBgArgb))
      put("dustbinAccent", argbToHex(clean.dustbinAccentArgb))
      put("dustbinCornerRadiusDp", clean.dustbinCornerRadiusDp)
      put("dustbinSizeDp", clean.dustbinSizeDp)
      clean.globalBgImage?.let { put("globalBgImage", imageTransformToJson(it)) }

      if (clean.screenOverrides.isNotEmpty()) {
        val overridesObj = JSONObject()
        clean.screenOverrides.forEach { (screen, ov) ->
          val ovObj = JSONObject().apply {
            ov.bgColorArgb?.let { put("bgColor", argbToHex(it)) }
            ov.surfaceColorArgb?.let { put("surfaceColor", argbToHex(it)) }
            ov.accentColorArgb?.let { put("accentColor", argbToHex(it)) }
            ov.textPrimaryArgb?.let { put("textPrimary", argbToHex(it)) }
            ov.bgImage?.let { put("bgImage", imageTransformToJson(it)) }
            ov.glassOpacity?.let { put("glassOpacity", it.toDouble()) }
            ov.blurIntensity?.let { put("blurIntensity", it.toDouble()) }
            ov.cornerRadiusDp?.let { put("cornerRadiusDp", it) }
            if (ov.buttons.isNotEmpty()) {
              val btnsObj = JSONObject()
              ov.buttons.forEach { (btnKey, btnVal) ->
                btnsObj.put(btnKey, buttonStyleToJson(btnVal))
              }
              put("buttons", btnsObj)
            }
          }
          overridesObj.put(screen.name, ovObj)
        }
        put("screenOverrides", overridesObj)
      }

      if (clean.callLayouts.isNotEmpty()) {
        val layoutsObj = JSONObject()
        clean.callLayouts.forEach { (slot, layout) ->
          layoutsObj.put(slot.name, callLayoutToJson(layout))
        }
        put("callLayouts", layoutsObj)
      }

      put("typographyPreset", clean.typographyPreset.name)
      if (clean.elementTypography.isNotEmpty()) {
        val typoObj = JSONObject()
        clean.elementTypography.forEach { (elId, cfg) ->
          typoObj.put(elId.name, SonicStudioSerializer.typographyToJson(cfg))
        }
        put("elementTypography", typoObj)
      }
      if (clean.visualElements.isNotEmpty()) {
        val visObj = JSONObject()
        clean.visualElements.forEach { (vId, cfg) ->
          visObj.put(vId.name, SonicStudioSerializer.visualElementToJson(cfg))
        }
        put("visualElements", visObj)
      }
      put("dialPadDesign", SonicStudioSerializer.dialPadToJson(clean.dialPadDesign))
      put("incomingPresentation", SonicStudioSerializer.incomingPresentationToJson(clean.incomingPresentation))
      put("callExperience", CallExperienceSerializer.toJson(clean.callExperience))
      put("appAppearance", SonicStudioSerializer.appAppearanceToJson(clean.appAppearance))
      if (clean.timelineAnimations.isNotEmpty()) {
        val animsObj = JSONObject()
        clean.timelineAnimations.forEach { (evt, cfg) ->
          animsObj.put(evt.name, SonicStudioSerializer.timelineToJson(cfg))
        }
        put("timelineAnimations", animsObj)
      }

      put("version", clean.version)
      put("sourceLabel", clean.sourceLabel)
    }
    return root.toString(2)
  }

  fun fromJson(
    jsonStr: String,
    defaultTemplate: SonicThemeConfig = SonicThemePresets.LIQUID_GLASS
  ): Result<SonicThemeConfig> {
    if (jsonStr.isBlank()) {
      return Result.failure(IllegalArgumentException("Theme JSON is empty."))
    }
    if (jsonStr.length > MAX_JSON_BYTES) {
      return Result.failure(IllegalArgumentException("Theme JSON exceeds safe 512 KB limit."))
    }
    return runCatching {
      val obj = JSONObject(jsonStr)
      val schema = obj.optInt("schemaVersion", 1)
      if (schema < 1 || schema > SonicThemeConfig.CURRENT_SCHEMA_VERSION) {
        throw IllegalArgumentException("Unsupported theme schema version: $schema")
      }
      val name = obj.optString("name", "").trim()
      if (name.isBlank()) {
        throw IllegalArgumentException("Theme JSON must contain a non-empty 'name' field.")
      }
      val id = obj.optString("id", name.lowercase().replace(Regex("[^a-z0-9]+"), "_")).trim()
      val shapeStr = obj.optString("dialpadShapeStyle", defaultTemplate.dialpadShapeStyle.name)
      val shape = runCatching { DialpadShapeStyle.valueOf(shapeStr) }.getOrDefault(defaultTemplate.dialpadShapeStyle)

      val overridesMap = LinkedHashMap<ThemeTargetScreen, ScreenThemeOverride>()
      val ovRoot = obj.optJSONObject("screenOverrides")
      if (ovRoot != null) {
        val keys = ovRoot.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val screen = runCatching { ThemeTargetScreen.valueOf(k) }.getOrNull() ?: continue
          val sObj = ovRoot.optJSONObject(k) ?: continue
          val btnMap = LinkedHashMap<String, ButtonStyleConfig>()
          val btnsObj = sObj.optJSONObject("buttons")
          if (btnsObj != null) {
            val bKeys = btnsObj.keys()
            while (bKeys.hasNext()) {
              val bk = bKeys.next()
              val bObj = btnsObj.optJSONObject(bk) ?: continue
              btnMap[bk] = buttonStyleFromJson(bk, bObj)
            }
          }
          overridesMap[screen] = ScreenThemeOverride.sanitize(
            ScreenThemeOverride(
              bgColorArgb = sObj.optString("bgColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, defaultTemplate.backgroundColorArgb) },
              surfaceColorArgb = sObj.optString("surfaceColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, defaultTemplate.surfaceColorArgb) },
              accentColorArgb = sObj.optString("accentColor", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, defaultTemplate.accentColorArgb) },
              textPrimaryArgb = sObj.optString("textPrimary", "").takeIf { it.isNotBlank() }?.let { parseHexColor(it, defaultTemplate.textPrimaryArgb) },
              bgImage = imageTransformFromJson(sObj.optJSONObject("bgImage")),
              glassOpacity = if (sObj.has("glassOpacity")) sObj.optDouble("glassOpacity", 0.75).toFloat() else null,
              blurIntensity = if (sObj.has("blurIntensity")) sObj.optDouble("blurIntensity", 14.0).toFloat() else null,
              cornerRadiusDp = if (sObj.has("cornerRadiusDp")) sObj.optInt("cornerRadiusDp", 24) else null,
              buttons = btnMap
            )
          )
        }
      }

      val callLayoutsMap = LinkedHashMap<CallScreenSlot, CallScreenLayoutConfig>()
      val layoutsRoot = obj.optJSONObject("callLayouts")
      if (layoutsRoot != null) {
        val lKeys = layoutsRoot.keys()
        while (lKeys.hasNext()) {
          val k = lKeys.next()
          val slot = runCatching { CallScreenSlot.valueOf(k) }.getOrNull() ?: continue
          val lObj = layoutsRoot.optJSONObject(k) ?: continue
          callLayoutsMap[slot] = callLayoutFromJson(slot, lObj)
        }
      }

      val typoPreset = runCatching {
        TypographyPresetId.valueOf(obj.optString("typographyPreset", TypographyPresetId.LIQUID_GLASS.name))
      }.getOrDefault(TypographyPresetId.LIQUID_GLASS)

      val elementTypoMap = LinkedHashMap<TextElementId, ElementTypographyConfig>()
      obj.optJSONObject("elementTypography")?.let { typoRoot ->
        val tKeys = typoRoot.keys()
        while (tKeys.hasNext()) {
          val k = tKeys.next()
          val elId = runCatching { TextElementId.valueOf(k) }.getOrNull() ?: continue
          val tObj = typoRoot.optJSONObject(k) ?: continue
          elementTypoMap[elId] = SonicStudioSerializer.typographyFromJson(elId, tObj)
        }
      }

      val visualElsMap = LinkedHashMap<VisualElementId, VisualElementConfig>()
      obj.optJSONObject("visualElements")?.let { visRoot ->
        val vKeys = visRoot.keys()
        while (vKeys.hasNext()) {
          val k = vKeys.next()
          val vId = runCatching { VisualElementId.valueOf(k) }.getOrNull() ?: continue
          val vObj = visRoot.optJSONObject(k) ?: continue
          visualElsMap[vId] = SonicStudioSerializer.visualElementFromJson(vId, vObj)
        }
      }

      val timelinesMap = LinkedHashMap<AnimationEventTarget, TimelineAnimationConfig>()
      obj.optJSONObject("timelineAnimations")?.let { animRoot ->
        val aKeys = animRoot.keys()
        while (aKeys.hasNext()) {
          val k = aKeys.next()
          val evt = runCatching { AnimationEventTarget.valueOf(k) }.getOrNull() ?: continue
          val aObj = animRoot.optJSONObject(k) ?: continue
          SonicStudioSerializer.timelineFromJson(aObj)?.let { timelinesMap[evt] = it }
        }
      }

      SonicThemeConfig.sanitize(
        SonicThemeConfig(
          schemaVersion = SonicThemeConfig.CURRENT_SCHEMA_VERSION,
          id = id,
          name = name,
          isBuiltIn = obj.optBoolean("isBuiltIn", false),
          isDark = obj.optBoolean("isDark", defaultTemplate.isDark),
          primaryColorArgb = parseHexColor(obj.optString("primaryColor", ""), defaultTemplate.primaryColorArgb),
          secondaryColorArgb = parseHexColor(obj.optString("secondaryColor", ""), defaultTemplate.secondaryColorArgb),
          accentColorArgb = parseHexColor(obj.optString("accentColor", ""), defaultTemplate.accentColorArgb),
          backgroundColorArgb = parseHexColor(obj.optString("backgroundColor", ""), defaultTemplate.backgroundColorArgb),
          surfaceColorArgb = parseHexColor(obj.optString("surfaceColor", ""), defaultTemplate.surfaceColorArgb),
          elevatedSurfaceColorArgb = parseHexColor(obj.optString("elevatedSurfaceColor", ""), defaultTemplate.elevatedSurfaceColorArgb),
          dividerColorArgb = parseHexColor(obj.optString("dividerColor", ""), defaultTemplate.dividerColorArgb),
          textPrimaryArgb = parseHexColor(obj.optString("textPrimary", ""), defaultTemplate.textPrimaryArgb),
          textSecondaryArgb = parseHexColor(obj.optString("textSecondary", ""), defaultTemplate.textSecondaryArgb),
          callButtonColorArgb = parseHexColor(obj.optString("callButtonColor", ""), defaultTemplate.callButtonColorArgb),
          declineButtonColorArgb = parseHexColor(obj.optString("declineButtonColor", ""), defaultTemplate.declineButtonColorArgb),
          dialpadButtonColorArgb = parseHexColor(obj.optString("dialpadButtonColor", ""), defaultTemplate.dialpadButtonColorArgb),
          dialpadTextColorArgb = parseHexColor(obj.optString("dialpadTextColor", ""), defaultTemplate.dialpadTextColorArgb),
          dynamicIslandBgArgb = parseHexColor(obj.optString("dynamicIslandBg", ""), defaultTemplate.dynamicIslandBgArgb),
          dynamicIslandAccentArgb = parseHexColor(obj.optString("dynamicIslandAccent", ""), defaultTemplate.dynamicIslandAccentArgb),
          dynamicIslandCornerRadiusDp = obj.optInt("dynamicIslandCornerRadiusDp", defaultTemplate.dynamicIslandCornerRadiusDp),
          dynamicIslandAlpha = obj.optDouble("dynamicIslandAlpha", defaultTemplate.dynamicIslandAlpha.toDouble()).toFloat(),
          cornerRadiusDp = obj.optInt("cornerRadiusDp", defaultTemplate.cornerRadiusDp),
          cardAlpha = obj.optDouble("cardAlpha", defaultTemplate.cardAlpha.toDouble()).toFloat(),
          dialpadShapeStyle = shape,
          fontStyleName = obj.optString("fontStyleName", defaultTemplate.fontStyleName),
          numberFontStyleName = obj.optString("numberFontStyleName", defaultTemplate.numberFontStyleName),
          animationSpeedName = obj.optString("animationSpeedName", defaultTemplate.animationSpeedName),
          gradientEnabled = obj.optBoolean("gradientEnabled", defaultTemplate.gradientEnabled),
          gradientStartArgb = parseHexColor(obj.optString("gradientStart", ""), defaultTemplate.gradientStartArgb),
          gradientEndArgb = parseHexColor(obj.optString("gradientEnd", ""), defaultTemplate.gradientEndArgb),
          glassEnabled = obj.optBoolean("glassEnabled", defaultTemplate.glassEnabled),
          glassOpacity = obj.optDouble("glassOpacity", defaultTemplate.glassOpacity.toDouble()).toFloat(),
          blurRadiusDp = obj.optDouble("blurRadiusDp", defaultTemplate.blurRadiusDp.toDouble()).toFloat(),
          specularHighlightAlpha = obj.optDouble("specularHighlightAlpha", defaultTemplate.specularHighlightAlpha.toDouble()).toFloat(),
          fontSizeScale = obj.optDouble("fontSizeScale", defaultTemplate.fontSizeScale.toDouble()).toFloat(),
          letterSpacingSp = obj.optDouble("letterSpacingSp", defaultTemplate.letterSpacingSp.toDouble()).toFloat(),
          boldTypography = obj.optBoolean("boldTypography", defaultTemplate.boldTypography),
          cardElevationDp = obj.optInt("cardElevationDp", defaultTemplate.cardElevationDp),
          useDynamicSystemColors = obj.optBoolean("useDynamicSystemColors", defaultTemplate.useDynamicSystemColors),
          dustbinBgArgb = parseHexColor(obj.optString("dustbinBg", ""), defaultTemplate.dustbinBgArgb),
          dustbinAccentArgb = parseHexColor(obj.optString("dustbinAccent", ""), defaultTemplate.dustbinAccentArgb),
          dustbinCornerRadiusDp = obj.optInt("dustbinCornerRadiusDp", defaultTemplate.dustbinCornerRadiusDp),
          dustbinSizeDp = obj.optInt("dustbinSizeDp", defaultTemplate.dustbinSizeDp),
          globalBgImage = imageTransformFromJson(obj.optJSONObject("globalBgImage")),
          screenOverrides = overridesMap,
          callLayouts = callLayoutsMap,
          typographyPreset = typoPreset,
          elementTypography = elementTypoMap,
          visualElements = visualElsMap,
          dialPadDesign = SonicStudioSerializer.dialPadFromJson(obj.optJSONObject("dialPadDesign")),
          incomingPresentation = SonicStudioSerializer.incomingPresentationFromJson(obj.optJSONObject("incomingPresentation")),
          callExperience = CallExperienceSerializer.fromJson(
            obj.optJSONObject("callExperience"),
            SonicStudioSerializer.incomingPresentationFromJson(obj.optJSONObject("incomingPresentation"))
          ),
          appAppearance = SonicStudioSerializer.appAppearanceFromJson(obj.optJSONObject("appAppearance")),
          timelineAnimations = timelinesMap,
          version = obj.optInt("version", 1),
          sourceLabel = obj.optString("sourceLabel", "Imported")
        )
      )
    }
  }

  fun listToJson(list: List<SonicThemeConfig>): String {
    val arr = JSONArray()
    list.forEach { arr.put(JSONObject(toJson(it))) }
    return arr.toString()
  }

  fun listFromJson(jsonStr: String): List<SonicThemeConfig> {
    if (jsonStr.isBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(jsonStr)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          fromJson(obj.toString()).getOrNull()?.let { add(it) }
        }
      }
    }.getOrDefault(emptyList())
  }
}
