package com.example

import com.example.sonicdialer.ai.AiCooldownTracker
import com.example.sonicdialer.ai.AiModelCatalog
import com.example.sonicdialer.ai.AiProviderAdapter
import com.example.sonicdialer.ai.FreeModelPolicy
import com.example.sonicdialer.ai.VisionCapabilityResolver
import com.example.sonicdialer.data.model.AiProviderOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiRepairTest {

  @Test
  fun aiProviderDefaults_coverGeminiGroqOpenRouterAndCloudflare() {
    assertTrue(AiProviderOption.GEMINI.defaultBaseUrl.startsWith("https://"))
    assertTrue(AiProviderOption.GROQ.defaultBaseUrl.startsWith("https://"))
    assertTrue(AiProviderOption.OPENROUTER.defaultBaseUrl.startsWith("https://"))
    assertTrue(AiProviderOption.CLOUDFLARE_WORKERS_AI.defaultBaseUrl.startsWith("https://"))

    assertTrue(AiProviderOption.GEMINI.supportsFreeTier)
    assertTrue(AiProviderOption.GROQ.supportsFreeTier)
    assertTrue(AiProviderOption.OPENROUTER.supportsFreeTier)
    assertTrue(AiProviderOption.CLOUDFLARE_WORKERS_AI.supportsFreeTier)
    assertFalse(AiProviderOption.OPENAI_COMPATIBLE.supportsFreeTier)
  }

  @Test
  fun modelCatalogAndFreePolicy_enforceFreeModelsAndIdentifyVision() {
    val openRouterFree = AiModelCatalog.bestFreeTextModel(AiProviderOption.OPENROUTER)
    assertTrue(openRouterFree.endsWith(":free"))
    assertNotNull(AiModelCatalog.bestFreeVisionModel(AiProviderOption.GEMINI))
    assertNotNull(AiModelCatalog.bestFreeVisionModel(AiProviderOption.GROQ))
    assertNotNull(AiModelCatalog.bestFreeVisionModel(AiProviderOption.OPENROUTER))
    assertNotNull(AiModelCatalog.bestFreeVisionModel(AiProviderOption.CLOUDFLARE_WORKERS_AI))

    // Free policy allows free models and blocks paid models when freeOnlyMode = true
    assertNull(FreeModelPolicy.validate(AiProviderOption.OPENROUTER, "google/gemini-2.0-flash-exp:free", freeOnlyMode = true))
    assertNotNull(FreeModelPolicy.validate(AiProviderOption.OPENROUTER, "openai/gpt-4o", freeOnlyMode = true))
    assertNotNull(FreeModelPolicy.validate(AiProviderOption.OPENAI_COMPATIBLE, "gpt-4o-mini", freeOnlyMode = true))
    assertNull(FreeModelPolicy.validate(AiProviderOption.OPENAI_COMPATIBLE, "gpt-4o-mini", freeOnlyMode = false))

    assertTrue(VisionCapabilityResolver.check(AiProviderOption.GROQ, "meta-llama/llama-4-scout-17b-16e-instruct").supported)
    assertFalse(VisionCapabilityResolver.check(AiProviderOption.GROQ, "llama-3.3-70b-versatile").supported)
    assertTrue(VisionCapabilityResolver.check(AiProviderOption.CLOUDFLARE_WORKERS_AI, "@cf/meta/llama-3.2-11b-vision-instruct").supported)
    assertFalse(VisionCapabilityResolver.check(AiProviderOption.CLOUDFLARE_WORKERS_AI, "@cf/meta/llama-3.1-8b-instruct").supported)
  }

  @Test
  fun cooldownTracker_marksExpiryAndClearsActiveCooldowns() {
    val tracker = AiCooldownTracker()
    val t0 = 1_000_000L
    tracker.markCooldown(AiProviderOption.GEMINI, httpStatus = 429, nowMs = t0)
    tracker.markCooldown(AiProviderOption.OPENROUTER, httpStatus = 402, nowMs = t0)

    assertTrue(tracker.isInCooldown(AiProviderOption.GEMINI, nowMs = t0 + 10_000L))
    assertTrue(tracker.remainingCooldownSec(AiProviderOption.GEMINI, nowMs = t0) in 89..90)
    assertFalse(tracker.isInCooldown(AiProviderOption.GEMINI, nowMs = t0 + 95_000L))

    val active = tracker.getActiveCooldowns(nowMs = t0 + 5_000L)
    assertTrue(active.containsKey(AiProviderOption.OPENROUTER))
    tracker.clearCooldown(AiProviderOption.OPENROUTER)
    assertFalse(tracker.isInCooldown(AiProviderOption.OPENROUTER, nowMs = t0 + 5_000L))
  }

  @Test
  fun cloudflareRequestSpec_resolvesAccountEndpointWithoutDuplicateAccountsSegment() {
    val spec = AiProviderAdapter.buildRequestSpec(
      provider = AiProviderOption.CLOUDFLARE_WORKERS_AI,
      baseUrl = AiProviderOption.CLOUDFLARE_WORKERS_AI.defaultBaseUrl,
      model = "@cf/meta/llama-3.1-8b-instruct",
      apiKey = "cf-token-abc",
      systemPrompt = "sys",
      userPrompt = "hi",
      cloudflareAccountId = "acct_12345"
    )
    assertEquals(
      "https://api.cloudflare.com/client/v4/accounts/acct_12345/ai/run/@cf/meta/llama-3.1-8b-instruct",
      spec.endpointUrl
    )
    assertEquals("Bearer cf-token-abc", spec.headers["Authorization"])
  }
}
