package com.example.sonicdialer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.model.AnimationSpeedOption
import com.example.sonicdialer.theme.AnimationCurveType
import com.example.sonicdialer.theme.AnimationEffectStyle
import com.example.sonicdialer.theme.KeyframePoint
import com.example.sonicdialer.theme.TimelineAnimationConfig
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class EvaluatedTimelinePose(
  val offsetXDp: Float = 0f,
  val offsetYDp: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val rotationDeg: Float = 0f,
  val alpha: Float = 1f,
  val cornerRadiusDp: Int = 24
)

object TimelineKeyframeMath {
  fun applyCurve(t: Float, curve: AnimationCurveType): Float {
    val x = t.coerceIn(0f, 1f)
    return when (curve) {
      AnimationCurveType.LINEAR -> x
      AnimationCurveType.EASE_OUT_CUBIC -> {
        val inv = 1f - x
        1f - inv * inv * inv
      }
      AnimationCurveType.EASE_IN_OUT -> {
        if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
      }
      AnimationCurveType.SPRING_OVERSHOOT -> {
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val xm1 = x - 1f
        (1f + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1).coerceIn(0f, 1.18f)
      }
      AnimationCurveType.SPRING_SOFT -> {
        val eased = FastOutSlowInEasing.transform(x)
        eased.coerceIn(0f, 1f)
      }
    }
  }

  fun evaluateAt(config: TimelineAnimationConfig, progress: Float): EvaluatedTimelinePose {
    val sorted = config.keyframes.sortedBy { it.fraction }
    if (sorted.isEmpty()) return EvaluatedTimelinePose()
    if (sorted.size == 1) {
      val k = sorted.first()
      return EvaluatedTimelinePose(k.offsetXDp, k.offsetYDp, k.scaleX, k.scaleY, k.rotationDeg, k.alpha, k.cornerRadiusDp)
    }
    val curved = applyCurve(progress, config.curve).coerceIn(0f, 1.2f)
    val clamped = curved.coerceIn(0f, 1f)
    if (clamped <= sorted.first().fraction) {
      val k = sorted.first()
      return EvaluatedTimelinePose(k.offsetXDp, k.offsetYDp, k.scaleX, k.scaleY, k.rotationDeg, k.alpha, k.cornerRadiusDp)
    }
    if (clamped >= sorted.last().fraction) {
      val k = sorted.last()
      val overshoot = curved - 1f
      return EvaluatedTimelinePose(
        offsetXDp = k.offsetXDp,
        offsetYDp = k.offsetYDp - (overshoot * 12f),
        scaleX = k.scaleX + overshoot * 0.14f,
        scaleY = k.scaleY + overshoot * 0.14f,
        rotationDeg = k.rotationDeg,
        alpha = k.alpha,
        cornerRadiusDp = k.cornerRadiusDp
      )
    }
    val upperIdx = sorted.indexOfFirst { it.fraction >= clamped }.coerceAtLeast(1)
    val a = sorted[upperIdx - 1]
    val b = sorted[upperIdx]
    val span = (b.fraction - a.fraction).coerceAtLeast(0.0001f)
    val localT = ((clamped - a.fraction) / span).coerceIn(0f, 1f)
    fun lerp(v0: Float, v1: Float) = v0 + (v1 - v0) * localT
    return EvaluatedTimelinePose(
      offsetXDp = lerp(a.offsetXDp, b.offsetXDp),
      offsetYDp = lerp(a.offsetYDp, b.offsetYDp),
      scaleX = lerp(a.scaleX, b.scaleX),
      scaleY = lerp(a.scaleY, b.scaleY),
      rotationDeg = lerp(a.rotationDeg, b.rotationDeg),
      alpha = lerp(a.alpha, b.alpha).coerceIn(0f, 1f),
      cornerRadiusDp = lerp(a.cornerRadiusDp.toFloat(), b.cornerRadiusDp.toFloat()).roundToInt().coerceIn(0, 64)
    )
  }
}

@Composable
fun rememberTimelineAnimationState(
  config: TimelineAnimationConfig,
  enabled: Boolean,
  triggerKey: Any? = Unit
): EvaluatedTimelinePose {
  if (!enabled) return EvaluatedTimelinePose()
  val progress = remember(config.id, triggerKey) { Animatable(0f) }
  LaunchedEffect(config.id, config.durationMs, config.speedMultiplier, config.delayMs, triggerKey) {
    progress.snapTo(0f)
    if (config.delayMs > 0) delay(config.delayMs.toLong())
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(
        durationMillis = config.effectiveDurationMs(),
        easing = CubicBezierEasing(0.2f, 0.0f, 0.2f, 1.0f)
      )
    )
  }
  return TimelineKeyframeMath.evaluateAt(config, progress.value)
}

/**
 * Lightweight declarative Canvas animation renderer driven by [AnimationEffectStyle].
 * Immediately becomes zero-overhead static render when [enabled] is false (Low-RAM / Game Mode / Reduce Motion).
 */
@Composable
fun SonicAnimationEffectOverlay(
  style: AnimationEffectStyle,
  color: Color,
  intensity: Float = 0.65f,
  periodMs: Int = 1800,
  enabled: Boolean = true,
  speedOption: AnimationSpeedOption = AnimationSpeedOption.SNAPPY,
  modifier: Modifier = Modifier
) {
  if (!enabled || style == AnimationEffectStyle.NONE || speedOption == AnimationSpeedOption.INSTANT) {
    return
  }

  val speedMult = when (speedOption) {
    AnimationSpeedOption.INSTANT -> 0.5f
    AnimationSpeedOption.SNAPPY -> 0.8f
    AnimationSpeedOption.NATURAL -> 1.0f
  }
  val effectivePeriod = (periodMs * speedMult).toInt().coerceIn(500, 5000)

  val transition = rememberInfiniteTransition(label = "sonic_anim_overlay")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = effectivePeriod, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "sonic_anim_phase"
  )

  val safeIntensity = intensity.coerceIn(0.15f, 1.0f)

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return@Canvas
    val minDim = minOf(w, h)
    val center = Offset(w / 2f, h / 2f)

    when (style) {
      AnimationEffectStyle.NONE -> Unit

      AnimationEffectStyle.PULSE_GLOW -> {
        val wave = 0.5f - 0.5f * cos(phase * 2f * PI.toFloat())
        val radius = minDim * (0.38f + 0.14f * wave)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              color.copy(alpha = (0.28f * safeIntensity) * (0.5f + 0.5f * wave)),
              Color.Transparent
            ),
            center = center,
            radius = radius
          ),
          radius = radius,
          center = center
        )
      }

      AnimationEffectStyle.RIPPLE_WAVE -> {
        val r = minDim * (0.22f + 0.28f * phase)
        val alpha = (1f - phase) * 0.65f * safeIntensity
        drawCircle(
          color = color.copy(alpha = alpha),
          radius = r,
          center = center,
          style = Stroke(width = 2.5.dp.toPx())
        )
        val phase2 = (phase + 0.5f) % 1f
        val r2 = minDim * (0.22f + 0.28f * phase2)
        val alpha2 = (1f - phase2) * 0.45f * safeIntensity
        drawCircle(
          color = color.copy(alpha = alpha2),
          radius = r2,
          center = center,
          style = Stroke(width = 2.dp.toPx())
        )
      }

      AnimationEffectStyle.ORBIT_SHIMMER -> {
        val angle = phase * 2f * PI.toFloat()
        val rx = w * 0.36f
        val ry = h * 0.36f
        val orb = Offset(center.x + rx * cos(angle), center.y + ry * sin(angle))
        drawRoundRect(
          brush = Brush.linearGradient(
            colors = listOf(
              color.copy(alpha = 0.10f),
              color.copy(alpha = 0.60f * safeIntensity),
              color.copy(alpha = 0.10f)
            ),
            start = orb,
            end = Offset(w - orb.x, h - orb.y)
          ),
          topLeft = Offset(2f, 2f),
          size = Size(w - 4f, h - 4f),
          cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
          style = Stroke(width = 2.dp.toPx())
        )
      }

      AnimationEffectStyle.BREATHING_HALO -> {
        val breath = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
        drawCircle(
          color = color.copy(alpha = (0.14f + 0.26f * breath) * safeIntensity),
          radius = minDim * (0.34f + 0.08f * breath),
          center = center,
          style = Stroke(width = (3f + 3f * breath).dp.toPx())
        )
      }

      AnimationEffectStyle.SPRING_BOUNCE -> {
        val bounce = kotlin.math.abs(sin(phase * PI.toFloat()))
        val inset = 6f * (1f - bounce)
        drawRoundRect(
          color = color.copy(alpha = (0.28f + 0.32f * bounce) * safeIntensity),
          topLeft = Offset(inset, inset),
          size = Size((w - inset * 2f).coerceAtLeast(2f), (h - inset * 2f).coerceAtLeast(2f)),
          cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
          style = Stroke(width = 2.dp.toPx())
        )
      }
    }
  }
}
