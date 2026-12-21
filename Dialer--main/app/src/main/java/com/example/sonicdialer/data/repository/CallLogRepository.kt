package com.example.sonicdialer.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.local.BlockedRuleDao
import com.example.sonicdialer.data.local.SpamReportDao
import com.example.sonicdialer.data.model.CallLogItem
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CallLogRepository(
  private val context: Context,
  private val spamReportDao: SpamReportDao,
  private val blockedRuleDao: BlockedRuleDao
) {

  fun hasCallLogPermissions(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
      PackageManager.PERMISSION_GRANTED

  fun hasWriteCallLogPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) ==
      PackageManager.PERMISSION_GRANTED

  suspend fun loadCallLog(limit: Int = 250): List<CallLogItem> = withContext(Dispatchers.IO) {
    if (!hasCallLogPermissions()) return@withContext emptyList()

    val enabledRules = blockedRuleDao.getEnabledRules()
    val projection = arrayOf(
      CallLog.Calls._ID,
      CallLog.Calls.NUMBER,
      CallLog.Calls.CACHED_NAME,
      CallLog.Calls.CACHED_PHOTO_URI,
      CallLog.Calls.TYPE,
      CallLog.Calls.DATE,
      CallLog.Calls.DURATION,
      CallLog.Calls.PHONE_ACCOUNT_ID
    )

    val list = ArrayList<CallLogItem>(minOf(limit, 64))
    runCatching {
      context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        projection,
        null,
        null,
        "${CallLog.Calls.DATE} DESC"
      )?.use { cursor ->
        val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
        val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
        val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
        val photoIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
        val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
        val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
        val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
        val accIdx = cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)

        while (cursor.moveToNext() && list.size < limit) {
          val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
          val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
          val norm = PhoneNumberUtils.normalize(number)
          val cachedName = if (nameIdx >= 0) cursor.getString(nameIdx) else null
          val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
          val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
          val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
          val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
          val accountId = if (accIdx >= 0) cursor.getString(accIdx) else null

          val simSlot = when {
            accountId == null -> null
            accountId.endsWith("0") || accountId.contains("sim1", ignoreCase = true) -> 0
            accountId.endsWith("1") || accountId.contains("sim2", ignoreCase = true) -> 1
            else -> null
          }

          val spamReport = if (norm.isNotEmpty()) spamReportDao.findByNumber(norm) else null
          val matchesBlock = enabledRules.any {
            PhoneNumberUtils.matchesBlockRule(number, cachedName, it)
          }

          val spamStatus = when {
            type == CallLog.Calls.BLOCKED_TYPE || matchesBlock -> SpamStatus.BLOCKED
            spamReport != null -> spamReport.status
            !cachedName.isNullOrBlank() -> SpamStatus.CLEAN
            else -> SpamStatus.UNKNOWN
          }

          val idSource = if (!cachedName.isNullOrBlank()) CallerIdSource.CONTACTS else CallerIdSource.UNKNOWN

          list.add(
            CallLogItem(
              id = id,
              number = number.ifBlank { "Private / Unknown" },
              normalizedNumber = norm,
              cachedName = cachedName,
              photoUri = photoUri,
              callType = type,
              dateMillis = date,
              durationSeconds = duration,
              simSlotIndex = simSlot,
              simDisplayLabel = simSlot?.let { "SIM ${it + 1}" },
              callerIdSource = idSource,
              spamStatus = spamStatus
            )
          )
        }
      }
    }
    list
  }

  suspend fun deleteCallLogEntry(id: Long): Boolean = withContext(Dispatchers.IO) {
    if (!hasWriteCallLogPermission()) return@withContext false
    runCatching {
      context.contentResolver.delete(
        CallLog.Calls.CONTENT_URI,
        "${CallLog.Calls._ID} = ?",
        arrayOf(id.toString())
      ) > 0
    }.getOrDefault(false)
  }

  suspend fun clearAllCallLog(): Boolean = withContext(Dispatchers.IO) {
    if (!hasWriteCallLogPermission()) return@withContext false
    runCatching {
      context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
    }.getOrDefault(false)
  }
}
