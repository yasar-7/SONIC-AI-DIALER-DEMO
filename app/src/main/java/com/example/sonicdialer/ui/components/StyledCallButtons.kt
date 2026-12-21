package com.example.sonicdialer.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.sonicdialer.theme.ButtonContentPosition
import com.example.sonicdialer.theme.ButtonPressAnimStyle
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.ImageFitMode
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.ThemeAssetStorage
import java.io.File
import kotlin.math.roundToInt

private val OVAL_BUTTON_SHAPE: Shape = GenericShape { size, _ ->
  addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
}

fun buttonShapeFor(cfg: ButtonStyleConfig): Shape = when (cfg.shape) {
  DialpadShapeStyle.CIRCLE -> CircleShape
  DialpadShapeStyle.SQUIRCLE -> RoundedCornerShape(cfg.cornerRadiusDp.coerceIn(10, 26).dp)
  DialpadShapeStyle.PILL -> RoundedCornerShape(50)
  DialpadShapeStyle.OVAL -> OVAL_BUTTON_SHAPE
  DialpadShapeStyle.CUSTOM -> RoundedCornerShape(cfg.cornerRadiusDp.coerceIn(0, 64).dp)
}

fun resolveButtonIcon(iconName: String, fallback: ImageVector): ImageVector = when (iconName) {
  "call" -> Icons.Default.Call
  "call_end" -> Icons.Default.CallEnd
  "mic" -> Icons.Default.Mic
  "speaker" -> Icons.AutoMirrored.Filled.VolumeUp
  "dialpad" -> Icons.Default.Dialpad
  "pause" -> Icons.Default.Pause
  else -> fallback
}

/**
 * Full-bleed edge-to-edge image layer with zero outer-padding gap.
 * Supports zoom, pan offsets, rotation, blur (API 31+), brightness/contrast matrix, and tint overlay.
 */
@Composable
fun StyledImageFillLayer(
  transform: ImageTransformConfig?,
  lowRamMode: Boolean,
  disableBlur: Boolean = false,
  modifier: Modifier = Modifier
) {
  if (transform == null || !transform.hasImage) return
  if (!ThemeAssetStorage.fileExists(transform.imagePath)) return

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

  val blurPx = if (!lowRamMode && !disableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && transform.blurDp > 0.5f) {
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

/**
 * Full-bleed custom call button honoring [ButtonStyleConfig]:
 * shape, aspect ratio, custom width/height, offsets, border, clipped edge-to-edge photo,
 * independent icon/label visibility, size, alignment positions, and press physics.
 */
@Composable
fun StyledCallActionButton(
  config: ButtonStyleConfig?,
  fallbackLabel: String,
  fallbackIcon: ImageVector,
  fallbackBgColor: Color,
  fallbackContentColor: Color,
  lowRamMode: Boolean,
  reduceMotion: Boolean = false,
  disableBlur: Boolean = false,
  isArmed: Boolean = false,
  testTagName: String? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  extraOverlay: (@Composable BoxScope.() -> Unit)? = null
) {
  val cfg = config ?: ButtonStyleConfig(id = fallbackLabel.lowercase())
  if (!cfg.visible) return

  val shape = remember(cfg.shape, cfg.cornerRadiusDp) { buttonShapeFor(cfg) }
  val bgColor = (cfg.bgColorArgb?.let { Color(it) } ?: fallbackBgColor).copy(
    alpha = if (isArmed) 1f else cfg.alpha
  )
  val contentColor = cfg.textColorArgb?.let { Color(it) } ?: fallbackContentColor
  val borderColor = cfg.borderColorArgb?.let { Color(it) }
    ?: if (isArmed) Color.White else Color.White.copy(alpha = 0.42f)
  val resolvedIcon = resolveButtonIcon(cfg.iconName, fallbackIcon)
  val resolvedLabel = cfg.labelText.ifBlank { fallbackLabel }

  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = when {
      reduceMotion || lowRamMode -> 1f
      pressed && cfg.pressAnimStyle == ButtonPressAnimStyle.SPRING_BOUNCE -> 0.92f
      pressed && cfg.pressAnimStyle == ButtonPressAnimStyle.SOFT_GLOW -> 0.96f
      else -> 1f
    },
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "styled_call_btn_scale"
  )

  val heightDp = cfg.heightDp.coerceIn(48, 160).dp
  val widthModifier = when {
    cfg.aspectRatio > 0f -> Modifier.height(heightDp).aspectRatio(cfg.aspectRatio)
    cfg.shape == DialpadShapeStyle.CIRCLE && cfg.widthDp == null -> Modifier.size(heightDp)
    cfg.widthDp != null -> Modifier.width((cfg.widthDp * cfg.widthScale).coerceIn(48f, 300f).dp).height(heightDp)
    else -> Modifier.defaultMinSize(minWidth = (116f * cfg.widthScale).coerceIn(56f, 280f).dp).height(heightDp)
  }

  val borderMod = if (cfg.borderWidthDp > 0.1f) {
    Modifier.border(cfg.borderWidthDp.dp, borderColor, shape)
  } else Modifier

  // Image and clip ALWAYS wrap outside inner content padding so photos fill 100% edge-to-edge.
  Box(
    modifier = modifier
      .offset { IntOffset(cfg.offsetXDp.dp.roundToPx(), cfg.offsetYDp.dp.roundToPx()) }
      .minimumInteractiveComponentSize()
      .scale(pressScale)
      .then(widthModifier)
      .clip(shape)
      .background(bgColor)
      .then(borderMod)
      .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
      .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier),
    contentAlignment = Alignment.Center
  ) {
    StyledImageFillLayer(
      transform = cfg.bgImage,
      lowRamMode = lowRamMode,
      disableBlur = disableBlur,
      modifier = Modifier.matchParentSize()
    )

    if (isArmed) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .background(Color.White.copy(alpha = 0.18f))
      )
    }

    val iconComposable: @Composable () -> Unit = {
      if (cfg.iconVisible) {
        Icon(
          imageVector = resolvedIcon,
          contentDescription = resolvedLabel,
          tint = contentColor,
          modifier = Modifier.size(cfg.iconSizeDp.coerceIn(12, 42).dp)
        )
      }
    }

    val labelComposable: @Composable () -> Unit = {
      if (resolvedLabel.isNotBlank() && !(cfg.shape == DialpadShapeStyle.CIRCLE && cfg.labelText.isBlank() && cfg.iconVisible)) {
        Text(
          text = resolvedLabel,
          color = contentColor,
          fontSize = cfg.fontSizeSp.sp,
          letterSpacing = cfg.letterSpacingSp.sp,
          fontWeight = if (cfg.fontWeightBold) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    val isVertical = cfg.iconPosition == ButtonContentPosition.TOP ||
      cfg.iconPosition == ButtonContentPosition.BOTTOM ||
      cfg.labelPosition == ButtonContentPosition.TOP ||
      cfg.labelPosition == ButtonContentPosition.BOTTOM

    val gap = cfg.spacingDp.coerceIn(0, 24).dp

    Box(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      contentAlignment = Alignment.Center
    ) {
      if (!cfg.iconVisible) {
        labelComposable()
      } else if (isVertical) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          if (cfg.iconPosition == ButtonContentPosition.BOTTOM || cfg.labelPosition == ButtonContentPosition.TOP) {
            labelComposable()
            iconComposable()
          } else {
            iconComposable()
            labelComposable()
          }
        }
      } else if (cfg.iconPosition == ButtonContentPosition.CENTER && cfg.labelPosition == ButtonContentPosition.CENTER) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          iconComposable()
          labelComposable()
        }
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
          if (cfg.iconPosition == ButtonContentPosition.END || cfg.labelPosition == ButtonContentPosition.START) {
            labelComposable()
            iconComposable()
          } else {
            iconComposable()
            labelComposable()
          }
        }
      }
    }

    extraOverlay?.invoke(this)
  }
}
