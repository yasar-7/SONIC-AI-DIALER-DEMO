package com.example

import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.theme.AnimationEffectStyle
import com.example.sonicdialer.theme.AnimationManifestSerializer
import com.example.sonicdialer.theme.AnimationTarget
import com.example.sonicdialer.theme.shouldRunSonicAnimations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnimationStoreValidationTest {

  @Test
  fun animationManifestSerializer_parsesValidManifestsAndEnforcesSecurityRules() {
    val validPack = """
      {
        "schemaVersion": 1,
        "id": "neon_halo",
        "name": "Neon Halo",
        "version": 2,
        "author": "SonicLab",
        "style": "ORBIT_SHIMMER",
        "primaryColor": "#64D2FF",
        "intensity": 0.8,
        "periodMs": 1400,
        "downloadUrl": "https://cdn.example.com/packs/neon_halo.json",
        "targets": ["INCOMING_CALL", "ACCEPT_BUTTON", "DYNAMIC_ISLAND"]
      }
    """.trimIndent()
    val parsed = AnimationManifestSerializer.parsePackJson(validPack)
    assertTrue(parsed.isSuccess)
    val pack = parsed.getOrThrow()
    assertEquals("Neon Halo", pack.name)
    assertEquals(AnimationEffectStyle.ORBIT_SHIMMER, pack.style)
    assertEquals(3, pack.targets.size)
    assertTrue(pack.targets.contains(AnimationTarget.ACCEPT_BUTTON))

    val catalogueJson = """{"animations":[$validPack]}"""
    val catalogueResult = AnimationManifestSerializer.parseCatalogueJson(catalogueJson)
    assertTrue(catalogueResult.isSuccess)
    assertEquals(1, catalogueResult.getOrThrow().size)

    // Reject insecure http:// download URL
    val httpPack = validPack.replace("https://", "http://")
    assertTrue(AnimationManifestSerializer.parsePackJson(httpPack).isFailure)

    // Reject forbidden executable/script keys even when nested
    assertTrue(
      AnimationManifestSerializer.parsePackJson(
        """{"schemaVersion":1,"name":"Evil","meta":{"script":"run()"}}"""
      ).isFailure
    )
    assertTrue(
      AnimationManifestSerializer.parsePackJson(
        """{"schemaVersion":1,"name":"Evil2","eval":"1+1"}"""
      ).isFailure
    )
    assertTrue(
      AnimationManifestSerializer.parsePackJson(
        """{"schemaVersion":1,"name":"Evil3","dex":"payload"}"""
      ).isFailure
    )

    // Reject >128 KB payload
    val oversized = """{"schemaVersion":1,"name":"Big","description":"${"x".repeat(135_000)}"}"""
    assertTrue(AnimationManifestSerializer.parsePackJson(oversized).isFailure)
  }

  @Test
  fun shouldRunSonicAnimations_throttlesInLowRamReduceMotionAndGameMode() {
    val baseline = SonicSettings(
      lowRamMode = false,
      perfReduceMotion = false,
      gameModeEnabled = false,
      gameModePauseHeavyAnimations = true
    )
    assertTrue(shouldRunSonicAnimations(baseline))

    assertFalse(shouldRunSonicAnimations(baseline.copy(lowRamMode = true)))
    assertFalse(shouldRunSonicAnimations(baseline.copy(perfReduceMotion = true)))
    assertFalse(shouldRunSonicAnimations(baseline.copy(gameModeEnabled = true, gameModePauseHeavyAnimations = true)))
    assertTrue(shouldRunSonicAnimations(baseline.copy(gameModeEnabled = true, gameModePauseHeavyAnimations = false)))
  }
}
