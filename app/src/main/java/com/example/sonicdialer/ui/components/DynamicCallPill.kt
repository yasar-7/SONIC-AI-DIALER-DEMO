package com.example.sonicdialer.ui.components

import android.telecom.Call
import android.telecom.CallAudioState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.telecom.CallSessionState
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

/**
 * Liquid Glass Dynamic Island active call pill with drag-to-dustbin visual dismissal.
 * Visual dismissal hides ONLY the pill; the active call and persistent notification stay alive.
 */
@Composable
fun DynamicCallPill(
  session: CallSessionState,
  onOpenCallScreen: () -> Unit,
  onToggleMute: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onEndCall: () -> Unit,
  onAnswer: () -> Unit = {},
  onDecline: () -> Unit = {},
  desiredExpanded: Boolean? = null,
  onExpandedChanged: ((Boolean) -> Unit)? = null,
  onDragStateChanged: ((dragging: Boolean, dragDeltaY: Float) -> Unit)? = null,
  onDismissToDustbin: (() -> Unit)? = null,
  onLongPressCustomize: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val primary = session.primaryCall ?: return
  val sonic = LocalSonicColors.current
  val themeCfg = sonic.themeConfig
  val resolvedIsland = remember(themeCfg) { themeCfg.resolveForScreen(ThemeTargetScreen.DYNAMIC_ISLAND) }
  val isRinging = primary.state == Call.STATE_RINGING
  val defaultExpanded = !sonic.settings.dynamicIslandCompactDefault
  var expanded by remember(primary.callId) {
    mutableStateOf(desiredExpanded ?: defaultExpanded)
  }

  LaunchedEffect(desiredExpanded) {
    if (desiredExpanded != null) {
      expanded = desiredExpanded
    }
  }

  var dragOffsetX by remember(primary.callId) { mutableFloatStateOf(0f) }
  var dragOffsetY by remember(primary.callId) { mutableFloatStateOf(0f) }

  val pillBg = Color(resolvedIsland.surfaceColorArgb)
  val pillAccent = Color(resolvedIsland.accentColorArgb)
  val pillCorner = themeCfg.dynamicIslandCornerRadiusDp.coerceIn(14, 36).dp
  val pillShape = RoundedCornerShape(pillCorner)

  val callerLabel = primary.identity.displayName?.takeIf { it.isNotBlank() } ?: primary.number
  val statusLabel = when (primary.state) {
    Call.STATE_RINGING -> "Incoming call"
    Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW -> "Calling..."
    Call.STATE_SELECT_PHONE_ACCOUNT -> "Select SIM"
    Call.STATE_HOLDING -> "On hold"
    Call.STATE_DISCONNECTING -> "Ending..."
    Call.STATE_ACTIVE -> PhoneNumberUtils.formatCallTimer(session.activeDurationSeconds)
    else -> "Active"
  }

  val dragModifier = if (!isRinging && onDismissToDustbin != null) {
    Modifier.pointerInput(primary.callId) {
      detectDragGestures(
        onDragStart = {
          onDragStateChanged?.invoke(true, dragOffsetY)
        },
        onDrag = { change, dragAmount ->
          change.consume()
          dragOffsetX = (dragOffsetX + dragAmount.x).coerceIn(-180f, 180f)
          dragOffsetY = (dragOffsetY + dragAmount.y).coerceIn(-60f, 420f)
          onDragStateChanged?.invoke(true, dragOffsetY)
        },
        onDragEnd = {
          val shouldDismiss = dragOffsetY >= 190f
          onDragStateChanged?.invoke(false, 0f)
          dragOffsetX = 0f
          dragOffsetY = 0f
          if (shouldDismiss) {
            onDismissToDustbin()
          }
        },
        onDragCancel = {
          onDragStateChanged?.invoke(false, 0f)
          dragOffsetX = 0f
          dragOffsetY = 0f
        }
      )
    }
  } else {
    Modifier
  }

  LiquidGlassSurface(
    shape = pillShape,
    baseColor = pillBg,
    accentTint = pillAccent,
    glassOpacityOverride = themeCfg.dynamicIslandAlpha.coerceIn(0.45f, 0.96f),
    onLongPressCustomize = onLongPressCustomize,
    modifier = modifier
      .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) }
      .widthIn(max = 560.dp)
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp)
      .then(dragModifier)
      .testTag("dynamic_call_pill")
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onOpenCallScreen),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(pillAccent.copy(alpha = 0.20f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.PhoneInTalk,
            contentDescription = "Call indicator",
            tint = pillAccent,
            modifier = Modifier.size(18.dp)
          )
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isRinging) Color(0xFFFFB300) else pillAccent)
            )
            Text(
              text = callerLabel,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Text(
            text = buildString {
              append(statusLabel)
              primary.simLabel?.let { append(" • $it") }
              if (!isRinging && session.audioState.isMuted) append(" • Muted")
            },
            style = MaterialTheme.typography.labelSmall,
            color = pillAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (isRinging) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(sonic.declineRed)
              .clickable(onClick = onDecline)
              .testTag("dynamic_pill_decline_btn"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.CallEnd,
              contentDescription = "Decline Call",
              tint = Color.White,
              modifier = Modifier.size(18.dp)
            )
          }
          Spacer(Modifier.width(8.dp))
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(sonic.callGreen)
              .clickable(onClick = onAnswer)
              .testTag("dynamic_pill_answer_btn"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Call,
              contentDescription = "Answer Call",
              tint = Color.Black,
              modifier = Modifier.size(18.dp)
            )
          }
        } else {
          IconButton(
            onClick = {
              val next = !expanded
              expanded = next
              onExpandedChanged?.invoke(next)
            },
            modifier = Modifier
              .size(48.dp)
              .testTag("dynamic_pill_expand_btn")
          ) {
            Icon(
              imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = if (expanded) "Collapse call pill" else "Expand call pill",
              tint = Color(0xFFD0D8E4)
            )
          }

          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(sonic.declineRed)
              .clickable(onClick = onEndCall)
              .testTag("dynamic_pill_end_btn"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.CallEnd,
              contentDescription = "End Call",
              tint = Color.White,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      AnimatedVisibility(visible = expanded && !isRinging) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillQuickAction(
            icon = if (session.audioState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
            label = if (session.audioState.isMuted) "Unmute" else "Mute",
            active = session.audioState.isMuted,
            onClick = onToggleMute
          )
          PillQuickAction(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            label = "Speaker",
            active = session.audioState.route == CallAudioState.ROUTE_SPEAKER,
            onClick = onToggleSpeaker
          )
          PillQuickAction(
            icon = Icons.Default.OpenInFull,
            label = "Call Screen",
            active = false,
            onClick = onOpenCallScreen
          )
        }
      }
    }
  }
}

@Composable
private fun PillQuickAction(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(18.dp))
      .background(if (active) Color.White else Color.White.copy(alpha = 0.10f))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) Color.Black else Color.White,
      modifier = Modifier.size(16.dp)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (active) Color.Black else Color.White
    )
  }
}
