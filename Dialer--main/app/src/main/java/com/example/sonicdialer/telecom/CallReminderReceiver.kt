package com.example.sonicdialer.telecom

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class CallReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    CallNotificationHelper.ensureChannels(context)
    val number = intent.getStringExtra(EXTRA_NUMBER) ?: return
    val name = intent.getStringExtra(EXTRA_NAME)
    val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
    val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, System.currentTimeMillis())

    val callBackIntent = PendingIntent.getBroadcast(
      context, (reminderId and 0xFFFF).toInt(),
      Intent(context, CallNotificationActionReceiver::class.java).apply {
        action = CallNotificationActionReceiver.ACTION_CALL_BACK
        putExtra(CallNotificationActionReceiver.EXTRA_NUMBER, number)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val openAppIntent = PendingIntent.getActivity(
      context, 40,
      Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val display = name?.takeIf { it.isNotBlank() } ?: number
    val notif = NotificationCompat.Builder(context, CallNotificationHelper.CHANNEL_REMINDERS)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle("Call reminder: $display")
      .setContentText(note.ifBlank { "Tap Call Now to return this call ($number)" })
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(openAppIntent)
      .addAction(0, "Call Now", callBackIntent)
      .build()

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    nm?.notify(CallNotificationHelper.NOTIF_ID_REMINDER_BASE + (reminderId.toInt() and 0xFF), notif)
  }

  companion object {
    const val EXTRA_NUMBER = "reminder_number"
    const val EXTRA_NAME = "reminder_name"
    const val EXTRA_NOTE = "reminder_note"
    const val EXTRA_REMINDER_ID = "reminder_id"

    fun schedule(
      context: Context,
      reminderId: Long,
      number: String,
      name: String?,
      note: String,
      triggerAtMillis: Long
    ) {
      val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
      val intent = Intent(context, CallReminderReceiver::class.java).apply {
        putExtra(EXTRA_REMINDER_ID, reminderId)
        putExtra(EXTRA_NUMBER, number)
        putExtra(EXTRA_NAME, name)
        putExtra(EXTRA_NOTE, note)
      }
      val pi = PendingIntent.getBroadcast(
        context,
        (reminderId and 0xFFFF).toInt(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
    }
  }
}
