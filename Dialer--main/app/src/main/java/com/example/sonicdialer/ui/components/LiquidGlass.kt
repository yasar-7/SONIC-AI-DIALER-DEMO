package com.example.sonicdialer.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.sonicdialer.theme.AppLogoBrandingConfig
import com.example.sonicdialer.theme.ImageFitMode
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.ui.theme.LocalSonicColors
import java.io.File

/**
 * Custom reverse water-droplet Shape used while dragging an incoming call card upward.
 * Top edge tapers gently inward with smooth cubic Bezier shoulders while the bottom forms
 * a rounded fluid droplet bulb.
 */
class LiquidDropletShape(
  private val morphProgress: Float,
  private val cornerRadiusDp: Float = 28f
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density
  ): Outline {
    val p = morphProgress.coerceIn(0f, 1f)
    if (p <= 0.02f) {
      val r = with(density) { cornerRadiusDp.dp.toPx() }.coerceAtMost(size.minDimension / 2f)
      return Outline.Rounded(
        androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r))
      )
    }

    val w = size.width
    val h = size.height
    val topFactor = LiquidDropletMath.topWidthRatio(p)
    val neckFactor = LiquidDropletMath.bottomNeckPinchRatio(p)
    val topInset = (w * (1f - topFactor)) * 0.5f
    val midInset = (w * (1f - neckFactor)) * 0.5f
    val rPx = with(density) { cornerRadiusDp.dp.toPx() }.coerceAtMost(w * 0.35f)

    val path = Path().apply {
      moveTo(w * 0.5f, 0f)
      cubicTo(
        w * 0.5f + (w * 0.25f * topFactor), 0f,
        w - topInset, h * 0.16f,
        w - midInset, h * 0.54f
      )
      cubicTo(
        w - midInset * 0.5f, h * 0.85f,
        w - rPx * 0.3f, h,
        w * 0.5f, h
      )
      cubicTo(
        rPx * 0.3f, h,
        midInset * 0.5f, h * 0.85f,
        midInset, h * 0.54f
      )
      cubicTo(
        topInset, h * 0.16f,
        w * 0.5f - (w * 0.25f * topFactor), 0f,
        w * 0.5f, 0f
      )
      close()
    }
    return Outline.Generic(path)
  }
}

/**
 * Apple-inspired Liquid Glass translucent surface:
 * - Translucent tinted layer respecting active theme & low-RAM settings
 * - Specular top/bottom rim refraction highlight
 * - Optional interactive spring bounce & long-press customization trigger
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassSurface(
  modifier: Modifier = Modifier,
  shape: Shape? = null,
  cornerRadius: Dp? = null,
  baseColor: Color? = null,
  accentTint: Color? = null,
  glassOpacityOverride: Float? = null,
  specularOverride: Float? = null,
  onClick: (() -> Unit)? = null,
  onLongPressCustomize: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit
) {
  val sonic = LocalSonicColors.current
  val cfg = sonic.themeConfig
  val radius = cornerRadius ?: cfg.cornerRadiusDp.dp
  val resolvedShape = shape ?: RoundedCornerShape(radius)
  val effectiveGlass = if (cfg.glassEnabled) {
    (glassOpacityOverride ?: cfg.glassOpacity) * sonic.settings.liquidGlassIntensity.coerceIn(0.45f, 1.0f)
  } else {
    1.0f
  }
  val resolvedBase = (baseColor ?: MaterialTheme.colorScheme.surface)
    .copy(alpha = effectiveGlass.coerceIn(0.28f, 0.98f))
  val resolvedAccent = accentTint ?: Color(cfg.accentColorArgb)
  val specularAlpha = if (cfg.glassEnabled) {
    specularOverride ?: cfg.specularHighlightAlpha
  } else {
    0.12f
  }

  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val disableMotion = sonic.settings.lowRamMode ||
    sonic.settings.perfReduceMotion ||
    (sonic.settings.gameModeEnabled && sonic.settings.gameModePauseHeavyAnimations)
  val scale by animateFloatAsState(
    targetValue = if (pressed && onClick != null && !disableMotion) 0.97f else 1.0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "glass_press_scale"
  )

  val clickModifier = when {
    onClick != null && onLongPressCustomize != null && sonic.settings.longPressCustomizationEnabled -> {
      Modifier.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
        onLongClick = onLongPressCustomize
      )
    }
    onClick != null -> {
      Modifier.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
        onLongClick = null
      )
    }
    onLongPressCustomize != null && sonic.settings.longPressCustomizationEnabled -> {
      Modifier.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {},
        onLongClick = onLongPressCustomize
      )
    }
    else -> Modifier
  }

  val rimBrush = Brush.verticalGradient(
    colors = listOf(
      Color.White.copy(alpha = (specularAlpha * 0.95f).coerceIn(0.08f, 0.72f)),
      resolvedAccent.copy(alpha = (specularAlpha * 0.28f).coerceIn(0.04f, 0.30f)),
      Color.White.copy(alpha = (specularAlpha * 0.55f).coerceIn(0.05f, 0.45f))
    )
  )

  val sheenBrush = Brush.verticalGradient(
    colors = listOf(
      Color.White.copy(alpha = if (cfg.isDark) 0.11f * specularAlpha else 0.34f * specularAlpha),
      Color.Transparent,
      resolvedAccent.copy(alpha = if (cfg.glassEnabled && !(sonic.settings.gameModeEnabled && sonic.settings.gameModeDisableGlassBlur)) 0.06f else 0f)
    )
  )

  Box(
    modifier = modifier
      .scale(scale)
      .clip(resolvedShape)
      .background(resolvedBase)
      .background(sheenBrush)
      .border(1.dp, rimBrush, resolvedShape)
      .then(clickModifier),
    content = content
  )
}

/**
 * Renders a user-selected background image with full zoom, offset, rotation,
 * blur (API 31+ safe), brightness/contrast matrix, and tinted readability overlay.
 */
@Composable
fun ThemeBackgroundImageLayer(
  transform: ImageTransformConfig?,
  lowRamMode: Boolean,
  modifier: Modifier = Modifier
) {
  if (transform == null || !transform.hasImage) return
  if (!ThemeAssetStorage.fileExists(transform.imagePath)) return
  val sonic = LocalSonicColors.current
  val disableBlur = lowRamMode || (sonic.settings.gameModeEnabled && sonic.settings.gameModeDisableGlassBlur)

  val contentScale = when (transform.fitMode) {
    ImageFitMode.FILL -> ContentScale.Crop
    ImageFitMode.FIT -> ContentScale.Fit
    ImageFitMode.CENTER -> ContentScale.Inside
  }

  val colorFilter = remember(transform.brightness, transform.contrast, transform.saturation) {
    ColorFilter.colorMatrix(
      ColorMatrix(
        ColorMatrixMath.buildAdjustMatrix(
          brightness = transform.brightness,
          contrast = transform.contrast,
          saturation = transform.saturation
        )
      )
    )
  }

  val blurPx = if (!disableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && transform.blurDp > 0.5f) {
    transform.blurDp.coerceIn(0f, 25f) * 2.5f
  } else {
    0f
  }

  Box(modifier = modifier.fillMaxSize()) {
    AsyncImage(
      model = File(transform.imagePath),
      contentDescription = null,
      contentScale = contentScale,
      colorFilter = colorFilter,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          scaleX = transform.zoom
          scaleY = transform.zoom
          translationX = transform.offsetX
          translationY = transform.offsetY
          rotationZ = transform.rotationDeg
          alpha = transform.opacity
          if (blurPx > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            renderEffect = BlurEffect(blurPx, blurPx)
          }
        }
    )
    if (transform.overlayAlpha > 0.01f) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(transform.overlayColorArgb).copy(alpha = transform.overlayAlpha))
      )
    }
  }
}

data class LiquidNavItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

/**
 * Floating Apple-style Liquid Glass pill navigation bar matching the attached reference aesthetics:
 * translucent dark/tinted capsule with a glowing specular-rimmed active pill.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassNavBar(
  items: List<LiquidNavItem>,
  currentRoute: String,
  onSelectRoute: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  val cfg = sonic.themeConfig
  val palette = sonic.palette
  val accent = Color(palette.selectedStateArgb)
  val navBaseColor = if (palette.overrideActive) Color(palette.bottomNavArgb) else Color(cfg.dynamicIslandBgArgb)
  val navLabelBase = MaterialTheme.typography.labelSmall
  val navTextStyle = remember(sonic.themeConfig, sonic.customFonts, navLabelBase) {
    sonic.textStyleFor(TextElementId.NAV_LABELS, navLabelBase)
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center
  ) {
    LiquidGlassSurface(
      shape = RoundedCornerShape(34.dp),
      baseColor = navBaseColor,
      accentTint = accent,
      glassOpacityOverride = (cfg.glassOpacity + 0.08f).coerceAtMost(0.94f),
      modifier = Modifier
        .widthIn(max = 540.dp)
        .fillMaxWidth()
        .height(66.dp)
        .testTag("liquid_glass_nav_bar")
    ) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        items.forEach { item ->
          val selected = currentRoute == item.route
          val itemBg = if (selected) {
            Brush.verticalGradient(
              listOf(
                Color.White.copy(alpha = if (cfg.isDark) 0.16f else 0.65f),
                accent.copy(alpha = 0.24f)
              )
            )
          } else {
            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
          }
          val itemBorder = if (selected) {
            Color.White.copy(alpha = 0.42f)
          } else {
            Color.Transparent
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .height(54.dp)
              .clip(RoundedCornerShape(28.dp))
              .background(itemBg)
              .border(1.dp, itemBorder, RoundedCornerShape(28.dp))
              .combinedClickable(
                onClick = { onSelectRoute(item.route) }
              )
              .testTag("nav_${item.route}"),
            contentAlignment = Alignment.Center
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = if (selected) {
                  if (cfg.isDark) Color.White else accent
                } else {
                  Color(palette.iconArgb).copy(alpha = 0.68f)
                },
                modifier = Modifier.size(21.dp)
              )
              Text(
                text = sonic.transformedText(TextElementId.NAV_LABELS, item.label),
                style = navTextStyle,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                  if (cfg.isDark) Color.White else accent
                } else {
                  Color(palette.textSecondaryArgb)
                },
                maxLines = 1
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Bottom customizable Popup Dustbin shown when dragging Dynamic Island or compact call pills.
 */
@Composable
fun PopupDustbinTarget(
  isHovered: Boolean,
  themeConfig: SonicThemeConfig,
  modifier: Modifier = Modifier
) {
  val scale by animateFloatAsState(
    targetValue = if (isHovered) 1.14f else 1.0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "dustbin_hover"
  )
  val bgColor = if (isHovered) Color(themeConfig.dustbinAccentArgb) else Color(themeConfig.dustbinBgArgb)
  val radius = themeConfig.dustbinCornerRadiusDp.dp
  val btnHeight = themeConfig.dustbinSizeDp.dp

  Box(
    modifier = modifier
      .scale(scale)
      .height(btnHeight)
      .clip(RoundedCornerShape(radius))
      .background(bgColor.copy(alpha = 0.90f))
      .border(
        width = if (isHovered) 2.dp else 1.dp,
        color = if (isHovered) Color.White else Color.White.copy(alpha = 0.35f),
        shape = RoundedCornerShape(radius)
      )
      .drawBehind {
        drawRoundRect(
          color = Color.White.copy(alpha = 0.25f),
          topLeft = Offset(1f, 1f),
          size = Size(size.width - 2f, size.height * 0.45f),
          cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
          style = Stroke(width = 1f)
        )
      }
      .padding(horizontal = 20.dp)
      .testTag("popup_dustbin_target"),
    contentAlignment = Alignment.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = Icons.Default.DeleteOutline,
        contentDescription = "Hide floating call pill",
        tint = Color.White,
        modifier = Modifier.size(20.dp)
      )
      Text(
        text = if (isHovered) "Release to Hide Pill" else "Drag here to hide pill",
        style = MaterialTheme.typography.labelLarge,
        color = Color.White
      )
    }
  }
}

/**
 * Renders the customizable app brand mark (preset vector emblem or imported custom PNG/JPG logo)
 * for Splash and Top Header branding.
 */
@Composable
fun SonicBrandBadge(
  branding: AppLogoBrandingConfig,
  size: Dp = 36.dp,
  modifier: Modifier = Modifier
) {
  val shape = RoundedCornerShape(branding.cornerRadiusDp.coerceIn(0, 40).dp)
  val bg = Color(branding.bgColorArgb)
  val accent = Color(branding.accentColorArgb)

  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(bg)
      .border(1.dp, accent.copy(alpha = 0.5f), shape)
      .padding(branding.paddingDp.coerceIn(0, 14).dp),
    contentAlignment = Alignment.Center
  ) {
    if (branding.hasCustomLogo && ThemeAssetStorage.fileExists(branding.customLogoPath)) {
      AsyncImage(
        model = File(branding.customLogoPath),
        contentDescription = branding.brandTitle,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            scaleX = branding.zoom
            scaleY = branding.zoom
            translationX = branding.offsetX
            translationY = branding.offsetY
          }
      )
    } else {
      when (branding.presetId) {
        "emerald_pulse" -> Icon(
          imageVector = Icons.Default.GraphicEq,
          contentDescription = branding.brandTitle,
          tint = accent,
          modifier = Modifier.fillMaxSize(0.76f)
        )
        "cyber_glass" -> Icon(
          imageVector = Icons.Default.Bolt,
          contentDescription = branding.brandTitle,
          tint = accent,
          modifier = Modifier.fillMaxSize(0.74f)
        )
        "minimal_monogram" -> Text(
          text = branding.brandTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = accent
        )
        else -> Icon(
          imageVector = Icons.Default.Call,
          contentDescription = branding.brandTitle,
          tint = accent,
          modifier = Modifier.fillMaxSize(0.68f)
        )
      }
    }
  }
}

