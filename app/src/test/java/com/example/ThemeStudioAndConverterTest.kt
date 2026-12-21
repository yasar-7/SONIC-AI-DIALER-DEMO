package com.example

import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.CallScreenLayoutConfig
import com.example.sonicdialer.theme.CallScreenSlot
import com.example.sonicdialer.theme.CallWindowStyle
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.ExternalThemeJsonConverter
import com.example.sonicdialer.theme.ScreenThemeOverride
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.ThemeJsonSerializer
import com.example.sonicdialer.theme.ThemeTargetScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeStudioAndConverterTest {

  @Test
  fun callScreenLayoutSanitize_clampsLockedIncomingToFullScreen() {
    val locked = CallScreenLayoutConfig.sanitize(
      CallScreenLayoutConfig(
        slot = CallScreenSlot.INCOMING_LOCKED,
        windowStyle = CallWindowStyle.FLOATING_WINDOW,
        cornerRadiusDp = 99
      )
    )
    assertEquals(CallWindowStyle.FULL_SCREEN, locked.windowStyle)
    assertEquals(44, locked.cornerRadiusDp)

    val unlocked = CallScreenLayoutConfig.sanitize(
      CallScreenLayoutConfig(
        slot = CallScreenSlot.INCOMING_UNLOCKED,
        windowStyle = CallWindowStyle.FLOATING_WINDOW
      )
    )
    assertEquals(CallWindowStyle.FLOATING_WINDOW, unlocked.windowStyle)
  }

  @Test
  fun themeJsonSerializer_v3RoundTripPreservesCallLayoutsAndButtons() {
    val theme = SonicThemePresets.LIQUID_GLASS.copy(
      id = "studio_v3_test",
      name = "Studio V3",
      isBuiltIn = false,
      callLayouts = mapOf(
        CallScreenSlot.INCOMING_UNLOCKED to CallScreenLayoutConfig(
          slot = CallScreenSlot.INCOMING_UNLOCKED,
          windowStyle = CallWindowStyle.FLOATING_WINDOW,
          marginDp = 18,
          showCallerNumber = false
        ),
        CallScreenSlot.ACTIVE_CALL to CallScreenLayoutConfig(
          slot = CallScreenSlot.ACTIVE_CALL,
          windowStyle = CallWindowStyle.COMPACT_PILL
        )
      ),
      screenOverrides = mapOf(
        ThemeTargetScreen.INCOMING_CALL to ScreenThemeOverride(
          buttons = mapOf(
            "answer_btn" to ButtonStyleConfig(
              id = "answer_btn",
              labelText = "Pick Up",
              shape = DialpadShapeStyle.SQUIRCLE,
              heightDp = 64
            )
          )
        )
      )
    )

    val json = ThemeJsonSerializer.toJson(theme)
    val parsed = ThemeJsonSerializer.fromJson(json)
    assertTrue(parsed.isSuccess)
    val out = parsed.getOrThrow()
    assertEquals(SonicThemeConfig.CURRENT_SCHEMA_VERSION, out.schemaVersion)
    assertEquals(CallWindowStyle.FLOATING_WINDOW, out.resolveCallLayout(CallScreenSlot.INCOMING_UNLOCKED).windowStyle)
    assertEquals(18, out.resolveCallLayout(CallScreenSlot.INCOMING_UNLOCKED).marginDp)
    assertEquals(false, out.resolveCallLayout(CallScreenSlot.INCOMING_UNLOCKED).showCallerNumber)
    assertEquals(CallWindowStyle.COMPACT_PILL, out.resolveCallLayout(CallScreenSlot.ACTIVE_CALL).windowStyle)
    val btn = out.resolveForScreen(ThemeTargetScreen.INCOMING_CALL).buttons["answer_btn"]
    assertEquals("Pick Up", btn?.labelText)
    assertEquals(DialpadShapeStyle.SQUIRCLE, btn?.shape)
    assertEquals(64, btn?.heightDp)
  }

  @Test
  fun externalThemeJsonConverter_convertsPaletteJsonAndRejectsUnsafeOrOversizedPayloads() {
    val paletteJson = """
      {
        "name": "Cyber Emerald",
        "colors": {
          "primary": "#00E676",
          "secondary": "#64D2FF",
          "background": "#000000",
          "surface": "#101620"
        }
      }
    """.trimIndent()
    val converted = ExternalThemeJsonConverter.convertToSonicTheme(paletteJson)
    assertTrue(converted.isSuccess)
    val cfg = converted.getOrThrow()
    assertEquals("Cyber Emerald", cfg.name)
    assertEquals(0xFF00E676L, cfg.primaryColorArgb)
    assertEquals(0xFF000000L, cfg.backgroundColorArgb)

    assertTrue(ExternalThemeJsonConverter.convertToSonicTheme("").isFailure)
    assertTrue(ExternalThemeJsonConverter.convertToSonicTheme("""{"name":"Bad","script":"alert(1)"}""").isFailure)
    assertTrue(ExternalThemeJsonConverter.convertToSonicTheme("""{"name":"Bad","eval":"x"}""").isFailure)
    val oversized = """{"name":"Huge","pad":"${"a".repeat(135_000)}"}"""
    assertTrue(ExternalThemeJsonConverter.convertToSonicTheme(oversized).isFailure)
  }
}
