package com.example.sonicdialer.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.model.AiLanguageOption
import com.example.sonicdialer.data.model.AnimationSpeedOption
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

@Composable
fun SonicShieldSettingsScreen(
  settings: SonicSettings,
  isCallScreeningHeld: Boolean,
  onRequestCallScreening: () -> Unit,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onOpenShieldTab: () -> Unit,
  onBack: () -> Unit
) {
  val sonic = LocalSonicColors.current
  SettingsScaffoldPage("SONIC Shield Settings", "Spam screening, caller lookup & call protection", onBack) {
    item {
      SettingsGroupCard("Real-Time Screening & Caller ID") {
        SettingsRoleRow(
          title = "Android Call Screening Role",
          subtitle = if (isCallScreeningHeld) "Active system CallScreeningService" else "Grant role for pre-ring spam blocking",
          isActive = isCallScreeningHeld,
          onAction = onRequestCallScreening,
          testTagName = "shield_role_enable_btn"
        )
        SettingsToggleRow(
          title = "Smart Call Screening (Silence Unknown)",
          subtitle = "Automatically silence callers not saved in your contacts",
          checked = settings.smartCallScreening,
          onCheckedChange = { v -> onUpdateSettings { it.copy(smartCallScreening = v) } },
          testTagName = "shield_smart_screening_switch"
        )
        SettingsToggleRow(
          title = "External Caller ID Lookup",
          subtitle = "Query configured lookup endpoint for unknown numbers",
          checked = settings.externalLookupEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(externalLookupEnabled = v) } }
        )
        OutlinedTextField(
          value = settings.externalLookupUrlTemplate,
          onValueChange = { url -> onUpdateSettings { it.copy(externalLookupUrlTemplate = url.trim()) } },
          label = { Text("Optional HTTPS Lookup Template ({number})") },
          placeholder = { Text("https://api.example.com/lookup?num={number}") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
    item {
      SettingsGroupCard("Block Rules & Spam Reports") {
        SettingsActionRow(
          title = "Open SONIC Shield & Recordings",
          subtitle = "Manage number series rules, spam reports & call lookup",
          icon = Icons.Default.Shield,
          iconTint = sonic.callGreen,
          onClick = onOpenShieldTab
        )
      }
    }
  }
}

@Composable
fun VoiceAssistantSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onOpenVoiceAssistant: () -> Unit,
  onBack: () -> Unit
) {
  val sonic = LocalSonicColors.current
  SettingsScaffoldPage("Voice Assistant Settings", "English, Tamil, Tanglish & voice automation", onBack) {
    item {
      SettingsGroupCard("Voice & Language Recognition") {
        SettingsChipGroup(
          title = "Preferred Assistant Language",
          options = AiLanguageOption.entries,
          selected = settings.aiPreferredLanguage,
          labelFor = { it.label },
          onSelect = { lang -> onUpdateSettings { it.copy(aiPreferredLanguage = lang) } }
        )
        SettingsToggleRow(
          title = "Keep Command & Chat History",
          subtitle = "Preserve recent assistant commands in session",
          checked = settings.voiceHistoryEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(voiceHistoryEnabled = v) } }
        )
        SettingsToggleRow(
          title = "Text-to-Speech Voice Feedback",
          subtitle = "Speak assistant confirmations aloud using Android TTS",
          checked = settings.voiceTtsFeedbackEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(voiceTtsFeedbackEnabled = v) } }
        )
        SettingsToggleRow(
          title = "Offline NLU Fallback",
          subtitle = "Always process local dial, missed-call & reminder intents offline",
          checked = settings.aiOfflineFallbackEnabled,
          onCheckedChange = { v -> onUpdateSettings { it.copy(aiOfflineFallbackEnabled = v) } }
        )
      }
    }
    item {
      SettingsGroupCard("Assistant Launch") {
        SettingsActionRow(
          title = "Open SONIC AI Assistant",
          subtitle = "Test voice commands in English, தமிழ் or Tanglish",
          icon = Icons.Default.GraphicEq,
          iconTint = sonic.callGreen,
          onClick = onOpenVoiceAssistant
        )
      }
    }
  }
}

@Composable
fun GameModeSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onApplyLowCacheNow: () -> Unit,
  onBack: () -> Unit
) {
  val sonic = LocalSonicColors.current
  SettingsScaffoldPage("Game Mode Settings", "Maximize FPS, silence distractions & protect touch", onBack) {
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (settings.gameModeEnabled) sonic.callGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
              Icons.Default.SportsEsports,
              contentDescription = null,
              tint = if (settings.gameModeEnabled) sonic.callGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
              if (settings.gameModeEnabled) "Game Mode is ACTIVE" else "Game Mode is OFF",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            "When active, SONIC strips GPU blur shaders, pauses decorative animations, suppresses non-essential background AI/cache overhead, and guards against accidental taps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          SettingsToggleRow(
            title = "Enable Game Mode",
            subtitle = "Master switch for lightweight gaming behavior",
            checked = settings.gameModeEnabled,
            onCheckedChange = { enabled ->
              onUpdateSettings { it.copy(gameModeEnabled = enabled) }
              if (enabled) onApplyLowCacheNow()
            },
            testTagName = "game_mode_master_switch"
          )
        }
      }
    }

    item {
      SettingsGroupCard("Active Game Mode Controls") {
        SettingsToggleRow(
          title = "Pause Decorative Animations",
          subtitle = "Stops Animation Store loops & button spring effects",
          checked = settings.gameModePauseHeavyAnimations,
          onCheckedChange = { v -> onUpdateSettings { it.copy(gameModePauseHeavyAnimations = v) } }
        )
        SettingsToggleRow(
          title = "Disable Liquid Glass Blur Shaders",
          subtitle = "Replaces API 31+ RenderEffect blur with zero-cost dark glass",
          checked = settings.gameModeDisableGlassBlur,
          onCheckedChange = { v -> onUpdateSettings { it.copy(gameModeDisableGlassBlur = v) } }
        )
        SettingsToggleRow(
          title = "Lower Image Memory Cache",
          subtitle = "Frees Coil bitmap memory immediately for foreground games",
          checked = settings.gameModeLowerImageCache,
          onCheckedChange = { v ->
            onUpdateSettings { it.copy(gameModeLowerImageCache = v) }
            if (v) onApplyLowCacheNow()
          }
        )
        SettingsToggleRow(
          title = "Pause Background AI Tasks",
          subtitle = "Suspends non-interactive AI requests while Game Mode is active",
          checked = settings.gameModePauseBackgroundAi,
          onCheckedChange = { v -> onUpdateSettings { it.copy(gameModePauseBackgroundAi = v) } }
        )
        SettingsToggleRow(
          title = "Hide Floating Dynamic Pill Overlay",
          subtitle = "Hides the active-call Dynamic Pill overlay during gameplay",
          checked = settings.gameModeHideDynamicPillOverlay,
          onCheckedChange = { v -> onUpdateSettings { it.copy(gameModeHideDynamicPillOverlay = v) } }
        )
        SettingsToggleRow(
          title = "In-Game Accidental Touch Guard",
          subtitle = "Keeps incoming controls guarded against stray gaming touches",
          checked = settings.lockControlsInGame,
          onCheckedChange = { v -> onUpdateSettings { it.copy(lockControlsInGame = v) } }
        )
      }
    }
  }
}

@Composable
fun PrivacyPermissionsSettingsScreen(
  isDefaultDialer: Boolean,
  isCallScreeningHeld: Boolean,
  onRequestDefaultDialer: () -> Unit,
  onRequestCallScreening: () -> Unit,
  onBack: () -> Unit
) {
  val context = LocalContext.current
  val hasOverlay = Settings.canDrawOverlays(context)
  val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
  val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

  SettingsScaffoldPage("Privacy and Permissions", "Roles, Keystore encryption & zero-storage picker", onBack) {
    item {
      SettingsGroupCard("System Roles & Access") {
        SettingsRoleRow(
          title = "Default Phone App Role",
          subtitle = if (isDefaultDialer) "Active default dialer" else "Required for incoming & active call UI",
          isActive = isDefaultDialer,
          onAction = onRequestDefaultDialer,
          testTagName = "privacy_default_dialer_btn"
        )
        SettingsRoleRow(
          title = "Caller ID & Spam Screening Role",
          subtitle = if (isCallScreeningHeld) "Active system call screener" else "Enable Android CallScreeningService",
          isActive = isCallScreeningHeld,
          onAction = onRequestCallScreening,
          testTagName = "privacy_screening_btn"
        )
        SettingsRoleRow(
          title = "Display Over Other Apps",
          subtitle = if (hasOverlay) "Granted for floating pill" else "Optional for floating pill over games",
          isActive = hasOverlay,
          onAction = { SystemTelephonyHelper.openOverlayPermissionSettings(context) },
          testTagName = "privacy_overlay_btn"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          val canFullScreen = SystemTelephonyHelper.canUseFullScreenIntent(context)
          SettingsRoleRow(
            title = "Full-Screen Call Intent",
            subtitle = if (canFullScreen) "Allowed to wake lockscreen" else "Grant for lockscreen incoming call UI",
            isActive = canFullScreen,
            onAction = { SystemTelephonyHelper.openFullScreenIntentSettings(context) },
            testTagName = "privacy_fullscreen_btn"
          )
        }
        SettingsRoleRow(
          title = "Microphone (Call Recording)",
          subtitle = if (hasMic) "Granted" else "Needed only if using Call Recording",
          isActive = hasMic,
          onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
          testTagName = "privacy_mic_btn"
        )
      }
    }

    item {
      SettingsGroupCard("Data & Privacy Guarantees") {
        Text(
          "• Zero broad storage permissions: Theme wallpapers, button photos, and contact avatars use Android Photo Picker (scoped one-time selection copied privately to app files).\n" +
            "• Android Keystore AES-256-GCM encrypts all stored AI provider keys.\n" +
            "• Remote Theme & Animation Store downloads strictly enforce HTTPS and <= 128 KB non-executable JSON.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
fun StorageDownloadsSettingsScreen(
  settings: SonicSettings,
  usage: ThemeAssetStorage.StorageUsageBreakdown,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onRefreshUsage: () -> Unit,
  onClearRemoteThemes: () -> Unit,
  onClearThemeAssets: () -> Unit,
  onClearContactPhotos: () -> Unit,
  onClearAnimationCache: () -> Unit,
  onBack: () -> Unit
) {
  val sonic = LocalSonicColors.current
  SettingsScaffoldPage("Storage and Downloads", "App-private media, store caches & limits", onBack) {
    item {
      SettingsGroupCard("Storage Footprint (${formatStorageBytes(usage.totalManagedBytes)})") {
        StorageStatRow("Theme & Button Photos", usage.themeAssetsBytes)
        StorageStatRow("Custom Contact Photos", usage.contactPhotosBytes)
        StorageStatRow("Online Theme Store Cache", usage.remoteThemesCacheBytes)
        StorageStatRow("Downloaded Animation Packs", usage.animationPacksBytes)
        StorageStatRow("Saved Call Recordings", usage.callRecordingsBytes)
        OutlinedButton(onClick = onRefreshUsage, modifier = Modifier.fillMaxWidth()) {
          Text("Refresh Storage Usage")
        }
      }
    }

    item {
      SettingsGroupCard("Download Cap & Cleanup") {
        Text("Maximum Store Cache Cap: ${settings.storeCacheMaxMb} MB")
        Slider(
          value = settings.storeCacheMaxMb.toFloat(),
          onValueChange = { v -> onUpdateSettings { it.copy(storeCacheMaxMb = v.roundToInt().coerceIn(8, 256)) } },
          valueRange = 8f..256f
        )
        OutlinedButton(onClick = onClearRemoteThemes, modifier = Modifier.fillMaxWidth()) {
          Text("Clear Online Theme Store Cache (${formatStorageBytes(usage.remoteThemesCacheBytes)})")
        }
        OutlinedButton(onClick = onClearAnimationCache, modifier = Modifier.fillMaxWidth()) {
          Text("Clear Downloaded Animation Packs (${formatStorageBytes(usage.animationPacksBytes)})")
        }
        Button(
          onClick = onClearThemeAssets,
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Clear Imported Wallpaper & Button Photos (${formatStorageBytes(usage.themeAssetsBytes)})")
        }
        Button(
          onClick = onClearContactPhotos,
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Clear All Custom Contact Photos (${formatStorageBytes(usage.contactPhotosBytes)})")
        }
      }
    }
  }
}

@Composable
private fun StorageStatRow(label: String, bytes: Long) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Text(formatStorageBytes(bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
fun PerformanceSettingsScreen(
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onClearMemoryCache: () -> Unit,
  onBack: () -> Unit
) {
  SettingsScaffoldPage("Performance Settings", "Tuned for 4 GB RAM devices & low battery", onBack) {
    item {
      SettingsGroupCard("4 GB RAM & Battery Optimization") {
        SettingsToggleRow(
          title = "Low RAM Mode",
          subtitle = "Disables decorative shaders, lowers bitmap caching & saves memory",
          checked = settings.lowRamMode,
          onCheckedChange = { v ->
            onUpdateSettings { it.copy(lowRamMode = v) }
            if (v) onClearMemoryCache()
          },
          testTagName = "perf_low_ram_switch"
        )
        SettingsToggleRow(
          title = "Reduce Motion Globally",
          subtitle = "Minimizes spring bounces and continuous Canvas overlays",
          checked = settings.perfReduceMotion,
          onCheckedChange = { v -> onUpdateSettings { it.copy(perfReduceMotion = v) } },
          testTagName = "perf_reduce_motion_switch"
        )
        SettingsToggleRow(
          title = "Disable Decorative Shadows",
          subtitle = "Flattens elevation shadows on cards and dial pads for faster rendering",
          checked = settings.perfDisableShadows,
          onCheckedChange = { v -> onUpdateSettings { it.copy(perfDisableShadows = v) } }
        )
        SettingsChipGroup(
          title = "UI Animation Speed",
          options = AnimationSpeedOption.entries,
          selected = settings.animationSpeed,
          labelFor = { it.label },
          onSelect = { spd -> onUpdateSettings { it.copy(animationSpeed = spd) } }
        )
      }
    }

    item {
      SettingsGroupCard("Call History Memory Cap") {
        Text("Loaded Call History Depth: ${settings.perfLimitCallHistoryDepth} entries")
        Slider(
          value = settings.perfLimitCallHistoryDepth.toFloat(),
          onValueChange = { v ->
            onUpdateSettings { it.copy(perfLimitCallHistoryDepth = v.roundToInt().coerceIn(50, 500)) }
          },
          valueRange = 50f..500f
        )
        OutlinedButton(onClick = onClearMemoryCache, modifier = Modifier.fillMaxWidth()) {
          Text("Trim Image Memory Cache Now")
        }
      }
    }
  }
}
