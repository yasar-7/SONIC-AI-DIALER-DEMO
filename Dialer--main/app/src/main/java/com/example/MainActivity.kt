package com.example

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.telecom.CallNotificationHelper
import com.example.sonicdialer.telecom.PhysicalButtonController
import com.example.sonicdialer.ui.SonicDialerApp
import com.example.sonicdialer.ui.viewmodel.DialerViewModel

class MainActivity : ComponentActivity() {

  private val dialerViewModel: DialerViewModel by viewModels()
  private val physicalButtonController = PhysicalButtonController()
  private var skipSplashOnStart: Boolean = false
  private var openedForAddCall: Boolean = false
  private var fromLauncherMain: Boolean = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingIntent(intent)
    setContent {
      SonicDialerApp(
        viewModel = dialerViewModel,
        skipSplash = skipSplashOnStart
      )
    }
  }

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val inTestMode = dialerViewModel.isPhysicalButtonTestActive.value
    val callManager = (application as? SonicDialerApplication)?.container?.callManager
    if (callManager != null) {
      val session = callManager.sessionState.value
      val settings = callManager.currentSettings
      if (!inTestMode &&
        event.action == KeyEvent.ACTION_DOWN &&
        session.isIncomingRinging &&
        (settings.silenceRingerOnButtonPress || settings.silenceRingerOnScreenOff) &&
        (event.keyCode == KeyEvent.KEYCODE_POWER ||
          event.keyCode == KeyEvent.KEYCODE_SLEEP ||
          event.keyCode == KeyEvent.KEYCODE_HEADSETHOOK)
      ) {
        callManager.silenceRinger()
      }
      if (inTestMode || session.hasCalls) {
        val consumed = physicalButtonController.handleKeyEvent(
          keyCode = event.keyCode,
          action = event.action,
          repeatCount = event.repeatCount,
          hasActiveCalls = session.hasCalls,
          isIncomingRinging = session.isIncomingRinging,
          settings = settings,
          testMode = inTestMode
        ) { result ->
          if (inTestMode) {
            dialerViewModel.reportButtonTestResult(result)
          } else if (result.executed) {
            callManager.executePhysicalButtonAction(result.action, callManager.currentSettings)
          }
        }
        if (consumed) return true
      }
    }
    return super.dispatchKeyEvent(event)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingIntent(intent)
  }

  override fun onStart() {
    super.onStart()
    isForeground = true
  }

  override fun onResume() {
    super.onResume()
    dialerViewModel.refreshSystemData()
    val callManager = (application as? SonicDialerApplication)?.container?.callManager
    callManager?.reconcileActiveCalls()
    if (!openedForAddCall && callManager?.shouldAutoOpenCallUiOnLauncherReopen(fromLauncherMain) == true) {
      callManager.openInCallScreen()
    }
    openedForAddCall = false
    fromLauncherMain = false
  }

  override fun onStop() {
    isForeground = false
    super.onStop()
  }

  override fun onDestroy() {
    physicalButtonController.reset()
    super.onDestroy()
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent == null) return
    openedForAddCall = intent.getBooleanExtra(EXTRA_ADD_CALL_MODE, false)
    fromLauncherMain = intent.action == Intent.ACTION_MAIN && !openedForAddCall
    when (intent.action) {
      Intent.ACTION_DIAL, Intent.ACTION_VIEW -> {
        skipSplashOnStart = true
        val data = intent.data
        if (data != null && data.scheme == "tel") {
          val number = data.schemeSpecificPart.orEmpty()
          if (number.isNotBlank()) {
            dialerViewModel.setDialedNumber(number)
            dialerViewModel.navigateToRoute("dialer")
          }
        } else if (data != null && (data.scheme == "content" || data.scheme == "file")) {
          dialerViewModel.openWorkspaceImportUri(data)
          dialerViewModel.navigateToRoute("workspace")
        }
      }
      CallNotificationHelper.ACTION_OPEN_CALL_DETAILS -> {
        skipSplashOnStart = true
        val notifId = intent.getIntExtra(CallNotificationHelper.EXTRA_NOTIF_ID, -1)
        if (notifId > 0) {
          CallNotificationHelper.cancelMissedCallNotification(this, notifId)
        }
        val number = intent.getStringExtra(CallNotificationHelper.EXTRA_CALL_NUMBER)
        dialerViewModel.openCallDetails(number)
      }
      else -> {
        if (openedForAddCall) {
          skipSplashOnStart = true
          dialerViewModel.navigateToRoute("dialer")
        }
      }
    }
  }

  companion object {
    const val EXTRA_ADD_CALL_MODE = "extra_add_call_mode"

    @Volatile
    var isForeground: Boolean = false
      private set
  }
}
