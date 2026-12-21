package com.example.sonicdialer.ai

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.CallLog
import com.example.sonicdialer.data.local.AutomationRuleDao
import com.example.sonicdialer.data.local.AutomationRuleEntity
import com.example.sonicdialer.data.local.CallReminderDao
import com.example.sonicdialer.data.local.CallReminderEntity
import com.example.sonicdialer.data.local.SonicPreferencesRepository
import com.example.sonicdialer.data.model.CallLogItem
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.telecom.CallNotificationHelper
import com.example.sonicdialer.telecom.CallReminderReceiver
import com.example.sonicdialer.telecom.CompletedCallEvent
import com.example.sonicdialer.util.PhoneNumberUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyCallBucket(
  val dayLabel: String,
  val totalCalls: Int,
  val missedCalls: Int
)

data class TopContactStat(
  val displayLabel: String,
  val number: String,
  val callCount: Int,
  val totalTalkSeconds: Long
)

data class CallAnalyticsSummary(
  val totalCalls: Int = 0,
  val incomingAnswered: Int = 0,
  val outgoingAnswered: Int = 0,
  val missedCount: Int = 0,
  val blockedOrRejectedCount: Int = 0,
  val spamFlaggedCount: Int = 0,
  val totalTalkSeconds: Long = 0L,
  val averageDurationSeconds: Long = 0L,
  val peakHour24: Int? = null,
  val dailyBuckets: List<DailyCallBucket> = emptyList(),
  val topContacts: List<TopContactStat> = emptyList()
)

object AnalyticsEngine {
  fun compute(callLogs: List<CallLogItem>, nowMillis: Long = System.currentTimeMillis()): CallAnalyticsSummary {
    if (callLogs.isEmpty()) return CallAnalyticsSummary()

    var incoming = 0
    var outgoing = 0
    var missed = 0
    var blockedRejected = 0
    var spamFlagged = 0
    var totalDuration = 0L
    val hourCounts = IntArray(24)
    val contactBuckets = LinkedHashMap<String, TopContactStat>()

    val cal = Calendar.getInstance()
    callLogs.forEach { item ->
      when (item.callType) {
        CallLog.Calls.INCOMING_TYPE -> incoming++
        CallLog.Calls.OUTGOING_TYPE -> outgoing++
        CallLog.Calls.MISSED_TYPE -> missed++
        CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> blockedRejected++
      }
      if (item.spamStatus != SpamStatus.CLEAN && item.spamStatus != SpamStatus.UNKNOWN) {
        spamFlagged++
      }
      totalDuration += item.durationSeconds.coerceAtLeast(0L)
      cal.timeInMillis = item.dateMillis
      val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
      hourCounts[hour]++

      val key = PhoneNumberUtils.tailDigits(item.normalizedNumber).ifBlank { item.number }
      if (key.isNotBlank()) {
        val prev = contactBuckets[key]
        val label = item.cachedName?.takeIf { it.isNotBlank() } ?: item.number
        contactBuckets[key] = TopContactStat(
          displayLabel = prev?.displayLabel?.takeIf { !it.all { ch -> ch.isDigit() || ch == '+' } } ?: label,
          number = item.number,
          callCount = (prev?.callCount ?: 0) + 1,
          totalTalkSeconds = (prev?.totalTalkSeconds ?: 0L) + item.durationSeconds.coerceAtLeast(0L)
        )
      }
    }

    val peakHour = hourCounts.indices.maxByOrNull { hourCounts[it] }?.takeIf { hourCounts[it] > 0 }
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val dayCal = Calendar.getInstance().apply {
      timeInMillis = nowMillis
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }

    val buckets = (6 downTo 0).map { daysAgo ->
      val start = dayCal.timeInMillis - daysAgo * 86_400_000L
      val end = start + 86_400_000L
      val dayLogs = callLogs.filter { it.dateMillis in start until end }
      DailyCallBucket(
        dayLabel = dayFmt.format(Date(start)),
        totalCalls = dayLogs.size,
        missedCalls = dayLogs.count { it.callType == CallLog.Calls.MISSED_TYPE }
      )
    }

    val talkedCalls = callLogs.count { it.durationSeconds > 0 }.coerceAtLeast(1)
    return CallAnalyticsSummary(
      totalCalls = callLogs.size,
      incomingAnswered = incoming,
      outgoingAnswered = outgoing,
      missedCount = missed,
      blockedOrRejectedCount = blockedRejected,
      spamFlaggedCount = spamFlagged,
      totalTalkSeconds = totalDuration,
      averageDurationSeconds = totalDuration / talkedCalls,
      peakHour24 = peakHour,
      dailyBuckets = buckets,
      topContacts = contactBuckets.values.sortedByDescending { it.callCount }.take(5)
    )
  }
}

object CallSummaryHelper {
  fun generateOfflineSummary(
    contactLabel: String,
    userNotes: String,
    userTranscript: String
  ): String {
    val combined = listOf(userNotes.trim(), userTranscript.trim()).filter { it.isNotBlank() }.joinToString("\n")
    if (combined.isBlank()) {
      return "Observed Facts:\n• No call notes or authorized transcript provided yet.\n\nSuggested Next Steps (Inferred):\n• Add brief call notes to generate a structured summary."
    }
    val lines = combined.split(Regex("[\n.!?]+")).map { it.trim() }.filter { it.length >= 3 }
    val facts = lines.take(4).joinToString("\n") { "• $it" }
    val lower = combined.lowercase()
    val suggestion = when {
      lower.contains("tomorrow") || lower.contains("callback") || lower.contains("call back") || lower.contains("நாளை") ->
        "• Schedule a callback reminder for $contactLabel."
      lower.contains("send") || lower.contains("share") || lower.contains("invoice") || lower.contains("document") ->
        "• Follow up by sharing the mentioned item with $contactLabel."
      else ->
        "• Review notes before your next call with $contactLabel."
    }
    return "Observed Facts (from your notes/transcript):\n$facts\n\nSuggested Next Steps (Inferred):\n$suggestion"
  }
}

enum class AutomationTriggerType(val label: String) {
  MISSED_CALL_FROM_CONTACT("Missed call from contact/number"),
  BATTERY_LOW("Battery drops below %"),
  CALL_ENDED("Any call ends"),
  UNKNOWN_CALLER_INCOMING("Missed call from unknown caller")
}

enum class AutomationActionType(val label: String) {
  CREATE_REMINDER("Schedule callback reminder"),
  SHOW_NOTIFICATION("Show alert notification"),
  ENABLE_LOW_RAM("Enable Low RAM optimization")
}

class AutomationEngine(
  private val context: Context,
  private val automationRuleDao: AutomationRuleDao,
  private val reminderDao: CallReminderDao,
  private val preferencesRepository: SonicPreferencesRepository
) {
  suspend fun onCallCompleted(event: CompletedCallEvent): List<String> {
    val rules = automationRuleDao.getEnabledRules()
    if (rules.isEmpty()) return emptyList()
    val triggered = mutableListOf<String>()

    for (rule in rules) {
      val matches = when (rule.triggerType) {
        AutomationTriggerType.MISSED_CALL_FROM_CONTACT.name -> {
          event.wasMissed && (
            rule.triggerParam.isBlank() ||
              PhoneNumberUtils.numbersMatch(event.number, rule.triggerParam) ||
              (event.contactName?.contains(rule.triggerParam, ignoreCase = true) == true)
            )
        }
        AutomationTriggerType.UNKNOWN_CALLER_INCOMING.name -> {
          event.wasMissed && event.isUnknownCaller
        }
        AutomationTriggerType.CALL_ENDED.name -> true
        else -> false
      }
      if (matches) {
        executeRuleAction(rule, event.number, event.contactName)
        triggered.add(rule.name)
      }
    }
    return triggered
  }

  suspend fun checkBatteryTriggers(): List<String> {
    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      ?: return emptyList()
    val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    if (level < 0) return emptyList()
    val pct = (level * 100) / scale

    val rules = automationRuleDao.getEnabledRules()
    val triggered = mutableListOf<String>()
    val now = System.currentTimeMillis()
    for (rule in rules) {
      if (rule.triggerType == AutomationTriggerType.BATTERY_LOW.name) {
        val threshold = rule.triggerParam.toIntOrNull()?.coerceIn(5, 50) ?: 15
        if (pct <= threshold && now - rule.lastTriggeredAt > 30 * 60_000L) {
          executeRuleAction(rule, "", "Battery $pct%")
          triggered.add(rule.name)
        }
      }
    }
    return triggered
  }

  private suspend fun executeRuleAction(
    rule: AutomationRuleEntity,
    number: String,
    label: String?
  ) {
    val now = System.currentTimeMillis()
    automationRuleDao.markTriggered(rule.id, now)
    when (rule.actionType) {
      AutomationActionType.CREATE_REMINDER.name -> {
        if (number.isNotBlank()) {
          val delayMins = rule.actionParam.toIntOrNull()?.coerceIn(1, 1440) ?: 15
          val triggerAt = now + delayMins * 60_000L
          val note = "Auto-rule: ${rule.name}"
          val remId = reminderDao.insert(
            CallReminderEntity(
              phoneNumber = number,
              contactName = label,
              note = note,
              triggerAtMillis = triggerAt
            )
          )
          CallReminderReceiver.schedule(context, remId, number, label, note, triggerAt)
        }
      }
      AutomationActionType.SHOW_NOTIFICATION.name -> {
        val targetText = label?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Device" }
        CallNotificationHelper.showMissedCallNotification(
          context = context,
          number = number.ifBlank { "Automation" },
          displayName = "${rule.name}: $targetText"
        )
      }
      AutomationActionType.ENABLE_LOW_RAM.name -> {
        preferencesRepository.update { it.copy(lowRamMode = true) }
      }
    }
  }
}
