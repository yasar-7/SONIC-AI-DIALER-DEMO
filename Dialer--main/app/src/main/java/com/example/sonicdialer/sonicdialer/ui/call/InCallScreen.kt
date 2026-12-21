package com.example.sonicdialer.sonicdialer.ui.call

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.PhoneAccountHandle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.data.model.CallWallpaperOption
import com.example.sonicdialer.data.model.IncomingCallLayout
import com.example.sonicdialer.data.model.OngoingCallLayout
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.telecom.CallEntryUi
import com.example.sonicdialer.telecom.CallSessionState
import com.example.sonicdialer.telecom.RecordingState
import com.example.sonicdialer.theme.AnimationEventTarget
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.CallScreenLayoutConfig
import com.example.sonicdialer.theme.CallScreenSlot
import com.example.sonicdialer.theme.CallWindowStyle
import com.example.sonicdialer.theme.CallWindowVerticalPos
import com.example.sonicdialer.theme.AfterAnswerBehavior
import com.example.sonicdialer.theme.IncomingCallDisplayMode
import com.example.sonicdialer.theme.ResolvedScreenTheme
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.CallerIdBadge
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.LiquidDropletMath
import com.example.sonicdialer.ui.components.LiquidDropletShape
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.PinchGestureMath
import com.example.sonicdialer.ui.components.PopupDustbinTarget
import com.example.sonicdialer.ui.components.StyledCallActionButton
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.sonicdialer.ui.components.rememberTimelineAnimationState
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import kotlin.math.roundToInt

@Composable
fun InCallScreen(
  session: CallSessionState,
  recordingState: RecordingState,
  settings: SonicSettings,
  availableSims: List<SimAccountInfo> = emptyList(),
  forceFullScreen: Boolean = false,
  isProximityNear: Boolean = false,
  onPresentationChanged: (Boolean) -> Unit = {},
  onAnswer: () -> Unit,
  onDecline: (String?) -> Unit,
  onSilence: () -> Unit,
  onEndCall: () -> Unit,
  onSelectPhoneAccount: (PhoneAccountHandle) -> Unit = {},
  onToggleMute: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onSelectBluetooth: () -> Unit,
  onToggleHold: () -> Unit,
  onSwapCalls: () -> Unit,
  onMergeCalls: () -> Unit,
  onAddCall: () -> Unit,
  onToggleRecord: () -> Unit,
  onTogglePauseResumeRecord: () -> Unit = {},
  onPlayDtmf: (Char) -> Unit,
  onStopDtmf: () -> Unit,
  onReturnToGame: () -> Unit,
  onToggleDialpad: ((Boolean) -> Unit)? = null,
  onUiExpandedChanged: ((Boolean) -> Unit)? = null,
  onSetPinchMinimized: ((Boolean) -> Unit)? = null,
  onDismissToDustbin: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val primary = session.primaryCall ?: return
  val sonic = LocalSonicColors.current
  val themeCfg = sonic.themeConfig
  val isRinging = primary.state == Call.STATE_RINGING
  val isDialingOrConnecting = primary.state == Call.STATE_DIALING || primary.state == Call.STATE_CONNECTING
  val isSelectAccount = primary.state == Call.STATE_SELECT_PHONE_ACCOUNT

  val callSlot = when {
    isRinging && forceFullScreen -> CallScreenSlot.INCOMING_LOCKED
    isRinging -> CallScreenSlot.INCOMING_UNLOCKED
    isDialingOrConnecting -> CallScreenSlot.OUTGOING_CALL
    else -> CallScreenSlot.ACTIVE_CALL
  }
  val targetScreen = callSlot.targetScreen
  val callLayout = remember(themeCfg, callSlot) {
    themeCfg.resolveCallLayout(callSlot)
  }
  val resolvedCallTheme = remember(themeCfg, targetScreen) {
    themeCfg.resolveForScreen(targetScreen)
  }
  val reduceMotion = settings.perfReduceMotion ||
    (settings.gameModeEnabled && settings.gameModePauseHeavyAnimations)

  val callExperienceProfile = session.activeCallProfile ?: themeCfg.callExperience.defaultProfile
  val activeIncomingProfile = remember(callExperienceProfile) {
    callExperienceProfile.activeModeProfile()
  }

  val timelineEvent = when {
    isRinging -> AnimationEventTarget.INCOMING_CALL
    isDialingOrConnecting -> AnimationEventTarget.OUTGOING_CALL
    else -> AnimationEventTarget.CALL_SCREEN_OPEN
  }
  val timelineCfg = remember(themeCfg, timelineEvent) {
    themeCfg.resolveTimelineAnimation(timelineEvent)
  }
  val entrancePose = rememberTimelineAnimationState(
    config = timelineCfg,
    enabled = !reduceMotion && !settings.lowRamMode,
    triggerKey = primary.callId to primary.state
  )

  var isExpanded by remember(
    isRinging,
    forceFullScreen,
    isSelectAccount,
    session.uiModeOverride,
    settings.callDisplayMode,
    settings.incomingCallLayout,
    settings.ongoingCallLayout,
    callLayout.windowStyle,
    callExperienceProfile
  ) {
    mutableStateOf(
      when {
        forceFullScreen || isSelectAccount -> true
        session.uiModeOverride == CallDisplayMode.FULL_SCREEN -> true
        session.uiModeOverride == CallDisplayMode.DYNAMIC_ISLAND -> false
        isRinging && callExperienceProfile.primaryMode == IncomingCallDisplayMode.DYNAMIC_ISLAND -> false
        isRinging && callExperienceProfile.primaryMode == IncomingCallDisplayMode.NOTIFICATION_STYLE -> false
        callLayout.windowStyle == CallWindowStyle.COMPACT_PILL -> false
        settings.callDisplayMode == CallDisplayMode.DYNAMIC_ISLAND -> false
        isRinging -> settings.incomingCallLayout == IncomingCallLayout.FULL_SCREEN &&
          callExperienceProfile.primaryMode == IncomingCallDisplayMode.FULL_SCREEN
        isDialingOrConnecting -> true
        callExperienceProfile.afterAnswerBehavior == AfterAnswerBehavior.FULL_SCREEN_ACTIVE -> true
        callExperienceProfile.afterAnswerBehavior == AfterAnswerBehavior.DYNAMIC_ISLAND_ONGOING -> false
        else -> settings.ongoingCallLayout == OngoingCallLayout.EXPANDED_CARD ||
          settings.ongoingCallLayout == OngoingCallLayout.CLASSIC_GRID
      }
    )
  }

  val isPinchMinimized = session.isPinchMinimized && !forceFullScreen && !isSelectAccount

  BackHandler(enabled = !forceFullScreen && !isRinging && !isSelectAccount) {
    onReturnToGame()
  }

  LaunchedEffect(isExpanded, isPinchMinimized) {
    onPresentationChanged(isExpanded && !isPinchMinimized)
  }

  var showDtmf by remember { mutableStateOf(session.isDialpadVisible) }
  var showQuickSmsDialog by remember { mutableStateOf(false) }

  LaunchedEffect(session.isDialpadVisible) {
    showDtmf = session.isDialpadVisible
  }

  // Upward drag state for Incoming Call Liquid Glass Reverse Water-Droplet Morph
  val density = LocalDensity.current
  val morphThresholdPx = with(density) { 210.dp.toPx() }
  var rawIncomingDragY by remember(primary.callId, isExpanded, isRinging) { mutableFloatStateOf(0f) }
  var dragVelocityY by remember { mutableFloatStateOf(0f) }
  val animatedDragY by animateFloatAsState(
    targetValue = rawIncomingDragY,
    animationSpec = spring(
      dampingRatio = 0.78f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "incoming_droplet_drag"
  )
  val morphProgress = if (isRinging && isExpanded && !isPinchMinimized) {
    LiquidDropletMath.morphProgress(animatedDragY, morphThresholdPx)
  } else 0f

  // Non-interfering 2-finger pinch-in detector for Smart Compact Call UI
  val pinchModifier = if (settings.twoFingerPinchMinimizeEnabled && !forceFullScreen && !isSelectAccount && !isPinchMinimized) {
    Modifier.pointerInput(settings.twoFingerPinchMinimizeEnabled, primary.callId) {
      awaitEachGesture {
        var cumulativeZoom = 1f
        var triggered = false
        while (true) {
          val event = awaitPointerEvent()
          val pressedCount = event.changes.count { it.pressed }
          if (pressedCount == 0) break
          if (pressedCount == 2 && !triggered) {
            cumulativeZoom *= event.calculateZoom()
            if (PinchGestureMath.isPinchInTriggered(cumulativeZoom, pressedCount, true)) {
              triggered = true
              onSetPinchMinimized?.invoke(true)
            }
          }
        }
      }
    }
  } else {
    Modifier
  }

  val isDetachedWindow = isExpanded && !isPinchMinimized && !forceFullScreen &&
    (callLayout.windowStyle == CallWindowStyle.FLOATING_WINDOW || callLayout.windowStyle == CallWindowStyle.NOTIFICATION_STYLE)

  val showTapSwallowBackdrop = (!isExpanded || isDetachedWindow) && !isPinchMinimized && settings.preventBackgroundDismiss
  val backgroundModifier = if (!isExpanded || isPinchMinimized || isDetachedWindow) {
    Modifier.fillMaxSize()
  } else {
    val bgBrush = when {
      themeCfg.gradientEnabled -> Brush.verticalGradient(
        listOf(Color(themeCfg.gradientStartArgb), Color(themeCfg.gradientEndArgb))
      )
      settings.callWallpaper == CallWallpaperOption.PURE_BLACK ->
        Brush.verticalGradient(listOf(Color(resolvedCallTheme.backgroundColorArgb), Color(resolvedCallTheme.backgroundColorArgb)))
      settings.callWallpaper == CallWallpaperOption.MINIMAL_CHARCOAL ->
        Brush.verticalGradient(listOf(Color(0xFF0E1013), Color.Black))
      settings.callWallpaper == CallWallpaperOption.SUBTLE_EMERALD_GLOW ->
        Brush.verticalGradient(listOf(sonic.callGreen.copy(alpha = 0.16f), Color.Black))
      else -> Brush.verticalGradient(listOf(Color(0xFF14161A), Color.Black))
    }
    Modifier
      .fillMaxSize()
      .background(bgBrush)
  }

  var isDraggingPill by remember { mutableStateOf(false) }
  var isOverDustbin by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .then(pinchModifier)
      .graphicsLayer {
        translationX = entrancePose.offsetXDp.dp.toPx()
        translationY = entrancePose.offsetYDp.dp.toPx()
        scaleX = entrancePose.scaleX
        scaleY = entrancePose.scaleY
        rotationZ = entrancePose.rotationDeg
        alpha = entrancePose.alpha
      }
  ) {
    if (showTapSwallowBackdrop) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = {}
          )
      )
    }
    Box(
      modifier = Modifier
        .then(backgroundModifier)
        .then(
          if (isExpanded && !isPinchMinimized) {
            val dropletShape = LiquidDropletShape(morphProgress, cornerRadiusDp = 30f)
            Modifier
              .graphicsLayer {
                translationY = animatedDragY * 0.45f
                scaleX = 1f - (0.14f * morphProgress)
                scaleY = 1f - (0.08f * morphProgress)
                shape = dropletShape
                clip = morphProgress > 0.02f
                alpha = 1f
              }
              .then(
                if (morphProgress > 0.02f) {
                  Modifier.border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = 0.55f),
                    shape = dropletShape
                  )
                } else Modifier
              )
          } else Modifier
        )
    ) {
      if (isExpanded && !isPinchMinimized && !isDetachedWindow) {
        ThemeBackgroundImageLayer(
          transform = resolvedCallTheme.bgImage,
          lowRamMode = settings.lowRamMode
        )
      }

      Box(
        modifier = Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .padding(horizontal = if (isDetachedWindow) callLayout.marginDp.dp else 14.dp, vertical = 10.dp)
      ) {
        when {
          isPinchMinimized -> {
            PinchedCompactCallPill(
              primary = primary,
              isRinging = isRinging,
              durationSeconds = session.activeDurationSeconds,
              answerOverride = resolvedCallTheme.buttons["answer_btn"],
              declineOverride = resolvedCallTheme.buttons["decline_btn"],
              endOverride = resolvedCallTheme.buttons["end_btn"],
              onExpand = { onSetPinchMinimized?.invoke(false) },
              onAnswer = onAnswer,
              onDecline = { onDecline(null) },
              onEndCall = onEndCall,
              onDragChanged = { dragging, overDustbin ->
                isDraggingPill = dragging
                isOverDustbin = overDustbin
              },
              onDroppedInDustbin = {
                onDismissToDustbin?.invoke()
                onSetPinchMinimized?.invoke(false)
                onReturnToGame()
              },
              modifier = Modifier.align(Alignment.TopCenter)
            )
          }
          !isExpanded -> {
            val isIncomingNotificationStyle = isRinging &&
              callExperienceProfile.primaryMode == IncomingCallDisplayMode.NOTIFICATION_STYLE
            val compactAlign = when {
              isRinging && callExperienceProfile.primaryMode != IncomingCallDisplayMode.FULL_SCREEN -> Alignment.TopCenter
              callLayout.verticalPos == CallWindowVerticalPos.CENTER -> Alignment.Center
              callLayout.verticalPos == CallWindowVerticalPos.BOTTOM -> Alignment.BottomCenter
              else -> Alignment.TopCenter
            }
            val compactOffsetX = if (isRinging) 0.dp else callLayout.offsetXDp.dp
            val compactOffsetY = if (isRinging) activeIncomingProfile.topOffsetDp.dp else callLayout.offsetYDp.dp
            val compactWidthFraction = if (isRinging) {
              activeIncomingProfile.widthFraction.coerceIn(0.68f, 1.0f)
            } else {
              callLayout.widthFraction.coerceIn(0.75f, 1.0f)
            }
            CompactGameCallCard(
              primary = primary,
              session = session,
              recordingState = recordingState,
              settings = settings,
              resolvedTheme = resolvedCallTheme,
              callLayout = callLayout,
              incomingProfile = if (isRinging) activeIncomingProfile else null,
              isNotificationBanner = isIncomingNotificationStyle,
              reduceMotion = reduceMotion,
              onAnswer = onAnswer,
              onDecline = { onDecline(null) },
              onOpenSmsReply = { showQuickSmsDialog = true },
              onSilence = onSilence,
              onEndCall = onEndCall,
              onToggleMute = onToggleMute,
              onToggleSpeaker = onToggleSpeaker,
              onToggleRecord = onToggleRecord,
              onTogglePauseResumeRecord = onTogglePauseResumeRecord,
              onExpand = {
                isExpanded = true
                onUiExpandedChanged?.invoke(true)
              },
              onReturnToGame = onReturnToGame,
              modifier = Modifier
                .align(compactAlign)
                .offset { IntOffset(compactOffsetX.roundToPx(), compactOffsetY.roundToPx()) }
                .fillMaxWidth(compactWidthFraction)
                .widthIn(max = 520.dp)
            )
          }
          else -> {
            val dragToMinimizeMod = if (isRinging && !forceFullScreen) {
              Modifier.pointerInput(primary.callId) {
                detectVerticalDragGestures(
                  onDragEnd = {
                    val progress = LiquidDropletMath.morphProgress(rawIncomingDragY, morphThresholdPx)
                    if (LiquidDropletMath.shouldCollapseOnRelease(progress, dragVelocityY)) {
                      rawIncomingDragY = 0f
                      isExpanded = false
                      onUiExpandedChanged?.invoke(false)
                    } else {
                      rawIncomingDragY = 0f
                    }
                    dragVelocityY = 0f
                  },
                  onDragCancel = {
                    rawIncomingDragY = 0f
                    dragVelocityY = 0f
                  }
                ) { change, dragAmount ->
                  change.consume()
                  dragVelocityY = dragAmount * 60f
                  rawIncomingDragY = (rawIncomingDragY + dragAmount).coerceIn(-morphThresholdPx * 1.15f, 0f)
                }
              }
            } else Modifier

            val layoutHostMod = if (isDetachedWindow) {
              val align = when (callLayout.verticalPos) {
                CallWindowVerticalPos.TOP -> Alignment.TopCenter
                CallWindowVerticalPos.BOTTOM -> Alignment.BottomCenter
                else -> Alignment.Center
              }
              val heightMod = if (callLayout.heightDp > 0) {
                Modifier.heightIn(max = callLayout.heightDp.dp)
              } else Modifier
              Modifier
                .align(align)
                .offset { IntOffset(callLayout.offsetXDp.dp.roundToPx(), callLayout.offsetYDp.dp.roundToPx()) }
                .fillMaxWidth(callLayout.widthFraction.coerceIn(0.72f, 1.0f))
                .then(heightMod)
                .clip(RoundedCornerShape(callLayout.cornerRadiusDp.dp))
                .background(Color(resolvedCallTheme.surfaceColorArgb).copy(alpha = callLayout.bgAlpha))
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(callLayout.cornerRadiusDp.dp))
            } else {
              Modifier.fillMaxSize()
            }

            Box(modifier = layoutHostMod) {
              if (isDetachedWindow) {
                ThemeBackgroundImageLayer(
                  transform = resolvedCallTheme.bgImage,
                  lowRamMode = settings.lowRamMode
                )
              }
              FullScreenCallLayout(
                primary = primary,
                secondary = session.secondaryCall,
                session = session,
                recordingState = recordingState,
                settings = settings,
                resolvedTheme = resolvedCallTheme,
                callLayout = callLayout,
                incomingProfile = if (isRinging) callExperienceProfile.fullScreen else null,
                reduceMotion = reduceMotion,
                availableSims = availableSims,
                forceFullScreen = forceFullScreen,
                showDtmf = showDtmf,
                dragUpHintVisible = isRinging && !forceFullScreen,
                dragUpModifier = dragToMinimizeMod,
                onToggleDtmf = {
                  val next = !showDtmf
                  showDtmf = next
                  onToggleDialpad?.invoke(next)
                },
                onCollapseToCompact = {
                  isExpanded = false
                  onUiExpandedChanged?.invoke(false)
                },
                onPinchMinimize = if (settings.twoFingerPinchMinimizeEnabled && !forceFullScreen && !isSelectAccount) {
                  { onSetPinchMinimized?.invoke(true) }
                } else null,
                onReturnToGame = onReturnToGame,
                onAnswer = onAnswer,
                onDecline = { onDecline(null) },
                onOpenSmsReply = { showQuickSmsDialog = true },
                onSilence = onSilence,
                onEndCall = onEndCall,
                onSelectPhoneAccount = onSelectPhoneAccount,
                onToggleMute = onToggleMute,
                onToggleSpeaker = onToggleSpeaker,
                onSelectBluetooth = onSelectBluetooth,
                onToggleHold = onToggleHold,
                onSwapCalls = onSwapCalls,
                onMergeCalls = onMergeCalls,
                onAddCall = onAddCall,
                onToggleRecord = onToggleRecord,
                onTogglePauseResumeRecord = onTogglePauseResumeRecord,
                onPlayDtmf = onPlayDtmf,
                onStopDtmf = onStopDtmf
              )
            }
          }
        }
      }
    }

    if (isDraggingPill) {
      PopupDustbinTarget(
        isHovered = isOverDustbin,
        themeConfig = themeCfg,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .safeDrawingPadding()
          .padding(bottom = 26.dp)
      )
    }

    // Proximity sensor blackout accidental-touch shield when phone is held near the ear
    if (isProximityNear && !isRinging) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black)
          .pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                event.changes.forEach { it.consume() }
              }
            }
          }
          .testTag("proximity_blackout_shield"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Proximity lock active • Screen off near ear",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF44484E)
        )
      }
    }
  }

  if (showQuickSmsDialog) {
    val templates = listOf(
      "In a game right now, I'll call you right back.",
      "Can't talk right now. What's up?",
      "I'll call you back in a few minutes.",
      "Please send a text message."
    )
    AlertDialog(
      onDismissRequest = { showQuickSmsDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Decline with Quick SMS") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          templates.forEach { msg ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  showQuickSmsDialog = false
                  onDecline(msg)
                }
            ) {
              Text(msg, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showQuickSmsDialog = false }) { Text("Cancel") }
      }
    )
  }
}

/**
 * Ultra-compact two-finger pinch call pill:
 * - Incoming ringing: ONLY caller name + Accept (Green) and Decline (Red)
 * - Ongoing call: ONLY caller name + timer + End Call (Red)
 */
@Composable
private fun PinchedCompactCallPill(
  primary: CallEntryUi,
  isRinging: Boolean,
  durationSeconds: Long,
  answerOverride: ButtonStyleConfig?,
  declineOverride: ButtonStyleConfig?,
  endOverride: ButtonStyleConfig?,
  onExpand: () -> Unit,
  onAnswer: () -> Unit,
  onDecline: () -> Unit,
  onEndCall: () -> Unit,
  onDragChanged: (Boolean, Boolean) -> Unit,
  onDroppedInDustbin: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  val themeCfg = sonic.themeConfig
  val pillAccent = Color(themeCfg.dynamicIslandAccentArgb)
  val pillCorner = themeCfg.dynamicIslandCornerRadiusDp.coerceIn(18, 36).dp
  var offsetX by remember { mutableFloatStateOf(0f) }
  var offsetY by remember { mutableFloatStateOf(0f) }

  val answerColor = answerOverride?.bgColorArgb?.let { Color(it) } ?: sonic.callGreen
  val declineColor = declineOverride?.bgColorArgb?.let { Color(it) } ?: sonic.declineRed
  val endColor = endOverride?.bgColorArgb?.let { Color(it) } ?: sonic.declineRed

  LiquidGlassSurface(
    shape = RoundedCornerShape(pillCorner),
    baseColor = Color(themeCfg.dynamicIslandBgArgb),
    accentTint = pillAccent,
    glassOpacityOverride = themeCfg.dynamicIslandAlpha,
    modifier = modifier
      .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
      .widthIn(max = 360.dp)
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .pointerInput(primary.callId, isRinging) {
        detectDragGestures(
          onDragStart = {
            if (!isRinging) onDragChanged(true, offsetY >= 240f)
          },
          onDrag = { change, dragAmount ->
            change.consume()
            offsetX = (offsetX + dragAmount.x).coerceIn(-160f, 160f)
            offsetY = (offsetY + dragAmount.y).coerceIn(-24f, 650f)
            if (!isRinging) onDragChanged(true, offsetY >= 240f)
          },
          onDragEnd = {
            val drop = !isRinging && offsetY >= 240f
            onDragChanged(false, false)
            if (drop) {
              offsetX = 0f
              offsetY = 0f
              onDroppedInDustbin()
            }
          },
          onDragCancel = {
            onDragChanged(false, false)
          }
        )
      }
      .testTag("pinched_compact_call_pill")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onExpand)
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = primary.identity.displayName?.takeIf { it.isNotBlank() } ?: primary.number,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = if (isRinging) "Tap pill to expand" else "${PhoneNumberUtils.formatCallTimer(durationSeconds)} • Tap to expand",
          style = MaterialTheme.typography.labelSmall,
          color = pillAccent,
          maxLines = 1
        )
      }

      if (isRinging) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(declineColor)
            .clickable(onClick = onDecline)
            .testTag("pinched_decline_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(answerColor)
            .clickable(onClick = onAnswer)
            .testTag("pinched_answer_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Call, contentDescription = "Accept", tint = Color.Black, modifier = Modifier.size(21.dp))
        }
      } else {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(endColor)
            .clickable(onClick = onEndCall)
            .testTag("pinched_end_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(21.dp))
        }
      }
    }
  }
}

@Composable
private fun CompactGameCallCard(
  primary: CallEntryUi,
  session: CallSessionState,
  recordingState: RecordingState,
  settings: SonicSettings,
  resolvedTheme: ResolvedScreenTheme,
  callLayout: CallScreenLayoutConfig,
  incomingProfile: com.example.sonicdialer.theme.IncomingModeProfile?,
  isNotificationBanner: Boolean,
  reduceMotion: Boolean,
  onAnswer: () -> Unit,
  onDecline: () -> Unit,
  onOpenSmsReply: () -> Unit,
  onSilence: () -> Unit,
  onEndCall: () -> Unit,
  onToggleMute: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onToggleRecord: () -> Unit,
  onTogglePauseResumeRecord: () -> Unit,
  onExpand: () -> Unit,
  onReturnToGame: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  val themeCfg = sonic.themeConfig
  val isRinging = primary.state == Call.STATE_RINGING
  val cardCorner = (incomingProfile?.cornerRadiusDp ?: callLayout.cornerRadiusDp).coerceIn(12, 36).dp
  val cardBgColor = incomingProfile?.bgColorArgb?.let { Color(it) } ?: Color(themeCfg.dynamicIslandBgArgb)
  val cardAccent = incomingProfile?.accentColorArgb?.let { Color(it) } ?: Color(resolvedTheme.accentColorArgb)
  val cardAlpha = (incomingProfile?.bgAlpha ?: callLayout.bgAlpha).coerceIn(0.45f, 0.98f)
  val showPhoto = callLayout.showCallerPhoto && (incomingProfile?.showCallerPhoto ?: true)
  val showNumber = callLayout.showCallerNumber &&
    (incomingProfile?.showCallerNumber ?: true) &&
    !(incomingProfile?.privacyHideNumber ?: false)
  val showSim = callLayout.showExtraInfo && (incomingProfile?.showSimBadge ?: true)
  val showSpam = callLayout.showExtraInfo && (incomingProfile?.showSpamBadge ?: true)
  val showQuickSms = incomingProfile?.showQuickSms ?: true
  val compactOnly = incomingProfile?.compactActionsOnly ?: false

  val nameStyle = sonic.textStyleFor(
    TextElementId.CALLER_NAME,
    MaterialTheme.typography.titleMedium,
    settings.contactFont.toFontFamily(),
    callLayout.nameColorArgb?.let { Color(it) } ?: Color.White
  )
  val statusStyle = sonic.textStyleFor(
    TextElementId.CALL_STATUS,
    MaterialTheme.typography.labelSmall,
    settings.numberFont.toFontFamily(),
    callLayout.numberColorArgb?.let { Color(it) } ?: Color(0xFFB4BCC8)
  )

  val answerBtnCfg = resolvedTheme.buttons["answer_btn"]
  val declineBtnCfg = resolvedTheme.buttons["decline_btn"]
  val answerColor = answerBtnCfg?.bgColorArgb?.let { Color(it) } ?: sonic.callGreen
  val declineColor = declineBtnCfg?.bgColorArgb?.let { Color(it) } ?: sonic.declineRed

  LiquidGlassSurface(
    shape = RoundedCornerShape(cardCorner),
    baseColor = cardBgColor,
    accentTint = cardAccent,
    glassOpacityOverride = cardAlpha,
    modifier = modifier
      .fillMaxWidth()
      .testTag(if (isNotificationBanner) "incoming_notification_banner" else "compact_game_call_card")
  ) {
    Column(
      modifier = Modifier.padding((incomingProfile?.paddingDp ?: 16).dp),
      verticalArrangement = Arrangement.spacedBy(if (isNotificationBanner) 8.dp else 12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (showPhoto) {
          ContactAvatar(
            name = primary.identity.displayName ?: primary.number,
            photoUri = primary.identity.photoUri,
            customPhoto = primary.identity.customPhoto,
            showPhoto = settings.showContactPhotosInCalls,
            size = if (isNotificationBanner) 42.dp else 48.dp
          )
          Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          if (callLayout.showCallerName) {
            val rawCallerLabel = when {
              !primary.identity.displayName.isNullOrBlank() -> primary.identity.displayName
              incomingProfile?.privacyHideNumber == true -> "Private Caller"
              else -> primary.number
            }
            Text(
              text = sonic.transformedText(TextElementId.CALLER_NAME, rawCallerLabel),
              style = nameStyle,
              fontWeight = if (callLayout.nameBold) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          if (callLayout.showCallStatus || showNumber) {
            val statusText = if (isRinging) {
              sonic.transformedText(TextElementId.INCOMING_LABEL, callStateLabel(primary.state, session.activeDurationSeconds))
            } else {
              callStateLabel(primary.state, session.activeDurationSeconds)
            }
            Text(
              text = buildString {
                if (callLayout.showCallStatus) append(statusText)
                if (showSim) primary.simLabel?.let {
                  if (isNotEmpty()) append(" • ")
                  append(it)
                }
                if (showNumber && !primary.identity.displayName.isNullOrBlank()) {
                  if (isNotEmpty()) append(" • ")
                  append(primary.number)
                }
              },
              style = statusStyle,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          if (showSpam) {
            CallerIdBadge(source = primary.identity.source, spamStatus = primary.identity.spamStatus)
          }
        }
        IconButton(onClick = onExpand, modifier = Modifier.testTag("expand_call_controls_btn")) {
          Icon(Icons.Default.ExpandMore, contentDescription = "Expand call controls", tint = Color.White)
        }
      }

      if (isRinging) {
        if (!compactOnly) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            TextButton(onClick = onSilence) {
              Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (session.isRingerSilenced) "Silenced" else "Silence")
            }
            if (showQuickSms) {
              TextButton(onClick = onOpenSmsReply) {
                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reply SMS")
              }
            }
          }
        }

        IncomingProtectedControls(
          answerMode = settings.answerGestureMode,
          declineMode = settings.declineGestureMode,
          sensitivity = settings.gestureSensitivity,
          callColor = answerColor,
          declineColor = declineColor,
          onAnswer = onAnswer,
          onDecline = onDecline,
          answerConfig = answerBtnCfg,
          declineConfig = declineBtnCfg,
          showAcceptButton = callLayout.showAcceptButton,
          showDeclineButton = callLayout.showDeclineButton,
          rowSpacingDp = callLayout.buttonRowSpacingDp,
          lowRamMode = settings.lowRamMode,
          reduceMotion = reduceMotion
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          CompactRoundIcon(
            icon = if (session.audioState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
            label = "Mute",
            active = session.audioState.isMuted,
            onClick = onToggleMute
          )
          CompactRoundIcon(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            label = "Speaker",
            active = session.audioState.route == CallAudioState.ROUTE_SPEAKER,
            onClick = onToggleSpeaker
          )
          CompactRoundIcon(
            icon = if (recordingState.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
            label = when {
              recordingState.isRecording -> "Stop Rec"
              !settings.callRecordingEnabled -> "Rec Off"
              else -> "Record"
            },
            active = recordingState.isRecording,
            activeTint = sonic.declineRed,
            enabled = settings.callRecordingEnabled || recordingState.isRecording,
            onClick = onToggleRecord
          )
          if (recordingState.isRecording) {
            CompactRoundIcon(
              icon = if (recordingState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
              label = if (recordingState.isPaused) "Resume Rec" else "Pause Rec",
              active = recordingState.isPaused,
              activeTint = sonic.warningAmber,
              onClick = onTogglePauseResumeRecord
            )
          }
          CompactRoundIcon(
            icon = Icons.Default.CallEnd,
            label = "End",
            active = true,
            activeTint = declineColor,
            onClick = onEndCall
          )
        }
        TextButton(
          onClick = onReturnToGame,
          modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
          Text("Minimize to Island (Keep Call Active)", color = sonic.callGreen)
        }
      }
    }
  }
}

@Composable
fun FullScreenCallLayout(
  primary: CallEntryUi,
  secondary: CallEntryUi?,
  session: CallSessionState,
  recordingState: RecordingState,
  settings: SonicSettings,
  resolvedTheme: ResolvedScreenTheme,
  callLayout: CallScreenLayoutConfig,
  incomingProfile: com.example.sonicdialer.theme.IncomingModeProfile?,
  reduceMotion: Boolean,
  availableSims: List<SimAccountInfo>,
  forceFullScreen: Boolean,
  showDtmf: Boolean,
  dragUpHintVisible: Boolean,
  dragUpModifier: Modifier,
  onToggleDtmf: () -> Unit,
  onCollapseToCompact: () -> Unit,
  onPinchMinimize: (() -> Unit)?,
  onReturnToGame: () -> Unit,
  onAnswer: () -> Unit,
  onDecline: () -> Unit,
  onOpenSmsReply: () -> Unit,
  onSilence: () -> Unit,
  onEndCall: () -> Unit,
  onSelectPhoneAccount: (PhoneAccountHandle) -> Unit,
  onToggleMute: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onSelectBluetooth: () -> Unit,
  onToggleHold: () -> Unit,
  onSwapCalls: () -> Unit,
  onMergeCalls: () -> Unit,
  onAddCall: () -> Unit,
  onToggleRecord: () -> Unit,
  onTogglePauseResumeRecord: () -> Unit,
  onPlayDtmf: (Char) -> Unit,
  onStopDtmf: () -> Unit
) {
  val sonic = LocalSonicColors.current
  val isRinging = primary.state == Call.STATE_RINGING
  val isSelectAccount = primary.state == Call.STATE_SELECT_PHONE_ACCOUNT
  val primaryTextColor = if (sonic.themeConfig.isDark) Color.White else MaterialTheme.colorScheme.onBackground
  val showPhoto = callLayout.showCallerPhoto && (incomingProfile?.showCallerPhoto ?: true)
  val showNumber = callLayout.showCallerNumber &&
    (incomingProfile?.showCallerNumber ?: true) &&
    !(incomingProfile?.privacyHideNumber ?: false)
  val showSim = callLayout.showExtraInfo && (incomingProfile?.showSimBadge ?: true)
  val showSpam = callLayout.showExtraInfo && (incomingProfile?.showSpamBadge ?: true)
  val callerNameStyle = sonic.textStyleFor(
    TextElementId.CALLER_NAME,
    MaterialTheme.typography.headlineMedium,
    settings.contactFont.toFontFamily(),
    callLayout.nameColorArgb?.let { Color(it) } ?: primaryTextColor
  )
  val callerNumberStyle = sonic.textStyleFor(
    TextElementId.CALLER_NUMBER,
    MaterialTheme.typography.titleMedium,
    settings.numberFont.toFontFamily(),
    callLayout.numberColorArgb?.let { Color(it) } ?: Color(0xFFA6B0BE)
  )
  val callStatusStyle = sonic.textStyleFor(
    if (isRinging) TextElementId.INCOMING_LABEL else TextElementId.CALL_STATUS,
    MaterialTheme.typography.titleMedium,
    settings.numberFont.toFontFamily(),
    callLayout.statusColorArgb?.let { Color(it) } ?: Color(resolvedTheme.accentColorArgb)
  )

  val answerBtnCfg = resolvedTheme.buttons["answer_btn"]
  val declineBtnCfg = resolvedTheme.buttons["decline_btn"]
  val answerColor = answerBtnCfg?.bgColorArgb?.let { Color(it) } ?: sonic.callGreen
  val declineColor = declineBtnCfg?.bgColorArgb?.let { Color(it) } ?: sonic.declineRed
  val endOverride = resolvedTheme.buttons["end_btn"]
  val endColor = endOverride?.bgColorArgb?.let { Color(it) } ?: sonic.declineRed

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 12.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (!forceFullScreen) {
        IconButton(onClick = onCollapseToCompact) {
          Icon(Icons.Default.ExpandLess, contentDescription = "Compact mode", tint = primaryTextColor)
        }
      } else {
        Spacer(Modifier.size(48.dp))
      }
      if (showSim) {
        primary.simLabel?.let { sim ->
          LiquidGlassSurface(
            cornerRadius = 50.dp,
            baseColor = Color(0xFF1A1C20),
            accentTint = Color(resolvedTheme.accentColorArgb)
          ) {
            Text(
              text = sim,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
          }
        }
      }
      if (!isRinging) {
        TextButton(onClick = onReturnToGame) {
          Text("Minimize", color = Color(0xFFB4BCC8))
        }
      } else {
        Spacer(Modifier.size(48.dp))
      }
    }

    // Upper caller identity zone supports smooth Liquid Glass upward drag-to-minimize when ringing
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .then(dragUpModifier),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      if (showPhoto) {
        Spacer(Modifier.height(14.dp))
        ContactAvatar(
          name = primary.identity.displayName ?: primary.number,
          photoUri = primary.identity.photoUri,
          customPhoto = primary.identity.customPhoto,
          showPhoto = settings.showContactPhotosInCalls,
          size = 96.dp
        )
      }

      if (callLayout.showCallerName) {
        Spacer(Modifier.height(14.dp))
        val rawName = when {
          !primary.identity.displayName.isNullOrBlank() -> primary.identity.displayName
          incomingProfile?.privacyHideNumber == true -> "Private Caller"
          else -> primary.number
        }
        Text(
          text = sonic.transformedText(TextElementId.CALLER_NAME, rawName),
          style = callerNameStyle,
          fontSize = if (sonic.themeConfig.elementTypography.containsKey(TextElementId.CALLER_NAME)) callerNameStyle.fontSize else callLayout.nameSizeSp.sp,
          fontWeight = if (callLayout.nameBold) FontWeight.Bold else callerNameStyle.fontWeight
        )
      }
      if (showNumber && !primary.identity.displayName.isNullOrBlank()) {
        Text(
          text = sonic.transformedText(TextElementId.CALLER_NUMBER, primary.number),
          style = callerNumberStyle,
          fontSize = if (sonic.themeConfig.elementTypography.containsKey(TextElementId.CALLER_NUMBER)) callerNumberStyle.fontSize else callLayout.numberSizeSp.sp,
          fontWeight = if (callLayout.numberBold) FontWeight.SemiBold else callerNumberStyle.fontWeight
        )
      }

      if (callLayout.showCallStatus) {
        Spacer(Modifier.height(8.dp))
        val labelText = callStateLabel(primary.state, session.activeDurationSeconds)
        Text(
          text = if (isRinging) sonic.transformedText(TextElementId.INCOMING_LABEL, labelText) else sonic.transformedText(TextElementId.CALL_STATUS, labelText),
          style = callStatusStyle,
          fontSize = if (sonic.themeConfig.elementTypography.containsKey(if (isRinging) TextElementId.INCOMING_LABEL else TextElementId.CALL_STATUS)) callStatusStyle.fontSize else callLayout.statusSizeSp.sp,
          fontWeight = if (callLayout.statusBold) FontWeight.SemiBold else callStatusStyle.fontWeight
        )
      }

      if (showSpam) {
        Spacer(Modifier.height(8.dp))
        CallerIdBadge(source = primary.identity.source, spamStatus = primary.identity.spamStatus)
        primary.identity.externalStatusNote?.let { note ->
          Spacer(Modifier.height(4.dp))
          Text(note, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA0A6))
        }
      }
      if (dragUpHintVisible) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = "Drag up to minimize into Liquid Pill",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF90A4AE)
        )
      }
    }

    secondary?.let { sec ->
      Spacer(Modifier.height(10.dp))
      LiquidGlassSurface(
        cornerRadius = 16.dp,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "On Hold: ${sec.identity.displayName ?: sec.number}",
            style = MaterialTheme.typography.bodyMedium,
            color = primaryTextColor
          )
          TextButton(onClick = onSwapCalls) { Text("Swap") }
        }
      }
    }

    if (recordingState.isRecording && settings.recordingConsentBanner) {
      Spacer(Modifier.height(8.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = sonic.declineRed.copy(alpha = 0.14f),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.declineRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (recordingState.isPaused) {
                "Paused (${PhoneNumberUtils.formatDuration(recordingState.elapsedSeconds)})"
              } else {
                "Recording (${PhoneNumberUtils.formatDuration(recordingState.elapsedSeconds)})"
              },
              style = MaterialTheme.typography.labelLarge,
              color = sonic.declineRed
            )
            recordingState.statusMessage?.let { msg ->
              Text(msg, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA0A6))
            }
          }
          TextButton(
            onClick = onTogglePauseResumeRecord,
            modifier = Modifier.testTag("incall_pause_resume_recording_btn")
          ) {
            Text(if (recordingState.isPaused) "Resume" else "Pause", color = Color.White)
          }
        }
      }
    } else {
      recordingState.statusMessage?.let { msg ->
        Spacer(Modifier.height(8.dp))
        Text(
          text = msg,
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF9AA0A6)
        )
      }
    }

    Spacer(Modifier.weight(1f))

    if (showDtmf && !isRinging) {
      DtmfKeypadOverlay(onPlay = onPlayDtmf, onStop = onStopDtmf)
      Spacer(Modifier.height(14.dp))
    }

    if (isSelectAccount) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text("Select SIM Card", style = MaterialTheme.typography.titleMedium, color = primaryTextColor)
        availableSims.forEach { sim ->
          val handle = sim.phoneAccountHandle ?: return@forEach
          LiquidGlassSurface(
            cornerRadius = 18.dp,
            accentTint = Color(sim.colorArgb),
            onClick = { onSelectPhoneAccount(handle) },
            modifier = Modifier
              .widthIn(max = 360.dp)
              .fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(Icons.Default.SimCard, contentDescription = null, tint = Color(sim.colorArgb))
              Column(modifier = Modifier.weight(1f)) {
                Text(sim.displayName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(sim.carrierName, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA0A6))
              }
            }
          }
        }
        Spacer(Modifier.height(8.dp))
        StyledCallActionButton(
          config = endOverride ?: ButtonStyleConfig(id = "end_btn", heightDp = 68, shape = com.example.sonicdialer.theme.DialpadShapeStyle.CIRCLE),
          fallbackLabel = "End",
          fallbackIcon = Icons.Default.CallEnd,
          fallbackBgColor = endColor,
          fallbackContentColor = Color.White,
          lowRamMode = settings.lowRamMode,
          reduceMotion = reduceMotion,
          testTagName = "end_call_button",
          onClick = onEndCall
        )
      }
    } else if (isRinging) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
      ) {
        TextButton(onClick = onSilence) {
          Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = primaryTextColor)
          Spacer(Modifier.width(6.dp))
          Text(if (session.isRingerSilenced) "Silenced" else "Silence", color = primaryTextColor)
        }
        TextButton(onClick = onOpenSmsReply) {
          Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, tint = primaryTextColor)
          Spacer(Modifier.width(6.dp))
          Text("Reply SMS", color = primaryTextColor)
        }
        if (onPinchMinimize != null) {
          TextButton(onClick = onPinchMinimize) {
            Text("Compact", color = primaryTextColor)
          }
        }
      }
      IncomingProtectedControls(
        answerMode = settings.answerGestureMode,
        declineMode = settings.declineGestureMode,
        sensitivity = settings.gestureSensitivity,
        callColor = answerColor,
        declineColor = declineColor,
        onAnswer = onAnswer,
        onDecline = onDecline,
        answerConfig = answerBtnCfg,
        declineConfig = declineBtnCfg,
        showAcceptButton = callLayout.showAcceptButton,
        showDeclineButton = callLayout.showDeclineButton,
        rowSpacingDp = callLayout.buttonRowSpacingDp,
        lowRamMode = settings.lowRamMode,
        reduceMotion = reduceMotion
      )
    } else if (!session.areControlsVisible) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = "Call controls hidden by hardware button shortcut",
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFF9AA0A6)
        )
        StyledCallActionButton(
          config = endOverride ?: ButtonStyleConfig(id = "end_btn", heightDp = 70, shape = com.example.sonicdialer.theme.DialpadShapeStyle.CIRCLE),
          fallbackLabel = "End",
          fallbackIcon = Icons.Default.CallEnd,
          fallbackBgColor = endColor,
          fallbackContentColor = Color.White,
          lowRamMode = settings.lowRamMode,
          reduceMotion = reduceMotion,
          testTagName = "end_call_button",
          onClick = onEndCall
        )
      }
    } else {
      val hasBluetooth = (session.audioState.supportedRoutes and CallAudioState.ROUTE_BLUETOOTH) != 0
      Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
          CallGridButton(
            icon = if (session.audioState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
            label = "Mute",
            active = session.audioState.isMuted,
            onClick = onToggleMute
          )
          CallGridButton(
            icon = Icons.Default.Dialpad,
            label = "Keypad",
            active = showDtmf,
            onClick = onToggleDtmf
          )
          CallGridButton(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            label = "Speaker",
            active = session.audioState.route == CallAudioState.ROUTE_SPEAKER,
            onClick = onToggleSpeaker
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
          CallGridButton(
            icon = if (primary.state == Call.STATE_HOLDING) Icons.Default.PlayArrow else Icons.Default.Pause,
            label = if (primary.state == Call.STATE_HOLDING) "Resume" else "Hold",
            active = primary.state == Call.STATE_HOLDING,
            enabled = primary.canHold,
            onClick = onToggleHold
          )
          CallGridButton(
            icon = Icons.Default.BluetoothAudio,
            label = "Bluetooth",
            active = session.audioState.route == CallAudioState.ROUTE_BLUETOOTH,
            enabled = hasBluetooth,
            onClick = onSelectBluetooth
          )
          CallGridButton(
            icon = if (recordingState.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
            label = when {
              recordingState.isRecording -> "Stop Rec"
              !settings.callRecordingEnabled -> "Rec Off"
              else -> "Record"
            },
            active = recordingState.isRecording,
            enabled = settings.callRecordingEnabled || recordingState.isRecording,
            onClick = onToggleRecord
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
          CallGridButton(
            icon = Icons.Default.AddIcCall,
            label = "Add Call",
            active = false,
            onClick = onAddCall
          )
          if (recordingState.isRecording) {
            CallGridButton(
              icon = if (recordingState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
              label = if (recordingState.isPaused) "Resume Rec" else "Pause Rec",
              active = recordingState.isPaused,
              onClick = onTogglePauseResumeRecord
            )
          }
          if (session.calls.size >= 2) {
            CallGridButton(
              icon = Icons.AutoMirrored.Filled.CallSplit,
              label = "Swap",
              active = false,
              onClick = onSwapCalls
            )
            CallGridButton(
              icon = Icons.Default.CallMerge,
              label = "Merge",
              active = false,
              onClick = onMergeCalls
            )
          }
        }

        Spacer(Modifier.height(6.dp))
        StyledCallActionButton(
          config = endOverride ?: ButtonStyleConfig(id = "end_btn", heightDp = 70, shape = com.example.sonicdialer.theme.DialpadShapeStyle.CIRCLE),
          fallbackLabel = "End",
          fallbackIcon = Icons.Default.CallEnd,
          fallbackBgColor = endColor,
          fallbackContentColor = Color.White,
          lowRamMode = settings.lowRamMode,
          reduceMotion = reduceMotion,
          testTagName = "end_call_button",
          onClick = onEndCall
        )
      }
    }
    Spacer(Modifier.height(14.dp))
  }
}

@Composable
private fun CompactRoundIcon(
  icon: ImageVector,
  label: String,
  active: Boolean,
  activeTint: Color = Color.White,
  enabled: Boolean = true,
  onClick: () -> Unit
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      modifier = Modifier
        .size(46.dp)
        .clip(CircleShape)
        .background(
          when {
            !enabled -> Color(0xFF14161A)
            active -> activeTint
            else -> Color(0xFF1F2227)
          }
        )
        .clickable(enabled = enabled, onClick = onClick),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = when {
          !enabled -> Color(0xFF555961)
          active && activeTint == Color.White -> Color.Black
          else -> Color.White
        },
        modifier = Modifier.size(22.dp)
      )
    }
    Spacer(Modifier.height(3.dp))
    Text(label, style = MaterialTheme.typography.labelSmall, color = if (enabled) Color(0xFF9AA0A6) else Color(0xFF555961))
  }
}

@Composable
private fun CallGridButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  enabled: Boolean = true,
  onClick: () -> Unit
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    LiquidGlassSurface(
      shape = CircleShape,
      baseColor = when {
        !enabled -> Color(0xFF121417)
        active -> Color.White
        else -> Color(0xFF1C232E)
      },
      glassOpacityOverride = if (active) 0.96f else 0.72f,
      onClick = if (enabled) onClick else null,
      modifier = Modifier.size(62.dp)
    ) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = when {
            !enabled -> Color(0xFF555961)
            active -> Color.Black
            else -> Color.White
          },
          modifier = Modifier.size(26.dp)
        )
      }
    }
    Spacer(Modifier.height(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (enabled) Color(0xFFD0D4DA) else Color(0xFF555961)
    )
  }
}

@Composable
private fun DtmfKeypadOverlay(
  onPlay: (Char) -> Unit,
  onStop: () -> Unit
) {
  val rows = listOf(
    listOf('1', '2', '3'),
    listOf('4', '5', '6'),
    listOf('7', '8', '9'),
    listOf('*', '0', '#')
  )
  Column(
    modifier = Modifier
      .widthIn(max = 300.dp)
      .fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    rows.forEach { row ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        row.forEach { ch ->
          LiquidGlassSurface(
            shape = CircleShape,
            baseColor = Color(0xFF1A1D22),
            onClick = {
              onPlay(ch)
              onStop()
            },
            modifier = Modifier.size(56.dp)
          ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Text(ch.toString(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
          }
        }
      }
    }
  }
}

private fun callStateLabel(state: Int, durationSecs: Long): String {
  return when (state) {
    Call.STATE_RINGING -> "Incoming call"
    Call.STATE_NEW, Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
    Call.STATE_SELECT_PHONE_ACCOUNT -> "Choose SIM..."
    Call.STATE_HOLDING -> "On hold"
    Call.STATE_DISCONNECTING -> "Ending..."
    Call.STATE_DISCONNECTED -> "Disconnected"
    Call.STATE_ACTIVE -> PhoneNumberUtils.formatCallTimer(durationSecs)
    else -> "Call"
  }
}
