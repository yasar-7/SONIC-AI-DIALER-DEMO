package com.example.sonicdialer.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SonicSettings

class SimRepository(private val context: Context) {

  @SuppressLint("MissingPermission")
  fun getActiveSims(settings: SonicSettings): List<SimAccountInfo> {
    val hasPhoneState = ContextCompat.checkSelfPermission(
      context, Manifest.permission.READ_PHONE_STATE
    ) == PackageManager.PERMISSION_GRANTED

    if (!hasPhoneState) return emptyList()

    val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager

    val handles = runCatching { telecomManager?.callCapablePhoneAccounts.orEmpty() }.getOrDefault(emptyList())
    val subscriptions = runCatching { subManager?.activeSubscriptionInfoList.orEmpty() }.getOrDefault(emptyList())

    if (subscriptions.isEmpty()) {
      return handles.mapIndexed { idx, handle ->
        val slotLabel = if (idx == 0) settings.sim1Label else settings.sim2Label
        val color = if (idx == 0) settings.sim1ColorArgb else settings.sim2ColorArgb
        SimAccountInfo(
          slotIndex = idx,
          subscriptionId = idx,
          displayName = slotLabel,
          carrierName = telecomManager?.getPhoneAccount(handle)?.label?.toString() ?: slotLabel,
          number = null,
          colorArgb = color,
          phoneAccountHandle = handle
        )
      }
    }

    return subscriptions.sortedBy { it.simSlotIndex }.mapIndexed { index, info ->
      val slot = info.simSlotIndex.takeIf { it >= 0 } ?: index
      val customLabel = if (slot == 0) settings.sim1Label else settings.sim2Label
      val customColor = if (slot == 0) settings.sim1ColorArgb else settings.sim2ColorArgb
      val matchingHandle = handles.getOrNull(index) ?: handles.firstOrNull {
        it.id.contains(info.subscriptionId.toString()) || it.id.contains(info.iccId ?: "")
      }
      val phoneNum = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { subManager?.getPhoneNumber(info.subscriptionId) }.getOrNull()
      } else {
        @Suppress("DEPRECATION")
        info.number
      }

      SimAccountInfo(
        slotIndex = slot,
        subscriptionId = info.subscriptionId,
        displayName = customLabel.ifBlank { info.displayName?.toString() ?: "SIM ${slot + 1}" },
        carrierName = info.carrierName?.toString().orEmpty().ifBlank { "Carrier ${slot + 1}" },
        number = phoneNum?.takeIf { it.isNotBlank() },
        colorArgb = customColor,
        phoneAccountHandle = matchingHandle
      )
    }
  }
}
