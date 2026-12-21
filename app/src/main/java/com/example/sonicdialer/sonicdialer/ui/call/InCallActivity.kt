package com.example.sonicdialer.sonicdialer.ui.call

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.telecom.CallProximityController
import com.example.sonicdialer.telecom.PhysicalButtonController
import com.example.ui.theme.SonicDialerTheme

class InCallActivity : ComponentActivity() {

  private val physicalButtonController = PhysicalButtonController()
  private lateinit var proximityController: CallProximityController

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    configureLockscreenAndWake()
    proximityController = CallProximityController(this)

    val app = application as SonicDialerApplication
    val callManager = app.container.callManager
    val prefsRepo = app.container.preferencesRepository
    val simRepo = app.container.simRepository
    val themeManager = app.container.themeManager

    if (intent?.action == ACTION_OPEN_FROM_NOTIFICATION) {
      callManager.restoreDynamicIsland()
      callManager.setPinchMinimized(false)
    }
    callManager.reconcileActiveCalls()
    if (!callManager.sessionState.value.hasCalls) {
      finishImmediately()
      return
    }

    setContent {
      val settings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = callManager.currentSettings)
      val activeTheme by themeManager.activeTheme.collectAsStateWithLifecycle()
      val customFonts by app.container.fontEngine.observeCustomFonts.collectAsStateWithLifecycle(initialValue = emptyList())
      val session by callManager.sessionState.collectAsStateWithLifecycle()
      val recordingState by callManager.recordingManager.state.collectAsStateWithLifecycle()
      val isProximityNear by proximityController.isNear.collectAsStateWithLifecycle()
      val sims = remember(settings) { simRepo.getActiveSims(settings) }
      val isLocked = remember(session.primaryCall?.callId) {
        (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true
      }

      val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
      ) { granted ->
        if (granted) {
          callManager.toggleRecording(settings.recordingQuality)
        }
      }

      LaunchedEffect(session.hasCalls) {
        if (!session.hasCalls) {
          proximityController.release()
          finishImmediately()
        }
      }

      // Engage Proximity Sensor + PROXIMITY_SCREEN_OFF_WAKE_LOCK only during active/dialing earpiece calls
      LaunchedEffect(
        session.hasCalls,
        session.isIncomingRinging,
        session.audioState.route,
        session.primaryCall?.state
      ) {
        val primaryState = session.primaryCall?.state
        val hasActiveOrDialing = session.hasCalls &&
          primaryState != Call.STATE_DISCONNECTED &&
          primaryState != Call.STATE_DISCONNECTING &&
          primaryState != Call.STATE_SELECT_PHONE_ACCOUNT
        val incomingOnly = session.isIncomingRinging &&
          session.calls.all { it.state == Call.STATE_RINGING }
        proximityController.updateState(
          hasActiveOrDialingCall = hasActiveOrDialing,
          isIncomingRingingOnly = incomingOnly,
          audioRoute = session.audioState.route,
          isForegroundCallUi = true
        )
      }

      SonicDialerTheme(
        settings = settings,
        themeConfig = activeTheme,
        customFonts = customFonts,
        fontEngine = app.container.fontEngine
      ) {
        if (session.hasCalls) {
          InCallScreen(
            session = session,
            recordingState = recordingState,
            settings = settings,
            availableSims = sims,
            forceFullScreen = isLocked,
            isProximityNear = isProximityNear,
            onPresentationChanged = { fullScreen ->
              updateWindowBackground(fullScreen || isLocked)
            },
            onAnswer = { callManager.answerActiveRinging() },
            onDecline = { sms -> callManager.rejectActiveRinging(sms) },
            onSilence = { callManager.silenceRinger() },
            onEndCall = { callManager.disconnectPrimary() },
            onSelectPhoneAccount = { handle -> callManager.selectPhoneAccount(handle) },
            onToggleMute = { callManager.toggleMute() },
            onToggleSpeaker = { callManager.toggleSpeaker() },
            onSelectBluetooth = { callManager.setAudioRoute(CallAudioState.ROUTE_BLUETOOTH) },
            onToggleHold = { callManager.toggleHold() },
            onSwapCalls = { callManager.swapCalls() },
            onMergeCalls = { callManager.mergeCalls() },
            onAddCall = {
              callManager.markUserMinimizedCallUi(true)
              startActivity(
                Intent(this@InCallActivity, MainActivity::class.java).apply {
                  putExtra(MainActivity.EXTRA_ADD_CALL_MODE, true)
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
              )
            },
            onToggleRecord = {
              val hasPerm = ContextCompat.checkSelfPermission(
                this@InCallActivity, Manifest.permission.RECORD_AUDIO
              ) == PackageManager.PERMISSION_GRANTED
              if (hasPerm) {
                callManager.toggleRecording(settings.recordingQuality)
              } else {
                recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            },
            onTogglePauseResumeRecord = {
              callManager.toggleRecordingPauseResume()
            },
            onPlayDtmf = { ch -> callManager.playDtmf(ch) },
            onStopDtmf = { callManager.stopDtmf() },
            onReturnToGame = {
              callManager.markUserMinimizedCallUi(true)
              moveTaskToBack(true)
            },
            onToggleDialpad = { visible -> callManager.setDialpadVisible(visible) },
            onUiExpandedChanged = { expanded ->
              callManager.setUiModeOverride(
                if (expanded) CallDisplayMode.FULL_SCREEN else CallDisplayMode.DYNAMIC_ISLAND
              )
            },
            onSetPinchMinimized = { minimized -> callManager.setPinchMinimized(minimized) },
            onDismissToDustbin = { callManager.dismissDynamicIslandVisually() }
          )
        }
      }
    }
  }

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val callManager = (application as? SonicDialerApplication)?.container?.callManager
    if (callManager != null) {
      val session = callManager.sessionState.value
      val settings = callManager.currentSettings
      if (event.action == KeyEvent.ACTION_DOWN &&
        session.isIncomingRinging &&
        (settings.silenceRingerOnButtonPress || settings.silenceRingerOnScreenOff) &&
        (event.keyCode == KeyEvent.KEYCODE_POWER ||
          event.keyCode == KeyEvent.KEYCODE_SLEEP ||
          event.keyCode == KeyEvent.KEYCODE_HEADSETHOOK)
      ) {
        callManager.silenceRinger()
      }
      val consumed = physicalButtonController.handleKeyEvent(
        keyCode = event.keyCode,
        action = event.action,
        repeatCount = event.repeatCount,
        hasActiveCalls = session.hasCalls,
        isIncomingRinging = session.isIncomingRinging,
        settings = settings,
        testMode = false
      ) { result ->
        if (result.executed) {
          callManager.executePhysicalButtonAction(result.action, callManager.currentSettings)
        }
      }
      if (consumed) return true
    }
    return super.dispatchKeyEvent(event)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.action == ACTION_OPEN_FROM_NOTIFICATION) {
      (application as? SonicDialerApplication)?.container?.callManager?.apply {
        restoreDynamicIsland()
        setPinchMinimized(false)
      }
    }
  }

  override fun onResume() {
    super.onResume()
    val callManager = (application as? SonicDialerApplication)?.container?.callManager
    callManager?.reconcileActiveCalls()
    callManager?.setInCallActivityForeground(true)
    if (callManager != null) {
      val session = callManager.sessionState.value
      if (!session.hasCalls) {
        proximityController.release()
        finishImmediately()
      } else {
        val primaryState = session.primaryCall?.state
        val activeOrDialing = primaryState != Call.STATE_DISCONNECTED &&
          primaryState != Call.STATE_DISCONNECTING &&
          primaryState != Call.STATE_SELECT_PHONE_ACCOUNT
        val incomingOnly = session.isIncomingRinging &&
          session.calls.all { it.state == Call.STATE_RINGING }
        proximityController.updateState(activeOrDialing, incomingOnly, session.audioState.route, true)
      }
    }
  }

  override fun onPause() {
    super.onPause()
    proximityController.release()
    (application as? SonicDialerApplication)?.container?.callManager?.setInCallActivityForeground(false)
  }

  override fun onDestroy() {
    proximityController.release()
    physicalButtonController.reset()
    (application as? SonicDialerApplication)?.container?.callManager?.setInCallActivityForeground(false)
    super.onDestroy()
  }

  private fun updateWindowBackground(opaqueBlack: Boolean) {
    window.setBackgroundDrawable(
      ColorDrawable(if (opaqueBlack) Color.BLACK else Color.TRANSPARENT)
    )
  }

  private fun finishImmediately() {
    finish()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
      @Suppress("DEPRECATION")
      overridePendingTransition(0, 0)
    }
  }

  private fun configureLockscreenAndWake() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
          WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
      )
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  }

  companion object {
    const val ACTION_OPEN_FROM_NOTIFICATION = "com.example.sonicdialer.ACTION_OPEN_FROM_NOTIFICATION"
  }
}
