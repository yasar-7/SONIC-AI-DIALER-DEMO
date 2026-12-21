package com.example

import android.app.Notification
import android.content.Context
import android.telecom.Call
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.sonicdialer.assets.AssetCategory
import com.example.sonicdialer.assets.AssetDiscoveryRepository
import com.example.sonicdialer.data.local.ImportedAssetEntity
import com.example.sonicdialer.data.local.SonicDatabase
import com.example.sonicdialer.telecom.CallNotificationHelper
import com.example.sonicdialer.telecom.ForegroundAppDetector
import com.example.sonicdialer.theme.AfterAnswerBehavior
import com.example.sonicdialer.theme.CallExperienceStudioConfig
import com.example.sonicdialer.theme.ForegroundAppGroup
import com.example.sonicdialer.theme.IncomingCallDisplayMode
import com.example.sonicdialer.theme.IncomingCallPresentationConfig
import com.example.sonicdialer.theme.IncomingModeProfile
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.ThemeJsonSerializer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UnifiedCallExperienceAndAssetsTest {

  @Test
  fun legacyIncomingPresentation_autoMigratesToCallExperienceStudioConfig() {
    val legacy = IncomingCallPresentationConfig(
      activeMode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
      dynamicIsland = IncomingModeProfile(
        mode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
        cornerRadiusDp = 34,
        bgAlpha = 0.77f
      )
    )
    val migrated = CallExperienceStudioConfig.fromLegacy(legacy)
    assertFalse(migrated.foregroundDetectionEnabled)
    assertEquals(IncomingCallDisplayMode.DYNAMIC_ISLAND, migrated.defaultProfile.primaryMode)
    assertEquals(AfterAnswerBehavior.DYNAMIC_ISLAND_ONGOING, migrated.defaultProfile.afterAnswerBehavior)
    assertEquals(34, migrated.defaultProfile.dynamicIsland.cornerRadiusDp)
    assertEquals(0.77f, migrated.defaultProfile.dynamicIsland.bgAlpha, 0.001f)
  }

  @Test
  fun foregroundAppGroups_enforceExclusiveMembershipAndResolveProfiles() {
    var cfg = CallExperienceStudioConfig(foregroundDetectionEnabled = true)
    cfg = cfg.assignPackageExclusively(ForegroundAppGroup.GROUP_1_ID, "com.instagram.android")
    cfg = cfg.assignPackageExclusively(ForegroundAppGroup.GROUP_2_ID, "com.dts.freefireth")

    assertEquals(ForegroundAppGroup.GROUP_1_ID, cfg.resolveGroupIdForPackage("com.instagram.android"))
    assertEquals(ForegroundAppGroup.GROUP_2_ID, cfg.resolveGroupIdForPackage("com.dts.freefireth"))
    assertNotNull(cfg.findConflictingGroup(ForegroundAppGroup.GROUP_2_ID, "com.instagram.android"))

    val igProfile = cfg.resolveProfileForPackage("com.instagram.android")
    assertEquals(IncomingCallDisplayMode.FULL_SCREEN, igProfile.primaryMode)

    val ffProfile = cfg.resolveProfileForPackage("com.dts.freefireth")
    assertEquals(IncomingCallDisplayMode.DYNAMIC_ISLAND, ffProfile.primaryMode)
    assertFalse(ffProfile.showIncomingNotificationBanner)
    assertTrue(ffProfile.isDynamicIslandOnly)

    // Unknown app falls back to default profile
    assertEquals(cfg.defaultProfile.id, cfg.resolveProfileForPackage("com.example.other").id)

    // Moving app from Group 1 to Group 2 removes it from Group 1 cleanly
    cfg = cfg.assignPackageExclusively(ForegroundAppGroup.GROUP_2_ID, "com.instagram.android")
    assertFalse("com.instagram.android" in cfg.group1.assignedPackages)
    assertTrue("com.instagram.android" in cfg.group2.assignedPackages)

    // Disabling foreground detection always falls back to Default
    val disabled = cfg.copy(foregroundDetectionEnabled = false)
    assertEquals(disabled.defaultProfile.id, disabled.resolveProfileForPackage("com.dts.freefireth").id)
  }

  @Test
  fun themeJsonRoundTrip_preservesCallExperienceAndAppGroups() {
    val ce = CallExperienceStudioConfig(foregroundDetectionEnabled = true)
      .assignPackageExclusively(ForegroundAppGroup.GROUP_1_ID, "com.instagram.android")
      .assignPackageExclusively(ForegroundAppGroup.GROUP_2_ID, "com.dts.freefireth")
      .let {
        it.copy(
          group2 = it.group2.copy(
            name = "Gaming Focus",
            profile = it.group2.profile.copy(
              primaryMode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
              showIncomingNotificationBanner = false,
              afterAnswerBehavior = AfterAnswerBehavior.COMPACT_ONGOING
            )
          )
        )
      }
    val original = SonicThemePresets.LIQUID_GLASS.copy(
      id = "studio_test_theme",
      name = "Studio Test",
      isBuiltIn = false,
      callExperience = ce
    )
    val json = ThemeJsonSerializer.toJson(original)
    val restored = ThemeJsonSerializer.fromJson(json).getOrThrow()
    assertTrue(restored.callExperience.foregroundDetectionEnabled)
    assertTrue("com.instagram.android" in restored.callExperience.group1.assignedPackages)
    assertTrue("com.dts.freefireth" in restored.callExperience.group2.assignedPackages)
    assertEquals("Gaming Focus", restored.callExperience.group2.name)
    assertFalse(restored.callExperience.group2.profile.showIncomingNotificationBanner)
    assertEquals(AfterAnswerBehavior.COMPACT_ONGOING, restored.callExperience.group2.profile.afterAnswerBehavior)
  }

  @Test
  fun foregroundAppDetector_fallsBackGracefullyWithoutPermission() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
    val shadowAppOps = org.robolectric.Shadows.shadowOf(appOps)
    shadowAppOps.setMode(
      android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
      android.os.Process.myUid(),
      ctx.packageName,
      android.app.AppOpsManager.MODE_IGNORED
    )
    assertFalse(ForegroundAppDetector.hasUsageAccessPermission(ctx))
    assertNull(ForegroundAppDetector.detectForegroundPackage(ctx))

    // Even when granted, empty stats/events return null safely (falling back to Default profile)
    shadowAppOps.setMode(
      android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
      android.os.Process.myUid(),
      ctx.packageName,
      android.app.AppOpsManager.MODE_ALLOWED
    )
    assertTrue(ForegroundAppDetector.hasUsageAccessPermission(ctx))
    assertNull(ForegroundAppDetector.detectForegroundPackage(ctx))
  }

  @Test
  fun callNotificationHelper_suppressesIncomingBannerOnlyAndPreservesOngoingChannel() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val quietIncoming = CallNotificationHelper.buildCallNotification(
      context = ctx,
      callerName = "Arjun",
      phoneNumber = "+919876543210",
      callState = Call.STATE_RINGING,
      isMuted = false,
      isSpeakerOn = false,
      simLabel = "SIM 1",
      callerIdSubtitle = null,
      fullScreenIntentEnabled = false,
      suppressIncomingBanner = true
    )
    assertEquals(CallNotificationHelper.CHANNEL_INCOMING_QUIET, quietIncoming.channelId)
    assertNull(quietIncoming.fullScreenIntent)
    assertTrue((quietIncoming.flags and Notification.FLAG_ONGOING_EVENT) != 0)

    val ongoing = CallNotificationHelper.buildCallNotification(
      context = ctx,
      callerName = "Arjun",
      phoneNumber = "+919876543210",
      callState = Call.STATE_ACTIVE,
      isMuted = false,
      isSpeakerOn = false,
      simLabel = "SIM 1",
      callerIdSubtitle = null,
      connectTimeMillis = System.currentTimeMillis() - 10_000L,
      compactOngoing = true
    )
    assertEquals(CallNotificationHelper.CHANNEL_ONGOING, ongoing.channelId)
    assertTrue((ongoing.flags and Notification.FLAG_ONGOING_EVENT) != 0)
  }

  @Test
  fun roomV5ImportedAssetDao_andMigration4To5_workCorrectly() = runBlocking {
    assertEquals(4, SonicDatabase.MIGRATION_4_5.startVersion)
    assertEquals(5, SonicDatabase.MIGRATION_4_5.endVersion)

    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(ctx, SonicDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.importedAssetDao()
      val entity = ImportedAssetEntity(
        assetId = "a_1",
        name = "Liquid BG",
        category = AssetCategory.BACKGROUNDS.name,
        mimeOrExt = "PNG",
        sourceType = "LOCAL_SAF",
        localFilePath = "/tmp/a_1.png",
        fileSizeBytes = 2048L,
        sha256 = "abc123"
      )
      dao.upsert(entity)
      dao.rename("a_1", "Liquid Glass BG")
      dao.moveToFolder("a_1", "Wallpapers")
      dao.setFavorite("a_1", true)
      dao.markUsed("a_1", 999L)

      val fetched = dao.findById("a_1")
      assertNotNull(fetched)
      assertEquals("Liquid Glass BG", fetched?.name)
      assertEquals("Wallpapers", fetched?.folderName)
      assertTrue(fetched?.isFavorite == true)
      assertEquals(999L, fetched?.lastUsedAtMillis)

      dao.deleteById("a_1")
      assertNull(dao.findById("a_1"))
    } finally {
      db.close()
    }
  }

  @Test
  fun assetDiscoveryRepository_validatesUrlsGitHubJsonAndSafeZipImport() = runBlocking {
    assertEquals(
      "https://raw.githubusercontent.com/yazzr-user/sonic-themes/main/catalogue.json",
      AssetDiscoveryRepository.normalizeToRawHttpsUrl(
        "https://github.com/yazzr-user/sonic-themes/blob/main/catalogue.json"
      )
    )

    val ghJson = """
      [
        {"name":"evil.apk","path":"evil.apk","type":"file","size":10,"download_url":"https://example.com/evil.apk"},
        {"name":"themes","path":"themes","type":"dir","size":0,"download_url":""},
        {"name":"glass.json","path":"glass.json","type":"file","size":128,"download_url":"https://raw.githubusercontent.com/a/b/main/glass.json"}
      ]
    """.trimIndent()
    val entries = AssetDiscoveryRepository.parseGitHubContentsJson(ghJson)
    assertEquals(2, entries.size)
    assertTrue(entries[0].isDirectory)
    assertEquals("glass.json", entries[1].name)

    assertFalse(AssetDiscoveryRepository.isSafeArchiveEntryName("../evil.json"))
    assertFalse(AssetDiscoveryRepository.isSafeArchiveEntryName("/abs/path.png"))
    assertTrue(AssetDiscoveryRepository.isSafeArchiveEntryName("packs/theme.json"))

    assertFalse(AssetDiscoveryRepository.validateFileBytes("<!DOCTYPE html><html>404</html>".toByteArray(), "json").valid)
    assertFalse(AssetDiscoveryRepository.validateFileBytes("{\"dex\":\"bad\"}".toByteArray(), "json").valid)
    assertTrue(AssetDiscoveryRepository.validateFileBytes("{\"primaryColor\":\"#32D74B\"}".toByteArray(), "json").valid)

    // Test ZIP pack import blocks executable & path traversal while keeping valid theme JSON
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      zos.putNextEntry(ZipEntry("../traversal.json"))
      zos.write("{\"name\":\"bad\"}".toByteArray())
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("payload.dex"))
      zos.write("dex".toByteArray())
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("pack/safe_theme.json"))
      zos.write("{\"name\":\"Safe\",\"primaryColor\":\"#00E676\"}".toByteArray())
      zos.closeEntry()
    }
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(ctx, SonicDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = AssetDiscoveryRepository(ctx, db.importedAssetDao())
      val result = repo.importZipStream(
        ByteArrayInputStream(baos.toByteArray()),
        folderName = "Test Packs",
        sourceType = "LOCAL_ZIP",
        sourceUrl = ""
      )
      assertEquals(1, result.imported.size)
      assertEquals("safe_theme", result.imported[0].name)
      assertEquals(AssetCategory.THEMES.name, result.imported[0].category)
      assertEquals(2, result.skippedReasons.size)
    } finally {
      db.close()
    }
  }
}
