package com.example.sonicdialer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.local.CallRecordingEntity
import com.example.sonicdialer.telecom.PlaybackMath
import com.example.sonicdialer.ui.viewmodel.PlaybackState
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallRecordingPlayerCard(
  recording: CallRecordingEntity,
  playbackState: PlaybackState,
  onTogglePlayPause: () -> Unit,
  onStop: () -> Unit,
  onForward10s: () -> Unit,
  onBackward10s: () -> Unit,
  onSeekTo: (Int) -> Unit,
  onSelectSpeed: (Float) -> Unit,
  onDismissError: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  val isCurrent = playbackState.playingId == recording.id
  val totalMs = if (isCurrent && playbackState.durationMs > 0) {
    playbackState.durationMs
  } else {
    recording.durationMs.toInt().coerceAtLeast(0)
  }
  val livePositionMs = if (isCurrent) playbackState.positionMs.coerceIn(0, totalMs.coerceAtLeast(1)) else 0

  var isDragging by remember(recording.id) { mutableStateOf(false) }
  var dragPosMs by remember(recording.id) { mutableFloatStateOf(0f) }

  val displayedPosMs = if (isDragging) dragPosMs.toInt() else livePositionMs
  val remainingMs = PlaybackMath.remainingMillis(displayedPosMs, totalMs)
  val dateLabel = remember(recording.createdAt) {
    SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(recording.createdAt))
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color(0xFF0A0C0E),
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, sonic.callGreen.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
      .testTag("call_recording_player_card")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(sonic.callGreen.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = "Audio player",
            tint = sonic.callGreen,
            modifier = Modifier.size(22.dp)
          )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = recording.contactName?.takeIf { it.isNotBlank() } ?: recording.phoneNumber,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "$dateLabel • ${PhoneNumberUtils.formatPlaybackTime(totalMs.toLong())} • ${PhoneNumberUtils.formatFileSize(recording.fileSizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AA0A6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "${recording.fileName} (${recording.audioSourceInfo})",
            style = MaterialTheme.typography.labelSmall,
            color = sonic.callGreen.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = onStop,
          modifier = Modifier
            .size(48.dp)
            .testTag("player_stop_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Stop,
            contentDescription = "Stop playback",
            tint = Color.White
          )
        }
      }

      playbackState.errorMessage?.takeIf { isCurrent }?.let { err ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = sonic.declineRed.copy(alpha = 0.16f),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.declineRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = sonic.declineRed, modifier = Modifier.size(18.dp))
            Text(
              text = err,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismissError, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = Color.White, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      // Interactive seek timeline
      Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
          value = displayedPosMs.toFloat(),
          onValueChange = { next ->
            isDragging = true
            dragPosMs = next
          },
          onValueChangeFinished = {
            val target = dragPosMs.toInt()
            isDragging = false
            onSeekTo(target)
          },
          valueRange = 0f..totalMs.coerceAtLeast(1).toFloat(),
          enabled = totalMs > 0,
          colors = SliderDefaults.colors(
            thumbColor = sonic.callGreen,
            activeTrackColor = sonic.callGreen,
            inactiveTrackColor = Color(0xFF272B32)
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("player_seek_slider")
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = PhoneNumberUtils.formatPlaybackTime(displayedPosMs.toLong()),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.testTag("player_current_time")
          )
          Text(
            text = "Total ${PhoneNumberUtils.formatPlaybackTime(totalMs.toLong())}",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AA0A6),
            modifier = Modifier.testTag("player_total_time")
          )
          Text(
            text = "-${PhoneNumberUtils.formatPlaybackTime(remainingMs.toLong())}",
            style = MaterialTheme.typography.labelSmall,
            color = sonic.callGreen,
            modifier = Modifier.testTag("player_remaining_time")
          )
        }
      }

      // Transport Controls: Backward 10s, Play/Pause, Forward 10s
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onBackward10s,
          enabled = totalMs > 0,
          modifier = Modifier
            .size(48.dp)
            .testTag("player_back_10s_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Replay10,
            contentDescription = "Backward 10 seconds",
            tint = Color.White,
            modifier = Modifier.size(30.dp)
          )
        }

        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(sonic.callGreen)
            .clickable(onClick = onTogglePlayPause)
            .testTag("player_play_pause_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isCurrent && playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isCurrent && playbackState.isPlaying) "Pause" else "Play or Resume",
            tint = Color.Black,
            modifier = Modifier.size(32.dp)
          )
        }

        IconButton(
          onClick = onForward10s,
          enabled = totalMs > 0,
          modifier = Modifier
            .size(48.dp)
            .testTag("player_forward_10s_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Forward10,
            contentDescription = "Forward 10 seconds",
            tint = Color.White,
            modifier = Modifier.size(30.dp)
          )
        }
      }

      // Speed Selector
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
      ) {
        PlaybackMath.SUPPORTED_SPEEDS.forEach { speed ->
          val selected = playbackState.playbackSpeed == speed
          FilterChip(
            selected = selected,
            enabled = playbackState.isSpeedSupported || speed == 1.0f,
            onClick = { onSelectSpeed(speed) },
            label = { Text(PlaybackMath.formatSpeedLabel(speed)) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = sonic.callGreen.copy(alpha = 0.2f),
              selectedLabelColor = sonic.callGreen
            ),
            modifier = Modifier.testTag("player_speed_${speed}")
          )
        }
      }
    }
  }
}
