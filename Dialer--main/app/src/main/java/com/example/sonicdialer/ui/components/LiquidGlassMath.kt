package com.example.sonicdialer.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Pure Kotlin mathematical helpers for Liquid Glass droplet morphing,
 * two-finger pinch detection, WCAG contrast math, color matrix math, and Visual Position Editor grid snapping.
 */
object LiquidDropletMath {
  /**
   * Computes normalized droplet morph progress [0f..1f] from upward vertical drag delta.
   * dragY <= 0 means dragging upward. Returns 0f for downward/zero drag.
   */
  fun morphProgress(dragY: Float, thresholdPx: Float): Float {
    if (dragY >= 0f || thresholdPx <= 1f) return 0f
    return (abs(dragY) / thresholdPx).coerceIn(0f, 1f)
  }

  /**
   * Determines whether releasing an upward drag should settle into the compact floating pill.
   */
  fun shouldCollapseOnRelease(progress: Float, velocityY: Float): Boolean {
    return progress >= 0.48f || velocityY < -900f
  }

  /**
   * Computes top taper factor for the reverse water-droplet silhouette (narrower peak as morph progresses).
   */
  fun topWidthRatio(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 1.0f - (0.38f * p)
  }

  /**
   * Computes bottom bulb bulge factor for the reverse water-droplet base.
   */
  fun bottomNeckPinchRatio(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 1.0f - (0.08f * p)
  }
}

object PinchGestureMath {
  /**
   * Evaluates a 2-finger pinch scale change. Returns true when fingers pinched inward enough
   * to trigger smart compact call mode without colliding with normal 1-finger scrolling.
   */
  fun isPinchInTriggered(cumulativeZoom: Float, pointerCount: Int, enabled: Boolean): Boolean {
    if (!enabled || pointerCount != 2) return false
    return cumulativeZoom <= 0.72f
  }
}

data class GridSnapResult(
  val snappedDp: Float,
  val snappedToCenter: Boolean
)

object PositionGridMath {
  fun snapDp(valueDp: Float, snapEnabled: Boolean, stepDp: Float = 8f): Float {
    if (!snapEnabled || stepDp <= 0f) return valueDp
    return round(valueDp / stepDp) * stepDp
  }

  fun snapWithCenterGuide(
    valueDp: Float,
    snapEnabled: Boolean,
    stepDp: Float = 8f,
    centerThresholdDp: Float = 6f
  ): GridSnapResult {
    if (abs(valueDp) <= centerThresholdDp && snapEnabled) {
      return GridSnapResult(0f, true)
    }
    val grid = snapDp(valueDp, snapEnabled, stepDp)
    return GridSnapResult(grid, abs(grid) < 0.01f)
  }
}

object ColorContrastMath {
  fun contrastRatio(fgArgb: Long, bgArgb: Long): Float {
    val l1 = Color(fgArgb).luminance()
    val l2 = Color(bgArgb).luminance()
    val bright = max(l1, l2)
    val dark = min(l1, l2)
    return (bright + 0.05f) / (dark + 0.05f)
  }

  fun ensureContrastTextColor(preferred: Color, background: Color, isDarkFallback: Boolean): Color {
    val l1 = preferred.luminance()
    val l2 = background.luminance()
    val ratio = (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    if (ratio >= 3.2f) return preferred
    val whiteRatio = (1.0f + 0.05f) / (l2 + 0.05f)
    val blackRatio = (l2 + 0.05f) / 0.05f
    return when {
      whiteRatio >= blackRatio -> Color.White
      isDarkFallback && whiteRatio >= 3.0f -> Color.White
      else -> Color(0xFF0A0D12)
    }
  }
}

object ColorMatrixMath {
  /**
   * Builds a 4x5 row-major Android ColorMatrix applying saturation followed by contrast and brightness.
   */
  fun buildAdjustMatrix(brightness: Float, contrast: Float, saturation: Float): FloatArray {
    val s = saturation.coerceIn(0f, 2f)
    val c = contrast.coerceIn(0.4f, 2f)
    val b = brightness.coerceIn(-0.6f, 0.6f) * 255f
    val translate = (1f - c) * 127.5f + b

    val invSat = 1f - s
    val rw = 0.213f * invSat
    val gw = 0.715f * invSat
    val bw = 0.072f * invSat

    val r0 = (rw + s) * c
    val r1 = gw * c
    val r2 = bw * c

    val g0 = rw * c
    val g1 = (gw + s) * c
    val g2 = bw * c

    val b0 = rw * c
    val b1 = gw * c
    val b2 = (bw + s) * c

    return floatArrayOf(
      r0, r1, r2, 0f, translate,
      g0, g1, g2, 0f, translate,
      b0, b1, b2, 0f, translate,
      0f, 0f, 0f, 1f, 0f
    )
  }
}

