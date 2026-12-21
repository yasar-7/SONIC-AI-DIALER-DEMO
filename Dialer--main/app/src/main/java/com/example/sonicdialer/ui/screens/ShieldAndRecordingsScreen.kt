package com.example.sonicdialer.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.data.local.BlockedRuleEntity
import com.example.sonicdialer.data.local.CallRecordingEntity
import com.example.sonicdialer.data.local.CallReminderEntity
import com.example.sonicdialer.data.local.SpamReportEntity
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.CallerIdentity
import com.example.sonicdialer.data.model.RecordingQualityOption
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.telecom.RecordingCapabilityReport
import com.example.sonicdialer.ui.components.AddBlockRuleDialog
import com.example.sonicdialer.ui.components.CallRecordingPlayerCard
import com.example.sonicdialer.ui.components.CallerIdBadge
import com.example.sonicdialer.ui.viewmodel.PlaybackState
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShieldAndRecordingsScreen(
  blockRules: List<BlockedRuleEntity>,
  spamReports: List<SpamReportEntity>,
  recordings: List<CallRecordingEntity>,
  reminders: List<CallReminderEntity>,
  playbackState: PlaybackState,
  lookupResult: CallerIdentity?,
  isLookingUp: Boolean,
  isCallScreeningHeld: Boolean,
  settings: SonicSettings,
  onRequestScreeningRole: () -> Unit,
  onAddBlockRule: (BlockRuleType, String, String) -> Unit,
  onToggleBlockRule: (Long, Boolean) -> Unit,
  onDeleteBlockRule: (BlockedRuleEntity) -> Unit,
  onClearSpamReport: (String) -> Unit,
  onLookupNumber: (String) -> Unit,
  onTogglePlayRecording: (CallRecordingEntity) -> Unit,
  onRenameRecording: (CallRecordingEntity, String) -> Unit,
  onDeleteRecording: (CallRecordingEntity) -> Unit,
  onCompleteReminder: (Long) -> Unit,
  onDeleteReminder: (Long) -> Unit,
  onCallNumber: (String) -> Unit,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onStopPlayback: () -> Unit = {},
  onSeekRecording: (Int) -> Unit = {},
  onForwardRecording10s: () -> Unit = {},
  onBackwardRecording10s: () -> Unit = {},
  onSelectPlaybackSpeed: (Float) -> Unit = {},
  onDismissPlaybackError: () -> Unit = {},
  recordingCapability: RecordingCapabilityReport? = null,
  isCheckingRecordingCapability: Boolean = false,
  onCheckRecordingCapability: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val sonic = LocalSonicColors.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAddRule by remember { mutableStateOf(false) }
  var renamingRecording by remember { mutableStateOf<CallRecordingEntity?>(null) }
  var deletingRecording by remember { mutableStateOf<CallRecordingEntity?>(null) }
  var lookupQuery by remember { mutableStateOf("") }
  var customUrlDraft by remember(settings.externalLookupUrlTemplate) {
    mutableStateOf(settings.externalLookupUrlTemplate)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("Shield & Audio", style = MaterialTheme.typography.headlineMedium)
      if (selectedTab == 0) {
        Button(
          onClick = { showAddRule = true },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.testTag("add_block_rule_button")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Block Rule", color = Color.White)
        }
      }
    }

    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = Color.Transparent,
      contentColor = MaterialTheme.colorScheme.primary
    ) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Blocking") })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Recordings") })
      Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Caller ID") })
      Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Reminders") })
    }

    Spacer(Modifier.height(10.dp))

    when (selectedTab) {
      0 -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 20.dp)
        ) {
          if (!isCallScreeningHeld) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.warningAmber.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Icon(Icons.Default.Shield, contentDescription = null, tint = sonic.warningAmber)
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Enable Call Screening Role", style = MaterialTheme.typography.titleMedium)
                    Text(
                      "Required on Android 10+ to automatically block spam, series, country, and name rules.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  TextButton(onClick = onRequestScreeningRole) { Text("Enable") }
                }
              }
            }
          }

          item {
            Text(
              "Active Block Rules (${blockRules.size})",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          if (blockRules.isEmpty()) {
            item {
              Text(
                "No custom block rules yet. Block by exact number, series prefix, contains digits, country code, or caller name.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          } else {
            items(blockRules, key = { it.id }) { rule ->
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      rule.pattern,
                      style = MaterialTheme.typography.titleMedium,
                      fontFamily = settings.numberFont.toFontFamily()
                    )
                    Text(
                      "${rule.ruleType.label} • ${rule.hitCount} blocked",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = { onToggleBlockRule(rule.id, it) }
                  )
                  IconButton(onClick = { onDeleteBlockRule(rule) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete rule", tint = sonic.declineRed)
                  }
                }
              }
            }
          }

          if (spamReports.isNotEmpty()) {
            item {
              Spacer(Modifier.height(6.dp))
              Text(
                "Reported Spam Numbers (${spamReports.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            items(spamReports, key = { it.normalizedNumber }) { report ->
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(report.normalizedNumber, style = MaterialTheme.typography.titleMedium)
                    Text(
                      "${report.status.label} • ${report.reportCount} report(s)",
                      style = MaterialTheme.typography.labelSmall,
                      color = sonic.declineRed
                    )
                  }
                  TextButton(onClick = { onClearSpamReport(report.normalizedNumber) }) {
                    Text("Unmark")
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        val totalBytes = remember(recordings) { recordings.sumOf { it.fileSizeBytes } }
        val activeRecording = remember(recordings, playbackState.playingId) {
          recordings.firstOrNull { it.id == playbackState.playingId }
        }
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 20.dp)
        ) {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Call Recording Storage & Quality", style = MaterialTheme.typography.titleMedium)
                Text(
                  "${recordings.size} recording(s) • ${PhoneNumberUtils.formatFileSize(totalBytes)} used",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  RecordingQualityOption.entries.forEach { q ->
                    FilterChip(
                      selected = settings.recordingQuality == q,
                      onClick = { onUpdateSettings { it.copy(recordingQuality = q) } },
                      label = { Text(q.label.substringBefore(" ")) }
                    )
                  }
                }
                Text(
                  "Note: Android 13 devices restrict third-party two-way line audio unless permitted by OEM firmware; Sonic Dialer validates captured audio and warns if silent.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                  onClick = onCheckRecordingCapability,
                  enabled = !isCheckingRecordingCapability,
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                  modifier = Modifier.testTag("shield_check_recording_support_btn")
                ) {
                  Text(if (isCheckingRecordingCapability) "Checking Audio Capture..." else "Verify Device Recording Audio")
                }
                recordingCapability?.let { report ->
                  Text(
                    text = "${report.summary}\n${report.technicalReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (report.microphoneAudioCaptured || report.voiceCallLineSupported) sonic.callGreen else sonic.warningAmber
                  )
                }
              }
            }
          }

          if (activeRecording != null) {
            item(key = "shield_active_player") {
              CallRecordingPlayerCard(
                recording = activeRecording,
                playbackState = playbackState,
                onTogglePlayPause = { onTogglePlayRecording(activeRecording) },
                onStop = onStopPlayback,
                onForward10s = onForwardRecording10s,
                onBackward10s = onBackwardRecording10s,
                onSeekTo = onSeekRecording,
                onSelectSpeed = onSelectPlaybackSpeed,
                onDismissError = onDismissPlaybackError
              )
            }
          }

          if (recordings.isEmpty()) {
            item {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 40.dp),
                contentAlignment = Alignment.Center
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                  Text("No call recordings yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          } else {
            items(recordings, key = { it.id }) { rec ->
              val isThisPlaying = playbackState.playingId == rec.id
              val fileExists = remember(rec.filePath) { File(rec.filePath).exists() }
              val dateText = remember(rec.createdAt) {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(rec.createdAt))
              }
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(
                    width = if (isThisPlaying) 1.5.dp else 1.dp,
                    color = if (isThisPlaying) sonic.callGreen else sonic.dividerSubtle,
                    shape = RoundedCornerShape(16.dp)
                  )
                  .clickable { onTogglePlayRecording(rec) }
                  .testTag("recording_item_${rec.id}")
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onTogglePlayRecording(rec) }) {
                      Icon(
                        imageVector = if (isThisPlaying && playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play or pause recording",
                        tint = if (fileExists) sonic.callGreen else sonic.warningAmber
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        rec.contactName?.takeIf { it.isNotBlank() } ?: rec.phoneNumber,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        buildString {
                          append("$dateText • ${PhoneNumberUtils.formatPlaybackTime(rec.durationMs)}")
                          append(" • ${PhoneNumberUtils.formatFileSize(rec.fileSizeBytes)}")
                          if (!fileExists) append(" • File missing")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fileExists) MaterialTheme.colorScheme.onSurfaceVariant else sonic.declineRed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        "${rec.fileName} • ${rec.audioSourceInfo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                    IconButton(onClick = { renamingRecording = rec }) {
                      Icon(Icons.Default.Edit, contentDescription = "Rename")
                    }
                    IconButton(onClick = {
                      val app = context.applicationContext as? SonicDialerApplication ?: return@IconButton
                      val shareIntent = app.container.recordingRepository.createShareIntent(rec)
                      if (shareIntent != null) {
                        context.startActivity(android.content.Intent.createChooser(shareIntent, "Export Recording"))
                      }
                    }) {
                      Icon(Icons.Default.Share, contentDescription = "Export recording")
                    }
                    IconButton(onClick = { deletingRecording = rec }) {
                      Icon(Icons.Default.Delete, contentDescription = "Delete recording", tint = sonic.declineRed)
                    }
                  }
                  if (isThisPlaying && playbackState.durationMs > 0) {
                    LinearProgressIndicator(
                      progress = { (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f) },
                      modifier = Modifier.fillMaxWidth(),
                      color = sonic.callGreen
                    )
                  }
                }
              }
            }
          }
        }
      }

      2 -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(bottom = 20.dp)
        ) {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Caller Identification Sources", style = MaterialTheme.typography.titleMedium)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("External Caller Lookup", style = MaterialTheme.typography.bodyLarge)
                    Text(
                      "Checks authorized endpoints or reports Unavailable honestly without scraping.",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Switch(
                    checked = settings.externalLookupEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(externalLookupEnabled = enabled) } }
                  )
                }

                OutlinedTextField(
                  value = customUrlDraft,
                  onValueChange = { customUrlDraft = it },
                  label = { Text("Authorized HTTPS Lookup URL (optional)") },
                  placeholder = { Text("https://api.example.com/lookup?number={number}") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
                Button(
                  onClick = {
                    onUpdateSettings { it.copy(externalLookupUrlTemplate = customUrlDraft.trim()) }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                  Text("Save Lookup Endpoint")
                }
              }
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedTextField(
                value = lookupQuery,
                onValueChange = { lookupQuery = it },
                label = { Text("Lookup Phone Number") },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("caller_lookup_input")
              )
              Button(
                onClick = { if (lookupQuery.isNotBlank()) onLookupNumber(lookupQuery) },
                enabled = !isLookingUp && lookupQuery.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                modifier = Modifier.testTag("caller_lookup_button")
              ) {
                Icon(Icons.Default.Search, contentDescription = "Lookup", tint = Color.Black)
              }
            }
          }

          lookupResult?.let { res ->
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
                  .testTag("caller_lookup_result")
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    res.displayName ?: "Unidentified Caller",
                    style = MaterialTheme.typography.titleLarge
                  )
                  Text(
                    "Number: ${res.normalizedNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = settings.numberFont.toFontFamily()
                  )
                  Text(
                    "Identification source: ${res.source.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  CallerIdBadge(source = res.source, spamStatus = res.spamStatus)
                  res.externalStatusNote?.let { note ->
                    Text(
                      note,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }
      }

      3 -> {
        if (reminders.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              "No call reminders scheduled. Tap Remind Me on any call log entry.",
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
          ) {
            items(reminders, key = { it.id }) { rem ->
              val timeStr = remember(rem.triggerAtMillis) {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(rem.triggerAtMillis))
              }
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      rem.contactName?.takeIf { it.isNotBlank() } ?: rem.phoneNumber,
                      style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                      "$timeStr" + if (rem.note.isNotBlank()) " • ${rem.note}" else "",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  IconButton(onClick = { onCallNumber(rem.phoneNumber) }) {
                    Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen)
                  }
                  if (!rem.isCompleted) {
                    IconButton(onClick = { onCompleteReminder(rem.id) }) {
                      Icon(Icons.Default.Check, contentDescription = "Done")
                    }
                  }
                  IconButton(onClick = { onDeleteReminder(rem.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = sonic.declineRed)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddRule) {
    AddBlockRuleDialog(
      onSave = { type, pattern, label ->
        onAddBlockRule(type, pattern, label)
        showAddRule = false
      },
      onDismiss = { showAddRule = false }
    )
  }

  renamingRecording?.let { target ->
    var newName by remember { mutableStateOf(target.fileName.substringBeforeLast('.')) }
    AlertDialog(
      onDismissRequest = { renamingRecording = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Rename Recording") },
      text = {
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("File Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameRecording(target, newName)
            renamingRecording = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
        ) {
          Text("Rename", color = Color.Black)
        }
      },
      dismissButton = {
        TextButton(onClick = { renamingRecording = null }) { Text("Cancel") }
      }
    )
  }

  deletingRecording?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingRecording = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Delete Recording?") },
      text = {
        Text("Permanently delete \"${target.fileName}\" (${PhoneNumberUtils.formatFileSize(target.fileSizeBytes)}) from this device?")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteRecording(target)
            deletingRecording = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed)
        ) {
          Text("Delete", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingRecording = null }) { Text("Cancel") }
      }
    )
  }
}
