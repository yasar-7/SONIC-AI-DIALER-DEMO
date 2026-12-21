package com.example.sonicdialer.ui.screens.studios

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.theme.AnimationCurveType
import com.example.sonicdialer.theme.AnimationEventTarget
import com.example.sonicdialer.theme.KeyframePoint
import com.example.sonicdialer.theme.SonicStudioSerializer
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.TimelineAnimationConfig
import com.example.sonicdialer.theme.VisualElementId
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.TimelineKeyframeMath
import com.example.ui.theme.LocalSonicColors
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimationStudioTimelineScreen(
  activeTheme: SonicThemeConfig,
  onUpdateTheme: (SonicThemeConfig) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  val clipboard = LocalClipboardManager.current
  var selectedEvent by remember { mutableStateOf(AnimationEventTarget.INCOMING_CALL) }
  val timelineCfg = remember(activeTheme, selectedEvent) {
    activeTheme.resolveTimelineAnimation(selectedEvent)
  }

  var scrubProgress by remember(selectedEvent) { mutableFloatStateOf(0.5f) }
  var isPlaying by remember { mutableStateOf(true) }
  var loopPlayback by remember { mutableStateOf(true) }
  var selectedKeyframeIndex by remember(selectedEvent) { mutableIntStateOf(0) }
  var showJsonDialog by remember { mutableStateOf(false) }
  var jsonDraft by remember { mutableStateOf("") }
  var jsonError by remember { mutableStateOf<String?>(null) }

  val undoStack = remember { mutableStateListOf<TimelineAnimationConfig>() }
  val redoStack = remember { mutableStateListOf<TimelineAnimationConfig>() }

  LaunchedEffect(isPlaying, selectedEvent, timelineCfg.durationMs, timelineCfg.speedMultiplier, loopPlayback) {
    if (!isPlaying) return@LaunchedEffect
    val stepMs = 16L
    var elapsed = (scrubProgress * timelineCfg.effectiveDurationMs()).toLong()
    while (isPlaying) {
      val total = timelineCfg.effectiveDurationMs().coerceAtLeast(80)
      elapsed += stepMs
      if (elapsed >= total) {
        if (loopPlayback) {
          elapsed = 0L
        } else {
          scrubProgress = 1f
          isPlaying = false
          break
        }
      }
      scrubProgress = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
      delay(stepMs)
    }
  }

  fun commitTimeline(next: TimelineAnimationConfig, pushUndo: Boolean = true) {
    if (pushUndo) {
      undoStack.add(timelineCfg)
      if (undoStack.size > 20) undoStack.removeAt(0)
      redoStack.clear()
    }
    val clean = TimelineAnimationConfig.sanitize(next)
    val nextMap = activeTheme.timelineAnimations.toMutableMap().apply { put(selectedEvent, clean) }
    onUpdateTheme(activeTheme.copy(isBuiltIn = false, timelineAnimations = nextMap))
  }

  val pose = TimelineKeyframeMath.evaluateAt(timelineCfg, scrubProgress)
  val keyframes = timelineCfg.keyframes
  val safeKfIdx = selectedKeyframeIndex.coerceIn(0, (keyframes.size - 1).coerceAtLeast(0))
  val activeKf = keyframes.getOrElse(safeKfIdx) { KeyframePoint(0f) }

  fun updateActiveKeyframe(transform: (KeyframePoint) -> KeyframePoint) {
    val updated = keyframes.mapIndexed { idx, kf ->
      if (idx == safeKfIdx) KeyframePoint.sanitize(transform(kf)) else kf
    }
    commitTimeline(timelineCfg.copy(keyframes = updated))
  }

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("anim_timeline_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("Keyframe Animation Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Multi-keyframe curves, speed & timeline scrubber",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        Row {
          IconButton(
            onClick = {
              val prev = undoStack.removeLastOrNull() ?: return@IconButton
              redoStack.add(timelineCfg)
              commitTimeline(prev, pushUndo = false)
            },
            enabled = undoStack.isNotEmpty()
          ) { Icon(Icons.Default.Undo, contentDescription = "Undo") }
          IconButton(
            onClick = {
              val next = redoStack.removeLastOrNull() ?: return@IconButton
              undoStack.add(timelineCfg)
              commitTimeline(next, pushUndo = false)
            },
            enabled = redoStack.isNotEmpty()
          ) { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo") }
          IconButton(
            onClick = {
              commitTimeline(
                TimelineAnimationConfig(
                  id = "default_${selectedEvent.name.lowercase()}",
                  name = selectedEvent.label,
                  targetEvent = selectedEvent
                )
              )
            }
          ) { Icon(Icons.Default.RestartAlt, contentDescription = "Reset Event") }
        }
      }
    }

    // Event Selector
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(AnimationEventTarget.entries) { evt ->
          FilterChip(
            selected = selectedEvent == evt,
            onClick = {
              selectedEvent = evt
              selectedKeyframeIndex = 0
            },
            label = { Text(evt.label, maxLines = 1) }
          )
        }
      }
    }

    // Live Scrubbable Keyframe Stage
    item {
      LiquidGlassSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(180.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(Color(sonic.palette.backgroundArgb))
              .border(1.dp, Color(sonic.palette.accentArgb).copy(alpha = 0.4f), RoundedCornerShape(18.dp))
              .testTag("anim_timeline_preview_stage"),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .size(width = 190.dp, height = 74.dp)
                .graphicsLayer {
                  translationX = pose.offsetXDp.dp.toPx() * 0.6f
                  translationY = pose.offsetYDp.dp.toPx() * 0.6f
                  scaleX = pose.scaleX
                  scaleY = pose.scaleY
                  rotationZ = pose.rotationDeg
                  alpha = pose.alpha
                }
                .clip(RoundedCornerShape(pose.cornerRadiusDp.dp))
                .background(Color(sonic.palette.cardArgb))
                .border(1.5.dp, Color(sonic.palette.accentArgb), RoundedCornerShape(pose.cornerRadiusDp.dp)),
              contentAlignment = Alignment.Center
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(selectedEvent.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                  "t=${(scrubProgress * 100).roundToInt()}% • ${timelineCfg.curve.label}",
                  color = Color(sonic.palette.accentArgb),
                  fontSize = 11.sp
                )
              }
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
              onClick = { isPlaying = !isPlaying },
              modifier = Modifier.testTag("anim_timeline_play_btn")
            ) {
              Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = if (isPlaying) "Pause" else "Play")
            }
            IconButton(onClick = {
              scrubProgress = 0f
              isPlaying = true
            }) {
              Icon(Icons.Default.Replay, contentDescription = "Replay")
            }
            Slider(
              value = scrubProgress,
              onValueChange = {
                isPlaying = false
                scrubProgress = it
              },
              modifier = Modifier.weight(1f)
            )
            Text("${(scrubProgress * timelineCfg.effectiveDurationMs()).roundToInt()}ms", style = MaterialTheme.typography.labelSmall)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Loop Preview", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = loopPlayback, onCheckedChange = { loopPlayback = it })
          }
        }
      }
    }

    // Keyframe Track + Add/Remove + Active Keyframe Parameters
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Keyframes (${keyframes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = {
                  val newPoint = KeyframePoint(
                    fraction = scrubProgress,
                    offsetXDp = pose.offsetXDp,
                    offsetYDp = pose.offsetYDp,
                    scaleX = pose.scaleX,
                    scaleY = pose.scaleY,
                    rotationDeg = pose.rotationDeg,
                    alpha = pose.alpha,
                    cornerRadiusDp = pose.cornerRadiusDp
                  )
                  val sorted = (keyframes + newPoint).sortedBy { it.fraction }
                  selectedKeyframeIndex = sorted.indexOf(newPoint).coerceAtLeast(0)
                  commitTimeline(timelineCfg.copy(keyframes = sorted))
                }
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add @ ${(scrubProgress * 100).roundToInt()}%")
              }
              if (keyframes.size > 2) {
                IconButton(onClick = {
                  val remaining = keyframes.filterIndexed { i, _ -> i != safeKfIdx }
                  selectedKeyframeIndex = (safeKfIdx - 1).coerceAtLeast(0)
                  commitTimeline(timelineCfg.copy(keyframes = remaining))
                }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete Keyframe", tint = sonic.declineRed)
                }
              }
            }
          }

          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            keyframes.forEachIndexed { idx, kf ->
              FilterChip(
                selected = safeKfIdx == idx,
                onClick = {
                  selectedKeyframeIndex = idx
                  isPlaying = false
                  scrubProgress = kf.fraction
                },
                label = { Text("KF${idx + 1} (${(kf.fraction * 100).roundToInt()}%)") }
              )
            }
          }

          Text("Time Fraction (${(activeKf.fraction * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(value = activeKf.fraction, onValueChange = { v -> updateActiveKeyframe { it.copy(fraction = v) } }, valueRange = 0f..1f)

          Text("Offset X (${activeKf.offsetXDp.roundToInt()} dp) • Offset Y (${activeKf.offsetYDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = activeKf.offsetXDp, onValueChange = { v -> updateActiveKeyframe { it.copy(offsetXDp = v) } }, valueRange = -180f..180f)
          Slider(value = activeKf.offsetYDp, onValueChange = { v -> updateActiveKeyframe { it.copy(offsetYDp = v) } }, valueRange = -220f..220f)

          Text("Scale X (${String.format("%.2fx", activeKf.scaleX)}) • Scale Y (${String.format("%.2fx", activeKf.scaleY)})", style = MaterialTheme.typography.labelMedium)
          Slider(value = activeKf.scaleX, onValueChange = { v -> updateActiveKeyframe { it.copy(scaleX = v) } }, valueRange = 0.35f..1.8f)
          Slider(value = activeKf.scaleY, onValueChange = { v -> updateActiveKeyframe { it.copy(scaleY = v) } }, valueRange = 0.35f..1.8f)

          Text("Rotation (${activeKf.rotationDeg.roundToInt()}°) • Alpha (${(activeKf.alpha * 100).roundToInt()}%) • Corner (${activeKf.cornerRadiusDp}dp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = activeKf.rotationDeg, onValueChange = { v -> updateActiveKeyframe { it.copy(rotationDeg = v) } }, valueRange = -180f..180f)
          Slider(value = activeKf.alpha, onValueChange = { v -> updateActiveKeyframe { it.copy(alpha = v) } }, valueRange = 0f..1f)
          Slider(value = activeKf.cornerRadiusDp.toFloat(), onValueChange = { v -> updateActiveKeyframe { it.copy(cornerRadiusDp = v.roundToInt()) } }, valueRange = 0f..64f)
        }
      }
    }

    // Curve, Duration, Speed, Target Component & JSON Share
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Easing Curve & Timing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationCurveType.entries.forEach { c ->
              FilterChip(
                selected = timelineCfg.curve == c,
                onClick = { commitTimeline(timelineCfg.copy(curve = c)) },
                label = { Text(c.label) }
              )
            }
          }

          Text("Duration (${timelineCfg.durationMs} ms) • Speed (${String.format("%.2fx", timelineCfg.speedMultiplier)})", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = timelineCfg.durationMs.toFloat(),
            onValueChange = { v -> commitTimeline(timelineCfg.copy(durationMs = v.roundToInt())) },
            valueRange = 100f..1800f
          )
          Slider(
            value = timelineCfg.speedMultiplier,
            onValueChange = { v -> commitTimeline(timelineCfg.copy(speedMultiplier = v)) },
            valueRange = 0.25f..3.0f
          )
          Text("Delay (${timelineCfg.delayMs} ms)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = timelineCfg.delayMs.toFloat(),
            onValueChange = { v -> commitTimeline(timelineCfg.copy(delayMs = v.roundToInt())) },
            valueRange = 0f..1000f
          )

          Text("Linked Visual Component (Optional)", style = MaterialTheme.typography.labelMedium)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(
                selected = timelineCfg.targetComponent == null,
                onClick = { commitTimeline(timelineCfg.copy(targetComponent = null)) },
                label = { Text("Whole Screen") }
              )
            }
            items(VisualElementId.entries) { ve ->
              FilterChip(
                selected = timelineCfg.targetComponent == ve,
                onClick = { commitTimeline(timelineCfg.copy(targetComponent = ve)) },
                label = { Text(ve.label) }
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                jsonDraft = SonicStudioSerializer.timelineToJson(timelineCfg).toString(2)
                jsonError = null
                showJsonDialog = true
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Import / Export JSON")
            }
            Button(
              onClick = {
                val json = SonicStudioSerializer.timelineToJson(timelineCfg).toString(2)
                clipboard.setText(AnnotatedString(json))
              },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Copy Preset", color = Color.Black)
            }
          }
        }
      }
    }
  }

  if (showJsonDialog) {
    AlertDialog(
      onDismissRequest = { showJsonDialog = false },
      title = { Text("Timeline Animation JSON") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = jsonDraft,
            onValueChange = { jsonDraft = it; jsonError = null },
            maxLines = 8,
            label = { Text("JSON Payload") },
            modifier = Modifier.fillMaxWidth()
          )
          jsonError?.let { err -> Text(err, color = sonic.declineRed, style = MaterialTheme.typography.labelSmall) }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            runCatching {
              val obj = JSONObject(jsonDraft)
              SonicStudioSerializer.timelineFromJson(obj) ?: error("Invalid targetEvent or structure.")
            }.onSuccess { imported ->
              selectedEvent = imported.targetEvent
              commitTimeline(imported)
              showJsonDialog = false
            }.onFailure { err ->
              jsonError = err.message ?: "Invalid JSON"
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
        ) { Text("Apply JSON", color = Color.Black) }
      },
      dismissButton = {
        TextButton(onClick = { showJsonDialog = false }) { Text("Close") }
      }
    )
  }
}
