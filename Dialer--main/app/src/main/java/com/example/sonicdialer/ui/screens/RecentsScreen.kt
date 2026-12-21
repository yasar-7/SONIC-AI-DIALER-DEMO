package com.example.sonicdialer.ui.screens

import android.provider.CallLog
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.sonicdialer.data.local.CallRecordingEntity
import com.example.sonicdialer.data.local.SpamReportEntity
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.CallLogFilter
import com.example.sonicdialer.data.model.CallLogItem
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.ui.components.AddEditContactDialog
import com.example.sonicdialer.ui.components.CallRecordingPlayerCard
import com.example.sonicdialer.ui.components.CallerIdBadge
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.ScheduleReminderDialog
import com.example.sonicdialer.ui.components.SimSelectionDialog
import com.example.sonicdialer.ui.viewmodel.PlaybackState
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecentsScreen(
  callLogs: List<CallLogItem>,
  selectedFilter: CallLogFilter,
  searchQuery: String,
  hasCallLogPermission: Boolean,
  sims: List<SimAccountInfo>,
  settings: SonicSettings,
  pendingDetailNumber: String? = null,
  onConsumePendingDetailNumber: () -> Unit = {},
  onSelectFilter: (CallLogFilter) -> Unit,
  onSearchChange: (String) -> Unit,
  onRequestPermission: () -> Unit,
  onPlaceCall: (String, Int?, Boolean, (List<SimAccountInfo>) -> Unit) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onClearAll: () -> Unit,
  onBlockNumber: (BlockRuleType, String, String) -> Unit,
  onReportSpam: (String) -> Unit,
  onScheduleReminder: (String, String?, String, Int) -> Unit,
  onSaveContact: (String, List<String>) -> Unit,
  spamReports: List<SpamReportEntity> = emptyList(),
  onUnmarkSpam: (String) -> Unit = {},
  recordings: List<CallRecordingEntity> = emptyList(),
  playbackState: PlaybackState = PlaybackState(),
  onTogglePlayRecording: (CallRecordingEntity) -> Unit = {},
  onRenameRecording: (CallRecordingEntity, String) -> Unit = { _, _ -> },
  onDeleteRecording: (CallRecordingEntity) -> Unit = {},
  onStopPlayback: () -> Unit = {},
  onSeekRecording: (Int) -> Unit = {},
  onForwardRecording10s: () -> Unit = {},
  onBackwardRecording10s: () -> Unit = {},
  onSelectPlaybackSpeed: (Float) -> Unit = {},
  onDismissPlaybackError: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val sonic = LocalSonicColors.current
  var expandedId by remember { mutableStateOf<Long?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var reminderTarget by remember { mutableStateOf<CallLogItem?>(null) }
  var addContactTarget by remember { mutableStateOf<CallLogItem?>(null) }
  var simChooserNumber by remember { mutableStateOf<String?>(null) }
  var detailTarget by remember { mutableStateOf<CallLogItem?>(null) }
  var renamingRecording by remember { mutableStateOf<CallRecordingEntity?>(null) }
  var deletingRecording by remember { mutableStateOf<CallRecordingEntity?>(null) }

  LaunchedEffect(pendingDetailNumber, callLogs) {
    val num = pendingDetailNumber?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
    val match = callLogs.firstOrNull { PhoneNumberUtils.numbersMatch(it.number, num) || it.number == num }
    if (match != null) {
      expandedId = match.id
      detailTarget = match
    } else {
      detailTarget = CallLogItem(
        id = -1L,
        number = num,
        normalizedNumber = PhoneNumberUtils.normalize(num),
        cachedName = null,
        photoUri = null,
        callType = CallLog.Calls.MISSED_TYPE,
        dateMillis = System.currentTimeMillis(),
        durationSeconds = 0L,
        simSlotIndex = null,
        simDisplayLabel = null
      )
    }
    onConsumePendingDetailNumber()
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text("Recents", style = MaterialTheme.typography.headlineMedium)
      if (callLogs.isNotEmpty()) {
        IconButton(
          onClick = { showClearConfirm = true },
          modifier = Modifier.testTag("clear_call_log_button")
        ) {
          Icon(Icons.Default.DeleteSweep, contentDescription = "Clear call history")
        }
      }
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      placeholder = { Text("Search call history") },
      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(onClick = { onSearchChange("") }) {
            Icon(Icons.Default.Close, contentDescription = "Clear search")
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("recents_search_input")
    )

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(vertical = 10.dp)
    ) {
      items(CallLogFilter.entries) { filter ->
        FilterChip(
          selected = selectedFilter == filter,
          onClick = { onSelectFilter(filter) },
          label = { Text(filter.label) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            selectedLabelColor = MaterialTheme.colorScheme.primary
          )
        )
      }
    }

    if (!hasCallLogPermission) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
          Text("Call Log Permission Needed", style = MaterialTheme.typography.titleMedium)
          Text(
            "Grant Call Log access to view incoming, outgoing, missed, rejected, and blocked calls.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
          ) {
            Text("Grant Access", color = Color.Black)
          }
        }
      }
    } else if (callLogs.isEmpty() && recordings.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
          Text("No calls in ${selectedFilter.label}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
      ) {
        if (callLogs.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
            ) {
              Text(
                text = "No calls in ${selectedFilter.label}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
              )
            }
          }
        } else {
          items(callLogs, key = { it.id }) { item ->
            val isExpanded = expandedId == item.id
            val spamMatch = remember(spamReports, item.number) {
              spamReports.firstOrNull { PhoneNumberUtils.numbersMatch(it.normalizedNumber, item.number) }
            }
            CallLogRowCard(
              item = item,
              spamReport = spamMatch,
              isExpanded = isExpanded,
              settings = settings,
              onToggleExpand = { expandedId = if (isExpanded) null else item.id },
              onOpenDetails = { detailTarget = item },
              onCall = {
                onPlaceCall(item.number, null, false) {
                  simChooserNumber = item.number
                }
              },
              onMessage = { SystemTelephonyHelper.openSmsApp(context, item.number) },
              onAddContact = { addContactTarget = item },
              onRemind = { reminderTarget = item },
              onBlock = {
                onBlockNumber(BlockRuleType.EXACT_NUMBER, item.number, item.cachedName ?: "Blocked from Recents")
              },
              onReportSpam = { onReportSpam(item.number) },
              onUnmarkSpam = { onUnmarkSpam(item.number) },
              onDelete = { onDeleteEntry(item.id) }
            )
          }
        }

        if (recordings.isNotEmpty()) {
          val activeRecording = recordings.firstOrNull { it.id == playbackState.playingId }
          item {
            Spacer(Modifier.height(10.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.testTag("recents_recordings_section")
            ) {
              Icon(Icons.Default.GraphicEq, contentDescription = null, tint = sonic.callGreen, modifier = Modifier.size(18.dp))
              Text(
                text = "Recent Call Recordings (${recordings.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
          if (activeRecording != null) {
            item(key = "recents_active_player") {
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
          items(recordings.take(20), key = { "rec_${it.id}" }) { rec ->
            val isThisPlaying = playbackState.playingId == rec.id
            val fileExists = remember(rec.filePath) { File(rec.filePath).exists() }
            val recDateText = remember(rec.createdAt) {
              SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(rec.createdAt))
            }
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(
                  width = if (isThisPlaying) 1.5.dp else 1.dp,
                  color = if (isThisPlaying) sonic.callGreen else sonic.dividerSubtle.copy(alpha = 0.7f),
                  shape = RoundedCornerShape(16.dp)
                )
                .clickable { onTogglePlayRecording(rec) }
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
                      text = rec.contactName?.takeIf { it.isNotBlank() } ?: rec.phoneNumber,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = buildString {
                        append("$recDateText • ${PhoneNumberUtils.formatPlaybackTime(rec.durationMs)}")
                        append(" • ${PhoneNumberUtils.formatFileSize(rec.fileSizeBytes)}")
                        if (!fileExists) append(" • File missing")
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = if (fileExists) MaterialTheme.colorScheme.onSurfaceVariant else sonic.declineRed,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  IconButton(onClick = { renamingRecording = rec }) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename recording")
                  }
                  IconButton(onClick = {
                    val app = context.applicationContext as? SonicDialerApplication ?: return@IconButton
                    val shareIntent = app.container.recordingRepository.createShareIntent(rec)
                    if (shareIntent != null) {
                      context.startActivity(android.content.Intent.createChooser(shareIntent, "Export Recording"))
                    }
                  }) {
                    Icon(Icons.Default.Share, contentDescription = "Share recording")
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
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Clear Call History?") },
      text = { Text("This permanently deletes all call log entries from this device.") },
      confirmButton = {
        Button(
          onClick = {
            onClearAll()
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed)
        ) {
          Text("Clear All", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      }
    )
  }

  reminderTarget?.let { item ->
    ScheduleReminderDialog(
      number = item.number,
      name = item.cachedName,
      onSchedule = { note, mins ->
        onScheduleReminder(item.number, item.cachedName, note, mins)
        reminderTarget = null
      },
      onDismiss = { reminderTarget = null }
    )
  }

  addContactTarget?.let { item ->
    AddEditContactDialog(
      initialName = item.cachedName.orEmpty(),
      initialNumbers = listOf(item.number),
      title = "Save Contact",
      onSave = { name, nums ->
        onSaveContact(name, nums)
        addContactTarget = null
      },
      onDismiss = { addContactTarget = null }
    )
  }

  simChooserNumber?.let { number ->
    SimSelectionDialog(
      number = number,
      sims = sims,
      onSelectSim = { slot ->
        simChooserNumber = null
        onPlaceCall(number, slot, false) {}
      },
      onDismiss = { simChooserNumber = null }
    )
  }

  detailTarget?.let { item ->
    val formattedTime = remember(item.dateMillis) {
      SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(item.dateMillis))
    }
    val matchingHistory = remember(callLogs, item.number) {
      callLogs.filter { PhoneNumberUtils.numbersMatch(it.number, item.number) || it.number == item.number }.take(6)
    }
    val spamEvidence = remember(spamReports, item.number) {
      spamReports.firstOrNull { PhoneNumberUtils.numbersMatch(it.normalizedNumber, item.number) }
    }
    AlertDialog(
      onDismissRequest = { detailTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(item.cachedName?.takeIf { it.isNotBlank() } ?: item.number)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!item.cachedName.isNullOrBlank()) {
            Text(item.number, style = MaterialTheme.typography.bodyLarge, fontFamily = settings.numberFont.toFontFamily())
          }
          Text(formattedTime, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            "Caller ID Source: ${item.callerIdSource.label}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          item.simDisplayLabel?.let { sim ->
            Text("SIM: $sim", style = MaterialTheme.typography.labelMedium, color = sonic.callGreen)
          }
          if (item.durationSeconds > 0) {
            Text("Duration: ${PhoneNumberUtils.formatDuration(item.durationSeconds)}", style = MaterialTheme.typography.bodyMedium)
          }
          if (spamEvidence != null || item.spamStatus == SpamStatus.SUSPICIOUS || item.spamStatus == SpamStatus.REPORTED_SPAM) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = sonic.warningAmber.copy(alpha = 0.14f),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.warningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = spamEvidence?.let { "${it.status.label} (${it.category} • ${it.reportCount} report(s))" }
                    ?: item.spamStatus.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = sonic.warningAmber
                )
                if (!spamEvidence?.notes.isNullOrBlank()) {
                  Text(
                    text = "Notes: ${spamEvidence?.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                }
                TextButton(
                  onClick = {
                    onUnmarkSpam(item.number)
                    detailTarget = null
                  },
                  modifier = Modifier.testTag("unmark_spam_detail_btn")
                ) {
                  Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = sonic.callGreen, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Mark as Safe (False Positive)", color = sonic.callGreen)
                }
              }
            }
          }
          if (matchingHistory.size > 1) {
            Text(
              "History with this number (${matchingHistory.size}):",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            matchingHistory.forEach { past ->
              val pastTime = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(past.dateMillis))
              Text(
                text = "• $pastTime (${PhoneNumberUtils.formatDuration(past.durationSeconds)})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      },
      confirmButton = {
        if (SystemTelephonyHelper.isCallableNumber(item.number)) {
          Button(
            onClick = {
              val targetNum = item.number
              detailTarget = null
              onPlaceCall(targetNum, null, false) {
                simChooserNumber = targetNum
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
          ) {
            Text("Call Back", color = Color.Black)
          }
        }
      },
      dismissButton = {
        Row {
          if (SystemTelephonyHelper.isCallableNumber(item.number)) {
            TextButton(onClick = {
              SystemTelephonyHelper.openSmsApp(context, item.number)
              detailTarget = null
            }) {
              Text("Message")
            }
          }
          TextButton(onClick = { detailTarget = null }) {
            Text("Close")
          }
        }
      }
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

@Composable
private fun CallLogRowCard(
  item: CallLogItem,
  spamReport: SpamReportEntity?,
  isExpanded: Boolean,
  settings: SonicSettings,
  onToggleExpand: () -> Unit,
  onOpenDetails: () -> Unit,
  onCall: () -> Unit,
  onMessage: () -> Unit,
  onAddContact: () -> Unit,
  onRemind: () -> Unit,
  onBlock: () -> Unit,
  onReportSpam: () -> Unit,
  onUnmarkSpam: () -> Unit,
  onDelete: () -> Unit
) {
  val sonic = LocalSonicColors.current
  val formattedDate = remember(item.dateMillis) {
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(item.dateMillis))
  }
  val (dirIcon, dirTint) = when (item.callType) {
    CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade to sonic.callGreen
    CallLog.Calls.MISSED_TYPE -> Icons.AutoMirrored.Filled.CallMissed to sonic.declineRed
    CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> Icons.Default.Block to sonic.declineRed
    else -> Icons.AutoMirrored.Filled.CallReceived to MaterialTheme.colorScheme.onSurfaceVariant
  }
  val isFlaggedSpam = spamReport != null ||
    item.spamStatus == SpamStatus.SUSPICIOUS ||
    item.spamStatus == SpamStatus.REPORTED_SPAM

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, sonic.dividerSubtle.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
      .clickable(onClick = onToggleExpand)
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        ContactAvatar(
          name = item.cachedName ?: item.number,
          photoUri = item.photoUri,
          size = 44.dp,
          customPhoto = item.customPhoto,
          showPhoto = settings.showContactPhotosInRecents
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = item.cachedName?.takeIf { it.isNotBlank() } ?: item.number,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            fontFamily = if (item.cachedName.isNullOrBlank()) settings.numberFont.toFontFamily() else settings.contactFont.toFontFamily(),
            color = if (item.callType == CallLog.Calls.MISSED_TYPE) sonic.declineRed else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (!item.cachedName.isNullOrBlank()) {
            Text(
              text = item.number,
              style = MaterialTheme.typography.bodyMedium,
              fontFamily = settings.numberFont.toFontFamily(),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(dirIcon, contentDescription = null, tint = dirTint, modifier = Modifier.size(14.dp))
            Text(
              text = "$formattedDate • ${PhoneNumberUtils.formatDuration(item.durationSeconds)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            item.simDisplayLabel?.let { sim ->
              Text(
                text = sim,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
              )
            }
          }
          if (item.spamStatus != SpamStatus.CLEAN && item.spamStatus != SpamStatus.UNKNOWN) {
            Spacer(Modifier.height(2.dp))
            CallerIdBadge(source = item.callerIdSource, spamStatus = item.spamStatus)
          }
        }
        IconButton(onClick = onCall) {
          Icon(Icons.Default.Call, contentDescription = "Call back", tint = sonic.callGreen)
        }
      }

      AnimatedVisibility(visible = isExpanded && !settings.lowRamMode || isExpanded && settings.lowRamMode) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          IconButton(onClick = onOpenDetails) {
            Icon(Icons.Default.History, contentDescription = "Call details")
          }
          IconButton(onClick = onMessage) {
            Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Message")
          }
          if (item.cachedName.isNullOrBlank()) {
            IconButton(onClick = onAddContact) {
              Icon(Icons.Default.PersonAdd, contentDescription = "Add Contact")
            }
          }
          IconButton(onClick = onRemind) {
            Icon(Icons.Default.Alarm, contentDescription = "Call Reminder")
          }
          if (isFlaggedSpam) {
            IconButton(onClick = onUnmarkSpam) {
              Icon(Icons.Default.VerifiedUser, contentDescription = "Mark Safe", tint = sonic.callGreen)
            }
          } else {
            IconButton(onClick = onReportSpam) {
              Icon(Icons.Default.Report, contentDescription = "Report Spam", tint = sonic.warningAmber)
            }
          }
          IconButton(onClick = onBlock) {
            Icon(Icons.Default.Block, contentDescription = "Block Number", tint = sonic.declineRed)
          }
          IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete record")
          }
        }
      }
    }
  }
}
