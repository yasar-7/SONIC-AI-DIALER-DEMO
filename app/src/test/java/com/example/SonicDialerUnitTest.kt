package com.example

import android.telecom.Call
import android.view.KeyEvent
import com.example.sonicdialer.data.local.BlockedRuleEntity
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.ButtonPressType
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.ContactPhoneEntry
import com.example.sonicdialer.data.model.IncomingCallLayout
import com.example.sonicdialer.data.model.OngoingCallLayout
import com.example.sonicdialer.data.model.PhysicalButton
import com.example.sonicdialer.data.model.PhysicalButtonAction
import com.example.sonicdialer.data.model.PhysicalButtonDefaults
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SonicThemeMode
import com.example.sonicdialer.sonicdialer.ui.call.AccidentalTouchMath
import com.example.sonicdialer.telecom.ButtonTimerScheduler
import com.example.sonicdialer.telecom.CallNotificationHelper
import com.example.sonicdialer.telecom.CallRingtonePlayer
import com.example.sonicdialer.telecom.FloatingCallPillOverlay
import com.example.sonicdialer.telecom.PhysicalButtonController
import com.example.sonicdialer.telecom.PhysicalButtonEventResult
import com.example.sonicdialer.telecom.PlaybackMath
import com.example.sonicdialer.telecom.RecordingAudioValidator
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.util.PhoneNumberUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SonicDialerUnitTest {

  @Test
  fun t9Search_matchesByNameDigitsAndPhoneNumber() {
    val contacts = listOf(
      ContactItem(
        id = 1L,
        lookupKey = "k1",
        displayName = "Alex Mercer",
        photoUri = null,
        isStarred = true,
        phoneNumbers = listOf(ContactPhoneEntry("+919876543210", "+919876543210", "Mobile"))
      ),
      ContactItem(
        id = 2L,
        lookupKey = "k2",
        displayName = "David Chen",
        photoUri = null,
        isStarred = false,
        phoneNumbers = listOf(ContactPhoneEntry("+15550109988", "+15550109988", "Work"))
      )
    )

    val nameResults = PhoneNumberUtils.searchContactsT9("2539", contacts)
    assertEquals(1, nameResults.size)
    assertEquals("Alex Mercer", nameResults.first().contact.displayName)

    val numberResults = PhoneNumberUtils.searchContactsT9("555010", contacts)
    assertEquals(1, numberResults.size)
    assertEquals("David Chen", numberResults.first().contact.displayName)
  }

  @Test
  fun blockRules_matchExactSeriesContainsCountryAndName() {
    val exactRule = BlockedRuleEntity(ruleType = BlockRuleType.EXACT_NUMBER, pattern = "+91 98765-43210")
    assertTrue(PhoneNumberUtils.matchesBlockRule("9876543210", null, exactRule))
    assertFalse(PhoneNumberUtils.matchesBlockRule("9876500000", null, exactRule))

    val seriesRule = BlockedRuleEntity(ruleType = BlockRuleType.SERIES_PREFIX, pattern = "140")
    assertTrue(PhoneNumberUtils.matchesBlockRule("140982112", null, seriesRule))
    assertFalse(PhoneNumberUtils.matchesBlockRule("981402112", null, seriesRule))

    val containsRule = BlockedRuleEntity(ruleType = BlockRuleType.CONTAINS, pattern = "9999")
    assertTrue(PhoneNumberUtils.matchesBlockRule("+1555999911", null, containsRule))
    assertFalse(PhoneNumberUtils.matchesBlockRule("+1555123411", null, containsRule))

    val countryRule = BlockedRuleEntity(ruleType = BlockRuleType.COUNTRY_CODE, pattern = "+44")
    assertTrue(PhoneNumberUtils.matchesBlockRule("+447700900123", null, countryRule))
    assertFalse(PhoneNumberUtils.matchesBlockRule("+919876543210", null, countryRule))

    val nameRule = BlockedRuleEntity(ruleType = BlockRuleType.NAME_MATCH, pattern = "Loan")
    assertTrue(PhoneNumberUtils.matchesBlockRule("1234567", "Quick Loan Desk", nameRule))
    assertFalse(PhoneNumberUtils.matchesBlockRule("1234567", "Mom", nameRule))
  }

  @Test
  fun accidentalTouchMath_rejectsShortAccidentalSwipes() {
    assertFalse(AccidentalTouchMath.isSwipeThresholdMet(dragDistancePx = 80f, availableTravelPx = 300f, sensitivity = 0.72f))
    assertTrue(AccidentalTouchMath.isSwipeThresholdMet(dragDistancePx = 230f, availableTravelPx = 300f, sensitivity = 0.72f))
    assertTrue(AccidentalTouchMath.holdRequiredMillis(0.8f) >= 700L)
  }

  @Test
  fun normalizationAndDurationFormatting_workCorrectly() {
    assertEquals("+919876543210", PhoneNumberUtils.normalize("+91 (987) 654-3210"))
    assertEquals("1:05", PhoneNumberUtils.formatDuration(65))
    assertEquals("45s", PhoneNumberUtils.formatDuration(45))
    assertEquals("1:01:05", PhoneNumberUtils.formatDuration(3665))
    assertEquals("00:00", PhoneNumberUtils.formatCallTimer(0))
    assertEquals("01:05", PhoneNumberUtils.formatCallTimer(65))
    assertEquals("1:01:05", PhoneNumberUtils.formatCallTimer(3665))
  }

  @Test
  fun defaultSettings_useSuperAmoledAndReliableFullScreenIncoming() {
    val defaults = SonicSettings()
    assertEquals(SonicThemeMode.SUPER_AMOLED, defaults.themeMode)
    assertEquals(CallDisplayMode.FULL_SCREEN, defaults.callDisplayMode)
    assertEquals(IncomingCallLayout.FULL_SCREEN, defaults.incomingCallLayout)
    assertEquals(OngoingCallLayout.EXPANDED_CARD, defaults.ongoingCallLayout)
    assertTrue(defaults.floatingCallPillEnabled)
    assertTrue(defaults.preventBackgroundDismiss)
    assertTrue(defaults.lockControlsInGame)
    assertTrue(defaults.callRecordingEnabled)
    assertFalse(defaults.autoRecordAllCalls)
    assertTrue(defaults.physicalButtonsEnabled)
    assertEquals(650, defaults.longPressDurationMs)
  }

  @Test
  fun callableNumberValidation_rejectsUnknownAndAcceptsValidNumbers() {
    assertFalse(SystemTelephonyHelper.isCallableNumber(""))
    assertFalse(SystemTelephonyHelper.isCallableNumber("Unknown"))
    assertFalse(SystemTelephonyHelper.isCallableNumber("Private number"))
    assertFalse(SystemTelephonyHelper.isCallableNumber("Withheld"))
    assertTrue(SystemTelephonyHelper.isCallableNumber("+919876543210"))
    assertTrue(SystemTelephonyHelper.isCallableNumber("*123#"))
  }

  @Test
  fun missedCallNotificationIds_areUniquePerCallerAndTimestamp() {
    val id1 = CallNotificationHelper.missedNotificationIdFor("+919876543210", 1_000_000L)
    val id2 = CallNotificationHelper.missedNotificationIdFor("+15550109988", 1_000_000L)
    val unknown1 = CallNotificationHelper.missedNotificationIdFor("Unknown", 1_000_000L)
    val unknown2 = CallNotificationHelper.missedNotificationIdFor("Unknown", 1_005_000L)
    assertNotEquals(id1, id2)
    assertNotEquals(unknown1, unknown2)
    assertTrue(id1 >= CallNotificationHelper.NOTIF_ID_MISSED_BASE)
  }

  @Test
  fun floatingPillStatus_distinguishesRingingDialingHoldingAndActiveTimer() {
    assertEquals("Incoming call", FloatingCallPillOverlay.formatStatusText(Call.STATE_RINGING, 0))
    assertEquals("Calling...", FloatingCallPillOverlay.formatStatusText(Call.STATE_DIALING, 0))
    assertEquals("Calling...", FloatingCallPillOverlay.formatStatusText(Call.STATE_CONNECTING, 0))
    assertEquals("On hold", FloatingCallPillOverlay.formatStatusText(Call.STATE_HOLDING, 12))
    assertEquals("Ending...", FloatingCallPillOverlay.formatStatusText(Call.STATE_DISCONNECTING, 12))
    assertEquals("00:42", FloatingCallPillOverlay.formatStatusText(Call.STATE_ACTIVE, 42))
  }

  @Test
  fun ringtoneSelection_prefersContactThenVipGroupThenAppDefault() {
    assertEquals(
      "content://contact/tone",
      CallRingtonePlayer.selectCustomRingtoneCandidate(
        contactUri = "content://contact/tone",
        vipGroupUri = "content://vip/tone",
        defaultAppUri = "content://app/tone",
        isVip = true
      )
    )
    assertEquals(
      "content://vip/tone",
      CallRingtonePlayer.selectCustomRingtoneCandidate(
        contactUri = "",
        vipGroupUri = "content://vip/tone",
        defaultAppUri = "content://app/tone",
        isVip = true
      )
    )
    assertEquals(
      "content://app/tone",
      CallRingtonePlayer.selectCustomRingtoneCandidate(
        contactUri = "",
        vipGroupUri = "content://vip/tone",
        defaultAppUri = "content://app/tone",
        isVip = false
      )
    )
    assertEquals(
      null,
      CallRingtonePlayer.selectCustomRingtoneCandidate(
        contactUri = "",
        vipGroupUri = "",
        defaultAppUri = "",
        isVip = false
      )
    )
  }

  private class FakeButtonScheduler : ButtonTimerScheduler {
    var nowMs: Long = 1000L
    private data class Scheduled(val runAtMs: Long, val task: () -> Unit, var cancelled: Boolean = false)
    private val tasks = mutableListOf<Scheduled>()

    override fun schedule(delayMs: Long, task: () -> Unit): Any {
      val entry = Scheduled(nowMs + delayMs, task)
      tasks.add(entry)
      return entry
    }

    override fun cancel(token: Any?) {
      (token as? Scheduled)?.cancelled = true
    }

    fun advanceBy(ms: Long) {
      nowMs += ms
      while (true) {
        val next = tasks
          .filter { !it.cancelled && it.runAtMs <= nowMs }
          .minByOrNull { it.runAtMs } ?: break
        next.cancelled = true
        next.task()
      }
    }
  }

  @Test
  fun physicalButtonController_detectsSingleDoubleTripleAndLongPressDuringCalls() {
    val scheduler = FakeButtonScheduler()
    val controller = PhysicalButtonController(scheduler = scheduler, clockMs = { scheduler.nowMs })
    val results = mutableListOf<PhysicalButtonEventResult>()
    val settings = SonicSettings()

    // 1) Volume Up Single Press while incoming ringing -> Answer Call
    assertTrue(
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0,
        hasActiveCalls = true, isIncomingRinging = true, settings = settings
      ) { results.add(it) }
    )
    assertTrue(
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP, 0,
        hasActiveCalls = true, isIncomingRinging = true, settings = settings
      ) { results.add(it) }
    )
    scheduler.advanceBy(PhysicalButtonController.MULTI_TAP_WINDOW_MS + 10)
    assertEquals(1, results.size)
    assertEquals(ButtonPressType.SINGLE_PRESS, results[0].pressType)
    assertEquals(PhysicalButtonAction.ANSWER_CALL, results[0].action)
    assertTrue(results[0].executed)

    // 2) Volume Up Double Press during active call -> Toggle Speaker
    results.clear()
    scheduler.advanceBy(1000L)
    repeat(2) {
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0,
        hasActiveCalls = true, isIncomingRinging = false, settings = settings
      ) { results.add(it) }
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP, 0,
        hasActiveCalls = true, isIncomingRinging = false, settings = settings
      ) { results.add(it) }
      scheduler.advanceBy(80L)
    }
    scheduler.advanceBy(PhysicalButtonController.MULTI_TAP_WINDOW_MS + 10)
    assertEquals(1, results.size)
    assertEquals(ButtonPressType.DOUBLE_PRESS, results[0].pressType)
    assertEquals(PhysicalButtonAction.TOGGLE_SPEAKER, results[0].action)
    assertTrue(results[0].executed)

    // 3) Volume Up Triple Press during active call -> Expand Dynamic Island
    results.clear()
    scheduler.advanceBy(1000L)
    repeat(3) {
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0,
        hasActiveCalls = true, isIncomingRinging = false, settings = settings
      ) { results.add(it) }
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP, 0,
        hasActiveCalls = true, isIncomingRinging = false, settings = settings
      ) { results.add(it) }
      scheduler.advanceBy(60L)
    }
    assertEquals(1, results.size)
    assertEquals(ButtonPressType.TRIPLE_PRESS, results[0].pressType)
    assertEquals(PhysicalButtonAction.EXPAND_DYNAMIC_ISLAND, results[0].action)
    assertTrue(results[0].executed)

    // 4) Volume Down Long Press during active call -> Toggle Mute
    results.clear()
    scheduler.advanceBy(1000L)
    controller.handleKeyEvent(
      KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_DOWN, 0,
      hasActiveCalls = true, isIncomingRinging = false, settings = settings
    ) { results.add(it) }
    scheduler.advanceBy(settings.longPressDurationMs.toLong() + 10L)
    controller.handleKeyEvent(
      KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_UP, 0,
      hasActiveCalls = true, isIncomingRinging = false, settings = settings
    ) { results.add(it) }
    assertEquals(1, results.size)
    assertEquals(ButtonPressType.LONG_PRESS, results[0].pressType)
    assertEquals(PhysicalButtonAction.TOGGLE_MUTE, results[0].action)
    assertTrue(results[0].executed)
  }

  @Test
  fun physicalButtonController_respectsIdlePassthroughCooldownAndOsRestrictions() {
    val scheduler = FakeButtonScheduler()
    val controller = PhysicalButtonController(scheduler = scheduler, clockMs = { scheduler.nowMs })
    val results = mutableListOf<PhysicalButtonEventResult>()
    val settings = SonicSettings()

    // Idle state (no calls): must NOT consume volume button events
    assertFalse(
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0,
        hasActiveCalls = false, isIncomingRinging = false, settings = settings
      ) { results.add(it) }
    )
    assertTrue(results.isEmpty())

    // Power button must NEVER be consumed
    assertFalse(
      controller.handleKeyEvent(
        KeyEvent.KEYCODE_POWER, KeyEvent.ACTION_DOWN, 0,
        hasActiveCalls = true, isIncomingRinging = true, settings = settings, testMode = false
      ) { results.add(it) }
    )
    assertTrue(results.isEmpty())
    assertFalse(PhysicalButton.POWER.isSupportedByAndroid)

    // Critical call action cooldown prevents accidental repeat triggers within 500ms
    val singleTapSettings = settings.copy(
      physicalButtonMappings = mapOf(
        PhysicalButtonDefaults.mappingKey(PhysicalButton.VOLUME_UP, ButtonPressType.SINGLE_PRESS) to
          PhysicalButtonAction.ANSWER_CALL
      )
    )
    controller.handleKeyEvent(
      KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0,
      hasActiveCalls = true, isIncomingRinging = true, settings = singleTapSettings
    ) { results.add(it) }
    controller.handleKeyEvent(
      KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP, 0,
      hasActiveCalls = true, isIncomingRinging = true, settings = singleTapSettings
    ) { results.add(it) }
    // Immediate repeat tap 100ms later
    scheduler.advanceBy(100L)
    controller.handleKeyEvent(
      KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0,
      hasActiveCalls = true, isIncomingRinging = true, settings = singleTapSettings
    ) { results.add(it) }
    controller.handleKeyEvent(
      KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP, 0,
      hasActiveCalls = true, isIncomingRinging = true, settings = singleTapSettings
    ) { results.add(it) }
    assertEquals(1, results.size)

    // Mapping encode/decode roundtrip preserves custom rules
    val custom = mapOf(
      PhysicalButtonDefaults.mappingKey(PhysicalButton.VOLUME_UP, ButtonPressType.SINGLE_PRESS) to PhysicalButtonAction.OPEN_FULL_CALL_SCREEN,
      PhysicalButtonDefaults.mappingKey(PhysicalButton.VOLUME_DOWN, ButtonPressType.DOUBLE_PRESS) to PhysicalButtonAction.REJECT_WITH_SMS
    )
    assertEquals(custom, PhysicalButtonDefaults.decodeMappings(PhysicalButtonDefaults.encodeMappings(custom)))
  }

  @Test
  fun appVersion_isUpdatedToV11WithoutChangingApplicationId() {
    assertEquals("com.aistudio.sonicdialer.k9m4x2", BuildConfig.APPLICATION_ID)
    assertEquals("1.1", BuildConfig.VERSION_NAME)
    assertTrue(BuildConfig.VERSION_CODE >= 2)
  }

  @Test
  fun playbackMath_supportsSeekForwardBackwardRemainingAndSpeeds() {
    val totalMs = 95_000
    assertEquals(0, PlaybackMath.clampSeekPosition(-500, totalMs))
    assertEquals(totalMs, PlaybackMath.clampSeekPosition(120_000, totalMs))
    assertEquals(42_000, PlaybackMath.clampSeekPosition(42_000, totalMs))

    // Forward 10s & Backward 10s
    assertEquals(10_000, PlaybackMath.seekByDelta(0, PlaybackMath.SEEK_STEP_MS, totalMs))
    assertEquals(totalMs, PlaybackMath.seekByDelta(90_000, PlaybackMath.SEEK_STEP_MS, totalMs))
    assertEquals(0, PlaybackMath.seekByDelta(5_000, -PlaybackMath.SEEK_STEP_MS, totalMs))
    assertEquals(35_000, PlaybackMath.seekByDelta(45_000, -PlaybackMath.SEEK_STEP_MS, totalMs))

    // Remaining time & progress fraction
    assertEquals(65_000, PlaybackMath.remainingMillis(30_000, totalMs))
    assertEquals(0, PlaybackMath.remainingMillis(100_000, totalMs))
    assertEquals(0.5f, PlaybackMath.progressFraction(50_000, 100_000), 0.001f)

    // Speed options
    assertEquals(listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f), PlaybackMath.SUPPORTED_SPEEDS)
    assertEquals("1x", PlaybackMath.formatSpeedLabel(1.0f))
    assertEquals("1.25x", PlaybackMath.formatSpeedLabel(1.25f))

    // Playback time and size formatters
    assertEquals("01:35", PhoneNumberUtils.formatPlaybackTime(95_000L))
    assertEquals("512 B", PhoneNumberUtils.formatFileSize(512L))
    assertEquals("24 KB", PhoneNumberUtils.formatFileSize(24 * 1024L))
    assertEquals("1.5 MB", PhoneNumberUtils.formatFileSize(1_572_864L))
  }

  @Test
  fun recordingValidation_rejectsEmptySilentAndMissingFilesAndAcceptsValidAudio() {
    val tempDir = Files.createTempDirectory("sonic_rec_test").toFile()
    try {
      val missing = File(tempDir, "missing.m4a")
      assertNotNull(PlaybackMath.validatePlayableFile(missing, inspectMetadata = false))

      val empty = File(tempDir, "empty.m4a").apply { writeBytes(ByteArray(0)) }
      assertNotNull(PlaybackMath.validatePlayableFile(empty, inspectMetadata = false))

      val tinyHeaderOnly = File(tempDir, "tiny.m4a").apply { writeBytes(ByteArray(400)) }
      assertNotNull(PlaybackMath.validatePlayableFile(tinyHeaderOnly, inspectMetadata = false))

      val sizedFile = File(tempDir, "valid.m4a").apply { writeBytes(ByteArray(4096)) }
      assertNull(PlaybackMath.validatePlayableFile(sizedFile, inspectMetadata = false))
    } finally {
      tempDir.deleteRecursively()
    }

    val emptyEval = RecordingAudioValidator.evaluateCapturedRecording(
      fileExists = true,
      fileSizeBytes = 512L,
      hasAudioTrack = false,
      extractedDurationMs = 0L,
      recordedDurationMs = 3000L,
      peakAmplitude = 0
    )
    assertFalse(emptyEval.isValid)
    assertTrue(emptyEval.isSilent)

    val silentEval = RecordingAudioValidator.evaluateCapturedRecording(
      fileExists = true,
      fileSizeBytes = 12_000L,
      hasAudioTrack = true,
      extractedDurationMs = 4_000L,
      recordedDurationMs = 4_000L,
      peakAmplitude = 0,
      wasMicMuted = false
    )
    assertFalse(silentEval.isValid)
    assertTrue(silentEval.isSilent)
    assertTrue(silentEval.reason.contains("Speaker", ignoreCase = true))

    val validEval = RecordingAudioValidator.evaluateCapturedRecording(
      fileExists = true,
      fileSizeBytes = 32_768L,
      hasAudioTrack = true,
      extractedDurationMs = 5_200L,
      recordedDurationMs = 5_200L,
      peakAmplitude = 1850
    )
    assertTrue(validEval.isValid)
    assertFalse(validEval.isSilent)
    assertEquals(5_200L, validEval.playableDurationMs)

    // Pause / resume active duration calculation excludes paused intervals
    val activeMs = RecordingAudioValidator.computeActiveRecordedMillis(
      startedAtMs = 10_000L,
      nowMs = 25_000L,
      accumulatedPausedMs = 4_000L,
      currentPauseStartedMs = 22_000L
    )
    assertEquals(8_000L, activeMs)
  }

  @Test
  fun proximityMath_onlyEnablesScreenOffDuringForegroundActiveEarpieceCalls() {
    assertTrue(com.example.sonicdialer.telecom.ProximityMath.isNearDistance(0f, 5f))
    assertFalse(com.example.sonicdialer.telecom.ProximityMath.isNearDistance(5f, 5f))
    assertFalse(com.example.sonicdialer.telecom.ProximityMath.isNearDistance(8f, 10f))

    assertTrue(
      com.example.sonicdialer.telecom.ProximityMath.shouldEnableProximityScreenOff(
        hasActiveOrDialingCall = true,
        isIncomingRingingOnly = false,
        audioRoute = android.telecom.CallAudioState.ROUTE_EARPIECE,
        isForegroundCallUi = true
      )
    )
    assertFalse(
      com.example.sonicdialer.telecom.ProximityMath.shouldEnableProximityScreenOff(
        hasActiveOrDialingCall = true,
        isIncomingRingingOnly = false,
        audioRoute = android.telecom.CallAudioState.ROUTE_SPEAKER,
        isForegroundCallUi = true
      )
    )
    assertFalse(
      com.example.sonicdialer.telecom.ProximityMath.shouldEnableProximityScreenOff(
        hasActiveOrDialingCall = false,
        isIncomingRingingOnly = true,
        audioRoute = android.telecom.CallAudioState.ROUTE_EARPIECE,
        isForegroundCallUi = true
      )
    )
    assertFalse(
      com.example.sonicdialer.telecom.ProximityMath.shouldEnableProximityScreenOff(
        hasActiveOrDialingCall = true,
        isIncomingRingingOnly = false,
        audioRoute = android.telecom.CallAudioState.ROUTE_EARPIECE,
        isForegroundCallUi = false
      )
    )
  }

  @Test
  fun offlineCommandParser_handlesEnglishTamilTanglishAmbiguityAndNeverAutoDials() {
    val contacts = listOf(
      ContactItem(1L, "k1", "Amma", null, true, listOf(ContactPhoneEntry("+919876500001", "+919876500001", "Mobile"))),
      ContactItem(2L, "k2", "Arun Kumar", null, false, listOf(ContactPhoneEntry("+919876500002", "+919876500002", "Mobile"))),
      ContactItem(3L, "k3", "Arun Vijay", null, false, listOf(ContactPhoneEntry("+919876500003", "+919876500003", "Work")))
    )

    // Tanglish call intent resolves candidate without auto-dialing
    val tanglishCall = com.example.sonicdialer.ai.OfflineCommandParser.parse("Amma ku call pannu", contacts)
    assertTrue(tanglishCall is com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate)
    val callCandidate = tanglishCall as com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate
    assertEquals("+919876500001", callCandidate.resolvedNumber)
    assertEquals("Amma", callCandidate.matchedContact?.displayName)

    // Tamil Unicode call intent
    val tamilCall = com.example.sonicdialer.ai.OfflineCommandParser.parse("அழை அம்மா", contacts)
    assertTrue(tamilCall is com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate)
    assertEquals("+919876500001", (tamilCall as com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate).resolvedNumber)

    // Ambiguous contact query returns candidate list instead of guessing
    val ambiguous = com.example.sonicdialer.ai.OfflineCommandParser.parse("call Arun", contacts)
    assertTrue(ambiguous is com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate)
    val ambigCandidate = ambiguous as com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate
    assertNull(ambigCandidate.resolvedNumber)
    assertEquals(2, ambigCandidate.ambiguousMatches.size)

    // Tanglish & Tamil missed call intents
    assertTrue(com.example.sonicdialer.ai.OfflineCommandParser.parse("missed calls kaattu", contacts) is com.example.sonicdialer.ai.ParsedAssistantIntent.ShowMissedCalls)
    assertTrue(com.example.sonicdialer.ai.OfflineCommandParser.parse("மிஸ்டு கால் காட்டு", contacts) is com.example.sonicdialer.ai.ParsedAssistantIntent.ShowMissedCalls)

    // Active call control
    val speakerCmd = com.example.sonicdialer.ai.OfflineCommandParser.parse("speaker on pannu", contacts)
    assertTrue(speakerCmd is com.example.sonicdialer.ai.ParsedAssistantIntent.ControlActiveCall)
    assertEquals(com.example.sonicdialer.ai.CallVoiceControl.SPEAKER_ON, (speakerCmd as com.example.sonicdialer.ai.ParsedAssistantIntent.ControlActiveCall).control)

    // Navigation & reminder
    val themeNav = com.example.sonicdialer.ai.OfflineCommandParser.parse("Open Theme Studio", contacts)
    assertEquals("theme_studio", (themeNav as com.example.sonicdialer.ai.ParsedAssistantIntent.NavigateScreen).route)
    val rem = com.example.sonicdialer.ai.OfflineCommandParser.parse("Remind me to call Amma in 20 min", contacts)
    assertEquals(20, (rem as com.example.sonicdialer.ai.ParsedAssistantIntent.CreateReminder).delayMinutes)
  }

  @Test
  fun analyticsEngineAndSummaryHelper_computeAccurateMetricsAndFactSeparation() {
    val now = 1_700_000_000_000L
    val logs = listOf(
      com.example.sonicdialer.data.model.CallLogItem(
        id = 1L,
        number = "+919876543210",
        normalizedNumber = "+919876543210",
        cachedName = "Priya",
        photoUri = null,
        callType = android.provider.CallLog.Calls.INCOMING_TYPE,
        dateMillis = now - 3_600_000L,
        durationSeconds = 120L,
        simSlotIndex = 0,
        simDisplayLabel = "SIM 1"
      ),
      com.example.sonicdialer.data.model.CallLogItem(
        id = 2L,
        number = "+919876543210",
        normalizedNumber = "+919876543210",
        cachedName = "Priya",
        photoUri = null,
        callType = android.provider.CallLog.Calls.MISSED_TYPE,
        dateMillis = now - 1_800_000L,
        durationSeconds = 0L,
        simSlotIndex = 0,
        simDisplayLabel = "SIM 1"
      ),
      com.example.sonicdialer.data.model.CallLogItem(
        id = 3L,
        number = "140999",
        normalizedNumber = "140999",
        cachedName = null,
        photoUri = null,
        callType = android.provider.CallLog.Calls.BLOCKED_TYPE,
        dateMillis = now - 900_000L,
        durationSeconds = 0L,
        simSlotIndex = 0,
        simDisplayLabel = "SIM 1",
        spamStatus = com.example.sonicdialer.data.model.SpamStatus.BLOCKED
      )
    )

    val summary = com.example.sonicdialer.ai.AnalyticsEngine.compute(logs, nowMillis = now)
    assertEquals(3, summary.totalCalls)
    assertEquals(1, summary.incomingAnswered)
    assertEquals(1, summary.missedCount)
    assertEquals(1, summary.blockedOrRejectedCount)
    assertEquals(120L, summary.totalTalkSeconds)
    assertEquals(7, summary.dailyBuckets.size)
    assertEquals("Priya", summary.topContacts.first().displayLabel)
    assertEquals(2, summary.topContacts.first().callCount)

    val offlineNoteSummary = com.example.sonicdialer.ai.CallSummaryHelper.generateOfflineSummary(
      contactLabel = "Priya",
      userNotes = "Send invoice tomorrow morning.",
      userTranscript = ""
    )
    assertTrue(offlineNoteSummary.contains("Observed Facts"))
    assertTrue(offlineNoteSummary.contains("Suggested Next Steps"))
    assertTrue(offlineNoteSummary.contains("Send invoice tomorrow morning"))
  }

  @Test
  fun themePresetsAndMigration_preserveSchemaIntegrity() {
    assertEquals(10, com.example.sonicdialer.theme.SonicThemePresets.builtIns.size)
    val sanitized = com.example.sonicdialer.theme.SonicThemeConfig.sanitize(
      com.example.sonicdialer.theme.SonicThemeConfig(
        id = " bad id! ",
        name = "",
        cornerRadiusDp = 99,
        dynamicIslandAlpha = 0.1f
      )
    )
    assertEquals("bad_id_", sanitized.id)
    assertEquals("Custom Theme", sanitized.name)
    assertEquals(36, sanitized.cornerRadiusDp)
    assertEquals(0.35f, sanitized.dynamicIslandAlpha, 0.001f)
    assertEquals(1, com.example.sonicdialer.data.local.SonicDatabase.MIGRATION_1_2.startVersion)
    assertEquals(2, com.example.sonicdialer.data.local.SonicDatabase.MIGRATION_1_2.endVersion)
  }

  @Test
  fun themeColorsAndSanitization_preserveHexFormatting() {
    assertEquals(0xFF29B6F6L, com.example.sonicdialer.theme.ThemeJsonSerializer.parseHexColor("#29B6F6", 0L))
    assertEquals(0xAA112233L, com.example.sonicdialer.theme.ThemeJsonSerializer.parseHexColor("#AA112233", 0L))
    assertEquals(0xFF000000L, com.example.sonicdialer.theme.ThemeJsonSerializer.parseHexColor("not-a-color", 0xFF000000L))
    assertEquals("#FF00C853", com.example.sonicdialer.theme.ThemeJsonSerializer.argbToHex(0xFF00C853L))
    assertTrue(com.example.sonicdialer.theme.ThemeJsonSerializer.fromJson("").isFailure)
  }

  @Test
  fun aiProviderAdapter_rejectsNonHttpsAndExtractsCleanJsonFence() {
    var threwNonHttps = false
    try {
      com.example.sonicdialer.ai.AiProviderAdapter.buildRequestSpec(
        provider = com.example.sonicdialer.data.model.AiProviderOption.CUSTOM,
        baseUrl = "http://insecure.example.com",
        model = "test",
        apiKey = "k",
        systemPrompt = "",
        userPrompt = "hi"
      )
    } catch (_: IllegalArgumentException) {
      threwNonHttps = true
    }
    assertTrue(threwNonHttps)

    val fenced = "```json\n{\"name\":\"Sunset\"}\n```"
    assertEquals("{\"name\":\"Sunset\"}", com.example.sonicdialer.ai.AiProviderAdapter.extractJsonObject(fenced))
  }

  @Test
  fun contactNameMatcher_matchesEmojiDecoratedUnicodeAndFuzzyNamesWithoutAlteringContacts() {
    val srikanthHeart = ContactItem(
      id = 10L,
      lookupKey = "k10",
      displayName = "Srikanth❤️",
      photoUri = null,
      isStarred = true,
      phoneNumbers = listOf(ContactPhoneEntry("+919876501111", "+919876501111", "Mobile"))
    )
    val ammaTamil = ContactItem(
      id = 11L,
      lookupKey = "k11",
      displayName = "அம்மா 💙",
      photoUri = null,
      isStarred = true,
      phoneNumbers = listOf(ContactPhoneEntry("+919876502222", "+919876502222", "Mobile"))
    )
    val contacts = listOf(srikanthHeart, ammaTamil)

    assertEquals("srikanth", com.example.sonicdialer.ai.ContactNameMatcher.normalizeForMatching("Srikanth❤️✨"))

    val callSrikanth = com.example.sonicdialer.ai.OfflineCommandParser.parse("Call Srikanth", contacts)
    assertTrue(callSrikanth is com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate)
    val sriCandidate = callSrikanth as com.example.sonicdialer.ai.ParsedAssistantIntent.PlaceCallCandidate
    assertEquals("+919876501111", sriCandidate.resolvedNumber)
    assertEquals("Srikanth❤️", sriCandidate.matchedContact?.displayName)

    // Fuzzy 1-char typo tolerance ("Sriknth")
    val fuzzyHits = com.example.sonicdialer.ai.ContactNameMatcher.matchContacts("Sriknth", contacts)
    assertEquals(1, fuzzyHits.size)
    assertEquals("Srikanth❤️", fuzzyHits.first().displayName)

    // English/Tanglish kinship alias matches Tamil emoji contact
    val momHits = com.example.sonicdialer.ai.ContactNameMatcher.matchContacts("Amma", contacts)
    assertEquals(1, momHits.size)
    assertEquals("அம்மா 💙", momHits.first().displayName)
  }

  @Test
  fun offlineCommandParser_parsesRedialYesterdayAndRecordings() {
    val emptyContacts = emptyList<ContactItem>()
    assertTrue(
      com.example.sonicdialer.ai.OfflineCommandParser.parse("call the last number", emptyContacts)
        is com.example.sonicdialer.ai.ParsedAssistantIntent.CallLastNumber
    )
    assertTrue(
      com.example.sonicdialer.ai.OfflineCommandParser.parse("Call back", emptyContacts)
        is com.example.sonicdialer.ai.ParsedAssistantIntent.CallLastNumber
    )
    assertTrue(
      com.example.sonicdialer.ai.OfflineCommandParser.parse("Yesterday's calls", emptyContacts)
        is com.example.sonicdialer.ai.ParsedAssistantIntent.ShowYesterdayCalls
    )
    val recNav = com.example.sonicdialer.ai.OfflineCommandParser.parse("Show recordings", emptyContacts)
    assertTrue(recNav is com.example.sonicdialer.ai.ParsedAssistantIntent.NavigateScreen)
    assertEquals("shield", (recNav as com.example.sonicdialer.ai.ParsedAssistantIntent.NavigateScreen).route)
  }

  @Test
  fun liquidGlassMathAndDustbinHitbox_computeAccurateMorphPinchAndGrid() {
    assertEquals(0f, com.example.sonicdialer.ui.components.LiquidDropletMath.morphProgress(25f, 200f), 0.001f)
    assertEquals(0.5f, com.example.sonicdialer.ui.components.LiquidDropletMath.morphProgress(-100f, 200f), 0.001f)
    assertEquals(1.0f, com.example.sonicdialer.ui.components.LiquidDropletMath.morphProgress(-450f, 200f), 0.001f)
    assertTrue(com.example.sonicdialer.ui.components.LiquidDropletMath.topWidthRatio(1f) < 1f)
    assertTrue(com.example.sonicdialer.ui.components.LiquidDropletMath.shouldCollapseOnRelease(0.5f, 0f))
    assertFalse(com.example.sonicdialer.ui.components.LiquidDropletMath.shouldCollapseOnRelease(0.2f, 0f))

    assertTrue(com.example.sonicdialer.ui.components.PinchGestureMath.isPinchInTriggered(0.68f, 2, true))
    assertFalse(com.example.sonicdialer.ui.components.PinchGestureMath.isPinchInTriggered(0.68f, 1, true))
    assertFalse(com.example.sonicdialer.ui.components.PinchGestureMath.isPinchInTriggered(0.68f, 2, false))

    assertEquals(16f, com.example.sonicdialer.ui.components.PositionGridMath.snapDp(19f, true, 8f), 0.001f)
    assertEquals(19f, com.example.sonicdialer.ui.components.PositionGridMath.snapDp(19f, false, 8f), 0.001f)

    assertTrue(
      com.example.sonicdialer.telecom.DustbinHitboxMath.isOverDustbin(
        pillCenterX = 540f,
        pillCenterY = 2050f,
        screenWidthPx = 1080,
        screenHeightPx = 2400
      )
    )
    assertFalse(
      com.example.sonicdialer.telecom.DustbinHitboxMath.isOverDustbin(
        pillCenterX = 200f,
        pillCenterY = 300f,
        screenWidthPx = 1080,
        screenHeightPx = 2400
      )
    )
  }

  @Test
  fun visionCapabilityResolver_detectsTextOnlyVsVisionModels() {
    assertTrue(
      com.example.sonicdialer.ai.VisionCapabilityResolver.check(
        com.example.sonicdialer.data.model.AiProviderOption.GEMINI,
        "gemini-2.0-flash"
      ).supported
    )
    assertFalse(
      com.example.sonicdialer.ai.VisionCapabilityResolver.check(
        com.example.sonicdialer.data.model.AiProviderOption.OPENROUTER,
        "deepseek/deepseek-chat"
      ).supported
    )
    assertFalse(
      com.example.sonicdialer.ai.VisionCapabilityResolver.check(
        com.example.sonicdialer.data.model.AiProviderOption.OPENAI_COMPATIBLE,
        "qwen-2.5-72b"
      ).supported
    )
    assertTrue(
      com.example.sonicdialer.ai.VisionCapabilityResolver.check(
        com.example.sonicdialer.data.model.AiProviderOption.OPENROUTER,
        "openai/gpt-4o-mini"
      ).supported
    )
  }

  @Test
  fun themeResolveForScreen_inheritsGlobalThenAppliesSpecificOverrides() {
    val base = com.example.sonicdialer.theme.SonicThemePresets.LIQUID_GLASS.copy(
      screenOverrides = mapOf(
        com.example.sonicdialer.theme.ThemeTargetScreen.GLOBAL to com.example.sonicdialer.theme.ScreenThemeOverride(
          accentColorArgb = 0xFF112233L,
          glassOpacity = 0.65f
        ),
        com.example.sonicdialer.theme.ThemeTargetScreen.INCOMING_CALL to com.example.sonicdialer.theme.ScreenThemeOverride(
          accentColorArgb = 0xFF445566L,
          buttons = mapOf(
            "answer_btn" to com.example.sonicdialer.theme.ButtonStyleConfig(id = "answer_btn", labelText = "Pick Up")
          )
        )
      )
    )
    val dialResolved = base.resolveForScreen(com.example.sonicdialer.theme.ThemeTargetScreen.DIAL_PAD)
    assertEquals(0xFF112233L, dialResolved.accentColorArgb)
    assertEquals(0.65f, dialResolved.glassOpacity, 0.001f)

    val incomingResolved = base.resolveForScreen(com.example.sonicdialer.theme.ThemeTargetScreen.INCOMING_CALL)
    assertEquals(0xFF445566L, incomingResolved.accentColorArgb)
    assertEquals("Pick Up", incomingResolved.buttons["answer_btn"]?.labelText)
  }
}
