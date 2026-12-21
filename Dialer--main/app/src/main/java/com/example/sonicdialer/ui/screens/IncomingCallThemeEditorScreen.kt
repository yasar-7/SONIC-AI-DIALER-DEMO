package com.example.sonicdialer.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.Public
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.sonicdialer.theme.ButtonPressAnimStyle
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.ImageFitMode
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.ScreenThemeOverride
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.ui.theme.LocalSonicColors
import java.io.File
import kotlin.math.roundToInt

private val CALL_PREVIEW_SCREENS = listOf(
  ThemeTargetScreen.INCOMING_CALL,
  ThemeTargetScreen.OUTGOING_CALL,
  ThemeTargetScreen.ACTIVE_CALL,
  ThemeTargetScreen.DIAL_PAD,
  ThemeTargetScreen.DYNAMIC_ISLAND
)

private val EDITOR_BUTTON_SWATCHES = listOf(
  0xFF30D158L, 0xFF00C853L, 0xFFFF453AL, 0xFFD32F2FL,
  0xFF64D2FFL, 0xFFB388FFL, 0xFFFFB300L, 0xFF141D2BL,
  0xFF000000L, 0xFFFFFFFFL
)

private val EDITOR_ICON_CHOICES = listOf(
  "call" to Icons.Default.Call,
  "call_end" to Icons.Default.CallEnd,
  "mic" to Icons.Default.Mic,
  "speaker" to Icons.AutoMirrored.Filled.VolumeUp,
  "dialpad" to Icons.Default.Dialpad
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomingCallThemeEditorScreen(
  activeTheme: SonicThemeConfig,
  initialScreen: ThemeTargetScreen,
  initialButtonId: String?,
  canUndo: Boolean,
  canRedo: Boolean,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onUpdateScreenOverride: (ThemeTargetScreen, (ScreenThemeOverride) -> ScreenThemeOverride) -> Unit,
  onUpdateButton: (ThemeTargetScreen, String, (ButtonStyleConfig) -> ButtonStyleConfig) -> Unit,
  onImportScreenBgPhoto: (Uri, ThemeTargetScreen) -> Unit,
  onImportButtonPhoto: (Uri, ThemeTargetScreen, String) -> Unit,
  onApplyScreenGlobally: (ThemeTargetScreen) -> Unit,
  onOpenFullScreenEditor: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  var previewScreen by remember(initialScreen) {
    mutableStateOf(
      if (initialScreen in CALL_PREVIEW_SCREENS) initialScreen else ThemeTargetScreen.INCOMING_CALL
    )
  }
  var selectedButtonId by remember(initialButtonId, previewScreen) {
    mutableStateOf(
      initialButtonId ?: when (previewScreen) {
        ThemeTargetScreen.INCOMING_CALL -> "answer_btn"
        ThemeTargetScreen.DIAL_PAD -> "dial_call_btn"
        else -> "end_btn"
      }
    )
  }
  var previewFeedback by remember { mutableStateOf("Tap buttons in Safe Preview to inspect animations (no real calls)") }
  var previewPressed by remember { mutableStateOf(false) }

  val resolved = remember(activeTheme, previewScreen) { activeTheme.resolveForScreen(previewScreen) }
  val activeBtn = resolved.buttons[selectedButtonId] ?: ButtonStyleConfig(id = selectedButtonId)
  val bgImg = resolved.bgImage

  val screenPhotoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      onImportScreenBgPhoto(uri, previewScreen)
    }
  }

  val buttonPhotoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      onImportButtonPhoto(uri, previewScreen, selectedButtonId)
    }
  }

  val bounceScale by animateFloatAsState(
    targetValue = if (previewPressed) 0.92f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "preview_btn_bounce"
  )

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("call_editor_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("Call Screen & Button Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Safe Live Preview • Per-screen photo & independent button styles",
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
        }
      }
    }

    item {
      OutlinedButton(
        onClick = onOpenFullScreenEditor,
        modifier = Modifier.fillMaxWidth().testTag("open_fullscreen_call_editor_btn")
      ) {
        Text("Open Full-Screen Call Editor")
      }
    }

    // Safe Interactive Live Preview Mode Selector + Canvas (NEVER places real calls)
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(CALL_PREVIEW_SCREENS) { scr ->
          FilterChip(
            selected = previewScreen == scr,
            onClick = { previewScreen = scr },
            label = { Text(scr.label, maxLines = 1) }
          )
        }
      }
    }

    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(250.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(Color(resolved.backgroundColorArgb))
          .border(1.dp, Color(resolved.accentColorArgb).copy(alpha = 0.45f), RoundedCornerShape(24.dp))
          .testTag("safe_live_preview_canvas")
      ) {
        ThemeBackgroundImageLayer(
          transform = bgImg,
          lowRamMode = sonic.settings.lowRamMode
        )
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
          verticalArrangement = Arrangement.SpaceBetween,
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "SAFE PREVIEW • ${previewScreen.label.uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              color = Color(resolved.accentColorArgb)
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = "Karthik Subramanian",
              style = MaterialTheme.typography.titleLarge,
              color = Color(resolved.textPrimaryArgb),
              fontWeight = FontWeight.Bold
            )
            Text(
              text = previewFeedback,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.78f)
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            val previewButtons = when (previewScreen) {
              ThemeTargetScreen.INCOMING_CALL -> listOf("decline_btn" to "Decline", "answer_btn" to "Answer")
              ThemeTargetScreen.DIAL_PAD -> listOf("dial_call_btn" to "Call")
              else -> listOf("mute_btn" to "Mute", "end_btn" to "End")
            }
            previewButtons.forEach { (btnId, fallbackLabel) ->
              val cfg = resolved.buttons[btnId] ?: ButtonStyleConfig(id = btnId)
              val fallbackBg = when (btnId) {
                "answer_btn", "dial_call_btn" -> Color(activeTheme.callButtonColorArgb)
                "decline_btn", "end_btn" -> Color(activeTheme.declineButtonColorArgb)
                else -> Color(resolved.surfaceColorArgb)
              }
              val contentColor = cfg.textColorArgb?.let { Color(it) } ?: Color.White
              val iconVec = EDITOR_ICON_CHOICES.firstOrNull { it.first == cfg.iconName }?.second
                ?: if (btnId == "answer_btn" || btnId == "dial_call_btn") Icons.Default.Call
                else if (btnId == "mute_btn") Icons.Default.Mic else Icons.Default.CallEnd

              com.example.sonicdialer.ui.components.StyledCallActionButton(
                config = cfg,
                fallbackLabel = fallbackLabel,
                fallbackIcon = iconVec,
                fallbackBgColor = fallbackBg,
                fallbackContentColor = contentColor,
                lowRamMode = sonic.settings.lowRamMode,
                reduceMotion = sonic.settings.perfReduceMotion,
                onClick = {
                  selectedButtonId = btnId
                  previewPressed = !previewPressed
                  previewFeedback = "Previewed \"$fallbackLabel\" (${cfg.pressAnimStyle.label}) — no real call placed"
                },
                modifier = Modifier.scale(if (selectedButtonId == btnId) bounceScale else 1f)
              )
            }
          }
        }
      }
    }

    // Independent Button Customization
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Independent Button Customization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              "answer_btn" to "Answer",
              "decline_btn" to "Decline",
              "end_btn" to "End Call",
              "mute_btn" to "Mute",
              "dial_call_btn" to "Dial Call"
            ).forEach { (id, label) ->
              FilterChip(
                selected = selectedButtonId == id,
                onClick = { selectedButtonId = id },
                label = { Text(label) }
              )
            }
          }

          OutlinedTextField(
            value = activeBtn.labelText,
            onValueChange = { txt ->
              onUpdateButton(previewScreen, selectedButtonId) { it.copy(labelText = txt.take(24)) }
            },
            label = { Text("Custom Button Label (blank = default)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          Text("Button Fill Color", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EDITOR_BUTTON_SWATCHES.forEach { argb ->
              val sel = activeBtn.bgColorArgb == argb
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Gray, CircleShape)
                  .clickable {
                    onUpdateButton(previewScreen, selectedButtonId) { it.copy(bgColorArgb = argb) }
                  }
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = {
                buttonPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier
                .weight(1f)
                .testTag("pick_button_photo_btn")
            ) {
              Icon(Icons.Default.Image, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Button Photo", color = Color.Black)
            }
            if (activeBtn.bgImage?.hasImage == true) {
              OutlinedButton(
                onClick = {
                  onUpdateButton(previewScreen, selectedButtonId) { it.copy(bgImage = null) }
                }
              ) {
                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear")
              }
            }
          }

          Text("Button Icon", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EDITOR_ICON_CHOICES.forEach { (name, vec) ->
              FilterChip(
                selected = activeBtn.iconName == name,
                onClick = { onUpdateButton(previewScreen, selectedButtonId) { it.copy(iconName = name) } },
                leadingIcon = { Icon(vec, contentDescription = name, modifier = Modifier.size(16.dp)) },
                label = { Text(name) }
              )
            }
          }

          Text("Button Shape", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialpadShapeStyle.entries.forEach { sh ->
              FilterChip(
                selected = activeBtn.shape == sh,
                onClick = { onUpdateButton(previewScreen, selectedButtonId) { it.copy(shape = sh) } },
                label = { Text(sh.label) }
              )
            }
          }

          Text("Press Animation Style", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonPressAnimStyle.entries.forEach { anim ->
              FilterChip(
                selected = activeBtn.pressAnimStyle == anim,
                onClick = { onUpdateButton(previewScreen, selectedButtonId) { it.copy(pressAnimStyle = anim) } },
                label = { Text(anim.label) }
              )
            }
          }

          Text("Font Size (${activeBtn.fontSizeSp.roundToInt()} sp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = activeBtn.fontSizeSp,
            onValueChange = { v -> onUpdateButton(previewScreen, selectedButtonId) { it.copy(fontSizeSp = v) } },
            valueRange = 11f..22f
          )
          Text("Letter Spacing (${String.format("%.1f", activeBtn.letterSpacingSp)} sp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = activeBtn.letterSpacingSp,
            onValueChange = { v -> onUpdateButton(previewScreen, selectedButtonId) { it.copy(letterSpacingSp = v) } },
            valueRange = -0.3f..3.0f
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Bold Button Label", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = activeBtn.fontWeightBold,
              onCheckedChange = { b -> onUpdateButton(previewScreen, selectedButtonId) { it.copy(fontWeightBold = b) } }
            )
          }
        }
      }
    }

    // Screen Background Image Transform Studio
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Background Photo & Image Transform (${previewScreen.label})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = {
                screenPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier
                .weight(1f)
                .testTag("pick_screen_bg_photo_btn")
            ) {
              Icon(Icons.Default.Image, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Pick Screen Photo", color = Color.Black)
            }
            if (bgImg?.hasImage == true) {
              OutlinedButton(
                onClick = {
                  onUpdateScreenOverride(previewScreen) { it.copy(bgImage = null) }
                }
              ) {
                Text("Remove Photo")
              }
            }
          }

          if (bgImg?.hasImage == true) {
            Text("Fit Mode", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ImageFitMode.entries.forEach { fit ->
                FilterChip(
                  selected = bgImg.fitMode == fit,
                  onClick = {
                    onUpdateScreenOverride(previewScreen) { ov ->
                      ov.copy(bgImage = (ov.bgImage ?: bgImg).copy(fitMode = fit))
                    }
                  },
                  label = { Text(fit.label) }
                )
              }
            }

            fun updateImg(transform: (ImageTransformConfig) -> ImageTransformConfig) {
              onUpdateScreenOverride(previewScreen) { ov ->
                val cur = ov.bgImage ?: bgImg
                ov.copy(bgImage = transform(cur))
              }
            }

            Text("Zoom (${String.format("%.2fx", bgImg.zoom)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.zoom, onValueChange = { v -> updateImg { it.copy(zoom = v) } }, valueRange = 0.6f..2.5f)

            Text("Rotate (${bgImg.rotationDeg.roundToInt()}°)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.rotationDeg, onValueChange = { v -> updateImg { it.copy(rotationDeg = v) } }, valueRange = -180f..180f)

            Text("Blur (${bgImg.blurDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.blurDp, onValueChange = { v -> updateImg { it.copy(blurDp = v) } }, valueRange = 0f..25f)

            Text("Brightness (${String.format("%.2f", bgImg.brightness)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.brightness, onValueChange = { v -> updateImg { it.copy(brightness = v) } }, valueRange = -0.4f..0.4f)

            Text("Contrast (${String.format("%.2f", bgImg.contrast)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.contrast, onValueChange = { v -> updateImg { it.copy(contrast = v) } }, valueRange = 0.6f..1.6f)

            Text("Readability Tint Overlay (${(bgImg.overlayAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.overlayAlpha, onValueChange = { v -> updateImg { it.copy(overlayAlpha = v) } }, valueRange = 0f..0.85f)

            Text("Image Opacity (${(bgImg.opacity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bgImg.opacity, onValueChange = { v -> updateImg { it.copy(opacity = v) } }, valueRange = 0.2f..1.0f)
          }

          Button(
            onClick = { onApplyScreenGlobally(previewScreen) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Apply This Screen Style Globally")
          }
        }
      }
    }
  }
}
