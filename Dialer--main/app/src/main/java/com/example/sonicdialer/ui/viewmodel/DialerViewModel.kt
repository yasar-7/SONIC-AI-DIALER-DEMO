package com.example.sonicdialer.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.ai.AiCallResult
import com.example.sonicdialer.ai.AnalyticsEngine
import com.example.sonicdialer.ai.AutomationActionType
import com.example.sonicdialer.ai.AutomationTriggerType
import com.example.sonicdialer.ai.CallAnalyticsSummary
import com.example.sonicdialer.ai.CallSummaryHelper
import com.example.sonicdialer.ai.CallVoiceControl
import com.example.sonicdialer.ai.OfflineCommandParser
import com.example.sonicdialer.ai.ParsedAssistantIntent
import com.example.sonicdialer.data.local.AutomationRuleEntity
import com.example.sonicdialer.data.local.BlockedRuleEntity
import com.example.sonicdialer.data.local.CallNoteSummaryEntity
import com.example.sonicdialer.data.local.CallRecordingEntity
import com.example.sonicdialer.data.local.CallReminderEntity
import com.example.sonicdialer.data.local.ContactPreferenceEntity
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.local.CustomizationVersionEntity
import com.example.sonicdialer.data.local.MarketplacePackageEntity
import com.example.sonicdialer.data.local.SpamReportEntity
import com.example.sonicdialer.data.local.WorkspaceRecordEntity
import com.example.sonicdialer.data.local.toPhotoCustomization
import com.example.sonicdialer.data.model.AiProviderOption
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.ButtonPressType
import com.example.sonicdialer.data.model.CallLogFilter
import com.example.sonicdialer.data.model.CallLogItem
import com.example.sonicdialer.data.model.CallerIdentity
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.DualSimMode
import com.example.sonicdialer.data.model.PhysicalButton
import com.example.sonicdialer.data.model.PhysicalButtonAction
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.SpamStatus
import com.example.sonicdialer.data.model.T9MatchResult
import com.example.sonicdialer.telecom.CallReminderReceiver
import com.example.sonicdialer.telecom.PhysicalButtonController
import com.example.sonicdialer.telecom.PhysicalButtonEventResult
import com.example.sonicdialer.telecom.PlaceCallResult
import com.example.sonicdialer.telecom.PlaybackMath
import com.example.sonicdialer.telecom.PlayerSnapshot
import com.example.sonicdialer.telecom.RecordingCapabilityReport
import com.example.sonicdialer.telecom.RecordingPlayerController
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.theme.AnimationEffectStyle
import com.example.sonicdialer.theme.AnimationPackItem
import com.example.sonicdialer.theme.AnimationTarget
import com.example.sonicdialer.theme.ButtonStyleConfig
import com.example.sonicdialer.theme.CallScreenLayoutConfig
import com.example.sonicdialer.theme.CallScreenSlot
import com.example.sonicdialer.theme.ExternalThemeJsonConverter
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.LocalImagePaletteExtractor
import com.example.sonicdialer.theme.MarketplaceCatalogItem
import com.example.sonicdialer.theme.RemoteThemeCatalogueItem
import com.example.sonicdialer.theme.ScreenThemeOverride
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.sonicdialer.theme.ThemeManager
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.theme.VersionDiffItem
import com.example.sonicdialer.ui.screens.AssistantChatMessage
import com.example.sonicdialer.ui.screens.PendingAssistantCallConfirmation
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.sonicdialer.workspace.SelectiveMergeOptions
import com.example.sonicdialer.workspace.WorkspaceImportMode
import com.example.sonicdialer.workspace.WorkspaceImportPreview
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PlaybackState(
  val playingId: Long? = null,
  val isPlaying: Boolean = false,
  val positionMs: Int = 0,
  val durationMs: Int = 0,
  val playbackSpeed: Float = 1.0f,
  val isSpeedSupported: Boolean = true,
  val errorMessage: String? = null
)

class DialerViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as SonicDialerApplication
  private val container = app.container

  val settings: StateFlow<SonicSettings> = container.preferencesRepository.settingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SonicSettings())

  val callSession = container.callManager.sessionState
  val recordingState = container.callRecordingManager.state

  private val _dialedDigits = MutableStateFlow("")
  val dialedDigits: StateFlow<String> = _dialedDigits.asStateFlow()

  private val _rawContacts = MutableStateFlow<List<ContactItem>>(emptyList())

  private val _contactsSearch = MutableStateFlow("")
  val contactsSearch: StateFlow<String> = _contactsSearch.asStateFlow()

  private val _rawCallLog = MutableStateFlow<List<CallLogItem>>(emptyList())

  private val _callLogFilter = MutableStateFlow(CallLogFilter.ALL)
  val callLogFilter: StateFlow<CallLogFilter> = _callLogFilter.asStateFlow()

  private val _callLogSearch = MutableStateFlow("")
  val callLogSearch: StateFlow<String> = _callLogSearch.asStateFlow()

  private val _sims = MutableStateFlow<List<SimAccountInfo>>(emptyList())
  val sims: StateFlow<List<SimAccountInfo>> = _sims.asStateFlow()

  private val _selectedSimSlot = MutableStateFlow<Int?>(null)
  val selectedSimSlot: StateFlow<Int?> = _selectedSimSlot.asStateFlow()

  private val _isDefaultDialer = MutableStateFlow(SystemTelephonyHelper.isDefaultDialer(app))
  val isDefaultDialer: StateFlow<Boolean> = _isDefaultDialer.asStateFlow()

  private val _isCallScreeningHeld = MutableStateFlow(SystemTelephonyHelper.isCallScreeningHeld(app))
  val isCallScreeningHeld: StateFlow<Boolean> = _isCallScreeningHeld.asStateFlow()

  private val _lookupResult = MutableStateFlow<CallerIdentity?>(null)
  val lookupResult: StateFlow<CallerIdentity?> = _lookupResult.asStateFlow()

  private val _isLookingUp = MutableStateFlow(false)
  val isLookingUp: StateFlow<Boolean> = _isLookingUp.asStateFlow()

  private val _playbackState = MutableStateFlow(PlaybackState())
  val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

  private val _callFeedbackMessage = MutableStateFlow<String?>(null)
  val callFeedbackMessage: StateFlow<String?> = combine(
    _callFeedbackMessage,
    container.callManager.lastCallErrorMessage
  ) { localMsg, managerMsg ->
    localMsg ?: managerMsg
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  private val _requestedRoute = MutableStateFlow<String?>(null)
  val requestedRoute: StateFlow<String?> = _requestedRoute.asStateFlow()

  private val _pendingDetailNumber = MutableStateFlow<String?>(null)
  val pendingDetailNumber: StateFlow<String?> = _pendingDetailNumber.asStateFlow()

  private val _isPhysicalButtonTestActive = MutableStateFlow(false)
  val isPhysicalButtonTestActive: StateFlow<Boolean> = _isPhysicalButtonTestActive.asStateFlow()

  private val _lastButtonTestResult = MutableStateFlow<PhysicalButtonEventResult?>(null)
  val lastButtonTestResult: StateFlow<PhysicalButtonEventResult?> = _lastButtonTestResult.asStateFlow()

  private val _recordingCapability = MutableStateFlow<RecordingCapabilityReport?>(null)
  val recordingCapability: StateFlow<RecordingCapabilityReport?> = _recordingCapability.asStateFlow()

  private val _isCheckingRecordingCapability = MutableStateFlow(false)
  val isCheckingRecordingCapability: StateFlow<Boolean> = _isCheckingRecordingCapability.asStateFlow()

  private var playbackJob: Job? = null
  private val playerController = RecordingPlayerController(
    context = app,
    onSnapshotChanged = { snap -> applyPlayerSnapshot(snap) },
    onCompleted = { stopProgressTicker() },
    onPositionCheckpoint = { recId, posMs, speed ->
      viewModelScope.launch {
        container.preferencesRepository.update { s ->
          s.copy(
            savedPlaybackRecordingId = recId,
            savedPlaybackPositionMs = posMs,
            savedPlaybackSpeed = speed
          )
        }
      }
    }
  )

  // Dynamic Theme Studio & Remote Catalogue states
  val fontEngine: FontEngine get() = container.fontEngine
  val themeManager: ThemeManager get() = container.themeManager
  val customFonts: StateFlow<List<CustomFontEntity>> = container.fontEngine.observeCustomFonts
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val versionHistory: StateFlow<List<CustomizationVersionEntity>> =
    container.versionHistoryManager.versions
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val marketplacePackages: StateFlow<List<MarketplacePackageEntity>> =
    container.marketplaceInstallManager.installedPackages
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val marketplaceProgress: StateFlow<Map<String, Float>> =
    container.marketplaceInstallManager.downloadProgress

  val workspaceRecords: StateFlow<List<WorkspaceRecordEntity>> =
    container.workspacePackageManager.savedWorkspaces
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _pendingWorkspaceImportUri = MutableStateFlow<Uri?>(null)
  val pendingWorkspaceImportUri: StateFlow<Uri?> = _pendingWorkspaceImportUri.asStateFlow()

  val activeTheme: StateFlow<SonicThemeConfig> = container.themeManager.activeTheme
  val previousTheme: StateFlow<SonicThemeConfig?> = container.themeManager.previousTheme
  val savedThemes: StateFlow<List<SonicThemeConfig>> = container.themeManager.savedThemes
  val canUndoTheme: StateFlow<Boolean> = container.themeManager.canUndo
  val canRedoTheme: StateFlow<Boolean> = container.themeManager.canRedo

  private val _editorTargetScreen = MutableStateFlow(ThemeTargetScreen.INCOMING_CALL)
  val editorTargetScreen: StateFlow<ThemeTargetScreen> = _editorTargetScreen.asStateFlow()

  private val _editorTargetButtonId = MutableStateFlow<String?>(null)
  val editorTargetButtonId: StateFlow<String?> = _editorTargetButtonId.asStateFlow()

  private val _remoteThemes = MutableStateFlow<List<RemoteThemeCatalogueItem>>(
    container.remoteThemeRepository.loadCachedCatalogue()
  )
  val remoteThemes: StateFlow<List<RemoteThemeCatalogueItem>> = _remoteThemes.asStateFlow()

  private val _remoteThemeStatus = MutableStateFlow<String?>(null)
  val remoteThemeStatus: StateFlow<String?> = _remoteThemeStatus.asStateFlow()

  private val _isRemoteThemesLoading = MutableStateFlow(false)
  val isRemoteThemesLoading: StateFlow<Boolean> = _isRemoteThemesLoading.asStateFlow()

  private val _isPhotoThemeGenerating = MutableStateFlow(false)
  val isPhotoThemeGenerating: StateFlow<Boolean> = _isPhotoThemeGenerating.asStateFlow()

  private val _photoThemeStatus = MutableStateFlow<String?>(null)
  val photoThemeStatus: StateFlow<String?> = _photoThemeStatus.asStateFlow()

  // Hybrid AI Assistant states
  private val _assistantMessages = MutableStateFlow(
    listOf(
      AssistantChatMessage(
        id = 1L,
        isUser = false,
        text = "Vanakkam! Ask in English, தமிழ், or Tanglish — e.g. \"Amma ku call pannu\", \"Show missed calls\", \"Open Theme Studio\", or \"Speaker on pannu\".",
        modeBadge = "Hybrid AI Ready"
      )
    )
  )
  val assistantMessages: StateFlow<List<AssistantChatMessage>> = _assistantMessages.asStateFlow()

  private val _pendingCallConfirmation = MutableStateFlow<PendingAssistantCallConfirmation?>(null)
  val pendingCallConfirmation: StateFlow<PendingAssistantCallConfirmation?> = _pendingCallConfirmation.asStateFlow()

  private val _ambiguousContactCandidates = MutableStateFlow<List<ContactItem>>(emptyList())
  val ambiguousContactCandidates: StateFlow<List<ContactItem>> = _ambiguousContactCandidates.asStateFlow()

  private val _isAssistantBusy = MutableStateFlow(false)
  val isAssistantBusy: StateFlow<Boolean> = _isAssistantBusy.asStateFlow()

  private val _connectionTestResult = MutableStateFlow<AiCallResult?>(null)
  val connectionTestResult: StateFlow<AiCallResult?> = _connectionTestResult.asStateFlow()

  private val _isTestingConnection = MutableStateFlow(false)
  val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

  private val _isSummarizingCall = MutableStateFlow(false)
  val isSummarizingCall: StateFlow<Boolean> = _isSummarizingCall.asStateFlow()

  private val _credentialRefreshTick = MutableStateFlow(0)
  val credentialRefreshTick: StateFlow<Int> = _credentialRefreshTick.asStateFlow()

  private val _aiCooldownSeconds = MutableStateFlow<Map<AiProviderOption, Int>>(emptyMap())
  val aiCooldownSeconds: StateFlow<Map<AiProviderOption, Int>> = _aiCooldownSeconds.asStateFlow()

  private val _storageUsage = MutableStateFlow(ThemeAssetStorage.computeStorageUsage(app))
  val storageUsage: StateFlow<ThemeAssetStorage.StorageUsageBreakdown> = _storageUsage.asStateFlow()

  val availableAnimationPacks: StateFlow<List<AnimationPackItem>> = combine(
    container.animationStoreManager.downloadedPacks,
    container.animationStoreManager.remoteCatalogue
  ) { _, _ ->
    container.animationStoreManager.allAvailablePacks()
  }.stateIn(
    viewModelScope,
    SharingStarted.WhileSubscribed(5000),
    container.animationStoreManager.allAvailablePacks()
  )
  val animationTargetAssignments: StateFlow<Map<AnimationTarget, AnimationEffectStyle>> =
    container.animationStoreManager.targetAssignments
  val animationStoreStatus: StateFlow<String?> = container.animationStoreManager.statusMessage
  val isAnimationStoreLoading: StateFlow<Boolean> = container.animationStoreManager.isLoading

  val blockRules: StateFlow<List<BlockedRuleEntity>> = container.spamBlockRepository.rulesFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val spamReports: StateFlow<List<SpamReportEntity>> = container.spamBlockRepository.spamReportsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recordings: StateFlow<List<CallRecordingEntity>> = container.recordingRepository.recordingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val contactPreferences: StateFlow<List<ContactPreferenceEntity>> =
    container.database.contactPreferenceDao().observeAll()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val contacts: StateFlow<List<ContactItem>> = combine(
    _rawContacts,
    contactPreferences,
    settings
  ) { rawList, prefs, currentSettings ->
    val prefByLookup = prefs.associateBy { it.contactLookupKey }
    val prefByNorm = prefs.associateBy { PhoneNumberUtils.normalize(it.phoneNumber) }
    val enriched = rawList.map { c ->
      val pref = prefByLookup[c.lookupKey]
        ?: c.phoneNumbers.firstNotNullOfOrNull { prefByNorm[it.normalizedNumber] }
      c.copy(customPhoto = pref?.toPhotoCustomization())
    }
    if (currentSettings.sortContactsByFirstName) {
      enriched.sortedBy { it.displayName.lowercase(Locale.ROOT) }
    } else {
      enriched.sortedBy { c ->
        val parts = c.displayName.trim().split(Regex("\\s+"))
        (parts.lastOrNull() ?: c.displayName).lowercase(Locale.ROOT)
      }
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val callLog: StateFlow<List<CallLogItem>> = combine(
    _rawCallLog,
    contactPreferences,
    settings
  ) { rawLogs, prefs, currentSettings ->
    val prefByNorm = prefs.associateBy { PhoneNumberUtils.normalize(it.phoneNumber) }
    val depth = currentSettings.perfLimitCallHistoryDepth.coerceIn(50, 500)
    rawLogs.take(depth).map { entry ->
      val customPhoto = prefByNorm[entry.normalizedNumber]?.toPhotoCustomization()
      if (customPhoto != null) entry.copy(customPhoto = customPhoto) else entry
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val reminders: StateFlow<List<CallReminderEntity>> =
    container.database.callReminderDao().observeAll()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val callSummaries: StateFlow<List<CallNoteSummaryEntity>> =
    container.database.callNoteSummaryDao().observeAll()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val automationRules: StateFlow<List<AutomationRuleEntity>> =
    container.database.automationRuleDao().observeAll()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val callAnalytics: StateFlow<CallAnalyticsSummary> = callLog
    .map { logs -> AnalyticsEngine.compute(logs) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CallAnalyticsSummary())

  val t9Matches: StateFlow<List<T9MatchResult>> = combine(_dialedDigits, contacts) { query, all ->
    PhoneNumberUtils.searchContactsT9(query, all)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredCallLog: StateFlow<List<CallLogItem>> = combine(
    callLog, _callLogFilter, _callLogSearch
  ) { items, filter, query ->
    items.filter { item ->
      val matchesFilter = when (filter) {
        CallLogFilter.ALL -> true
        CallLogFilter.INCOMING -> item.callType == CallLog.Calls.INCOMING_TYPE
        CallLogFilter.OUTGOING -> item.callType == CallLog.Calls.OUTGOING_TYPE
        CallLogFilter.MISSED -> item.callType == CallLog.Calls.MISSED_TYPE
        CallLogFilter.REJECTED -> item.callType == CallLog.Calls.REJECTED_TYPE
        CallLogFilter.BLOCKED -> item.callType == CallLog.Calls.BLOCKED_TYPE ||
          item.spamStatus == SpamStatus.BLOCKED
      }
      val q = query.trim().lowercase()
      val matchesSearch = q.isEmpty() ||
        item.number.lowercase().contains(q) ||
        (item.cachedName?.lowercase()?.contains(q) == true)
      matchesFilter && matchesSearch
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredContacts: StateFlow<List<ContactItem>> = combine(contacts, _contactsSearch) { list, q ->
    val clean = q.trim().lowercase()
    if (clean.isEmpty()) list
    else list.filter { c ->
      c.displayName.lowercase().contains(clean) ||
        c.phoneNumbers.any { it.number.contains(clean) || it.normalizedNumber.contains(clean) }
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    refreshSystemData()
    refreshStorageUsage()
    viewModelScope.launch {
      val initialSettings = container.preferencesRepository.settingsFlow.first()
      playerController.seedSavedState(
        initialSettings.savedPlaybackRecordingId,
        initialSettings.savedPlaybackPositionMs,
        initialSettings.savedPlaybackSpeed
      )
    }
    viewModelScope.launch {
      container.callManager.completedCallEvents.collect { event ->
        container.automationEngine.onCallCompleted(event)
        delay(450L)
        refreshSystemData()
      }
    }
    viewModelScope.launch {
      while (true) {
        refreshAiCooldownSnapshot()
        delay(1000L)
      }
    }
  }

  fun refreshSystemData() {
    _isDefaultDialer.value = SystemTelephonyHelper.isDefaultDialer(app)
    _isCallScreeningHeld.value = SystemTelephonyHelper.isCallScreeningHeld(app)
    viewModelScope.launch {
      val currentSettings = settings.value
      _sims.value = container.simRepository.getActiveSims(currentSettings)
      _rawContacts.value = container.contactsRepository.loadAllContacts()
      _rawCallLog.value = container.callLogRepository.loadCallLog()
    }
  }

  fun setDialedNumber(number: String) {
    _dialedDigits.value = number
  }

  fun appendDigit(digit: String) {
    _dialedDigits.value = _dialedDigits.value + digit
  }

  fun deleteLastDigit() {
    val cur = _dialedDigits.value
    if (cur.isNotEmpty()) _dialedDigits.value = cur.dropLast(1)
  }

  fun clearDigits() {
    _dialedDigits.value = ""
  }

  fun selectSimSlot(slot: Int?) {
    _selectedSimSlot.value = slot
  }

  fun setCallLogFilter(filter: CallLogFilter) {
    _callLogFilter.value = filter
  }

  fun setCallLogSearch(query: String) {
    _callLogSearch.value = query
  }

  fun setContactsSearch(query: String) {
    _contactsSearch.value = query
  }

  fun clearCallFeedback() {
    _callFeedbackMessage.value = null
    container.callManager.clearCallErrorMessage()
  }

  fun navigateToRoute(route: String) {
    _requestedRoute.value = route
  }

  fun openCallDetails(number: String?) {
    _callLogSearch.value = ""
    _callLogFilter.value = CallLogFilter.MISSED
    _requestedRoute.value = "recents"
    if (!number.isNullOrBlank()) {
      _pendingDetailNumber.value = number
    }
    refreshSystemData()
  }

  fun consumeRequestedRoute() {
    _requestedRoute.value = null
  }

  fun consumePendingDetailNumber() {
    _pendingDetailNumber.value = null
  }

  fun answerIncomingCall() = container.callManager.answerActiveRinging()

  fun declineIncomingCall() = container.callManager.rejectActiveRinging()

  fun toggleCallMute() = container.callManager.toggleMute()

  fun toggleCallSpeaker() = container.callManager.toggleSpeaker()

  fun endActiveCall() = container.callManager.disconnectPrimary()

  fun setIslandExpanded(expanded: Boolean) = container.callManager.setIslandExpanded(expanded)

  fun dismissDynamicIslandVisually() = container.callManager.dismissDynamicIslandVisually()

  fun restoreDynamicIsland() = container.callManager.restoreDynamicIsland()

  fun setPhysicalButtonTestActive(active: Boolean) {
    _isPhysicalButtonTestActive.value = active
    if (!active) _lastButtonTestResult.value = null
  }

  fun reportButtonTestResult(result: PhysicalButtonEventResult) {
    _lastButtonTestResult.value = result
  }

  fun triggerSimulatedButtonAction(
    button: PhysicalButton,
    pressType: ButtonPressType
  ) {
    val currentSettings = container.callManager.currentSettings
    if (!button.isSupportedByAndroid) {
      _lastButtonTestResult.value = PhysicalButtonEventResult(
        button = button,
        pressType = pressType,
        action = PhysicalButtonAction.NO_ACTION,
        executed = false,
        statusMessage = button.supportNote
      )
      return
    }
    val action = PhysicalButtonController.resolveMappedAction(button, pressType, currentSettings)
    val session = container.callManager.sessionState.value
    val executed = if (session.hasCalls) {
      PhysicalButtonController.isActionUsableForState(action, session.isIncomingRinging).also { usable ->
        if (usable) container.callManager.executePhysicalButtonAction(action, currentSettings)
      }
    } else {
      action != PhysicalButtonAction.NO_ACTION && action != PhysicalButtonAction.RESTORE_DEFAULT_BEHAVIOR
    }
    val suffix = if (session.hasCalls && !executed) " (not applicable in current call state)" else ""
    _lastButtonTestResult.value = PhysicalButtonEventResult(
      button = button,
      pressType = pressType,
      action = action,
      executed = executed,
      statusMessage = "Test: ${button.label} (${pressType.label}) -> ${action.label}$suffix"
    )
  }

  fun placeCall(
    rawNumber: String,
    explicitSimSlot: Int? = null,
    isVideo: Boolean = false,
    onAskSimRequired: ((List<SimAccountInfo>) -> Unit)? = null
  ) {
    val number = rawNumber.trim()
    if (!SystemTelephonyHelper.isCallableNumber(number)) {
      _callFeedbackMessage.value = "Enter a valid phone number"
      return
    }
    val currentSettings = container.callManager.currentSettings
    val availableSims = _sims.value
    val cachedPrefSlot = container.callManager.getPreferredSimSlotSync(number)

    val chosenSlot = explicitSimSlot
      ?: _selectedSimSlot.value
      ?: cachedPrefSlot
      ?: when (currentSettings.dualSimMode) {
        DualSimMode.SIM_1 -> 0
        DualSimMode.SIM_2 -> 1
        DualSimMode.LAST_USED -> currentSettings.lastUsedSimSlot
        DualSimMode.ASK_EVERY_TIME -> null
      }

    if (chosenSlot == null && availableSims.size > 1 && onAskSimRequired != null &&
      !SystemTelephonyHelper.isEmergencyNumber(app, number)
    ) {
      onAskSimRequired(availableSims)
      return
    }

    val handle = chosenSlot?.let { slot ->
      availableSims.firstOrNull { it.slotIndex == slot }?.phoneAccountHandle
    } ?: availableSims.firstOrNull()?.phoneAccountHandle

    if (chosenSlot != null) {
      updateSettings { it.copy(lastUsedSimSlot = chosenSlot) }
    }

    when (val result = SystemTelephonyHelper.placeCallWithStatus(app, number, handle, isVideo)) {
      PlaceCallResult.Placed, PlaceCallResult.DialerFallbackOpened -> Unit
      is PlaceCallResult.Failed -> _callFeedbackMessage.value = result.reason
    }
  }

  fun dialSpeedDial(digit: Int): Boolean {
    val pref = contactPreferences.value.firstOrNull { it.speedDialDigit == digit } ?: return false
    placeCall(pref.phoneNumber)
    return true
  }

  fun toggleFavorite(contact: ContactItem) {
    viewModelScope.launch {
      container.contactsRepository.toggleStarred(contact.id, !contact.isStarred)
      _rawContacts.value = container.contactsRepository.loadAllContacts()
    }
  }

  fun saveNewContact(name: String, numbers: List<String>) {
    viewModelScope.launch {
      val pairs = numbers.filter { it.isNotBlank() }
        .map { it to ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE }
      if (container.contactsRepository.insertContact(name, pairs)) {
        _rawContacts.value = container.contactsRepository.loadAllContacts()
      }
    }
  }

  fun updateExistingContact(contactId: Long, name: String, numbers: List<String>) {
    viewModelScope.launch {
      val pairs = numbers.filter { it.isNotBlank() }
        .map { it to ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE }
      if (container.contactsRepository.updateContact(contactId, name, pairs)) {
        _rawContacts.value = container.contactsRepository.loadAllContacts()
      }
    }
  }

  fun deleteContact(contactId: Long) {
    viewModelScope.launch {
      if (container.contactsRepository.deleteContact(contactId)) {
        _rawContacts.value = container.contactsRepository.loadAllContacts()
      }
    }
  }

  fun saveContactPreferences(pref: ContactPreferenceEntity) {
    viewModelScope.launch {
      if (pref.speedDialDigit != null) {
        container.database.contactPreferenceDao().clearSpeedDialSlot(pref.speedDialDigit)
      }
      container.database.contactPreferenceDao().upsert(pref)
    }
  }

  fun saveContactCustomPhoto(
    contact: ContactItem,
    sourceUri: Uri?,
    shape: AvatarShapeOption,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    cornerRadiusDp: Int
  ) {
    viewModelScope.launch {
      val dao = container.database.contactPreferenceDao()
      val existing = dao.findByLookupKey(contact.lookupKey)
        ?: dao.findByNumber(contact.primaryNumber)
      val oldPath = existing?.customPhotoPath.orEmpty()
      val newPath = if (sourceUri != null) {
        ThemeAssetStorage.importContactPhoto(app, sourceUri, contact.lookupKey).getOrElse { err ->
          _callFeedbackMessage.value = "Failed to save contact photo: ${err.message ?: "error"}"
          return@launch
        }
      } else {
        oldPath
      }
      if (newPath.isNotBlank() && oldPath.isNotBlank() && newPath != oldPath) {
        ThemeAssetStorage.deleteFileIfExists(oldPath)
      }
      val base = existing ?: ContactPreferenceEntity(
        contactLookupKey = contact.lookupKey,
        phoneNumber = contact.primaryNumber
      )
      dao.upsert(
        base.copy(
          customPhotoPath = newPath,
          customPhotoShape = shape.name,
          customPhotoZoom = zoom.coerceIn(0.6f, 3.0f),
          customPhotoOffsetX = offsetX.coerceIn(-300f, 300f),
          customPhotoOffsetY = offsetY.coerceIn(-300f, 300f),
          customPhotoCornerRadiusDp = cornerRadiusDp.coerceIn(0, 36)
        )
      )
      refreshStorageUsage()
      _callFeedbackMessage.value = "Updated photo for ${contact.displayName}."
    }
  }

  fun clearContactCustomPhoto(contact: ContactItem) {
    viewModelScope.launch {
      val dao = container.database.contactPreferenceDao()
      val existing = dao.findByLookupKey(contact.lookupKey)
        ?: dao.findByNumber(contact.primaryNumber)
        ?: return@launch
      ThemeAssetStorage.deleteFileIfExists(existing.customPhotoPath)
      dao.upsert(
        existing.copy(
          customPhotoPath = "",
          customPhotoShape = AvatarShapeOption.CIRCLE.name,
          customPhotoZoom = 1.0f,
          customPhotoOffsetX = 0f,
          customPhotoOffsetY = 0f,
          customPhotoCornerRadiusDp = 14
        )
      )
      refreshStorageUsage()
      _callFeedbackMessage.value = "Removed custom photo for ${contact.displayName}."
    }
  }

  fun deleteCallLogEntry(id: Long) {
    viewModelScope.launch {
      if (container.callLogRepository.deleteCallLogEntry(id)) {
        _rawCallLog.value = container.callLogRepository.loadCallLog()
      }
    }
  }

  fun clearAllCallLog() {
    viewModelScope.launch {
      if (container.callLogRepository.clearAllCallLog()) {
        _rawCallLog.value = emptyList()
      }
    }
  }

  fun addBlockRule(type: BlockRuleType, pattern: String, label: String) {
    viewModelScope.launch {
      container.spamBlockRepository.addRule(type, pattern, label)
      _rawCallLog.value = container.callLogRepository.loadCallLog()
    }
  }

  fun toggleBlockRule(id: Long, enabled: Boolean) {
    viewModelScope.launch {
      container.spamBlockRepository.toggleRule(id, enabled)
    }
  }

  fun deleteBlockRule(rule: BlockedRuleEntity) {
    viewModelScope.launch {
      container.spamBlockRepository.deleteRule(rule)
      _rawCallLog.value = container.callLogRepository.loadCallLog()
    }
  }

  fun reportSpam(number: String, category: String = "SPAM", notes: String = "", fraudEvidence: Boolean = false) {
    viewModelScope.launch {
      container.spamBlockRepository.reportSpam(number, category, notes, fraudEvidence)
      _rawCallLog.value = container.callLogRepository.loadCallLog()
    }
  }

  fun clearSpamReport(number: String) {
    viewModelScope.launch {
      container.spamBlockRepository.clearSpamReport(number)
      _rawCallLog.value = container.callLogRepository.loadCallLog()
    }
  }

  fun lookupCallerNumber(number: String) {
    viewModelScope.launch {
      _isLookingUp.value = true
      _lookupResult.value = container.callerIdRepository.resolveCaller(number, null, settings.value)
      _isLookingUp.value = false
    }
  }

  fun scheduleReminder(number: String, name: String?, note: String, delayMinutes: Int) {
    viewModelScope.launch {
      val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
      val id = container.database.callReminderDao().insert(
        CallReminderEntity(
          phoneNumber = number,
          contactName = name,
          note = note,
          triggerAtMillis = triggerAt
        )
      )
      CallReminderReceiver.schedule(app, id, number, name, note, triggerAt)
    }
  }

  fun updateReminder(id: Long, number: String, name: String?, note: String, delayMinutes: Int) {
    viewModelScope.launch {
      val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
      container.database.callReminderDao().updateReminder(
        id = id,
        phoneNumber = number,
        contactName = name,
        note = note,
        triggerAtMillis = triggerAt
      )
      CallReminderReceiver.schedule(app, id, number, name, note, triggerAt)
    }
  }

  fun completeReminder(id: Long) {
    viewModelScope.launch { container.database.callReminderDao().setCompleted(id, true) }
  }

  fun deleteReminder(id: Long) {
    viewModelScope.launch { container.database.callReminderDao().deleteById(id) }
  }

  fun togglePlayRecording(recording: CallRecordingEntity) {
    val snap = playerController.togglePlayPause(recording)
    if (snap.isPlaying) {
      startProgressTicker()
    } else {
      stopProgressTicker()
    }
  }

  fun seekRecordingTo(positionMs: Int) {
    playerController.seekTo(positionMs)
  }

  fun forwardRecording10s() {
    playerController.seekBy(PlaybackMath.SEEK_STEP_MS)
  }

  fun backwardRecording10s() {
    playerController.seekBy(-PlaybackMath.SEEK_STEP_MS)
  }

  fun setRecordingPlaybackSpeed(speed: Float) {
    playerController.setSpeed(speed)
  }

  fun clearPlaybackError() {
    _playbackState.value = _playbackState.value.copy(errorMessage = null)
  }

  fun stopPlayback() {
    stopProgressTicker()
    playerController.stop()
  }

  fun checkRecordingCapability() {
    if (_isCheckingRecordingCapability.value) return
    viewModelScope.launch {
      _isCheckingRecordingCapability.value = true
      _recordingCapability.value = container.callRecordingManager.runCapabilityDiagnostics()
      _isCheckingRecordingCapability.value = false
    }
  }

  private fun startProgressTicker() {
    if (playbackJob?.isActive == true) return
    playbackJob = viewModelScope.launch {
      while (true) {
        val snap = playerController.pollProgress()
        if (snap != null) {
          applyPlayerSnapshot(snap)
        }
        if (!_playbackState.value.isPlaying) break
        delay(150L)
      }
    }
  }

  private fun stopProgressTicker() {
    playbackJob?.cancel()
    playbackJob = null
  }

  private fun applyPlayerSnapshot(snap: PlayerSnapshot) {
    _playbackState.value = PlaybackState(
      playingId = snap.playingId,
      isPlaying = snap.isPlaying,
      positionMs = snap.positionMs,
      durationMs = snap.durationMs,
      playbackSpeed = snap.playbackSpeed,
      isSpeedSupported = snap.isSpeedSupported,
      errorMessage = snap.errorMessage
    )
  }

  fun renameRecording(recording: CallRecordingEntity, newName: String) {
    viewModelScope.launch {
      container.recordingRepository.renameRecording(recording, newName)
    }
  }

  fun deleteRecording(recording: CallRecordingEntity) {
    if (_playbackState.value.playingId == recording.id) stopPlayback()
    viewModelScope.launch {
      container.recordingRepository.deleteRecording(recording)
    }
  }

  fun updateSettings(transform: (SonicSettings) -> SonicSettings) {
    viewModelScope.launch {
      container.preferencesRepository.update(transform)
      val next = settings.value
      withContext(Dispatchers.Main) {
        _sims.value = container.simRepository.getActiveSims(next)
      }
    }
  }

  fun resetAllSettings() {
    viewModelScope.launch {
      container.preferencesRepository.resetAll()
      container.themeManager.resetToDefault()
    }
  }

  // --- Theme Studio v2, Photo-to-Theme & Remote Catalogue ---

  fun applyTheme(theme: SonicThemeConfig) = container.themeManager.applyTheme(theme)

  fun updateThemeWithSummary(theme: SonicThemeConfig, reason: String = "Theme customized") {
    val prev = activeTheme.value
    container.themeManager.applyTheme(theme)
    viewModelScope.launch {
      container.versionHistoryManager.recordVersion(
        theme = theme,
        category = "Studio",
        label = reason.ifBlank { "Studio Edit" }.take(64),
        previousTheme = prev
      )
    }
    if (reason.isNotBlank()) {
      _callFeedbackMessage.value = reason
    }
  }

  fun undoThemeChange() {
    if (!container.themeManager.undoThemeChange()) {
      _callFeedbackMessage.value = "Nothing to undo."
    }
  }

  fun redoThemeChange() {
    if (!container.themeManager.redoThemeChange()) {
      _callFeedbackMessage.value = "Nothing to redo."
    }
  }

  fun rollbackTheme() {
    if (!container.themeManager.rollbackPreviousTheme()) {
      _callFeedbackMessage.value = "No previous theme available to restore."
    }
  }

  fun resetThemeToDefault() = container.themeManager.resetToDefault()

  fun saveCustomTheme(theme: SonicThemeConfig) {
    val prev = activeTheme.value
    val saved = container.themeManager.saveCustomTheme(theme, applyImmediately = true)
    viewModelScope.launch {
      container.versionHistoryManager.recordVersion(
        theme = saved,
        category = if (saved.sourceLabel == "Remixed") "Remix" else "Theme",
        label = "Applied '${saved.name}'".take(64),
        previousTheme = prev
      )
    }
    _callFeedbackMessage.value = "Saved theme \"${saved.name}\""
  }

  // --- Version History, Marketplace & Workspace Actions ---

  fun createManualCheckpoint(label: String) {
    viewModelScope.launch {
      container.versionHistoryManager.recordVersion(
        theme = activeTheme.value,
        category = "Manual",
        label = label.ifBlank { "Manual Checkpoint" }
      )
      _callFeedbackMessage.value = "Saved customization checkpoint."
    }
  }

  fun rollbackToVersion(versionId: Long) {
    viewModelScope.launch {
      container.versionHistoryManager.rollbackToVersion(versionId, container.themeManager).onSuccess { res ->
        _callFeedbackMessage.value = res.warningMessage ?: "Rolled back to '${res.restoredTheme.name}'."
      }.onFailure { err ->
        _callFeedbackMessage.value = "Rollback failed: ${err.message}"
      }
    }
  }

  fun deleteVersionSnapshot(versionId: Long) {
    viewModelScope.launch {
      if (!container.versionHistoryManager.deleteSnapshot(versionId)) {
        _callFeedbackMessage.value = "Active snapshot cannot be deleted."
      }
    }
  }

  fun compareVersionSnapshots(a: CustomizationVersionEntity, b: CustomizationVersionEntity): List<VersionDiffItem> =
    container.versionHistoryManager.compareVersions(a, b)

  fun validateVersionAssets(entity: CustomizationVersionEntity): List<String> =
    container.versionHistoryManager.validateSnapshotAssets(entity)

  fun installMarketplaceItem(item: MarketplaceCatalogItem) {
    viewModelScope.launch {
      container.marketplaceInstallManager.installAndApply(
        item = item,
        currentTheme = activeTheme.value,
        themeManager = container.themeManager,
        versionHistory = container.versionHistoryManager
      ).onSuccess {
        _remoteThemeStatus.value = "Installed & applied '${item.title}'."
        _callFeedbackMessage.value = "Installed '${item.title}'."
      }.onFailure { err ->
        _remoteThemeStatus.value = "Install failed: ${err.message}"
        _callFeedbackMessage.value = "Install failed: ${err.message}"
      }
    }
  }

  fun uninstallMarketplacePackage(packageId: String) {
    viewModelScope.launch {
      container.marketplaceInstallManager.uninstallAndRestorePrevious(
        packageId = packageId,
        currentTheme = activeTheme.value,
        themeManager = container.themeManager,
        versionHistory = container.versionHistoryManager
      ).onSuccess {
        _callFeedbackMessage.value = "Uninstalled package and restored prior state."
      }.onFailure { err ->
        _callFeedbackMessage.value = "Uninstall failed: ${err.message}"
      }
    }
  }

  fun openWorkspaceImportUri(uri: Uri) {
    _pendingWorkspaceImportUri.value = uri
  }

  fun consumePendingWorkspaceImportUri() {
    _pendingWorkspaceImportUri.value = null
  }

  suspend fun exportWorkspaceArchive(title: String, wDp: Int, hDp: Int, dpi: Int): Result<WorkspaceRecordEntity> {
    val res = container.workspacePackageManager.exportWorkspaceArchive(
      title = title,
      currentTheme = activeTheme.value,
      customFonts = customFonts.value,
      fontEngine = container.fontEngine,
      installedPackages = marketplacePackages.value,
      sourceScreenWidthDp = wDp,
      sourceScreenHeightDp = hDp,
      sourceDensityDpi = dpi
    )
    refreshStorageUsage()
    return res
  }

  suspend fun inspectWorkspaceUri(uri: Uri): Result<WorkspaceImportPreview> =
    container.workspacePackageManager.inspectWorkspaceUri(uri)

  suspend fun inspectWorkspaceFile(file: File): Result<WorkspaceImportPreview> =
    container.workspacePackageManager.inspectWorkspaceFile(file)

  suspend fun applyWorkspaceImport(
    preview: WorkspaceImportPreview,
    mode: WorkspaceImportMode,
    options: SelectiveMergeOptions,
    wDp: Int,
    hDp: Int,
    dpi: Int
  ): Result<SonicThemeConfig> {
    val res = container.workspacePackageManager.applyWorkspaceImport(
      preview = preview,
      currentTheme = activeTheme.value,
      customFonts = customFonts.value,
      fontEngine = container.fontEngine,
      installedPackages = marketplacePackages.value,
      themeManager = container.themeManager,
      versionHistory = container.versionHistoryManager,
      mode = mode,
      options = options,
      targetScreenWidthDp = wDp,
      targetScreenHeightDp = hDp,
      targetDensityDpi = dpi
    )
    refreshStorageUsage()
    return res
  }

  suspend fun copyWorkspaceArchiveToUri(archivePath: String, destUri: Uri): Result<Unit> =
    container.workspacePackageManager.copyArchiveToUri(archivePath, destUri)

  fun getWorkspaceShareUri(file: File): Uri =
    container.workspacePackageManager.getShareUriForArchive(file)

  fun renameWorkspaceRecord(workspaceId: String, newTitle: String) {
    viewModelScope.launch {
      container.workspacePackageManager.renameWorkspace(workspaceId, newTitle)
    }
  }

  fun duplicateWorkspaceRecord(record: WorkspaceRecordEntity) {
    viewModelScope.launch {
      container.workspacePackageManager.duplicateWorkspace(record)
      refreshStorageUsage()
    }
  }

  fun deleteWorkspaceRecord(record: WorkspaceRecordEntity) {
    viewModelScope.launch {
      container.workspacePackageManager.deleteWorkspace(record)
      refreshStorageUsage()
    }
  }

  fun duplicateTheme(theme: SonicThemeConfig) {
    val copy = container.themeManager.duplicateTheme(theme)
    _callFeedbackMessage.value = "Duplicated as \"${copy.name}\""
  }

  fun renameSavedTheme(themeId: String, newName: String) {
    if (container.themeManager.renameSavedTheme(themeId, newName)) {
      _callFeedbackMessage.value = "Renamed theme to \"$newName\""
    }
  }

  fun deleteSavedTheme(themeId: String) = container.themeManager.deleteSavedTheme(themeId)

  fun importThemeJson(json: String): Result<SonicThemeConfig> = container.themeManager.importThemeJson(json)

  fun openThemeEditorFor(
    screen: ThemeTargetScreen,
    buttonId: String? = null,
    route: String = "visual_editor"
  ) {
    _editorTargetScreen.value = screen
    _editorTargetButtonId.value = buttonId
    navigateToRoute(route)
  }

  fun updateScreenOverride(
    screen: ThemeTargetScreen,
    transform: (ScreenThemeOverride) -> ScreenThemeOverride
  ) = container.themeManager.updateScreenOverride(screen, transform)

  fun resetScreenOverride(screen: ThemeTargetScreen) = container.themeManager.resetScreenOverride(screen)

  fun updateButtonConfig(
    screen: ThemeTargetScreen,
    buttonId: String,
    transform: (ButtonStyleConfig) -> ButtonStyleConfig
  ) = container.themeManager.updateButtonConfig(screen, buttonId, transform)

  fun updateCallLayout(
    slot: CallScreenSlot,
    transform: (CallScreenLayoutConfig) -> CallScreenLayoutConfig
  ) = container.themeManager.updateCallLayout(slot, transform)

  fun resetCallLayout(slot: CallScreenSlot) = container.themeManager.resetCallLayout(slot)

  fun importExternalThemeJson(rawJson: String, preferredName: String? = null): Result<SonicThemeConfig> {
    val converted = ExternalThemeJsonConverter.convertToSonicTheme(rawJson, preferredName)
    converted.onSuccess { theme ->
      container.themeManager.saveCustomTheme(theme, applyImmediately = true)
      _callFeedbackMessage.value = "Converted & applied '${theme.name}'."
    }
    return converted
  }

  fun applyScreenOverrideGlobally(screen: ThemeTargetScreen) {
    container.themeManager.applyScreenOverrideGlobally(screen)
    _callFeedbackMessage.value = "Applied ${screen.label} style globally."
  }

  fun importThemeBackgroundPhoto(uri: Uri, targetScreen: ThemeTargetScreen) {
    viewModelScope.launch {
      val res = ThemeAssetStorage.importPickedImage(app, uri, prefix = targetScreen.name.lowercase())
      res.onSuccess { path ->
        if (targetScreen == ThemeTargetScreen.GLOBAL) {
          val cur = activeTheme.value
          val existingImg = cur.globalBgImage ?: ImageTransformConfig()
          applyTheme(cur.copy(isBuiltIn = false, globalBgImage = existingImg.copy(imagePath = path)))
        } else {
          updateScreenOverride(targetScreen) { ov ->
            val existingImg = ov.bgImage ?: ImageTransformConfig()
            ov.copy(bgImage = existingImg.copy(imagePath = path))
          }
        }
        _photoThemeStatus.value = "Applied custom background photo to ${targetScreen.label}."
      }.onFailure { err ->
        _callFeedbackMessage.value = "Failed to import photo: ${err.message ?: "unknown error"}"
      }
    }
  }

  fun importButtonPhoto(uri: Uri, targetScreen: ThemeTargetScreen, buttonId: String) {
    viewModelScope.launch {
      val res = ThemeAssetStorage.importPickedImage(app, uri, prefix = "btn_$buttonId")
      res.onSuccess { path ->
        updateButtonConfig(targetScreen, buttonId) { btn ->
          val existingImg = btn.bgImage ?: ImageTransformConfig(overlayAlpha = 0.22f)
          btn.copy(bgImage = existingImg.copy(imagePath = path))
        }
        _callFeedbackMessage.value = "Updated button photo."
      }.onFailure { err ->
        _callFeedbackMessage.value = "Failed to import button photo: ${err.message ?: "unknown error"}"
      }
    }
  }

  fun extractOfflinePhotoTheme(uri: Uri, preferDark: Boolean) {
    if (_isPhotoThemeGenerating.value) return
    viewModelScope.launch {
      _isPhotoThemeGenerating.value = true
      _photoThemeStatus.value = "Extracting palette locally..."
      val result = LocalImagePaletteExtractor.extractThemeFromUri(app, uri, preferDark = preferDark)
      result.onSuccess { theme ->
        container.themeManager.applyTheme(theme)
        _photoThemeStatus.value = "Applied offline photo palette (${theme.name}). Save to keep in library."
      }.onFailure { err ->
        _photoThemeStatus.value = "Extraction failed: ${err.message ?: "unknown error"}"
      }
      _isPhotoThemeGenerating.value = false
    }
  }

  fun generateAiPhotoTheme(uri: Uri, preferDark: Boolean) {
    if (_isPhotoThemeGenerating.value) return
    viewModelScope.launch {
      val currentSettings = settings.value
      if (!canConsumeAiQuota(currentSettings)) {
        _photoThemeStatus.value = "Daily AI request limit reached (${currentSettings.aiDailyRequestLimit}). Using offline extraction."
        extractOfflinePhotoTheme(uri, preferDark)
        return@launch
      }
      _isPhotoThemeGenerating.value = true
      _photoThemeStatus.value = "Encoding downscaled image & requesting ${currentSettings.aiProvider.label}..."
      val b64 = LocalImagePaletteExtractor.encodeDownscaledJpegBase64(app, uri)
      if (b64.isFailure) {
        _photoThemeStatus.value = "Failed to read image: ${b64.exceptionOrNull()?.message}"
        _isPhotoThemeGenerating.value = false
        return@launch
      }
      val aiThemeRes = container.aiProviderAdapter.generateThemeFromImage(
        settings = currentSettings,
        base64Jpeg = b64.getOrThrow(),
        preferDark = preferDark
      )
      recordAiUsage(estimatedTokens = 320)
      aiThemeRes.onSuccess { theme ->
        container.themeManager.applyTheme(theme)
        _photoThemeStatus.value = "AI generated theme \"${theme.name}\". Previewing live!"
      }.onFailure { err ->
        _photoThemeStatus.value = "AI failed (${err.message}). Falling back to offline palette..."
        val offlineRes = LocalImagePaletteExtractor.extractThemeFromUri(app, uri, preferDark = preferDark)
        offlineRes.onSuccess { container.themeManager.applyTheme(it) }
      }
      _isPhotoThemeGenerating.value = false
    }
  }

  fun fetchRemoteThemes(manifestUrl: String) {
    if (_isRemoteThemesLoading.value) return
    viewModelScope.launch {
      updateSettings { it.copy(remoteThemeCatalogueUrl = manifestUrl) }
      _isRemoteThemesLoading.value = true
      val res = container.remoteThemeRepository.fetchCatalogue(manifestUrl)
      _remoteThemes.value = res.items
      _remoteThemeStatus.value = res.message
      _isRemoteThemesLoading.value = false
    }
  }

  fun applyRemoteTheme(item: RemoteThemeCatalogueItem) {
    container.themeManager.saveCustomTheme(item.config, applyImmediately = true)
    _remoteThemeStatus.value = "Installed & applied \"${item.name}\" (v${item.version})."
  }

  fun deleteRemoteTheme(themeId: String) {
    container.themeManager.deleteSavedTheme(themeId)
    _remoteThemeStatus.value = "Removed theme from local library."
  }

  // --- Animation Store & Storage Management ---

  fun fetchRemoteAnimations(manifestUrl: String) {
    viewModelScope.launch {
      updateSettings { it.copy(remoteAnimationCatalogueUrl = manifestUrl) }
      container.animationStoreManager.fetchRemoteCatalogue(manifestUrl)
      refreshStorageUsage()
    }
  }

  fun downloadAnimationPack(pack: AnimationPackItem) {
    viewModelScope.launch {
      container.animationStoreManager.downloadPack(pack)
      refreshStorageUsage()
    }
  }

  fun applyAnimationPack(pack: AnimationPackItem, targets: Set<AnimationTarget>) {
    container.animationStoreManager.applyPackToTargets(pack, targets)
  }

  fun assignAnimationStyle(target: AnimationTarget, style: AnimationEffectStyle) {
    container.animationStoreManager.assignStyle(target, style)
  }

  fun deleteDownloadedAnimationPack(packId: String) {
    container.animationStoreManager.deleteDownloadedPack(packId)
    refreshStorageUsage()
  }

  fun clearAnimationCache() {
    container.animationStoreManager.clearAllDownloadedPacks()
    refreshStorageUsage()
  }

  fun refreshStorageUsage() {
    viewModelScope.launch(Dispatchers.IO) {
      _storageUsage.value = ThemeAssetStorage.computeStorageUsage(app)
    }
  }

  fun clearRemoteThemeCache() {
    ThemeAssetStorage.clearRemoteThemeCache(app)
    _remoteThemes.value = emptyList()
    _remoteThemeStatus.value = "Cleared cached online themes."
    refreshStorageUsage()
  }

  fun clearAllThemeAssets() {
    ThemeAssetStorage.clearAllThemeAssets(app)
    refreshStorageUsage()
    _callFeedbackMessage.value = "Cleared imported theme & button images."
  }

  fun clearAllContactPhotos() {
    viewModelScope.launch {
      ThemeAssetStorage.clearAllContactPhotos(app)
      contactPreferences.value.filter { it.customPhotoPath.isNotBlank() }.forEach { pref ->
        container.database.contactPreferenceDao().upsert(pref.copy(customPhotoPath = ""))
      }
      refreshStorageUsage()
      _callFeedbackMessage.value = "Cleared all custom contact photos."
    }
  }

  fun applyGameModeLowCachePolicy() {
    app.clearImageMemoryCache()
    _callFeedbackMessage.value = "Trimmed image memory cache."
  }

  // --- Hybrid AI Assistant, Security & Connection Test ---

  fun hasAiKeyConfigured(provider: AiProviderOption = settings.value.aiProvider): Boolean {
    return container.secureCredentialStore.hasApiKey(provider)
  }

  fun getMaskedKeyPreview(provider: AiProviderOption = settings.value.aiProvider): String {
    return container.secureCredentialStore.maskKeyPreview(provider)
  }

  fun saveAiApiKey(provider: AiProviderOption, key: String) {
    val ok = container.secureCredentialStore.saveApiKey(provider, key)
    _credentialRefreshTick.value++
    _connectionTestResult.value = null
    _callFeedbackMessage.value = if (ok) {
      "Encrypted & saved ${provider.label} key in Android Keystore."
    } else {
      "Keystore encryption failed on this device."
    }
  }

  fun clearAiApiKey(provider: AiProviderOption) {
    container.secureCredentialStore.clearApiKey(provider)
    _credentialRefreshTick.value++
    _connectionTestResult.value = null
    _callFeedbackMessage.value = "Cleared stored key for ${provider.label}."
  }

  fun clearAiCooldown(provider: AiProviderOption) {
    container.aiProviderAdapter.cooldownTracker.clearCooldown(provider)
    refreshAiCooldownSnapshot()
  }

  private fun refreshAiCooldownSnapshot() {
    val map = container.aiProviderAdapter.cooldownTracker.getActiveCooldowns()
    if (_aiCooldownSeconds.value != map) {
      _aiCooldownSeconds.value = map
    }
  }

  fun testAiConnection() {
    if (_isTestingConnection.value) return
    viewModelScope.launch {
      _isTestingConnection.value = true
      _connectionTestResult.value = container.aiProviderAdapter.testConnection(settings.value)
      refreshAiCooldownSnapshot()
      _isTestingConnection.value = false
    }
  }

  fun submitAssistantPrompt(rawPrompt: String) {
    val clean = rawPrompt.trim()
    if (clean.isEmpty()) return
    appendAssistantMsg(isUser = true, text = clean)
    _ambiguousContactCandidates.value = emptyList()
    _pendingCallConfirmation.value = null

    val intent = OfflineCommandParser.parse(clean, contacts.value)
    when (intent) {
      is ParsedAssistantIntent.PlaceCallCandidate -> {
        when {
          intent.ambiguousMatches.size > 1 -> {
            _ambiguousContactCandidates.value = intent.ambiguousMatches
            appendAssistantMsg(
              isUser = false,
              text = "Found ${intent.ambiguousMatches.size} contacts matching \"${intent.query}\". Select who you want to call:",
              modeBadge = "Offline NLU • Disambiguate"
            )
          }
          !intent.resolvedNumber.isNullOrBlank() -> {
            _pendingCallConfirmation.value = PendingAssistantCallConfirmation(
              number = intent.resolvedNumber,
              displayName = intent.matchedContact?.displayName
            )
            val label = intent.matchedContact?.displayName?.let { "$it (${intent.resolvedNumber})" }
              ?: intent.resolvedNumber
            appendAssistantMsg(
              isUser = false,
              text = "Ready to call $label. Confirm below to dial.",
              modeBadge = "Offline NLU • Confirmation Required"
            )
          }
          else -> {
            appendAssistantMsg(
              isUser = false,
              text = "No saved contact or valid number matched \"${intent.query}\".",
              modeBadge = "Offline NLU"
            )
          }
        }
      }
      is ParsedAssistantIntent.CallLastNumber -> {
        val lastCall = callLog.value.firstOrNull { it.number.isNotBlank() }
        if (lastCall == null) {
          appendAssistantMsg(
            isUser = false,
            text = "No recent call number available to redial.",
            modeBadge = "Offline NLU • Redial"
          )
        } else {
          _pendingCallConfirmation.value = PendingAssistantCallConfirmation(
            number = lastCall.number,
            displayName = lastCall.cachedName
          )
          val label = lastCall.cachedName?.takeIf { it.isNotBlank() }?.let { "$it (${lastCall.number})" } ?: lastCall.number
          appendAssistantMsg(
            isUser = false,
            text = "Ready to call back $label. Confirm below to dial.",
            modeBadge = "Offline NLU • Confirmation Required"
          )
        }
      }
      is ParsedAssistantIntent.ShowYesterdayCalls -> {
        val cal = Calendar.getInstance().apply {
          set(Calendar.HOUR_OF_DAY, 0)
          set(Calendar.MINUTE, 0)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayStart = cal.timeInMillis
        val yesterdayCalls = callLog.value.filter {
          it.dateMillis in yesterdayStart until todayStart
        }.take(6)
        val reply = if (yesterdayCalls.isEmpty()) {
          "No calls found from yesterday."
        } else {
          "Yesterday's calls (${yesterdayCalls.size}):\n" + yesterdayCalls.joinToString("\n") { c ->
            "• ${c.cachedName?.takeIf { it.isNotBlank() } ?: c.number} (${PhoneNumberUtils.formatDuration(c.durationSeconds)})"
          }
        }
        appendAssistantMsg(isUser = false, text = reply, modeBadge = "Offline NLU • Yesterday")
      }
      is ParsedAssistantIntent.ShowMissedCalls -> {
        val missed = callLog.value.filter { it.callType == CallLog.Calls.MISSED_TYPE }.take(5)
        val reply = if (missed.isEmpty()) {
          "You have no missed calls in your recent call history."
        } else {
          "Recent missed calls (${missed.size}):\n" + missed.joinToString("\n") { c ->
            "• ${c.cachedName?.takeIf { it.isNotBlank() } ?: c.number}"
          }
        }
        appendAssistantMsg(isUser = false, text = reply, modeBadge = "Offline NLU • Call Log")
      }
      is ParsedAssistantIntent.ShowCallHistory -> {
        val target = intent.contactQuery.orEmpty()
        val matching = if (target.isBlank()) {
          callLog.value.take(5)
        } else {
          callLog.value.filter {
            (it.cachedName?.contains(target, ignoreCase = true) == true) || it.number.contains(target)
          }.take(5)
        }
        val reply = if (matching.isEmpty()) {
          "No matching call history entries found."
        } else {
          "Recent calls:\n" + matching.joinToString("\n") { c ->
            "• ${c.cachedName ?: c.number} (${PhoneNumberUtils.formatDuration(c.durationSeconds)})"
          }
        }
        appendAssistantMsg(isUser = false, text = reply, modeBadge = "Offline NLU • History")
      }
      is ParsedAssistantIntent.SearchContact -> {
        val matches = OfflineCommandParser.findMatchingContacts(intent.query, contacts.value).take(5)
        val reply = if (matches.isEmpty()) {
          "No contacts matched \"${intent.query}\"."
        } else {
          "Contacts matching \"${intent.query}\":\n" + matches.joinToString("\n") {
            "• ${it.displayName}: ${it.primaryNumber}"
          }
        }
        appendAssistantMsg(isUser = false, text = reply, modeBadge = "Offline NLU • Contacts")
      }
      is ParsedAssistantIntent.ControlActiveCall -> {
        val hasCalls = callSession.value.hasCalls
        if (!hasCalls) {
          appendAssistantMsg(
            isUser = false,
            text = "No active call right now to run \"${intent.control.label}\".",
            modeBadge = "Offline NLU • Call Control"
          )
        } else {
          when (intent.control) {
            CallVoiceControl.MUTE -> if (!callSession.value.audioState.isMuted) toggleCallMute()
            CallVoiceControl.UNMUTE -> if (callSession.value.audioState.isMuted) toggleCallMute()
            CallVoiceControl.SPEAKER_ON -> container.callManager.toggleSpeaker()
            CallVoiceControl.SPEAKER_OFF -> container.callManager.toggleSpeaker()
            CallVoiceControl.END_CALL -> endActiveCall()
            CallVoiceControl.TOGGLE_RECORD -> container.callManager.toggleRecording(settings.value.recordingQuality)
          }
          appendAssistantMsg(
            isUser = false,
            text = "Executed: ${intent.control.label}.",
            modeBadge = "Offline NLU • Live Call"
          )
        }
      }
      is ParsedAssistantIntent.CreateReminder -> {
        val matches = OfflineCommandParser.findMatchingContacts(intent.targetQuery, contacts.value)
        val contact = matches.firstOrNull()
        val num = contact?.primaryNumber ?: intent.targetQuery
        scheduleReminder(num, contact?.displayName, intent.note, intent.delayMinutes)
        appendAssistantMsg(
          isUser = false,
          text = "Scheduled reminder for ${contact?.displayName ?: num} in ${intent.delayMinutes} minute(s).",
          modeBadge = "Offline NLU • Reminder"
        )
      }
      is ParsedAssistantIntent.NavigateScreen -> {
        navigateToRoute(intent.route)
        appendAssistantMsg(
          isUser = false,
          text = "Opening ${intent.label}...",
          modeBadge = "Offline NLU • Navigation"
        )
      }
      is ParsedAssistantIntent.SummarizeNotes -> {
        navigateToRoute("analytics")
        appendAssistantMsg(
          isUser = false,
          text = "Opening Call Notes & Summaries.",
          modeBadge = "Offline NLU"
        )
      }
      is ParsedAssistantIntent.ConversationalFallback -> {
        handleOnlineOrFallbackAssistant(clean)
      }
    }
  }

  fun confirmPendingAssistantCall(pending: PendingAssistantCallConfirmation) {
    _pendingCallConfirmation.value = null
    placeCall(pending.number)
    appendAssistantMsg(
      isUser = false,
      text = "Dialing ${pending.displayName ?: pending.number}...",
      modeBadge = "Call Confirmed"
    )
  }

  fun cancelPendingAssistantCall() {
    _pendingCallConfirmation.value = null
    appendAssistantMsg(isUser = false, text = "Call cancelled.", modeBadge = "Cancelled")
  }

  fun selectAmbiguousContact(contact: ContactItem) {
    _ambiguousContactCandidates.value = emptyList()
    _pendingCallConfirmation.value = PendingAssistantCallConfirmation(
      number = contact.primaryNumber,
      displayName = contact.displayName
    )
  }

  private fun handleOnlineOrFallbackAssistant(cleanPrompt: String) {
    val currentSettings = settings.value
    if (!currentSettings.aiEnabled || !hasAiKeyConfigured(currentSettings.aiProvider)) {
      appendAssistantMsg(
        isUser = false,
        text = "Offline mode active. Try commands like \"call [name]\", \"missed calls kaattu\", \"remind me in 10 min\", or configure an AI provider key in AI Settings for open chat.",
        modeBadge = "Offline Assistant"
      )
      return
    }
    if (!canConsumeAiQuota(currentSettings)) {
      appendAssistantMsg(
        isUser = false,
        text = "Daily AI request limit (${currentSettings.aiDailyRequestLimit}) reached. Offline commands continue to work!",
        modeBadge = "Quota Limit"
      )
      return
    }
    viewModelScope.launch {
      _isAssistantBusy.value = true
      val stats = callAnalytics.value
      val contextInfo = "Total recent calls: ${stats.totalCalls}, Missed: ${stats.missedCount}, Contacts: ${contacts.value.size}"
      val res = container.aiProviderAdapter.askAssistant(currentSettings, cleanPrompt, contextInfo)
      if (res.success) {
        recordAiUsage(res.estimatedTokens)
        appendAssistantMsg(isUser = false, text = res.text, modeBadge = currentSettings.aiProvider.label)
      } else {
        appendAssistantMsg(
          isUser = false,
          text = "${res.errorMessage ?: "AI unreachable"}. Offline commands remain ready.",
          modeBadge = "Offline Fallback"
        )
      }
      _isAssistantBusy.value = false
    }
  }

  fun clearAssistantHistory() {
    _assistantMessages.value = listOf(
      AssistantChatMessage(
        id = System.currentTimeMillis(),
        isUser = false,
        text = "Command history cleared. Ready for English, தமிழ், or Tanglish voice/text commands.",
        modeBadge = "Hybrid AI Ready"
      )
    )
  }

  private fun appendAssistantMsg(isUser: Boolean, text: String, modeBadge: String = "") {
    val nextId = (System.currentTimeMillis() shl 4) + (_assistantMessages.value.size % 16)
    val entry = AssistantChatMessage(nextId, isUser, text, modeBadge)
    _assistantMessages.value = if (settings.value.voiceHistoryEnabled) {
      (_assistantMessages.value + entry).takeLast(40)
    } else {
      (_assistantMessages.value.takeLast(1) + entry).takeLast(2)
    }
  }

  // --- Call Notes, Summaries & Automation Rules ---

  fun saveAndSummarizeCallNotes(
    phoneNumber: String,
    contactName: String?,
    userNotes: String,
    userTranscript: String,
    hasUserConsent: Boolean,
    useOnlineAi: Boolean
  ) {
    if (_isSummarizingCall.value || !hasUserConsent) return
    viewModelScope.launch {
      _isSummarizingCall.value = true
      val label = contactName?.takeIf { it.isNotBlank() } ?: phoneNumber.ifBlank { "Caller" }
      val currentSettings = settings.value
      val summaryText = if (useOnlineAi && currentSettings.aiEnabled && hasAiKeyConfigured(currentSettings.aiProvider) && canConsumeAiQuota(currentSettings)) {
        val aiRes = container.aiProviderAdapter.summarizeCallNotes(currentSettings, label, userNotes, userTranscript)
        if (aiRes.success) {
          recordAiUsage(aiRes.estimatedTokens)
          aiRes.text
        } else {
          CallSummaryHelper.generateOfflineSummary(label, userNotes, userTranscript)
        }
      } else {
        CallSummaryHelper.generateOfflineSummary(label, userNotes, userTranscript)
      }
      container.database.callNoteSummaryDao().upsert(
        CallNoteSummaryEntity(
          phoneNumber = phoneNumber.trim(),
          contactName = contactName?.trim()?.ifBlank { null },
          userNotes = userNotes.trim(),
          userTranscript = userTranscript.trim(),
          hasUserConsent = hasUserConsent,
          aiSummaryText = summaryText
        )
      )
      _isSummarizingCall.value = false
    }
  }

  fun deleteCallSummary(id: Long) {
    viewModelScope.launch { container.database.callNoteSummaryDao().deleteById(id) }
  }

  fun addAutomationRule(
    name: String,
    trigger: AutomationTriggerType,
    triggerParam: String,
    action: AutomationActionType,
    actionParam: String
  ) {
    viewModelScope.launch {
      container.database.automationRuleDao().upsert(
        AutomationRuleEntity(
          name = name,
          triggerType = trigger.name,
          triggerParam = triggerParam,
          actionType = action.name,
          actionParam = actionParam
        )
      )
    }
  }

  fun toggleAutomationRule(id: Long, enabled: Boolean) {
    viewModelScope.launch { container.database.automationRuleDao().setEnabled(id, enabled) }
  }

  fun deleteAutomationRule(id: Long) {
    viewModelScope.launch { container.database.automationRuleDao().deleteById(id) }
  }

  fun evaluateBatteryAutomationNow() {
    viewModelScope.launch {
      val triggered = container.automationEngine.checkBatteryTriggers()
      _callFeedbackMessage.value = if (triggered.isEmpty()) {
        "Battery check complete: no battery thresholds crossed."
      } else {
        "Triggered automation: ${triggered.joinToString(", ")}"
      }
    }
  }

  private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

  private fun canConsumeAiQuota(s: SonicSettings): Boolean {
    val today = todayKey()
    val countToday = if (s.aiDailyRequestsDate == today) s.aiDailyRequestsCount else 0
    return countToday < s.aiDailyRequestLimit
  }

  private fun recordAiUsage(estimatedTokens: Int) {
    val today = todayKey()
    updateSettings { s ->
      val currentCount = if (s.aiDailyRequestsDate == today) s.aiDailyRequestsCount else 0
      s.copy(
        aiDailyRequestsDate = today,
        aiDailyRequestsCount = currentCount + 1,
        aiTotalTokensEstimate = s.aiTotalTokensEstimate + estimatedTokens.coerceAtLeast(0)
      )
    }
  }

  override fun onCleared() {
    stopProgressTicker()
    playerController.release()
    super.onCleared()
  }
}
