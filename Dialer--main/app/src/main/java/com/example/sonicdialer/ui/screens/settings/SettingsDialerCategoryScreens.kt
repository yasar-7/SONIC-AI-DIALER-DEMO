package com.example.sonicdialer.ui.screens.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SettingsPhone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.sonicdialer.data.model.AnswerGestureMode
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.data.model.CallWallpaperOption
import com.example.sonicdialer.data.model.DeclineGestureMode
import com.example.sonicdialer.data.model.DualSimMode
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.data.model.IconStyleOption
import com.example.sonicdialer.data.model.IncomingCallLayout
import com.example.sonicdialer.data.model.KeypadButtonSize
import com.example.sonicdialer.data.model.KeypadSpacing
import com.example.sonicdialer.data.model.NavLayoutOption
import com.example.sonicdialer.data.model.OngoingCallLayout
import com.example.sonicdialer.data.model.RecordingQualityOption
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SonicThemeMode
import com.example.sonicdialer.data.model.VibrationPatternOption
import com.example.sonicdialer.telecom.CallNotificationHelper
import com.example.sonicdialer.telecom.NotificationDiagnostics
import com.example.sonicdialer.telecom.RecordingCapabilityReport
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

private val ACCENT_SWATCHES = listOf(0xFF00C853L, 0xFF29B6F6L, 0xFFFFFFFFL, 0xFFE6A23CL, 0xFFAB47BCL)
private val DECLINE_SWATCHES = listOf(0xFFD32F2FL, 0xFFB71C1CL, 0xFFE53935L, 0xFF8E244DL)

@Composable
fun GeneralSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onOpenThemeStudio: () -> Unit,
  onOpenAnalytics: () -> Unit,
  onBack: () -> Unit
) {
  val sonic = LocalSonicColors.current
  SettingsScaffoldPage("General Settings", "Appearance, typography & app navigation", onBack) {
    item {
      SettingsGroupCard("Visual Defaults & Colors") {
        SettingsChipGroup(
          title = "Base Theme Mode",
          options = SonicThemeMode.entries,
          selected = settings.themeMode,
          labelFor = { it.label },
          onSelect = { mode -> onUpdateSettings { it.copy(themeMode = mode) } }
        )
        SettingsColorSwatchRow(
          title = "Accent Color",
          swatches = ACCENT_SWATCHES,
          selected = settings.accentColorArgb,
          onSelect = { c -> onUpdateSettings { it.copy(accentColorArgb = c) } }
        )
        SettingsColorSwatchRow(
          title = "Accept Button Default Color",
          swatches = ACCENT_SWATCHES,
          selected = settings.callButtonColorArgb,
          onSelect = { c -> onUpdateSettings { it.copy(callButtonColorArgb = c) } }
        )
        SettingsColorSwatchRow(
          title = "Decline Button Default Color",
          swatches = DECLINE_SWATCHES,
          selected = settings.declineButtonColorArgb,
          onSelect = { c -> onUpdateSettings { it.copy(declineButtonColorArgb = c) } }
        )
      }
    }
    item {
      SettingsGroupCard("Typography & Navigation") {
        SettingsChipGroup(
          title = "Number Font",
          options = FontChoice.entries,
          selected = settings.numberFont,
          labelFor = { it.label },
          onSelect = { f -> onUpdateSettings { it.copy(numberFont = f) } }
        )
        SettingsChipGroup(
          title = "Contact Name Font",
          options = FontChoice.entries,
          selected = settings.contactFont,
          labelFor = { it.label },
          onSelect = { f -> onUpdateSettings { it.copy(contactFont = f) } }
        )
        SettingsChipGroup(
          title = "Navigation Bar Style",
          options = NavLayoutOption.entries,
          selected = settings.navLayout,
          labelFor = { it.label },
          onSelect = { nav -> onUpdateSettings { it.copy(navLayout = nav) } }
        )
        SettingsChipGroup(
          title = "Icon Style",
          options = IconStyleOption.entries,
          selected = settings.iconStyle,
          labelFor = { it.label },
          onSelect = { ic -> onUpdateSettings { it.copy(iconStyle = ic) } }
        )
        SettingsToggleRow(
          title = "Confirm Before Exiting Dialer",
          subtitle = "Require a second back press from main tab before closing the dialer",
          checked = settings.confirmBeforeExitDialer,
          onCheckedChange = { v -> onUpdateSettings { it.copy(confirmBeforeExitDialer = v) } },
          testTagName = "confirm_exit_dialer_switch"
        )
      }
    }
    item {
      SettingsGroupCard("Quick Studios & Insights") {
        SettingsActionRow(
          title = "Open Ultra Theme Studio",
          subtitle = "Customize presets, Liquid Glass, backgrounds & presets",
          icon = Icons.Default.Palette,
          iconTint = sonic.callGreen,
          onClick = onOpenThemeStudio
        )
        SettingsActionRow(
          title = "Call Analytics & Automation",
          subtitle = "Call charts, AI summaries, reminders & IF/ELSE rules",
          icon = Icons.Default.Analytics,
          iconTint = MaterialTheme.colorScheme.primary,
          onClick = onOpenAnalytics
        )
      }
    }
  }
}

@Composable
fun DialPadSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onBack: () -> Unit
) {
  SettingsScaffoldPage("Dial Pad Settings", "Keypad geometry, touch feedback & strips", onBack) {
    item {
      SettingsGroupCard("Keypad Layout") {
        SettingsChipGroup(
          title = "Button Size",
          options = KeypadButtonSize.entries,
          selected = settings.keypadButtonSize,
          labelFor = { it.label },
          onSelect = { sz -> onUpdateSettings { it.copy(keypadButtonSize = sz) } }
        )
        SettingsChipGroup(
          title = "Button Spacing",
          options = KeypadSpacing.entries,
          selected = settings.keypadSpacing,
          labelFor = { it.label },
          onSelect = { sp -> onUpdateSettings { it.copy(keypadSpacing = sp) } }
        )
      }
    }
    item {
      SettingsGroupCard("Feedback & Quick Access") {
        SettingsToggleRow(
          title = "Dial Pad Haptic Vibration",
          subtitle = "Crisp tactile tick when pressing keypad digits",
          checked = settings.hapticDialPad,
          onCheckedChange = { v -> onUpdateSettings { it.copy(hapticDialPad = v) } },
          testTagName = "dialpad_haptic_switch"
        )
        SettingsToggleRow(
          title = "Dial Pad DTMF Tone Sound",
          subtitle = "Play soft keypad tone when tapping numbers",
          checked = settings.dialpadSoundEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(dialpadSoundEnabled = v) } },
          testTagName = "dialpad_sound_switch"
        )
        SettingsToggleRow(
          title = "Show Recent Calls Strip",
          subtitle = "Display quick recent call suggestions above the dial pad",
          checked = settings.dialpadShowRecentCalls,
          onCheckedChange = { v -> onUpdateSettings { it.copy(dialpadShowRecentCalls = v) } }
        )
        SettingsToggleRow(
          title = "Show Favourites Speed-Dial Strip",
          subtitle = "Pin starred / speed-dial contacts directly above keypad",
          checked = settings.dialpadShowFavouritesStrip,
          onCheckedChange = { v -> onUpdateSettings { it.copy(dialpadShowFavouritesStrip = v) } }
        )
      }
    }
  }
}

@Composable
fun ContactSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onOpenContactPhotoStudio: () -> Unit,
  onBack: () -> Unit
) {
  val sonic = LocalSonicColors.current
  SettingsScaffoldPage("Contact Settings", "Sorting, avatars & photo visibility", onBack) {
    item {
      SettingsGroupCard("Sorting & Avatars") {
        SettingsToggleRow(
          title = "Sort Contacts by First Name",
          subtitle = "When off, sorts contacts alphabetically by last name",
          checked = settings.sortContactsByFirstName,
          onCheckedChange = { v -> onUpdateSettings { it.copy(sortContactsByFirstName = v) } },
          testTagName = "sort_contacts_first_name_switch"
        )
        SettingsChipGroup(
          title = "Default Contact Avatar Shape",
          options = AvatarShapeOption.entries,
          selected = settings.avatarShape,
          labelFor = { it.label },
          onSelect = { shape -> onUpdateSettings { it.copy(avatarShape = shape) } }
        )
      }
    }
    item {
      SettingsGroupCard("Contact Photo Visibility") {
        SettingsToggleRow(
          title = "Show Photos in Dial Pad Suggestions",
          subtitle = "Display contact photos in T9 & recent dial suggestions",
          checked = settings.showContactPhotosInDialpad,
          onCheckedChange = { v -> onUpdateSettings { it.copy(showContactPhotosInDialpad = v) } }
        )
        SettingsToggleRow(
          title = "Show Photos in Call History",
          subtitle = "Display contact photos inside Recents call entries",
          checked = settings.showContactPhotosInRecents,
          onCheckedChange = { v -> onUpdateSettings { it.copy(showContactPhotosInRecents = v) } }
        )
        SettingsToggleRow(
          title = "Show Photos During Calls",
          subtitle = "Render custom cropped contact photos on Incoming/Active call screens",
          checked = settings.showContactPhotosInCalls,
          onCheckedChange = { v -> onUpdateSettings { it.copy(showContactPhotosInCalls = v) } }
        )
      }
    }
    item {
      SettingsGroupCard("Per-Contact Photo Customization") {
        SettingsActionRow(
          title = "Open Contact Photo Studio",
          subtitle = "Crop, pinch-zoom & assign custom DP photos per contact",
          icon = Icons.Default.PhotoCamera,
          iconTint = sonic.callGreen,
          testTagName = "contact_settings_open_photo_studio",
          onClick = onOpenContactPhotoStudio
        )
      }
    }
  }
}

@Composable
fun CallSettingsScreen(
  settings: SonicSettings,
  recordingCapability: RecordingCapabilityReport?,
  isCheckingRecordingCapability: Boolean,
  onCheckRecordingCapability: () -> Unit,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onOpenPhysicalButtons: () -> Unit,
  onBack: () -> Unit
) {
  val context = LocalContext.current
  val sonic = LocalSonicColors.current
  var pickingGroupRingtone by remember { mutableStateOf(false) }
  val hasMicPerm = ContextCompat.checkSelfPermission(
    context, Manifest.permission.RECORD_AUDIO
  ) == PackageManager.PERMISSION_GRANTED
  val micPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) {}

  val ringtonePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { res ->
    if (res.resultCode == Activity.RESULT_OK) {
      val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
      } else {
        @Suppress("DEPRECATION")
        res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
      }
      val title = uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) } ?: "System Default"
      if (pickingGroupRingtone) {
        onUpdateSettings { it.copy(groupRingtoneUri = uri?.toString().orEmpty(), groupRingtoneTitle = title) }
      } else {
        onUpdateSettings { it.copy(customRingtoneUri = uri?.toString().orEmpty(), customRingtoneTitle = title) }
      }
    }
  }

  SettingsScaffoldPage("Call Settings", "Calling mode, Dual SIM, ringtones & recording", onBack) {
    item {
      SettingsGroupCard("Call Display & Layouts") {
        SettingsChipGroup(
          title = "Preferred Call Display Mode",
          options = CallDisplayMode.entries,
          selected = settings.callDisplayMode,
          labelFor = { it.label },
          onSelect = { mode ->
            onUpdateSettings {
              if (mode == CallDisplayMode.FULL_SCREEN) {
                it.copy(
                  callDisplayMode = mode,
                  incomingCallLayout = IncomingCallLayout.FULL_SCREEN,
                  ongoingCallLayout = OngoingCallLayout.EXPANDED_CARD
                )
              } else {
                it.copy(
                  callDisplayMode = mode,
                  incomingCallLayout = IncomingCallLayout.COMPACT_FLOATING,
                  ongoingCallLayout = OngoingCallLayout.MINIMAL_PILL,
                  floatingCallPillEnabled = true
                )
              }
            }
          }
        )
        SettingsChipGroup(
          title = "Incoming Call Layout",
          options = IncomingCallLayout.entries,
          selected = settings.incomingCallLayout,
          labelFor = { it.label },
          onSelect = { l -> onUpdateSettings { it.copy(incomingCallLayout = l) } }
        )
        SettingsChipGroup(
          title = "Ongoing Call Layout",
          options = OngoingCallLayout.entries,
          selected = settings.ongoingCallLayout,
          labelFor = { it.label },
          onSelect = { l -> onUpdateSettings { it.copy(ongoingCallLayout = l) } }
        )
        SettingsChipGroup(
          title = "Call Backdrop Preset",
          options = CallWallpaperOption.entries,
          selected = settings.callWallpaper,
          labelFor = { it.label },
          onSelect = { wp -> onUpdateSettings { it.copy(callWallpaper = wp) } }
        )
      }
    }

    item {
      SettingsGroupCard("Accidental Touch & Ring Protection") {
        SettingsChipGroup(
          title = "Answer Gesture Mode",
          options = AnswerGestureMode.entries,
          selected = settings.answerGestureMode,
          labelFor = { it.label },
          onSelect = { g -> onUpdateSettings { it.copy(answerGestureMode = g) } }
        )
        SettingsChipGroup(
          title = "Decline Gesture Mode",
          options = DeclineGestureMode.entries,
          selected = settings.declineGestureMode,
          labelFor = { it.label },
          onSelect = { g -> onUpdateSettings { it.copy(declineGestureMode = g) } }
        )
        Text("Gesture Sensitivity (${(settings.gestureSensitivity * 100).roundToInt()}%)")
        Slider(
          value = settings.gestureSensitivity,
          onValueChange = { v -> onUpdateSettings { it.copy(gestureSensitivity = v) } },
          valueRange = 0.5f..0.95f
        )
        SettingsToggleRow(
          title = "Block Background Tap Dismissal",
          subtitle = "Random touches outside buttons cannot dismiss call UI",
          checked = settings.preventBackgroundDismiss,
          onCheckedChange = { v -> onUpdateSettings { it.copy(preventBackgroundDismiss = v) } }
        )
        SettingsToggleRow(
          title = "In-Game Accidental Touch Guard",
          subtitle = "Requires deliberate swipe/hold & separates answer/decline targets",
          checked = settings.lockControlsInGame,
          onCheckedChange = { v -> onUpdateSettings { it.copy(lockControlsInGame = v) } }
        )
        SettingsToggleRow(
          title = "Flip Phone Face-Down to Silence",
          subtitle = "Uses accelerometer only during incoming ring",
          checked = settings.flipToSilence,
          onCheckedChange = { v -> onUpdateSettings { it.copy(flipToSilence = v) } }
        )
        SettingsToggleRow(
          title = "Screen-Off / Power Silences Incoming Ring",
          subtitle = "Silences ringer when locking screen during incoming call",
          checked = settings.silenceRingerOnScreenOff,
          onCheckedChange = { v -> onUpdateSettings { it.copy(silenceRingerOnScreenOff = v) } }
        )
      }
    }

    item {
      SettingsGroupCard("Dual SIM & Physical Buttons") {
        SettingsChipGroup(
          title = "Dual SIM Calling Rule",
          options = DualSimMode.entries,
          selected = settings.dualSimMode,
          labelFor = { it.label },
          onSelect = { m -> onUpdateSettings { it.copy(dualSimMode = m) } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = settings.sim1Label,
            onValueChange = { v -> onUpdateSettings { it.copy(sim1Label = v.take(16)) } },
            label = { Text("SIM 1 Label") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = settings.sim2Label,
            onValueChange = { v -> onUpdateSettings { it.copy(sim2Label = v.take(16)) } },
            label = { Text("SIM 2 Label") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
        SettingsToggleRow(
          title = "Physical Volume Key Shortcuts",
          subtitle = "Map Volume Up/Down presses during calls",
          checked = settings.physicalButtonsEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(physicalButtonsEnabled = v) } }
        )
        SettingsActionRow(
          title = "Configure Volume Button Mappings",
          subtitle = "${settings.physicalButtonMappings.size} rule(s) active • Long press ${settings.longPressDurationMs} ms",
          icon = Icons.Default.Hardware,
          iconTint = sonic.callGreen,
          testTagName = "open_physical_buttons_btn",
          onClick = onOpenPhysicalButtons
        )
      }
    }

    item {
      SettingsGroupCard("Ringtones, Recording & Carrier") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              pickingGroupRingtone = false
              val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                putExtra(
                  RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                  settings.customRingtoneUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
                )
              }
              ringtonePicker.launch(intent)
            }
            .padding(vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Default Ringtone", style = MaterialTheme.typography.bodyLarge)
            Text(settings.customRingtoneTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text("Select", color = MaterialTheme.colorScheme.primary)
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              pickingGroupRingtone = true
              val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                putExtra(
                  RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                  settings.groupRingtoneUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
                )
              }
              ringtonePicker.launch(intent)
            }
            .padding(vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("VIP / Favourites Ringtone", style = MaterialTheme.typography.bodyLarge)
            Text(settings.groupRingtoneTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text("Select", color = MaterialTheme.colorScheme.primary)
        }

        SettingsToggleRow(
          title = "Enable Call Recording",
          subtitle = "Shows Record control on active call screen when supported",
          checked = settings.callRecordingEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(callRecordingEnabled = v) } }
        )
        SettingsToggleRow(
          title = "Auto-Record All Calls",
          subtitle = "Automatically capture supported answered calls (requires Mic permission)",
          checked = settings.autoRecordAllCalls,
          onCheckedChange = { v -> onUpdateSettings { it.copy(autoRecordAllCalls = v) } }
        )
        SettingsChipGroup(
          title = "Recording Audio Quality",
          options = RecordingQualityOption.entries,
          selected = settings.recordingQuality,
          labelFor = { it.label },
          onSelect = { q -> onUpdateSettings { it.copy(recordingQuality = q) } }
        )
        SettingsRoleRow(
          title = "Microphone Permission",
          subtitle = if (hasMicPerm) "RECORD_AUDIO granted" else "Required for active call recording",
          isActive = hasMicPerm,
          onAction = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
          testTagName = "call_settings_mic_btn"
        )
        OutlinedButton(
          onClick = onCheckRecordingCapability,
          enabled = !isCheckingRecordingCapability,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(if (isCheckingRecordingCapability) "Testing Device Audio..." else "Test Device Recording Capability")
        }
        recordingCapability?.let { report ->
          Text(
            "${report.summary}: ${report.technicalReason}",
            style = MaterialTheme.typography.labelSmall,
            color = if (report.microphoneAudioCaptured || report.voiceCallLineSupported) sonic.callGreen else sonic.warningAmber
          )
        }
        SettingsActionRow(
          title = "Carrier Call Settings",
          subtitle = "Call waiting, forwarding, barring & voicemail",
          icon = Icons.Default.SettingsPhone,
          onClick = { SystemTelephonyHelper.openCarrierCallSettings(context) }
        )
      }
    }
  }
}

@Composable
fun DynamicIslandSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onBack: () -> Unit
) {
  val context = LocalContext.current
  val hasOverlay = remember { Settings.canDrawOverlays(context) }
  SettingsScaffoldPage("Dynamic Island Settings", "Floating capsule, pinch-to-minimize & glass depth", onBack) {
    item {
      SettingsGroupCard("Dynamic Capsule Behavior") {
        SettingsToggleRow(
          title = "Floating Dynamic Call Pill",
          subtitle = "Shows draggable live call capsule inside SONIC and over apps",
          checked = settings.floatingCallPillEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(floatingCallPillEnabled = v) } },
          testTagName = "di_floating_pill_switch"
        )
        SettingsToggleRow(
          title = "Start Compact by Default",
          subtitle = "Keep floating pill minimized until tapped or swiped",
          checked = settings.dynamicIslandCompactDefault,
          onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicIslandCompactDefault = v) } }
        )
        SettingsToggleRow(
          title = "Two-Finger Pinch-to-Minimize",
          subtitle = "Pinch inward on call screens to collapse into compact pill",
          checked = settings.twoFingerPinchMinimizeEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(twoFingerPinchMinimizeEnabled = v) } }
        )
        SettingsToggleRow(
          title = "Long-Press Direct Customization",
          subtitle = "Long-press Dynamic Island or Dustbin to jump straight into Theme Studio",
          checked = settings.longPressCustomizationEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(longPressCustomizationEnabled = v) } }
        )
        Text("Liquid Glass Intensity (${(settings.liquidGlassIntensity * 100).roundToInt()}%)")
        Slider(
          value = settings.liquidGlassIntensity,
          onValueChange = { v -> onUpdateSettings { it.copy(liquidGlassIntensity = v) } },
          valueRange = 0.45f..1.0f
        )
        SettingsRoleRow(
          title = "Display Over Other Apps",
          subtitle = if (hasOverlay) "Granted for system-wide Dynamic Pill" else "Grant to display Dynamic Island over games",
          isActive = hasOverlay,
          onAction = { SystemTelephonyHelper.openOverlayPermissionSettings(context) },
          testTagName = "di_overlay_perm_btn"
        )
      }
    }
  }
}

@Composable
fun NotificationSettingsScreen(
  settings: SonicSettings,
  isDefaultDialer: Boolean,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onBack: () -> Unit
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val sonic = LocalSonicColors.current
  var resumeTick by remember { mutableIntStateOf(0) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) resumeTick++
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notifPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { resumeTick++ }

  val diag = remember(resumeTick, isDefaultDialer) { NotificationDiagnostics.inspect(context) }

  SettingsScaffoldPage("Notification Settings", "Alert channels, lockscreen privacy & vibration", onBack) {
    item {
      SettingsGroupCard("Channel & Permission Health") {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (diag.hasAnyIssue) sonic.warningAmber.copy(alpha = 0.12f) else sonic.callGreen.copy(alpha = 0.12f),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              1.dp,
              if (diag.hasAnyIssue) sonic.warningAmber.copy(alpha = 0.4f) else sonic.callGreen.copy(alpha = 0.4f),
              RoundedCornerShape(14.dp)
            )
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              if (diag.hasAnyIssue) Icons.Default.Warning else Icons.Default.NotificationsActive,
              contentDescription = null,
              tint = if (diag.hasAnyIssue) sonic.warningAmber else sonic.callGreen
            )
            Text(diag.buildExplanation(), style = MaterialTheme.typography.labelMedium)
          }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          SettingsRoleRow(
            title = "Android 13+ Notification Permission",
            subtitle = if (diag.postNotificationsGranted) "POST_NOTIFICATIONS granted" else "Tap Enable to allow call alerts",
            isActive = diag.postNotificationsGranted,
            onAction = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            testTagName = "notif_post_perm_btn"
          )
        }
        SettingsRoleRow(
          title = "Incoming Call Channel (High Priority)",
          subtitle = if (diag.incomingChannelEnabled && diag.incomingChannelHighImportance) "High priority active" else "Open channel settings",
          isActive = diag.incomingChannelEnabled && diag.incomingChannelHighImportance,
          onAction = { NotificationDiagnostics.openChannelSettings(context, CallNotificationHelper.CHANNEL_INCOMING) },
          testTagName = "notif_incoming_channel_btn"
        )
        SettingsRoleRow(
          title = "Ongoing Call Channel",
          subtitle = if (diag.ongoingChannelEnabled) "Active ongoing call status bar enabled" else "Disabled in Android Settings",
          isActive = diag.ongoingChannelEnabled,
          onAction = { NotificationDiagnostics.openChannelSettings(context, CallNotificationHelper.CHANNEL_ONGOING) },
          testTagName = "notif_ongoing_channel_btn"
        )
      }
    }

    item {
      SettingsGroupCard("Alert & Privacy Behavior") {
        SettingsChipGroup(
          title = "Vibration Pattern",
          options = VibrationPatternOption.entries,
          selected = settings.vibrationPattern,
          labelFor = { it.label },
          onSelect = { vp -> onUpdateSettings { it.copy(vibrationPattern = vp) } }
        )
        SettingsToggleRow(
          title = "High-Importance Heads-Up Call Alerts",
          subtitle = "Keep incoming call alerts visible above running apps",
          checked = settings.highImportanceCallNotifications,
          onCheckedChange = { v -> onUpdateSettings { it.copy(highImportanceCallNotifications = v) } }
        )
        SettingsToggleRow(
          title = "Wake Screen on Incoming Call",
          subtitle = "Illuminate screen when a call arrives",
          checked = settings.wakeScreenForCalls,
          onCheckedChange = { v -> onUpdateSettings { it.copy(wakeScreenForCalls = v) } }
        )
        SettingsToggleRow(
          title = "Missed Call Notifications",
          subtitle = "Notify with quick Call Back action when calls are missed",
          checked = settings.missedCallNotificationsEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(missedCallNotificationsEnabled = v) } }
        )
        SettingsToggleRow(
          title = "Show Caller ID in Notifications",
          subtitle = "Display resolved contact or spam label inside alert banners",
          checked = settings.notificationShowCallerId,
          onCheckedChange = { v -> onUpdateSettings { it.copy(notificationShowCallerId = v) } }
        )
        SettingsToggleRow(
          title = "Hide Phone Number on Lockscreen",
          subtitle = "Mask digits on sensitive lockscreen notifications",
          checked = settings.notificationPrivacyHideNumberOnLockscreen,
          onCheckedChange = { v -> onUpdateSettings { it.copy(notificationPrivacyHideNumberOnLockscreen = v) } }
        )
      }
    }
  }
}
