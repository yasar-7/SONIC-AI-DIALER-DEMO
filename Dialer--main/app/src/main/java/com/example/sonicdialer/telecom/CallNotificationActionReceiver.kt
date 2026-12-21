package com.example.sonicdialer.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.sonicdialer.SonicDialerApplication

class CallNotificationActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val app = context.applicationContext as? SonicDialerApplication ?: return
    val callManager = app.container.callManager
    when (intent.action) {
      ACTION_ANSWER -> callManager.answerActiveRinging()
      ACTION_DECLINE -> callManager.rejectActiveRinging()
      ACTION_END_CALL -> callManager.disconnectPrimary()
      ACTION_TOGGLE_MUTE -> callManager.toggleMute()
      ACTION_TOGGLE_SPEAKER -> callManager.toggleSpeaker()
      ACTION_RESTORE_ISLAND -> {
        callManager.restoreDynamicIsland()
        callManager.openInCallScreen()
      }
      ACTION_CALL_BACK -> {
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
        if (notifId > 0) {
          CallNotificationHelper.cancelMissedCallNotification(context, notifId)
        }
        val number = intent.getStringExtra(EXTRA_NUMBER) ?: return
        SystemTelephonyHelper.placeCall(context, number)
      }
    }
  }

  companion object {
    const val ACTION_ANSWER = "com.example.sonicdialer.ACTION_ANSWER"
    const val ACTION_DECLINE = "com.example.sonicdialer.ACTION_DECLINE"
    const val ACTION_END_CALL = "com.example.sonicdialer.ACTION_END_CALL"
    const val ACTION_TOGGLE_MUTE = "com.example.sonicdialer.ACTION_TOGGLE_MUTE"
    const val ACTION_TOGGLE_SPEAKER = "com.example.sonicdialer.ACTION_TOGGLE_SPEAKER"
    const val ACTION_RESTORE_ISLAND = "com.example.sonicdialer.ACTION_RESTORE_ISLAND"
    const val ACTION_CALL_BACK = "com.example.sonicdialer.ACTION_CALL_BACK"
    const val EXTRA_NUMBER = "extra_number"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
  }
}
