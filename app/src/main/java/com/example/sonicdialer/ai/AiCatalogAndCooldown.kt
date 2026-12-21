package com.example.sonicdialer.ai

import com.example.sonicdialer.data.model.AiProviderOption
import java.util.concurrent.ConcurrentHashMap

data class AiModelSpec(
  val id: String,
  val label: String,
  val supportsVision: Boolean,
  val isFreeTier: Boolean,
  val note: String = ""
)

object AiModelCatalog {
  fun modelsFor(provider: AiProviderOption): List<AiModelSpec> = when (provider) {
    AiProviderOption.GEMINI -> listOf(
      AiModelSpec("gemini-2.5-flash", "Gemini 2.5 Flash", supportsVision = true, isFreeTier = true, note = "Fast free vision & chat"),
      AiModelSpec("gemini-2.0-flash", "Gemini 2.0 Flash", supportsVision = true, isFreeTier = true, note = "Stable free tier"),
      AiModelSpec("gemini-2.0-flash-lite", "Gemini 2.0 Flash-Lite", supportsVision = true, isFreeTier = true, note = "Low latency")
    )
    AiProviderOption.GROQ -> listOf(
      AiModelSpec("llama-3.3-70b-versatile", "Llama 3.3 70B Versatile", supportsVision = false, isFreeTier = true, note = "Fast free text chat"),
      AiModelSpec("llama-3.1-8b-instant", "Llama 3.1 8B Instant", supportsVision = false, isFreeTier = true, note = "Ultra fast free tier"),
      AiModelSpec("meta-llama/llama-4-scout-17b-16e-instruct", "Llama 4 Scout 17B Vision", supportsVision = true, isFreeTier = true, note = "Free multimodal vision")
    )
    AiProviderOption.OPENROUTER -> listOf(
      AiModelSpec("google/gemini-2.0-flash-exp:free", "Gemini 2.0 Flash Exp (:free)", supportsVision = true, isFreeTier = true, note = "Free vision & chat"),
      AiModelSpec("qwen/qwen2.5-vl-32b-instruct:free", "Qwen 2.5 VL 32B (:free)", supportsVision = true, isFreeTier = true, note = "Free vision model"),
      AiModelSpec("meta-llama/llama-3.3-70b-instruct:free", "Llama 3.3 70B (:free)", supportsVision = false, isFreeTier = true, note = "Free text chat"),
      AiModelSpec("deepseek/deepseek-chat-v3-0324:free", "DeepSeek V3 (:free)", supportsVision = false, isFreeTier = true, note = "Free text chat")
    )
    AiProviderOption.CLOUDFLARE_WORKERS_AI -> listOf(
      AiModelSpec("@cf/meta/llama-3.1-8b-instruct", "Llama 3.1 8B (@cf)", supportsVision = false, isFreeTier = true, note = "Free Cloudflare neurons"),
      AiModelSpec("@cf/meta/llama-3.3-70b-instruct-fp8-fast", "Llama 3.3 70B Fast (@cf)", supportsVision = false, isFreeTier = true, note = "Free tier"),
      AiModelSpec("@cf/meta/llama-3.2-11b-vision-instruct", "Llama 3.2 11B Vision (@cf)", supportsVision = true, isFreeTier = true, note = "Free Cloudflare vision")
    )
    AiProviderOption.OPENAI_COMPATIBLE -> listOf(
      AiModelSpec("gpt-4o-mini", "GPT-4o Mini", supportsVision = true, isFreeTier = false, note = "Paid API")
    )
    AiProviderOption.CUSTOM -> emptyList()
  }

  fun bestFreeTextModel(provider: AiProviderOption): String =
    modelsFor(provider).firstOrNull { it.isFreeTier }?.id ?: provider.defaultModel

  fun bestFreeVisionModel(provider: AiProviderOption): String? =
    modelsFor(provider).firstOrNull { it.isFreeTier && it.supportsVision }?.id
}

object FreeModelPolicy {
  private val PAID_MODEL_MARKERS = listOf(
    "gpt-4", "gpt-5", "o1", "o3", "claude-", "sonnet", "opus", "gemini-1.5-pro", "gemini-2.5-pro"
  )

  fun isModelFreeEligible(provider: AiProviderOption, model: String): Boolean {
    val clean = model.trim().ifBlank { provider.defaultModel }.lowercase()
    return when (provider) {
      AiProviderOption.GEMINI ->
        clean.startsWith("gemini") &&
          !clean.contains("pro-002") &&
          !clean.contains("ultra") &&
          !clean.contains("2.5-pro")
      AiProviderOption.GROQ ->
        clean.contains("llama") ||
          clean.contains("gemma") ||
          clean.contains("qwen") ||
          clean.contains("mixtral") ||
          clean.contains("deepseek-r1-distill")
      AiProviderOption.OPENROUTER ->
        clean.endsWith(":free")
      AiProviderOption.CLOUDFLARE_WORKERS_AI ->
        clean.startsWith("@cf/") || clean.startsWith("@hf/")
      AiProviderOption.OPENAI_COMPATIBLE,
      AiProviderOption.CUSTOM -> false
    }
  }

  fun validate(
    provider: AiProviderOption,
    model: String,
    freeOnlyMode: Boolean
  ): String? {
    if (!freeOnlyMode) return null
    if (!provider.supportsFreeTier) {
      return "${provider.label} is blocked in FREE ONLY mode. Switch to Gemini, Groq, OpenRouter (:free), or Cloudflare Workers AI, or turn off FREE ONLY."
    }
    if (!isModelFreeEligible(provider, model)) {
      val hint = when (provider) {
        AiProviderOption.OPENROUTER -> "OpenRouter requires a ':free' model suffix in FREE ONLY mode (e.g. google/gemini-2.0-flash-exp:free)."
        AiProviderOption.CLOUDFLARE_WORKERS_AI -> "Cloudflare Workers AI free tier requires a '@cf/' or '@hf/' model ID."
        else -> "Model '$model' is not in the free tier list for ${provider.label}."
      }
      return "Blocked by FREE ONLY mode: $hint"
    }
    val lower = model.trim().lowercase()
    if (provider != AiProviderOption.OPENROUTER && PAID_MODEL_MARKERS.any { lower.contains(it) }) {
      return "Blocked by FREE ONLY mode: '$model' appears to be a paid model."
    }
    return null
  }
}

class AiCooldownTracker {
  private val cooldownUntilMs = ConcurrentHashMap<AiProviderOption, Long>()
  private val cooldownReason = ConcurrentHashMap<AiProviderOption, String>()

  fun markCooldown(provider: AiProviderOption, httpStatus: Int, nowMs: Long = System.currentTimeMillis()) {
    val durationMs = when (httpStatus) {
      402 -> 30 * 60_000L // 30 minutes for exhausted credits/payment required
      429 -> 90_000L      // 90 seconds for rate limit
      404 -> 30_000L      // 30 seconds for missing model/endpoint
      else -> 45_000L
    }
    cooldownUntilMs[provider] = nowMs + durationMs
    cooldownReason[provider] = when (httpStatus) {
      402 -> "Quota/credits required (HTTP 402)"
      429 -> "Rate limit cooldown (HTTP 429)"
      404 -> "Endpoint/model not found (HTTP 404)"
      else -> "Temporary cooldown (HTTP $httpStatus)"
    }
  }

  fun isInCooldown(provider: AiProviderOption, nowMs: Long = System.currentTimeMillis()): Boolean {
    val until = cooldownUntilMs[provider] ?: return false
    if (nowMs >= until) {
      cooldownUntilMs.remove(provider)
      cooldownReason.remove(provider)
      return false
    }
    return true
  }

  fun remainingCooldownSec(provider: AiProviderOption, nowMs: Long = System.currentTimeMillis()): Int {
    val until = cooldownUntilMs[provider] ?: return 0
    val rem = ((until - nowMs) / 1000L).toInt()
    return if (rem <= 0) {
      cooldownUntilMs.remove(provider)
      cooldownReason.remove(provider)
      0
    } else rem
  }

  fun reasonFor(provider: AiProviderOption): String? = cooldownReason[provider]

  fun clearCooldown(provider: AiProviderOption) {
    cooldownUntilMs.remove(provider)
    cooldownReason.remove(provider)
  }

  fun getActiveCooldowns(nowMs: Long = System.currentTimeMillis()): Map<AiProviderOption, Int> {
    return AiProviderOption.entries.mapNotNull { p ->
      val sec = remainingCooldownSec(p, nowMs)
      if (sec > 0) p to sec else null
    }.toMap()
  }
}
