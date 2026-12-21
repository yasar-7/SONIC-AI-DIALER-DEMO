package com.example.sonicdialer.telecom

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class NotificationDiagnosticsState(
  val areNotificationsEnabled: Boolean = true,
  val postNotificationsGranted: Boolean = true,
  val incomingChannelEnabled: Boolean = true,
  val incomingChannelHighImportance: Boolean = true,
  val ongoingChannelEnabled: Boolean = true,
  val fullScreenIntentAvailable: Boolean = true,
  val isDefaultDialer: Boolean = true
) {
  val hasAnyIssue: Boolean
    get() = !areNotificationsEnabled ||
      !postNotificationsGranted ||
      !incomingChannelEnabled ||
      !incomingChannelHighImportance ||
      !ongoingChannelEnabled ||
      !fullScreenIntentAvailable ||
      !isDefaultDialer

  fun buildExplanation(): String {
    val issues = buildList {
      if (!postNotificationsGranted) {
        add("Notifications permission (POST_NOTIFICATIONS) is denied on Android 13+.")
      }
      if (!areNotificationsEnabled) {
        add("App notifications are turned off in Android Settings.")
      }
      if (!incomingChannelEnabled) {
        add("Incoming Calls notification channel is disabled.")
      } else if (!incomingChannelHighImportance) {
        add("Incoming Calls channel importance is below High — full-screen alerts and heads-up popups may be suppressed.")
      }
      if (!ongoingChannelEnabled) {
        add("Ongoing Calls notification channel is disabled — active call controls cannot stay visible.")
      }
      if (!fullScreenIntentAvailable) {
        add("Full-screen intent permission is turned off in Android Settings.")
      }
      if (!isDefaultDialer) {
        add("Sonic Dialer is not the Default Phone app — Android/Realme UI blocks full-screen incoming call launch unless Default Phone role is granted.")
      }
    }
    return if (issues.isEmpty()) {
      "All notification channels, permissions, and full-screen call alerts are healthy."
    } else {
      issues.joinToString(" ")
    }
  }
}

object NotificationDiagnostics {

  fun inspect(context: Context): NotificationDiagnosticsState {
    CallNotificationHelper.ensureChannels(context)
    val nmCompat = NotificationManagerCompat.from(context)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    val appEnabled = nmCompat.areNotificationsEnabled()
    val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

    val incomingChannel = nm?.getNotificationChannel(CallNotificationHelper.CHANNEL_INCOMING)
    val incomingEnabled = incomingChannel?.importance != NotificationManager.IMPORTANCE_NONE
    val incomingHigh = (incomingChannel?.importance ?: NotificationManager.IMPORTANCE_HIGH) >=
      NotificationManager.IMPORTANCE_HIGH

    val ongoingChannel = nm?.getNotificationChannel(CallNotificationHelper.CHANNEL_ONGOING)
    val ongoingEnabled = ongoingChannel?.importance != NotificationManager.IMPORTANCE_NONE

    val fullScreenAvailable = SystemTelephonyHelper.canUseFullScreenIntent(context)
    val defaultDialer = SystemTelephonyHelper.isDefaultDialer(context)

    return NotificationDiagnosticsState(
      areNotificationsEnabled = appEnabled,
      postNotificationsGranted = postGranted,
      incomingChannelEnabled = incomingEnabled,
      incomingChannelHighImportance = incomingHigh,
      ongoingChannelEnabled = ongoingEnabled,
      fullScreenIntentAvailable = fullScreenAvailable,
      isDefaultDialer = defaultDialer
    )
  }

  fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (!runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
      val fallback = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        android.net.Uri.parse("package:${context.packageName}")
      ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      runCatching { context.startActivity(fallback) }
    }
  }

  fun openChannelSettings(context: Context, channelId: String) {
    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (!runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
      openAppNotificationSettings(context)
    }
  }
}
