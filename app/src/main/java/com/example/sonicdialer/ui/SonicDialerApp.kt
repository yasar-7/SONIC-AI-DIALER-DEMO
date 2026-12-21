package com.example.sonicdialer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.sonicdialer.data.model.NavLayoutOption
import com.example.sonicdialer.sonicdialer.ui.call.InCallActivity
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.DynamicCallPill
import com.example.sonicdialer.ui.components.LiquidGlassNavBar
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.LiquidNavItem
import com.example.sonicdialer.ui.components.PinchGestureMath
import com.example.sonicdialer.ui.components.PopupDustbinTarget
import com.example.sonicdialer.ui.components.SonicBrandBadge
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.runtime.rememberCoroutineScope
import com.example.sonicdialer.ui.screens.AiSettingsScreen
import com.example.sonicdialer.ui.screens.AnalyticsAutomationScreen
import com.example.sonicdialer.ui.screens.ContactsScreen
import com.example.sonicdialer.ui.screens.DialerScreen
import com.example.sonicdialer.ui.screens.IncomingCallThemeEditorScreen
import com.example.sonicdialer.ui.screens.PhysicalButtonsScreen
import com.example.sonicdialer.ui.screens.RecentsScreen
import com.example.sonicdialer.ui.screens.ShieldAndRecordingsScreen
import com.example.sonicdialer.ui.screens.SonicAssistantScreen
import com.example.sonicdialer.ui.screens.ThemeStudioScreen
import com.example.sonicdialer.ui.screens.VisualPositionEditorScreen
import com.example.sonicdialer.ui.screens.settings.CallSettingsScreen
import com.example.sonicdialer.ui.screens.settings.ContactSettingsScreen
import com.example.sonicdialer.ui.screens.settings.DialPadSettingsScreen
import com.example.sonicdialer.ui.screens.settings.DynamicIslandSettingsScreen
import com.example.sonicdialer.ui.screens.settings.GameModeSettingsScreen
import com.example.sonicdialer.ui.screens.settings.GeneralSettingsScreen
import com.example.sonicdialer.ui.screens.settings.NotificationSettingsScreen
import com.example.sonicdialer.ui.screens.settings.PerformanceSettingsScreen
import com.example.sonicdialer.ui.screens.settings.PrivacyPermissionsSettingsScreen
import com.example.sonicdialer.ui.screens.settings.SettingsHubScreen
import com.example.sonicdialer.ui.screens.settings.SonicShieldSettingsScreen
import com.example.sonicdialer.ui.screens.settings.StorageDownloadsSettingsScreen
import com.example.sonicdialer.ui.screens.settings.VoiceAssistantSettingsScreen
import com.example.sonicdialer.ui.screens.settings.WorkspaceScreen
import com.example.sonicdialer.ui.screens.stores.AnimationStoreScreen
import com.example.sonicdialer.ui.screens.stores.OnlineThemeStoreScreen
import com.example.sonicdialer.ui.screens.stores.ThemeVersionHistoryScreen
import com.example.sonicdialer.ui.screens.studios.AnimationStudioTimelineScreen
import com.example.sonicdialer.ui.screens.studios.AppAppearanceStudioScreen
import com.example.sonicdialer.ui.screens.studios.ButtonStudioScreen
import com.example.sonicdialer.ui.screens.studios.CallLayoutStudioScreen
import com.example.sonicdialer.ui.screens.studios.CallStudioMode
import com.example.sonicdialer.ui.screens.studios.ContactPhotoStudioScreen
import com.example.sonicdialer.ui.screens.studios.DialPadWallpaperStudioScreen
import com.example.sonicdialer.ui.screens.studios.FontLibraryScreen
import com.example.sonicdialer.ui.screens.studios.HomeScreenStudioScreen
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.ui.screens.stores.AssetDiscoveryLibraryScreen
import com.example.sonicdialer.ui.screens.studios.IncomingCallDisplayStudioScreen
import com.example.sonicdialer.ui.screens.studios.LogoBrandingStudioScreen
import com.example.sonicdialer.ui.screens.studios.TypographyFontStudioScreen
import com.example.sonicdialer.ui.viewmodel.DialerViewModel
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.SonicDialerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object SonicRoutes {
  const val DIALER = "dialer"
  const val RECENTS = "recents"
  const val CONTACTS = "contacts"
  const val SHIELD = "shield"
  const val SETTINGS = "settings"
  const val PHYSICAL_BUTTONS = "physical_buttons"
  const val THEME_STUDIO = "theme_studio"
  const val VISUAL_EDITOR = "visual_editor"
  const val INCOMING_THEME_EDITOR = "incoming_theme_editor"
  const val ASSISTANT = "assistant"
  const val AI_SETTINGS = "ai_settings"
  const val ANALYTICS = "analytics"
  const val SETTINGS_GENERAL = "settings_general"
  const val SETTINGS_DIALPAD = "settings_dialpad"
  const val SETTINGS_CONTACTS = "settings_contacts"
  const val SETTINGS_CALL = "settings_call"
  const val STUDIO_INCOMING_CALL = "studio_incoming_call"
  const val STUDIO_OUTGOING_CALL = "studio_outgoing_call"
  const val STUDIO_ACTIVE_CALL = "studio_active_call"
  const val STUDIO_ACCEPT_BTN = "studio_accept_btn"
  const val STUDIO_DECLINE_BTN = "studio_decline_btn"
  const val STUDIO_CONTACT_PHOTO = "studio_contact_photo"
  const val SETTINGS_DYNAMIC_ISLAND = "settings_dynamic_island"
  const val SETTINGS_NOTIFICATIONS = "settings_notifications"
  const val ONLINE_THEME_STORE = "online_theme_store"
  const val ANIMATION_STORE = "animation_store"
  const val SETTINGS_SHIELD = "settings_shield"
  const val SETTINGS_VOICE = "settings_voice"
  const val SETTINGS_GAME_MODE = "settings_game_mode"
  const val SETTINGS_PRIVACY = "settings_privacy"
  const val SETTINGS_STORAGE = "settings_storage"
  const val SETTINGS_PERFORMANCE = "settings_performance"
  const val TYPOGRAPHY_STUDIO = "typography_studio"
  const val FONT_LIBRARY = "font_library"
  const val DIALPAD_WALLPAPER_STUDIO = "dialpad_wallpaper_studio"
  const val INCOMING_DISPLAY_STUDIO = "incoming_display_studio"
  const val ASSET_DISCOVERY_LIBRARY = "asset_discovery_library"
  const val APP_APPEARANCE_STUDIO = "app_appearance_studio"
  const val HOME_SCREEN_STUDIO = "home_screen_studio"
  const val LOGO_BRANDING_STUDIO = "logo_branding_studio"
  const val ANIMATION_TIMELINE_STUDIO = "animation_timeline_studio"
  const val VERSION_HISTORY = "version_history"
  const val WORKSPACE = "workspace"
}

private val LIQUID_TABS = listOf(
  LiquidNavItem(SonicRoutes.DIALER, "Keypad", Icons.Filled.Dialpad, Icons.Outlined.Dialpad),
  LiquidNavItem(SonicRoutes.RECENTS, "Recents", Icons.Filled.History, Icons.Outlined.History),
  LiquidNavItem(SonicRoutes.CONTACTS, "Contacts", Icons.Filled.People, Icons.Outlined.People),
  LiquidNavItem(SonicRoutes.SHIELD, "Shield", Icons.Filled.Shield, Icons.Outlined.Shield),
  LiquidNavItem(SonicRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

private val MAIN_TAB_ROUTES = setOf(
  SonicRoutes.DIALER,
  SonicRoutes.RECENTS,
  SonicRoutes.CONTACTS,
  SonicRoutes.SHIELD,
  SonicRoutes.SETTINGS
)

private fun routeToThemeTarget(route: String): ThemeTargetScreen = when (route) {
  SonicRoutes.DIALER -> ThemeTargetScreen.DIAL_PAD
  SonicRoutes.RECENTS -> ThemeTargetScreen.CALL_HISTORY
  SonicRoutes.CONTACTS -> ThemeTargetScreen.CONTACTS
  SonicRoutes.SHIELD -> ThemeTargetScreen.SONIC_SHIELD
  SonicRoutes.SETTINGS -> ThemeTargetScreen.SETTINGS
  SonicRoutes.THEME_STUDIO -> ThemeTargetScreen.THEME_STUDIO
  SonicRoutes.ASSISTANT -> ThemeTargetScreen.AI_ASSISTANT
  else -> ThemeTargetScreen.GLOBAL
}

@Composable
fun SonicDialerApp(
  viewModel: DialerViewModel,
  skipSplash: Boolean = false
) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
  val customFonts by viewModel.customFonts.collectAsStateWithLifecycle()
  val previousTheme by viewModel.previousTheme.collectAsStateWithLifecycle()
  val savedThemes by viewModel.savedThemes.collectAsStateWithLifecycle()
  val canUndoTheme by viewModel.canUndoTheme.collectAsStateWithLifecycle()
  val canRedoTheme by viewModel.canRedoTheme.collectAsStateWithLifecycle()
  val editorTargetScreen by viewModel.editorTargetScreen.collectAsStateWithLifecycle()
  val editorTargetButtonId by viewModel.editorTargetButtonId.collectAsStateWithLifecycle()
  val remoteThemes by viewModel.remoteThemes.collectAsStateWithLifecycle()
  val remoteThemeStatus by viewModel.remoteThemeStatus.collectAsStateWithLifecycle()
  val isRemoteThemesLoading by viewModel.isRemoteThemesLoading.collectAsStateWithLifecycle()
  val isPhotoThemeGenerating by viewModel.isPhotoThemeGenerating.collectAsStateWithLifecycle()
  val photoThemeStatus by viewModel.photoThemeStatus.collectAsStateWithLifecycle()

  val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
  val pendingCallConfirmation by viewModel.pendingCallConfirmation.collectAsStateWithLifecycle()
  val ambiguousContactCandidates by viewModel.ambiguousContactCandidates.collectAsStateWithLifecycle()
  val isAssistantBusy by viewModel.isAssistantBusy.collectAsStateWithLifecycle()
  val connectionTestResult by viewModel.connectionTestResult.collectAsStateWithLifecycle()
  val isTestingConnection by viewModel.isTestingConnection.collectAsStateWithLifecycle()
  val isSummarizingCall by viewModel.isSummarizingCall.collectAsStateWithLifecycle()
  val credentialRefreshTick by viewModel.credentialRefreshTick.collectAsStateWithLifecycle()
  val callSummaries by viewModel.callSummaries.collectAsStateWithLifecycle()
  val automationRules by viewModel.automationRules.collectAsStateWithLifecycle()
  val callAnalytics by viewModel.callAnalytics.collectAsStateWithLifecycle()

  val callSession by viewModel.callSession.collectAsStateWithLifecycle()
  val dialedDigits by viewModel.dialedDigits.collectAsStateWithLifecycle()
  val contacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
  val allContacts by viewModel.contacts.collectAsStateWithLifecycle()
  val contactsSearch by viewModel.contactsSearch.collectAsStateWithLifecycle()
  val t9Matches by viewModel.t9Matches.collectAsStateWithLifecycle()
  val allCallLogs by viewModel.callLog.collectAsStateWithLifecycle()
  val callLogs by viewModel.filteredCallLog.collectAsStateWithLifecycle()
  val callLogFilter by viewModel.callLogFilter.collectAsStateWithLifecycle()
  val callLogSearch by viewModel.callLogSearch.collectAsStateWithLifecycle()
  val sims by viewModel.sims.collectAsStateWithLifecycle()
  val selectedSim by viewModel.selectedSimSlot.collectAsStateWithLifecycle()
  val isDefaultDialer by viewModel.isDefaultDialer.collectAsStateWithLifecycle()
  val isCallScreeningHeld by viewModel.isCallScreeningHeld.collectAsStateWithLifecycle()
  val blockRules by viewModel.blockRules.collectAsStateWithLifecycle()
  val spamReports by viewModel.spamReports.collectAsStateWithLifecycle()
  val recordings by viewModel.recordings.collectAsStateWithLifecycle()
  val reminders by viewModel.reminders.collectAsStateWithLifecycle()
  val contactPrefs by viewModel.contactPreferences.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val lookupResult by viewModel.lookupResult.collectAsStateWithLifecycle()
  val isLookingUp by viewModel.isLookingUp.collectAsStateWithLifecycle()
  val callFeedbackMessage by viewModel.callFeedbackMessage.collectAsStateWithLifecycle()
  val requestedRoute by viewModel.requestedRoute.collectAsStateWithLifecycle()
  val pendingDetailNumber by viewModel.pendingDetailNumber.collectAsStateWithLifecycle()
  val lastButtonTestResult by viewModel.lastButtonTestResult.collectAsStateWithLifecycle()
  val recordingCapability by viewModel.recordingCapability.collectAsStateWithLifecycle()
  val isCheckingRecordingCapability by viewModel.isCheckingRecordingCapability.collectAsStateWithLifecycle()
  val aiCooldownSeconds by viewModel.aiCooldownSeconds.collectAsStateWithLifecycle()
  val storageUsage by viewModel.storageUsage.collectAsStateWithLifecycle()
  val availableAnimationPacks by viewModel.availableAnimationPacks.collectAsStateWithLifecycle()
  val animationTargetAssignments by viewModel.animationTargetAssignments.collectAsStateWithLifecycle()
  val animationStoreStatus by viewModel.animationStoreStatus.collectAsStateWithLifecycle()
  val isAnimationStoreLoading by viewModel.isAnimationStoreLoading.collectAsStateWithLifecycle()
  val versionHistory by viewModel.versionHistory.collectAsStateWithLifecycle()
  val marketplacePackages by viewModel.marketplacePackages.collectAsStateWithLifecycle()
  val marketplaceProgress by viewModel.marketplaceProgress.collectAsStateWithLifecycle()
  val workspaceRecords by viewModel.workspaceRecords.collectAsStateWithLifecycle()
  val pendingWorkspaceImportUri by viewModel.pendingWorkspaceImportUri.collectAsStateWithLifecycle()

  var dismissDefaultBanner by remember { mutableStateOf(false) }
  var showSplash by remember { mutableStateOf(!skipSplash && requestedRoute == null) }
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  var exitBackArmed by remember { mutableStateOf(false) }

  var isDraggingInAppPill by remember { mutableStateOf(false) }
  var inAppPillDragY by remember { mutableStateOf(0f) }

  LaunchedEffect(showSplash) {
    if (showSplash) {
      delay(50L)
      showSplash = false
    }
  }

  val permissionsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) {
    viewModel.refreshSystemData()
  }

  val roleLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) {
    viewModel.refreshSystemData()
  }

  val requestCorePermissions = {
    val perms = buildList {
      add(Manifest.permission.CALL_PHONE)
      add(Manifest.permission.READ_PHONE_STATE)
      add(Manifest.permission.READ_CALL_LOG)
      add(Manifest.permission.WRITE_CALL_LOG)
      add(Manifest.permission.READ_CONTACTS)
      add(Manifest.permission.WRITE_CONTACTS)
      add(Manifest.permission.ANSWER_PHONE_CALLS)
      add(Manifest.permission.READ_PHONE_NUMBERS)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_CONNECT)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }.toTypedArray()
    permissionsLauncher.launch(perms)
  }

  val hasContactsPerm = ContextCompat.checkSelfPermission(
    context, Manifest.permission.READ_CONTACTS
  ) == PackageManager.PERMISSION_GRANTED
  val hasCallLogPerm = ContextCompat.checkSelfPermission(
    context, Manifest.permission.READ_CALL_LOG
  ) == PackageManager.PERMISSION_GRANTED

  SonicDialerTheme(
    settings = settings,
    themeConfig = activeTheme,
    customFonts = customFonts,
    fontEngine = viewModel.fontEngine
  ) {
    val sonic = LocalSonicColors.current
    val appAppearance = activeTheme.appAppearance
    val branding = appAppearance.logoBranding
    val homeLayout = appAppearance.homeLayout

    if (showSplash) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(sonic.palette.backgroundArgb))
          .testTag("sonic_splash"),
        contentAlignment = Alignment.Center
      ) {
        if (branding.showOnSplash) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            SonicBrandBadge(branding = branding, size = 60.dp)
            Text(
              text = sonic.transformedText(TextElementId.APP_TITLE, branding.brandTitle),
              style = sonic.textStyleFor(TextElementId.APP_TITLE, MaterialTheme.typography.headlineSmall),
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground
            )
            if (branding.brandTagline.isNotBlank()) {
              Text(
                text = branding.brandTagline,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(sonic.callGreen),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(24.dp))
            }
            Text(
              text = "SONIC AI",
              style = sonic.textStyleFor(TextElementId.APP_TITLE, MaterialTheme.typography.headlineSmall),
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground
            )
          }
        }
      }
      return@SonicDialerTheme
    }

    val initialTabRoute = remember {
      homeLayout.defaultOpeningTab.route.let { r ->
        if (r == "protect") SonicRoutes.SHIELD else r
      }
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: initialTabRoute
    val isMainTab = currentRoute in MAIN_TAB_ROUTES
    val resolvedCurrentTheme = remember(activeTheme, currentRoute) {
      activeTheme.resolveForScreen(routeToThemeTarget(currentRoute))
    }
    val hasAiKey = remember(settings.aiProvider, credentialRefreshTick) {
      viewModel.hasAiKeyConfigured(settings.aiProvider)
    }
    val maskedAiKey = remember(settings.aiProvider, credentialRefreshTick) {
      viewModel.getMaskedKeyPreview(settings.aiProvider)
    }

    BackHandler(enabled = isMainTab && settings.confirmBeforeExitDialer && !exitBackArmed) {
      exitBackArmed = true
      coroutineScope.launch {
        snackbarHostState.showSnackbar("Press Back again to exit SONIC AI Dialer")
        delay(2200L)
        exitBackArmed = false
      }
    }

    LaunchedEffect(requestedRoute, backStackEntry) {
      val target = requestedRoute ?: return@LaunchedEffect
      if (backStackEntry == null) return@LaunchedEffect
      navController.navigate(target) {
        if (target in MAIN_TAB_ROUTES) {
          popUpTo(navController.graph.startDestinationId) { saveState = true }
          restoreState = true
        }
        launchSingleTop = true
      }
      viewModel.consumeRequestedRoute()
    }

    LaunchedEffect(callFeedbackMessage) {
      val msg = callFeedbackMessage ?: return@LaunchedEffect
      snackbarHostState.showSnackbar(msg)
      viewModel.clearCallFeedback()
    }

    val rootBackgroundModifier = if (activeTheme.gradientEnabled) {
      Modifier.background(
        Brush.verticalGradient(
          listOf(Color(activeTheme.gradientStartArgb), Color(activeTheme.gradientEndArgb))
        )
      )
    } else {
      Modifier.background(Color(resolvedCurrentTheme.backgroundColorArgb))
    }

    // Optional two-finger pinch gesture on main UI to collapse/restore Dynamic Island cleanly
    val mainPinchModifier = if (settings.twoFingerPinchMinimizeEnabled && callSession.hasCalls) {
      Modifier.pointerInput(callSession.hasCalls, callSession.isIslandExpanded) {
        awaitEachGesture {
          var cumulativeZoom = 1f
          var triggered = false
          while (true) {
            val event = awaitPointerEvent()
            if (event.changes.all { !it.pressed }) break
            if (event.changes.count { it.pressed } == 2 && !triggered) {
              cumulativeZoom *= event.calculateZoom()
              if (PinchGestureMath.isPinchInTriggered(cumulativeZoom, 2, enabled = true)) {
                triggered = true
                viewModel.setIslandExpanded(false)
              }
            }
          }
        }
      }
    } else Modifier

    val effectiveBgTransform = if (isMainTab) {
      homeLayout.homeBackground ?: resolvedCurrentTheme.bgImage
    } else {
      resolvedCurrentTheme.bgImage
    }
    val useTopTabsNav = homeLayout.navStyle == "TOP_TABS" || settings.navLayout == NavLayoutOption.COMPACT_TOP_TABS

    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(rootBackgroundModifier)
        .then(mainPinchModifier)
    ) {
      ThemeBackgroundImageLayer(
        transform = effectiveBgTransform,
        lowRamMode = settings.lowRamMode
      )

      Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (isMainTab && !useTopTabsNav) {
            LiquidGlassNavBar(
              items = LIQUID_TABS,
              currentRoute = currentRoute,
              onSelectRoute = { targetRoute ->
                navController.navigate(targetRoute) {
                  popUpTo(navController.graph.startDestinationId) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              }
            )
          }
        }
      ) { innerPadding ->
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          if (isMainTab && useTopTabsNav) {
            val selectedIndex = LIQUID_TABS.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
            TabRow(
              selectedTabIndex = selectedIndex,
              containerColor = Color.Transparent
            ) {
              LIQUID_TABS.forEach { tab ->
                Tab(
                  selected = currentRoute == tab.route,
                  onClick = {
                    navController.navigate(tab.route) {
                      popUpTo(navController.graph.startDestinationId) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  text = { Text(tab.label, maxLines = 1) }
                )
              }
            }
          }

          if (isMainTab && branding.showInHeader) {
            Row(
              modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("app_branding_header"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
              ) {
                SonicBrandBadge(branding = branding, size = 32.dp)
                Column {
                  Text(
                    text = sonic.transformedText(TextElementId.APP_TITLE, branding.brandTitle),
                    style = sonic.textStyleFor(TextElementId.APP_TITLE, MaterialTheme.typography.titleMedium),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                  )
                  if (branding.brandTagline.isNotBlank()) {
                    Text(
                      text = branding.brandTagline,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1
                    )
                  }
                }
              }
              if (homeLayout.showStudioShortcut) {
                LiquidGlassSurface(
                  cornerRadius = 50.dp,
                  accentTint = sonic.callGreen,
                  onClick = { navController.navigate(SonicRoutes.THEME_STUDIO) { launchSingleTop = true } },
                  modifier = Modifier.testTag("header_studio_shortcut")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Icon(Icons.Default.Palette, contentDescription = "Open Studio", tint = Color(sonic.palette.accentArgb), modifier = Modifier.size(15.dp))
                    Text("Studio", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
          }

          if (isMainTab) {
            QuickHubStrip(
              onOpenAssistant = { navController.navigate(SonicRoutes.ASSISTANT) { launchSingleTop = true } },
              onOpenThemeStudio = { navController.navigate(SonicRoutes.THEME_STUDIO) { launchSingleTop = true } },
              onOpenThemeStore = { navController.navigate(SonicRoutes.ONLINE_THEME_STORE) { launchSingleTop = true } },
              onOpenAnimationStore = { navController.navigate(SonicRoutes.ANIMATION_STORE) { launchSingleTop = true } },
              onOpenAnalytics = { navController.navigate(SonicRoutes.ANALYTICS) { launchSingleTop = true } },
              onOpenAiSettings = { navController.navigate(SonicRoutes.AI_SETTINGS) { launchSingleTop = true } }
            )
          }

          val hideDynamicPillForGame = settings.gameModeEnabled && settings.gameModeHideDynamicPillOverlay
          // Dynamic Island OR 1-tap restore chip if visually dismissed to Dustbin
          if (callSession.hasCalls && !hideDynamicPillForGame) {
            if (callSession.isIslandDismissedVisually) {
              LiquidGlassSurface(
                cornerRadius = 50.dp,
                accentTint = sonic.callGreen,
                onClick = viewModel::restoreDynamicIsland,
                modifier = Modifier
                  .padding(horizontal = 16.dp, vertical = 4.dp)
                  .testTag("restore_island_chip")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = sonic.callGreen, modifier = Modifier.size(16.dp))
                  Text("Call Active • Tap to Restore Island", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
              }
            } else {
              DynamicCallPill(
                session = callSession,
                onOpenCallScreen = {
                  context.startActivity(
                    Intent(context, InCallActivity::class.java).apply {
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                  )
                },
                onToggleMute = viewModel::toggleCallMute,
                onToggleSpeaker = viewModel::toggleCallSpeaker,
                onEndCall = viewModel::endActiveCall,
                onAnswer = viewModel::answerIncomingCall,
                onDecline = viewModel::declineIncomingCall,
                desiredExpanded = callSession.isIslandExpanded,
                onExpandedChanged = viewModel::setIslandExpanded,
                onDragStateChanged = { dragging, dragY ->
                  isDraggingInAppPill = dragging
                  inAppPillDragY = dragY
                },
                onDismissToDustbin = viewModel::dismissDynamicIslandVisually,
                onLongPressCustomize = {
                  viewModel.openThemeEditorFor(ThemeTargetScreen.DYNAMIC_ISLAND, "dustbin", SonicRoutes.VISUAL_EDITOR)
                }
              )
            }
          }

          // Default Phone Role Banner
          if (isMainTab && !isDefaultDialer && !dismissDefaultBanner) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
                .testTag("default_dialer_banner")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Set Sonic AI Dialer as Default Phone", style = MaterialTheme.typography.labelLarge)
                  Text(
                    "Enables game-friendly incoming call UI & call controls",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                TextButton(onClick = { dismissDefaultBanner = true }) { Text("Later") }
                TextButton(onClick = {
                  roleLauncher.launch(SystemTelephonyHelper.createDefaultDialerIntent(context))
                  requestCorePermissions()
                }) {
                  Text("Set Default", color = sonic.callGreen)
                }
              }
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .widthIn(max = 840.dp)
              .fillMaxWidth()
          ) {
            NavHost(navController = navController, startDestination = initialTabRoute) {
              composable(SonicRoutes.DIALER) {
                DialerScreen(
                  dialedDigits = dialedDigits,
                  contacts = allContacts,
                  t9Matches = t9Matches,
                  recentCalls = remember(allCallLogs) { allCallLogs.take(25) },
                  contactPreferences = contactPrefs,
                  sims = sims,
                  selectedSimSlot = selectedSim,
                  settings = settings,
                  onAppendDigit = viewModel::appendDigit,
                  onDeleteDigit = viewModel::deleteLastDigit,
                  onClearDigits = viewModel::clearDigits,
                  onSelectNumber = viewModel::setDialedNumber,
                  onCycleSim = {
                    val next = when {
                      sims.size <= 1 -> null
                      selectedSim == null -> sims.first().slotIndex
                      else -> {
                        val idx = sims.indexOfFirst { it.slotIndex == selectedSim }
                        if (idx + 1 < sims.size) sims[idx + 1].slotIndex else null
                      }
                    }
                    viewModel.selectSimSlot(next)
                  },
                  onPlaceCall = { number, slot, isVideo, askSim ->
                    viewModel.placeCall(number, slot, isVideo, askSim)
                  },
                  onSpeedDial = viewModel::dialSpeedDial,
                  onSaveContact = viewModel::saveNewContact,
                  onLongPressCustomize = { screen, buttonId ->
                    viewModel.openThemeEditorFor(screen, buttonId, SonicRoutes.VISUAL_EDITOR)
                  }
                )
              }

              composable(SonicRoutes.RECENTS) {
                RecentsScreen(
                  callLogs = callLogs,
                  selectedFilter = callLogFilter,
                  searchQuery = callLogSearch,
                  hasCallLogPermission = hasCallLogPerm,
                  sims = sims,
                  settings = settings,
                  pendingDetailNumber = pendingDetailNumber,
                  onConsumePendingDetailNumber = viewModel::consumePendingDetailNumber,
                  onSelectFilter = viewModel::setCallLogFilter,
                  onSearchChange = viewModel::setCallLogSearch,
                  onRequestPermission = requestCorePermissions,
                  onPlaceCall = { number, slot, isVideo, askSim ->
                    viewModel.placeCall(number, slot, isVideo, askSim)
                  },
                  onDeleteEntry = viewModel::deleteCallLogEntry,
                  onClearAll = viewModel::clearAllCallLog,
                  onBlockNumber = viewModel::addBlockRule,
                  onReportSpam = { viewModel.reportSpam(it) },
                  onScheduleReminder = viewModel::scheduleReminder,
                  onSaveContact = viewModel::saveNewContact,
                  spamReports = spamReports,
                  onUnmarkSpam = viewModel::clearSpamReport,
                  recordings = recordings,
                  playbackState = playbackState,
                  onTogglePlayRecording = viewModel::togglePlayRecording,
                  onRenameRecording = viewModel::renameRecording,
                  onDeleteRecording = viewModel::deleteRecording,
                  onStopPlayback = viewModel::stopPlayback,
                  onSeekRecording = viewModel::seekRecordingTo,
                  onForwardRecording10s = viewModel::forwardRecording10s,
                  onBackwardRecording10s = viewModel::backwardRecording10s,
                  onSelectPlaybackSpeed = viewModel::setRecordingPlaybackSpeed,
                  onDismissPlaybackError = viewModel::clearPlaybackError
                )
              }

              composable(SonicRoutes.CONTACTS) {
                ContactsScreen(
                  contacts = contacts,
                  searchQuery = contactsSearch,
                  contactPreferences = contactPrefs,
                  hasContactsPermission = hasContactsPerm,
                  sims = sims,
                  settings = settings,
                  onSearchChange = viewModel::setContactsSearch,
                  onRequestPermission = requestCorePermissions,
                  onPlaceCall = { number, slot, isVideo, askSim ->
                    viewModel.placeCall(number, slot, isVideo, askSim)
                  },
                  onToggleFavorite = viewModel::toggleFavorite,
                  onSaveNewContact = viewModel::saveNewContact,
                  onUpdateContact = viewModel::updateExistingContact,
                  onDeleteContact = viewModel::deleteContact,
                  onSaveContactPref = viewModel::saveContactPreferences,
                  callLogs = allCallLogs
                )
              }

              composable(SonicRoutes.SHIELD) {
                ShieldAndRecordingsScreen(
                  blockRules = blockRules,
                  spamReports = spamReports,
                  recordings = recordings,
                  reminders = reminders,
                  playbackState = playbackState,
                  lookupResult = lookupResult,
                  isLookingUp = isLookingUp,
                  isCallScreeningHeld = isCallScreeningHeld,
                  settings = settings,
                  onRequestScreeningRole = {
                    SystemTelephonyHelper.createCallScreeningRoleIntent(context)?.let {
                      roleLauncher.launch(it)
                    }
                  },
                  onAddBlockRule = viewModel::addBlockRule,
                  onToggleBlockRule = viewModel::toggleBlockRule,
                  onDeleteBlockRule = viewModel::deleteBlockRule,
                  onClearSpamReport = viewModel::clearSpamReport,
                  onLookupNumber = viewModel::lookupCallerNumber,
                  onTogglePlayRecording = viewModel::togglePlayRecording,
                  onRenameRecording = viewModel::renameRecording,
                  onDeleteRecording = viewModel::deleteRecording,
                  onCompleteReminder = viewModel::completeReminder,
                  onDeleteReminder = viewModel::deleteReminder,
                  onCallNumber = { num -> viewModel.placeCall(num) },
                  onUpdateSettings = viewModel::updateSettings,
                  onStopPlayback = viewModel::stopPlayback,
                  onSeekRecording = viewModel::seekRecordingTo,
                  onForwardRecording10s = viewModel::forwardRecording10s,
                  onBackwardRecording10s = viewModel::backwardRecording10s,
                  onSelectPlaybackSpeed = viewModel::setRecordingPlaybackSpeed,
                  onDismissPlaybackError = viewModel::clearPlaybackError,
                  recordingCapability = recordingCapability,
                  isCheckingRecordingCapability = isCheckingRecordingCapability,
                  onCheckRecordingCapability = viewModel::checkRecordingCapability
                )
              }

              composable(SonicRoutes.SETTINGS) {
                SettingsHubScreen(
                  settings = settings,
                  isDefaultDialer = isDefaultDialer,
                  isCallScreeningHeld = isCallScreeningHeld,
                  onNavigateSection = { section ->
                    navController.navigate(section.route) { launchSingleTop = true }
                  },
                  onUpdateSettings = viewModel::updateSettings,
                  onResetAll = viewModel::resetAllSettings
                )
              }

              composable(SonicRoutes.SETTINGS_GENERAL) {
                GeneralSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onOpenThemeStudio = { navController.navigate(SonicRoutes.THEME_STUDIO) { launchSingleTop = true } },
                  onOpenAnalytics = { navController.navigate(SonicRoutes.ANALYTICS) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_DIALPAD) {
                DialPadSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_CONTACTS) {
                ContactSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onOpenContactPhotoStudio = { navController.navigate(SonicRoutes.STUDIO_CONTACT_PHOTO) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_CALL) {
                CallSettingsScreen(
                  settings = settings,
                  recordingCapability = recordingCapability,
                  isCheckingRecordingCapability = isCheckingRecordingCapability,
                  onCheckRecordingCapability = viewModel::checkRecordingCapability,
                  onUpdateSettings = viewModel::updateSettings,
                  onOpenPhysicalButtons = { navController.navigate(SonicRoutes.PHYSICAL_BUTTONS) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.STUDIO_INCOMING_CALL) {
                CallLayoutStudioScreen(
                  mode = CallStudioMode.INCOMING,
                  activeTheme = activeTheme,
                  onUpdateCallLayout = viewModel::updateCallLayout,
                  onResetCallLayout = viewModel::resetCallLayout,
                  onUpdateScreenOverride = viewModel::updateScreenOverride,
                  onImportScreenBgPhoto = viewModel::importThemeBackgroundPhoto,
                  onOpenButtonStudio = { isAccept ->
                    navController.navigate(
                      if (isAccept) SonicRoutes.STUDIO_ACCEPT_BTN else SonicRoutes.STUDIO_DECLINE_BTN
                    ) { launchSingleTop = true }
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.STUDIO_OUTGOING_CALL) {
                CallLayoutStudioScreen(
                  mode = CallStudioMode.OUTGOING,
                  activeTheme = activeTheme,
                  onUpdateCallLayout = viewModel::updateCallLayout,
                  onResetCallLayout = viewModel::resetCallLayout,
                  onUpdateScreenOverride = viewModel::updateScreenOverride,
                  onImportScreenBgPhoto = viewModel::importThemeBackgroundPhoto,
                  onOpenButtonStudio = { isAccept ->
                    navController.navigate(
                      if (isAccept) SonicRoutes.STUDIO_ACCEPT_BTN else SonicRoutes.STUDIO_DECLINE_BTN
                    ) { launchSingleTop = true }
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.STUDIO_ACTIVE_CALL) {
                CallLayoutStudioScreen(
                  mode = CallStudioMode.ACTIVE,
                  activeTheme = activeTheme,
                  onUpdateCallLayout = viewModel::updateCallLayout,
                  onResetCallLayout = viewModel::resetCallLayout,
                  onUpdateScreenOverride = viewModel::updateScreenOverride,
                  onImportScreenBgPhoto = viewModel::importThemeBackgroundPhoto,
                  onOpenButtonStudio = { isAccept ->
                    navController.navigate(
                      if (isAccept) SonicRoutes.STUDIO_ACCEPT_BTN else SonicRoutes.STUDIO_DECLINE_BTN
                    ) { launchSingleTop = true }
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.STUDIO_ACCEPT_BTN) {
                ButtonStudioScreen(
                  isAcceptButton = true,
                  activeTheme = activeTheme,
                  canUndo = canUndoTheme,
                  canRedo = canRedoTheme,
                  onUndo = viewModel::undoThemeChange,
                  onRedo = viewModel::redoThemeChange,
                  onUpdateButton = viewModel::updateButtonConfig,
                  onImportButtonPhoto = viewModel::importButtonPhoto,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.STUDIO_DECLINE_BTN) {
                ButtonStudioScreen(
                  isAcceptButton = false,
                  activeTheme = activeTheme,
                  canUndo = canUndoTheme,
                  canRedo = canRedoTheme,
                  onUndo = viewModel::undoThemeChange,
                  onRedo = viewModel::redoThemeChange,
                  onUpdateButton = viewModel::updateButtonConfig,
                  onImportButtonPhoto = viewModel::importButtonPhoto,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.STUDIO_CONTACT_PHOTO) {
                ContactPhotoStudioScreen(
                  contacts = allContacts,
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onSaveContactPhoto = viewModel::saveContactCustomPhoto,
                  onClearContactPhoto = viewModel::clearContactCustomPhoto,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_DYNAMIC_ISLAND) {
                DynamicIslandSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_NOTIFICATIONS) {
                NotificationSettingsScreen(
                  settings = settings,
                  isDefaultDialer = isDefaultDialer,
                  onUpdateSettings = viewModel::updateSettings,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.ONLINE_THEME_STORE) {
                OnlineThemeStoreScreen(
                  activeTheme = activeTheme,
                  savedThemes = savedThemes,
                  remoteThemes = remoteThemes,
                  remoteUrl = settings.remoteThemeCatalogueUrl,
                  isLoading = isRemoteThemesLoading,
                  statusMessage = remoteThemeStatus,
                  onRemoteUrlChange = { url -> viewModel.updateSettings { it.copy(remoteThemeCatalogueUrl = url) } },
                  onFetchRemoteThemes = viewModel::fetchRemoteThemes,
                  onApplyAndSaveTheme = viewModel::saveCustomTheme,
                  onImportExternalJson = viewModel::importExternalThemeJson,
                  onDeleteSavedTheme = viewModel::deleteSavedTheme,
                  onClearRemoteCache = viewModel::clearRemoteThemeCache,
                  onBack = { navController.popBackStack() },
                  installedPackages = marketplacePackages,
                  downloadProgress = marketplaceProgress,
                  onInstallMarketplaceItem = viewModel::installMarketplaceItem,
                  onUninstallMarketplacePackage = viewModel::uninstallMarketplacePackage,
                  onOpenVersionHistory = { navController.navigate(SonicRoutes.VERSION_HISTORY) { launchSingleTop = true } }
                )
              }

              composable(SonicRoutes.ANIMATION_STORE) {
                AnimationStoreScreen(
                  settings = settings,
                  availablePacks = availableAnimationPacks,
                  targetAssignments = animationTargetAssignments,
                  remoteUrl = settings.remoteAnimationCatalogueUrl,
                  isLoading = isAnimationStoreLoading,
                  statusMessage = animationStoreStatus,
                  onRemoteUrlChange = { url -> viewModel.updateSettings { it.copy(remoteAnimationCatalogueUrl = url) } },
                  onFetchRemoteCatalogue = viewModel::fetchRemoteAnimations,
                  onDownloadPack = viewModel::downloadAnimationPack,
                  onApplyPackToTargets = viewModel::applyAnimationPack,
                  onAssignTargetStyle = viewModel::assignAnimationStyle,
                  onDeleteDownloadedPack = viewModel::deleteDownloadedAnimationPack,
                  onClearAnimationCache = viewModel::clearAnimationCache,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_SHIELD) {
                SonicShieldSettingsScreen(
                  settings = settings,
                  isCallScreeningHeld = isCallScreeningHeld,
                  onRequestCallScreening = {
                    SystemTelephonyHelper.createCallScreeningRoleIntent(context)?.let {
                      roleLauncher.launch(it)
                    }
                  },
                  onUpdateSettings = viewModel::updateSettings,
                  onOpenShieldTab = { navController.navigate(SonicRoutes.SHIELD) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_VOICE) {
                VoiceAssistantSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onOpenVoiceAssistant = { navController.navigate(SonicRoutes.ASSISTANT) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_GAME_MODE) {
                GameModeSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onApplyLowCacheNow = viewModel::applyGameModeLowCachePolicy,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_PRIVACY) {
                PrivacyPermissionsSettingsScreen(
                  isDefaultDialer = isDefaultDialer,
                  isCallScreeningHeld = isCallScreeningHeld,
                  onRequestDefaultDialer = {
                    roleLauncher.launch(SystemTelephonyHelper.createDefaultDialerIntent(context))
                    requestCorePermissions()
                  },
                  onRequestCallScreening = {
                    SystemTelephonyHelper.createCallScreeningRoleIntent(context)?.let {
                      roleLauncher.launch(it)
                    }
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_STORAGE) {
                StorageDownloadsSettingsScreen(
                  settings = settings,
                  usage = storageUsage,
                  onUpdateSettings = viewModel::updateSettings,
                  onRefreshUsage = viewModel::refreshStorageUsage,
                  onClearRemoteThemes = viewModel::clearRemoteThemeCache,
                  onClearThemeAssets = viewModel::clearAllThemeAssets,
                  onClearContactPhotos = viewModel::clearAllContactPhotos,
                  onClearAnimationCache = viewModel::clearAnimationCache,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.SETTINGS_PERFORMANCE) {
                PerformanceSettingsScreen(
                  settings = settings,
                  onUpdateSettings = viewModel::updateSettings,
                  onClearMemoryCache = viewModel::applyGameModeLowCachePolicy,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.PHYSICAL_BUTTONS) {
                PhysicalButtonsScreen(
                  settings = settings,
                  lastTestResult = lastButtonTestResult,
                  onSetTestActive = viewModel::setPhysicalButtonTestActive,
                  onTriggerTestAction = viewModel::triggerSimulatedButtonAction,
                  onUpdateSettings = viewModel::updateSettings,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.THEME_STUDIO) {
                ThemeStudioScreen(
                  activeTheme = activeTheme,
                  previousTheme = previousTheme,
                  savedThemes = savedThemes,
                  canUndo = canUndoTheme,
                  canRedo = canRedoTheme,
                  remoteThemes = remoteThemes,
                  remoteThemeStatus = remoteThemeStatus,
                  isRemoteLoading = isRemoteThemesLoading,
                  remoteManifestUrl = settings.remoteThemeCatalogueUrl,
                  settings = settings,
                  hasAiKeyConfigured = hasAiKey,
                  isPhotoThemeGenerating = isPhotoThemeGenerating,
                  photoThemeStatus = photoThemeStatus,
                  onApplyTheme = viewModel::applyTheme,
                  onUndoTheme = viewModel::undoThemeChange,
                  onRedoTheme = viewModel::redoThemeChange,
                  onRollbackTheme = viewModel::rollbackTheme,
                  onResetTheme = viewModel::resetThemeToDefault,
                  onSaveCustomTheme = viewModel::saveCustomTheme,
                  onDuplicateTheme = viewModel::duplicateTheme,
                  onRenameSavedTheme = viewModel::renameSavedTheme,
                  onDeleteSavedTheme = viewModel::deleteSavedTheme,
                  onImportThemeJson = viewModel::importThemeJson,
                  onExtractOfflinePhotoTheme = viewModel::extractOfflinePhotoTheme,
                  onGenerateAiPhotoTheme = viewModel::generateAiPhotoTheme,
                  onImportScreenBgPhoto = viewModel::importThemeBackgroundPhoto,
                  onClearScreenBgPhoto = { scr ->
                    if (scr == ThemeTargetScreen.GLOBAL) {
                      viewModel.applyTheme(activeTheme.copy(isBuiltIn = false, globalBgImage = null))
                    } else {
                      viewModel.updateScreenOverride(scr) { it.copy(bgImage = null) }
                    }
                  },
                  onApplyScreenGlobally = viewModel::applyScreenOverrideGlobally,
                  onOpenVisualPositionEditor = { scr ->
                    viewModel.openThemeEditorFor(scr, null, SonicRoutes.VISUAL_EDITOR)
                  },
                  onOpenCallThemeEditor = { scr ->
                    viewModel.openThemeEditorFor(scr, null, SonicRoutes.INCOMING_THEME_EDITOR)
                  },
                  onFetchRemoteThemes = viewModel::fetchRemoteThemes,
                  onApplyRemoteTheme = viewModel::applyRemoteTheme,
                  onDeleteRemoteTheme = viewModel::deleteRemoteTheme,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.VISUAL_EDITOR) {
                VisualPositionEditorScreen(
                  activeTheme = activeTheme,
                  initialScreen = editorTargetScreen,
                  canUndo = canUndoTheme,
                  canRedo = canRedoTheme,
                  onUndo = viewModel::undoThemeChange,
                  onRedo = viewModel::redoThemeChange,
                  onUpdateButton = viewModel::updateButtonConfig,
                  onResetScreen = viewModel::resetScreenOverride,
                  onApplyScreenGlobally = viewModel::applyScreenOverrideGlobally,
                  onBack = { navController.popBackStack() },
                  onUpdateTheme = { next -> viewModel.updateThemeWithSummary(next, "Visual Canvas Edited") }
                )
              }

              composable(SonicRoutes.INCOMING_THEME_EDITOR) {
                IncomingCallThemeEditorScreen(
                  activeTheme = activeTheme,
                  initialScreen = editorTargetScreen,
                  initialButtonId = editorTargetButtonId,
                  canUndo = canUndoTheme,
                  canRedo = canRedoTheme,
                  onUndo = viewModel::undoThemeChange,
                  onRedo = viewModel::redoThemeChange,
                  onUpdateScreenOverride = viewModel::updateScreenOverride,
                  onUpdateButton = viewModel::updateButtonConfig,
                  onImportScreenBgPhoto = viewModel::importThemeBackgroundPhoto,
                  onImportButtonPhoto = viewModel::importButtonPhoto,
                  onApplyScreenGlobally = viewModel::applyScreenOverrideGlobally,
                  onOpenFullScreenEditor = {
                    viewModel.openThemeEditorFor(
                      ThemeTargetScreen.INCOMING_CALL,
                      null,
                      SonicRoutes.VISUAL_EDITOR
                    )
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.ASSISTANT) {
                SonicAssistantScreen(
                  messages = assistantMessages,
                  pendingCallConfirmation = pendingCallConfirmation,
                  ambiguousCandidates = ambiguousContactCandidates,
                  isBusy = isAssistantBusy,
                  settings = settings,
                  hasAiKeyConfigured = hasAiKey,
                  onSubmitPrompt = viewModel::submitAssistantPrompt,
                  onConfirmCall = viewModel::confirmPendingAssistantCall,
                  onCancelCall = viewModel::cancelPendingAssistantCall,
                  onSelectAmbiguousContact = viewModel::selectAmbiguousContact,
                  onChangeLanguage = { lang ->
                    viewModel.updateSettings { it.copy(aiPreferredLanguage = lang) }
                  },
                  onToggleHistory = { enabled ->
                    viewModel.updateSettings { it.copy(voiceHistoryEnabled = enabled) }
                  },
                  onClearHistory = viewModel::clearAssistantHistory,
                  onToggleTts = { enabled ->
                    viewModel.updateSettings { it.copy(voiceTtsFeedbackEnabled = enabled) }
                  },
                  onOpenAiSettings = {
                    navController.navigate(SonicRoutes.AI_SETTINGS) { launchSingleTop = true }
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.AI_SETTINGS) {
                AiSettingsScreen(
                  settings = settings,
                  maskedKeyPreview = maskedAiKey,
                  hasKeyConfigured = hasAiKey,
                  isTestingConnection = isTestingConnection,
                  connectionTestResult = connectionTestResult,
                  cooldownSecondsMap = aiCooldownSeconds,
                  onClearCooldown = viewModel::clearAiCooldown,
                  onUpdateSettings = viewModel::updateSettings,
                  onSaveApiKey = viewModel::saveAiApiKey,
                  onClearApiKey = viewModel::clearAiApiKey,
                  onTestConnection = viewModel::testAiConnection,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.ANALYTICS) {
                AnalyticsAutomationScreen(
                  analytics = callAnalytics,
                  callSummaries = callSummaries,
                  automationRules = automationRules,
                  reminders = reminders,
                  isSummarizing = isSummarizingCall,
                  hasAiKeyConfigured = hasAiKey,
                  onSaveAndSummarizeCall = viewModel::saveAndSummarizeCallNotes,
                  onDeleteSummary = viewModel::deleteCallSummary,
                  onAddAutomationRule = viewModel::addAutomationRule,
                  onToggleAutomationRule = viewModel::toggleAutomationRule,
                  onDeleteAutomationRule = viewModel::deleteAutomationRule,
                  onEvaluateBatteryRules = viewModel::evaluateBatteryAutomationNow,
                  onCreateReminder = viewModel::scheduleReminder,
                  onUpdateReminder = viewModel::updateReminder,
                  onCompleteReminder = viewModel::completeReminder,
                  onDeleteReminder = viewModel::deleteReminder,
                  onCallNumber = { num -> viewModel.placeCall(num) },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.TYPOGRAPHY_STUDIO) {
                TypographyFontStudioScreen(
                  activeTheme = activeTheme,
                  customFonts = customFonts,
                  fontEngine = viewModel.fontEngine,
                  onUpdateTheme = viewModel::updateThemeWithSummary,
                  onOpenFontLibrary = { navController.navigate(SonicRoutes.FONT_LIBRARY) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.FONT_LIBRARY) {
                FontLibraryScreen(
                  customFonts = customFonts,
                  activeTheme = activeTheme,
                  fontEngine = viewModel.fontEngine,
                  themeManager = viewModel.themeManager,
                  onRestoreSystemDefault = {
                    viewModel.updateThemeWithSummary(
                      activeTheme.copy(isBuiltIn = false, elementTypography = emptyMap()),
                      "Restored system default fonts"
                    )
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.DIALPAD_WALLPAPER_STUDIO) {
                DialPadWallpaperStudioScreen(
                  activeTheme = activeTheme,
                  customFonts = customFonts,
                  fontEngine = viewModel.fontEngine,
                  lowRamMode = settings.lowRamMode,
                  onUpdateTheme = { next -> viewModel.updateThemeWithSummary(next, "Dial Pad Wallpaper Edited") },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.INCOMING_DISPLAY_STUDIO) {
                IncomingCallDisplayStudioScreen(
                  activeTheme = activeTheme,
                  onSaveTheme = { next -> viewModel.updateThemeWithSummary(next, "Call Experience Profile Updated") },
                  onOpenVisualEditor = {
                    viewModel.openThemeEditorFor(ThemeTargetScreen.INCOMING_CALL, null, SonicRoutes.VISUAL_EDITOR)
                  },
                  onOpenAnimationTimeline = {
                    navController.navigate(SonicRoutes.ANIMATION_TIMELINE_STUDIO) { launchSingleTop = true }
                  },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.ASSET_DISCOVERY_LIBRARY) {
                val app = LocalContext.current.applicationContext as SonicDialerApplication
                AssetDiscoveryLibraryScreen(
                  repository = app.container.assetDiscoveryRepository,
                  fontEngine = viewModel.fontEngine,
                  activeTheme = activeTheme,
                  onSaveTheme = { next -> viewModel.updateThemeWithSummary(next, "Applied Asset from Library") },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.APP_APPEARANCE_STUDIO) {
                AppAppearanceStudioScreen(
                  activeTheme = activeTheme,
                  onUpdateTheme = { next -> viewModel.updateThemeWithSummary(next, "App Appearance Updated") },
                  onOpenTypographyStudio = { navController.navigate(SonicRoutes.TYPOGRAPHY_STUDIO) { launchSingleTop = true } },
                  onOpenHomeLayoutStudio = { navController.navigate(SonicRoutes.HOME_SCREEN_STUDIO) { launchSingleTop = true } },
                  onOpenLogoBrandingStudio = { navController.navigate(SonicRoutes.LOGO_BRANDING_STUDIO) { launchSingleTop = true } },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.HOME_SCREEN_STUDIO) {
                HomeScreenStudioScreen(
                  activeTheme = activeTheme,
                  lowRamMode = settings.lowRamMode,
                  onUpdateTheme = { next -> viewModel.updateThemeWithSummary(next, "Home Screen Layout Updated") },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.LOGO_BRANDING_STUDIO) {
                LogoBrandingStudioScreen(
                  activeTheme = activeTheme,
                  onUpdateTheme = { next -> viewModel.updateThemeWithSummary(next, "Logo & Branding Updated") },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.ANIMATION_TIMELINE_STUDIO) {
                AnimationStudioTimelineScreen(
                  activeTheme = activeTheme,
                  onUpdateTheme = { next -> viewModel.updateThemeWithSummary(next, "Timeline Animation Updated") },
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.VERSION_HISTORY) {
                ThemeVersionHistoryScreen(
                  versions = versionHistory,
                  onCreateCheckpoint = viewModel::createManualCheckpoint,
                  onRollbackVersion = viewModel::rollbackToVersion,
                  onDeleteVersion = viewModel::deleteVersionSnapshot,
                  onCompareVersions = viewModel::compareVersionSnapshots,
                  onValidateMissingAssets = viewModel::validateVersionAssets,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(SonicRoutes.WORKSPACE) {
                WorkspaceScreen(
                  activeTheme = activeTheme,
                  workspaces = workspaceRecords,
                  pendingExternalUri = pendingWorkspaceImportUri,
                  onConsumePendingExternalUri = viewModel::consumePendingWorkspaceImportUri,
                  onExportWorkspace = viewModel::exportWorkspaceArchive,
                  onInspectWorkspaceUri = viewModel::inspectWorkspaceUri,
                  onInspectWorkspaceFile = viewModel::inspectWorkspaceFile,
                  onApplyWorkspaceImport = viewModel::applyWorkspaceImport,
                  onCopyArchiveToUri = viewModel::copyWorkspaceArchiveToUri,
                  onGetShareUri = viewModel::getWorkspaceShareUri,
                  onRenameWorkspace = viewModel::renameWorkspaceRecord,
                  onDuplicateWorkspace = viewModel::duplicateWorkspaceRecord,
                  onDeleteWorkspace = viewModel::deleteWorkspaceRecord,
                  onBack = { navController.popBackStack() }
                )
              }
            }
          }
        }
      }

      // Floating Popup Dustbin overlay shown when dragging Dynamic Call Pill inside app
      if (isDraggingInAppPill) {
        PopupDustbinTarget(
          isHovered = inAppPillDragY >= 190f,
          themeConfig = activeTheme,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 96.dp)
        )
      }
    }
  }
}

@Composable
private fun QuickHubStrip(
  onOpenAssistant: () -> Unit,
  onOpenThemeStudio: () -> Unit,
  onOpenThemeStore: () -> Unit,
  onOpenAnimationStore: () -> Unit,
  onOpenAnalytics: () -> Unit,
  onOpenAiSettings: () -> Unit
) {
  val sonic = LocalSonicColors.current
  LazyRow(
    modifier = Modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    item {
      QuickHubChip(
        label = "Sonic AI",
        icon = Icons.Default.AutoAwesome,
        accent = sonic.callGreen,
        onClick = onOpenAssistant,
        tag = "quick_nav_assistant"
      )
    }
    item {
      QuickHubChip(
        label = "Theme Studio",
        icon = Icons.Default.Palette,
        accent = MaterialTheme.colorScheme.primary,
        onClick = onOpenThemeStudio,
        tag = "quick_nav_themes"
      )
    }
    item {
      QuickHubChip(
        label = "Theme Store",
        icon = Icons.Default.CloudDownload,
        accent = MaterialTheme.colorScheme.secondary,
        onClick = onOpenThemeStore,
        tag = "quick_nav_online_themes"
      )
    }
    item {
      QuickHubChip(
        label = "Animations",
        icon = Icons.Default.Animation,
        accent = MaterialTheme.colorScheme.tertiary,
        onClick = onOpenAnimationStore,
        tag = "quick_nav_animations"
      )
    }
    item {
      QuickHubChip(
        label = "Insights",
        icon = Icons.Default.Analytics,
        accent = MaterialTheme.colorScheme.secondary,
        onClick = onOpenAnalytics,
        tag = "quick_nav_analytics"
      )
    }
    item {
      QuickHubChip(
        label = "AI Setup",
        icon = Icons.Default.Key,
        accent = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onOpenAiSettings,
        tag = "quick_nav_ai_settings"
      )
    }
  }
}

@Composable
private fun QuickHubChip(
  label: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  tag: String
) {
  LiquidGlassSurface(
    cornerRadius = 50.dp,
    accentTint = accent,
    onClick = onClick,
    modifier = Modifier.testTag(tag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
  }
}
