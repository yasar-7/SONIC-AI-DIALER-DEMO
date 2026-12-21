package com.example.sonicdialer.util

import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.T9MatchResult
import com.example.sonicdialer.data.local.BlockedRuleEntity

object PhoneNumberUtils {

  private val t9Map = mapOf(
    'a' to '2', 'b' to '2', 'c' to '2',
    'd' to '3', 'e' to '3', 'f' to '3',
    'g' to '4', 'h' to '4', 'i' to '4',
    'j' to '5', 'k' to '5', 'l' to '5',
    'm' to '6', 'n' to '6', 'o' to '6',
    'p' to '7', 'q' to '7', 'r' to '7', 's' to '7',
    't' to '8', 'u' to '8', 'v' to '8',
    'w' to '9', 'x' to '9', 'y' to '9', 'z' to '9'
  )

  fun normalize(raw: String): String {
    if (raw.isBlank()) return ""
    val trimmed = raw.trim()
    val hasLeadingPlus = trimmed.startsWith("+")
    val digitsOnly = buildString {
      for (ch in trimmed) {
        if (ch.isDigit() || ch == '*' || ch == '#') {
          append(ch)
        }
      }
    }
    return if (hasLeadingPlus && digitsOnly.isNotEmpty()) "+$digitsOnly" else digitsOnly
  }

  fun tailDigits(raw: String, count: Int = 10): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length > count) digits.takeLast(count) else digits
  }

  fun numbersMatch(a: String, b: String): Boolean {
    val na = normalize(a)
    val nb = normalize(b)
    if (na.isEmpty() || nb.isEmpty()) return false
    if (na == nb) return true
    val ta = tailDigits(na)
    val tb = tailDigits(nb)
    return ta.length >= 7 && tb.length >= 7 && ta == tb
  }

  fun toT9Digits(input: String): String {
    return buildString(input.length) {
      for (ch in input.lowercase()) {
        when {
          ch.isDigit() -> append(ch)
          t9Map.containsKey(ch) -> append(t9Map[ch])
        }
      }
    }
  }

  fun searchContactsT9(
    query: String,
    contacts: List<ContactItem>,
    limit: Int = 12
  ): List<T9MatchResult> {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) return emptyList()
    val digitQuery = cleanQuery.filter { it.isDigit() }
    val textQuery = cleanQuery.lowercase()
    val results = ArrayList<T9MatchResult>()

    for (contact in contacts) {
      var bestScore = 0
      var matchedNumber = contact.primaryNumber

      if (digitQuery.isNotEmpty()) {
        val nameT9 = toT9Digits(contact.displayName)
        if (nameT9.startsWith(digitQuery)) {
          bestScore = maxOf(bestScore, 100)
        } else if (nameT9.contains(digitQuery)) {
          bestScore = maxOf(bestScore, 75)
        }
        for (entry in contact.phoneNumbers) {
          val norm = entry.normalizedNumber.filter { it.isDigit() }
          if (norm.startsWith(digitQuery)) {
            bestScore = maxOf(bestScore, 95)
            matchedNumber = entry.number
          } else if (norm.contains(digitQuery)) {
            bestScore = maxOf(bestScore, 70)
            matchedNumber = entry.number
          }
        }
      }

      val lowerName = contact.displayName.lowercase()
      if (lowerName.startsWith(textQuery)) {
        bestScore = maxOf(bestScore, 105)
      } else if (lowerName.contains(textQuery)) {
        bestScore = maxOf(bestScore, 80)
      }

      if (bestScore > 0 && matchedNumber.isNotEmpty()) {
        results.add(T9MatchResult(contact, matchedNumber, bestScore))
      }
    }

    return results
      .sortedWith(compareByDescending<T9MatchResult> { it.matchScore }.thenBy { it.contact.displayName })
      .take(limit)
  }

  fun matchesBlockRule(
    number: String,
    callerName: String?,
    rule: BlockedRuleEntity
  ): Boolean {
    if (!rule.isEnabled) return false
    val normNumber = normalize(number)
    val digitsOnly = normNumber.filter { it.isDigit() }
    val normPattern = normalize(rule.pattern)
    val patternDigits = normPattern.filter { it.isDigit() }

    return when (rule.ruleType) {
      BlockRuleType.EXACT_NUMBER -> numbersMatch(normNumber, normPattern)
      BlockRuleType.SERIES_PREFIX -> {
        patternDigits.isNotEmpty() &&
          (digitsOnly.startsWith(patternDigits) || normNumber.startsWith(normPattern))
      }
      BlockRuleType.CONTAINS -> {
        patternDigits.isNotEmpty() && digitsOnly.contains(patternDigits)
      }
      BlockRuleType.COUNTRY_CODE -> {
        val codeWithPlus = if (rule.pattern.trim().startsWith("+")) {
          "+" + rule.pattern.filter { it.isDigit() }
        } else {
          "+" + patternDigits
        }
        val codeDigits = codeWithPlus.drop(1)
        codeDigits.isNotEmpty() &&
          (normNumber.startsWith(codeWithPlus) || digitsOnly.startsWith("00$codeDigits"))
      }
      BlockRuleType.NAME_MATCH -> {
        val patternText = rule.pattern.trim().lowercase()
        !callerName.isNullOrBlank() && patternText.isNotEmpty() &&
          callerName.lowercase().contains(patternText)
      }
    }
  }

  fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return "0s"
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return when {
      hrs > 0 -> String.format("%d:%02d:%02d", hrs, mins, secs)
      mins > 0 -> String.format("%d:%02d", mins, secs)
      else -> "${secs}s"
    }
  }

  fun formatCallTimer(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
      String.format(java.util.Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
      String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }
  }

  fun formatPlaybackTime(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
    return formatCallTimer(totalSeconds)
  }

  fun formatFileSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
      safe < 1024L -> "$safe B"
      safe < 1024L * 1024L -> "${safe / 1024L} KB"
      else -> String.format(java.util.Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
    }
  }
}
