package com.example.sonicdialer

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.sonicdialer.ai.AiProviderAdapter
import com.example.sonicdialer.ai.AutomationEngine
import com.example.sonicdialer.ai.SecureCredentialStore
import com.example.sonicdialer.assets.AssetDiscoveryRepository
import com.example.sonicdialer.data.local.SonicDatabase
import com.example.sonicdialer.data.local.SonicPreferencesRepository
import com.example.sonicdialer.data.repository.CallLogRepository
import com.example.sonicdialer.data.repository.CallRecordingRepository
import com.example.sonicdialer.data.repository.CallerIdRepository
import com.example.sonicdialer.data.repository.ContactsRepository
import com.example.sonicdialer.data.repository.SimRepository
import com.example.sonicdialer.data.repository.SpamBlockRepository
import com.example.sonicdialer.telecom.CallNotificationHelper
import com.example.sonicdialer.telecom.CallRecordingManager
import com.example.sonicdialer.telecom.SonicCallManager
import com.example.sonicdialer.theme.AnimationStoreManager
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.MarketplaceInstallManager
import com.example.sonicdialer.theme.RemoteThemeRepository
import com.example.sonicdialer.theme.ThemeManager
import com.example.sonicdialer.theme.VersionHistoryManager
import com.example.sonicdialer.workspace.WorkspacePackageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SonicDialerApplication : Application(), ImageLoaderFactory {

  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    CallNotificationHelper.ensureChannels(this)
    // Pre-initialize callManager & themeManager so DataStore settings & themes are cached synchronously
    container.themeManager
    container.callManager
    CoroutineScope(Dispatchers.IO).launch {
      container.marketplaceInstallManager.cleanupInterruptedInstalls()
      container.workspacePackageManager.cleanupInterruptedStaging()
    }
  }

  // Low-RAM optimized Coil ImageLoader: caps memory cache to 10% of heap for 4 GB devices
  override fun newImageLoader(): ImageLoader {
    return ImageLoader.Builder(this)
      .memoryCache {
        coil.memory.MemoryCache.Builder(this)
          .maxSizePercent(0.10)
          .build()
      }
      .crossfade(false)
      .build()
  }

  fun clearImageMemoryCache() {
    runCatching {
      coil.Coil.imageLoader(this).memoryCache?.clear()
    }
  }
}

class AppContainer(val application: Application) {
  val database: SonicDatabase by lazy { SonicDatabase.getInstance(application) }
  val preferencesRepository: SonicPreferencesRepository by lazy { SonicPreferencesRepository(application) }
  val themeManager: ThemeManager by lazy { ThemeManager(application) }
  val fontEngine: FontEngine by lazy { FontEngine(application, database.customFontDao()) }
  val versionHistoryManager: VersionHistoryManager by lazy {
    VersionHistoryManager(application, database.customizationVersionDao())
  }
  val marketplaceInstallManager: MarketplaceInstallManager by lazy {
    MarketplaceInstallManager(application, database.marketplacePackageDao())
  }
  val workspacePackageManager: WorkspacePackageManager by lazy {
    WorkspacePackageManager(application, database.workspaceRecordDao())
  }
  val remoteThemeRepository: RemoteThemeRepository by lazy { RemoteThemeRepository(application) }
  val assetDiscoveryRepository: AssetDiscoveryRepository by lazy {
    AssetDiscoveryRepository(application, database.importedAssetDao())
  }
  val animationStoreManager: AnimationStoreManager by lazy { AnimationStoreManager(application) }
  val secureCredentialStore: SecureCredentialStore by lazy { SecureCredentialStore(application) }
  val aiProviderAdapter: AiProviderAdapter by lazy { AiProviderAdapter(secureCredentialStore) }
  val contactsRepository: ContactsRepository by lazy { ContactsRepository(application) }
  val spamBlockRepository: SpamBlockRepository by lazy {
    SpamBlockRepository(application, database.blockedRuleDao(), database.spamReportDao())
  }
  val callLogRepository: CallLogRepository by lazy {
    CallLogRepository(application, database.spamReportDao(), database.blockedRuleDao())
  }
  val callerIdRepository: CallerIdRepository by lazy {
    CallerIdRepository(
      application,
      contactsRepository,
      database.spamReportDao(),
      database.callerIdCacheDao(),
      spamBlockRepository
    )
  }
  val simRepository: SimRepository by lazy { SimRepository(application) }
  val recordingRepository: CallRecordingRepository by lazy {
    CallRecordingRepository(application, database.callRecordingDao())
  }
  val callRecordingManager: CallRecordingManager by lazy {
    CallRecordingManager(application, recordingRepository)
  }
  val automationEngine: AutomationEngine by lazy {
    AutomationEngine(
      application,
      database.automationRuleDao(),
      database.callReminderDao(),
      preferencesRepository
    )
  }
  val callManager: SonicCallManager by lazy {
    SonicCallManager(
      application,
      callerIdRepository,
      preferencesRepository,
      database.contactPreferenceDao(),
      callRecordingManager,
      themeManager
    )
  }
}
