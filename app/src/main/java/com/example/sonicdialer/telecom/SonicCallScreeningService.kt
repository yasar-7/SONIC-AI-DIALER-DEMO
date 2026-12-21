package com.example.sonicdialer.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.data.model.SpamStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SonicCallScreeningService : CallScreeningService() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onScreenCall(callDetails: Call.Details) {
    val app = application as? SonicDialerApplication
    if (app == null) {
      respondToCall(callDetails, CallResponse.Builder().build())
      return
    }

    val number = callDetails.handle?.schemeSpecificPart.orEmpty()
    val callerName = callDetails.callerDisplayName

    scope.launch {
      val settings = app.container.preferencesRepository.settingsFlow.first()
      val matchedRule = app.container.spamBlockRepository.evaluateIncomingBlock(number, callerName)

      if (matchedRule != null) {
        val response = CallResponse.Builder()
          .setDisallowCall(true)
          .setRejectCall(true)
          .setSilenceCall(true)
          .setSkipNotification(true)
          .setSkipCallLog(false)
          .build()
        respondToCall(callDetails, response)
        return@launch
      }

      val identity = app.container.callerIdRepository.resolveCaller(number, callerName, settings)
      if (identity.spamStatus == SpamStatus.REPORTED_SPAM && identity.reportCount >= 3) {
        val response = CallResponse.Builder()
          .setDisallowCall(true)
          .setRejectCall(true)
          .setSilenceCall(true)
          .setSkipNotification(true)
          .setSkipCallLog(false)
          .build()
        respondToCall(callDetails, response)
        return@launch
      }

      // Smart Call Screening: silence unknown non-contact callers when enabled
      if (settings.smartCallScreening && identity.displayName.isNullOrBlank()) {
        val builder = CallResponse.Builder()
          .setSilenceCall(true)
          .setDisallowCall(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          // Keep notification silent so gamer isn't disrupted, while still logging
          builder.setSkipNotification(false)
        }
        respondToCall(callDetails, builder.build())
        return@launch
      }

      respondToCall(callDetails, CallResponse.Builder().build())
    }
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }
}
