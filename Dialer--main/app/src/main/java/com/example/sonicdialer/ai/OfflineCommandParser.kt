package com.example.sonicdialer.ai

import com.example.sonicdialer.data.model.ContactItem

enum class CallVoiceControl(val label: String) {
  MUTE("Mute microphone"),
  UNMUTE("Unmute microphone"),
  SPEAKER_ON("Turn speaker on"),
  SPEAKER_OFF("Turn speaker off"),
  END_CALL("End active call"),
  TOGGLE_RECORD("Toggle call recording")
}

sealed interface ParsedAssistantIntent {
  data class PlaceCallCandidate(
    val query: String,
    val resolvedNumber: String?,
    val matchedContact: ContactItem?,
    val ambiguousMatches: List<ContactItem>
  ) : ParsedAssistantIntent

  data object CallLastNumber : ParsedAssistantIntent
  data object ShowMissedCalls : ParsedAssistantIntent
  data object ShowYesterdayCalls : ParsedAssistantIntent
  data class ShowCallHistory(val contactQuery: String?) : ParsedAssistantIntent
  data class SearchContact(val query: String) : ParsedAssistantIntent
  data class ControlActiveCall(val control: CallVoiceControl) : ParsedAssistantIntent
  data class CreateReminder(
    val targetQuery: String,
    val note: String,
    val delayMinutes: Int
  ) : ParsedAssistantIntent

  data class NavigateScreen(val route: String, val label: String) : ParsedAssistantIntent
  data object SummarizeNotes : ParsedAssistantIntent
  data class ConversationalFallback(val cleanText: String) : ParsedAssistantIntent
}

/**
 * Deterministic multilingual offline command parser supporting:
 * - English
 * - Tamil Unicode (தமிழ்)
 * - Tanglish (romanized Tamil + English)
 *
 * Uses ContactNameMatcher to tolerate emojis, symbols, and fuzzy variations without altering saved contacts.
 */
object OfflineCommandParser {

  private val CALL_WORDS_EN = listOf("call ", "dial ", "phone ", "ring ")
  private val CALL_WORDS_TANGLISH = listOf("call pannu", "phone podu", "phone pannu", "kuppidu", "koopdu", "podu")
  private val CALL_WORDS_TAMIL = listOf("அழை", "கால்", "போன்", "பேசு")

  private val CALL_LAST_PHRASES = listOf(
    "call the last number", "call last number", "dial last number", "redial",
    "call back", "last number ku call", "last call", "கடைசி எண்"
  )

  private val YESTERDAY_KEYWORDS = listOf(
    "yesterday's call", "yesterday call", "yesterday calls", "calls yesterday",
    "nethu call", "நேற்று"
  )

  private val RECORDINGS_KEYWORDS = listOf(
    "show recording", "show recordings", "open recording", "call recording",
    "call recordings", "recordings", "பதிவுகள்"
  )

  private val MISSED_KEYWORDS = listOf(
    "missed call", "missed calls", "missed",
    "miss aana", "missed aacha", "miss call",
    "மிஸ்டு", "தவறிய"
  )

  private val HISTORY_KEYWORDS = listOf(
    "call history", "call log", "recents", "recent calls",
    "history kaattu", "call list", "call details",
    "பட்டியல்", "வரலாறு"
  )

  private val REMINDER_KEYWORDS = listOf(
    "remind", "reminder", "call back later", "nyabagam", "remember",
    "நினைவூட்ட", "நினைவூட்டு"
  )

  fun parse(rawInput: String, contacts: List<ContactItem>): ParsedAssistantIntent {
    val clean = rawInput.trim()
    if (clean.isEmpty()) return ParsedAssistantIntent.ConversationalFallback("")
    val lower = clean.lowercase()

    // 1. Live call control intents (Mute, Speaker, Cut/End, Record)
    detectActiveCallControl(lower)?.let { return ParsedAssistantIntent.ControlActiveCall(it) }

    // 2. Redial / Last number / Call back
    if (CALL_LAST_PHRASES.any { lower.contains(it) }) {
      return ParsedAssistantIntent.CallLastNumber
    }

    // 3. Recordings & Navigation intents
    if (RECORDINGS_KEYWORDS.any { lower.contains(it) }) {
      return ParsedAssistantIntent.NavigateScreen("shield", "Shield & Recordings")
    }
    when {
      lower.contains("theme") || lower.contains("தீம்") || lower.contains("வண்ணம்") -> {
        return ParsedAssistantIntent.NavigateScreen("theme_studio", "Theme Studio")
      }
      lower.contains("analytics") || lower.contains("stats") || lower.contains("insight") -> {
        return ParsedAssistantIntent.NavigateScreen("analytics", "Analytics & Rules")
      }
      lower.contains("setting") || lower.contains("அமைப்பு") -> {
        return ParsedAssistantIntent.NavigateScreen("settings", "Settings")
      }
      lower.contains("summary") || lower.contains("summarize") || lower.contains("notes") || lower.contains("சுருக்கம்") -> {
        return ParsedAssistantIntent.SummarizeNotes
      }
    }

    // 4. Yesterday calls, Missed calls & Call history
    if (YESTERDAY_KEYWORDS.any { lower.contains(it) } ||
      (lower.contains("yesterday") && lower.contains("call"))
    ) {
      return ParsedAssistantIntent.ShowYesterdayCalls
    }
    if (MISSED_KEYWORDS.any { lower.contains(it) }) {
      return ParsedAssistantIntent.ShowMissedCalls
    }
    if (HISTORY_KEYWORDS.any { lower.contains(it) }) {
      val namePart = extractTargetName(clean)
      return ParsedAssistantIntent.ShowCallHistory(namePart.takeIf { it.isNotBlank() })
    }

    // 5. Reminder intents
    if (REMINDER_KEYWORDS.any { lower.contains(it) }) {
      val mins = Regex("""(\d+)\s*(min|minute|minutes|நிமிட)""").find(lower)
        ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 1440) ?: 15
      val target = extractTargetName(clean).ifBlank { "Callback" }
      return ParsedAssistantIntent.CreateReminder(
        targetQuery = target,
        note = clean,
        delayMinutes = mins
      )
    }

    // 6. Call placement intents (English / Tamil / Tanglish)
    val isCallCommand = CALL_WORDS_EN.any { lower.startsWith(it) || lower.contains(" $it") } ||
      CALL_WORDS_TANGLISH.any { lower.contains(it) } ||
      CALL_WORDS_TAMIL.any { lower.contains(it) }

    if (isCallCommand) {
      val targetQuery = extractCallTarget(clean)
      val digitsOnly = targetQuery.filter { it.isDigit() || it == '+' }
      if (digitsOnly.length >= 3 && digitsOnly.count { it.isDigit() } >= 3 && targetQuery.none { it.isLetter() }) {
        return ParsedAssistantIntent.PlaceCallCandidate(
          query = targetQuery,
          resolvedNumber = digitsOnly,
          matchedContact = null,
          ambiguousMatches = emptyList()
        )
      }
      val matches = findMatchingContacts(targetQuery, contacts)
      return when {
        matches.size == 1 -> ParsedAssistantIntent.PlaceCallCandidate(
          query = targetQuery,
          resolvedNumber = matches.first().primaryNumber,
          matchedContact = matches.first(),
          ambiguousMatches = emptyList()
        )
        matches.size > 1 -> ParsedAssistantIntent.PlaceCallCandidate(
          query = targetQuery,
          resolvedNumber = null,
          matchedContact = null,
          ambiguousMatches = matches.take(5)
        )
        else -> ParsedAssistantIntent.PlaceCallCandidate(
          query = targetQuery,
          resolvedNumber = null,
          matchedContact = null,
          ambiguousMatches = emptyList()
        )
      }
    }

    // 7. Direct contact lookup ("search ...", "find ...", or single contact name match)
    if (lower.startsWith("search ") || lower.startsWith("find ") || lower.contains("number ")) {
      return ParsedAssistantIntent.SearchContact(extractTargetName(clean))
    }

    val directMatches = findMatchingContacts(clean, contacts)
    if (directMatches.isNotEmpty() && clean.length in 2..32) {
      return ParsedAssistantIntent.SearchContact(clean)
    }

    return ParsedAssistantIntent.ConversationalFallback(clean)
  }

  private fun detectActiveCallControl(lower: String): CallVoiceControl? {
    return when {
      lower.contains("unmute") || lower.contains("mic on") || lower.contains("மியூட் ஆஃப்") ->
        CallVoiceControl.UNMUTE
      lower.contains("mute") || lower.contains("mic off") || lower.contains("மியூட்") ->
        CallVoiceControl.MUTE
      lower.contains("speaker off") || lower.contains("earpiece") ->
        CallVoiceControl.SPEAKER_OFF
      lower.contains("speaker on") || lower.contains("speaker") || lower.contains("ஸ்பீக்கர்") ->
        CallVoiceControl.SPEAKER_ON
      lower.contains("end call") || lower.contains("cut call") || lower.contains("call cut") ||
        lower.contains("hang up") || lower.contains("கட் பண்ணு") ->
        CallVoiceControl.END_CALL
      (lower.contains("start record") || lower.contains("stop record") || lower.contains("toggle record") || lower.contains("பதிவு")) &&
        !lower.contains("show recording") ->
        CallVoiceControl.TOGGLE_RECORD
      else -> null
    }
  }

  private fun extractCallTarget(raw: String): String {
    var result = raw.trim()
    val stripPatterns = listOf(
      "call pannu", "phone podu", "phone pannu", "kuppidu", "koopdu",
      "please call", "call", "dial", "phone", "ring",
      "அழை", "கால் பண்ணு", "கால்", "போன் பண்ணு", "போன்", "பேசு"
    )
    for (p in stripPatterns) {
      result = result.replace(Regex("(?i)\\b${Regex.escape(p)}\\b"), " ")
      result = result.replace(p, " ")
    }
    result = result.replace(Regex("(?i)\\b(ku|kku|ukku|to|number|please|pls|da|machan|bro)\\b"), " ")
    return result.replace(Regex("\\s+"), " ").trim()
  }

  private fun extractTargetName(raw: String): String {
    var result = raw.trim()
    val noise = listOf(
      "show", "open", "missed", "calls", "call", "history", "log", "recents",
      "search", "find", "contact", "remind", "reminder", "me", "to", "in",
      "minutes", "minute", "min", "kaattu", "pannu", "vai", "ku", "kku", "about"
    )
    for (w in noise) {
      result = result.replace(Regex("(?i)\\b${Regex.escape(w)}\\b"), " ")
    }
    result = result.replace(Regex("\\b\\d+\\b"), " ")
    return result.replace(Regex("\\s+"), " ").trim()
  }

  fun findMatchingContacts(query: String, contacts: List<ContactItem>): List<ContactItem> {
    return ContactNameMatcher.matchContacts(query, contacts)
  }
}
