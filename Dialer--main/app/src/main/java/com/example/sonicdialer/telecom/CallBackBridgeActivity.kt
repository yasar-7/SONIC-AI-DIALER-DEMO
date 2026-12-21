package com.example.sonicdialer.telecom

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.example.MainActivity
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.data.model.DualSimMode

/**
 * Lightweight no-UI foreground bridge Activity used by Missed Call notification "Call Back" actions.
 * Launching an Activity PendingIntent directly avoids Android 12+/13+ notification trampoline
 * restrictions, survives process death, resolves the right SIM synchronously, and fires TelecomManager.placeCall().
 */
class CallBackBridgeActivity : Activity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val notifId = intent?.getIntExtra(EXTRA_NOTIF_ID, -1) ?: -1
    if (notifId > 0) {
      CallNotificationHelper.cancelMissedCallNotification(this, notifId)
    }

    val rawNumber = intent?.getStringExtra(EXTRA_NUMBER)
      ?: intent?.data?.schemeSpecificPart
      ?: ""

    val explicitSimSlot = intent?.getIntExtra(EXTRA_SIM_SLOT, -1)?.takeIf { it >= 0 }

    if (!SystemTelephonyHelper.isCallableNumber(rawNumber)) {
      Toast.makeText(this, "Cannot call back unknown number", Toast.LENGTH_SHORT).show()
      finishNoAnimation()
      return
    }

    val app = applicationContext as? SonicDialerApplication
    val container = app?.container
    val settings = container?.callManager?.currentSettings ?: com.example.sonicdialer.data.model.SonicSettings()

    val preferredSlot = explicitSimSlot
      ?: container?.callManager?.getPreferredSimSlotSync(rawNumber)
      ?: when (settings.dualSimMode) {
        DualSimMode.SIM_1 -> 0
        DualSimMode.SIM_2 -> 1
        DualSimMode.LAST_USED -> settings.lastUsedSimSlot
        DualSimMode.ASK_EVERY_TIME -> null
      }

    val sims = container?.simRepository?.getActiveSims(settings).orEmpty()
    val handle = preferredSlot?.let { slot ->
      sims.firstOrNull { it.slotIndex == slot }?.phoneAccountHandle
    } ?: sims.firstOrNull()?.phoneAccountHandle

    when (val result = SystemTelephonyHelper.placeCallWithStatus(this, rawNumber, handle)) {
      PlaceCallResult.Placed, PlaceCallResult.DialerFallbackOpened -> Unit
      is PlaceCallResult.Failed -> {
        Toast.makeText(this, result.reason, Toast.LENGTH_LONG).show()
        // Fallback: open dialer with the number pre-filled so the user can retry or pick SIM
        runCatching {
          startActivity(
            Intent(this, MainActivity::class.java).apply {
              action = Intent.ACTION_DIAL
              data = android.net.Uri.fromParts("tel", rawNumber, null)
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
          )
        }
      }
    }

    finishNoAnimation()
  }

  private fun finishNoAnimation() {
    finish()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
      @Suppress("DEPRECATION")
      overridePendingTransition(0, 0)
    }
  }

  companion object {
    const val ACTION_CALL_BACK = "com.example.sonicdialer.ACTION_CALL_BACK_BRIDGE"
    const val EXTRA_NUMBER = "extra_number"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_SIM_SLOT = "extra_sim_slot"
  }
}
