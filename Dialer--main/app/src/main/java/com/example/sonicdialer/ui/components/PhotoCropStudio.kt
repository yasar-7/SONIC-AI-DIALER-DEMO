package com.example.sonicdialer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.theme.ThemeAssetStorage
import java.io.File
import kotlin.math.roundToInt

private val OVAL_CROP_SHAPE: Shape = GenericShape { size, _ ->
  addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
}

/**
 * Interactive WhatsApp-DP-style photo cropper:
 * Supports single-finger drag panning and two-finger pinch-to-zoom plus precision slider.
 */
@Composable
fun InteractivePhotoCropBox(
  imagePath: String,
  zoom: Float,
  offsetX: Float,
  offsetY: Float,
  previewShape: Shape,
  onTransformChange: (zoom: Float, offsetX: Float, offsetY: Float) -> Unit,
  onResetCrop: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(220.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(Color(0xFF0A0D12))
        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
        .pointerInput(imagePath) {
          detectTransformGestures { _, pan, gestureZoom, _ ->
            val nextZoom = (zoom * gestureZoom).coerceIn(0.8f, 3.2f)
            val nextX = (offsetX + pan.x).coerceIn(-280f, 280f)
            val nextY = (offsetY + pan.y).coerceIn(-280f, 280f)
            onTransformChange(nextZoom, nextX, nextY)
          }
        }
        .pointerInput(imagePath) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            val nextX = (offsetX + dragAmount.x).coerceIn(-280f, 280f)
            val nextY = (offsetY + dragAmount.y).coerceIn(-280f, 280f)
            onTransformChange(zoom, nextX, nextY)
          }
        }
        .testTag("interactive_photo_crop_viewport"),
      contentAlignment = Alignment.Center
    ) {
      if (ThemeAssetStorage.fileExists(imagePath)) {
        Box(
          modifier = Modifier
            .size(184.dp)
            .clip(previewShape)
            .border(2.dp, Color.White.copy(alpha = 0.78f), previewShape)
        ) {
          AsyncImage(
            model = File(imagePath),
            contentDescription = "Interactive crop preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = offsetX
                translationY = offsetY
              }
          )
        }
      } else {
        Text(
          text = "Pick a photo to pan & zoom crop here",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF9AA0A6)
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "Zoom ${String.format("%.2fx", zoom)} • Pan (${offsetX.roundToInt()}, ${offsetY.roundToInt()})",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      TextButton(onClick = onResetCrop) {
        Text("Reset Crop")
      }
    }

    Slider(
      value = zoom,
      onValueChange = { z -> onTransformChange(z, offsetX, offsetY) },
      valueRange = 0.8f..3.2f
    )
  }
}

fun avatarShapeFromOption(option: AvatarShapeOption, customCornerDp: Int = 14): Shape = when (option) {
  AvatarShapeOption.CIRCLE -> CircleShape
  AvatarShapeOption.SQUIRCLE -> RoundedCornerShape(18.dp)
  AvatarShapeOption.ROUNDED_SQUARE -> RoundedCornerShape(customCornerDp.coerceIn(4, 36).dp)
}
