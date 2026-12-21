package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.theme.ElementTextAlignment
import com.example.sonicdialer.theme.ElementTypographyConfig
import com.example.sonicdialer.theme.TextElementId

val PlusJakartaSansFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val InterFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))
val SpaceGroteskFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val OutfitFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))

fun FontChoice.toFontFamily(): FontFamily = when (this) {
  FontChoice.PLUS_JAKARTA -> PlusJakartaSansFamily
  FontChoice.INTER -> InterFamily
  FontChoice.SPACE_GROTESK -> SpaceGroteskFamily
  FontChoice.JETBRAINS_MONO -> JetBrainsMonoFamily
  FontChoice.OUTFIT -> OutfitFamily
  FontChoice.SYSTEM -> FontFamily.Default
}

fun ElementTypographyConfig.toComposeTextStyle(
  baseStyle: TextStyle,
  resolvedFamily: FontFamily,
  fallbackColor: Color = Color.Unspecified
): TextStyle {
  val resolvedColor = textColorArgb?.let { Color(it).copy(alpha = opacity) }
    ?: if (fallbackColor != Color.Unspecified) fallbackColor.copy(alpha = opacity) else baseStyle.color
  val textAlign = when (alignment) {
    ElementTextAlignment.START -> TextAlign.Start
    ElementTextAlignment.CENTER -> TextAlign.Center
    ElementTextAlignment.END -> TextAlign.End
  }
  val shadowObj = if (shadowEnabled) {
    Shadow(
      color = Color(shadowColorArgb),
      offset = Offset(0f, 2f),
      blurRadius = shadowRadiusDp.coerceAtLeast(1f) * 2.5f
    )
  } else {
    baseStyle.shadow
  }
  return baseStyle.copy(
    fontFamily = resolvedFamily,
    fontWeight = FontWeight(weight.coerceIn(100, 900)),
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp * lineHeightMultiplier.coerceIn(0.85f, 2.2f)).sp,
    letterSpacing = letterSpacingSp.sp,
    color = resolvedColor,
    textAlign = textAlign,
    shadow = shadowObj
  )
}

fun buildSonicTypography(
  contactFont: FontChoice,
  numberFont: FontChoice,
  fontScale: Float = 1.0f,
  letterSpacingExtra: Float = 0f,
  forceBold: Boolean = false,
  resolvedElementFamilies: Map<TextElementId, Pair<ElementTypographyConfig, FontFamily>> = emptyMap()
): Typography {
  val bodyFam = contactFont.toFontFamily()
  val numFam = numberFont.toFontFamily()
  val s = fontScale.coerceIn(0.85f, 1.35f)
  fun w(defaultWeight: FontWeight): FontWeight = if (forceBold) FontWeight.Bold else defaultWeight
  fun spScaled(base: Float) = (base * s).sp
  fun lineScaled(base: Float) = (base * s).sp

  fun applyOverride(id: TextElementId, base: TextStyle): TextStyle {
    val pair = resolvedElementFamilies[id] ?: return base
    return pair.first.toComposeTextStyle(base, pair.second)
  }

  return Typography(
    displayLarge = applyOverride(
      TextElementId.DIALPAD_NUMBERS,
      TextStyle(
        fontFamily = numFam,
        fontWeight = w(FontWeight.Medium),
        fontSize = spScaled(38f),
        lineHeight = lineScaled(44f),
        letterSpacing = (-0.5f + letterSpacingExtra).sp
      )
    ),
    displayMedium = TextStyle(
      fontFamily = resolvedElementFamilies[TextElementId.DIALPAD_NUMBERS]?.second ?: numFam,
      fontWeight = w(FontWeight.Medium),
      fontSize = spScaled(30f),
      lineHeight = lineScaled(36f),
      letterSpacing = letterSpacingExtra.sp
    ),
    headlineMedium = applyOverride(
      TextElementId.CALLER_NAME,
      TextStyle(
        fontFamily = bodyFam,
        fontWeight = w(FontWeight.SemiBold),
        fontSize = spScaled(24f),
        lineHeight = lineScaled(30f),
        letterSpacing = letterSpacingExtra.sp
      )
    ),
    titleLarge = applyOverride(
      TextElementId.HOME_HEADINGS,
      TextStyle(
        fontFamily = bodyFam,
        fontWeight = w(FontWeight.SemiBold),
        fontSize = spScaled(20f),
        lineHeight = lineScaled(26f),
        letterSpacing = letterSpacingExtra.sp
      )
    ),
    titleMedium = applyOverride(
      TextElementId.SETTINGS_HEADINGS,
      TextStyle(
        fontFamily = bodyFam,
        fontWeight = w(FontWeight.Medium),
        fontSize = spScaled(16f),
        lineHeight = lineScaled(22f),
        letterSpacing = letterSpacingExtra.sp
      )
    ),
    bodyLarge = TextStyle(
      fontFamily = bodyFam,
      fontWeight = w(FontWeight.Normal),
      fontSize = spScaled(15f),
      lineHeight = lineScaled(21f),
      letterSpacing = letterSpacingExtra.sp
    ),
    bodyMedium = applyOverride(
      TextElementId.CALLER_NUMBER,
      TextStyle(
        fontFamily = bodyFam,
        fontWeight = w(FontWeight.Normal),
        fontSize = spScaled(13f),
        lineHeight = lineScaled(18f),
        letterSpacing = letterSpacingExtra.sp
      )
    ),
    labelLarge = applyOverride(
      TextElementId.BUTTON_LABELS,
      TextStyle(
        fontFamily = numFam,
        fontWeight = w(FontWeight.Medium),
        fontSize = spScaled(14f),
        lineHeight = lineScaled(18f),
        letterSpacing = letterSpacingExtra.sp
      )
    ),
    labelSmall = applyOverride(
      TextElementId.NAV_LABELS,
      TextStyle(
        fontFamily = bodyFam,
        fontWeight = w(FontWeight.Medium),
        fontSize = spScaled(11f),
        lineHeight = lineScaled(15f),
        letterSpacing = letterSpacingExtra.sp
      )
    )
  )
}

val Typography = buildSonicTypography(FontChoice.PLUS_JAKARTA, FontChoice.SPACE_GROTESK)

