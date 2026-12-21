package com.example.sonicdialer.sonicdialer.ui.call

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.model.AnswerGestureMode
import com.example.sonicdialer.data.model.DeclineGestureMode
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.ui.components.StyledCallActionButton
import com.example.sonicdialer.ui.components.StyledImageFillLayer
import com.example.sonicdialer.ui.components.buttonShapeFor
import com.example.sonicdialer.ui.components.resolveButtonIcon
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

object AccidentalTouchMath {
  fun isSwipeThresholdMet(
    dragDistancePx: Float,
    availableTravelPx: Float,
    sensitivity: Float
  ): Boolean {
    if (availableTravelPx <= 0f) return false
    val clampedSensitivity = sensitivity.coerceIn(0.45f, 0.95f)
    return abs(dragDistancePx) >= availableTravelPx * clampedSensitivity
  }

  fun holdRequiredMillis(sensitivity: Float): Long {
    // Higher threshold => slightly longer hold to prevent accidental gaming touches (450ms..900ms)
    return (350L + (sensitivity.coerceIn(0.45f, 0.95f) * 550f)).toLong()
  }
}

@Composable
fun ProtectedSwipeSlider(
  label: String,
  isAnswer: Boolean,
  accentColor: Color,
  sensitivity: Float,
  onTrigger: () -> Unit,
  modifier: Modifier = Modifier,
  buttonConfig: ButtonStyleConfig? = null,
  lowRamMode: Boolean = false
) {
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  val resolvedColor = buttonConfig?.bgColorArgb?.let { Color(it) } ?: accentColor
  val textColor = buttonConfig?.textColorArgb?.let { Color(it) } ?: resolvedColor
  val displayLabel = buttonConfig?.labelText?.takeIf { it.isNotBlank() }?.let {
    if (isAnswer) "Swipe right: $it" else "Swipe left: $it"
  } ?: label
  val borderColor = buttonConfig?.borderColorArgb?.let { Color(it) } ?: resolvedColor.copy(alpha = 0.45f)
  val borderWidth = (buttonConfig?.borderWidthDp ?: 1f).coerceIn(0.5f, 4f).dp
  val iconVec = resolveButtonIcon(
    buttonConfig?.iconName ?: if (isAnswer) "call" else "call_end",
    if (isAnswer) Icons.Default.Call else Icons.Default.CallEnd
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(60.dp)
      .clip(RoundedCornerShape(50))
      .background(resolvedColor.copy(alpha = 0.16f))
      .border(borderWidth, borderColor, RoundedCornerShape(50))
      .testTag(if (isAnswer) "swipe_answer_track" else "swipe_decline_track")
  ) {
    val density = LocalDensity.current
    val knobSizePx = with(density) { 52.dp.toPx() }
    val innerPadPx = with(density) { 4.dp.toPx() }
    val maxTravelPx = (with(density) { maxWidth.toPx() } - knobSizePx - innerPadPx * 2f).coerceAtLeast(1f)

    if (buttonConfig?.bgImage?.hasImage == true) {
      StyledImageFillLayer(
        transform = buttonConfig.bgImage,
        lowRamMode = lowRamMode,
        modifier = Modifier.matchParentSize()
      )
    }

    Text(
      text = displayLabel,
      style = MaterialTheme.typography.labelLarge,
      fontSize = (buttonConfig?.fontSizeSp ?: 14f).sp,
      fontWeight = if (buttonConfig?.fontWeightBold != false) FontWeight.SemiBold else FontWeight.Medium,
      color = textColor,
      modifier = Modifier.align(Alignment.Center)
    )

    val restingOffset = if (isAnswer) 0f else maxTravelPx
    val currentX = (restingOffset + dragOffsetPx).coerceIn(0f, maxTravelPx)

    Box(
      modifier = Modifier
        .padding(4.dp)
        .offset { IntOffset(currentX.roundToInt(), 0) }
        .size(52.dp)
        .clip(buttonConfig?.let { buttonShapeFor(it) } ?: CircleShape)
        .background(resolvedColor)
        .pointerInput(maxTravelPx, sensitivity, isAnswer) {
          detectHorizontalDragGestures(
            onDragEnd = {
              val validDirection = if (isAnswer) dragOffsetPx > 0f else dragOffsetPx < 0f
              if (validDirection && AccidentalTouchMath.isSwipeThresholdMet(dragOffsetPx, maxTravelPx, sensitivity)) {
                onTrigger()
              }
              dragOffsetPx = 0f
            },
            onDragCancel = { dragOffsetPx = 0f },
            onHorizontalDrag = { _, dragAmount ->
              val raw = dragOffsetPx + dragAmount
              dragOffsetPx = if (isAnswer) {
                raw.coerceIn(0f, maxTravelPx)
              } else {
                raw.coerceIn(-maxTravelPx, 0f)
              }
            }
          )
        },
      contentAlignment = Alignment.Center
    ) {
      if (buttonConfig?.bgImage?.hasImage == true) {
        StyledImageFillLayer(
          transform = buttonConfig.bgImage,
          lowRamMode = lowRamMode,
          modifier = Modifier.fillMaxSize()
        )
      }
      if (buttonConfig?.iconVisible != false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = iconVec,
            contentDescription = displayLabel,
            tint = if (isAnswer) Color.Black else Color.White,
            modifier = Modifier.size((buttonConfig?.iconSizeDp ?: 20).coerceIn(14, 28).dp)
          )
          Icon(
            imageVector = if (isAnswer) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = if (isAnswer) Color.Black else Color.White,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}

@Composable
fun PressAndHoldActionButton(
  label: String,
  isAnswer: Boolean,
  accentColor: Color,
  sensitivity: Float,
  onTrigger: () -> Unit,
  modifier: Modifier = Modifier,
  buttonConfig: ButtonStyleConfig? = null,
  lowRamMode: Boolean = false
) {
  var isHolding by remember { mutableStateOf(false) }
  var progress by remember { mutableFloatStateOf(0f) }
  val requiredMs = remember(sensitivity) { AccidentalTouchMath.holdRequiredMillis(sensitivity) }
  val resolvedAccent = buttonConfig?.bgColorArgb?.let { Color(it) } ?: accentColor
  val btnShape = buttonConfig?.let { buttonShapeFor(it) } ?: CircleShape
  val iconVec = resolveButtonIcon(
    buttonConfig?.iconName ?: if (isAnswer) "call" else "call_end",
    if (isAnswer) Icons.Default.Call else Icons.Default.CallEnd
  )

  LaunchedEffect(isHolding) {
    if (!isHolding) {
      progress = 0f
      return@LaunchedEffect
    }
    val stepMs = 25L
    var elapsed = 0L
    while (isHolding && elapsed < requiredMs) {
      delay(stepMs)
      elapsed += stepMs
      progress = (elapsed.toFloat() / requiredMs.toFloat()).coerceIn(0f, 1f)
    }
    if (isHolding && elapsed >= requiredMs) {
      isHolding = false
      progress = 0f
      onTrigger()
    }
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .testTag(if (isAnswer) "hold_answer_button" else "hold_decline_button")
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(68.dp)
        .clip(CircleShape)
        .background(resolvedAccent.copy(alpha = 0.18f))
        .pointerInput(Unit) {
          detectTapGestures(
            onPress = {
              isHolding = true
              tryAwaitRelease()
              isHolding = false
            }
          )
        }
    ) {
      if (progress > 0f) {
        CircularProgressIndicator(
          progress = { progress },
          color = resolvedAccent,
          strokeWidth = 4.dp,
          modifier = Modifier.size(66.dp)
        )
      }
      Box(
        modifier = Modifier
          .size(54.dp)
          .clip(btnShape)
          .background(resolvedAccent)
          .border(
            width = (buttonConfig?.borderWidthDp ?: 1.2f).dp,
            color = buttonConfig?.borderColorArgb?.let { Color(it) } ?: Color.White.copy(alpha = 0.35f),
            shape = btnShape
          ),
        contentAlignment = Alignment.Center
      ) {
        if (buttonConfig?.bgImage?.hasImage == true) {
          StyledImageFillLayer(
            transform = buttonConfig.bgImage,
            lowRamMode = lowRamMode,
            modifier = Modifier.fillMaxSize()
          )
        }
        if (buttonConfig?.iconVisible != false) {
          Icon(
            imageVector = iconVec,
            contentDescription = buttonConfig?.labelText?.ifBlank { label } ?: label,
            tint = buttonConfig?.textColorArgb?.let { Color(it) } ?: if (isAnswer) Color.Black else Color.White,
            modifier = Modifier.size((buttonConfig?.iconSizeDp ?: 24).coerceIn(14, 34).dp)
          )
        }
      }
    }
    Spacer(Modifier.height(4.dp))
    Text(
      text = if (isHolding) "Keep holding..." else "Hold: ${buttonConfig?.labelText?.ifBlank { label } ?: label}",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
fun ConfirmTapActionButton(
  label: String,
  isAnswer: Boolean,
  accentColor: Color,
  onTrigger: () -> Unit,
  modifier: Modifier = Modifier,
  buttonConfig: ButtonStyleConfig? = null,
  lowRamMode: Boolean = false,
  reduceMotion: Boolean = false
) {
  var armed by remember { mutableStateOf(false) }

  LaunchedEffect(armed) {
    if (armed) {
      delay(2500L)
      armed = false
    }
  }

  val resolvedConfig = (buttonConfig ?: ButtonStyleConfig(id = if (isAnswer) "answer_btn" else "decline_btn")).copy(
    labelText = if (armed) "Tap Again!" else buttonConfig?.labelText?.ifBlank { label } ?: label
  )

  StyledCallActionButton(
    config = resolvedConfig,
    fallbackLabel = label,
    fallbackIcon = if (isAnswer) Icons.Default.Call else Icons.Default.CallEnd,
    fallbackBgColor = if (armed) accentColor else accentColor.copy(alpha = 0.88f),
    fallbackContentColor = if (isAnswer) Color.Black else Color.White,
    lowRamMode = lowRamMode,
    reduceMotion = reduceMotion,
    isArmed = armed,
    testTagName = if (isAnswer) "confirm_answer_button" else "confirm_decline_button",
    onClick = {
      if (armed) {
        armed = false
        onTrigger()
      } else {
        armed = true
      }
    },
    modifier = modifier
  )
}

@Composable
fun IncomingProtectedControls(
  answerMode: AnswerGestureMode,
  declineMode: DeclineGestureMode,
  sensitivity: Float,
  callColor: Color,
  declineColor: Color,
  onAnswer: () -> Unit,
  onDecline: () -> Unit,
  modifier: Modifier = Modifier,
  answerConfig: ButtonStyleConfig? = null,
  declineConfig: ButtonStyleConfig? = null,
  showAcceptButton: Boolean = true,
  showDeclineButton: Boolean = true,
  rowSpacingDp: Int = 24,
  lowRamMode: Boolean = false,
  reduceMotion: Boolean = false
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    if (answerMode == AnswerGestureMode.SWIPE && declineMode == DeclineGestureMode.SWIPE) {
      if (showAcceptButton) {
        ProtectedSwipeSlider(
          label = "Swipe right to Answer",
          isAnswer = true,
          accentColor = callColor,
          sensitivity = sensitivity,
          onTrigger = onAnswer,
          buttonConfig = answerConfig,
          lowRamMode = lowRamMode
        )
      }
      if (showAcceptButton && showDeclineButton) {
        Spacer(Modifier.height(4.dp))
      }
      if (showDeclineButton) {
        ProtectedSwipeSlider(
          label = "Swipe left to Decline",
          isAnswer = false,
          accentColor = declineColor,
          sensitivity = sensitivity,
          onTrigger = onDecline,
          buttonConfig = declineConfig,
          lowRamMode = lowRamMode
        )
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (showDeclineButton) {
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            when (declineMode) {
              DeclineGestureMode.PRESS_AND_HOLD -> PressAndHoldActionButton(
                label = "Decline",
                isAnswer = false,
                accentColor = declineColor,
                sensitivity = sensitivity,
                onTrigger = onDecline,
                buttonConfig = declineConfig,
                lowRamMode = lowRamMode
              )
              DeclineGestureMode.TAP_CONFIRM, DeclineGestureMode.SWIPE -> ConfirmTapActionButton(
                label = "Decline",
                isAnswer = false,
                accentColor = declineColor,
                onTrigger = onDecline,
                buttonConfig = declineConfig,
                lowRamMode = lowRamMode,
                reduceMotion = reduceMotion
              )
            }
          }
        }
        if (showAcceptButton && showDeclineButton) {
          Spacer(Modifier.width(rowSpacingDp.coerceIn(8, 56).dp))
        }
        if (showAcceptButton) {
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            when (answerMode) {
              AnswerGestureMode.PRESS_AND_HOLD -> PressAndHoldActionButton(
                label = "Answer",
                isAnswer = true,
                accentColor = callColor,
                sensitivity = sensitivity,
                onTrigger = onAnswer,
                buttonConfig = answerConfig,
                lowRamMode = lowRamMode
              )
              AnswerGestureMode.DOUBLE_CONFIRM, AnswerGestureMode.SWIPE -> ConfirmTapActionButton(
                label = "Answer",
                isAnswer = true,
                accentColor = callColor,
                onTrigger = onAnswer,
                buttonConfig = answerConfig,
                lowRamMode = lowRamMode,
                reduceMotion = reduceMotion
              )
            }
          }
        }
      }
    }
  }
}
