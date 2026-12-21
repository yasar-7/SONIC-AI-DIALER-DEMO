package com.example.sonicdialer.ai

import com.example.sonicdialer.data.model.AiProviderOption
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeJsonSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

data class AiRequestSpec(
  val endpointUrl: String,
  val headers: Map<String, String>,
  val bodyJson: String
)

data class AiCallResult(
  val success: Boolean,
  val text: String = "",
  val errorMessage: String? = null,
  val httpStatus: Int = 0,
  val latencyMs: Long = 0L,
  val estimatedTokens: Int = 0,
  val providerUsed: AiProviderOption? = null,
  val modelUsed: String? = null,
  val usedFallbackProvider: Boolean = false
)

data class VisionSupportStatus(
  val supported: Boolean,
  val reason: String
)

object VisionCapabilityResolver {
  private val TEXT_ONLY_PREFIXES = listOf(
    "deepseek", "llama-3.1", "llama-3.3", "llama3", "mistral-7b", "mixtral",
    "gemma", "phi-3", "phi-4", "gpt-3.5", "claude-2", "o1-mini", "o3-mini", "o3-low"
  )
  private val VISION_KEYWORDS = listOf(
    "gemini", "4o", "gpt-4-turbo", "gpt-4.1", "gpt-4.5", "vision", "-vl", "vl-",
    "claude-3", "claude-4", "sonnet", "opus", "haiku", "pixtral", "llava",
    "llama-4", "llama-3.2-11b-vision", "llama-3.2-90b-vision"
  )

  fun check(provider: AiProviderOption, model: String): VisionSupportStatus {
    val cleanModel = model.trim().ifBlank { provider.defaultModel }.lowercase()
    if (provider == AiProviderOption.GEMINI) {
      return if (cleanModel.startsWith("gemini")) {
        VisionSupportStatus(true, "Gemini multimodal vision supported ($cleanModel).")
      } else {
        VisionSupportStatus(false, "Model '$cleanModel' does not support Gemini image input. Use offline palette extraction or switch to a Gemini vision model.")
      }
    }

    if (provider == AiProviderOption.GROQ) {
      return if (cleanModel.contains("llama-4") || cleanModel.contains("vision") || cleanModel.contains("llava")) {
        VisionSupportStatus(true, "Groq vision model supported ($cleanModel).")
      } else {
        VisionSupportStatus(false, "Groq model '$cleanModel' is text-only. Switch to meta-llama/llama-4-scout-17b-16e-instruct for vision.")
      }
    }

    if (provider == AiProviderOption.CLOUDFLARE_WORKERS_AI) {
      return if (cleanModel.contains("vision") || cleanModel.contains("llava")) {
        VisionSupportStatus(true, "Cloudflare Workers AI vision supported ($cleanModel).")
      } else {
        VisionSupportStatus(false, "Cloudflare model '$cleanModel' is text-only. Select @cf/meta/llama-3.2-11b-vision-instruct for vision.")
      }
    }

    val isQwenTextOnly = cleanModel.contains("qwen") &&
      !cleanModel.contains("vl") &&
      !cleanModel.contains("vision")
    val isKnownTextOnly = isQwenTextOnly || TEXT_ONLY_PREFIXES.any { cleanModel.contains(it) }
    if (isKnownTextOnly && !cleanModel.contains("vision") && !cleanModel.contains("-vl")) {
      return VisionSupportStatus(
        false,
        "Selected model '$cleanModel' does not support image/vision input. Using offline palette extraction instead."
      )
    }

    if (VISION_KEYWORDS.any { cleanModel.contains(it) }) {
      return VisionSupportStatus(true, "Vision input supported ($cleanModel).")
    }

    return VisionSupportStatus(
      false,
      "Model '$cleanModel' may be text-only and does not advertise vision support. Select a vision model or use Offline Local Palette."
    )
  }
}

private data class CandidateTarget(
  val provider: AiProviderOption,
  val baseUrl: String,
  val model: String,
  val cloudflareAccountId: String,
  val isFallback: Boolean
)

class AiProviderAdapter(private val credentialStore: SecureCredentialStore) {

  val cooldownTracker = AiCooldownTracker()

  suspend fun testConnection(settings: SonicSettings): AiCallResult {
    return executeChat(
      settings = settings,
      systemPrompt = "You are a connectivity check endpoint.",
      userPrompt = "Reply with OK and nothing else.",
      maxTokensOverride = 16,
      allowAutoFailover = false,
      bypassGameModePause = true
    )
  }

  suspend fun askAssistant(
    settings: SonicSettings,
    userPrompt: String,
    contextSummary: String
  ): AiCallResult {
    val systemPrompt = buildString {
      append("You are Sonic AI Assistant inside Sonic AI Dialer. ")
      append("Respond clearly in the user's language (English, Tamil, or Tanglish). ")
      append("Language preference: ${settings.aiPreferredLanguage.label}. ")
      append("Never invent call history, contacts, or facts outside provided context. ")
      append("Keep responses concise and practical for a phone dialer screen.")
      if (contextSummary.isNotBlank()) {
        append("\nContext:\n$contextSummary")
      }
    }
    return executeChat(
      settings = settings,
      systemPrompt = systemPrompt,
      userPrompt = userPrompt,
      allowAutoFailover = settings.aiAutoFailoverEnabled
    )
  }

  suspend fun generateThemeFromImage(
    settings: SonicSettings,
    base64Jpeg: String,
    preferDark: Boolean
  ): Result<SonicThemeConfig> {
    val activeModel = settings.aiModel.ifBlank { settings.aiProvider.defaultModel }
    val primaryVision = VisionCapabilityResolver.check(settings.aiProvider, activeModel)
    if (!primaryVision.supported && !settings.aiAutoFailoverEnabled) {
      return Result.failure(IllegalStateException(primaryVision.reason))
    }
    val prompt = buildString {
      append("Analyze the image colors and output ONLY valid JSON matching SonicThemeConfig v3: ")
      append("{\"schemaVersion\":3,\"id\":\"ai_photo_theme\",\"name\":\"Photo Studio\",\"isDark\":$preferDark,")
      append("\"primaryColor\":\"#RRGGBB\",\"secondaryColor\":\"#RRGGBB\",\"accentColor\":\"#RRGGBB\",")
      append("\"backgroundColor\":\"#RRGGBB\",\"surfaceColor\":\"#RRGGBB\",\"elevatedSurfaceColor\":\"#RRGGBB\",")
      append("\"dividerColor\":\"#RRGGBB\",\"textPrimary\":\"#RRGGBB\",\"textSecondary\":\"#RRGGBB\",")
      append("\"callButtonColor\":\"#00C853\",\"declineButtonColor\":\"#FF453A\",\"dialpadButtonColor\":\"#RRGGBB\",")
      append("\"dialpadTextColor\":\"#RRGGBB\",\"dynamicIslandBg\":\"#RRGGBB\",\"dynamicIslandAccent\":\"#RRGGBB\",")
      append("\"dynamicIslandCornerRadiusDp\":30,\"dynamicIslandAlpha\":0.88,\"cornerRadiusDp\":24,\"cardAlpha\":0.82,")
      append("\"dialpadShapeStyle\":\"CIRCLE\",\"glassEnabled\":true,\"gradientEnabled\":true,\"gradientStart\":\"#RRGGBB\",\"gradientEnd\":\"#RRGGBB\",")
      append("\"sourceLabel\":\"AI Vision\"}. Ensure high readable text contrast.")
    }
    val res = executeChat(
      settings = settings,
      systemPrompt = "You output ONLY raw JSON with no markdown fences.",
      userPrompt = prompt,
      imageBase64Jpeg = base64Jpeg,
      maxTokensOverride = 650,
      allowAutoFailover = settings.aiAutoFailoverEnabled
    )
    if (!res.success) {
      return Result.failure(IllegalStateException(res.errorMessage ?: "AI theme generation failed."))
    }
    val usedProviderLabel = res.providerUsed?.label ?: settings.aiProvider.label
    val cleanedJson = extractJsonObject(res.text)
    return ThemeJsonSerializer.fromJson(cleanedJson).map {
      it.copy(isBuiltIn = false, sourceLabel = "AI Photo ($usedProviderLabel)".take(32))
    }
  }

  suspend fun summarizeCallNotes(
    settings: SonicSettings,
    contactLabel: String,
    userNotes: String,
    userTranscript: String
  ): AiCallResult {
    val systemPrompt =
      "Summarize user-provided call notes/transcript accurately. NEVER fabricate details not present. " +
        "Format two clear sections: 'Observed Facts:' (bullet points strictly from input) and 'Suggested Next Steps:' (optional inferred actions clearly labeled as suggestions)."
    val input = buildString {
      append("Contact: $contactLabel\n")
      if (userNotes.isNotBlank()) append("User Notes:\n$userNotes\n")
      if (userTranscript.isNotBlank()) append("Authorized Transcript:\n$userTranscript\n")
    }
    return executeChat(
      settings = settings,
      systemPrompt = systemPrompt,
      userPrompt = input,
      allowAutoFailover = settings.aiAutoFailoverEnabled
    )
  }

  private suspend fun executeChat(
    settings: SonicSettings,
    systemPrompt: String,
    userPrompt: String,
    imageBase64Jpeg: String? = null,
    maxTokensOverride: Int? = null,
    allowAutoFailover: Boolean = settings.aiAutoFailoverEnabled,
    bypassGameModePause: Boolean = false
  ): AiCallResult = withContext(Dispatchers.IO) {
    if (!settings.aiEnabled) {
      return@withContext AiCallResult(
        success = false,
        errorMessage = "Online AI is disabled in AI Settings."
      )
    }
    if (!bypassGameModePause && settings.gameModeEnabled && settings.gameModePauseBackgroundAi) {
      return@withContext AiCallResult(
        success = false,
        errorMessage = "Online AI paused while Game Mode is active. Offline commands remain ready."
      )
    }

    val requiresVision = !imageBase64Jpeg.isNullOrBlank()
    val candidates = buildCandidateChain(settings, requiresVision, allowAutoFailover)
    if (candidates.isEmpty()) {
      return@withContext AiCallResult(
        success = false,
        errorMessage = buildNoCandidateDiagnostic(settings, requiresVision)
      )
    }

    val attemptErrors = ArrayList<String>(candidates.size)
    for (target in candidates) {
      val apiKey = credentialStore.getApiKey(target.provider) ?: continue
      val spec = runCatching {
        buildRequestSpec(
          provider = target.provider,
          baseUrl = target.baseUrl,
          model = target.model,
          apiKey = apiKey,
          systemPrompt = systemPrompt,
          userPrompt = userPrompt,
          temperature = settings.aiTemperature,
          maxTokens = maxTokensOverride ?: settings.aiMaxTokens,
          imageBase64Jpeg = imageBase64Jpeg,
          cloudflareAccountId = target.cloudflareAccountId
        )
      }.getOrElse { err ->
        attemptErrors.add("${target.provider.label}: ${err.message ?: "Invalid config"}")
        continue
      }

      val singleRes = executeSingleRequest(target, spec, userPrompt)
      if (singleRes.success) {
        cooldownTracker.clearCooldown(target.provider)
        return@withContext singleRes
      }

      if (singleRes.httpStatus in listOf(402, 404, 429)) {
        cooldownTracker.markCooldown(target.provider, singleRes.httpStatus)
      }
      attemptErrors.add(singleRes.errorMessage ?: "${target.provider.label} failed")

      if (!allowAutoFailover) {
        return@withContext singleRes
      }
    }

    AiCallResult(
      success = false,
      errorMessage = attemptErrors.joinToString(" | ").ifBlank { "All configured AI providers failed." },
      providerUsed = candidates.lastOrNull()?.provider,
      modelUsed = candidates.lastOrNull()?.model
    )
  }

  private fun buildCandidateChain(
    settings: SonicSettings,
    requiresVision: Boolean,
    allowAutoFailover: Boolean
  ): List<CandidateTarget> {
    val result = ArrayList<CandidateTarget>()
    val seen = HashSet<AiProviderOption>()

    fun tryAdd(
      provider: AiProviderOption,
      baseUrl: String,
      model: String,
      isFallback: Boolean
    ) {
      if (!seen.add(provider)) return
      if (credentialStore.getApiKey(provider).isNullOrBlank()) return
      if (provider == AiProviderOption.CLOUDFLARE_WORKERS_AI &&
        settings.aiCloudflareAccountId.isBlank() &&
        !baseUrl.contains("/accounts/")
      ) {
        return
      }
      if (cooldownTracker.isInCooldown(provider)) return
      if (FreeModelPolicy.validate(provider, model, settings.aiFreeOnlyMode) != null) return
      val effectiveModel = if (requiresVision && !VisionCapabilityResolver.check(provider, model).supported) {
        if (isFallback) AiModelCatalog.bestFreeVisionModel(provider) ?: return else return
      } else {
        model
      }
      result.add(
        CandidateTarget(
          provider = provider,
          baseUrl = baseUrl,
          model = effectiveModel,
          cloudflareAccountId = settings.aiCloudflareAccountId,
          isFallback = isFallback
        )
      )
    }

    val primaryBase = settings.aiBaseUrl.ifBlank { settings.aiProvider.defaultBaseUrl }
    val primaryModel = settings.aiModel.ifBlank { settings.aiProvider.defaultModel }
    tryAdd(settings.aiProvider, primaryBase, primaryModel, isFallback = false)

    if (allowAutoFailover) {
      val fallbackOrder = listOf(
        AiProviderOption.GEMINI,
        AiProviderOption.GROQ,
        AiProviderOption.OPENROUTER,
        AiProviderOption.CLOUDFLARE_WORKERS_AI
      )
      for (fb in fallbackOrder) {
        if (fb == settings.aiProvider) continue
        val fbModel = if (requiresVision) {
          AiModelCatalog.bestFreeVisionModel(fb) ?: continue
        } else {
          AiModelCatalog.bestFreeTextModel(fb)
        }
        tryAdd(fb, fb.defaultBaseUrl, fbModel, isFallback = true)
      }
    }
    return result
  }

  private fun buildNoCandidateDiagnostic(settings: SonicSettings, requiresVision: Boolean): String {
    val primary = settings.aiProvider
    val hasPrimaryKey = !credentialStore.getApiKey(primary).isNullOrBlank()
    if (!hasPrimaryKey) {
      return "No API key stored for ${primary.label}. Add a key in AI Settings."
    }
    if (primary == AiProviderOption.CLOUDFLARE_WORKERS_AI &&
      settings.aiCloudflareAccountId.isBlank() &&
      !settings.aiBaseUrl.contains("/accounts/")
    ) {
      return "Cloudflare Workers AI requires your Account ID in AI Settings."
    }
    val remSec = cooldownTracker.remainingCooldownSec(primary)
    if (remSec > 0) {
      return "${primary.label} is cooling down for ${remSec}s (${cooldownTracker.reasonFor(primary) ?: "rate limit"}). Try another provider or offline mode."
    }
    val primaryModel = settings.aiModel.ifBlank { primary.defaultModel }
    val freeBlock = FreeModelPolicy.validate(primary, primaryModel, settings.aiFreeOnlyMode)
    if (freeBlock != null) return freeBlock
    if (requiresVision) {
      return VisionCapabilityResolver.check(primary, primaryModel).reason
    }
    return "No eligible AI provider configured."
  }

  private fun executeSingleRequest(
    target: CandidateTarget,
    spec: AiRequestSpec,
    userPrompt: String
  ): AiCallResult {
    val startMs = System.currentTimeMillis()
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(spec.endpointUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10_000
        readTimeout = 25_000
        doOutput = true
        spec.headers.forEach { (k, v) -> setRequestProperty(k, v) }
      }
      conn.outputStream.use { os ->
        os.write(spec.bodyJson.toByteArray(Charsets.UTF_8))
      }
      val code = conn.responseCode
      val rawBody = (if (code in 200..299) conn.inputStream else conn.errorStream)
        ?.bufferedReader()
        ?.use { it.readText() }
        .orEmpty()

      val elapsed = System.currentTimeMillis() - startMs
      if (code in 200..299) {
        val parsedText = parseResponseText(target.provider, rawBody)
        if (parsedText.isNullOrBlank()) {
          return AiCallResult(
            success = false,
            httpStatus = code,
            latencyMs = elapsed,
            errorMessage = "${target.provider.label} returned HTTP $code with an empty message.",
            providerUsed = target.provider,
            modelUsed = target.model,
            usedFallbackProvider = target.isFallback
          )
        }
        val approxTokens = ((userPrompt.length + parsedText.length) / 4).coerceAtLeast(1)
        return AiCallResult(
          success = true,
          text = parsedText.trim(),
          httpStatus = code,
          latencyMs = elapsed,
          estimatedTokens = approxTokens,
          providerUsed = target.provider,
          modelUsed = target.model,
          usedFallbackProvider = target.isFallback
        )
      }

      val friendlyErr = when (code) {
        401, 403 -> "${target.provider.label}: Invalid/unauthorized API key (HTTP $code)."
        402 -> "${target.provider.label}: Paid credits required (HTTP 402). Switched to cooldown."
        404 -> "${target.provider.label}: Model '${target.model}' or endpoint not found (HTTP 404)."
        429 -> "${target.provider.label}: Rate limit reached (HTTP 429). Cooling down 90s."
        else -> "${target.provider.label} HTTP $code: ${extractErrorDetail(rawBody)}"
      }
      AiCallResult(
        success = false,
        httpStatus = code,
        latencyMs = elapsed,
        errorMessage = friendlyErr,
        providerUsed = target.provider,
        modelUsed = target.model,
        usedFallbackProvider = target.isFallback
      )
    } catch (_: SocketTimeoutException) {
      AiCallResult(
        success = false,
        latencyMs = System.currentTimeMillis() - startMs,
        errorMessage = "Request to ${target.provider.label} timed out.",
        providerUsed = target.provider,
        modelUsed = target.model,
        usedFallbackProvider = target.isFallback
      )
    } catch (e: Exception) {
      AiCallResult(
        success = false,
        latencyMs = System.currentTimeMillis() - startMs,
        errorMessage = "${target.provider.label} network error: ${e.message ?: "offline"}",
        providerUsed = target.provider,
        modelUsed = target.model,
        usedFallbackProvider = target.isFallback
      )
    } finally {
      conn?.disconnect()
    }
  }

  companion object {
    fun buildRequestSpec(
      provider: AiProviderOption,
      baseUrl: String,
      model: String,
      apiKey: String,
      systemPrompt: String,
      userPrompt: String,
      temperature: Float = 0.3f,
      maxTokens: Int = 600,
      imageBase64Jpeg: String? = null,
      cloudflareAccountId: String = ""
    ): AiRequestSpec {
      val cleanBase = baseUrl.trim().trimEnd('/')
      require(cleanBase.startsWith("https://", ignoreCase = true)) {
        "AI provider Base URL must use HTTPS."
      }
      val cleanModel = model.trim().ifBlank { provider.defaultModel }
      val clampedTemp = temperature.coerceIn(0f, 1.5f).toDouble()
      val clampedMax = maxTokens.coerceIn(16, 4096)

      return when (provider) {
        AiProviderOption.GEMINI -> {
          val url = if (cleanBase.contains(":generateContent")) {
            cleanBase
          } else {
            "$cleanBase/models/$cleanModel:generateContent"
          }
          val parts = JSONArray().apply {
            put(JSONObject().put("text", userPrompt))
            if (!imageBase64Jpeg.isNullOrBlank()) {
              put(
                JSONObject().put(
                  "inlineData",
                  JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", imageBase64Jpeg)
                )
              )
            }
          }
          val body = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
              put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
              )
            }
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            put(
              "generationConfig",
              JSONObject()
                .put("temperature", clampedTemp)
                .put("maxOutputTokens", clampedMax)
            )
          }
          AiRequestSpec(
            endpointUrl = url,
            headers = mapOf(
              "Content-Type" to "application/json",
              "x-goog-api-key" to apiKey
            ),
            bodyJson = body.toString()
          )
        }

        AiProviderOption.CLOUDFLARE_WORKERS_AI -> {
          val cleanAcct = cloudflareAccountId.trim()
          val url = when {
            cleanBase.contains("/ai/run/") -> cleanBase.substringBefore("/ai/run/") + "/ai/run/$cleanModel"
            cleanAcct.isNotBlank() -> {
              val acctBase = if (cleanBase.endsWith("/accounts")) cleanBase else "$cleanBase/accounts"
              "$acctBase/$cleanAcct/ai/run/$cleanModel"
            }
            else -> throw IllegalArgumentException("Cloudflare Workers AI Account ID is required.")
          }
          val messages = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
              put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            if (imageBase64Jpeg.isNullOrBlank()) {
              put(JSONObject().put("role", "user").put("content", userPrompt))
            } else {
              val contentArr = JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", userPrompt))
                put(
                  JSONObject()
                    .put("type", "image_url")
                    .put(
                      "image_url",
                      JSONObject().put("url", "data:image/jpeg;base64,$imageBase64Jpeg")
                    )
                )
              }
              put(JSONObject().put("role", "user").put("content", contentArr))
            }
          }
          val body = JSONObject().apply {
            put("messages", messages)
            put("temperature", clampedTemp)
            put("max_tokens", clampedMax)
          }
          AiRequestSpec(
            endpointUrl = url,
            headers = mapOf(
              "Content-Type" to "application/json",
              "Authorization" to "Bearer $apiKey"
            ),
            bodyJson = body.toString()
          )
        }

        AiProviderOption.GROQ,
        AiProviderOption.OPENROUTER,
        AiProviderOption.OPENAI_COMPATIBLE,
        AiProviderOption.CUSTOM -> {
          val url = if (cleanBase.endsWith("/chat/completions")) {
            cleanBase
          } else {
            "$cleanBase/chat/completions"
          }
          val messages = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
              put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            if (imageBase64Jpeg.isNullOrBlank()) {
              put(JSONObject().put("role", "user").put("content", userPrompt))
            } else {
              val contentArr = JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", userPrompt))
                put(
                  JSONObject()
                    .put("type", "image_url")
                    .put(
                      "image_url",
                      JSONObject().put("url", "data:image/jpeg;base64,$imageBase64Jpeg")
                    )
                )
              }
              put(JSONObject().put("role", "user").put("content", contentArr))
            }
          }
          val body = JSONObject().apply {
            put("model", cleanModel)
            put("messages", messages)
            put("temperature", clampedTemp)
            put("max_tokens", clampedMax)
          }
          val headers = LinkedHashMap<String, String>().apply {
            put("Content-Type", "application/json")
            put("Authorization", "Bearer $apiKey")
            if (provider == AiProviderOption.OPENROUTER) {
              put("HTTP-Referer", "https://sonicdialer.app")
              put("X-Title", "Sonic AI Dialer")
            }
          }
          AiRequestSpec(endpointUrl = url, headers = headers, bodyJson = body.toString())
        }
      }
    }

    fun parseResponseText(provider: AiProviderOption, rawJson: String): String? {
      if (rawJson.isBlank()) return null
      return runCatching {
        val root = JSONObject(rawJson)
        when (provider) {
          AiProviderOption.GEMINI -> {
            val candidates = root.optJSONArray("candidates") ?: return null
            val first = candidates.optJSONObject(0) ?: return null
            val content = first.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            buildString {
              for (i in 0 until parts.length()) {
                val txt = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                if (txt.isNotBlank()) append(txt)
              }
            }
          }
          AiProviderOption.CLOUDFLARE_WORKERS_AI -> {
            val resObj = root.optJSONObject("result")
            val cfText = resObj?.optString("response", "")?.takeIf { it.isNotBlank() }
            if (cfText != null) return@runCatching cfText
            val cfChoices = resObj?.optJSONArray("choices") ?: root.optJSONArray("choices") ?: return null
            extractChoiceContent(cfChoices.optJSONObject(0))
          }
          else -> {
            val choices = root.optJSONArray("choices") ?: return null
            extractChoiceContent(choices.optJSONObject(0))
          }
        }
      }.getOrNull()
    }

    private fun extractChoiceContent(choice: JSONObject?): String? {
      val msg = choice?.optJSONObject("message") ?: return null
      val rawContent = msg.opt("content") ?: return null
      return when (rawContent) {
        is String -> rawContent.takeIf { it.isNotBlank() }
        is JSONArray -> buildString {
          for (i in 0 until rawContent.length()) {
            val part = rawContent.optJSONObject(i)
            val txt = part?.optString("text", "").orEmpty()
            if (txt.isNotBlank()) append(txt)
          }
        }.takeIf { it.isNotBlank() }
        else -> msg.optString("content", null)?.takeIf { it.isNotBlank() }
      }
    }

    fun extractErrorDetail(rawJson: String): String {
      return runCatching {
        val root = JSONObject(rawJson)
        root.optJSONObject("error")?.optString("message")?.take(140)
          ?: root.optJSONArray("errors")?.optJSONObject(0)?.optString("message")?.take(140)
          ?: root.optString("message").take(140).ifBlank { "Unexpected response" }
      }.getOrDefault(rawJson.take(120).ifBlank { "Unexpected response" })
    }

    fun extractJsonObject(raw: String): String {
      val trimmed = raw.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
      val start = trimmed.indexOf('{')
      val end = trimmed.lastIndexOf('}')
      return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }
  }
}
