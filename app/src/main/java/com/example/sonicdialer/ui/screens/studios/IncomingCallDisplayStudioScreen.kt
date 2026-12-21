package com.example.sonicdialer.ui.screens.studios

import android.graphics.drawable.Drawable
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.sonicdialer.telecom.ForegroundAppDetector
import com.example.sonicdialer.telecom.InstalledAppInfo
import com.example.sonicdialer.theme.AfterAnswerBehavior
import com.example.sonicdialer.theme.CallExperienceProfile
import com.example.sonicdialer.theme.CallExperienceStudioConfig
import com.example.sonicdialer.theme.ForegroundAppGroup
import com.example.sonicdialer.theme.IncomingCallDisplayMode
import com.example.sonicdialer.theme.IncomingModeProfile
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalSonicColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class StudioEditorTarget(val label: String) {
  DEFAULT("Default"),
  GROUP_1("Group 1"),
  GROUP_2("Group 2")
}

private enum class PreviewScenario(val label: String) {
  DEFAULT_PROFILE("Default"),
  GROUP_1("Group 1"),
  GROUP_2("Group 2"),
  FULL_SCREEN("Full Screen"),
  DYNAMIC_ISLAND("Dynamic Island"),
  NOTIFICATION("Notification"),
  AFTER_ANSWER("After Answer")
}

@Composable
fun IncomingCallDisplayStudioScreen(
  activeTheme: SonicThemeConfig,
  onSaveTheme: (SonicThemeConfig) -> Unit,
  onOpenVisualEditor: () -> Unit,
  onOpenAnimationTimeline: () -> Unit = {},
  onBack: () -> Unit
) {
  BackHandler { onBack() }
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val sonic = LocalSonicColors.current

  var config by remember(activeTheme.id, activeTheme.callExperience) {
    mutableStateOf(activeTheme.callExperience)
  }
  var editorTarget by remember { mutableStateOf(StudioEditorTarget.DEFAULT) }
  var hasUsageAccess by remember { mutableStateOf(ForegroundAppDetector.hasUsageAccessPermission(context)) }
  var hasOverlayAccess by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
  var appPickerGroupId by remember { mutableStateOf<String?>(null) }
  var previewScenario by remember { mutableStateOf(PreviewScenario.DYNAMIC_ISLAND) }
  var previewReplayToken by remember { mutableIntStateOf(0) }
  var previewAnimating by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasUsageAccess = ForegroundAppDetector.hasUsageAccessPermission(context)
        hasOverlayAccess = Settings.canDrawOverlays(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  LaunchedEffect(previewReplayToken) {
    if (previewReplayToken > 0) {
      previewAnimating = true
      delay(280)
      previewAnimating = false
    }
  }

  fun commitConfig(updated: CallExperienceStudioConfig) {
    val clean = CallExperienceStudioConfig.sanitize(updated)
    config = clean
    onSaveTheme(
      activeTheme.copy(
        callExperience = clean,
        incomingPresentation = clean.toLegacyIncomingPresentation()
      )
    )
  }

  val selectedGroup: ForegroundAppGroup? = when (editorTarget) {
    StudioEditorTarget.GROUP_1 -> config.group1
    StudioEditorTarget.GROUP_2 -> config.group2
    StudioEditorTarget.DEFAULT -> null
  }
  val editingProfile: CallExperienceProfile = selectedGroup?.profile ?: config.defaultProfile
  val modeProfile: IncomingModeProfile = editingProfile.activeModeProfile()

  fun updateEditingProfile(transform: (CallExperienceProfile) -> CallExperienceProfile) {
    val updatedProfile = CallExperienceProfile.sanitize(transform(editingProfile))
    val nextConfig = when (editorTarget) {
      StudioEditorTarget.DEFAULT -> config.copy(defaultProfile = updatedProfile)
      StudioEditorTarget.GROUP_1 -> config.copy(group1 = config.group1.copy(profile = updatedProfile))
      StudioEditorTarget.GROUP_2 -> config.copy(group2 = config.group2.copy(profile = updatedProfile))
    }
    commitConfig(nextConfig)
  }

  fun updateModeProfile(transform: (IncomingModeProfile) -> IncomingModeProfile) {
    updateEditingProfile { prof ->
      prof.withModeProfile(transform(prof.activeModeProfile()))
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .safeDrawingPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp)
        .align(Alignment.TopCenter)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("call_experience_back_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "Call Experience Studio",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
          )
          Text(
            "Unified incoming, Island, banner, after-answer & app groups",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = onOpenVisualEditor,
          modifier = Modifier.testTag("call_experience_visual_editor_btn")
        ) {
          Icon(Icons.Default.Layers, contentDescription = "Open visual layout editor")
        }
      }

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // 1. Foreground Detection & Usage Access Status
        item {
          LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = if (hasUsageAccess) Icons.Default.CheckCircle else Icons.Default.Security,
                  contentDescription = null,
                  tint = if (hasUsageAccess) sonic.callGreen else MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    "Foreground App-Based Profiles",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                  )
                  Text(
                    if (hasUsageAccess) "Usage Access granted • Queried only when a call rings"
                    else "Usage Access needed • Falls back to Default profile safely",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Switch(
                  checked = config.foregroundDetectionEnabled,
                  onCheckedChange = { enabled ->
                    commitConfig(config.copy(foregroundDetectionEnabled = enabled))
                  },
                  modifier = Modifier.testTag("foreground_detection_switch")
                )
              }

              Text(
                "Zero background polling: SONIC reads Android's UsageStats only on-demand when an incoming cellular call arrives (safe for 4 GB RAM & battery). Controls normal carrier calls only — not Instagram, WhatsApp, or Free Fire VoIP calls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedButton(
                  onClick = { ForegroundAppDetector.openUsageAccessSettings(context) },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("usage_access_settings_button")
                ) {
                  Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(if (hasUsageAccess) "Manage Access" else "Grant Usage Access", maxLines = 1)
                }
                if (!hasOverlayAccess) {
                  OutlinedButton(
                    onClick = {
                      runCatching {
                        context.startActivity(
                          android.content.Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:${context.packageName}")
                          ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                      }
                    },
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("overlay_permission_button")
                  ) {
                    Text("Allow Overlay", maxLines = 1)
                  }
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Default.VolumeUp,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  "Ring / Vibrate / Silent always follows Android system sound mode & physical volume buttons.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        // 2. Unified Profile Tabs: Default / Group 1 / Group 2
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            StudioEditorTarget.entries.forEach { target ->
              val label = when (target) {
                StudioEditorTarget.DEFAULT -> "Default"
                StudioEditorTarget.GROUP_1 -> "${config.group1.name.take(18)} (${config.group1.assignedPackages.size})"
                StudioEditorTarget.GROUP_2 -> "${config.group2.name.take(18)} (${config.group2.assignedPackages.size})"
              }
              FilterChip(
                selected = editorTarget == target,
                onClick = { editorTarget = target },
                label = { Text(label, maxLines = 1) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("profile_tab_${target.name.lowercase()}")
              )
            }
          }
        }

        // 3. Group Metadata & Installed App Assignment (only for Group 1 & Group 2)
        if (selectedGroup != null) {
          item {
            LiquidGlassSurface(
              modifier = Modifier.fillMaxWidth(),
              cornerRadius = 22.dp
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    "App Group Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                  )
                  Switch(
                    checked = selectedGroup.enabled,
                    onCheckedChange = { enabled ->
                      val next = if (selectedGroup.id == ForegroundAppGroup.GROUP_1_ID) {
                        config.copy(group1 = config.group1.copy(enabled = enabled))
                      } else {
                        config.copy(group2 = config.group2.copy(enabled = enabled))
                      }
                      commitConfig(next)
                    },
                    modifier = Modifier.testTag("group_enable_switch_${selectedGroup.id}")
                  )
                }

                OutlinedTextField(
                  value = selectedGroup.name,
                  onValueChange = { newName ->
                    val next = if (selectedGroup.id == ForegroundAppGroup.GROUP_1_ID) {
                      config.copy(group1 = config.group1.copy(name = newName))
                    } else {
                      config.copy(group2 = config.group2.copy(name = newName))
                    }
                    commitConfig(next)
                  },
                  label = { Text("Editable Group Name") },
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_name_input_${selectedGroup.id}")
                )

                Text(
                  if (selectedGroup.assignedPackages.isEmpty())
                    "No apps assigned yet. Tap below to pick installed apps (e.g., Instagram or Free Fire)."
                  else
                    "${selectedGroup.assignedPackages.size} app(s) assigned • Exclusive membership enforced",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (selectedGroup.assignedPackages.isNotEmpty()) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    selectedGroup.assignedPackages.sorted().forEach { pkg ->
                      Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                      ) {
                        Row(
                          modifier = Modifier
                            .clickable {
                              commitConfig(config.removePackageFromGroup(selectedGroup.id, pkg))
                            }
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Text(
                            pkg.substringAfterLast('.').ifBlank { pkg },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                          )
                          Spacer(Modifier.width(4.dp))
                          Icon(
                            Icons.Default.Close,
                            contentDescription = "Remove $pkg",
                            modifier = Modifier.size(16.dp)
                          )
                        }
                      }
                    }
                  }
                }

                Button(
                  onClick = { appPickerGroupId = selectedGroup.id },
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("manage_group_apps_button_${selectedGroup.id}")
                ) {
                  Icon(Icons.Default.Apps, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Assign Installed Apps")
                }
              }
            }
          }
        }

        // 4. Incoming Call Presentation & Banner Control
        item {
          LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Text(
                "Incoming Presentation • ${editingProfile.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                IncomingCallDisplayMode.entries.forEach { mode ->
                  FilterChip(
                    selected = editingProfile.primaryMode == mode,
                    onClick = {
                      updateEditingProfile { it.copy(primaryMode = mode) }
                    },
                    label = { Text(mode.label) },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("incoming_mode_${mode.name.lowercase()}")
                  )
                }
              }

              if (editingProfile.primaryMode == IncomingCallDisplayMode.DYNAMIC_ISLAND) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = if (editingProfile.showIncomingNotificationBanner) {
                      Icons.Default.NotificationsActive
                    } else {
                      Icons.Default.NotificationsOff
                    },
                    contentDescription = null,
                    tint = if (editingProfile.showIncomingNotificationBanner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                  )
                  Spacer(Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      "Show Incoming Notification Banner",
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = FontWeight.Medium
                    )
                    Text(
                      "Turn off for Dynamic Island Only. Hides the incoming heads-up banner only; the required Android ongoing-call notification stays active after you answer.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Switch(
                    checked = editingProfile.showIncomingNotificationBanner,
                    onCheckedChange = { show ->
                      updateEditingProfile { it.copy(showIncomingNotificationBanner = show) }
                    },
                    modifier = Modifier.testTag("toggle_incoming_notification_banner")
                  )
                }

                if (!editingProfile.showIncomingNotificationBanner && !hasOverlayAccess) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
                      .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(
                      Icons.Default.Warning,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      "Overlay permission is off, so SONIC will keep the incoming banner visible as a safety fallback until allowed.",
                      style = MaterialTheme.typography.bodySmall
                    )
                  }
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              Text(
                "After Answer Behavior",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                AfterAnswerBehavior.entries.forEach { behavior ->
                  FilterChip(
                    selected = editingProfile.afterAnswerBehavior == behavior,
                    onClick = { updateEditingProfile { it.copy(afterAnswerBehavior = behavior) } },
                    label = { Text(behavior.label) },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("after_answer_${behavior.name.lowercase()}")
                  )
                }
              }
              Text(
                editingProfile.afterAnswerBehavior.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        // 5. Visual Geometry & Controls Customization for Selected Mode
        item {
          LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                "Visual Design • ${editingProfile.primaryMode.label}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
              )
              LabeledSlider(
                label = "Glass Opacity",
                valueText = "${(modeProfile.bgAlpha * 100).toInt()}%",
                value = modeProfile.bgAlpha,
                range = 0.25f..1.0f,
                onValueChange = { v -> updateModeProfile { it.copy(bgAlpha = v) } }
              )
              LabeledSlider(
                label = "Corner Radius",
                valueText = "${modeProfile.cornerRadiusDp} dp",
                value = modeProfile.cornerRadiusDp.toFloat(),
                range = 0f..44f,
                onValueChange = { v -> updateModeProfile { it.copy(cornerRadiusDp = v.toInt()) } }
              )
              if (editingProfile.primaryMode != IncomingCallDisplayMode.FULL_SCREEN) {
                LabeledSlider(
                  label = "Width",
                  valueText = "${(modeProfile.widthFraction * 100).toInt()}%",
                  value = modeProfile.widthFraction,
                  range = 0.68f..1.0f,
                  onValueChange = { v -> updateModeProfile { it.copy(widthFraction = v) } }
                )
                LabeledSlider(
                  label = "Top Offset",
                  valueText = "${modeProfile.topOffsetDp} dp",
                  value = modeProfile.topOffsetDp.toFloat(),
                  range = 4f..140f,
                  onValueChange = { v -> updateModeProfile { it.copy(topOffsetDp = v.toInt()) } }
                )
              }

              ToggleRow("Show Caller Photo", modeProfile.showCallerPhoto) { v ->
                updateModeProfile { it.copy(showCallerPhoto = v) }
              }
              ToggleRow("Show Phone Number", modeProfile.showCallerNumber) { v ->
                updateModeProfile { it.copy(showCallerNumber = v) }
              }
              ToggleRow("Show SIM Badge", modeProfile.showSimBadge) { v ->
                updateModeProfile { it.copy(showSimBadge = v) }
              }
              ToggleRow("Show Spam / Caller ID Badge", modeProfile.showSpamBadge) { v ->
                updateModeProfile { it.copy(showSpamBadge = v) }
              }
              ToggleRow("Show Quick SMS Action", modeProfile.showQuickSms) { v ->
                updateModeProfile { it.copy(showQuickSms = v) }
              }
              ToggleRow("Privacy: Hide Number on Incoming", modeProfile.privacyHideNumber) { v ->
                updateModeProfile { it.copy(privacyHideNumber = v) }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedButton(
                  onClick = onOpenVisualEditor,
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                ) {
                  Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Visual Layout", maxLines = 1)
                }
                OutlinedButton(
                  onClick = onOpenAnimationTimeline,
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                ) {
                  Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Animations", maxLines = 1)
                }
              }
            }
          }
        }

        // 6. Live Call Experience Preview & Test (clearly labeled Simulated Preview)
        item {
          val previewProfile = when (previewScenario) {
            PreviewScenario.DEFAULT_PROFILE -> config.defaultProfile
            PreviewScenario.GROUP_1 -> config.group1.profile
            PreviewScenario.GROUP_2 -> config.group2.profile
            PreviewScenario.FULL_SCREEN -> editingProfile.copy(primaryMode = IncomingCallDisplayMode.FULL_SCREEN)
            PreviewScenario.DYNAMIC_ISLAND -> editingProfile.copy(primaryMode = IncomingCallDisplayMode.DYNAMIC_ISLAND)
            PreviewScenario.NOTIFICATION -> editingProfile.copy(primaryMode = IncomingCallDisplayMode.NOTIFICATION_STYLE)
            PreviewScenario.AFTER_ANSWER -> editingProfile
          }
          val isAfterAnswer = previewScenario == PreviewScenario.AFTER_ANSWER
          val animScale by animateFloatAsState(
            targetValue = if (previewAnimating) 1.05f else 1.0f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
            label = "preview_bounce"
          )

          LiquidGlassSurface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 24.dp),
            cornerRadius = 24.dp
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    "Live Call Experience Preview & Test",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    "SIMULATED PREVIEW • Uses your saved configuration (no real Telecom call)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                  )
                }
                IconButton(
                  onClick = { previewReplayToken++ },
                  modifier = Modifier.testTag("preview_replay_animation_btn")
                ) {
                  Icon(Icons.Default.PlayArrow, contentDescription = "Replay animation")
                }
              }

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                PreviewScenario.entries.forEach { sc ->
                  FilterChip(
                    selected = previewScenario == sc,
                    onClick = {
                      previewScenario = sc
                      previewReplayToken++
                    },
                    label = { Text(sc.label, maxLines = 1) },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("preview_chip_${sc.name.lowercase()}")
                  )
                }
              }

              SimulatedCallPreviewCanvas(
                profile = previewProfile,
                isAfterAnswer = isAfterAnswer,
                theme = activeTheme,
                scaleFactor = animScale
              )
            }
          }
        }
      }
    }
  }

  val targetGroupId = appPickerGroupId
  if (targetGroupId != null) {
    InstalledAppPickerDialog(
      groupId = targetGroupId,
      config = config,
      onDismiss = { appPickerGroupId = null },
      onAssignExclusive = { pkg ->
        commitConfig(config.assignPackageExclusively(targetGroupId, pkg))
      },
      onRemoveFromGroup = { pkg ->
        commitConfig(config.removePackageFromGroup(targetGroupId, pkg))
      }
    )
  }
}

@Composable
private fun SimulatedCallPreviewCanvas(
  profile: CallExperienceProfile,
  isAfterAnswer: Boolean,
  theme: SonicThemeConfig,
  scaleFactor: Float
) {
  val modeProfile = profile.activeModeProfile()
  val bgColor = Color(modeProfile.bgColorArgb ?: profile.customBgColorArgb ?: theme.dynamicIslandBgArgb)
  val accentColor = Color(modeProfile.accentColorArgb ?: profile.customAccentColorArgb ?: theme.dynamicIslandAccentArgb)
  val declineColor = Color(theme.declineButtonColorArgb)
  val callerNumberText = if (modeProfile.privacyHideNumber) "Hidden number" else "+91 98765 43210"
  val cornerDp = modeProfile.cornerRadiusDp.coerceIn(8, 36).dp

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(210.dp)
      .clip(RoundedCornerShape(22.dp))
      .background(
        Brush.verticalGradient(
          listOf(Color(0xFF0A1424), Color(0xFF050810))
        )
      )
      .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
      .padding(14.dp),
    contentAlignment = when {
      isAfterAnswer && profile.afterAnswerBehavior == AfterAnswerBehavior.FULL_SCREEN_ACTIVE -> Alignment.Center
      !isAfterAnswer && profile.primaryMode == IncomingCallDisplayMode.FULL_SCREEN -> Alignment.Center
      else -> Alignment.TopCenter
    }
  ) {
    AnimatedContent(
      targetState = Triple(profile.primaryMode, isAfterAnswer, profile.showIncomingNotificationBanner),
      label = "simulated_call_preview"
    ) { (mode, afterAns, showBanner) ->
      Box(
        modifier = Modifier
          .fillMaxWidth(
            if ((afterAns && profile.afterAnswerBehavior == AfterAnswerBehavior.FULL_SCREEN_ACTIVE) ||
              (!afterAns && mode == IncomingCallDisplayMode.FULL_SCREEN)
            ) 1f else modeProfile.widthFraction.coerceIn(0.74f, 1f)
          )
          .graphicsLayer(scaleX = scaleFactor, scaleY = scaleFactor)
          .clip(RoundedCornerShape(cornerDp))
          .background(bgColor.copy(alpha = modeProfile.bgAlpha.coerceIn(0.5f, 1f)))
          .border(1.2.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(cornerDp))
          .padding(14.dp)
      ) {
        if (afterAns) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = accentColor)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Arjun (Simulated)", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
              Text(
                "00:42 • ${profile.afterAnswerBehavior.label}",
                color = accentColor,
                fontSize = 12.sp,
                maxLines = 1
              )
            }
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(declineColor),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }
        } else if (mode == IncomingCallDisplayMode.FULL_SCREEN) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text("INCOMING CALL • SIMULATED", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            if (modeProfile.showCallerPhoto) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(accentColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
              ) {
                Text("A", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
              }
            }
            Text("Arjun Mehta", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (modeProfile.showCallerNumber) {
              Text(callerNumberText, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .clip(CircleShape)
                  .background(declineColor),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              }
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .clip(CircleShape)
                  .background(accentColor),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
              }
            }
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (modeProfile.showCallerPhoto) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.24f)),
                  contentAlignment = Alignment.Center
                ) {
                  Text("A", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text("Arjun Mehta", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1)
                Text(
                  if (mode == IncomingCallDisplayMode.DYNAMIC_ISLAND && !showBanner)
                    "Dynamic Island Only (No Heads-Up Banner)"
                  else if (modeProfile.showCallerNumber) callerNumberText else "Incoming call",
                  color = Color.White.copy(alpha = 0.7f),
                  fontSize = 11.sp,
                  maxLines = 1
                )
              }
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(declineColor),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
              }
              Spacer(Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(accentColor),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
              }
            }
            if (modeProfile.showSimBadge || modeProfile.showSpamBadge) {
              Text(
                listOfNotNull(
                  if (modeProfile.showSimBadge) "SIM 1" else null,
                  if (modeProfile.showSpamBadge) "Verified Contact" else null
                ).joinToString(" • "),
                color = accentColor,
                fontSize = 10.sp
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun InstalledAppPickerDialog(
  groupId: String,
  config: CallExperienceStudioConfig,
  onDismiss: () -> Unit,
  onAssignExclusive: (String) -> Unit,
  onRemoveFromGroup: (String) -> Unit
) {
  val context = LocalContext.current
  var query by remember { mutableStateOf("") }
  var loading by remember { mutableStateOf(true) }
  var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
  var conflictApp by remember { mutableStateOf<Pair<InstalledAppInfo, ForegroundAppGroup>?>(null) }

  val targetGroup = config.groupById(groupId) ?: return

  LaunchedEffect(Unit) {
    apps = withContext(Dispatchers.IO) { ForegroundAppDetector.loadLaunchableApps(context) }
    loading = false
  }

  val filtered = remember(apps, query) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) apps
    else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Assign Apps • ${targetGroup.name}") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search installed apps...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("app_picker_search_input")
        )
        if (loading) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(140.dp),
            contentAlignment = Alignment.Center
          ) {
            CircularProgressIndicator()
          }
        } else if (filtered.isEmpty()) {
          Text(
            "No launchable apps matched your search.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .height(310.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(filtered, key = { it.packageName }) { app ->
              val inThisGroup = app.packageName in targetGroup.assignedPackages
              val conflict = config.findConflictingGroup(groupId, app.packageName)
              val iconBitmap = remember(app.packageName) {
                drawableToBitmapSafe(app.icon)
              }
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (inThisGroup) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    when {
                      inThisGroup -> onRemoveFromGroup(app.packageName)
                      conflict != null -> conflictApp = app to conflict
                      else -> onAssignExclusive(app.packageName)
                    }
                  }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  if (iconBitmap != null) {
                    Image(
                      bitmap = iconBitmap,
                      contentDescription = app.label,
                      modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                    )
                  } else {
                    Box(
                      modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                  }
                  Spacer(Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
                    Text(
                      app.packageName,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  Spacer(Modifier.width(6.dp))
                  Text(
                    when {
                      inThisGroup -> "Added"
                      conflict != null -> conflict.name.take(10)
                      else -> "Add"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                      inThisGroup -> MaterialTheme.colorScheme.primary
                      conflict != null -> MaterialTheme.colorScheme.tertiary
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.SemiBold
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Done") }
    }
  )

  val activeConflict = conflictApp
  if (activeConflict != null) {
    val (app, otherGroup) = activeConflict
    AlertDialog(
      onDismissRequest = { conflictApp = null },
      title = { Text("Move App Between Groups?") },
      text = {
        Text("${app.label} is currently in \"${otherGroup.name}\". An app can belong to only one group at a time. Move it to \"${targetGroup.name}\"?")
      },
      confirmButton = {
        Button(
          onClick = {
            onAssignExclusive(app.packageName)
            conflictApp = null
          },
          colors = ButtonDefaults.buttonColors()
        ) {
          Text("Move Here")
        }
      },
      dismissButton = {
        TextButton(onClick = { conflictApp = null }) { Text("Cancel") }
      }
    )
  }
}

private fun drawableToBitmapSafe(drawable: Drawable?) = runCatching {
  drawable?.toBitmap(width = 64, height = 64)?.asImageBitmap()
}.getOrNull()

@Composable
private fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit
) {
  Column {
    Row(modifier = Modifier.fillMaxWidth()) {
      Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
      Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    Slider(value = value, onValueChange = onValueChange, valueRange = range)
  }
}

@Composable
private fun ToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
