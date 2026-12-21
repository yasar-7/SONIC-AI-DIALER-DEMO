package com.example.sonicdialer.telecom

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.Call
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.example.MainActivity
import com.example.R
import com.example.sonicdialer.sonicdialer.ui.call.InCallActivity
import java.text.DateFormat
import java.util.Date

object CallNotificationHelper {
  const val CHANNEL_INCOMING = "sonic_incoming_calls"
  const val CHANNEL_INCOMING_QUIET = "sonic_incoming_calls_quiet"
  const val CHANNEL_ONGOING = "sonic_ongoing_calls"
  const val CHANNEL_MISSED = "sonic_missed_calls"
  const val CHANNEL_RECORDING = "sonic_recording"
  const val CHANNEL_REMINDERS = "sonic_reminders"

  const val NOTIF_ID_CALL = 1001
  const val NOTIF_ID_RECORDING = 1002
  const val NOTIF_ID_MISSED_BASE = 2000
  const val NOTIF_ID_MISSED_SUMMARY = 2999
  const val NOTIF_ID_REMINDER_BASE = 3000

  const val GROUP_MISSED_CALLS = "com.example.sonicdialer.GROUP_MISSED_CALLS"
  const val ACTION_OPEN_CALL_DETAILS = "com.example.sonicdialer.ACTION_OPEN_CALL_DETAILS"
  const val EXTRA_CALL_NUMBER = "extra_call_number"
  const val EXTRA_NOTIF_ID = "extra_notif_id"

  fun ensureChannels(context: Context) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

    val incoming = NotificationChannel(
      CHANNEL_INCOMING,
      "Incoming Calls",
      NotificationManager.IMPORTANCE_HIGH
    ).apply {
      description = "High-priority incoming call heads-up and full-screen controls"
      setShowBadge(false)
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      enableVibration(false)
      setSound(null, null)
    }

    val ongoing = NotificationChannel(
      CHANNEL_ONGOING,
      "Ongoing Calls",
      NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
      description = "Persistent ongoing call status, timer, and quick controls"
      setShowBadge(false)
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      enableVibration(false)
      setSound(null, null)
    }

    val missed = NotificationChannel(
      CHANNEL_MISSED,
      "Missed Calls",
      NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
      description = "Missed call alerts with quick call back and details"
      setShowBadge(true)
    }

    val recording = NotificationChannel(
      CHANNEL_RECORDING,
      "Call Recording",
      NotificationManager.IMPORTANCE_LOW
    ).apply {
      description = "Active call recording indicator"
      setSound(null, null)
    }

    val incomingQuiet = NotificationChannel(
      CHANNEL_INCOMING_QUIET,
      "Incoming Calls (Island Only)",
      NotificationManager.IMPORTANCE_LOW
    ).apply {
      description = "Silent low-priority service notification used when Dynamic Island Only mode hides the heads-up banner"
      setShowBadge(false)
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      enableVibration(false)
      setSound(null, null)
    }

    val reminders = NotificationChannel(
      CHANNEL_REMINDERS,
      "Call Reminders",
      NotificationManager.IMPORTANCE_HIGH
    ).apply {
      description = "Scheduled call-back reminders"
    }

    nm.createNotificationChannels(listOf(incoming, incomingQuiet, ongoing, missed, recording, reminders))
  }

  fun buildCallNotification(
    context: Context,
    callerName: String,
    phoneNumber: String,
    callState: Int,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    simLabel: String?,
    callerIdSubtitle: String?,
    connectTimeMillis: Long = 0L,
    fullScreenIntentEnabled: Boolean = true,
    privacyHideNumber: Boolean = false,
    suppressIncomingBanner: Boolean = false,
    compactOngoing: Boolean = false
  ): Notification {
    ensureChannels(context)

    val callUiIntent = Intent(context, InCallActivity::class.java).apply {
      action = InCallActivity.ACTION_OPEN_FROM_NOTIFICATION
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val callPendingIntent = PendingIntent.getActivity(
      context, 10, callUiIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val displayTitle = when {
      callerName.isNotBlank() && callerName != phoneNumber -> callerName
      privacyHideNumber -> "Incoming Caller"
      phoneNumber.isNotBlank() -> phoneNumber
      else -> "Unknown Caller"
    }
    val person = Person.Builder()
      .setName(displayTitle)
      .build()

    val isIncomingRinging = callState == Call.STATE_RINGING
    val stateLabel = when (callState) {
      Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW -> "Calling..."
      Call.STATE_SELECT_PHONE_ACCOUNT -> "Choose SIM..."
      Call.STATE_HOLDING -> "On hold"
      Call.STATE_DISCONNECTING -> "Ending call..."
      Call.STATE_ACTIVE -> "Ongoing call"
      else -> "Call in progress"
    }
    val safeNumber = if (privacyHideNumber) "Hidden number" else phoneNumber
    val subText = listOfNotNull(
      if (!isIncomingRinging) stateLabel else null,
      simLabel,
      callerIdSubtitle
    ).joinToString(" • ").ifBlank { safeNumber }

    if (isIncomingRinging) {
      val answerIntent = PendingIntent.getBroadcast(
        context, 11,
        Intent(context, CallNotificationActionReceiver::class.java).setAction(CallNotificationActionReceiver.ACTION_ANSWER),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      val declineIntent = PendingIntent.getBroadcast(
        context, 12,
        Intent(context, CallNotificationActionReceiver::class.java).setAction(CallNotificationActionReceiver.ACTION_DECLINE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      if (suppressIncomingBanner) {
        val builder = NotificationCompat.Builder(context, CHANNEL_INCOMING_QUIET)
          .setSmallIcon(R.drawable.ic_call_handset)
          .setContentTitle(displayTitle)
          .setContentText(subText ?: "Incoming call")
          .setPriority(NotificationCompat.PRIORITY_LOW)
          .setCategory(NotificationCompat.CATEGORY_CALL)
          .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
          .setOngoing(true)
          .setAutoCancel(false)
          .setSilent(true)
          .setOnlyAlertOnce(true)
          .setContentIntent(callPendingIntent)
          .addAction(0, "Decline", declineIntent)
          .addAction(0, "Answer", answerIntent)
        return builder.build().apply {
          flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
        }
      }
      val style = NotificationCompat.CallStyle.forIncomingCall(person, declineIntent, answerIntent)
      val builder = NotificationCompat.Builder(context, CHANNEL_INCOMING)
        .setSmallIcon(R.drawable.ic_call_handset)
        .setContentTitle(displayTitle)
        .setContentText(subText ?: phoneNumber)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setAutoCancel(false)
        .setContentIntent(callPendingIntent)
        .setStyle(style)
      if (fullScreenIntentEnabled) {
        builder.setFullScreenIntent(callPendingIntent, true)
      }
      return builder.build().apply {
        flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
      }
    } else {
      val endIntent = PendingIntent.getBroadcast(
        context, 13,
        Intent(context, CallNotificationActionReceiver::class.java).setAction(CallNotificationActionReceiver.ACTION_END_CALL),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      val muteIntent = PendingIntent.getBroadcast(
        context, 14,
        Intent(context, CallNotificationActionReceiver::class.java).setAction(CallNotificationActionReceiver.ACTION_TOGGLE_MUTE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      val speakerIntent = PendingIntent.getBroadcast(
        context, 15,
        Intent(context, CallNotificationActionReceiver::class.java).setAction(CallNotificationActionReceiver.ACTION_TOGGLE_SPEAKER),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      val style = NotificationCompat.CallStyle.forOngoingCall(person, endIntent)
      val builder = NotificationCompat.Builder(context, CHANNEL_ONGOING)
        .setSmallIcon(R.drawable.ic_call_handset)
        .setContentTitle(displayTitle)
        .setContentText(subText ?: stateLabel)
        .setPriority(if (compactOngoing) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setAutoCancel(false)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(callPendingIntent)
        .setStyle(style)
      if (!compactOngoing) {
        builder
          .addAction(0, if (isMuted) "Unmute" else "Mute", muteIntent)
          .addAction(0, if (isSpeakerOn) "Speaker Off" else "Speaker", speakerIntent)
      }

      if (callState == Call.STATE_ACTIVE && connectTimeMillis > 0L) {
        builder.setWhen(connectTimeMillis).setUsesChronometer(true).setShowWhen(true)
      } else {
        builder.setUsesChronometer(false)
      }
      return builder.build().apply {
        flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
      }
    }
  }

  fun missedNotificationIdFor(number: String, timestampMillis: Long): Int {
    val key = if (SystemTelephonyHelper.isCallableNumber(number)) {
      number.trim()
    } else {
      "unknown_${timestampMillis / 1000L}"
    }
    return NOTIF_ID_MISSED_BASE + (key.hashCode() and 0x3FF)
  }

  fun showMissedCallNotification(
    context: Context,
    number: String,
    displayName: String?,
    timestampMillis: Long = System.currentTimeMillis(),
    simSlot: Int = -1
  ) {
    ensureChannels(context)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

    val callable = SystemTelephonyHelper.isCallableNumber(number)
    val notifId = missedNotificationIdFor(number, timestampMillis)
    val reqBase = notifId * 10

    val titleLabel = if (!displayName.isNullOrBlank()) {
      displayName
    } else if (callable) {
      number
    } else {
      "Unknown number"
    }
    val timeLabel = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(timestampMillis))
    val contentLine = if (!displayName.isNullOrBlank() && callable) {
      "$number • $timeLabel"
    } else {
      "Missed call • $timeLabel"
    }

    val openDetailsIntent = PendingIntent.getActivity(
      context,
      reqBase + 1,
      Intent(context, MainActivity::class.java).apply {
        action = ACTION_OPEN_CALL_DETAILS
        putExtra(EXTRA_CALL_NUMBER, number)
        putExtra(EXTRA_NOTIF_ID, notifId)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, CHANNEL_MISSED)
      .setSmallIcon(R.drawable.ic_call_handset)
      .setContentTitle("Missed call: $titleLabel")
      .setContentText(contentLine)
      .setWhen(timestampMillis)
      .setShowWhen(true)
      .setAutoCancel(true)
      .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setGroup(GROUP_MISSED_CALLS)
      .setContentIntent(openDetailsIntent)

    if (callable) {
      val callBackPendingIntent = PendingIntent.getActivity(
        context,
        reqBase + 2,
        Intent(context, CallBackBridgeActivity::class.java).apply {
          action = CallBackBridgeActivity.ACTION_CALL_BACK
          putExtra(CallBackBridgeActivity.EXTRA_NUMBER, number)
          putExtra(CallBackBridgeActivity.EXTRA_NOTIF_ID, notifId)
          if (simSlot >= 0) putExtra(CallBackBridgeActivity.EXTRA_SIM_SLOT, simSlot)
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      builder.addAction(0, "Call Back", callBackPendingIntent)

      val messagePendingIntent = PendingIntent.getActivity(
        context,
        reqBase + 3,
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      builder.addAction(0, "Message", messagePendingIntent)
    }

    builder.addAction(0, "Open Details", openDetailsIntent)

    nm.notify(notifId, builder.build())
    updateMissedCallGroupSummary(context, nm)
  }

  private fun updateMissedCallGroupSummary(context: Context, nm: NotificationManager) {
    val activeMissed = runCatching {
      nm.activeNotifications.filter {
        it.id != NOTIF_ID_MISSED_SUMMARY && it.notification.group == GROUP_MISSED_CALLS
      }
    }.getOrDefault(emptyList())

    if (activeMissed.size < 2) {
      nm.cancel(NOTIF_ID_MISSED_SUMMARY)
      return
    }

    val openSummaryIntent = PendingIntent.getActivity(
      context,
      NOTIF_ID_MISSED_SUMMARY * 10,
      Intent(context, MainActivity::class.java).apply {
        action = ACTION_OPEN_CALL_DETAILS
        putExtra(EXTRA_CALL_NUMBER, "")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val inboxStyle = NotificationCompat.InboxStyle()
      .setBigContentTitle("${activeMissed.size} missed calls")
    activeMissed.take(5).forEach { sbn ->
      val title = sbn.notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
      if (!title.isNullOrBlank()) {
        inboxStyle.addLine(title)
      }
    }

    val summary = NotificationCompat.Builder(context, CHANNEL_MISSED)
      .setSmallIcon(R.drawable.ic_call_handset)
      .setContentTitle("${activeMissed.size} missed calls")
      .setContentText("Tap to view missed calls in Recents")
      .setStyle(inboxStyle)
      .setGroup(GROUP_MISSED_CALLS)
      .setGroupSummary(true)
      .setAutoCancel(true)
      .setContentIntent(openSummaryIntent)
      .build()

    nm.notify(NOTIF_ID_MISSED_SUMMARY, summary)
  }

  fun cancelMissedCallNotification(context: Context, notifId: Int) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (notifId > 0) {
      nm.cancel(notifId)
    }
    updateMissedCallGroupSummary(context, nm)
  }

  fun postCallNotificationFallback(context: Context, notification: Notification) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    runCatching { nm.notify(NOTIF_ID_CALL, notification) }
  }

  fun cancelCallNotification(context: Context) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    nm.cancel(NOTIF_ID_CALL)
  }

  fun showRecordingNotification(context: Context, target: String) {
    ensureChannels(context)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val notif = NotificationCompat.Builder(context, CHANNEL_RECORDING)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle("Recording call")
      .setContentText(target)
      .setOngoing(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
    nm.notify(NOTIF_ID_RECORDING, notif)
  }

  fun cancelRecordingNotification(context: Context) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    nm.cancel(NOTIF_ID_RECORDING)
  }
}
