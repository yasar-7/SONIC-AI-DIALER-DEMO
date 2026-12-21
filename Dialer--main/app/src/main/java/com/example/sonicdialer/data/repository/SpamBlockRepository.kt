package com.example.sonicdialer.data.repository

import android.content.Context
import android.provider.BlockedNumberContract
import android.telecom.TelecomManager
import com.example.sonicdialer.data.local.BlockedRuleDao
import com.example.sonicdialer.data.local.BlockedRuleEntity
import com.example.sonicdialer.data.local.SpamReportDao
import com.example.sonicdialer.data.local.SpamReportEntity
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class SpamBlockRepository(
  private val context: Context,
  private val blockedRuleDao: BlockedRuleDao,
  private val spamReportDao: SpamReportDao
) {
  val rulesFlow: Flow<List<BlockedRuleEntity>> = blockedRuleDao.observeAll()
  val spamReportsFlow: Flow<List<SpamReportEntity>> = spamReportDao.observeAll()

  suspend fun addRule(
    type: BlockRuleType,
    pattern: String,
    label: String = ""
  ): Long = withContext(Dispatchers.IO) {
    val trimmed = pattern.trim()
    val id = blockedRuleDao.insert(
      BlockedRuleEntity(
        ruleType = type,
        pattern = trimmed,
        label = label.ifBlank { type.label }
      )
    )
    if (type == BlockRuleType.EXACT_NUMBER) {
      syncSystemBlockIfDefault(trimmed, block = true)
    }
    id
  }

  suspend fun toggleRule(id: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
    blockedRuleDao.setEnabled(id, enabled)
  }

  suspend fun deleteRule(rule: BlockedRuleEntity) = withContext(Dispatchers.IO) {
    blockedRuleDao.deleteById(rule.id)
    if (rule.ruleType == BlockRuleType.EXACT_NUMBER) {
      syncSystemBlockIfDefault(rule.pattern, block = false)
    }
  }

  suspend fun reportSpam(
    rawNumber: String,
    category: String = "SPAM",
    notes: String = "",
    markSuspectedFraudWithEvidence: Boolean = false
  ) = withContext(Dispatchers.IO) {
    val norm = PhoneNumberUtils.normalize(rawNumber)
    if (norm.isEmpty()) return@withContext
    val existing = spamReportDao.findByNumber(norm)
    val nextCount = (existing?.reportCount ?: 0) + 1
    // Only mark suspected fraud if user explicitly provided fraud evidence / category
    val status = when {
      markSuspectedFraudWithEvidence && notes.isNotBlank() -> SpamStatus.SUSPICIOUS
      nextCount >= 2 || existing != null -> SpamStatus.REPORTED_SPAM
      else -> SpamStatus.REPORTED_SPAM
    }
    spamReportDao.upsert(
      SpamReportEntity(
        normalizedNumber = norm,
        reportCount = nextCount,
        category = category,
        status = status,
        source = "LOCAL",
        notes = notes,
        lastReportedAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun clearSpamReport(rawNumber: String) = withContext(Dispatchers.IO) {
    val norm = PhoneNumberUtils.normalize(rawNumber)
    if (norm.isNotEmpty()) spamReportDao.deleteByNumber(norm)
  }

  suspend fun evaluateIncomingBlock(number: String, callerName: String?): BlockedRuleEntity? =
    withContext(Dispatchers.IO) {
      val rules = blockedRuleDao.getEnabledRules()
      val matched = rules.firstOrNull { PhoneNumberUtils.matchesBlockRule(number, callerName, it) }
      if (matched != null) {
        blockedRuleDao.incrementHit(matched.id)
      }
      matched
    }

  private fun syncSystemBlockIfDefault(number: String, block: Boolean) {
    val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return
    val isDefault = runCatching { telecom.defaultDialerPackage == context.packageName }.getOrDefault(false)
    if (!isDefault) return
    runCatching {
      if (BlockedNumberContract.canCurrentUserBlockNumbers(context)) {
        if (block) {
          val values = android.content.ContentValues().apply {
            put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number)
          }
          context.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values)
        } else {
          BlockedNumberContract.unblock(context, number)
        }
      }
    }
  }
}
