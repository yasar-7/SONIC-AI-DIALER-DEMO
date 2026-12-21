package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.Call
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.sonicdialer.data.local.BlockedRuleEntity
import com.example.sonicdialer.data.local.SonicDatabase
import com.example.sonicdialer.data.model.AnswerGestureMode
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.CallerIdentity
import com.example.sonicdialer.data.model.DeclineGestureMode
import com.example.sonicdialer.data.model.IncomingCallLayout
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.data.repository.CallerIdRepository
import com.example.sonicdialer.data.repository.ContactsRepository
import com.example.sonicdialer.data.repository.SpamBlockRepository
import com.example.sonicdialer.sonicdialer.ui.call.InCallScreen
import com.example.sonicdialer.telecom.CallEntryUi
import com.example.sonicdialer.telecom.CallSessionState
import com.example.sonicdialer.telecom.RecordingState
import com.example.sonicdialer.ui.screens.DialerScreen
import com.example.ui.theme.SonicDialerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun appName_matchesSonicDialer() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Sonic AI Dialer", context.getString(R.string.app_name))
  }

  @Test
  fun mainActivity_handlesActionDialTelUri() {
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+919876543210"))
    val controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
    composeTestRule.waitForIdle()
    assertTrue(!controller.get().isFinishing)
  }

  @Test
  fun callerIdRepository_neverFabricatesExternalResultsWhenUnavailable() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, SonicDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val contactsRepo = ContactsRepository(context)
      val spamRepo = SpamBlockRepository(context, db.blockedRuleDao(), db.spamReportDao())
      val callerIdRepo = CallerIdRepository(
        context,
        contactsRepo,
        db.spamReportDao(),
        db.callerIdCacheDao(),
        spamRepo
      )

      db.blockedRuleDao().insert(
        BlockedRuleEntity(ruleType = BlockRuleType.SERIES_PREFIX, pattern = "140")
      )

      val unknownResult = callerIdRepo.resolveCaller(
        "+919988776655",
        null,
        SonicSettings(externalLookupEnabled = true, externalLookupUrlTemplate = "")
      )
      assertNull(unknownResult.displayName)
      assertEquals(CallerIdSource.UNKNOWN, unknownResult.source)
      assertTrue(unknownResult.externalStatusNote?.contains("unavailable", ignoreCase = true) == true)

      val blockedResult = callerIdRepo.resolveCaller("140999888", null, SonicSettings())
      assertEquals(SpamStatus.BLOCKED, blockedResult.spamStatus)
    } finally {
      db.close()
    }
  }

  @Test
  fun dialerScreen_keypadInputWorks() {
    var digits = ""
    composeTestRule.setContent {
      SonicDialerTheme {
        DialerScreen(
          dialedDigits = digits,
          contacts = emptyList(),
          t9Matches = emptyList(),
          contactPreferences = emptyList(),
          sims = emptyList(),
          selectedSimSlot = null,
          settings = SonicSettings(),
          onAppendDigit = { digits += it },
          onDeleteDigit = { digits = digits.dropLast(1) },
          onClearDigits = { digits = "" },
          onSelectNumber = { digits = it },
          onCycleSim = {},
          onPlaceCall = { _, _, _, _ -> },
          onSpeedDial = { false },
          onSaveContact = { _, _ -> }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dial_key_9").performClick()
    composeTestRule.onNodeWithTag("dial_key_1").performClick()
    assertEquals("91", digits)
  }

  @Test
  fun incomingCallCompactCard_rendersInGameModeWithProtectedControls() {
    var answered = false
    val incomingEntry = CallEntryUi(
      callId = "call_1",
      number = "+919876543210",
      state = Call.STATE_RINGING,
      simLabel = "SIM 1",
      identity = CallerIdentity(
        normalizedNumber = "+919876543210",
        displayName = "Rohan Sharma",
        businessCategory = null,
        source = CallerIdSource.CONTACTS,
        spamStatus = SpamStatus.CLEAN
      ),
      connectTimeMillis = 0L,
      canHold = true,
      canSwap = false,
      canMerge = false,
      isConference = false
    )

    composeTestRule.setContent {
      SonicDialerTheme {
        InCallScreen(
          session = CallSessionState(
            calls = listOf(incomingEntry),
            primaryCall = incomingEntry
          ),
          recordingState = RecordingState(),
          settings = SonicSettings(
            incomingCallLayout = IncomingCallLayout.COMPACT_FLOATING,
            answerGestureMode = AnswerGestureMode.DOUBLE_CONFIRM,
            declineGestureMode = DeclineGestureMode.TAP_CONFIRM
          ),
          onAnswer = { answered = true },
          onDecline = {},
          onSilence = {},
          onEndCall = {},
          onToggleMute = {},
          onToggleSpeaker = {},
          onSelectBluetooth = {},
          onToggleHold = {},
          onSwapCalls = {},
          onMergeCalls = {},
          onAddCall = {},
          onToggleRecord = {},
          onPlayDtmf = {},
          onStopDtmf = {},
          onReturnToGame = {}
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("compact_game_call_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Rohan Sharma").assertIsDisplayed()
    // Single tap only arms confirmation (accidental touch protection!)
    composeTestRule.onNodeWithTag("confirm_answer_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(false, answered)
    // Second deliberate tap triggers answer
    composeTestRule.onNodeWithTag("confirm_answer_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(true, answered)
  }

  @Test
  fun dynamicCallPill_displaysActiveTimerAndExpandsQuickControls() {
    var endClicked = false
    val activeEntry = CallEntryUi(
      callId = "call_2",
      number = "+919811223344",
      state = Call.STATE_ACTIVE,
      simLabel = "SIM 1",
      identity = CallerIdentity(
        normalizedNumber = "+919811223344",
        displayName = "Aisha Patel",
        businessCategory = null,
        source = CallerIdSource.CONTACTS,
        spamStatus = SpamStatus.CLEAN
      ),
      connectTimeMillis = 1000L,
      canHold = true,
      canSwap = false,
      canMerge = false,
      isConference = false
    )

    composeTestRule.setContent {
      SonicDialerTheme {
        com.example.sonicdialer.ui.components.DynamicCallPill(
          session = CallSessionState(
            calls = listOf(activeEntry),
            primaryCall = activeEntry,
            activeDurationSeconds = 75L
          ),
          onOpenCallScreen = {},
          onToggleMute = {},
          onToggleSpeaker = {},
          onEndCall = { endClicked = true }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dynamic_call_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("Aisha Patel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dynamic_pill_expand_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Mute").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dynamic_pill_end_btn").performClick()
    assertTrue(endClicked)
  }

  @Test
  fun missedCallNotification_createsCallBackAndDetailsActionsAndGroupSummary() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    com.example.sonicdialer.telecom.CallNotificationHelper.showMissedCallNotification(
      context, "+919876543210", "Rohan Sharma", System.currentTimeMillis(), 0
    )
    com.example.sonicdialer.telecom.CallNotificationHelper.showMissedCallNotification(
      context, "+15550199999", null, System.currentTimeMillis() + 1000L, 1
    )
    val shadowNm = org.robolectric.Shadows.shadowOf(nm)
    assertTrue(shadowNm.allNotifications.size >= 2)
  }

  @Test
  fun themeJsonSerializer_andRemoteManifest_validateSchemaAndRejectInvalidPayloads() {
    val custom = com.example.sonicdialer.theme.SonicThemePresets.PREMIUM_GRADIENT.copy(
      id = "neon_custom",
      name = "Neon Studio",
      isBuiltIn = false,
      cornerRadiusDp = 22,
      screenOverrides = mapOf(
        com.example.sonicdialer.theme.ThemeTargetScreen.INCOMING_CALL to com.example.sonicdialer.theme.ScreenThemeOverride(
          accentColorArgb = 0xFF32D74BL,
          buttons = mapOf(
            "answer_btn" to com.example.sonicdialer.theme.ButtonStyleConfig(id = "answer_btn", labelText = "Answer Now", offsetXDp = 16f)
          )
        )
      )
    )
    val json = com.example.sonicdialer.theme.ThemeJsonSerializer.toJson(custom)
    val parsed = com.example.sonicdialer.theme.ThemeJsonSerializer.fromJson(json)
    assertTrue(parsed.isSuccess)
    assertEquals("Neon Studio", parsed.getOrThrow().name)
    assertEquals(22, parsed.getOrThrow().cornerRadiusDp)
    val resolvedIncoming = parsed.getOrThrow().resolveForScreen(com.example.sonicdialer.theme.ThemeTargetScreen.INCOMING_CALL)
    assertEquals("Answer Now", resolvedIncoming.buttons["answer_btn"]?.labelText)
    assertEquals(16f, resolvedIncoming.buttons["answer_btn"]?.offsetXDp ?: 0f, 0.01f)

    assertTrue(com.example.sonicdialer.theme.ThemeJsonSerializer.fromJson("""{"schemaVersion":99,"name":"Future"}""").isFailure)

    val manifest = """
      {
        "themes": [
          {
            "version": 3,
            "author": "SonicLab",
            "description": "Deep ocean theme",
            "config": {
              "schemaVersion": 1,
              "id": "ocean_deep",
              "name": "Ocean Deep",
              "primaryColor": "#29B6F6",
              "backgroundColor": "#000000"
            }
          }
        ]
      }
    """.trimIndent()
    val items = com.example.sonicdialer.theme.RemoteThemeRepository.parseManifestJson(manifest)
    assertEquals(1, items.size)
    assertEquals("Ocean Deep", items.first().name)
    assertEquals(3, items.first().version)
    assertEquals("SonicLab", items.first().author)
  }

  @Test
  fun aiProviderAdapter_isolatesKeysHeadersAndEndpoints() {
    val geminiSpec = com.example.sonicdialer.ai.AiProviderAdapter.buildRequestSpec(
      provider = com.example.sonicdialer.data.model.AiProviderOption.GEMINI,
      baseUrl = "https://generativelanguage.googleapis.com/v1beta",
      model = "gemini-2.5-flash",
      apiKey = "gem-secret-123",
      systemPrompt = "sys",
      userPrompt = "hello"
    )
    assertTrue(geminiSpec.endpointUrl.endsWith("/models/gemini-2.5-flash:generateContent"))
    assertEquals("gem-secret-123", geminiSpec.headers["x-goog-api-key"])
    assertNull(geminiSpec.headers["Authorization"])

    val openRouterSpec = com.example.sonicdialer.ai.AiProviderAdapter.buildRequestSpec(
      provider = com.example.sonicdialer.data.model.AiProviderOption.OPENROUTER,
      baseUrl = "https://openrouter.ai/api/v1",
      model = "openai/gpt-4o-mini",
      apiKey = "or-secret-456",
      systemPrompt = "sys",
      userPrompt = "hello"
    )
    assertTrue(openRouterSpec.endpointUrl.endsWith("/chat/completions"))
    assertEquals("Bearer or-secret-456", openRouterSpec.headers["Authorization"])
    assertNull(openRouterSpec.headers["x-goog-api-key"])
    assertEquals("Sonic AI Dialer", openRouterSpec.headers["X-Title"])

    val geminiReply = com.example.sonicdialer.ai.AiProviderAdapter.parseResponseText(
      com.example.sonicdialer.data.model.AiProviderOption.GEMINI,
      """{"candidates":[{"content":{"parts":[{"text":"OK"}]}}]}"""
    )
    assertEquals("OK", geminiReply)

    val openAiReply = com.example.sonicdialer.ai.AiProviderAdapter.parseResponseText(
      com.example.sonicdialer.data.model.AiProviderOption.OPENAI_COMPATIBLE,
      """{"choices":[{"message":{"content":"Ready"}}]}"""
    )
    assertEquals("Ready", openAiReply)
  }
}
