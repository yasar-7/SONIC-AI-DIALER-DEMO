package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.sonicdialer.SonicDialerApplication
import com.example.sonicdialer.data.local.MarketplacePackageEntity
import com.example.sonicdialer.data.local.SonicDatabase
import com.example.sonicdialer.theme.AnimationCurveType
import com.example.sonicdialer.theme.AnimationEventTarget
import com.example.sonicdialer.theme.AppAppearanceConfig
import com.example.sonicdialer.theme.AppAppearancePresetId
import com.example.sonicdialer.theme.AppColorPaletteConfig
import com.example.sonicdialer.theme.AppLogoBrandingConfig
import com.example.sonicdialer.theme.ComponentSliceTarget
import com.example.sonicdialer.theme.DialPadDesignConfig
import com.example.sonicdialer.theme.DialPadWallpaperPlacement
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.ElementTypographyConfig
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.HomeDefaultTab
import com.example.sonicdialer.theme.HomeScreenLayoutConfig
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.IncomingCallDisplayMode
import com.example.sonicdialer.theme.IncomingCallPresentationConfig
import com.example.sonicdialer.theme.IncomingModeProfile
import com.example.sonicdialer.theme.KeyframePoint
import com.example.sonicdialer.theme.MarketplaceCatalogItem
import com.example.sonicdialer.theme.MarketplaceCategory
import com.example.sonicdialer.theme.MarketplaceInstallManager
import com.example.sonicdialer.theme.MarketplaceItemType
import com.example.sonicdialer.theme.OpenTypeFontParser
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.TextTransformMode
import com.example.sonicdialer.theme.ThemeJsonSerializer
import com.example.sonicdialer.theme.ThemeManager
import com.example.sonicdialer.theme.TimelineAnimationConfig
import com.example.sonicdialer.theme.TypographyPresetId
import com.example.sonicdialer.theme.VersionHistoryManager
import com.example.sonicdialer.theme.VisualElementConfig
import com.example.sonicdialer.theme.VisualElementId
import com.example.sonicdialer.ui.components.ColorContrastMath
import com.example.sonicdialer.ui.components.ColorMatrixMath
import com.example.sonicdialer.ui.components.PositionGridMath
import com.example.sonicdialer.ui.components.TimelineKeyframeMath
import com.example.sonicdialer.workspace.SelectiveMergeOptions
import com.example.sonicdialer.workspace.WorkspaceConflictPolicy
import com.example.sonicdialer.workspace.WorkspaceImportMode
import com.example.sonicdialer.workspace.WorkspacePackageManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SonicStudioMarketplaceWorkspaceTest {

  private lateinit var context: Context
  private lateinit var db: SonicDatabase
  private lateinit var tempWorkDir: File

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, SonicDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    tempWorkDir = File(context.cacheDir, "test_studio_${System.nanoTime()}").apply { mkdirs() }
  }

  @After
  fun tearDown() {
    db.close()
    tempWorkDir.deleteRecursively()
  }

  @Test
  fun openTypeFontParser_acceptsValidTtfAndOtfAndRejectsWoffOrCorrupted() {
    val ttfBytes = buildSyntheticSfnt(
      isOtf = false,
      family = "Sonic Grotesk",
      subfamily = "Bold",
      weight = 700,
      italic = false
    )
    val parsedTtf = OpenTypeFontParser.parseBytes(ttfBytes, "fallback.ttf")
    assertTrue(parsedTtf.isSuccess)
    val ttfMeta = parsedTtf.getOrThrow()
    assertEquals("TTF", ttfMeta.formatType)
    assertEquals("Sonic Grotesk", ttfMeta.familyName)
    assertEquals("Bold", ttfMeta.subfamilyName)
    assertTrue(ttfMeta.supportedWeights.contains(700))
    assertFalse(ttfMeta.supportsItalic)

    val otfBytes = buildSyntheticSfnt(
      isOtf = true,
      family = "Neon Display",
      subfamily = "Italic",
      weight = 500,
      italic = true
    )
    val parsedOtf = OpenTypeFontParser.parseBytes(otfBytes, "neon.otf")
    assertTrue(parsedOtf.isSuccess)
    val otfMeta = parsedOtf.getOrThrow()
    assertEquals("OTF", otfMeta.formatType)
    assertEquals("Neon Display", otfMeta.familyName)
    assertTrue(otfMeta.supportsItalic)

    // Reject WOFF webfont magic header
    val woffBytes = ByteArray(64).apply {
      this[0] = 'w'.code.toByte()
      this[1] = 'O'.code.toByte()
      this[2] = 'F'.code.toByte()
      this[3] = 'F'.code.toByte()
    }
    assertTrue(OpenTypeFontParser.parseBytes(woffBytes).isFailure)

    // Reject TTC font collection header
    val ttcBytes = ByteArray(64).apply {
      this[0] = 't'.code.toByte()
      this[1] = 't'.code.toByte()
      this[2] = 'c'.code.toByte()
      this[3] = 'f'.code.toByte()
    }
    assertTrue(OpenTypeFontParser.parseBytes(ttcBytes).isFailure)

    // Reject tiny/corrupted files
    assertTrue(OpenTypeFontParser.parseBytes(ByteArray(10)).isFailure)
  }

  @Test
  fun fontEngine_deduplicatesBySha256AndReplacesUsageOnDelete() = runBlocking {
    val fontEngine = FontEngine(context, db.customFontDao())
    val themeManager = (context as SonicDialerApplication).container.themeManager
    val fontFile = File(tempWorkDir, "sonic_display.ttf").apply {
      writeBytes(buildSyntheticSfnt(isOtf = false, family = "Sonic Display", subfamily = "SemiBold", weight = 600, italic = false))
    }

    val firstImport = fontEngine.importFromFile(fontFile, "sonic_display.ttf").getOrThrow()
    assertFalse(firstImport.wasDuplicate)
    val importedId = firstImport.record.fontId
    assertTrue(fontEngine.getFontFile(firstImport.record).exists())

    // Importing identical bytes again with a different name deduplicates via SHA-256
    val dupFile = File(tempWorkDir, "duplicate_copy.ttf").apply { writeBytes(fontFile.readBytes()) }
    val secondImport = fontEngine.importFromFile(dupFile, "duplicate_copy.ttf").getOrThrow()
    assertTrue(secondImport.wasDuplicate)
    assertEquals(importedId, secondImport.record.fontId)

    // Assign custom font to Caller Name & Dialpad Numbers on ThemeManager
    val themedWithFont = SonicThemePresets.LIQUID_GLASS.copy(
      isBuiltIn = false,
      elementTypography = mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(elementId = TextElementId.CALLER_NAME, fontId = importedId),
        TextElementId.DIALPAD_NUMBERS to ElementTypographyConfig(elementId = TextElementId.DIALPAD_NUMBERS, fontId = importedId)
      )
    )
    themeManager.applyTheme(themedWithFont, recordHistory = false)
    assertEquals(2, fontEngine.findWhereFontIsUsed(importedId, themeManager.activeTheme.value).size)

    // Safe delete swaps both elements to builtin fallback
    val replacedCount = fontEngine.deleteFontSafely(
      fontId = importedId,
      replacementFontId = "builtin:SPACE_GROTESK",
      themeManager = themeManager
    )
    assertEquals(2, replacedCount)
    assertEquals(
      "builtin:SPACE_GROTESK",
      themeManager.activeTheme.value.resolveTextStyle(TextElementId.CALLER_NAME).fontId
    )
    assertFalse(fontEngine.getFontFile(firstImport.record).exists())
  }

  @Test
  fun schemaV4SerializerAndMigration3To4_roundTripAllNewStudioStructures() {
    assertEquals(3, SonicDatabase.MIGRATION_3_4.startVersion)
    assertEquals(4, SonicDatabase.MIGRATION_3_4.endVersion)

    val richTheme = SonicThemePresets.LIQUID_GLASS.copy(
      id = "v4_full_studio",
      name = "Studio V4 Check",
      isBuiltIn = false,
      typographyPreset = TypographyPresetId.MODERN,
      elementTypography = mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(
          elementId = TextElementId.CALLER_NAME,
          fontId = "font_abc123",
          sizeSp = 30f,
          weight = 700,
          letterSpacingSp = 0.04f,
          transform = TextTransformMode.UPPERCASE,
          shadowEnabled = true,
          shadowRadiusDp = 4f
        )
      ),
      dialPadDesign = DialPadDesignConfig(
        keyShape = DialpadShapeStyle.PILL,
        keyWidthDp = 92,
        keyHeightDp = 62,
        keySpacingDp = 12,
        wallpaperPlacement = DialPadWallpaperPlacement.DIALPAD_ONLY,
        amoledDarken = 0.35f
      ),
      incomingPresentation = IncomingCallPresentationConfig(
        activeMode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
        dynamicIsland = IncomingModeProfile(
          mode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
          cornerRadiusDp = 30,
          privacyHideNumber = true
        )
      ),
      appAppearance = AppAppearanceConfig(
        presetId = AppAppearancePresetId.MODERN,
        colorPalette = AppColorPaletteConfig(
          overrideActive = true,
          primaryArgb = 0xFF00E676L,
          bottomNavArgb = 0xFF09121DL
        ),
        homeLayout = HomeScreenLayoutConfig(
          defaultOpeningTab = HomeDefaultTab.CONTACTS,
          navStyle = "FLOATING_PILL"
        ),
        logoBranding = AppLogoBrandingConfig(
          presetId = "emerald_pulse",
          brandTitle = "SONIC PRO",
          brandTagline = "Precision Dialing"
        )
      ),
      visualElements = mapOf(
        VisualElementId.ACCEPT_BUTTON to VisualElementConfig(
          id = VisualElementId.ACCEPT_BUTTON,
          xDp = -64f,
          yDp = 120f,
          widthDp = 82f,
          heightDp = 82f,
          zIndex = 3
        )
      ),
      timelineAnimations = mapOf(
        AnimationEventTarget.INCOMING_CALL to TimelineAnimationConfig(
          id = "anim_incoming_custom",
          name = "Hero Bounce",
          targetEvent = AnimationEventTarget.INCOMING_CALL,
          durationMs = 520,
          curve = AnimationCurveType.SPRING_OVERSHOOT,
          keyframes = listOf(
            KeyframePoint(fraction = 0f, offsetYDp = 80f, scaleX = 0.8f, alpha = 0f),
            KeyframePoint(fraction = 1f, offsetYDp = 0f, scaleX = 1f, alpha = 1f)
          )
        )
      )
    )

    val json = ThemeJsonSerializer.toJson(richTheme)
    val decoded = ThemeJsonSerializer.fromJson(json).getOrThrow()
    assertEquals(SonicThemeConfig.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
    assertEquals(TypographyPresetId.MODERN, decoded.typographyPreset)
    assertEquals("font_abc123", decoded.resolveTextStyle(TextElementId.CALLER_NAME).fontId)
    assertEquals(TextTransformMode.UPPERCASE, decoded.resolveTextStyle(TextElementId.CALLER_NAME).transform)
    assertEquals(DialpadShapeStyle.PILL, decoded.dialPadDesign.keyShape)
    assertEquals(DialPadWallpaperPlacement.DIALPAD_ONLY, decoded.dialPadDesign.wallpaperPlacement)
    assertEquals(IncomingCallDisplayMode.DYNAMIC_ISLAND, decoded.incomingPresentation.activeMode)
    assertTrue(decoded.incomingPresentation.dynamicIsland.privacyHideNumber)
    assertEquals(HomeDefaultTab.CONTACTS, decoded.appAppearance.homeLayout.defaultOpeningTab)
    assertEquals("FLOATING_PILL", decoded.appAppearance.homeLayout.navStyle)
    assertEquals("SONIC PRO", decoded.appAppearance.logoBranding.brandTitle)
    assertEquals(-64f, decoded.resolveVisualElement(VisualElementId.ACCEPT_BUTTON).xDp, 0.01f)
    assertEquals(520, decoded.timelineAnimations[AnimationEventTarget.INCOMING_CALL]?.durationMs)
  }

  @Test
  fun mathEngines_colorMatrixContrastTimelineKeyframesAndCenterGridSnap_areAccurate() {
    val grayscale = ColorMatrixMath.buildAdjustMatrix(brightness = 0f, contrast = 1f, saturation = 0f)
    assertEquals(20, grayscale.size)
    assertEquals(0.213f, grayscale[0], 0.001f)
    assertEquals(0.715f, grayscale[1], 0.001f)
    assertEquals(0.072f, grayscale[2], 0.001f)
    assertEquals(1f, grayscale[18], 0.001f)

    assertTrue(ColorContrastMath.contrastRatio(0xFFFFFFFFL, 0xFF000000L) >= 20f)
    assertTrue(ColorContrastMath.contrastRatio(0xFF777777L, 0xFF777777L) <= 1.05f)

    val anim = TimelineAnimationConfig(
      id = "anim_test",
      name = "Test Linear",
      targetEvent = AnimationEventTarget.ANSWER_CALL,
      curve = AnimationCurveType.LINEAR,
      keyframes = listOf(
        KeyframePoint(fraction = 0f, offsetYDp = 100f, scaleX = 0.5f, alpha = 0f),
        KeyframePoint(fraction = 1f, offsetYDp = 0f, scaleX = 1.5f, alpha = 1f)
      )
    )
    val mid = TimelineKeyframeMath.evaluateAt(anim, 0.5f)
    assertEquals(50f, mid.offsetYDp, 0.01f)
    assertEquals(1.0f, mid.scaleX, 0.01f)
    assertEquals(0.5f, mid.alpha, 0.01f)

    val centerSnap = PositionGridMath.snapWithCenterGuide(valueDp = 4f, snapEnabled = true, stepDp = 8f, centerThresholdDp = 6f)
    assertEquals(0f, centerSnap.snappedDp, 0.001f)
    assertTrue(centerSnap.snappedToCenter)

    val gridSnap = PositionGridMath.snapWithCenterGuide(valueDp = 19f, snapEnabled = true, stepDp = 8f, centerThresholdDp = 6f)
    assertEquals(16f, gridSnap.snappedDp, 0.001f)
    assertFalse(gridSnap.snappedToCenter)
  }

  @Test
  fun versionHistoryManager_recordsDiffsValidatesAssetsAndRollsBackCleanly() = runBlocking {
    val versionManager = VersionHistoryManager(context, db.customizationVersionDao())
    val themeManager = (context as SonicDialerApplication).container.themeManager

    val baseTheme = SonicThemePresets.LIQUID_GLASS.copy(
      id = "v1_base",
      name = "Base V1",
      isBuiltIn = false,
      primaryColorArgb = 0xFF32D74BL
    )
    val missingWallpaperPath = File(tempWorkDir, "deleted_wallpaper.jpg").absolutePath
    val editedTheme = baseTheme.copy(
      name = "Edited V2",
      primaryColorArgb = 0xFFFF453AL,
      typographyPreset = TypographyPresetId.BOLD,
      dialPadDesign = baseTheme.dialPadDesign.copy(
        wallpaper = ImageTransformConfig(imagePath = missingWallpaperPath)
      )
    )

    themeManager.applyTheme(editedTheme, recordHistory = false)

    val id1 = versionManager.recordVersion(
      theme = baseTheme,
      category = "Manual",
      label = "Base Checkpoint"
    )
    val id2 = versionManager.recordVersion(
      theme = editedTheme,
      category = "Studio",
      label = "Edited Checkpoint",
      previousTheme = baseTheme
    )

    val recent = versionManager.getRecentVersions()
    assertEquals(2, recent.size)
    assertEquals(2, recent[0].versionNumber)
    assertTrue(recent[0].isActiveSnapshot)
    assertTrue(recent[0].changedFieldsSummary.contains("Colors/Glass"))
    assertTrue(recent[0].changedFieldsSummary.contains("Typography"))

    // Active snapshot cannot be deleted; inactive snapshot can
    assertFalse(versionManager.deleteSnapshot(id2))

    // Diff detects changed sections between v1 and v2
    val diffs = versionManager.compareVersions(older = recent[1], newer = recent[0])
    assertTrue(diffs.first { it.section == "Theme & Colors" }.changed)
    assertTrue(diffs.first { it.section == "Typography & Fonts" }.changed)

    // Flag missing wallpaper asset on v2
    val missingOnV2 = versionManager.validateSnapshotAssets(recent[0])
    assertEquals(listOf(missingWallpaperPath), missingOnV2)

    // Rollback to v1 restores primaryColorArgb on ThemeManager
    val rollbackRes = versionManager.rollbackToVersion(id1, themeManager).getOrThrow()
    assertEquals(0xFF32D74BL, rollbackRes.restoredTheme.primaryColorArgb)
    assertEquals(0xFF32D74BL, themeManager.activeTheme.value.primaryColorArgb)

    // Rollback to v2 safely strips missing wallpaper path and reports warning
    val rollbackV2 = versionManager.rollbackToVersion(id2, themeManager).getOrThrow()
    assertTrue(rollbackV2.missingAssets.contains(missingWallpaperPath))
    assertNotNull(rollbackV2.warningMessage)
    assertEquals(null, rollbackV2.restoredTheme.dialPadDesign.wallpaper)
  }

  @Test
  fun marketplaceInstallManager_appliesPartialSlicesAndBlocksUnsafeOrTamperedPackages() = runBlocking {
    val manager = MarketplaceInstallManager(context, db.marketplacePackageDao())
    val baseTheme = SonicThemePresets.AMOLED_BLACK.copy(
      id = "base_amoled",
      isBuiltIn = false,
      backgroundColorArgb = 0xFF000000L,
      typographyPreset = TypographyPresetId.CLASSIC,
      incomingPresentation = IncomingCallPresentationConfig(activeMode = IncomingCallDisplayMode.DYNAMIC_ISLAND)
    )

    // 1) Partial component slice (DIAL_PAD_DESIGN) must not clobber background/typography/incoming mode
    val dialPadSlicePkg = MarketplacePackageEntity(
      packageId = "comp_dialpad_test",
      packageType = MarketplaceItemType.INDIVIDUAL_COMPONENT.name,
      category = MarketplaceCategory.MINIMAL.name,
      title = "Sleek Pill Keys",
      author = "Sonic Team",
      payloadJson = """{"sliceTarget":"DIAL_PAD_DESIGN","dialPadDesign":{"keyShape":"PILL","keyHeightDp":66,"amoledDarken":0.4}}""",
      assetFilesJson = ComponentSliceTarget.DIAL_PAD_DESIGN.name
    )
    val afterDialSlice = manager.applyPackagePartialOrFull(dialPadSlicePkg, baseTheme).getOrThrow()
    assertEquals(DialpadShapeStyle.PILL, afterDialSlice.dialPadDesign.keyShape)
    assertEquals(66, afterDialSlice.dialPadDesign.keyHeightDp)
    assertEquals(0xFF000000L, afterDialSlice.backgroundColorArgb)
    assertEquals(TypographyPresetId.CLASSIC, afterDialSlice.typographyPreset)
    assertEquals(IncomingCallDisplayMode.DYNAMIC_ISLAND, afterDialSlice.incomingPresentation.activeMode)

    // 2) Button style slice updates call/decline colors without altering dialPadDesign
    val buttonSlicePkg = MarketplacePackageEntity(
      packageId = "comp_btn_test",
      packageType = MarketplaceItemType.INDIVIDUAL_COMPONENT.name,
      category = MarketplaceCategory.NEON.name,
      title = "Cyber Buttons",
      author = "Sonic Team",
      payloadJson = """{"sliceTarget":"BUTTON_STYLE","acceptColor":"#00FFAA","declineColor":"#FF1744","shape":"SQUIRCLE"}""",
      assetFilesJson = ComponentSliceTarget.BUTTON_STYLE.name
    )
    val afterBtnSlice = manager.applyPackagePartialOrFull(buttonSlicePkg, afterDialSlice).getOrThrow()
    assertEquals(0xFF00FFAAL, afterBtnSlice.callButtonColorArgb)
    assertEquals(0xFFFF1744L, afterBtnSlice.declineButtonColorArgb)
    assertEquals(DialpadShapeStyle.PILL, afterBtnSlice.dialPadDesign.keyShape)

    // 3) SHA-256 verification blocks tampered checksums
    val validItem = MarketplaceCatalogItem(
      packageId = "curated_safe_1",
      title = "Verified Dial Pack",
      author = "Sonic",
      itemType = MarketplaceItemType.INDIVIDUAL_COMPONENT,
      category = MarketplaceCategory.MINIMAL,
      versionCode = 1,
      versionLabel = "1.0",
      description = "Verified test slice",
      expectedSha256 = "0000000000000000000000000000000000000000000000000000000000000000",
      payloadJson = dialPadSlicePkg.payloadJson,
      sliceTarget = ComponentSliceTarget.DIAL_PAD_DESIGN
    )
    val mismatchRes = manager.downloadAndVerifyPackage(validItem)
    assertTrue(mismatchRes.isFailure)
    assertTrue(mismatchRes.exceptionOrNull() is SecurityException)

    // 4) Non-HTTPS download URL is blocked
    val httpItem = validItem.copy(
      expectedSha256 = "",
      downloadUrl = "http://insecure.example.com/theme.json"
    )
    val httpRes = manager.downloadAndVerifyPackage(httpItem)
    assertTrue(httpRes.isFailure)
    assertTrue(httpRes.exceptionOrNull() is SecurityException)

    // 5) Executable payload keywords rejected
    assertFalse(MarketplaceInstallManager.isPayloadSafe("""{"script":"dexClassLoader","eval":"bad"}"""))
    assertTrue(MarketplaceInstallManager.isPayloadSafe(dialPadSlicePkg.payloadJson))

    // 6) Valid payload installs and verifies actual SHA-256 into Room
    val correctSha = MarketplaceInstallManager.sha256Hex(dialPadSlicePkg.payloadJson.toByteArray(StandardCharsets.UTF_8))
    val installed = manager.downloadAndVerifyPackage(validItem.copy(expectedSha256 = correctSha)).getOrThrow()
    assertEquals(correctSha, installed.sha256)
    assertNotNull(db.marketplacePackageDao().findById("curated_safe_1"))
  }

  @Test
  fun workspacePackageManager_exportsPrivateArchiveBlocksZipSlipAndAppliesSelectiveMerge() = runBlocking {
    val fontEngine = FontEngine(context, db.customFontDao())
    val themeManager = (context as SonicDialerApplication).container.themeManager
    val versionHistory = VersionHistoryManager(context, db.customizationVersionDao())
    val workspaceManager = WorkspacePackageManager(context, db.workspaceRecordDao())

    // Import synthetic font and create valid minimal PNG wallpaper so real binary verification succeeds
    val fontSrc = File(tempWorkDir, "ws_font.ttf").apply {
      writeBytes(buildSyntheticSfnt(isOtf = false, family = "Workspace Sans", subfamily = "Regular", weight = 400, italic = false))
    }
    val importedFont = fontEngine.importFromFile(fontSrc, "ws_font.ttf").getOrThrow().record

    val pngWallpaper = File(tempWorkDir, "ws_wall.png").apply {
      writeBytes(
        byteArrayOf(
          0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
          0x0D, 0x0A, 0x1A, 0x0A,
          0x00, 0x00, 0x00, 0x0D, 'I'.code.toByte(), 'H'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte()
        )
      )
    }

    val exportedTheme = SonicThemePresets.LIQUID_GLASS.copy(
      id = "ws_source_theme",
      name = "Portable Cyber",
      isBuiltIn = false,
      primaryColorArgb = 0xFF64D2FFL,
      dialPadDesign = DialPadDesignConfig(keyShape = DialpadShapeStyle.PILL, keyHeightDp = 64),
      elementTypography = mapOf(
        TextElementId.CALLER_NAME to ElementTypographyConfig(
          elementId = TextElementId.CALLER_NAME,
          fontId = importedFont.fontId,
          sizeSp = 28f
        )
      ),
      globalBgImage = ImageTransformConfig(imagePath = pngWallpaper.absolutePath)
    )

    val record = workspaceManager.exportWorkspaceArchive(
      title = "Portable Cyber Setup",
      currentTheme = exportedTheme,
      customFonts = listOf(importedFont),
      fontEngine = fontEngine,
      installedPackages = emptyList(),
      sourceScreenWidthDp = 360,
      sourceScreenHeightDp = 800,
      sourceDensityDpi = 420
    ).getOrThrow()

    val archiveFile = File(record.archiveFilePath)
    assertTrue(archiveFile.exists())
    assertTrue(archiveFile.name.endsWith(".sonicworkspace"))

    // Verify ZIP entries contain only theme/asset data and zero PII/contacts/secrets
    ZipFile(archiveFile).use { zip ->
      val entryNames = zip.entries().toList().map { it.name }
      assertTrue(entryNames.contains("manifest.json"))
      assertTrue(entryNames.contains("themes/active_theme.json"))
      assertTrue(entryNames.any { it.startsWith("fonts/") })
      assertTrue(entryNames.any { it.startsWith("wallpapers/") })
      assertFalse(entryNames.any { it.contains("contacts", ignoreCase = true) || it.contains("recording", ignoreCase = true) })

      val manifestText = zip.getInputStream(zip.getEntry("manifest.json")).bufferedReader().readText()
      val manifestObj = org.json.JSONObject(manifestText)
      assertTrue(manifestObj.optBoolean("privacyVerified", false))
      assertFalse(manifestText.contains("GEMINI_API_KEY"))
      val remappedTheme = ThemeJsonSerializer.fromJson(manifestObj.getString("themeJson")).getOrThrow()
      assertTrue(remappedTheme.globalBgImage?.imagePath?.startsWith(WorkspacePackageManager.ARCHIVE_URI_PREFIX) == true)
    }

    // Inspect archive
    val preview = workspaceManager.inspectWorkspaceFile(archiveFile).getOrThrow()
    assertEquals("Portable Cyber Setup", preview.title)
    assertEquals(1, preview.fontRefs.size)
    assertTrue(preview.checksumsVerified >= 2)
    assertTrue(preview.warnings.isEmpty())

    // Cross-device metric scaling scales coordinates/sizes proportionally
    val scaled = WorkspacePackageManager.scaleVisualElementsForTargetMetrics(
      elements = mapOf(
        VisualElementId.ACCEPT_BUTTON to VisualElementConfig(
          id = VisualElementId.ACCEPT_BUTTON,
          xDp = 100f,
          yDp = 200f,
          widthDp = 80f,
          heightDp = 80f
        )
      ),
      srcWidthDp = 360,
      srcHeightDp = 800,
      dstWidthDp = 450,
      dstHeightDp = 1000
    )
    assertEquals(125f, scaled[VisualElementId.ACCEPT_BUTTON]!!.xDp, 0.1f)
    assertEquals(250f, scaled[VisualElementId.ACCEPT_BUTTON]!!.yDp, 0.1f)
    assertEquals(100f, scaled[VisualElementId.ACCEPT_BUTTON]!!.widthDp, 0.1f)

    // Selective merge: import theme colors only while keeping current dialPadDesign (CIRCLE)
    val currentTheme = SonicThemePresets.AMOLED_BLACK.copy(
      id = "current_local",
      isBuiltIn = false,
      primaryColorArgb = 0xFFFF0000L,
      dialPadDesign = DialPadDesignConfig(keyShape = DialpadShapeStyle.CIRCLE, keyHeightDp = 54)
    )
    themeManager.applyTheme(currentTheme, recordHistory = false)

    val merged = workspaceManager.applyWorkspaceImport(
      preview = preview,
      currentTheme = currentTheme,
      customFonts = listOf(importedFont),
      fontEngine = fontEngine,
      installedPackages = emptyList(),
      themeManager = themeManager,
      versionHistory = versionHistory,
      mode = WorkspaceImportMode.SELECTIVE_MERGE,
      options = SelectiveMergeOptions(
        includeThemeColors = true,
        includeDialPad = false,
        includeFonts = true,
        includeWallpapers = true,
        conflictPolicy = WorkspaceConflictPolicy.REPLACE_WITH_IMPORT
      ),
      targetScreenWidthDp = 360,
      targetScreenHeightDp = 800,
      targetDensityDpi = 420
    ).getOrThrow()

    assertEquals(0xFF64D2FFL, merged.primaryColorArgb)
    assertEquals(DialpadShapeStyle.CIRCLE, merged.dialPadDesign.keyShape)
    assertEquals(54, merged.dialPadDesign.keyHeightDp)
    // Verify pre-import VersionHistory backup was recorded automatically
    val versions = versionHistory.getRecentVersions()
    assertTrue(versions.any { it.category == "Pre-Workspace" })

    // Zip-slip path traversal archive MUST throw SecurityException
    val zipSlipFile = File(tempWorkDir, "evil_zipslip.sonicworkspace")
    ZipOutputStream(FileOutputStream(zipSlipFile)).use { zos ->
      zos.putNextEntry(ZipEntry("../../evil.txt"))
      zos.write("pwnd".toByteArray())
      zos.closeEntry()
    }
    val slipResult = workspaceManager.inspectWorkspaceFile(zipSlipFile)
    assertTrue(slipResult.isFailure)
    assertTrue(slipResult.exceptionOrNull() is SecurityException)

    // Executable .dex inside workspace archive MUST throw SecurityException
    val dexArchive = File(tempWorkDir, "evil_dex.sonicworkspace")
    ZipOutputStream(FileOutputStream(dexArchive)).use { zos ->
      zos.putNextEntry(ZipEntry("classes.dex"))
      zos.write(byteArrayOf(0x64, 0x65, 0x78, 0x0A))
      zos.closeEntry()
    }
    val dexResult = workspaceManager.inspectWorkspaceFile(dexArchive)
    assertTrue(dexResult.isFailure)
    assertTrue(dexResult.exceptionOrNull() is SecurityException)
    assertNotEquals("evil", dexResult.exceptionOrNull()?.message)
  }

  @Test
  fun remoteThemeRepository_normalizesGithubBlobUrlToRaw() {
    assertEquals(
      "https://raw.githubusercontent.com/yazzr-user/sonic-themes/main/catalogue.json",
      com.example.sonicdialer.theme.RemoteThemeRepository.normalizeCatalogueUrl(
        "https://github.com/yazzr-user/sonic-themes/blob/main/catalogue.json"
      )
    )
    assertEquals(
      "https://raw.githubusercontent.com/yazzr-user/sonic-themes/main/catalogue.json",
      com.example.sonicdialer.theme.RemoteThemeRepository.normalizeCatalogueUrl(
        "https://raw.githubusercontent.com/yazzr-user/sonic-themes/main/catalogue.json"
      )
    )
  }

  @Test
  fun incomingCallVolumeButtons_silenceRingerWithoutAnsweringOrRejecting() {
    val controller = com.example.sonicdialer.telecom.PhysicalButtonController()
    val settings = com.example.sonicdialer.data.model.SonicSettings(
      physicalButtonsEnabled = false,
      silenceRingerOnButtonPress = true
    )
    val triggered = mutableListOf<com.example.sonicdialer.telecom.PhysicalButtonEventResult>()

    assertTrue(
      controller.handleKeyEvent(
        keyCode = android.view.KeyEvent.KEYCODE_VOLUME_UP,
        action = android.view.KeyEvent.ACTION_DOWN,
        repeatCount = 0,
        hasActiveCalls = true,
        isIncomingRinging = true,
        settings = settings
      ) { triggered.add(it) }
    )
    controller.handleKeyEvent(
      keyCode = android.view.KeyEvent.KEYCODE_VOLUME_UP,
      action = android.view.KeyEvent.ACTION_UP,
      repeatCount = 0,
      hasActiveCalls = true,
      isIncomingRinging = true,
      settings = settings
    ) { triggered.add(it) }

    assertTrue(
      controller.handleKeyEvent(
        keyCode = android.view.KeyEvent.KEYCODE_VOLUME_DOWN,
        action = android.view.KeyEvent.ACTION_DOWN,
        repeatCount = 0,
        hasActiveCalls = true,
        isIncomingRinging = true,
        settings = settings
      ) { triggered.add(it) }
    )
    controller.handleKeyEvent(
      keyCode = android.view.KeyEvent.KEYCODE_VOLUME_DOWN,
      action = android.view.KeyEvent.ACTION_UP,
      repeatCount = 0,
      hasActiveCalls = true,
      isIncomingRinging = true,
      settings = settings
    ) { triggered.add(it) }

    assertEquals(2, triggered.size)
    assertTrue(triggered.all { it.action == com.example.sonicdialer.data.model.PhysicalButtonAction.SILENCE_RINGER })
    assertFalse(com.example.sonicdialer.data.model.PhysicalButton.POWER.isSupportedByAndroid)
  }

  /**
   * Builds a standards-compliant minimal sfnt (TTF or OTF) binary for unit & Robolectric tests.
   */
  private fun buildSyntheticSfnt(
    isOtf: Boolean,
    family: String,
    subfamily: String,
    weight: Int,
    italic: Boolean
  ): ByteArray {
    fun u16(v: Int): ByteArray = byteArrayOf(((v shr 8) and 0xFF).toByte(), (v and 0xFF).toByte())
    fun u32(v: Long): ByteArray = byteArrayOf(
      ((v shr 24) and 0xFF).toByte(),
      ((v shr 16) and 0xFF).toByte(),
      ((v shr 8) and 0xFF).toByte(),
      (v and 0xFF).toByte()
    )

    // Build 'head' table (54 bytes, macStyle at offset 44)
    val headTable = ByteArray(54).apply {
      val macStyle = (if (weight >= 650) 1 else 0) or (if (italic) 2 else 0)
      this[44] = ((macStyle shr 8) and 0xFF).toByte()
      this[45] = (macStyle and 0xFF).toByte()
    }

    // Build 'OS/2' table (68 bytes, usWeightClass at offset 4, fsSelection at offset 62)
    val os2Table = ByteArray(68).apply {
      this[4] = ((weight shr 8) and 0xFF).toByte()
      this[5] = (weight and 0xFF).toByte()
      val fs = (if (italic) 0x0001 else 0) or (if (weight >= 650) 0x0020 else 0)
      this[62] = ((fs shr 8) and 0xFF).toByte()
      this[63] = (fs and 0xFF).toByte()
    }

    // Build 'name' table with Windows Unicode UTF-16BE records for NameID 1, 2, 4, 16, 17
    val records = listOf(
      1 to family,
      2 to subfamily,
      4 to "$family $subfamily".trim(),
      16 to family,
      17 to subfamily
    )
    val stringStorage = ByteArrayOutputStream()
    val recHeader = ByteArrayOutputStream()
    records.forEach { (nameId, text) ->
      val encoded = text.toByteArray(StandardCharsets.UTF_16BE)
      val offset = stringStorage.size()
      stringStorage.write(encoded)
      recHeader.write(u16(3)) // platformID = Windows
      recHeader.write(u16(1)) // encodingID = Unicode BMP
      recHeader.write(u16(0x0409)) // English US
      recHeader.write(u16(nameId))
      recHeader.write(u16(encoded.size))
      recHeader.write(u16(offset))
    }
    val stringOffset = 6 + records.size * 12
    val nameTable = ByteArrayOutputStream().apply {
      write(u16(0)) // format 0
      write(u16(records.size))
      write(u16(stringOffset))
      write(recHeader.toByteArray())
      write(stringStorage.toByteArray())
    }.toByteArray()

    // Dummy outline table ('CFF ' for OTF, 'glyf' for TTF)
    val outlineTag = if (isOtf) "CFF " else "glyf"
    val outlineTable = ByteArray(16) { 0x01 }

    val tables = listOf(
      "OS/2" to os2Table,
      outlineTag to outlineTable,
      "head" to headTable,
      "name" to nameTable
    )

    val numTables = tables.size
    var currentOffset = 12 + numTables * 16
    val dirStream = ByteArrayOutputStream()
    val dataStream = ByteArrayOutputStream()
    tables.forEach { (tag, payload) ->
      dirStream.write(tag.toByteArray(StandardCharsets.US_ASCII))
      dirStream.write(u32(0L)) // checkSum
      dirStream.write(u32(currentOffset.toLong()))
      dirStream.write(u32(payload.size.toLong()))
      dataStream.write(payload)
      currentOffset += payload.size
    }

    val sfntVersion = if (isOtf) 0x4F54544FL else 0x00010000L
    return ByteArrayOutputStream().apply {
      write(u32(sfntVersion))
      write(u16(numTables))
      write(u16(64)) // searchRange
      write(u16(2))  // entrySelector
      write(u16(0))  // rangeShift
      write(dirStream.toByteArray())
      write(dataStream.toByteArray())
    }.toByteArray()
  }
}
