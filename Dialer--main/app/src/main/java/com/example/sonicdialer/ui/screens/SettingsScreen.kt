package com.example.sonicdialer.ui.screens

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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsPhone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.sonicdialer.data.model.AnimationSpeedOption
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
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: SonicSettings,
  isDefaultDialer: Boolean,
  isCallScreeningHeld: Boolean,
  onRequestDefaultDialer: () -> Unit,
  onRequestCallScreening: () -> Unit,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onResetAll: () -> Unit,
  onOpenPhysicalButtons: () -> Unit = {},
  onOpenThemeStudio: () -> Unit = {},
  onOpenAiSettings: () -> Unit = {},
  onOpenAnalytics: () -> Unit = {},
  recordingCapability: RecordingCapabilityReport? = null,
  isCheckingRecordingCapability: Boolean = false,
  onCheckRecordingCapability: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val sonic = LocalSonicColors.current
  var showResetConfirm by remember { mutableStateOf(false) }
  var pickingGroupRingtone by remember { mutableStateOf(false) }
  var resumeTick by remember { mutableIntStateOf(0) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        resumeTick++
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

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

  val singlePermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) {
    resumeTick++
  }

  val accentSwatches = listOf(0xFF00C853L, 0xFF29B6F6L, 0xFFFFFFFFL, 0xFFE6A23CL, 0xFFAB47BCL)
  val declineSwatches = listOf(0xFFD32F2FL, 0xFFB71C1CL, 0xFFE53935L, 0xFF8E244DL)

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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Customization & Settings", style = MaterialTheme.typography.headlineMedium)
        IconButton(
          onClick = { showResetConfirm = true },
          modifier = Modifier.testTag("reset_settings_button")
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "Reset Settings")
        }
      }
    }

    // Live Preview Card
    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(20.dp))
          .testTag("settings_live_preview")
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Live Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ContactAvatar(name = "Alex Mercer", photoUri = null, size = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text("Alex Mercer", style = MaterialTheme.typography.titleMedium, fontFamily = settings.contactFont.toFontFamily())
              Text(
                "+1 555 019 2834",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = settings.numberFont.toFontFamily(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(settings.callButtonColorArgb)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
            }
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(settings.declineButtonColorArgb)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
          }
          Text(
            "Display: ${settings.callDisplayMode.label} • Answer: ${settings.answerGestureMode.label}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // Studio, Sonic AI & Analytics Quick Entries
    item {
      SettingsCard(title = "Sonic AI, Theme Studio & Insights") {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenThemeStudio)
            .testTag("open_theme_studio_btn")
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.Palette, contentDescription = null, tint = sonic.callGreen)
            Column(modifier = Modifier.weight(1f)) {
              Text("Ultra Theme Studio v2 & Editors", style = MaterialTheme.typography.titleMedium)
              Text(
                "10 presets, per-screen themes, visual position & incoming call editors",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
          }
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAiSettings)
            .testTag("open_ai_settings_btn")
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
              Text("Sonic AI Assistant & Provider Setup", style = MaterialTheme.typography.titleMedium)
              Text(
                "Provider: ${settings.aiProvider.label} • Language: ${settings.aiPreferredLanguage.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
          }
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAnalytics)
            .testTag("open_analytics_automation_btn")
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.Analytics, contentDescription = null, tint = sonic.callGreen)
            Column(modifier = Modifier.weight(1f)) {
              Text("Call Analytics, Summaries & Automation", style = MaterialTheme.typography.titleMedium)
              Text(
                "Call charts, live call notes, editable reminders & IF/ELSE rules",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
          }
        }
      }
    }

    // Call Display Mode (Full-Screen vs Dynamic Island)
    item {
      val hasOverlayPerm = remember(resumeTick) { Settings.canDrawOverlays(context) }
      SettingsCard(title = "Call Display Mode (Incoming & Ongoing)") {
        Text(
          "Applies immediately to both incoming and active calls without interrupting live calls.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CallDisplayMode.entries.forEach { mode ->
            val selected = settings.callDisplayMode == mode
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (selected) sonic.callGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .weight(1f)
                .border(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) sonic.callGreen else sonic.dividerSubtle,
                  shape = RoundedCornerShape(14.dp)
                )
                .clickable {
                  onUpdateSettings { current ->
                    if (mode == CallDisplayMode.FULL_SCREEN) {
                      current.copy(
                        callDisplayMode = CallDisplayMode.FULL_SCREEN,
                        incomingCallLayout = IncomingCallLayout.FULL_SCREEN,
                        ongoingCallLayout = OngoingCallLayout.EXPANDED_CARD
                      )
                    } else {
                      current.copy(
                        callDisplayMode = CallDisplayMode.DYNAMIC_ISLAND,
                        incomingCallLayout = IncomingCallLayout.COMPACT_FLOATING,
                        ongoingCallLayout = OngoingCallLayout.MINIMAL_PILL,
                        floatingCallPillEnabled = true
                      )
                    }
                  }
                }
                .testTag("call_display_mode_${mode.name.lowercase()}")
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = if (selected) sonic.callGreen else MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = mode.description,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
        if (settings.callDisplayMode == CallDisplayMode.DYNAMIC_ISLAND && !hasOverlayPerm) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              "Grant optional 'Display over apps' for Dynamic Island over games.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { SystemTelephonyHelper.openOverlayPermissionSettings(context) }) {
              Text("Allow", color = sonic.callGreen)
            }
          }
        }
      }
    }

    // Roles & Permissions
    item {
      SettingsCard(title = "System Phone Roles") {
        RoleRow(
          title = "Default Phone App",
          subtitle = if (isDefaultDialer) "Sonic Dialer handles all system calls" else "Required for incoming & ongoing call UI",
          isActive = isDefaultDialer,
          onAction = onRequestDefaultDialer,
          testTag = "request_default_dialer_btn"
        )
        RoleRow(
          title = "Caller ID & Spam Screening Role",
          subtitle = if (isCallScreeningHeld) "Active real-time spam & block rule screening" else "Enable Android CallScreeningService",
          isActive = isCallScreeningHeld,
          onAction = onRequestCallScreening,
          testTag = "request_call_screening_btn"
        )
        val hasOverlay = remember(resumeTick) { Settings.canDrawOverlays(context) }
        RoleRow(
          title = "Display Over Apps (Optional)",
          subtitle = if (hasOverlay) "Granted for floating Dynamic Call Pill" else "Optional for floating pill over fullscreen games",
          isActive = hasOverlay,
          onAction = { SystemTelephonyHelper.openOverlayPermissionSettings(context) },
          testTag = "request_overlay_btn"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          val canFullScreen = remember(resumeTick) { SystemTelephonyHelper.canUseFullScreenIntent(context) }
          RoleRow(
            title = "Full-Screen Incoming Calls",
            subtitle = if (canFullScreen) "Allowed to wake lockscreen for incoming calls" else "Grant permission for full-screen lockscreen call alerts",
            isActive = canFullScreen,
            onAction = { SystemTelephonyHelper.openFullScreenIntentSettings(context) },
            testTag = "request_fullscreen_intent_btn"
          )
        }
      }
    }

    // Notification Permission & Diagnostics
    item {
      val diag = remember(resumeTick, isDefaultDialer) { NotificationDiagnostics.inspect(context) }
      SettingsCard(title = "Notification & Alert Diagnostics") {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (diag.hasAnyIssue) sonic.warningAmber.copy(alpha = 0.12f) else sonic.callGreen.copy(alpha = 0.12f),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              1.dp,
              if (diag.hasAnyIssue) sonic.warningAmber.copy(alpha = 0.45f) else sonic.callGreen.copy(alpha = 0.45f),
              RoundedCornerShape(14.dp)
            )
            .testTag("notification_diagnostics_card")
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = if (diag.hasAnyIssue) Icons.Default.Warning else Icons.Default.NotificationsActive,
              contentDescription = null,
              tint = if (diag.hasAnyIssue) sonic.warningAmber else sonic.callGreen
            )
            Text(
              text = diag.buildExplanation(),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          RoleRow(
            title = "Android 13+ Notification Permission",
            subtitle = if (diag.postNotificationsGranted) "POST_NOTIFICATIONS granted" else "Tap Enable to allow ongoing & incoming call notifications",
            isActive = diag.postNotificationsGranted,
            onAction = { singlePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            testTag = "diag_post_notifications_btn"
          )
        }
        RoleRow(
          title = "App Notifications Enabled",
          subtitle = if (diag.areNotificationsEnabled) "System notifications allowed" else "Blocked in Android Notification Settings",
          isActive = diag.areNotificationsEnabled,
          onAction = { NotificationDiagnostics.openAppNotificationSettings(context) },
          testTag = "diag_app_notifications_btn"
        )
        RoleRow(
          title = "Incoming Calls Channel (High Priority)",
          subtitle = if (diag.incomingChannelEnabled && diag.incomingChannelHighImportance) {
            "High priority enabled for full-screen & popup alerts"
          } else {
            "Enable High priority in Channel Settings for reliable incoming call UI"
          },
          isActive = diag.incomingChannelEnabled && diag.incomingChannelHighImportance,
          onAction = { NotificationDiagnostics.openChannelSettings(context, CallNotificationHelper.CHANNEL_INCOMING) },
          testTag = "diag_incoming_channel_btn"
        )
        RoleRow(
          title = "Ongoing Calls Channel",
          subtitle = if (diag.ongoingChannelEnabled) "Active ongoing call status bar enabled" else "Disabled in Android Settings",
          isActive = diag.ongoingChannelEnabled,
          onAction = { NotificationDiagnostics.openChannelSettings(context, CallNotificationHelper.CHANNEL_ONGOING) },
          testTag = "diag_ongoing_channel_btn"
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = { NotificationDiagnostics.openAppNotificationSettings(context) },
            modifier = Modifier.weight(1f)
          ) {
            Text("Notification Settings")
          }
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            OutlinedButton(
              onClick = { SystemTelephonyHelper.openFullScreenIntentSettings(context) },
              modifier = Modifier.weight(1f)
            ) {
              Text("Full-Screen Alert")
            }
          }
        }
      }
    }

    // Physical Button Customization Entry
    item {
      SettingsCard(title = "Physical Button Customization") {
        SettingSwitchRow(
          title = "Physical Button Call Controls",
          subtitle = "Assign Single, Double, Triple, or Long Press on Volume Up / Down during calls",
          checked = settings.physicalButtonsEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(physicalButtonsEnabled = v) } },
          testTag = "physical_buttons_settings_switch"
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPhysicalButtons)
            .testTag("open_physical_buttons_btn")
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.Hardware, contentDescription = null, tint = sonic.callGreen)
            Column(modifier = Modifier.weight(1f)) {
              Text("Configure Volume Key Shortcuts", style = MaterialTheme.typography.titleMedium)
              Text(
                "${settings.physicalButtonMappings.size} rule(s) active • Long press ${settings.longPressDurationMs} ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
          }
        }
      }
    }

    // Call Recording Controls & Privacy
    item {
      val hasMicPerm = remember(resumeTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      }
      SettingsCard(title = "Call Recording") {
        SettingSwitchRow(
          title = "Enable Call Recording",
          subtitle = "Allows manual recording from the call screen when supported by this device",
          checked = settings.callRecordingEnabled,
          onCheckedChange = { v ->
            onUpdateSettings {
              it.copy(
                callRecordingEnabled = v,
                autoRecordAllCalls = if (v) it.autoRecordAllCalls else false
              )
            }
          },
          testTag = "call_recording_enabled_switch"
        )
        SettingSwitchRow(
          title = "Auto-Record All Calls",
          subtitle = "Automatically records answered calls on supported Android/OEM hardware (requires Mic permission)",
          checked = settings.autoRecordAllCalls,
          onCheckedChange = { v -> onUpdateSettings { it.copy(autoRecordAllCalls = v) } },
          testTag = "auto_record_all_switch"
        )
        SettingSwitchRow(
          title = "Show Recording Consent Indicator",
          subtitle = "Displays clear recording notice during active call capture",
          checked = settings.recordingConsentBanner,
          onCheckedChange = { v -> onUpdateSettings { it.copy(recordingConsentBanner = v) } }
        )
        Text("Recording Audio Quality", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          RecordingQualityOption.entries.forEach { q ->
            FilterChip(
              selected = settings.recordingQuality == q,
              onClick = { onUpdateSettings { it.copy(recordingQuality = q) } },
              label = { Text(q.label) }
            )
          }
        }
        RoleRow(
          title = "Microphone Permission",
          subtitle = if (hasMicPerm) "RECORD_AUDIO granted for active call recording" else "Required before recording can start",
          isActive = hasMicPerm,
          onAction = { singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
          testTag = "recording_mic_permission_btn"
        )
        OutlinedButton(
          onClick = onCheckRecordingCapability,
          enabled = !isCheckingRecordingCapability,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("check_recording_capability_btn")
        ) {
          Text(if (isCheckingRecordingCapability) "Testing Audio Capture..." else "Test Device Recording Capability")
        }
        recordingCapability?.let { report ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = report.summary,
                style = MaterialTheme.typography.labelLarge,
                color = if (report.microphoneAudioCaptured || report.voiceCallLineSupported) sonic.callGreen else sonic.warningAmber
              )
              Text(
                text = report.technicalReason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.FiberManualRecord, contentDescription = null, tint = sonic.declineRed, modifier = Modifier.size(14.dp))
          Text(
            "Saved only in app-private storage (never uploaded) and preserved across updates. Recent recordings appear in Recents & Shield -> Recordings. Check local call recording consent laws.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // Game-Friendly & Accidental Touch Protection
    item {
      SettingsCard(title = "Gaming & Accidental Touch Protection") {
        Text("Incoming Call Presentation", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IncomingCallLayout.entries.forEach { layout ->
            FilterChip(
              selected = settings.incomingCallLayout == layout,
              onClick = {
                onUpdateSettings {
                  it.copy(
                    incomingCallLayout = layout,
                    callDisplayMode = if (layout == IncomingCallLayout.FULL_SCREEN) {
                      CallDisplayMode.FULL_SCREEN
                    } else {
                      CallDisplayMode.DYNAMIC_ISLAND
                    }
                  )
                }
              },
              label = { Text(layout.label) }
            )
          }
        }
        Text("Ongoing Call Layout", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OngoingCallLayout.entries.forEach { layout ->
            FilterChip(
              selected = settings.ongoingCallLayout == layout,
              onClick = {
                onUpdateSettings {
                  it.copy(
                    ongoingCallLayout = layout,
                    callDisplayMode = if (layout == OngoingCallLayout.MINIMAL_PILL) {
                      CallDisplayMode.DYNAMIC_ISLAND
                    } else {
                      CallDisplayMode.FULL_SCREEN
                    }
                  )
                }
              },
              label = { Text(layout.label) }
            )
          }
        }
        Text("Answer Gesture", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AnswerGestureMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.answerGestureMode == mode,
              onClick = { onUpdateSettings { it.copy(answerGestureMode = mode) } },
              label = { Text(mode.label) }
            )
          }
        }
        Text("Decline Gesture", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          DeclineGestureMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.declineGestureMode == mode,
              onClick = { onUpdateSettings { it.copy(declineGestureMode = mode) } },
              label = { Text(mode.label) }
            )
          }
        }
        Text(
          "Gesture Sensitivity Threshold (${(settings.gestureSensitivity * 100).toInt()}%)",
          style = MaterialTheme.typography.bodyMedium
        )
        Slider(
          value = settings.gestureSensitivity,
          onValueChange = { v -> onUpdateSettings { it.copy(gestureSensitivity = v) } },
          valueRange = 0.5f..0.95f
        )
        SettingSwitchRow(
          title = "Floating Dynamic Call Pill",
          subtitle = "Green active call capsule with live timer when returning to apps/games",
          checked = settings.floatingCallPillEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(floatingCallPillEnabled = v) } },
          testTag = "floating_call_pill_switch"
        )
        SettingSwitchRow(
          title = "Compact Dynamic Island by Default",
          subtitle = "Starts floating Dynamic Island collapsed to minimize screen space; tap to expand",
          checked = settings.dynamicIslandCompactDefault,
          onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicIslandCompactDefault = v) } }
        )
        SettingSwitchRow(
          title = "Two-Finger Pinch-to-Minimize",
          subtitle = "Pinch inward with two fingers on call or dialer screens to enter smart compact pill mode",
          checked = settings.twoFingerPinchMinimizeEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(twoFingerPinchMinimizeEnabled = v) } },
          testTag = "two_finger_pinch_switch"
        )
        SettingSwitchRow(
          title = "Long-Press Customization Mode",
          subtitle = "Long-press primary cards or call buttons to open their Theme Studio controls directly",
          checked = settings.longPressCustomizationEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(longPressCustomizationEnabled = v) } },
          testTag = "long_press_customization_switch"
        )
        Text(
          "Liquid Glass Intensity (${(settings.liquidGlassIntensity * 100).toInt()}%)",
          style = MaterialTheme.typography.bodyMedium
        )
        Slider(
          value = settings.liquidGlassIntensity,
          onValueChange = { v -> onUpdateSettings { it.copy(liquidGlassIntensity = v) } },
          valueRange = 0.45f..1.0f
        )
        SettingSwitchRow(
          title = "Block Background Tap Dismissal",
          subtitle = "Random touches outside buttons cannot dismiss call UI",
          checked = settings.preventBackgroundDismiss,
          onCheckedChange = { v -> onUpdateSettings { it.copy(preventBackgroundDismiss = v) } }
        )
        SettingSwitchRow(
          title = "In-Game Accidental Touch Guard",
          subtitle = "Requires deliberate swipe/hold & keeps controls separated",
          checked = settings.lockControlsInGame,
          onCheckedChange = { v -> onUpdateSettings { it.copy(lockControlsInGame = v) } }
        )
        SettingSwitchRow(
          title = "Flip Phone Face-Down to Silence",
          subtitle = "Uses accelerometer only while ringing (0% idle battery)",
          checked = settings.flipToSilence,
          onCheckedChange = { v -> onUpdateSettings { it.copy(flipToSilence = v) } }
        )
        SettingSwitchRow(
          title = "Power / Screen-Off Silences Incoming Ring",
          subtitle = "Silences incoming ringer when screen locks during ringing without ending the call",
          checked = settings.silenceRingerOnScreenOff,
          onCheckedChange = { v -> onUpdateSettings { it.copy(silenceRingerOnScreenOff = v) } }
        )
        SettingSwitchRow(
          title = "Smart Call Screening (Silence Unknown)",
          subtitle = "Silences unknown non-contact callers automatically",
          checked = settings.smartCallScreening,
          onCheckedChange = { v -> onUpdateSettings { it.copy(smartCallScreening = v) } }
        )
      }
    }

    // Performance Engine
    item {
      SettingsCard(title = "Performance Engine (4 GB RAM Optimization)") {
        SettingSwitchRow(
          title = "Low RAM Mode",
          subtitle = "Disables decorative animations, reduces image caching, removes extra shadows",
          checked = settings.lowRamMode,
          onCheckedChange = { v -> onUpdateSettings { it.copy(lowRamMode = v) } },
          testTag = "low_ram_mode_switch"
        )
        Text("Animation Speed", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AnimationSpeedOption.entries.forEach { spd ->
            FilterChip(
              selected = settings.animationSpeed == spd,
              onClick = { onUpdateSettings { it.copy(animationSpeed = spd) } },
              label = { Text(spd.label) }
            )
          }
        }
        SettingSwitchRow(
          title = "Dial Pad Haptic Feedback",
          subtitle = "Crisp tactile feedback on keypad tap",
          checked = settings.hapticDialPad,
          onCheckedChange = { v -> onUpdateSettings { it.copy(hapticDialPad = v) } }
        )
      }
    }

    // Visual Customization
    item {
      SettingsCard(title = "Appearance & Typography") {
        Text("Theme Mode", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SonicThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.themeMode == mode,
              onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
              label = { Text(mode.label) }
            )
          }
        }

        ColorSwatchRow(
          title = "Accent Color",
          swatches = accentSwatches,
          selected = settings.accentColorArgb,
          onSelect = { c -> onUpdateSettings { it.copy(accentColorArgb = c) } }
        )
        ColorSwatchRow(
          title = "Call Button Color",
          swatches = accentSwatches,
          selected = settings.callButtonColorArgb,
          onSelect = { c -> onUpdateSettings { it.copy(callButtonColorArgb = c) } }
        )
        ColorSwatchRow(
          title = "Decline Button Color",
          swatches = declineSwatches,
          selected = settings.declineButtonColorArgb,
          onSelect = { c -> onUpdateSettings { it.copy(declineButtonColorArgb = c) } }
        )

        Text("Keypad Button Size", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          KeypadButtonSize.entries.forEach { size ->
            FilterChip(
              selected = settings.keypadButtonSize == size,
              onClick = { onUpdateSettings { it.copy(keypadButtonSize = size) } },
              label = { Text(size.label) }
            )
          }
        }

        Text("Keypad Spacing", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          KeypadSpacing.entries.forEach { sp ->
            FilterChip(
              selected = settings.keypadSpacing == sp,
              onClick = { onUpdateSettings { it.copy(keypadSpacing = sp) } },
              label = { Text(sp.label) }
            )
          }
        }

        Text("Number Font", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FontChoice.entries.forEach { font ->
            FilterChip(
              selected = settings.numberFont == font,
              onClick = { onUpdateSettings { it.copy(numberFont = font) } },
              label = { Text(font.label) }
            )
          }
        }

        Text("Contact Font", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FontChoice.entries.forEach { font ->
            FilterChip(
              selected = settings.contactFont == font,
              onClick = { onUpdateSettings { it.copy(contactFont = font) } },
              label = { Text(font.label) }
            )
          }
        }

        Text("Contact Avatar Shape", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AvatarShapeOption.entries.forEach { shape ->
            FilterChip(
              selected = settings.avatarShape == shape,
              onClick = { onUpdateSettings { it.copy(avatarShape = shape) } },
              label = { Text(shape.label) }
            )
          }
        }

        Text("Navigation Layout", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          NavLayoutOption.entries.forEach { nav ->
            FilterChip(
              selected = settings.navLayout == nav,
              onClick = { onUpdateSettings { it.copy(navLayout = nav) } },
              label = { Text(nav.label) }
            )
          }
        }

        Text("Icon Style", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IconStyleOption.entries.forEach { ic ->
            FilterChip(
              selected = settings.iconStyle == ic,
              onClick = { onUpdateSettings { it.copy(iconStyle = ic) } },
              label = { Text(ic.label) }
            )
          }
        }

        Text("Call Screen Wallpaper", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CallWallpaperOption.entries.forEach { wp ->
            FilterChip(
              selected = settings.callWallpaper == wp,
              onClick = { onUpdateSettings { it.copy(callWallpaper = wp) } },
              label = { Text(wp.label) }
            )
          }
        }
      }
    }

    // Dual SIM Customization
    item {
      SettingsCard(title = "Dual SIM Management") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          DualSimMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.dualSimMode == mode,
              onClick = { onUpdateSettings { it.copy(dualSimMode = mode) } },
              label = { Text(mode.label) }
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = settings.sim1Label,
            onValueChange = { v -> onUpdateSettings { it.copy(sim1Label = v.take(16)) } },
            label = { Text("SIM 1 Name") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = settings.sim2Label,
            onValueChange = { v -> onUpdateSettings { it.copy(sim2Label = v.take(16)) } },
            label = { Text("SIM 2 Name") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
      }
    }

    // Ringtone, Vibration, Notifications & Carrier Settings
    item {
      SettingsCard(title = "Ringtone, Vibration & Carrier") {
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
          Column {
            Text("Default Ringtone (All Contacts)", style = MaterialTheme.typography.bodyLarge)
            Text(settings.customRingtoneTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
          Column {
            Text("Favourites / VIP Group Ringtone", style = MaterialTheme.typography.bodyLarge)
            Text(settings.groupRingtoneTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text("Select", color = MaterialTheme.colorScheme.primary)
        }

        Text("Vibration Pattern", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          VibrationPatternOption.entries.forEach { vp ->
            FilterChip(
              selected = settings.vibrationPattern == vp,
              onClick = { onUpdateSettings { it.copy(vibrationPattern = vp) } },
              label = { Text(vp.label) }
            )
          }
        }

        SettingSwitchRow(
          title = "Wake Screen on Incoming Call",
          subtitle = "Turns on display when an incoming call arrives",
          checked = settings.wakeScreenForCalls,
          onCheckedChange = { v -> onUpdateSettings { it.copy(wakeScreenForCalls = v) } }
        )

        SettingSwitchRow(
          title = "High-Importance Call Notifications",
          subtitle = "Enables heads-up call controls during active apps",
          checked = settings.highImportanceCallNotifications,
          onCheckedChange = { v -> onUpdateSettings { it.copy(highImportanceCallNotifications = v) } }
        )

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { SystemTelephonyHelper.openCarrierCallSettings(context) }
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.SettingsPhone, contentDescription = null)
            Column {
              Text("Carrier Call Settings", style = MaterialTheme.typography.titleMedium)
              Text(
                "Call waiting, call forwarding, call barring & voicemail settings",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }

    item {
      SettingsCard(title = "Privacy & Permissions Transparency") {
        Text(
          "• Contacts, call history, recordings, and theme images remain on your device unless you explicitly call an online AI provider.\n" +
            "• AI API keys are encrypted via Android Keystore.\n" +
            "• Gallery wallpapers use Android Photo Picker (no broad media storage permissions) and are stored privately in app storage.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Reset All Settings?") },
      text = { Text("Restores Super AMOLED defaults, fonts, gesture protection, and SIM labels.") },
      confirmButton = {
        Button(
          onClick = {
            onResetAll()
            showResetConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed)
        ) {
          Text("Reset", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun SettingsCard(
  title: String,
  content: @Composable () -> Unit
) {
  val sonic = LocalSonicColors.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      content()
    }
  }
}

@Composable
private fun RoleRow(
  title: String,
  subtitle: String,
  isActive: Boolean,
  onAction: () -> Unit,
  testTag: String
) {
  val sonic = LocalSonicColors.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (isActive) {
      Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = sonic.callGreen)
    } else {
      TextButton(onClick = onAction, modifier = Modifier.testTag(testTag)) {
        Text("Enable")
      }
    }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
    )
  }
}

@Composable
private fun ColorSwatchRow(
  title: String,
  swatches: List<Long>,
  selected: Long,
  onSelect: (Long) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(title, style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      swatches.forEach { argb ->
        val isSel = argb == selected
        Box(
          modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
              width = if (isSel) 2.5.dp else 1.dp,
              color = if (isSel) MaterialTheme.colorScheme.onSurface else Color.Gray,
              shape = CircleShape
            )
            .clickable { onSelect(argb) }
        )
      }
    }
  }
}
