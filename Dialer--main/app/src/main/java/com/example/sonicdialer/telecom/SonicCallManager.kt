package com.example.sonicdialer.telecom

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.DisconnectCause
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.local.ContactPreferenceDao
import com.example.sonicdialer.data.local.ContactPreferenceEntity
import com.example.sonicdialer.data.local.SonicPreferencesRepository
import com.example.sonicdialer.data.local.toPhotoCustomization
import com.example.sonicdialer.data.model.CallDisplayMode
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.CallerIdentity
import com.example.sonicdialer.data.model.PhysicalButtonAction
import com.example.sonicdialer.data.model.RecordingQualityOption
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.data.model.VibrationPatternOption
import com.example.sonicdialer.data.repository.CallerIdRepository
import com.example.sonicdialer.sonicdialer.ui.call.InCallActivity
import com.example.sonicdialer.theme.AfterAnswerBehavior
import com.example.sonicdialer.theme.CallExperienceProfile
import com.example.sonicdialer.theme.IncomingCallDisplayMode
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.ThemeManager
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class CallEntryUi(
  val callId: String,
  val number: String,
  val state: Int,
  val simLabel: String?,
  val identity: CallerIdentity,
  val connectTimeMillis: Long,
  val canHold: Boolean,
  val canSwap: Boolean,
  val canMerge: Boolean,
  val isConference: Boolean
)

data class CallAudioUiState(
  val isMuted: Boolean = false,
  val route: Int = CallAudioState.ROUTE_EARPIECE,
  val supportedRoutes: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER
)

data class CallSessionState(
  val calls: List<CallEntryUi> = emptyList(),
  val primaryCall: CallEntryUi? = null,
  val secondaryCall: CallEntryUi? = null,
  val audioState: CallAudioUiState = CallAudioUiState(),
  val activeDurationSeconds: Long = 0L,
  val isRingerSilenced: Boolean = false,
  val isCompactMinimized: Boolean = false,
  val isPinchMinimized: Boolean = false,
  val isIslandDismissedVisually: Boolean = false,
  val isIslandExpanded: Boolean = false,
  val isDialpadVisible: Boolean = false,
  val areControlsVisible: Boolean = true,
  val uiModeOverride: CallDisplayMode? = null,
  val detectedForegroundPackage: String? = null,
  val activeCallProfile: CallExperienceProfile? = null
) {
  val hasCalls: Boolean get() = calls.isNotEmpty()
  val isIncomingRinging: Boolean
    get() = calls.any { it.state == Call.STATE_RINGING }
}

data class CompletedCallEvent(
  val callId: String,
  val number: String,
  val contactName: String?,
  val durationSeconds: Long,
  val wasMissed: Boolean,
  val isUnknownCaller: Boolean,
  val endedAtMillis: Long = System.currentTimeMillis()
)

class SonicCallManager(
  private val context: Context,
  private val callerIdRepository: CallerIdRepository,
  private val preferencesRepository: SonicPreferencesRepository,
  private val contactPreferenceDao: ContactPreferenceDao,
  val recordingManager: CallRecordingManager,
  private val themeManager: ThemeManager? = null
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var inCallService: InCallService? = null
  private val activeCalls = LinkedHashMap<String, Call>()
  private val resolvedIdentities = HashMap<String, CallerIdentity>()
  private val ringingCallIds = HashSet<String>()
  private val userHandledCallIds = HashSet<String>()
  private val notifiedMissedIds = HashSet<String>()
  private val disconnectingCallIds = HashSet<String>()
  private val optimisticStates = HashMap<String, Int>()
  private val optimisticConnectTimes = HashMap<String, Long>()
  private val autoRecordTriggeredForCallIds = HashSet<String>()
  private val emittedEndEventIds = HashSet<String>()
  private val resolvedCallProfiles = HashMap<String, CallExperienceProfile>()
  private val resolvedForegroundPackages = HashMap<String, String?>()

  private var durationTickerJob: Job? = null
  private var flipDetector: FlipToSilenceDetector? = null
  private val ringtonePlayer = CallRingtonePlayer(context)
  private var isInCallActivityForeground: Boolean = false
  private var userMinimizedCallUi: Boolean = false
  private var floatingOverlay: FloatingCallPillOverlay? = null
  private var screenOffReceiverRegistered: Boolean = false

  @Volatile
  var currentSettings: SonicSettings = SonicSettings()
    private set

  @Volatile
  var currentThemeConfig: SonicThemeConfig = SonicThemePresets.AMOLED_BLACK
    private set

  private val contactPrefCache = ConcurrentHashMap<String, ContactPreferenceEntity>()

  private val _sessionState = MutableStateFlow(CallSessionState())
  val sessionState: StateFlow<CallSessionState> = _sessionState.asStateFlow()

  private val _lastCallErrorMessage = MutableStateFlow<String?>(null)
  val lastCallErrorMessage: StateFlow<String?> = _lastCallErrorMessage.asStateFlow()

  private val _completedCallEvents = MutableSharedFlow<CompletedCallEvent>(extraBufferCapacity = 16)
  val completedCallEvents: SharedFlow<CompletedCallEvent> = _completedCallEvents.asSharedFlow()

  private val screenOffReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      val action = intent?.action
      if ((action == Intent.ACTION_SCREEN_OFF || action == Intent.ACTION_SCREEN_ON) &&
        (currentSettings.silenceRingerOnScreenOff || currentSettings.silenceRingerOnButtonPress) &&
        _sessionState.value.isIncomingRinging
      ) {
        silenceRinger()
      }
    }
  }

  private val callCallback = object : Call.Callback() {
    override fun onStateChanged(call: Call, state: Int) {
      handleCallStateChange(call, state)
    }

    override fun onDetailsChanged(call: Call, details: Call.Details) {
      refreshCallSession()
    }
  }

  init {
    scope.launch {
      preferencesRepository.settingsFlow.collect { latest ->
        currentSettings = latest
        if (activeCalls.isNotEmpty()) {
          updateServiceNotification()
          syncFloatingOverlay()
        }
      }
    }
    scope.launch {
      themeManager?.activeTheme?.collect { latestTheme ->
        currentThemeConfig = latestTheme
        if (activeCalls.isNotEmpty()) {
          syncFloatingOverlay()
        }
      }
    }
    scope.launch {
      contactPreferenceDao.observeAll().collect { prefs ->
        contactPrefCache.clear()
        prefs.forEach { pref ->
          val norm = PhoneNumberUtils.normalize(pref.phoneNumber)
          if (norm.isNotEmpty()) {
            contactPrefCache[norm] = pref
          }
          contactPrefCache[pref.phoneNumber] = pref
        }
        if (activeCalls.isNotEmpty()) {
          refreshCallSession()
        }
      }
    }
  }

  fun clearCallErrorMessage() {
    _lastCallErrorMessage.value = null
  }

  fun getPreferredSimSlotSync(number: String): Int? {
    val direct = findContactPrefSync(number)
    return direct?.preferredSimSlot?.takeIf { it >= 0 }
  }

  private fun findContactPrefSync(number: String): ContactPreferenceEntity? {
    val norm = PhoneNumberUtils.normalize(number)
    val direct = contactPrefCache[norm] ?: contactPrefCache[number.trim()]
    if (direct != null) return direct
    return contactPrefCache.values.firstOrNull {
      PhoneNumberUtils.numbersMatch(it.phoneNumber, number)
    }
  }

  fun setInCallActivityForeground(foreground: Boolean) {
    isInCallActivityForeground = foreground
    if (foreground) {
      userMinimizedCallUi = false
    }
    syncFloatingOverlay()
  }

  fun markUserMinimizedCallUi(minimized: Boolean) {
    userMinimizedCallUi = minimized
  }

  fun shouldAutoOpenCallUiOnLauncherReopen(fromLauncher: Boolean = false): Boolean {
    val s = _sessionState.value
    if (!s.hasCalls || isInCallActivityForeground) return false
    if (!userMinimizedCallUi) return true
    return fromLauncher && s.primaryCall?.state != Call.STATE_RINGING
  }

  fun attachService(service: InCallService) {
    inCallService = service
    if (floatingOverlay == null) {
      floatingOverlay = FloatingCallPillOverlay(
        context = context,
        onAnswer = { answerActiveRinging() },
        onDecline = { rejectActiveRinging() },
        onToggleMute = { toggleMute() },
        onToggleSpeaker = { toggleSpeaker() },
        onEndCall = { disconnectPrimary() },
        onExpandedChanged = { expanded ->
          _sessionState.value = _sessionState.value.copy(isIslandExpanded = expanded)
        },
        onDismissToDustbin = { dismissDynamicIslandVisually() }
      )
    }
    reconcileActiveCalls()
  }

  fun reconcileActiveCalls() {
    val service = inCallService ?: return
    val serviceCalls = service.calls
    val liveIds = serviceCalls.map { callKey(it) }.toSet()

    serviceCalls.forEach { call ->
      val key = callKey(call)
      if (!activeCalls.containsKey(key)) {
        onCallAdded(call)
      }
    }

    val stale = activeCalls.keys.filter { !liveIds.contains(it) }
    stale.forEach { id ->
      activeCalls.remove(id)?.let { runCatching { it.unregisterCallback(callCallback) } }
      resolvedIdentities.remove(id)
      optimisticStates.remove(id)
      optimisticConnectTimes.remove(id)
      disconnectingCallIds.remove(id)
      ringingCallIds.remove(id)
      userHandledCallIds.remove(id)
      emittedEndEventIds.remove(id)
      resolvedCallProfiles.remove(id)
      resolvedForegroundPackages.remove(id)
    }

    if (activeCalls.isEmpty()) {
      unregisterScreenOffReceiver()
      ringtonePlayer.stop()
      ringtonePlayer.restoreAudioStateAfterCall()
      stopFlipDetector()
      stopVibrator()
      stopDurationTicker()
      floatingOverlay?.dismiss()
      userMinimizedCallUi = false
      _sessionState.value = CallSessionState()
      CallNotificationHelper.cancelCallNotification(context)
    } else {
      @Suppress("DEPRECATION")
      service.callAudioState?.let { audio ->
        _sessionState.value = _sessionState.value.copy(
          audioState = CallAudioUiState(
            isMuted = audio.isMuted,
            route = audio.route,
            supportedRoutes = audio.supportedRouteMask
          )
        )
      }
      refreshCallSession()
      ensureDurationTicker()
    }
  }

  fun refreshActiveNotification() {
    if (inCallService != null && activeCalls.isNotEmpty()) {
      updateServiceNotification()
    }
  }

  fun detachService() {
    unregisterScreenOffReceiver()
    ringtonePlayer.stop()
    ringtonePlayer.restoreAudioStateAfterCall()
    stopFlipDetector()
    stopVibrator()
    stopDurationTicker()
    floatingOverlay?.dismiss()
    floatingOverlay = null
    if (recordingManager.state.value.isRecording) {
      recordingManager.stopRecording()
    }
    activeCalls.values.forEach { runCatching { it.unregisterCallback(callCallback) } }
    activeCalls.clear()
    optimisticStates.clear()
    optimisticConnectTimes.clear()
    disconnectingCallIds.clear()
    emittedEndEventIds.clear()
    resolvedCallProfiles.clear()
    resolvedForegroundPackages.clear()
    userMinimizedCallUi = false
    inCallService = null
    _sessionState.value = CallSessionState()
    CallNotificationHelper.cancelCallNotification(context)
  }

  fun onCallAdded(call: Call) {
    val id = callKey(call)
    if (activeCalls.containsKey(id)) return
    activeCalls[id] = call
    call.registerCallback(callCallback)
    userMinimizedCallUi = false

    val state = getRawCallStateCompat(call)
    if (state == Call.STATE_RINGING) {
      ringingCallIds.add(id)
      resolveAndStoreCallProfile(id)
    } else if (!resolvedCallProfiles.containsKey(id)) {
      resolvedCallProfiles[id] = currentThemeConfig.callExperience.defaultProfile
    }

    val number = extractNumber(call)
    val telecomName = call.details?.callerDisplayName
    val customPhoto = findContactPrefSync(number)?.toPhotoCustomization()
    resolvedIdentities[id] = CallerIdentity(
      normalizedNumber = number,
      displayName = telecomName,
      businessCategory = null,
      source = if (!telecomName.isNullOrBlank()) CallerIdSource.GOOGLE_CARRIER else CallerIdSource.UNKNOWN,
      spamStatus = SpamStatus.UNKNOWN,
      customPhoto = customPhoto
    )

    if (_sessionState.value.isRingerSilenced && state == Call.STATE_RINGING) {
      _sessionState.value = _sessionState.value.copy(isRingerSilenced = false)
    }
    if (state == Call.STATE_RINGING) {
      _sessionState.value = _sessionState.value.copy(
        isIslandDismissedVisually = false,
        isPinchMinimized = false
      )
    }

    refreshCallSession()
    ensureDurationTicker()

    val cached = currentSettings
    if (state == Call.STATE_RINGING) {
      startIncomingAlerts(id, number, cached)
    }

    scope.launch {
      val resolved = callerIdRepository.resolveCaller(number, telecomName, currentSettings)
      if (!activeCalls.containsKey(id)) return@launch
      val latestCustom = findContactPrefSync(number)?.toPhotoCustomization()
      val identity = if (latestCustom != null) resolved.copy(customPhoto = latestCustom) else resolved
      resolvedIdentities[id] = identity
      refreshCallSession()

      val effective = getEffectiveCallState(call, id)
      if (effective == Call.STATE_RINGING &&
        currentSettings.smartCallScreening &&
        identity.source != CallerIdSource.CONTACTS
      ) {
        val pref = findContactPrefSync(number)
        if (pref?.vipBypassProtection != true) {
          silenceRinger()
        }
      }

      if (effective == Call.STATE_ACTIVE) {
        maybeAutoRecord(id, number, identity.displayName, currentSettings)
      }
    }
  }

  fun onCallRemoved(call: Call) {
    val id = callKey(call)
    val lastState = getRawCallStateCompat(call)
    val number = extractNumber(call)
    val identity = resolvedIdentities[id]
    val cause = call.details?.disconnectCause

    val wasMissed = shouldNotifyMissed(id, lastState, cause)
    if (wasMissed) {
      notifyMissedOnce(id, number, identity?.displayName, call)
    }
    emitCompletedCallEventOnce(id, call, number, identity, wasMissed)

    runCatching { call.unregisterCallback(callCallback) }
    activeCalls.remove(id)
    resolvedIdentities.remove(id)
    autoRecordTriggeredForCallIds.remove(id)
    optimisticStates.remove(id)
    optimisticConnectTimes.remove(id)
    disconnectingCallIds.remove(id)
    ringingCallIds.remove(id)
    userHandledCallIds.remove(id)
    notifiedMissedIds.remove(id)
    emittedEndEventIds.remove(id)
    resolvedCallProfiles.remove(id)
    resolvedForegroundPackages.remove(id)

    if (activeCalls.isEmpty()) {
      unregisterScreenOffReceiver()
      ringtonePlayer.stop()
      ringtonePlayer.restoreAudioStateAfterCall()
      stopFlipDetector()
      stopVibrator()
      stopDurationTicker()
      floatingOverlay?.dismiss()
      userMinimizedCallUi = false
      if (recordingManager.state.value.isRecording) {
        recordingManager.stopRecording()
      }
      _sessionState.value = CallSessionState()
      inCallService?.let {
        ServiceCompat.stopForeground(it, ServiceCompat.STOP_FOREGROUND_REMOVE)
      }
      CallNotificationHelper.cancelCallNotification(context)
    } else {
      if (activeCalls.entries.none { (key, c) -> getEffectiveCallState(c, key) == Call.STATE_RINGING }) {
        unregisterScreenOffReceiver()
        ringtonePlayer.stop()
        stopFlipDetector()
        stopVibrator()
      }
      refreshCallSession()
    }
  }

  fun onAudioStateChanged(audioState: CallAudioState?) {
    if (audioState == null) return
    _sessionState.value = _sessionState.value.copy(
      audioState = CallAudioUiState(
        isMuted = audioState.isMuted,
        route = audioState.route,
        supportedRoutes = audioState.supportedRouteMask
      )
    )
    updateServiceNotification()
    syncFloatingOverlay()
  }

  private fun handleCallStateChange(call: Call, state: Int) {
    val id = callKey(call)
    optimisticStates.remove(id)

    if (state == Call.STATE_RINGING) {
      ringingCallIds.add(id)
      if (!resolvedCallProfiles.containsKey(id)) {
        resolveAndStoreCallProfile(id)
      }
      if (!_sessionState.value.isRingerSilenced) {
        startIncomingAlerts(id, extractNumber(call), currentSettings)
      }
    } else if (state == Call.STATE_ACTIVE) {
      userHandledCallIds.add(id)
      optimisticConnectTimes.remove(id)
    }

    if (state != Call.STATE_RINGING &&
      activeCalls.entries.none { (key, c) -> getEffectiveCallState(c, key) == Call.STATE_RINGING }
    ) {
      unregisterScreenOffReceiver()
      ringtonePlayer.stop()
      stopFlipDetector()
      stopVibrator()
    }

    if (state == Call.STATE_ACTIVE) {
      val identity = resolvedIdentities[id]
      scope.launch {
        maybeAutoRecord(id, extractNumber(call), identity?.displayName, currentSettings)
      }
    }

    if (state == Call.STATE_DISCONNECTED) {
      val cause = call.details?.disconnectCause
      val number = extractNumber(call)
      val identity = resolvedIdentities[id]

      val anyOtherActive = activeCalls.entries.any { (otherId, otherCall) ->
        otherId != id && getEffectiveCallState(otherCall, otherId) == Call.STATE_ACTIVE
      }
      if (!anyOtherActive && recordingManager.state.value.isRecording) {
        recordingManager.stopRecording()
      }

      val wasMissed = shouldNotifyMissed(id, state, cause)
      if (wasMissed) {
        notifyMissedOnce(id, number, identity?.displayName, call)
      } else if (!ringingCallIds.contains(id) && !userHandledCallIds.contains(id)) {
        val failureMsg = when (cause?.code) {
          DisconnectCause.BUSY -> "Recipient line is busy"
          DisconnectCause.ERROR -> cause.reason?.toString()?.takeIf { it.isNotBlank() }
            ?: "Call failed (network/carrier error)"
          DisconnectCause.RESTRICTED -> "Calling is restricted by carrier or settings"
          else -> null
        }
        if (failureMsg != null) {
          _lastCallErrorMessage.value = failureMsg
        }
      }
      emitCompletedCallEventOnce(id, call, number, identity, wasMissed)
    }

    refreshCallSession()
  }

  private fun emitCompletedCallEventOnce(
    id: String,
    call: Call,
    number: String,
    identity: CallerIdentity?,
    wasMissed: Boolean
  ) {
    if (!emittedEndEventIds.add(id)) return
    val connectTime = call.details?.connectTimeMillis?.takeIf { it > 0L } ?: optimisticConnectTimes[id] ?: 0L
    val durSec = if (connectTime > 0L) {
      ((System.currentTimeMillis() - connectTime) / 1000L).coerceAtLeast(0L)
    } else 0L
    _completedCallEvents.tryEmit(
      CompletedCallEvent(
        callId = id,
        number = number,
        contactName = identity?.displayName,
        durationSeconds = durSec,
        wasMissed = wasMissed,
        isUnknownCaller = identity == null || identity.source == CallerIdSource.UNKNOWN
      )
    )
  }

  private fun shouldNotifyMissed(id: String, state: Int, cause: DisconnectCause?): Boolean {
    if (notifiedMissedIds.contains(id)) return false
    if (cause?.code == DisconnectCause.MISSED) return true
    val wasRinging = ringingCallIds.contains(id) || state == Call.STATE_RINGING
    val handled = userHandledCallIds.contains(id)
    return wasRinging && !handled && (
      cause?.code == DisconnectCause.CANCELED ||
        (state == Call.STATE_DISCONNECTED && cause?.code != DisconnectCause.REJECTED) ||
        state == Call.STATE_RINGING
      )
  }

  private fun notifyMissedOnce(id: String, number: String, displayName: String?, call: Call) {
    if (!notifiedMissedIds.add(id)) return
    val handleId = call.details?.accountHandle?.id
    val simSlot = when {
      handleId == null -> -1
      handleId.endsWith("0") || handleId.contains("sim1", ignoreCase = true) -> 0
      handleId.endsWith("1") || handleId.contains("sim2", ignoreCase = true) -> 1
      else -> -1
    }
    CallNotificationHelper.showMissedCallNotification(
      context = context,
      number = number,
      displayName = displayName,
      timestampMillis = System.currentTimeMillis(),
      simSlot = simSlot
    )
  }

  private suspend fun maybeAutoRecord(
    callId: String,
    number: String,
    name: String?,
    settings: SonicSettings
  ) {
    if (!settings.callRecordingEnabled) return
    if (autoRecordTriggeredForCallIds.contains(callId)) return
    val pref = findContactPrefSync(number) ?: contactPreferenceDao.findByNumber(number)
    val shouldRecord = settings.autoRecordAllCalls || pref?.autoRecordAllowed == true
    if (shouldRecord && recordingManager.hasRecordPermission()) {
      autoRecordTriggeredForCallIds.add(callId)
      if (recordingManager.startRecording(number, name, settings.recordingQuality)) {
        updateServiceNotification()
      }
    }
  }

  fun answerActiveRinging(videoState: Int = VideoProfile.STATE_AUDIO_ONLY) {
    val entry = activeCalls.entries.firstOrNull { (id, call) ->
      getEffectiveCallState(call, id) == Call.STATE_RINGING
    } ?: return
    val (id, ringing) = entry
    if (disconnectingCallIds.contains(id)) return

    userHandledCallIds.add(id)
    unregisterScreenOffReceiver()
    ringtonePlayer.stop()
    stopFlipDetector()
    stopVibrator()
    optimisticStates[id] = Call.STATE_ACTIVE
    optimisticConnectTimes[id] = System.currentTimeMillis()
    ringing.answer(videoState)
    refreshCallSession()
  }

  fun rejectActiveRinging(withSmsMessage: String? = null) {
    val entry = activeCalls.entries.firstOrNull { (id, call) ->
      getEffectiveCallState(call, id) == Call.STATE_RINGING
    } ?: return
    val (id, ringing) = entry
    if (!disconnectingCallIds.add(id)) return

    userHandledCallIds.add(id)
    unregisterScreenOffReceiver()
    ringtonePlayer.stop()
    stopFlipDetector()
    stopVibrator()
    optimisticStates[id] = Call.STATE_DISCONNECTING
    if (!withSmsMessage.isNullOrBlank()) {
      ringing.reject(true, withSmsMessage)
      SystemTelephonyHelper.openSmsApp(context, extractNumber(ringing), withSmsMessage)
    } else {
      ringing.reject(false, null)
    }
    refreshCallSession()
  }

  fun disconnectPrimary() {
    val target = findPrimaryCall() ?: activeCalls.values.firstOrNull() ?: return
    val id = callKey(target)
    if (!disconnectingCallIds.add(id)) return

    val currentState = getEffectiveCallState(target, id)
    userHandledCallIds.add(id)
    unregisterScreenOffReceiver()
    ringtonePlayer.stop()
    stopFlipDetector()
    stopVibrator()
    if (activeCalls.size <= 1 && recordingManager.state.value.isRecording) {
      recordingManager.stopRecording()
    }
    optimisticStates[id] = Call.STATE_DISCONNECTING

    if (currentState == Call.STATE_RINGING) {
      target.reject(false, null)
    } else {
      target.disconnect()
    }

    if (activeCalls.size <= 1) {
      floatingOverlay?.dismiss()
    }
    refreshCallSession()
  }

  fun selectPhoneAccount(handle: PhoneAccountHandle) {
    val target = activeCalls.values.firstOrNull {
      getRawCallStateCompat(it) == Call.STATE_SELECT_PHONE_ACCOUNT
    } ?: findPrimaryCall() ?: return
    target.phoneAccountSelected(handle, false)
  }

  fun toggleHold() {
    val target = findPrimaryCall() ?: return
    val state = getRawCallStateCompat(target)
    if (state == Call.STATE_HOLDING) {
      target.unhold()
    } else if (state == Call.STATE_ACTIVE) {
      target.hold()
    }
  }

  fun swapCalls() {
    val holding = activeCalls.values.firstOrNull { getRawCallStateCompat(it) == Call.STATE_HOLDING }
    if (holding != null) {
      holding.unhold()
    }
  }

  fun mergeCalls() {
    val callsList = activeCalls.values.toList()
    if (callsList.size >= 2) {
      val first = callsList[0]
      val second = callsList[1]
      runCatching { first.conference(second) }
    }
  }

  fun playDtmf(digit: Char) {
    val target = findPrimaryCall() ?: return
    target.playDtmfTone(digit)
  }

  fun stopDtmf() {
    val target = findPrimaryCall() ?: return
    target.stopDtmfTone()
  }

  fun toggleMute() {
    val current = _sessionState.value.audioState.isMuted
    inCallService?.setMuted(!current)
  }

  fun toggleSpeaker() {
    val currentRoute = _sessionState.value.audioState.route
    val nextRoute = if (currentRoute == CallAudioState.ROUTE_SPEAKER) {
      CallAudioState.ROUTE_EARPIECE
    } else {
      CallAudioState.ROUTE_SPEAKER
    }
    setAudioRoute(nextRoute)
  }

  fun setAudioRoute(route: Int) {
    @Suppress("DEPRECATION")
    inCallService?.setAudioRoute(route)
  }

  fun silenceRinger() {
    unregisterScreenOffReceiver()
    ringtonePlayer.stop()
    stopFlipDetector()
    stopVibrator()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
      runCatching { telecom?.silenceRinger() }
    }
    _sessionState.value = _sessionState.value.copy(isRingerSilenced = true)
  }

  fun setCompactMinimized(minimized: Boolean) {
    _sessionState.value = _sessionState.value.copy(isCompactMinimized = minimized)
  }

  fun setPinchMinimized(minimized: Boolean) {
    _sessionState.value = _sessionState.value.copy(isPinchMinimized = minimized)
  }

  fun dismissDynamicIslandVisually() {
    _sessionState.value = _sessionState.value.copy(
      isIslandDismissedVisually = true,
      isIslandExpanded = false
    )
    floatingOverlay?.dismiss()
  }

  fun restoreDynamicIsland() {
    userMinimizedCallUi = false
    _sessionState.value = _sessionState.value.copy(
      isIslandDismissedVisually = false
    )
    syncFloatingOverlay()
  }

  fun setIslandExpanded(expanded: Boolean) {
    _sessionState.value = _sessionState.value.copy(isIslandExpanded = expanded)
    syncFloatingOverlay()
  }

  fun setDialpadVisible(visible: Boolean) {
    _sessionState.value = _sessionState.value.copy(isDialpadVisible = visible)
  }

  fun setControlsVisible(visible: Boolean) {
    _sessionState.value = _sessionState.value.copy(areControlsVisible = visible)
  }

  fun setUiModeOverride(mode: CallDisplayMode?) {
    _sessionState.value = _sessionState.value.copy(uiModeOverride = mode)
    updateServiceNotification()
    syncFloatingOverlay()
  }

  fun executePhysicalButtonAction(action: PhysicalButtonAction, settings: SonicSettings) {
    val current = _sessionState.value
    when (action) {
      PhysicalButtonAction.ANSWER_CALL -> answerActiveRinging()
      PhysicalButtonAction.DECLINE_CALL -> rejectActiveRinging(null)
      PhysicalButtonAction.REJECT_WITH_SMS -> {
        val sms = settings.rejectWithSmsTemplate.ifBlank { "I'll call you back soon." }
        rejectActiveRinging(sms)
      }
      PhysicalButtonAction.SILENCE_RINGER -> {
        if (current.isIncomingRinging) {
          silenceRinger()
        }
      }
      PhysicalButtonAction.END_CALL -> if (!current.isIncomingRinging) disconnectPrimary()
      PhysicalButtonAction.TOGGLE_MUTE -> if (!current.isIncomingRinging) toggleMute()
      PhysicalButtonAction.TOGGLE_SPEAKER -> if (!current.isIncomingRinging) toggleSpeaker()
      PhysicalButtonAction.OPEN_FULL_CALL_SCREEN -> {
        _sessionState.value = current.copy(
          uiModeOverride = CallDisplayMode.FULL_SCREEN,
          isCompactMinimized = false,
          isIslandExpanded = false,
          areControlsVisible = true
        )
        openInCallScreen()
      }
      PhysicalButtonAction.EXPAND_DYNAMIC_ISLAND -> {
        _sessionState.value = current.copy(
          uiModeOverride = CallDisplayMode.DYNAMIC_ISLAND,
          isIslandExpanded = true
        )
        syncFloatingOverlay()
      }
      PhysicalButtonAction.COLLAPSE_DYNAMIC_ISLAND -> {
        _sessionState.value = current.copy(
          uiModeOverride = CallDisplayMode.DYNAMIC_ISLAND,
          isIslandExpanded = false,
          isCompactMinimized = true
        )
        syncFloatingOverlay()
      }
      PhysicalButtonAction.OPEN_DIALPAD -> {
        if (!current.isIncomingRinging) {
          _sessionState.value = current.copy(
            isDialpadVisible = !current.isDialpadVisible,
            areControlsVisible = true,
            uiModeOverride = CallDisplayMode.FULL_SCREEN
          )
        }
      }
      PhysicalButtonAction.TOGGLE_CALL_INTERFACE -> {
        val effective = current.uiModeOverride ?: settings.callDisplayMode
        val next = if (effective == CallDisplayMode.FULL_SCREEN) {
          CallDisplayMode.DYNAMIC_ISLAND
        } else {
          CallDisplayMode.FULL_SCREEN
        }
        _sessionState.value = current.copy(
          uiModeOverride = next,
          isIslandExpanded = next == CallDisplayMode.DYNAMIC_ISLAND
        )
        updateServiceNotification()
        syncFloatingOverlay()
      }
      PhysicalButtonAction.TOGGLE_CALL_CONTROLS -> {
        _sessionState.value = current.copy(areControlsVisible = !current.areControlsVisible)
      }
      PhysicalButtonAction.NO_ACTION,
      PhysicalButtonAction.RESTORE_DEFAULT_BEHAVIOR -> Unit
    }
  }

  fun openInCallScreen() {
    userMinimizedCallUi = false
    val intent = Intent(context, InCallActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    runCatching { context.startActivity(intent) }
  }

  fun toggleRecording(quality: RecordingQualityOption) {
    if (!currentSettings.callRecordingEnabled && !recordingManager.state.value.isRecording) {
      return
    }
    if (recordingManager.state.value.isRecording) {
      recordingManager.stopRecording()
      updateServiceNotification()
    } else {
      val primary = _sessionState.value.primaryCall ?: return
      if (recordingManager.startRecording(primary.number, primary.identity.displayName, quality)) {
        updateServiceNotification()
      }
    }
  }

  fun toggleRecordingPauseResume() {
    if (recordingManager.togglePauseResume()) {
      updateServiceNotification()
    }
  }

  private fun startIncomingAlerts(callId: String, number: String, settings: SonicSettings) {
    if (settings.flipToSilence) startFlipDetector()
    if (settings.silenceRingerOnScreenOff || settings.silenceRingerOnButtonPress) {
      registerScreenOffReceiver()
    }
    triggerCustomVibrationIfNeeded(settings)
    val pref = findContactPrefSync(number)
    val isVip = pref?.vipBypassProtection == true
    val ringtoneUri = CallRingtonePlayer.selectCustomRingtoneCandidate(
      contactUri = pref?.customRingtoneUri,
      vipGroupUri = settings.groupRingtoneUri,
      defaultAppUri = settings.customRingtoneUri,
      isVip = isVip
    )
    ringtonePlayer.startIfAllowed(
      callId = callId,
      customUriString = ringtoneUri,
      isVipBypassDnd = isVip
    )
  }

  private fun registerScreenOffReceiver() {
    if (screenOffReceiverRegistered) return
    runCatching {
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_SCREEN_ON)
      }
      ContextCompat.registerReceiver(
        context,
        screenOffReceiver,
        filter,
        ContextCompat.RECEIVER_EXPORTED
      )
      screenOffReceiverRegistered = true
    }
  }

  private fun unregisterScreenOffReceiver() {
    if (!screenOffReceiverRegistered) return
    screenOffReceiverRegistered = false
    runCatching { context.unregisterReceiver(screenOffReceiver) }
  }

  private fun startFlipDetector() {
    if (flipDetector == null) {
      flipDetector = FlipToSilenceDetector(context) {
        silenceRinger()
      }
    }
    flipDetector?.start()
  }

  private fun stopFlipDetector() {
    flipDetector?.stop()
  }

  private fun triggerCustomVibrationIfNeeded(settings: SonicSettings) {
    if (settings.vibrationPattern == VibrationPatternOption.SILENT) return
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    if (audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT) return
    val timings = settings.vibrationPattern.timings
    if (timings.isEmpty()) return
    val vibrator = getVibrator() ?: return
    runCatching {
      vibrator.vibrate(VibrationEffect.createWaveform(timings, 0))
    }
  }

  private fun stopVibrator() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.cancel()
        vm?.defaultVibrator?.cancel()
      }
    }
    runCatching { getVibrator()?.cancel() }
  }

  @Suppress("DEPRECATION")
  private fun getVibrator(): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      vm?.defaultVibrator
    } else {
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }

  private fun ensureDurationTicker() {
    if (durationTickerJob?.isActive == true) return
    durationTickerJob = scope.launch {
      while (activeCalls.isNotEmpty()) {
        val primary = findPrimaryCall()
        val primaryId = primary?.let { callKey(it) }
        val effectiveState = if (primary != null && primaryId != null) {
          getEffectiveCallState(primary, primaryId)
        } else 0
        val connectTime = primary?.details?.connectTimeMillis?.takeIf { it > 0L }
          ?: primaryId?.let { optimisticConnectTimes[it] }
          ?: 0L
        val elapsed = if (effectiveState == Call.STATE_ACTIVE && connectTime > 0L) {
          ((System.currentTimeMillis() - connectTime) / 1000L).coerceAtLeast(0L)
        } else 0L
        _sessionState.value = _sessionState.value.copy(activeDurationSeconds = elapsed)
        recordingManager.tickElapsedIfRecording()
        syncFloatingOverlay()
        delay(1000L)
      }
    }
  }

  private fun stopDurationTicker() {
    durationTickerJob?.cancel()
    durationTickerJob = null
  }

  private fun refreshCallSession() {
    val entries = activeCalls.entries.map { (id, call) ->
      val details = call.details
      val caps = details?.callCapabilities ?: 0
      val props = details?.callProperties ?: 0
      val handleId = details?.accountHandle?.id
      val simLabel = when {
        handleId == null -> null
        handleId.endsWith("0") || handleId.contains("sim1", ignoreCase = true) ->
          currentSettings.sim1Label.ifBlank { "SIM 1" }
        handleId.endsWith("1") || handleId.contains("sim2", ignoreCase = true) ->
          currentSettings.sim2Label.ifBlank { "SIM 2" }
        else -> null
      }
      val number = extractNumber(call)
      val latestCustomPhoto = findContactPrefSync(number)?.toPhotoCustomization()
      val baseIdentity = resolvedIdentities[id] ?: CallerIdentity(
        normalizedNumber = number,
        displayName = details?.callerDisplayName,
        businessCategory = null,
        source = CallerIdSource.UNKNOWN,
        spamStatus = SpamStatus.UNKNOWN
      )
      val identity = if (latestCustomPhoto != null) baseIdentity.copy(customPhoto = latestCustomPhoto) else baseIdentity
      val connectTime = details?.connectTimeMillis?.takeIf { it > 0L }
        ?: optimisticConnectTimes[id]
        ?: 0L

      CallEntryUi(
        callId = id,
        number = number,
        state = getEffectiveCallState(call, id),
        simLabel = simLabel,
        identity = identity,
        connectTimeMillis = connectTime,
        canHold = (caps and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0 ||
          (caps and Call.Details.CAPABILITY_HOLD) != 0,
        canSwap = (caps and Call.Details.CAPABILITY_SWAP_CONFERENCE) != 0 || activeCalls.size > 1,
        canMerge = (caps and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0 || activeCalls.size > 1,
        isConference = (props and Call.Details.PROPERTY_CONFERENCE) != 0
      )
    }

    val primary = entries.firstOrNull { it.state == Call.STATE_RINGING }
      ?: entries.firstOrNull { it.state == Call.STATE_SELECT_PHONE_ACCOUNT }
      ?: entries.firstOrNull { it.state == Call.STATE_ACTIVE }
      ?: entries.firstOrNull { it.state == Call.STATE_DIALING || it.state == Call.STATE_CONNECTING }
      ?: entries.firstOrNull()
    val secondary = entries.firstOrNull { it.callId != primary?.callId }

    val activeProfile = primary?.callId?.let { resolvedCallProfiles[it] }
      ?: currentThemeConfig.callExperience.defaultProfile
    val fgPkg = primary?.callId?.let { resolvedForegroundPackages[it] }

    _sessionState.value = _sessionState.value.copy(
      calls = entries,
      primaryCall = primary,
      secondaryCall = secondary,
      detectedForegroundPackage = fgPkg,
      activeCallProfile = if (primary != null) activeProfile else null
    )
    updateServiceNotification()
    syncFloatingOverlay()
  }

  private fun resolveAndStoreCallProfile(callId: String) {
    val studio = currentThemeConfig.callExperience
    val fgPkg = if (studio.foregroundDetectionEnabled) {
      ForegroundAppDetector.detectForegroundPackage(context)
    } else {
      null
    }
    resolvedForegroundPackages[callId] = fgPkg
    resolvedCallProfiles[callId] = studio.resolveProfileForPackage(fgPkg)
  }

  private fun updateServiceNotification() {
    val service = inCallService ?: return
    val primary = _sessionState.value.primaryCall
    if (primary == null || (activeCalls.size <= 1 && primary.state == Call.STATE_DISCONNECTED)) {
      ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
      CallNotificationHelper.cancelCallNotification(context)
      return
    }
    val audio = _sessionState.value.audioState
    val activeProfile = _sessionState.value.activeCallProfile
      ?: currentThemeConfig.callExperience.defaultProfile
    val notifProfile = activeProfile.notificationStyle
    val isRinging = primary.state == Call.STATE_RINGING
    val isNotifStyleIncoming = isRinging &&
      activeProfile.primaryMode == IncomingCallDisplayMode.NOTIFICATION_STYLE
    val canDrawOverlay = Settings.canDrawOverlays(context)
    // Only suppress the incoming alert banner when Dynamic Island overlay is actually allowed to render
    val suppressIncomingBanner = isRinging &&
      activeProfile.primaryMode == IncomingCallDisplayMode.DYNAMIC_ISLAND &&
      !activeProfile.showIncomingNotificationBanner &&
      canDrawOverlay
    val compactOngoing = !isRinging &&
      activeProfile.afterAnswerBehavior == AfterAnswerBehavior.COMPACT_ONGOING
    val fullScreenIntentEnabled = isRinging &&
      !suppressIncomingBanner &&
      (isKeyguardLocked() ||
        (activeProfile.primaryMode == IncomingCallDisplayMode.FULL_SCREEN && currentSettings.callDisplayMode == CallDisplayMode.FULL_SCREEN))

    val notification = CallNotificationHelper.buildCallNotification(
      context = context,
      callerName = primary.identity.displayName ?: primary.number,
      phoneNumber = primary.number,
      callState = primary.state,
      isMuted = audio.isMuted,
      isSpeakerOn = audio.route == CallAudioState.ROUTE_SPEAKER,
      simLabel = if (!isNotifStyleIncoming || notifProfile.showSimBadge) primary.simLabel else null,
      callerIdSubtitle = if (!isNotifStyleIncoming || notifProfile.showSpamBadge) {
        primary.identity.source.label.takeIf { it != CallerIdSource.UNKNOWN.label }
      } else null,
      connectTimeMillis = primary.connectTimeMillis,
      fullScreenIntentEnabled = fullScreenIntentEnabled,
      privacyHideNumber = notifProfile.privacyHideNumber,
      suppressIncomingBanner = suppressIncomingBanner,
      compactOngoing = compactOngoing
    )
    val fgsOk = runCatching {
      val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        if (recordingManager.state.value.isRecording && recordingManager.hasRecordPermission()) {
          ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
          ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        }
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
      } else {
        0
      }
      ServiceCompat.startForeground(
        service,
        CallNotificationHelper.NOTIF_ID_CALL,
        notification,
        fgsType
      )
      true
    }.getOrDefault(false)

    if (!fgsOk) {
      CallNotificationHelper.postCallNotificationFallback(context, notification)
    }
  }

  private fun syncFloatingOverlay() {
    val overlay = floatingOverlay ?: return
    val s = _sessionState.value
    val primary = s.primaryCall
    val activeProfile = s.activeCallProfile ?: currentThemeConfig.callExperience.defaultProfile
    val isRingingState = primary?.state == Call.STATE_RINGING
    val effectiveMode = s.uiModeOverride ?: when {
      isRingingState && activeProfile.primaryMode == IncomingCallDisplayMode.DYNAMIC_ISLAND ->
        CallDisplayMode.DYNAMIC_ISLAND
      isRingingState && activeProfile.primaryMode == IncomingCallDisplayMode.NOTIFICATION_STYLE ->
        CallDisplayMode.FULL_SCREEN
      !isRingingState && activeProfile.afterAnswerBehavior == AfterAnswerBehavior.DYNAMIC_ISLAND_ONGOING ->
        CallDisplayMode.DYNAMIC_ISLAND
      else -> currentSettings.callDisplayMode
    }
    val isDynamicIslandMode = effectiveMode == CallDisplayMode.DYNAMIC_ISLAND
    val suppressedByNotifMode = isRingingState &&
      activeProfile.primaryMode == IncomingCallDisplayMode.NOTIFICATION_STYLE
    val hasOverlayPerm = Settings.canDrawOverlays(context)
    val validState = primary != null &&
      primary.state != Call.STATE_DISCONNECTED &&
      primary.state != Call.STATE_DISCONNECTING &&
      primary.state != Call.STATE_SELECT_PHONE_ACCOUNT

    val suppressedByGameMode = currentSettings.gameModeEnabled &&
      currentSettings.gameModeHideDynamicPillOverlay &&
      !isRingingState &&
      activeProfile.afterAnswerBehavior != AfterAnswerBehavior.DYNAMIC_ISLAND_ONGOING

    val shouldShow = validState &&
      hasOverlayPerm &&
      !s.isIslandDismissedVisually &&
      !isInCallActivityForeground &&
      !isKeyguardLocked() &&
      !suppressedByGameMode &&
      !suppressedByNotifMode &&
      (isDynamicIslandMode || (currentSettings.floatingCallPillEnabled && !isRingingState))

    if (!shouldShow || primary == null) {
      overlay.dismiss()
      return
    }

    val isRinging = primary.state == Call.STATE_RINGING
    val islandProfile = activeProfile.dynamicIsland
    val rawLabel = primary.identity.displayName?.takeIf { it.isNotBlank() }
      ?: if (islandProfile.privacyHideNumber) "Incoming Caller" else primary.number
    val statusText = FloatingCallPillOverlay.formatStatusText(primary.state, s.activeDurationSeconds)
    val theme = currentThemeConfig
    overlay.update(
      shouldShow = true,
      isRinging = isRinging,
      callerLabel = rawLabel,
      statusOrDuration = statusText,
      isMuted = s.audioState.isMuted,
      isSpeakerOn = s.audioState.route == CallAudioState.ROUTE_SPEAKER,
      desiredExpanded = if (!currentSettings.dynamicIslandCompactDefault) true else s.isIslandExpanded,
      pillBgArgb = islandProfile.bgColorArgb ?: activeProfile.customBgColorArgb ?: theme.dynamicIslandBgArgb,
      pillAccentArgb = islandProfile.accentColorArgb ?: activeProfile.customAccentColorArgb ?: theme.dynamicIslandAccentArgb,
      declineColorArgb = theme.declineButtonColorArgb,
      cornerRadiusDp = if (islandProfile.cornerRadiusDp != 28) islandProfile.cornerRadiusDp else theme.dynamicIslandCornerRadiusDp,
      alpha = if (islandProfile.bgAlpha != 0.92f) islandProfile.bgAlpha else theme.dynamicIslandAlpha
    )
  }

  private fun isKeyguardLocked(): Boolean {
    val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    return keyguard?.isKeyguardLocked == true
  }

  private fun findPrimaryCall(): Call? {
    return activeCalls.entries.firstOrNull { (id, c) -> getEffectiveCallState(c, id) == Call.STATE_RINGING }?.value
      ?: activeCalls.entries.firstOrNull { (id, c) -> getEffectiveCallState(c, id) == Call.STATE_SELECT_PHONE_ACCOUNT }?.value
      ?: activeCalls.entries.firstOrNull { (id, c) -> getEffectiveCallState(c, id) == Call.STATE_ACTIVE }?.value
      ?: activeCalls.values.firstOrNull()
  }

  private fun extractNumber(call: Call): String {
    return call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: "Unknown"
  }

  private fun callKey(call: Call): String = System.identityHashCode(call).toString()

  private fun getEffectiveCallState(call: Call, id: String): Int {
    val raw = getRawCallStateCompat(call)
    if (raw == Call.STATE_DISCONNECTED) return Call.STATE_DISCONNECTED
    return optimisticStates[id] ?: raw
  }

  @Suppress("DEPRECATION")
  private fun getRawCallStateCompat(call: Call): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      call.details?.state ?: call.state
    } else {
      call.state
    }
  }
}
