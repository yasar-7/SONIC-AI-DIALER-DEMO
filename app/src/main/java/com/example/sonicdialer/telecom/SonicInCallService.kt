package com.example.sonicdialer.telecom

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.data.model.IncomingCallLayout
import com.example.sonicdialer.sonicdialer.ui.call.InCallActivity
import com.example.sonicdialer.theme.IncomingCallDisplayMode

class SonicInCallService : InCallService() {

  private val callManager: SonicCallManager?
    get() = (application as? SonicDialerApplication)?.container?.callManager

  override fun onCreate() {
    super.onCreate()
    callManager?.attachService(this)
    if (calls.isEmpty()) {
      CallNotificationHelper.cancelCallNotification(this)
      CallNotificationHelper.cancelRecordingNotification(this)
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    callManager?.attachService(this)
    return START_STICKY
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    super.onTaskRemoved(rootIntent)
    // Swiping the app from Recents must never cancel an active call notification or drop foreground state.
    if (calls.isNotEmpty()) {
      callManager?.refreshActiveNotification()
    }
  }

  override fun onCallAdded(call: Call) {
    super.onCallAdded(call)
    val manager = callManager ?: return
    manager.onCallAdded(call)

    val state = getCallStateCompat(call)
    val settings = manager.currentSettings
    val incomingMode = manager.currentThemeConfig.incomingPresentation.activeMode
    val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val isLocked = keyguard?.isKeyguardLocked == true
    val hasOverlay = Settings.canDrawOverlays(this)
    val isFullScreenMode = settings.callDisplayMode == CallDisplayMode.FULL_SCREEN &&
      incomingMode == IncomingCallDisplayMode.FULL_SCREEN

    val shouldLaunchUi = when {
      isLocked -> true
      state == Call.STATE_SELECT_PHONE_ACCOUNT -> true
      state == Call.STATE_RINGING && incomingMode == IncomingCallDisplayMode.NOTIFICATION_STYLE -> false
      isFullScreenMode -> settings.incomingCallLayout != IncomingCallLayout.HEADS_UP || state != Call.STATE_RINGING
      else -> {
        // Dynamic Island Mode:
        // If overlay permission is granted while unlocked, FloatingCallPillOverlay handles incoming/outgoing over any app/game.
        // Without overlay permission, show translucent compact InCallActivity over external apps (unless user is already in Sonic Dialer for outgoing).
        !hasOverlay && (state == Call.STATE_RINGING || !MainActivity.isForeground)
      }
    }

    if (shouldLaunchUi) {
      val intent = Intent(this, InCallActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_NO_USER_ACTION
        )
      }
      val launched = runCatching {
        startActivity(intent)
        true
      }.getOrDefault(false)
      if (!launched) {
        manager.refreshActiveNotification()
      }
    }
  }

  override fun onCallRemoved(call: Call) {
    super.onCallRemoved(call)
    callManager?.onCallRemoved(call)
    if (calls.isEmpty()) {
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      CallNotificationHelper.cancelCallNotification(this)
    }
  }

  @Suppress("OVERRIDE_DEPRECATION")
  override fun onCallAudioStateChanged(audioState: CallAudioState?) {
    super.onCallAudioStateChanged(audioState)
    callManager?.onAudioStateChanged(audioState)
  }

  override fun onDestroy() {
    val noCallsLeft = calls.isEmpty()
    callManager?.detachService()
    if (noCallsLeft) {
      CallNotificationHelper.cancelCallNotification(this)
    }
    super.onDestroy()
  }

  @Suppress("DEPRECATION")
  private fun getCallStateCompat(call: Call): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      call.details?.state ?: call.state
    } else {
      call.state
    }
  }
}
