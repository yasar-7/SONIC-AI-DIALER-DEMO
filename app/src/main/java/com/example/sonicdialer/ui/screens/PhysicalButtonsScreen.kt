package com.example.sonicdialer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.model.ButtonPressType
import com.example.sonicdialer.data.model.PhysicalButton
import com.example.sonicdialer.data.model.PhysicalButtonAction
import com.example.sonicdialer.data.model.PhysicalButtonDefaults
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.telecom.PhysicalButtonEventResult
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhysicalButtonsScreen(
  settings: SonicSettings,
  lastTestResult: PhysicalButtonEventResult?,
  onSetTestActive: (Boolean) -> Unit,
  onTriggerTestAction: (PhysicalButton, ButtonPressType) -> Unit,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  var selectedButton by remember { mutableStateOf(PhysicalButton.VOLUME_UP) }
  var selectedPressType by remember { mutableStateOf(ButtonPressType.SINGLE_PRESS) }

  val currentKey = PhysicalButtonDefaults.mappingKey(selectedButton, selectedPressType)
  val savedAction = settings.physicalButtonMappings[currentKey] ?: PhysicalButtonAction.NO_ACTION
  var draftAction by remember(currentKey, savedAction) { mutableStateOf(savedAction) }
  var draftLongPressMs by remember(settings.longPressDurationMs) {
    mutableFloatStateOf(settings.longPressDurationMs.toFloat())
  }
  var draftRejectSms by remember(settings.rejectWithSmsTemplate) {
    mutableStateOf(settings.rejectWithSmsTemplate)
  }
  var saveMessage by remember { mutableStateOf<String?>(null) }

  BackHandler { onBack() }

  DisposableEffect(Unit) {
    onSetTestActive(true)
    onDispose { onSetTestActive(false) }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("physical_buttons_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
        }
        Spacer(Modifier.width(4.dp))
        Text("Physical Button Controls", style = MaterialTheme.typography.headlineSmall)
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text("Enable Physical Button Shortcuts", style = MaterialTheme.typography.titleMedium)
              Text(
                "Only intercepts Volume keys during ringing or active calls when Sonic Dialer or the Call Screen is visible. Normal volume adjustment stays untouched otherwise.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = settings.physicalButtonsEnabled,
              onCheckedChange = { enabled ->
                onUpdateSettings { it.copy(physicalButtonsEnabled = enabled) }
              },
              modifier = Modifier.testTag("physical_buttons_master_switch")
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text("Silence Ring & Vibration on Button Press", style = MaterialTheme.typography.titleMedium)
              Text(
                "Stops ringing & vibration for that incoming call on unmapped Volume or Power/screen-off presses without putting your phone into Silent Mode.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = settings.silenceRingerOnButtonPress,
              onCheckedChange = { enabled ->
                onUpdateSettings { it.copy(silenceRingerOnButtonPress = enabled, silenceRingerOnScreenOff = enabled) }
              },
              modifier = Modifier.testTag("silence_ringer_button_press_switch")
            )
          }
        }
      }
    }

    // Button Selector
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("1. Select Physical Button", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PhysicalButton.entries.forEach { button ->
              FilterChip(
                selected = selectedButton == button,
                onClick = {
                  selectedButton = button
                  saveMessage = null
                },
                label = {
                  Text(
                    if (button.isSupportedByAndroid) button.label
                    else "${button.label} (Restricted)"
                  )
                },
                modifier = Modifier.testTag("select_button_${button.name.lowercase()}")
              )
            }
          }

          if (!selectedButton.isSupportedByAndroid) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = sonic.warningAmber.copy(alpha = 0.14f),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.warningAmber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = sonic.warningAmber)
                Text(
                  text = selectedButton.supportNote,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
            }
          } else {
            Text(
              selectedButton.supportNote,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Spacer(Modifier.height(4.dp))
          Text("2. Select Press Type", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonPressType.entries.forEach { press ->
              FilterChip(
                selected = selectedPressType == press,
                onClick = {
                  selectedPressType = press
                  saveMessage = null
                },
                label = { Text(press.label) },
                modifier = Modifier.testTag("select_press_${press.name.lowercase()}")
              )
            }
          }

          Text(
            "Long Press Duration: ${draftLongPressMs.roundToInt()} ms",
            style = MaterialTheme.typography.bodyMedium
          )
          Slider(
            value = draftLongPressMs,
            onValueChange = { draftLongPressMs = it },
            valueRange = 350f..1200f
          )
        }
      }
    }

    // Action Selector
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("3. Select Action", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          val grouped = PhysicalButtonAction.entries.groupBy { it.category }
          grouped.forEach { (category, actions) ->
            Text(category, style = MaterialTheme.typography.labelLarge, color = sonic.callGreen)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              actions.forEach { action ->
                FilterChip(
                  selected = draftAction == action,
                  enabled = selectedButton.isSupportedByAndroid,
                  onClick = {
                    draftAction = action
                    saveMessage = null
                  },
                  label = { Text(action.label) }
                )
              }
            }
          }

          if (draftAction == PhysicalButtonAction.REJECT_WITH_SMS ||
            settings.physicalButtonMappings.values.contains(PhysicalButtonAction.REJECT_WITH_SMS)
          ) {
            OutlinedTextField(
              value = draftRejectSms,
              onValueChange = { draftRejectSms = it.take(160) },
              label = { Text("Quick SMS Reject Template") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Button(
              onClick = {
                val updatedMap = settings.physicalButtonMappings.toMutableMap()
                if (draftAction == PhysicalButtonAction.NO_ACTION ||
                  draftAction == PhysicalButtonAction.RESTORE_DEFAULT_BEHAVIOR
                ) {
                  updatedMap.remove(currentKey)
                } else {
                  updatedMap[currentKey] = draftAction
                }
                onUpdateSettings {
                  it.copy(
                    physicalButtonMappings = updatedMap,
                    longPressDurationMs = draftLongPressMs.roundToInt(),
                    rejectWithSmsTemplate = draftRejectSms.trim().ifBlank { it.rejectWithSmsTemplate }
                  )
                }
                saveMessage = "Saved ${selectedButton.label} (${selectedPressType.label}) -> ${draftAction.label}"
              },
              enabled = selectedButton.isSupportedByAndroid,
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier
                .weight(1f)
                .testTag("save_button_mapping_btn")
            ) {
              Text("Save Rule", color = Color.Black)
            }

            OutlinedButton(
              onClick = {
                onUpdateSettings {
                  it.copy(
                    physicalButtonsEnabled = true,
                    physicalButtonMappings = PhysicalButtonDefaults.defaultMappings(),
                    longPressDurationMs = 650
                  )
                }
                saveMessage = "Restored default Volume Up / Down shortcuts."
              },
              modifier = Modifier.testTag("restore_button_defaults_btn")
            ) {
              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Defaults")
            }
          }

          saveMessage?.let { msg ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = sonic.callGreen, modifier = Modifier.size(16.dp))
              Text(msg, style = MaterialTheme.typography.labelMedium, color = sonic.callGreen)
            }
          }
        }
      }
    }

    // Live Hardware Button Tester
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.callGreen.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
          .testTag("physical_button_tester_card")
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Test Supported Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          Text(
            "Press your physical Volume Up or Volume Down key right now to verify Multi-Tap & Long Press detection, or tap Test Action below.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OutlinedButton(
            onClick = { onTriggerTestAction(selectedButton, selectedPressType) },
            modifier = Modifier.testTag("test_selected_button_action_btn")
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Test ${selectedButton.label} (${selectedPressType.label})")
          }
          lastTestResult?.let { res ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = res.statusMessage,
                style = MaterialTheme.typography.labelMedium,
                color = if (res.executed) sonic.callGreen else sonic.warningAmber,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
        }
      }
    }

    // Active Mappings List
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Saved Mappings (${settings.physicalButtonMappings.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
          )
          if (settings.physicalButtonMappings.isEmpty()) {
            Text(
              "No physical button shortcuts active. Volume buttons perform default OS volume control.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          } else {
            settings.physicalButtonMappings.entries.forEach { (key, action) ->
              val parts = key.split(":")
              val btn = runCatching { PhysicalButton.valueOf(parts.getOrNull(0).orEmpty()) }.getOrNull()
              val press = runCatching { ButtonPressType.valueOf(parts.getOrNull(1).orEmpty()) }.getOrNull()
              if (btn != null && press != null) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      selectedButton = btn
                      selectedPressType = press
                    }
                    .padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${btn.label} • ${press.label}", style = MaterialTheme.typography.bodyMedium)
                    Text(action.label, style = MaterialTheme.typography.labelSmall, color = sonic.callGreen)
                  }
                  IconButton(onClick = {
                    val updated = settings.physicalButtonMappings.toMutableMap().apply { remove(key) }
                    onUpdateSettings { it.copy(physicalButtonMappings = updated) }
                  }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove mapping", tint = sonic.declineRed)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
