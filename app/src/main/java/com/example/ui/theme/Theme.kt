package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SonicThemeMode
import com.example.sonicdialer.theme.AppColorPaletteConfig
import com.example.sonicdialer.theme.ElementTypographyConfig
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.TextElementId

data class SonicExtendedColors(
  val callGreen: Color = EmeraldCall,
  val declineRed: Color = MutedRedDecline,
  val warningAmber: Color = SoftAmberWarn,
  val dividerSubtle: Color = AmoledDivider,
  val cardElevated: Color = AmoledSurfaceElevated,
  val settings: SonicSettings = SonicSettings(),
  val themeConfig: SonicThemeConfig = SonicThemePresets.LIQUID_GLASS,
  val palette: AppColorPaletteConfig = AppColorPaletteConfig(),
  val customFonts: List<CustomFontEntity> = emptyList(),
  val fontEngine: FontEngine? = null
) {
  fun fontFamilyFor(id: TextElementId, fallback: FontFamily = FontFamily.Default): FontFamily {
    val spec = themeConfig.resolveTextStyle(id)
    val engine = fontEngine
    return if (engine != null && spec.fontId.isNotBlank()) {
      engine.resolveComposeFontFamily(spec.fontId, customFonts, fallback)
    } else if (spec.fontId.startsWith("builtin:")) {
      runCatching { FontChoice.valueOf(spec.fontId.removePrefix("builtin:")) }.getOrNull()?.toFontFamily() ?: fallback
    } else {
      fallback
    }
  }

  fun textStyleFor(
    id: TextElementId,
    base: TextStyle,
    fallbackFamily: FontFamily = FontFamily.Default,
    fallbackColor: Color = Color.Unspecified
  ): TextStyle {
    val spec = themeConfig.resolveTextStyle(id)
    val fam = fontFamilyFor(id, fallbackFamily)
    return spec.toComposeTextStyle(base, fam, fallbackColor)
  }

  fun transformedText(id: TextElementId, raw: String): String {
    val spec = themeConfig.resolveTextStyle(id)
    return ElementTypographyConfig.applyTransform(raw, spec.transform)
  }
}

val LocalSonicColors = staticCompositionLocalOf { SonicExtendedColors() }

@Composable
fun SonicDialerTheme(
  settings: SonicSettings = SonicSettings(),
  themeConfig: SonicThemeConfig? = null,
  customFonts: List<CustomFontEntity> = emptyList(),
  fontEngine: FontEngine? = null,
  content: @Composable () -> Unit
) {
  val context = LocalContext.current
  val activeConfig = themeConfig ?: when (settings.themeMode) {
    SonicThemeMode.SUPER_AMOLED -> SonicThemePresets.AMOLED_BLACK.copy(
      accentColorArgb = settings.accentColorArgb,
      callButtonColorArgb = settings.callButtonColorArgb,
      declineButtonColorArgb = settings.declineButtonColorArgb,
      numberFontStyleName = settings.numberFont.name,
      fontStyleName = settings.contactFont.name
    )
    SonicThemeMode.CLASSIC_DARK -> SonicThemePresets.DARK_LIQUID_GLASS.copy(
      backgroundColorArgb = ClassicDarkBg.value.toLong(),
      surfaceColorArgb = ClassicDarkSurface.value.toLong(),
      elevatedSurfaceColorArgb = ClassicDarkElevated.value.toLong(),
      dividerColorArgb = 0xFF2D3138L,
      accentColorArgb = settings.accentColorArgb,
      callButtonColorArgb = settings.callButtonColorArgb,
      declineButtonColorArgb = settings.declineButtonColorArgb,
      numberFontStyleName = settings.numberFont.name,
      fontStyleName = settings.contactFont.name
    )
    SonicThemeMode.LIGHT -> SonicThemePresets.LIGHT_GLASS.copy(
      accentColorArgb = settings.accentColorArgb,
      callButtonColorArgb = settings.callButtonColorArgb,
      declineButtonColorArgb = settings.declineButtonColorArgb,
      numberFontStyleName = settings.numberFont.name,
      fontStyleName = settings.contactFont.name
    )
  }

  val palette = remember(activeConfig) { activeConfig.resolveEffectiveColorPalette() }
  val accent = Color(palette.accentArgb)
  val primary = Color(palette.primaryArgb)
  val secondary = Color(palette.secondaryArgb)
  val callColor = Color(activeConfig.callButtonColorArgb)
  val declineColor = Color(activeConfig.declineButtonColorArgb)
  val bg = Color(palette.backgroundArgb)
  val surface = Color(palette.surfaceArgb)
  val elevated = Color(palette.cardArgb)
  val divider = Color(palette.borderArgb)
  val textPrimary = Color(palette.textPrimaryArgb)
  val textSecondary = Color(palette.textSecondaryArgb)

  val colorScheme = when {
    activeConfig.useDynamicSystemColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (activeConfig.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    activeConfig.isDark -> {
      darkColorScheme(
        primary = primary,
        onPrimary = Color.Black,
        secondary = secondary,
        onSecondary = Color.Black,
        tertiary = accent,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = elevated,
        onSurfaceVariant = textSecondary,
        outline = divider,
        error = declineColor,
        onError = Color.White
      )
    }
    else -> {
      lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        secondary = secondary,
        onSecondary = Color.White,
        tertiary = accent,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = elevated,
        onSurfaceVariant = textSecondary,
        outline = divider,
        error = declineColor,
        onError = Color.White
      )
    }
  }

  val contactFont = runCatching { FontChoice.valueOf(activeConfig.fontStyleName) }
    .getOrDefault(settings.contactFont)
  val numberFont = runCatching { FontChoice.valueOf(activeConfig.numberFontStyleName) }
    .getOrDefault(settings.numberFont)

  val extended = SonicExtendedColors(
    callGreen = callColor,
    declineRed = declineColor,
    warningAmber = SoftAmberWarn,
    dividerSubtle = divider,
    cardElevated = elevated,
    settings = settings.copy(
      accentColorArgb = palette.accentArgb,
      callButtonColorArgb = activeConfig.callButtonColorArgb,
      declineButtonColorArgb = activeConfig.declineButtonColorArgb,
      contactFont = contactFont,
      numberFont = numberFont
    ),
    themeConfig = activeConfig,
    palette = palette,
    customFonts = customFonts,
    fontEngine = fontEngine
  )

  val resolvedElementFamilies = remember(activeConfig, customFonts, fontEngine) {
    TextElementId.entries.associateWith { id ->
      val spec = activeConfig.resolveTextStyle(id)
      val fallback = if (id == TextElementId.DIALPAD_NUMBERS || id == TextElementId.CALLER_NUMBER) {
        numberFont.toFontFamily()
      } else {
        contactFont.toFontFamily()
      }
      val fam = extended.fontFamilyFor(id, fallback)
      spec to fam
    }
  }

  val typography = buildSonicTypography(
    contactFont = contactFont,
    numberFont = numberFont,
    fontScale = activeConfig.fontSizeScale,
    letterSpacingExtra = activeConfig.letterSpacingSp,
    forceBold = activeConfig.boldTypography,
    resolvedElementFamilies = resolvedElementFamilies
  )

  CompositionLocalProvider(LocalSonicColors provides extended) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      content = content
    )
  }
}

