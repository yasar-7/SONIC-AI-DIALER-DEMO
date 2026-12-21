package com.example.sonicdialer.ai

import com.example.sonicdialer.data.model.ContactItem
import java.text.Normalizer
import kotlin.math.min

/**
 * Pure Kotlin Unicode, emoji, Tamil/Tanglish kinship, and fuzzy name matcher.
 * Normalizes contact names purely in memory for matching — never alters saved contacts.
 */
object ContactNameMatcher {

  private val COMBINING_MARKS = Regex("\\p{Mn}+")
  private val MULTI_SPACE = Regex("\\s+")

  private val KINSHIP_ALIASES: Map<String, List<String>> = mapOf(
    "அம்மா" to listOf("amma", "mom", "mother", "mummy", "ma"),
    "amma" to listOf("அம்மா", "mom", "mother", "mummy"),
    "mom" to listOf("amma", "அம்மா", "mother"),
    "mother" to listOf("amma", "அம்மா", "mom"),
    "அப்பா" to listOf("appa", "dad", "father", "papa", "daddy"),
    "appa" to listOf("அப்பா", "dad", "father", "papa"),
    "dad" to listOf("appa", "அப்பா", "father"),
    "father" to listOf("appa", "அப்பா", "dad"),
    "அண்ணா" to listOf("anna", "bro", "brother", "annan"),
    "anna" to listOf("அண்ணா", "bro", "brother", "annan"),
    "அக்கா" to listOf("akka", "sis", "sister"),
    "akka" to listOf("அக்கா", "sis", "sister"),
    "தம்பி" to listOf("thambi", "brother", "bro"),
    "thambi" to listOf("தம்பி", "brother"),
    "தங்கை" to listOf("thangai", "sister", "sis"),
    "thangai" to listOf("தங்கை", "sister"),
    "மாமா" to listOf("mama", "uncle"),
    "mama" to listOf("மாமா", "uncle"),
    "நண்பன்" to listOf("friend", "nanban", "machan")
  )

  /**
   * Strips emojis, pictographs, variation selectors, hearts, punctuation, and combining diacritics,
   * preserving Unicode letters (Latin, Tamil, etc.) and digits in lowercase single-spaced form.
   */
  fun normalizeForMatching(raw: String): String {
    if (raw.isBlank()) return ""
    val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFKD)
    val noMarks = COMBINING_MARKS.replace(decomposed, "")
    val sb = StringBuilder(noMarks.length)
    var idx = 0
    while (idx < noMarks.length) {
      val cp = noMarks.codePointAt(idx)
      val charCount = Character.charCount(cp)
      when {
        Character.isLetterOrDigit(cp) -> sb.appendCodePoint(Character.toLowerCase(cp))
        Character.isWhitespace(cp) -> sb.append(' ')
        else -> {
          // Skip emojis, hearts, stars, variation selectors, symbols, punctuation
          if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') {
            sb.append(' ')
          }
        }
      }
      idx += charCount
    }
    return MULTI_SPACE.replace(sb.toString(), " ").trim()
  }

  fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    var prev = IntArray(b.length + 1) { it }
    var curr = IntArray(b.length + 1)
    for (i in 1..a.length) {
      curr[0] = i
      for (j in 1..b.length) {
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
      }
      val tmp = prev
      prev = curr
      curr = tmp
    }
    return prev[b.length]
  }

  fun matchContacts(query: String, contacts: List<ContactItem>): List<ContactItem> {
    val normQuery = normalizeForMatching(query)
    val rawLower = query.trim().lowercase()
    if (normQuery.isBlank() && rawLower.isBlank()) return emptyList()

    val candidateTerms = LinkedHashSet<String>().apply {
      if (normQuery.isNotBlank()) add(normQuery)
      if (rawLower.isNotBlank()) add(rawLower)
      KINSHIP_ALIASES[normQuery]?.forEach { add(normalizeForMatching(it)) }
      KINSHIP_ALIASES[rawLower]?.forEach { add(normalizeForMatching(it)) }
    }.filter { it.isNotBlank() }

    val normalizedPairs = contacts.map { contact ->
      val normName = normalizeForMatching(contact.displayName)
      val tokens = normName.split(' ').filter { it.isNotBlank() }
      Triple(contact, normName, tokens)
    }

    // Tier 1: Exact normalized full name or exact single token match (e.g. "Srikanth❤️" == "srikanth")
    val exactMatches = normalizedPairs.filter { (_, normName, tokens) ->
      candidateTerms.any { term ->
        normName == term || tokens.any { it == term }
      }
    }.map { it.first }
    if (exactMatches.isNotEmpty()) return exactMatches

    // Tier 2: Starts-with on full normalized name or any word token
    val startsMatches = normalizedPairs.filter { (_, normName, tokens) ->
      candidateTerms.any { term ->
        normName.startsWith(term) || tokens.any { it.startsWith(term) }
      }
    }.map { it.first }

    // Tier 3: Substring contains on normalized name or phone number
    val containsMatches = normalizedPairs.filter { (contact, normName, _) ->
      !startsMatches.contains(contact) && candidateTerms.any { term ->
        normName.contains(term) ||
          contact.displayName.lowercase().contains(term) ||
          contact.phoneNumbers.any { pn ->
            pn.normalizedNumber.contains(term) || pn.number.contains(term)
          }
      }
    }.map { it.first }

    val directHits = startsMatches + containsMatches
    if (directHits.isNotEmpty()) return directHits

    // Tier 4: Fuzzy Levenshtein tolerance for typos on queries >= 4 chars
    if (normQuery.length < 4) return emptyList()
    val maxDist = if (normQuery.length >= 7) 2 else 1
    return normalizedPairs.mapNotNull { (contact, normName, tokens) ->
      val fullDist = if (normName.isNotBlank()) levenshteinDistance(normQuery, normName) else Int.MAX_VALUE
      val bestTokenDist = tokens.minOfOrNull { tok ->
        if (tok.length >= 3) levenshteinDistance(normQuery, tok) else Int.MAX_VALUE
      } ?: Int.MAX_VALUE
      val best = min(fullDist, bestTokenDist)
      if (best <= maxDist) contact to best else null
    }.sortedBy { it.second }.map { it.first }
  }
}
