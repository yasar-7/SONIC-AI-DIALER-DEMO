package com.example.sonicdialer.ui.screens

import android.net.Uri
import android.telecom.Call
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.CallerIdentity
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.telecom.CallEntryUi
import com.example.sonicdialer.telecom.CallSessionState
import com.example.sonicdialer.telecom.RecordingState
import com.example.sonicdialer.sonicdialer.ui.call.FullScreenCallLayout
import com.example.sonicdialer.theme.AnimationEventTarget
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.theme.VisualElementConfig
import com.example.sonicdialer.theme.VisualElementId
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.PositionGridMath
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.sonicdialer.ui.components.rememberTimelineAnimationState
import com.example.ui.theme.LocalSonicColors
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private enum class EditorCanvasMode(val label: String, val elements: List<VisualElementId>) {
  INCOMING(
    "Incoming",
    listOf(
      VisualElementId.BACKGROUND_WALLPAPER,
      VisualElementId.INCOMING_LABEL,
      VisualElementId.CALLER_PHOTO,
      VisualElementId.CALLER_NAME,
      VisualElementId.CALLER_NUMBER,
      VisualElementId.CALL_STATUS,
      VisualElementId.DECLINE_BUTTON,
      VisualElementId.ACCEPT_BUTTON
    )
  ),
  OUTGOING(
    "Outgoing",
    listOf(
      VisualElementId.BACKGROUND_WALLPAPER,
      VisualElementId.CALLER_PHOTO,
      VisualElementId.CALLER_NAME,
      VisualElementId.CALLER_NUMBER,
      VisualElementId.CALL_STATUS,
      VisualElementId.DECLINE_BUTTON
    )
  ),
  ACTIVE(
    "Active",
    listOf(
      VisualElementId.BACKGROUND_WALLPAPER,
      VisualElementId.CALLER_PHOTO,
      VisualElementId.CALLER_NAME,
      VisualElementId.CALL_STATUS,
      VisualElementId.DECLINE_BUTTON
    )
  ),
  DIAL_PAD(
    "Dial Pad",
    listOf(
      VisualElementId.BACKGROUND_WALLPAPER,
      VisualElementId.DIAL_PAD_GRID,
      VisualElementId.CALL_BUTTON,
      VisualElementId.DELETE_BUTTON
    )
  ),
  ISLAND(
    "Island / Banner",
    listOf(
      VisualElementId.BACKGROUND_WALLPAPER,
      VisualElementId.DYNAMIC_ISLAND,
      VisualElementId.NOTIFICATION_BANNER,
      VisualElementId.ACCEPT_BUTTON,
      VisualElementId.DECLINE_BUTTON
    )
  )
}

private data class SampleContactSimulation(
  val name: String,
  val number: String,
  val status: String,
  val badge: String
)

private val SAMPLE_SIMULATIONS = listOf(
  SampleContactSimulation("Priya Raman", "+91 98401 44210", "Incoming • SIM 1", "VIP Contact"),
  SampleContactSimulation("Suspicious Caller", "+91 140 908 1122", "Suspected Spam", "SONIC Shield"),
  SampleContactSimulation("Arjun Karthik", "+91 94431 77890", "01:42 • HD Voice", "Work")
)

private val SWATCHES = listOf(
  0xFF0A101AL, 0xFF162234L, 0xFF000000L, 0xFF00C853L,
  0xFFFF453AL, 0xFF64D2FFL, 0xFFB388FFL, 0xFFFFFFFFL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualPositionEditorScreen(
  activeTheme: SonicThemeConfig,
  initialScreen: ThemeTargetScreen,
  canUndo: Boolean,
  canRedo: Boolean,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onUpdateButton: (ThemeTargetScreen, String, (ButtonStyleConfig) -> ButtonStyleConfig) -> Unit,
  onResetScreen: (ThemeTargetScreen) -> Unit,
  onApplyScreenGlobally: (ThemeTargetScreen) -> Unit,
  onBack: () -> Unit,
  onUpdateTheme: (SonicThemeConfig) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val initialSnapshot = remember { activeTheme }
  var hasUnsavedEdits by remember { mutableStateOf(false) }

  val handleCancelAndRevert = {
    if (hasUnsavedEdits) {
      onUpdateTheme(initialSnapshot)
    }
    onBack()
  }
  BackHandler(onBack = handleCancelAndRevert)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sonic = LocalSonicColors.current
  val density = LocalDensity.current
  val config = LocalConfiguration.current

  var canvasMode by remember(initialScreen) {
    mutableStateOf(
      when (initialScreen) {
        ThemeTargetScreen.DIAL_PAD -> EditorCanvasMode.DIAL_PAD
        ThemeTargetScreen.DYNAMIC_ISLAND -> EditorCanvasMode.ISLAND
        ThemeTargetScreen.OUTGOING_CALL -> EditorCanvasMode.OUTGOING
        ThemeTargetScreen.ACTIVE_CALL -> EditorCanvasMode.ACTIVE
        else -> EditorCanvasMode.INCOMING
      }
    )
  }
  var selectedElementId by remember(canvasMode) {
    mutableStateOf(canvasMode.elements.firstOrNull { it != VisualElementId.BACKGROUND_WALLPAPER } ?: VisualElementId.CALLER_PHOTO)
  }
  var snapToGrid by remember { mutableStateOf(true) }
  var showBeforeAfter by remember { mutableStateOf(false) }
  var playAnimation by remember { mutableStateOf(false) }
  var animTrigger by remember { mutableIntStateOf(0) }
  var sampleIdx by remember { mutableIntStateOf(0) }
  var showDemoCall by remember { mutableStateOf(false) }
  var expandedCanvas by remember { mutableStateOf(true) }
  var samplePhotoPath by remember { mutableStateOf("") }
  var showCenterXGuide by remember { mutableStateOf(false) }
  var showCenterYGuide by remember { mutableStateOf(false) }

  val samplePhotoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        ThemeAssetStorage.importPickedImage(context, uri, prefix = "preview_avatar").onSuccess {
          samplePhotoPath = it
        }
      }
    }
  }

  val displayedTheme = if (showBeforeAfter) initialSnapshot else activeTheme
  val targetScreen = when (canvasMode) {
    EditorCanvasMode.INCOMING -> ThemeTargetScreen.INCOMING_CALL
    EditorCanvasMode.OUTGOING -> ThemeTargetScreen.OUTGOING_CALL
    EditorCanvasMode.ACTIVE -> ThemeTargetScreen.ACTIVE_CALL
    EditorCanvasMode.DIAL_PAD -> ThemeTargetScreen.DIAL_PAD
    EditorCanvasMode.ISLAND -> ThemeTargetScreen.DYNAMIC_ISLAND
  }
  val resolvedScreen = remember(displayedTheme, targetScreen) {
    displayedTheme.resolveForScreen(targetScreen)
  }
  val selectedEl = remember(displayedTheme, selectedElementId) {
    displayedTheme.resolveVisualElement(selectedElementId)
  }

  fun updateVisualElement(id: VisualElementId, transform: (VisualElementConfig) -> VisualElementConfig) {
    if (showBeforeAfter) return
    val current = activeTheme.resolveVisualElement(id)
    val updated = VisualElementConfig.sanitize(transform(current))
    val nextMap = activeTheme.visualElements.toMutableMap().apply { put(id, updated) }
    hasUnsavedEdits = true
    onUpdateTheme(activeTheme.copy(isBuiltIn = false, visualElements = nextMap))
    // Keep paired ButtonStyleConfig offsets/dimensions in sync where applicable
    val pairedBtnId = when (id) {
      VisualElementId.ACCEPT_BUTTON -> "answer_btn"
      VisualElementId.DECLINE_BUTTON -> "decline_btn"
      VisualElementId.CALL_BUTTON -> "dial_call_btn"
      else -> null
    }
    if (pairedBtnId != null) {
      onUpdateButton(targetScreen, pairedBtnId) { b ->
        b.copy(
          offsetXDp = updated.xDp,
          offsetYDp = updated.yDp * 0.25f,
          cornerRadiusDp = updated.cornerRadiusDp.coerceIn(4, 42),
          alpha = updated.alpha,
          visible = updated.visible
        )
      }
    }
  }

  val animEvent = when (canvasMode) {
    EditorCanvasMode.INCOMING -> AnimationEventTarget.INCOMING_CALL
    EditorCanvasMode.OUTGOING -> AnimationEventTarget.OUTGOING_CALL
    EditorCanvasMode.ACTIVE -> AnimationEventTarget.CALL_SCREEN_OPEN
    EditorCanvasMode.ISLAND -> AnimationEventTarget.DYNAMIC_ISLAND_EXPAND
    EditorCanvasMode.DIAL_PAD -> AnimationEventTarget.CALL_SCREEN_OPEN
  }
  val animPose = rememberTimelineAnimationState(
    config = displayedTheme.resolveTimelineAnimation(animEvent),
    enabled = playAnimation,
    triggerKey = animTrigger to canvasMode
  )
  val sample = SAMPLE_SIMULATIONS[sampleIdx % SAMPLE_SIMULATIONS.size]

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 6.dp, bottom = 30.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          IconButton(onClick = handleCancelAndRevert, modifier = Modifier.testTag("visual_editor_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("CapCut Visual Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "${config.screenWidthDp}x${config.screenHeightDp}dp • ${config.densityDpi}dpi • 13 Layers",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        Row {
          IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("visual_editor_undo_btn")) {
            Icon(Icons.Default.Undo, contentDescription = "Undo")
          }
          IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("visual_editor_redo_btn")) {
            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
          }
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EditorCanvasMode.entries) { mode ->
          FilterChip(
            selected = canvasMode == mode,
            onClick = { canvasMode = mode },
            label = { Text(mode.label, maxLines = 1) }
          )
        }
      }
    }

    // Simulation toolbar: Sample contact, play/replay animation, before/after compare, snap grid
    item {
      LiquidGlassSurface(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = snapToGrid,
              onClick = { snapToGrid = !snapToGrid },
              leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("8dp Snap + Center") }
            )
            FilterChip(
              selected = expandedCanvas,
              onClick = { expandedCanvas = !expandedCanvas },
              leadingIcon = { Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(if (expandedCanvas) "Device Canvas" else "Compact Canvas") },
              modifier = Modifier.testTag("visual_editor_canvas_size_toggle")
            )
            FilterChip(
              selected = playAnimation,
              onClick = {
                playAnimation = !playAnimation
                animTrigger++
              },
              leadingIcon = {
                Icon(if (playAnimation) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              label = { Text(if (playAnimation) "Playing" else "Play Anim") }
            )
            FilterChip(
              selected = false,
              onClick = {
                playAnimation = true
                animTrigger++
              },
              leadingIcon = { Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("Replay") }
            )
            FilterChip(
              selected = showBeforeAfter,
              onClick = { showBeforeAfter = !showBeforeAfter },
              leadingIcon = { Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(if (showBeforeAfter) "Before" else "Live") }
            )
            FilterChip(
              selected = false,
              onClick = { sampleIdx = (sampleIdx + 1) % SAMPLE_SIMULATIONS.size },
              leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(sample.name.substringBefore(" ")) }
            )
            FilterChip(
              selected = samplePhotoPath.isNotBlank(),
              onClick = {
                samplePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              label = { Text("Test Photo") }
            )
            if (canvasMode == EditorCanvasMode.INCOMING) {
              FilterChip(
                selected = showDemoCall,
                onClick = { showDemoCall = true },
                leadingIcon = { Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Demo Call") },
                modifier = Modifier.testTag("visual_editor_demo_call_btn")
              )
            }
          }

          // Interactive Scaled Phone Viewport Canvas
          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .height((config.screenHeightDp * (if (expandedCanvas) 0.88f else 0.52f)).dp.coerceAtLeast(if (expandedCanvas) 600.dp else 360.dp))
              .clip(RoundedCornerShape(22.dp))
              .background(Color(resolvedScreen.backgroundColorArgb))
              .border(1.5.dp, Color(resolvedScreen.accentColorArgb).copy(alpha = 0.48f), RoundedCornerShape(22.dp))
              .testTag("visual_editor_canvas")
          ) {
            val canvasCenterX = maxWidth / 2f
            val canvasCenterY = maxHeight / 2f
            val scaleFactor = (maxHeight.value / 800f).coerceIn(0.58f, 0.88f)

            val bgEl = displayedTheme.resolveVisualElement(VisualElementId.BACKGROUND_WALLPAPER)
            if (bgEl.visible) {
              ThemeBackgroundImageLayer(
                transform = bgEl.bgImage ?: resolvedScreen.bgImage,
                lowRamMode = sonic.settings.lowRamMode,
                modifier = Modifier.graphicsLayer { alpha = bgEl.alpha }
              )
            }

            // Grid lines + active snap guide lines
            Canvas(modifier = Modifier.fillMaxSize()) {
              val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
              if (snapToGrid) {
                drawLine(
                  color = Color.White.copy(alpha = 0.08f),
                  start = Offset(size.width / 2f, 0f),
                  end = Offset(size.width / 2f, size.height),
                  pathEffect = dash
                )
                drawLine(
                  color = Color.White.copy(alpha = 0.08f),
                  start = Offset(0f, size.height / 2f),
                  end = Offset(size.width, size.height / 2f),
                  pathEffect = dash
                )
              }
              if (showCenterXGuide) {
                drawLine(
                  color = Color(0xFF00E5FF),
                  start = Offset(size.width / 2f, 0f),
                  end = Offset(size.width / 2f, size.height),
                  strokeWidth = 2.5f
                )
              }
              if (showCenterYGuide) {
                drawLine(
                  color = Color(0xFFFF4081),
                  start = Offset(0f, size.height / 2f),
                  end = Offset(size.width, size.height / 2f),
                  strokeWidth = 2.5f
                )
              }
            }

            val orderedLayers = canvasMode.elements
              .filter { it != VisualElementId.BACKGROUND_WALLPAPER }
              .map { displayedTheme.resolveVisualElement(it) }
              .sortedBy { it.zIndex }

            orderedLayers.forEach { el ->
              if (!el.visible && el.id != selectedElementId) return@forEach
              val isSelected = el.id == selectedElementId
              val boxW = (el.widthDp * scaleFactor).coerceAtLeast(38f).dp
              val boxH = (el.heightDp * scaleFactor).coerceAtLeast(28f).dp
              val shape = when (el.shape) {
                DialpadShapeStyle.CIRCLE -> CircleShape
                DialpadShapeStyle.OVAL -> RoundedCornerShape(percent = 45)
                DialpadShapeStyle.PILL -> RoundedCornerShape(50)
                DialpadShapeStyle.SQUIRCLE, DialpadShapeStyle.CUSTOM ->
                  RoundedCornerShape((el.cornerRadiusDp * scaleFactor).roundToInt().dp)
              }
              val bgColor = el.bgColorArgb?.let { Color(it) } ?: when (el.id) {
                VisualElementId.ACCEPT_BUTTON, VisualElementId.CALL_BUTTON -> Color(displayedTheme.callButtonColorArgb)
                VisualElementId.DECLINE_BUTTON -> Color(displayedTheme.declineButtonColorArgb)
                VisualElementId.DYNAMIC_ISLAND, VisualElementId.NOTIFICATION_BANNER -> Color(displayedTheme.dynamicIslandBgArgb)
                VisualElementId.DIAL_PAD_GRID -> Color(resolvedScreen.surfaceColorArgb)
                else -> Color.Transparent
              }

              Box(
                modifier = Modifier
                  .align(Alignment.Center)
                  .offset {
                    val ox = with(density) { (el.xDp * scaleFactor).dp.toPx() }
                    val oy = with(density) { (el.yDp * scaleFactor).dp.toPx() }
                    IntOffset(ox.roundToInt(), oy.roundToInt())
                  }
                  .zIndex(el.zIndex.toFloat())
                  .graphicsLayer {
                    rotationZ = el.rotationDeg + if (playAnimation) animPose.rotationDeg else 0f
                    scaleX = if (playAnimation) animPose.scaleX else 1f
                    scaleY = if (playAnimation) animPose.scaleY else 1f
                    alpha = (if (el.visible) el.alpha else 0.25f) * (if (playAnimation) animPose.alpha else 1f)
                  }
                  .size(width = boxW, height = boxH)
                  .shadow(el.shadowDp.dp, shape, clip = false)
                  .clip(shape)
                  .then(
                    if (el.gradientEnabled) {
                      Modifier.background(Brush.verticalGradient(listOf(Color(el.gradientStartArgb), Color(el.gradientEndArgb))))
                    } else {
                      Modifier.background(bgColor)
                    }
                  )
                  .border(
                    width = if (isSelected) 2.dp else el.borderWidthDp.dp,
                    color = if (isSelected) Color(0xFF00E5FF) else Color(el.borderColorArgb),
                    shape = shape
                  )
                  .pointerInput(el.id, snapToGrid, el.locked, showBeforeAfter) {
                    var dragX = el.xDp
                    var dragY = el.yDp
                    detectDragGestures(
                      onDragStart = {
                        selectedElementId = el.id
                        dragX = el.xDp
                        dragY = el.yDp
                      },
                      onDragEnd = {
                        showCenterXGuide = false
                        showCenterYGuide = false
                      },
                      onDrag = { change, dragAmount ->
                        change.consume()
                        if (el.locked || showBeforeAfter) return@detectDragGestures
                        val dx = with(density) { dragAmount.x.toDp().value } / scaleFactor
                        val dy = with(density) { dragAmount.y.toDp().value } / scaleFactor
                        dragX = (dragX + dx).coerceIn(-220f, 220f)
                        dragY = (dragY + dy).coerceIn(-320f, 320f)
                        val sx = PositionGridMath.snapWithCenterGuide(dragX, snapToGrid)
                        val sy = PositionGridMath.snapWithCenterGuide(dragY, snapToGrid)
                        showCenterXGuide = sx.snappedToCenter
                        showCenterYGuide = sy.snappedToCenter
                        updateVisualElement(el.id) { cur ->
                          cur.copy(xDp = sx.snappedDp, yDp = sy.snappedDp)
                        }
                      }
                    )
                  }
                  .pointerInput(el.id, el.locked, showBeforeAfter) {
                    detectTransformGestures { _, _, zoom, rotation ->
                      if (el.locked || showBeforeAfter) return@detectTransformGestures
                      if (zoom != 1f || rotation != 0f) {
                        selectedElementId = el.id
                        updateVisualElement(el.id) { cur ->
                          cur.copy(
                            widthDp = (cur.widthDp * zoom).coerceIn(36f, 440f),
                            heightDp = (cur.heightDp * zoom).coerceIn(24f, 720f),
                            rotationDeg = (cur.rotationDeg + rotation).coerceIn(-180f, 180f)
                          )
                        }
                      }
                    }
                  }
                  .testTag("draggable_btn_${el.id.name.lowercase()}"),
                contentAlignment = Alignment.Center
              ) {
                VisualLayerPreviewContent(
                  el = el,
                  sample = sample,
                  samplePhotoPath = samplePhotoPath,
                  accent = Color(resolvedScreen.accentColorArgb),
                  textPrimary = Color(resolvedScreen.textPrimaryArgb)
                )

                // Corner resize handle on active selected unlocked layer
                if (isSelected && !el.locked && !showBeforeAfter) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.BottomEnd)
                      .size(20.dp)
                      .clip(CircleShape)
                      .background(Color(0xFF00E5FF))
                      .pointerInput(el.id) {
                        detectDragGestures { change, dragAmount ->
                          change.consume()
                          val dw = with(density) { dragAmount.x.toDp().value } / scaleFactor
                          val dh = with(density) { dragAmount.y.toDp().value } / scaleFactor
                          updateVisualElement(el.id) { cur ->
                            cur.copy(
                              widthDp = (cur.widthDp + dw).coerceIn(36f, 440f),
                              heightDp = (cur.heightDp + dh).coerceIn(24f, 720f)
                            )
                          }
                        }
                      },
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(Icons.Default.OpenWith, contentDescription = "Resize", tint = Color.Black, modifier = Modifier.size(12.dp))
                  }
                }
              }
            }

            if (showBeforeAfter) {
              Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(10.dp)
              ) {
                Text(
                  "BEFORE SNAPSHOT (READ-ONLY)",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFFFD54F),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }
          }
        }
      }
    }

    // All 13 Elements Selector + Layer Controls
    item {
      LiquidGlassSurface(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("All 13 Editable Layers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            VisualElementId.entries.forEach { id ->
              val cfg = activeTheme.resolveVisualElement(id)
              FilterChip(
                selected = selectedElementId == id,
                onClick = { selectedElementId = id },
                label = {
                  Text(
                    text = if (cfg.locked) "${id.label} 🔒" else id.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                updateVisualElement(selectedElementId) { it.copy(zIndex = it.zIndex + 1) }
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Forward")
            }
            OutlinedButton(
              onClick = {
                updateVisualElement(selectedElementId) { it.copy(zIndex = it.zIndex - 1) }
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Back")
            }
            OutlinedButton(
              onClick = {
                updateVisualElement(selectedElementId) { it.copy(locked = !it.locked) }
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(if (selectedEl.locked) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (selectedEl.locked) "Locked" else "Lock")
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                updateVisualElement(selectedElementId) { it.copy(visible = !it.visible) }
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(if (selectedEl.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (selectedEl.visible) "Visible" else "Hidden")
            }
            OutlinedButton(
              onClick = {
                // Duplicate geometry onto paired sibling or offset clone if same family
                val targetSibling = when (selectedElementId) {
                  VisualElementId.ACCEPT_BUTTON -> VisualElementId.DECLINE_BUTTON
                  VisualElementId.DECLINE_BUTTON -> VisualElementId.ACCEPT_BUTTON
                  else -> null
                }
                if (targetSibling != null) {
                  updateVisualElement(targetSibling) { sib ->
                    selectedEl.copy(
                      id = targetSibling,
                      xDp = -selectedEl.xDp,
                      bgColorArgb = sib.bgColorArgb
                    )
                  }
                } else {
                  updateVisualElement(selectedElementId) { it.copy(xDp = it.xDp + 8f, yDp = it.yDp + 8f) }
                }
              },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Duplicate")
            }
          }
        }
      }
    }

    // Bidirectional Sliders for Geometry, Rotation, Shape, Alpha, Border, Shadow, Gradient
    item {
      LiquidGlassSurface(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            "${selectedEl.id.label} • Z=${selectedEl.zIndex}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Text(
            "X=${selectedEl.xDp.roundToInt()}dp  Y=${selectedEl.yDp.roundToInt()}dp  W=${selectedEl.widthDp.roundToInt()}dp  H=${selectedEl.heightDp.roundToInt()}dp  Rot=${selectedEl.rotationDeg.roundToInt()}°",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
          )

          Text("X Offset (${selectedEl.xDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.xDp,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(xDp = v) } },
            valueRange = -220f..220f,
            enabled = !selectedEl.locked
          )
          Text("Y Offset (${selectedEl.yDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.yDp,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(yDp = v) } },
            valueRange = -320f..320f,
            enabled = !selectedEl.locked
          )
          Text("Width (${selectedEl.widthDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.widthDp,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(widthDp = v) } },
            valueRange = 40f..400f,
            enabled = !selectedEl.locked
          )
          Text("Height (${selectedEl.heightDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.heightDp,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(heightDp = v) } },
            valueRange = 24f..420f,
            enabled = !selectedEl.locked
          )
          Text("Rotation (${selectedEl.rotationDeg.roundToInt()}°)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.rotationDeg,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(rotationDeg = v) } },
            valueRange = -180f..180f,
            enabled = !selectedEl.locked
          )
          Text("Corner Radius (${selectedEl.cornerRadiusDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.cornerRadiusDp.toFloat(),
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(cornerRadiusDp = v.roundToInt()) } },
            valueRange = 0f..64f
          )
          Text("Opacity (${(selectedEl.alpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.alpha,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(alpha = v) } },
            valueRange = 0.15f..1.0f
          )
          Text("Border (${String.format("%.1f", selectedEl.borderWidthDp)} dp) & Shadow (${selectedEl.shadowDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = selectedEl.borderWidthDp,
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(borderWidthDp = v) } },
            valueRange = 0f..6f
          )
          Slider(
            value = selectedEl.shadowDp.toFloat(),
            onValueChange = { v -> updateVisualElement(selectedElementId) { it.copy(shadowDp = v.roundToInt()) } },
            valueRange = 0f..24f
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Surface Gradient Overlay", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = selectedEl.gradientEnabled,
              onCheckedChange = { g -> updateVisualElement(selectedElementId) { it.copy(gradientEnabled = g) } }
            )
          }

          Text("Background Tint", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SWATCHES.forEach { argb ->
              val isChosen = selectedEl.bgColorArgb == argb
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (isChosen) 2.5.dp else 1.dp, if (isChosen) Color.Cyan else Color.White.copy(alpha = 0.4f), CircleShape)
                  .clickable { updateVisualElement(selectedElementId) { it.copy(bgColorArgb = argb) } }
              )
            }
          }
        }
      }
    }

    // Bottom Actions: Save, Cancel, Reset, Apply Globally
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = handleCancelAndRevert,
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Cancel")
          }
          Button(
            onClick = {
              hasUnsavedEdits = false
              onBack()
            },
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save Layout", color = Color.Black)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = {
              val resetMap = activeTheme.visualElements.toMutableMap().apply { remove(selectedElementId) }
              onUpdateTheme(activeTheme.copy(isBuiltIn = false, visualElements = resetMap))
              onResetScreen(targetScreen)
            },
            modifier = Modifier
              .weight(1f)
              .testTag("visual_editor_reset_screen_btn")
          ) {
            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reset Layer")
          }
          Button(
            onClick = { onApplyScreenGlobally(targetScreen) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
              .weight(1f)
              .testTag("visual_editor_apply_global_btn")
          ) {
            Icon(Icons.Default.Public, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Apply Globally", color = Color.Black)
          }
        }
      }
    }
  }
  if (showDemoCall && canvasMode == EditorCanvasMode.INCOMING) {
    val demoCaller = remember {
      CallEntryUi(
        callId = "sonic-demo-incoming",
        number = "+91 98401 44210",
        state = Call.STATE_RINGING,
        simLabel = "SIM 1",
        identity = CallerIdentity(
          normalizedNumber = "+919840144210",
          displayName = "Karthik Subramani",
          businessCategory = null,
          source = CallerIdSource.CONTACTS,
          spamStatus = SpamStatus.CLEAN
        ),
        connectTimeMillis = 0L,
        canHold = false,
        canSwap = false,
        canMerge = false,
        isConference = false
      )
    }
    val demoSession = remember(demoCaller) {
      CallSessionState(calls = listOf(demoCaller), primaryCall = demoCaller)
    }
    Dialog(
      onDismissRequest = { showDemoCall = false },
      properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(activeTheme.resolveForScreen(ThemeTargetScreen.INCOMING_CALL).backgroundColorArgb))
          .testTag("visual_editor_fullscreen_demo_call")
      ) {
        ThemeBackgroundImageLayer(
          transform = activeTheme.resolveForScreen(ThemeTargetScreen.INCOMING_CALL).bgImage,
          lowRamMode = sonic.settings.lowRamMode
        )
        FullScreenCallLayout(
          primary = demoCaller,
          secondary = null,
          session = demoSession,
          recordingState = RecordingState(),
          settings = sonic.settings,
          resolvedTheme = activeTheme.resolveForScreen(ThemeTargetScreen.INCOMING_CALL),
          callLayout = activeTheme.resolveCallLayout(com.example.sonicdialer.theme.CallScreenSlot.INCOMING_LOCKED),
          incomingProfile = activeTheme.callExperience.defaultProfile.activeModeProfile(),
          reduceMotion = sonic.settings.perfReduceMotion,
          availableSims = emptyList(),
          forceFullScreen = true,
          showDtmf = false,
          dragUpHintVisible = false,
          dragUpModifier = Modifier,
          onToggleDtmf = {},
          onCollapseToCompact = {},
          onPinchMinimize = null,
          onReturnToGame = { showDemoCall = false },
          onAnswer = {},
          onDecline = {},
          onOpenSmsReply = {},
          onSilence = {},
          onEndCall = {},
          onSelectPhoneAccount = {},
          onToggleMute = {},
          onToggleSpeaker = {},
          onSelectBluetooth = {},
          onToggleHold = {},
          onSwapCalls = {},
          onMergeCalls = {},
          onAddCall = {},
          onToggleRecord = {},
          onTogglePauseResumeRecord = {},
          onPlayDtmf = {},
          onStopDtmf = {}
        )
        Surface(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 28.dp, end = 12.dp),
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.55f)
        ) {
          IconButton(onClick = { showDemoCall = false }) {
            Icon(Icons.Default.Close, contentDescription = "Close demo call", tint = Color.White)
          }
        }
        Surface(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 30.dp),
          shape = RoundedCornerShape(50),
          color = Color.Black.copy(alpha = 0.55f)
        ) {
          Text(
            "DEMO ONLY • No real call is placed",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun VisualLayerPreviewContent(
  el: VisualElementConfig,
  sample: SampleContactSimulation,
  samplePhotoPath: String,
  accent: Color,
  textPrimary: Color
) {
  when (el.id) {
    VisualElementId.CALLER_PHOTO -> {
      if (samplePhotoPath.isNotBlank() && ThemeAssetStorage.fileExists(samplePhotoPath)) {
        AsyncImage(
          model = File(samplePhotoPath),
          contentDescription = sample.name,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(accent.copy(alpha = 0.25f)),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = sample.name.first().toString(),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }
    VisualElementId.CALLER_NAME -> Text(
      text = sample.name,
      color = textPrimary,
      fontSize = 14.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    VisualElementId.CALLER_NUMBER -> Text(
      text = sample.number,
      color = Color(0xFFA6B6CC),
      fontSize = 11.sp,
      maxLines = 1
    )
    VisualElementId.CALL_STATUS -> Text(
      text = sample.status,
      color = accent,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1
    )
    VisualElementId.INCOMING_LABEL -> Text(
      text = "SONIC INCOMING • ${sample.badge}",
      color = accent,
      fontSize = 9.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1
    )
    VisualElementId.ACCEPT_BUTTON, VisualElementId.CALL_BUTTON -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
      Text(el.labelOverride.ifBlank { "Accept" }, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
    VisualElementId.DECLINE_BUTTON -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
      Text(el.labelOverride.ifBlank { "Decline" }, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
    VisualElementId.DELETE_BUTTON -> Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
    VisualElementId.DIAL_PAD_GRID -> Text("1  2  3\n4  5  6\n7  8  9", color = textPrimary, fontSize = 11.sp, lineHeight = 14.sp)
    VisualElementId.DYNAMIC_ISLAND -> Text("🏝 ${sample.name} • 00:42", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    VisualElementId.NOTIFICATION_BANNER -> Text("📞 ${sample.name} (${sample.badge})", color = Color.White, fontSize = 11.sp)
    VisualElementId.BACKGROUND_WALLPAPER -> Unit
  }
}
