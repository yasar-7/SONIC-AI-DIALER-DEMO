package com.example.sonicdialer.data.repository

import android.content.Context
import android.content.pm.PackageManager
import com.example.sonicdialer.data.local.CallerIdCacheDao
import com.example.sonicdialer.data.local.CallerIdCacheEntity
import com.example.sonicdialer.data.local.SpamReportDao
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.CallerIdentity
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class CallerIdRepository(
  private val context: Context,
  private val contactsRepository: ContactsRepository,
  private val spamReportDao: SpamReportDao,
  private val callerIdCacheDao: CallerIdCacheDao,
  private val spamBlockRepository: SpamBlockRepository
) {

  fun isTruecallerInstalled(): Boolean {
    return runCatching {
      context.packageManager.getPackageInfo("com.truecaller", 0)
      true
    }.getOrDefault(false)
  }

  suspend fun resolveCaller(
    rawNumber: String,
    telecomDisplayName: String?,
    settings: SonicSettings
  ): CallerIdentity = withContext(Dispatchers.IO) {
    val norm = PhoneNumberUtils.normalize(rawNumber)
    if (norm.isEmpty()) {
      return@withContext CallerIdentity(
        normalizedNumber = "",
        displayName = null,
        businessCategory = null,
        source = CallerIdSource.UNKNOWN,
        spamStatus = SpamStatus.UNKNOWN,
        externalStatusNote = "Private or withheld number"
      )
    }

    val contact = contactsRepository.lookupByNumber(rawNumber)
    val matchedBlockRule = spamBlockRepository.evaluateIncomingBlock(rawNumber, contact?.displayName ?: telecomDisplayName)
    val spamReport = spamReportDao.findByNumber(norm)

    val spamStatus = when {
      matchedBlockRule != null -> SpamStatus.BLOCKED
      spamReport != null -> spamReport.status
      contact != null -> SpamStatus.CLEAN
      else -> SpamStatus.UNKNOWN
    }

    if (contact != null && !contact.displayName.isNullOrBlank()) {
      return@withContext CallerIdentity(
        normalizedNumber = norm,
        displayName = contact.displayName,
        businessCategory = null,
        source = CallerIdSource.CONTACTS,
        spamStatus = spamStatus,
        reportCount = spamReport?.reportCount ?: 0,
        photoUri = contact.photoUri
      )
    }

    // Check genuine Telecom / Carrier / Google CNAP name if system supplied one
    if (!telecomDisplayName.isNullOrBlank() && !PhoneNumberUtils.numbersMatch(telecomDisplayName, rawNumber)) {
      return@withContext CallerIdentity(
        normalizedNumber = norm,
        displayName = telecomDisplayName,
        businessCategory = null,
        source = CallerIdSource.GOOGLE_CARRIER,
        spamStatus = spamStatus,
        reportCount = spamReport?.reportCount ?: 0
      )
    }

    if (!settings.externalLookupEnabled) {
      return@withContext CallerIdentity(
        normalizedNumber = norm,
        displayName = null,
        businessCategory = null,
        source = CallerIdSource.UNKNOWN,
        spamStatus = spamStatus,
        reportCount = spamReport?.reportCount ?: 0,
        externalStatusNote = "External caller lookup disabled in Settings"
      )
    }

    // Check fresh cache (24h)
    val cached = callerIdCacheDao.findByNumber(norm)
    val dayMillis = 24L * 60 * 60 * 1000
    if (cached != null && (System.currentTimeMillis() - cached.fetchedAt) < dayMillis) {
      return@withContext CallerIdentity(
        normalizedNumber = norm,
        displayName = cached.displayName,
        businessCategory = cached.businessCategory,
        source = cached.source,
        spamStatus = if (spamStatus != SpamStatus.UNKNOWN) spamStatus else cached.spamStatus,
        reportCount = spamReport?.reportCount ?: 0,
        externalStatusNote = cached.externalStatusNote
      )
    }

    // Authorized user-configured external HTTPS lookup endpoint (never scrape private DBs)
    val template = settings.externalLookupUrlTemplate.trim()
    if (template.startsWith("https://") && template.contains("{number}")) {
      val fetched = queryAuthorizedExternalEndpoint(template, norm)
      if (fetched != null) {
        callerIdCacheDao.upsert(
          CallerIdCacheEntity(
            normalizedNumber = norm,
            displayName = fetched.displayName,
            businessCategory = fetched.businessCategory,
            source = fetched.source,
            spamStatus = fetched.spamStatus,
            externalStatusNote = fetched.externalStatusNote
          )
        )
        return@withContext fetched.copy(
          spamStatus = if (spamStatus != SpamStatus.UNKNOWN) spamStatus else fetched.spamStatus,
          reportCount = spamReport?.reportCount ?: 0
        )
      }
    }

    val statusMsg = buildString {
      if (isTruecallerInstalled()) {
        append("Truecaller installed, public lookup API not authorized")
      } else {
        append("Truecaller / Google external lookup unavailable")
      }
      if (template.isBlank()) {
        append(" — configure authorized lookup URL in Shield settings")
      }
    }

    CallerIdentity(
      normalizedNumber = norm,
      displayName = null,
      businessCategory = null,
      source = CallerIdSource.UNKNOWN,
      spamStatus = spamStatus,
      reportCount = spamReport?.reportCount ?: 0,
      externalStatusNote = statusMsg
    )
  }

  private fun queryAuthorizedExternalEndpoint(
    urlTemplate: String,
    normalizedNumber: String
  ): CallerIdentity? {
    return runCatching {
      val encoded = URLEncoder.encode(normalizedNumber, "UTF-8")
      val url = URL(urlTemplate.replace("{number}", encoded))
      val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 2500
        readTimeout = 2500
        setRequestProperty("Accept", "application/json")
      }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val name = json.optString("name").takeIf { it.isNotBlank() }
        val category = json.optString("category").takeIf { it.isNotBlank() }
        val sourceRaw = json.optString("source").lowercase()
        val source = when {
          sourceRaw.contains("truecaller") -> CallerIdSource.TRUECALLER
          sourceRaw.contains("google") -> CallerIdSource.GOOGLE_CARRIER
          else -> CallerIdSource.EXTERNAL_LOOKUP
        }
        val spamFlag = json.optBoolean("spam", false)
        val spamReports = json.optInt("spamScore", 0)
        val spamStatus = when {
          spamFlag && spamReports >= 3 -> SpamStatus.REPORTED_SPAM
          spamFlag -> SpamStatus.SUSPICIOUS
          name != null -> SpamStatus.CLEAN
          else -> SpamStatus.UNKNOWN
        }
        CallerIdentity(
          normalizedNumber = normalizedNumber,
          displayName = name,
          businessCategory = category,
          source = source,
          spamStatus = spamStatus,
          externalStatusNote = if (name == null) "No record returned by external lookup" else null
        )
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }
}
