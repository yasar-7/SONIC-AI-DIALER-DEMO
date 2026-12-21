package com.example.sonicdialer.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object LocalImagePaletteExtractor {

  private const val MAX_PALETTE_DIM = 256
  private const val MAX_AI_UPLOAD_DIM = 768

  suspend fun extractThemeFromUri(
    context: Context,
    uri: Uri,
    preferDark: Boolean = true,
    themeName: String = "Photo Palette"
  ): Result<SonicThemeConfig> = withContext(Dispatchers.IO) {
    runCatching {
      val bitmap = decodeSampledBitmap(context, uri, MAX_PALETTE_DIM)
        ?: throw IllegalArgumentException("Unable to decode the selected image.")
      try {
        buildThemeFromBitmap(bitmap, preferDark = preferDark, themeName = themeName)
      } finally {
        bitmap.recycle()
      }
    }
  }

  suspend fun encodeDownscaledJpegBase64(
    context: Context,
    uri: Uri
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val bitmap = decodeSampledBitmap(context, uri, MAX_AI_UPLOAD_DIM)
        ?: throw IllegalArgumentException("Unable to read image for AI theme generation.")
      try {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, baos)
        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
      } finally {
        bitmap.recycle()
      }
    }
  }

  fun buildThemeFromBitmap(
    bitmap: Bitmap,
    preferDark: Boolean = true,
    themeName: String = "Photo Palette"
  ): SonicThemeConfig {
    val width = bitmap.width
    val height = bitmap.height
    val stepX = max(1, width / 48)
    val stepY = max(1, height / 48)

    val buckets = HashMap<Int, Int>()
    val hsv = FloatArray(3)
    var bestVibrantColor = 0xFF00C853.toInt()
    var bestVibrantScore = -1f
    var bestSecondaryColor = 0xFF29B6F6.toInt()
    var bestSecondaryScore = -1f
    var avgLumSum = 0.0
    var sampleCount = 0

    var y = 0
    while (y < height) {
      var x = 0
      while (x < width) {
        val pixel = bitmap.getPixel(x, y)
        val alpha = AndroidColor.alpha(pixel)
        if (alpha >= 160) {
          val r = AndroidColor.red(pixel)
          val g = AndroidColor.green(pixel)
          val b = AndroidColor.blue(pixel)
          val quantized = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
          buckets[quantized] = (buckets[quantized] ?: 0) + 1

          avgLumSum += relativeLuminance(r, g, b)
          sampleCount++

          AndroidColor.RGBToHSV(r, g, b, hsv)
          val sat = hsv[1]
          val valComp = hsv[2]
          val score = sat * 2.2f + (if (valComp in 0.25f..0.95f) 1.0f else 0.2f)
          if (sat > 0.24f && score > bestVibrantScore) {
            bestVibrantScore = score
            bestVibrantColor = pixel or (0xFF shl 24)
          }
        }
        x += stepX
      }
      y += stepY
    }

    // Pick a secondary vibrant color visually distinct in hue from bestVibrantColor
    val primaryHsv = FloatArray(3)
    AndroidColor.colorToHSV(bestVibrantColor, primaryHsv)
    for ((quant, count) in buckets) {
      val r = ((quant shr 8) and 0xF) * 16 + 8
      val g = ((quant shr 4) and 0xF) * 16 + 8
      val b = (quant and 0xF) * 16 + 8
      val candidate = AndroidColor.rgb(r, g, b)
      AndroidColor.colorToHSV(candidate, hsv)
      val hueDiff = kotlin.math.abs(hsv[0] - primaryHsv[0]).let { minOf(it, 360f - it) }
      val score = hsv[1] * 1.8f + (hueDiff / 180f) + (count.toFloat() / max(1, sampleCount))
      if (hueDiff > 35f && hsv[1] > 0.2f && score > bestSecondaryScore) {
        bestSecondaryScore = score
        bestSecondaryColor = candidate
      }
    }

    val safeAccent = boostAccentForContrast(bestVibrantColor, darkMode = preferDark)
    val safeSecondary = boostAccentForContrast(bestSecondaryColor, darkMode = preferDark)

    val bgArgb: Long
    val surfaceArgb: Long
    val elevatedArgb: Long
    val dividerArgb: Long
    val textPrimaryArgb: Long
    val textSecondaryArgb: Long
    val dialpadBgArgb: Long
    val dialpadTextArgb: Long
    val gradStartArgb: Long

    if (preferDark) {
      bgArgb = blendRgb(0xFF000000L, safeAccent, 0.05f)
      surfaceArgb = blendRgb(0xFF0C0E12L, safeAccent, 0.10f)
      elevatedArgb = blendRgb(0xFF151920L, safeAccent, 0.15f)
      dividerArgb = blendRgb(0xFF232833L, safeAccent, 0.22f)
      textPrimaryArgb = 0xFFFFFFFFL
      textSecondaryArgb = 0xFFA7B0BEL
      dialpadBgArgb = surfaceArgb
      dialpadTextArgb = 0xFFFFFFFFL
      gradStartArgb = blendRgb(0xFF090D12L, safeAccent, 0.26f)
    } else {
      bgArgb = blendRgb(0xFFF6F8FAL, safeAccent, 0.04f)
      surfaceArgb = 0xFFFFFFFFL
      elevatedArgb = blendRgb(0xFFEAEEF3L, safeAccent, 0.08f)
      dividerArgb = blendRgb(0xFFD5DCE4L, safeAccent, 0.14f)
      textPrimaryArgb = 0xFF101317L
      textSecondaryArgb = 0xFF5A626EL
      dialpadBgArgb = 0xFFFFFFFFL
      dialpadTextArgb = 0xFF101317L
      gradStartArgb = blendRgb(0xFFE8EEF5L, safeAccent, 0.16f)
    }

    return SonicThemeConfig.sanitize(
      SonicThemeConfig(
        id = "photo_${System.currentTimeMillis() % 100000}",
        name = themeName,
        isBuiltIn = false,
        isDark = preferDark,
        primaryColorArgb = safeAccent,
        secondaryColorArgb = safeSecondary,
        accentColorArgb = safeAccent,
        backgroundColorArgb = bgArgb,
        surfaceColorArgb = surfaceArgb,
        elevatedSurfaceColorArgb = elevatedArgb,
        dividerColorArgb = dividerArgb,
        textPrimaryArgb = textPrimaryArgb,
        textSecondaryArgb = textSecondaryArgb,
        callButtonColorArgb = 0xFF00C853L,
        declineButtonColorArgb = 0xFFD32F2FL,
        dialpadButtonColorArgb = dialpadBgArgb,
        dialpadTextColorArgb = dialpadTextArgb,
        dynamicIslandBgArgb = blendRgb(0xFF080A0EL, safeAccent, 0.14f),
        dynamicIslandAccentArgb = safeAccent,
        gradientEnabled = true,
        gradientStartArgb = gradStartArgb,
        gradientEndArgb = bgArgb,
        sourceLabel = "Offline Photo Palette"
      )
    )
  }

  private fun boostAccentForContrast(colorInt: Int, darkMode: Boolean): Long {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(colorInt, hsv)
    hsv[1] = hsv[1].coerceAtLeast(0.45f)
    hsv[2] = if (darkMode) hsv[2].coerceIn(0.68f, 0.98f) else hsv[2].coerceIn(0.35f, 0.72f)
    return (AndroidColor.HSVToColor(hsv).toLong() and 0xFFFFFFL) or 0xFF000000L
  }

  private fun blendRgb(baseArgb: Long, tintArgb: Long, ratio: Float): Long {
    val r1 = ((baseArgb shr 16) and 0xFF).toFloat()
    val g1 = ((baseArgb shr 8) and 0xFF).toFloat()
    val b1 = (baseArgb and 0xFF).toFloat()
    val r2 = ((tintArgb shr 16) and 0xFF).toFloat()
    val g2 = ((tintArgb shr 8) and 0xFF).toFloat()
    val b2 = (tintArgb and 0xFF).toFloat()
    val r = (r1 * (1f - ratio) + r2 * ratio).toInt().coerceIn(0, 255)
    val g = (g1 * (1f - ratio) + g2 * ratio).toInt().coerceIn(0, 255)
    val b = (b1 * (1f - ratio) + b2 * ratio).toInt().coerceIn(0, 255)
    return 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
  }

  private fun relativeLuminance(r: Int, g: Int, b: Int): Double {
    return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
  }

  private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    } ?: return null

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    }
  }
}
