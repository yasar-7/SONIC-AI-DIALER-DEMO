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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.CallScreenLayoutConfig
import com.example.sonicdialer.theme.CallScreenSlot
import com.example.sonicdialer.theme.CallWindowStyle
import com.example.sonicdialer.theme.CallWindowVerticalPos
import com.example.sonicdialer.theme.ScreenThemeOverride
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.StyledCallActionButton
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

private val CALL_TEXT_SWATCHES = listOf(
  0xFFFFFFFFL, 0xFFE5E9F0L, 0xFFA6B0BEL, 0xFF64D2FFL,
  0xFF30D158L, 0xFFFFB300L, 0xFFFF453AL, 0xFF000000L
)

enum class CallStudioMode(val title: String) {
  INCOMING("Incoming Call Studio"),
  OUTGOING("Outgoing Call Studio"),
  ACTIVE("Active Call Studio")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallLayoutStudioScreen(
  mode: CallStudioMode,
  activeTheme: SonicThemeConfig,
  onUpdateCallLayout: (CallScreenSlot, (CallScreenLayoutConfig) -> CallScreenLayoutConfig) -> Unit,
  onResetCallLayout: (CallScreenSlot) -> Unit,
  onUpdateScreenOverride: (ThemeTargetScreen, (ScreenThemeOverride) -> ScreenThemeOverride) -> Unit,
  onImportScreenBgPhoto: (Uri, ThemeTargetScreen) -> Unit,
  onOpenButtonStudio: (isAccept: Boolean) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  var activeSlot by remember(mode) {
    mutableStateOf(
      when (mode) {
        CallStudioMode.INCOMING -> CallScreenSlot.INCOMING_UNLOCKED
        CallStudioMode.OUTGOING -> CallScreenSlot.OUTGOING_CALL
        CallStudioMode.ACTIVE -> CallScreenSlot.ACTIVE_CALL
      }
    )
  }

  val layout = remember(activeTheme, activeSlot) { activeTheme.resolveCallLayout(activeSlot) }
  val resolved = remember(activeTheme, activeSlot) { activeTheme.resolveForScreen(activeSlot.targetScreen) }

  val bgPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) onImportScreenBgPhoto(uri, activeSlot.targetScreen)
  }

  fun update(transform: (CallScreenLayoutConfig) -> CallScreenLayoutConfig) {
    onUpdateCallLayout(activeSlot, transform)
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("call_layout_studio_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text(mode.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Live call geometry, visibility, typography & wallpaper",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(onClick = { onResetCallLayout(activeSlot) }) {
          Icon(Icons.Default.Refresh, contentDescription = "Reset call layout")
        }
      }
    }

    if (mode == CallStudioMode.INCOMING) {
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = activeSlot == CallScreenSlot.INCOMING_UNLOCKED,
            onClick = { activeSlot = CallScreenSlot.INCOMING_UNLOCKED },
            label = { Text("Unlocked Screen") }
          )
          FilterChip(
            selected = activeSlot == CallScreenSlot.INCOMING_LOCKED,
            onClick = { activeSlot = CallScreenSlot.INCOMING_LOCKED },
            label = { Text("Locked Screen") }
          )
        }
      }
    }

    // Safe Live Call Screen Preview
    item {
      val align = when (layout.verticalPos) {
        CallWindowVerticalPos.TOP -> Alignment.TopCenter
        CallWindowVerticalPos.BOTTOM -> Alignment.BottomCenter
        else -> Alignment.Center
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(270.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(Color(0xFF030509))
          .border(1.dp, Color(resolved.accentColorArgb).copy(alpha = 0.45f), RoundedCornerShape(24.dp))
          .padding(if (layout.windowStyle == CallWindowStyle.FULL_SCREEN) 0.dp else layout.marginDp.coerceIn(0, 20).dp)
          .testTag("call_layout_live_preview"),
        contentAlignment = align
      ) {
        val cardRadius = if (layout.windowStyle == CallWindowStyle.FULL_SCREEN) 24.dp else layout.cornerRadiusDp.dp
        val cardMod = if (layout.windowStyle == CallWindowStyle.FULL_SCREEN) {
          Modifier.fillMaxSize()
        } else {
          Modifier
            .fillMaxWidth(layout.widthFraction)
            .clip(RoundedCornerShape(cardRadius))
            .background(Color(resolved.surfaceColorArgb).copy(alpha = layout.bgAlpha))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(cardRadius))
        }
        Box(modifier = cardMod) {
          ThemeBackgroundImageLayer(transform = resolved.bgImage, lowRamMode = sonic.settings.lowRamMode)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (layout.showCallerPhoto) {
              ContactAvatar(name = "Priya Raman", photoUri = null, size = 48.dp)
            }
            if (layout.showCallerName) {
              Text(
                text = "Priya Raman",
                color = layout.nameColorArgb?.let { Color(it) } ?: Color.White,
                fontSize = (layout.nameSizeSp * 0.85f).sp,
                fontWeight = if (layout.nameBold) FontWeight.Bold else FontWeight.Medium
              )
            }
            if (layout.showCallerNumber) {
              Text(
                text = "+91 98400 12345",
                color = layout.numberColorArgb?.let { Color(it) } ?: Color(0xFFB0BEC5),
                fontSize = layout.numberSizeSp.sp,
                fontWeight = if (layout.numberBold) FontWeight.Bold else FontWeight.Normal
              )
            }
            if (layout.showCallStatus) {
              Text(
                text = when (activeSlot) {
                  CallScreenSlot.INCOMING_LOCKED, CallScreenSlot.INCOMING_UNLOCKED -> "Incoming Call • ${layout.windowStyle.label}"
                  CallScreenSlot.OUTGOING_CALL -> "Calling via SIM 1..."
                  CallScreenSlot.ACTIVE_CALL -> "02:14 • Active Call"
                },
                color = layout.statusColorArgb?.let { Color(it) } ?: Color(resolved.accentColorArgb),
                fontSize = layout.statusSizeSp.sp,
                fontWeight = if (layout.statusBold) FontWeight.Bold else FontWeight.Normal
              )
            }
            if (layout.showExtraInfo) {
              Text("Verified Caller • SIM 1", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA0A6))
            }
            Spacer(Modifier.height(4.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(layout.buttonRowSpacingDp.coerceIn(6, 36).dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (mode == CallStudioMode.INCOMING) {
                if (layout.showDeclineButton) {
                  StyledCallActionButton(
                    config = resolved.buttons["decline_btn"] ?: ButtonStyleConfig(id = "decline_btn", labelText = "Decline"),
                    fallbackLabel = "Decline",
                    fallbackIcon = Icons.Default.CallEnd,
                    fallbackBgColor = Color(activeTheme.declineButtonColorArgb),
                    fallbackContentColor = Color.White,
                    lowRamMode = sonic.settings.lowRamMode,
                    onClick = {}
                  )
                }
                if (layout.showAcceptButton) {
                  StyledCallActionButton(
                    config = resolved.buttons["answer_btn"] ?: ButtonStyleConfig(id = "answer_btn", labelText = "Answer"),
                    fallbackLabel = "Answer",
                    fallbackIcon = Icons.Default.Call,
                    fallbackBgColor = Color(activeTheme.callButtonColorArgb),
                    fallbackContentColor = Color.Black,
                    lowRamMode = sonic.settings.lowRamMode,
                    onClick = {}
                  )
                }
              } else {
                StyledCallActionButton(
                  config = resolved.buttons["end_btn"] ?: ButtonStyleConfig(id = "end_btn", labelText = "End"),
                  fallbackLabel = "End",
                  fallbackIcon = Icons.Default.CallEnd,
                  fallbackBgColor = Color(activeTheme.declineButtonColorArgb),
                  fallbackContentColor = Color.White,
                  lowRamMode = sonic.settings.lowRamMode,
                  onClick = {}
                )
              }
            }
          }
        }
      }
    }

    if (mode == CallStudioMode.INCOMING) {
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(onClick = { onOpenButtonStudio(true) }, modifier = Modifier.weight(1f)) {
            Text("Edit Accept Button")
          }
          OutlinedButton(onClick = { onOpenButtonStudio(false) }, modifier = Modifier.weight(1f)) {
            Text("Edit Decline Button")
          }
        }
      }
    }

    // Window Mode & Placement
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Window Style & Geometry (${activeSlot.label})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          if (activeSlot == CallScreenSlot.INCOMING_LOCKED) {
            Text(
              "Lockscreen calls safely enforce Full Screen on Android 13 so lockscreen notifications cannot clip call controls.",
              style = MaterialTheme.typography.labelSmall,
              color = sonic.warningAmber
            )
          }
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CallWindowStyle.entries.forEach { ws ->
              val disabled = activeSlot == CallScreenSlot.INCOMING_LOCKED && ws != CallWindowStyle.FULL_SCREEN
              FilterChip(
                selected = layout.windowStyle == ws,
                enabled = !disabled,
                onClick = { update { it.copy(windowStyle = ws) } },
                label = { Text(ws.label) }
              )
            }
          }

          Text("Vertical Alignment", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CallWindowVerticalPos.entries.forEach { vp ->
              FilterChip(
                selected = layout.verticalPos == vp,
                onClick = { update { it.copy(verticalPos = vp) } },
                label = { Text(vp.label) }
              )
            }
          }

          Text("Card Width (${(layout.widthFraction * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(value = layout.widthFraction, onValueChange = { v -> update { it.copy(widthFraction = v) } }, valueRange = 0.7f..1.0f)

          Text("Corner Radius (${layout.cornerRadiusDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = layout.cornerRadiusDp.toFloat(), onValueChange = { v -> update { it.copy(cornerRadiusDp = v.toInt()) } }, valueRange = 0f..40f)

          Text("Surface Opacity (${(layout.bgAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(value = layout.bgAlpha, onValueChange = { v -> update { it.copy(bgAlpha = v) } }, valueRange = 0.35f..1.0f)

          Text("Button Spacing (${layout.buttonRowSpacingDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = layout.buttonRowSpacingDp.toFloat(), onValueChange = { v -> update { it.copy(buttonRowSpacingDp = v.toInt()) } }, valueRange = 8f..56f)
        }
      }
    }

    // Visibility & Typography Overrides
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Visible Elements & Typography", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          LayoutToggleRow("Show Caller Photo", layout.showCallerPhoto) { b -> update { it.copy(showCallerPhoto = b) } }
          LayoutToggleRow("Show Caller Name", layout.showCallerName) { b -> update { it.copy(showCallerName = b) } }
          LayoutToggleRow("Show Caller Number", layout.showCallerNumber) { b -> update { it.copy(showCallerNumber = b) } }
          LayoutToggleRow("Show Call Status / Timer", layout.showCallStatus) { b -> update { it.copy(showCallStatus = b) } }
          LayoutToggleRow("Show SIM & Caller ID Badge", layout.showExtraInfo) { b -> update { it.copy(showExtraInfo = b) } }
          if (mode == CallStudioMode.INCOMING) {
            LayoutToggleRow("Show Accept Button", layout.showAcceptButton) { b -> update { it.copy(showAcceptButton = b) } }
            LayoutToggleRow("Show Decline Button", layout.showDeclineButton) { b -> update { it.copy(showDeclineButton = b) } }
          }

          Text("Caller Name Size (${layout.nameSizeSp.roundToInt()} sp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = layout.nameSizeSp, onValueChange = { v -> update { it.copy(nameSizeSp = v) } }, valueRange = 18f..36f)
          LayoutColorRow("Name Color", layout.nameColorArgb) { c -> update { it.copy(nameColorArgb = c) } }

          Text("Number Size (${layout.numberSizeSp.roundToInt()} sp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = layout.numberSizeSp, onValueChange = { v -> update { it.copy(numberSizeSp = v) } }, valueRange = 12f..22f)
          LayoutColorRow("Number Color", layout.numberColorArgb) { c -> update { it.copy(numberColorArgb = c) } }
        }
      }
    }

    // Background Photo Picker
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Call Background Photo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Image, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Pick Wallpaper", color = Color.Black)
            }
            if (resolved.bgImage?.hasImage == true) {
              OutlinedButton(
                onClick = { onUpdateScreenOverride(activeSlot.targetScreen) { it.copy(bgImage = null) } }
              ) {
                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remove")
              }
            }
          }
          resolved.bgImage?.takeIf { it.hasImage }?.let { img ->
            Text("Blur (${img.blurDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = img.blurDp,
              onValueChange = { v ->
                onUpdateScreenOverride(activeSlot.targetScreen) { ov ->
                  ov.copy(bgImage = (ov.bgImage ?: img).copy(blurDp = v))
                }
              },
              valueRange = 0f..25f
            )
            Text("Dark Readability Tint (${(img.overlayAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
            Slider(
              value = img.overlayAlpha,
              onValueChange = { v ->
                onUpdateScreenOverride(activeSlot.targetScreen) { ov ->
                  ov.copy(bgImage = (ov.bgImage ?: img).copy(overlayAlpha = v))
                }
              },
              valueRange = 0f..0.85f
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LayoutToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayoutColorRow(
  label: String,
  selected: Long?,
  onSelect: (Long) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      CALL_TEXT_SWATCHES.forEach { argb ->
        val sel = selected == argb
        Box(
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(if (sel) 2.5.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
            .clickable { onSelect(argb) }
        )
      }
    }
  }
}
