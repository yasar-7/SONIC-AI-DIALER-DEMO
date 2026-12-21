package com.example.sonicdialer.ui.screens.studios

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.theme.ButtonContentPosition
import com.example.sonicdialer.theme.ButtonPressAnimStyle
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.InteractivePhotoCropBox
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.StyledCallActionButton
import com.example.sonicdialer.ui.components.buttonShapeFor
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

private val STUDIO_BTN_SWATCHES = listOf(
  0xFF30D158L, 0xFF00C853L, 0xFFFF453AL, 0xFFD32F2FL,
  0xFF64D2FFL, 0xFFB388FFL, 0xFFFFB300L, 0xFF141D2BL,
  0xFF000000L, 0xFFFFFFFFL
)

private val STUDIO_BTN_ICONS = listOf(
  "call" to Icons.Default.Call,
  "call_end" to Icons.Default.CallEnd,
  "mic" to Icons.Default.Mic,
  "speaker" to Icons.AutoMirrored.Filled.VolumeUp,
  "dialpad" to Icons.Default.Dialpad
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonStudioScreen(
  isAcceptButton: Boolean,
  activeTheme: SonicThemeConfig,
  canUndo: Boolean,
  canRedo: Boolean,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onUpdateButton: (ThemeTargetScreen, String, (ButtonStyleConfig) -> ButtonStyleConfig) -> Unit,
  onImportButtonPhoto: (Uri, ThemeTargetScreen, String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  val targetScreen = ThemeTargetScreen.INCOMING_CALL
  val buttonId = if (isAcceptButton) "answer_btn" else "decline_btn"
  val defaultTitle = if (isAcceptButton) "Accept Button Studio" else "Decline Button Studio"
  val defaultLabel = if (isAcceptButton) "Answer" else "Decline"
  val fallbackIconName = if (isAcceptButton) "call" else "call_end"
  val fallbackIconVec = if (isAcceptButton) Icons.Default.Call else Icons.Default.CallEnd
  val fallbackBgColor = if (isAcceptButton) Color(activeTheme.callButtonColorArgb) else Color(activeTheme.declineButtonColorArgb)
  val fallbackTextColor = if (isAcceptButton) Color.Black else Color.White

  val resolved = remember(activeTheme) { activeTheme.resolveForScreen(targetScreen) }
  val btn = resolved.buttons[buttonId] ?: ButtonStyleConfig(
    id = buttonId,
    labelText = defaultLabel,
    iconName = fallbackIconName
  )

  var previewHint by remember { mutableStateOf("Tap button to test animation (safe preview, no call)") }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      onImportButtonPhoto(uri, targetScreen, buttonId)
    }
  }

  fun update(transform: (ButtonStyleConfig) -> ButtonStyleConfig) {
    onUpdateButton(targetScreen, buttonId, transform)
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("${buttonId}_studio_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text(defaultTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Edge-to-edge photo, crop, shape, icon & typography",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        Row {
          IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(Icons.Default.Undo, contentDescription = "Undo")
          }
          IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
          }
          IconButton(
            onClick = {
              update {
                ButtonStyleConfig(
                  id = buttonId,
                  iconName = fallbackIconName,
                  labelText = defaultLabel
                )
              }
            }
          ) {
            Icon(Icons.Default.Refresh, contentDescription = "Reset Button")
          }
        }
      }
    }

    // Safe Live Interactive Preview
    item {
      LiquidGlassSurface(
        cornerRadius = 22.dp,
        baseColor = Color(resolved.backgroundColorArgb),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("${buttonId}_safe_preview_card")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Text(
            text = "SAFE LIVE PREVIEW",
            style = MaterialTheme.typography.labelSmall,
            color = Color(resolved.accentColorArgb)
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(130.dp),
            contentAlignment = Alignment.Center
          ) {
            StyledCallActionButton(
              config = btn,
              fallbackLabel = defaultLabel,
              fallbackIcon = fallbackIconVec,
              fallbackBgColor = fallbackBgColor,
              fallbackContentColor = fallbackTextColor,
              lowRamMode = sonic.settings.lowRamMode,
              reduceMotion = sonic.settings.perfReduceMotion,
              testTagName = "${buttonId}_preview_button",
              onClick = {
                previewHint = "Triggered \"$defaultLabel\" (${btn.pressAnimStyle.label}) — no real call"
              }
            )
          }
          Text(
            text = previewHint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // Gallery Photo & Interactive Crop Studio
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Custom Photo & Interactive Crop", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier.weight(1f).testTag("${buttonId}_pick_photo_btn")
            ) {
              Icon(Icons.Default.Image, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Pick Photo", color = Color.Black)
            }
            if (btn.bgImage?.hasImage == true) {
              OutlinedButton(onClick = { update { it.copy(bgImage = null) } }) {
                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear")
              }
            }
          }

          val img = btn.bgImage
          if (img?.hasImage == true) {
            InteractivePhotoCropBox(
              imagePath = img.imagePath,
              zoom = img.zoom,
              offsetX = img.offsetX,
              offsetY = img.offsetY,
              previewShape = buttonShapeFor(btn),
              onTransformChange = { z, ox, oy ->
                update { cur ->
                  val curImg = cur.bgImage ?: img
                  cur.copy(bgImage = curImg.copy(zoom = z, offsetX = ox, offsetY = oy))
                }
              },
              onResetCrop = {
                update { cur ->
                  val curImg = cur.bgImage ?: img
                  cur.copy(bgImage = curImg.copy(zoom = 1f, offsetX = 0f, offsetY = 0f))
                }
              }
            )
            Text("Photo Brightness (${String.format("%.2f", img.brightness)})", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = img.brightness,
              onValueChange = { v -> update { it.copy(bgImage = (it.bgImage ?: img).copy(brightness = v)) } },
              valueRange = -0.4f..0.4f
            )
            Text("Photo Contrast (${String.format("%.2f", img.contrast)})", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = img.contrast,
              onValueChange = { v -> update { it.copy(bgImage = (it.bgImage ?: img).copy(contrast = v)) } },
              valueRange = 0.6f..1.6f
            )
            Text("Tint Overlay Alpha (${(img.overlayAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = img.overlayAlpha,
              onValueChange = { v -> update { it.copy(bgImage = (it.bgImage ?: img).copy(overlayAlpha = v)) } },
              valueRange = 0f..0.85f
            )
            Text("Photo Opacity (${(img.opacity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = img.opacity,
              onValueChange = { v -> update { it.copy(bgImage = (it.bgImage ?: img).copy(opacity = v)) } },
              valueRange = 0.25f..1.0f
            )
          }
        }
      }
    }

    // Shape, Dimensions, Border & Colors
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Shape, Size, Border & Colors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

          Text("Button Shape", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialpadShapeStyle.entries.forEach { sh ->
              FilterChip(
                selected = btn.shape == sh,
                onClick = { update { it.copy(shape = sh) } },
                label = { Text(sh.label) }
              )
            }
          }

          if (btn.shape == DialpadShapeStyle.CUSTOM || btn.shape == DialpadShapeStyle.SQUIRCLE) {
            Text("Corner Radius (${btn.cornerRadiusDp} dp)", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = btn.cornerRadiusDp.toFloat(),
              onValueChange = { v -> update { it.copy(cornerRadiusDp = v.toInt()) } },
              valueRange = 0f..48f
            )
          }

          Text("Button Height (${btn.heightDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = btn.heightDp.toFloat(),
            onValueChange = { v -> update { it.copy(heightDp = v.toInt()) } },
            valueRange = 48f..120f
          )
          Text("Button Width Scale (${String.format("%.2fx", btn.widthScale)})", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = btn.widthScale,
            onValueChange = { v -> update { it.copy(widthScale = v) } },
            valueRange = 0.7f..1.6f
          )
          Text("Border Width (${String.format("%.1f dp", btn.borderWidthDp)})", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = btn.borderWidthDp,
            onValueChange = { v -> update { it.copy(borderWidthDp = v) } },
            valueRange = 0f..4.5f
          )

          Text("Fill Color", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            STUDIO_BTN_SWATCHES.forEach { argb ->
              val sel = btn.bgColorArgb == argb
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Gray, CircleShape)
                  .clickable { update { it.copy(bgColorArgb = argb) } }
              )
            }
          }

          Text("Border Color", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            STUDIO_BTN_SWATCHES.forEach { argb ->
              val sel = btn.borderColorArgb == argb
              Box(
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Gray, CircleShape)
                  .clickable { update { it.copy(borderColorArgb = argb) } }
              )
            }
          }
        }
      }
    }

    // Icon, Label, Typography & Layout Position
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Icon, Label & Positioning", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Show Icon Inside Button", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = btn.iconVisible,
              onCheckedChange = { b -> update { it.copy(iconVisible = b) } }
            )
          }

          if (btn.iconVisible) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              STUDIO_BTN_ICONS.forEach { (name, vec) ->
                FilterChip(
                  selected = btn.iconName == name,
                  onClick = { update { it.copy(iconName = name) } },
                  leadingIcon = { Icon(vec, contentDescription = name, modifier = Modifier.size(16.dp)) },
                  label = { Text(name) }
                )
              }
            }
            Text("Icon Size (${btn.iconSizeDp} dp)", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = btn.iconSizeDp.toFloat(),
              onValueChange = { v -> update { it.copy(iconSizeDp = v.toInt()) } },
              valueRange = 14f..36f
            )
            Text("Icon Placement", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ButtonContentPosition.entries.forEach { pos ->
                FilterChip(
                  selected = btn.iconPosition == pos,
                  onClick = { update { it.copy(iconPosition = pos) } },
                  label = { Text(pos.label) }
                )
              }
            }
          }

          OutlinedTextField(
            value = btn.labelText,
            onValueChange = { txt -> update { it.copy(labelText = txt.take(24)) } },
            label = { Text("Custom Button Text (blank = $defaultLabel)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          Text("Label Placement", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonContentPosition.entries.forEach { pos ->
              FilterChip(
                selected = btn.labelPosition == pos,
                onClick = { update { it.copy(labelPosition = pos) } },
                label = { Text(pos.label) }
              )
            }
          }

          Text("Label Size (${btn.fontSizeSp.roundToInt()} sp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = btn.fontSizeSp,
            onValueChange = { v -> update { it.copy(fontSizeSp = v) } },
            valueRange = 10f..22f
          )

          Text("Text & Icon Color", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            STUDIO_BTN_SWATCHES.forEach { argb ->
              val sel = btn.textColorArgb == argb
              Box(
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Gray, CircleShape)
                  .clickable { update { it.copy(textColorArgb = argb) } }
              )
            }
          }

          Text("Press Animation", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonPressAnimStyle.entries.forEach { anim ->
              FilterChip(
                selected = btn.pressAnimStyle == anim,
                onClick = { update { it.copy(pressAnimStyle = anim) } },
                label = { Text(anim.label) }
              )
            }
          }
        }
      }
    }
  }
}
