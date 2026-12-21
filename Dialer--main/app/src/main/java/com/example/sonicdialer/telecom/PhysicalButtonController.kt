package com.example.sonicdialer.telecom

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.example.sonicdialer.data.model.ButtonPressType
import com.example.sonicdialer.data.model.PhysicalButton
import com.example.sonicdialer.data.model.PhysicalButtonAction
import com.example.sonicdialer.data.model.PhysicalButtonDefaults
import com.example.sonicdialer.data.model.SonicSettings

data class PhysicalButtonEventResult(
  val button: PhysicalButton,
  val pressType: ButtonPressType,
  val action: PhysicalButtonAction,
  val executed: Boolean,
  val statusMessage: String
)

interface ButtonTimerScheduler {
  fun schedule(delayMs: Long, task: () -> Unit): Any
  fun cancel(token: Any?)
}

class MainLooperButtonTimerScheduler : ButtonTimerScheduler {
  private val handler = Handler(Looper.getMainLooper())

  override fun schedule(delayMs: Long, task: () -> Unit): Any {
    val runnable = Runnable { task() }
    handler.postDelayed(runnable, delayMs)
    return runnable
  }

  override fun cancel(token: Any?) {
    (token as? Runnable)?.let { handler.removeCallbacks(it) }
  }
}

/**
 * Lightweight, polling-free hardware button state machine for Volume Up & Volume Down.
 * Supports Single, Double, Triple, and configurable Long Press without interfering with
 * Power button, Emergency SOS, or normal volume adjustment when no call is active.
 */
class PhysicalButtonController(
  private val scheduler: ButtonTimerScheduler = MainLooperButtonTimerScheduler(),
  private val clockMs: () -> Long = { SystemClock.uptimeMillis() }
) {
  private var activeDownButton: PhysicalButton? = null
  private var longPressToken: Any? = null
  private var isLongPressTriggered: Boolean = false

  private var pendingTapButton: PhysicalButton? = null
  private var tapCount: Int = 0
  private var tapTimeoutToken: Any? = null
  private var consumedSilenceDownButton: PhysicalButton? = null

  private var lastCriticalActionTimeMs: Long = 0L

  fun handleKeyEvent(
    keyCode: Int,
    action: Int,
    repeatCount: Int,
    hasActiveCalls: Boolean,
    isIncomingRinging: Boolean,
    settings: SonicSettings,
    testMode: Boolean = false,
    onActionTriggered: (PhysicalButtonEventResult) -> Unit
  ): Boolean {
    val button = when (keyCode) {
      KeyEvent.KEYCODE_VOLUME_UP -> PhysicalButton.VOLUME_UP
      KeyEvent.KEYCODE_VOLUME_DOWN -> PhysicalButton.VOLUME_DOWN
      KeyEvent.KEYCODE_POWER -> {
        if (testMode && action == KeyEvent.ACTION_DOWN) {
          onActionTriggered(
            PhysicalButtonEventResult(
              button = PhysicalButton.POWER,
              pressType = ButtonPressType.SINGLE_PRESS,
              action = PhysicalButtonAction.NO_ACTION,
              executed = false,
              statusMessage = PhysicalButton.POWER.supportNote
            )
          )
        }
        return false
      }
      else -> return false
    }

    if (!testMode && !hasActiveCalls) {
      return false
    }

    val shouldAutoSilenceRinging = !testMode &&
      hasActiveCalls &&
      isIncomingRinging &&
      settings.silenceRingerOnButtonPress &&
      (!settings.physicalButtonsEnabled || !hasAnyApplicableAction(button, isIncomingRinging, settings))

    if (shouldAutoSilenceRinging) {
      return when (action) {
        KeyEvent.ACTION_DOWN -> {
          if (repeatCount == 0 && consumedSilenceDownButton != button) {
            consumedSilenceDownButton = button
            onActionTriggered(
              PhysicalButtonEventResult(
                button = button,
                pressType = ButtonPressType.SINGLE_PRESS,
                action = PhysicalButtonAction.SILENCE_RINGER,
                executed = true,
                statusMessage = "${button.label} silenced incoming ring & vibration"
              )
            )
          }
          true
        }
        KeyEvent.ACTION_UP -> {
          val wasConsumed = consumedSilenceDownButton == button
          if (wasConsumed) {
            consumedSilenceDownButton = null
          }
          true
        }
        else -> true
      }
    }

    if (!testMode && (!settings.physicalButtonsEnabled || !hasAnyApplicableAction(button, isIncomingRinging, settings))) {
      return false
    }

    return when (action) {
      KeyEvent.ACTION_DOWN -> {
        if (repeatCount > 0) {
          return activeDownButton == button
        }
        if (pendingTapButton != null && pendingTapButton != button) {
          flushPendingTaps(settings, isIncomingRinging, testMode, onActionTriggered)
        }
        cancelLongPressTimer()
        activeDownButton = button
        isLongPressTriggered = false

        val longAction = resolveMappedAction(button, ButtonPressType.LONG_PRESS, settings)
        val shouldDetectLong = testMode || isActionUsableForState(longAction, isIncomingRinging)
        if (shouldDetectLong) {
          val delay = settings.longPressDurationMs.coerceIn(350, 1200).toLong()
          longPressToken = scheduler.schedule(delay) {
            if (activeDownButton == button) {
              isLongPressTriggered = true
              cancelTapTimer()
              tapCount = 0
              pendingTapButton = null
              dispatchAction(button, ButtonPressType.LONG_PRESS, settings, isIncomingRinging, testMode, onActionTriggered)
            }
          }
        }
        true
      }

      KeyEvent.ACTION_UP -> {
        cancelLongPressTimer()
        if (activeDownButton != button) {
          return false
        }
        activeDownButton = null
        if (isLongPressTriggered) {
          isLongPressTriggered = false
          return true
        }

        cancelTapTimer()
        if (pendingTapButton != button) {
          tapCount = 0
        }
        pendingTapButton = button
        tapCount = (tapCount + 1).coerceAtMost(3)

        val maxConfiguredTaps = maxTapDepth(button, isIncomingRinging, settings, testMode)
        if (tapCount >= maxConfiguredTaps) {
          flushPendingTaps(settings, isIncomingRinging, testMode, onActionTriggered)
        } else {
          tapTimeoutToken = scheduler.schedule(MULTI_TAP_WINDOW_MS) {
            flushPendingTaps(settings, isIncomingRinging, testMode, onActionTriggered)
          }
        }
        true
      }

      else -> false
    }
  }

  fun reset() {
    cancelLongPressTimer()
    cancelTapTimer()
    activeDownButton = null
    pendingTapButton = null
    tapCount = 0
    isLongPressTriggered = false
    consumedSilenceDownButton = null
  }

  private fun flushPendingTaps(
    settings: SonicSettings,
    isIncomingRinging: Boolean,
    testMode: Boolean,
    onActionTriggered: (PhysicalButtonEventResult) -> Unit
  ) {
    cancelTapTimer()
    val button = pendingTapButton ?: return
    val count = tapCount
    pendingTapButton = null
    tapCount = 0
    val pressType = when (count) {
      1 -> ButtonPressType.SINGLE_PRESS
      2 -> ButtonPressType.DOUBLE_PRESS
      else -> ButtonPressType.TRIPLE_PRESS
    }
    dispatchAction(button, pressType, settings, isIncomingRinging, testMode, onActionTriggered)
  }

  private fun dispatchAction(
    button: PhysicalButton,
    pressType: ButtonPressType,
    settings: SonicSettings,
    isIncomingRinging: Boolean,
    testMode: Boolean,
    onActionTriggered: (PhysicalButtonEventResult) -> Unit
  ) {
    val action = resolveMappedAction(button, pressType, settings)
    val now = clockMs()
    val isCritical = action in CRITICAL_CALL_ACTIONS
    if (!testMode && isCritical && (now - lastCriticalActionTimeMs) < CRITICAL_ACTION_COOLDOWN_MS) {
      return
    }
    val executed = if (testMode) {
      action != PhysicalButtonAction.NO_ACTION && action != PhysicalButtonAction.RESTORE_DEFAULT_BEHAVIOR
    } else {
      isActionUsableForState(action, isIncomingRinging)
    }
    if (!testMode && executed && isCritical) {
      lastCriticalActionTimeMs = now
    }
    val msg = "${button.label} (${pressType.label}) -> ${action.label}"
    onActionTriggered(
      PhysicalButtonEventResult(
        button = button,
        pressType = pressType,
        action = action,
        executed = executed,
        statusMessage = msg
      )
    )
  }

  private fun maxTapDepth(
    button: PhysicalButton,
    isIncomingRinging: Boolean,
    settings: SonicSettings,
    testMode: Boolean
  ): Int {
    val tripleAction = resolveMappedAction(button, ButtonPressType.TRIPLE_PRESS, settings)
    val doubleAction = resolveMappedAction(button, ButtonPressType.DOUBLE_PRESS, settings)
    return when {
      testMode -> 3
      isActionUsableForState(tripleAction, isIncomingRinging) -> 3
      isActionUsableForState(doubleAction, isIncomingRinging) -> 2
      else -> 1
    }
  }

  private fun hasAnyApplicableAction(
    button: PhysicalButton,
    isIncomingRinging: Boolean,
    settings: SonicSettings
  ): Boolean {
    return ButtonPressType.entries.any { pressType ->
      val action = resolveMappedAction(button, pressType, settings)
      isActionUsableForState(action, isIncomingRinging)
    }
  }

  private fun cancelLongPressTimer() {
    scheduler.cancel(longPressToken)
    longPressToken = null
  }

  private fun cancelTapTimer() {
    scheduler.cancel(tapTimeoutToken)
    tapTimeoutToken = null
  }

  companion object {
    const val MULTI_TAP_WINDOW_MS = 320L
    const val CRITICAL_ACTION_COOLDOWN_MS = 500L

    private val CRITICAL_CALL_ACTIONS = setOf(
      PhysicalButtonAction.ANSWER_CALL,
      PhysicalButtonAction.DECLINE_CALL,
      PhysicalButtonAction.END_CALL,
      PhysicalButtonAction.REJECT_WITH_SMS
    )

    fun resolveMappedAction(
      button: PhysicalButton,
      pressType: ButtonPressType,
      settings: SonicSettings
    ): PhysicalButtonAction {
      if (!button.isSupportedByAndroid) return PhysicalButtonAction.NO_ACTION
      val key = PhysicalButtonDefaults.mappingKey(button, pressType)
      return settings.physicalButtonMappings[key] ?: PhysicalButtonAction.NO_ACTION
    }

    fun isActionUsableForState(action: PhysicalButtonAction, isIncomingRinging: Boolean): Boolean {
      return when (action) {
        PhysicalButtonAction.NO_ACTION,
        PhysicalButtonAction.RESTORE_DEFAULT_BEHAVIOR -> false
        PhysicalButtonAction.ANSWER_CALL,
        PhysicalButtonAction.DECLINE_CALL,
        PhysicalButtonAction.REJECT_WITH_SMS,
        PhysicalButtonAction.SILENCE_RINGER -> isIncomingRinging
        PhysicalButtonAction.END_CALL,
        PhysicalButtonAction.TOGGLE_MUTE,
        PhysicalButtonAction.TOGGLE_SPEAKER,
        PhysicalButtonAction.OPEN_DIALPAD -> !isIncomingRinging
        PhysicalButtonAction.OPEN_FULL_CALL_SCREEN,
        PhysicalButtonAction.EXPAND_DYNAMIC_ISLAND,
        PhysicalButtonAction.COLLAPSE_DYNAMIC_ISLAND,
        PhysicalButtonAction.TOGGLE_CALL_INTERFACE,
        PhysicalButtonAction.TOGGLE_CALL_CONTROLS -> true
      }
    }
  }
}
