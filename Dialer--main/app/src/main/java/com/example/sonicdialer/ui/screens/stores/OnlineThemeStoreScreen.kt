package com.example.sonicdialer.ui.screens.stores

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.local.MarketplacePackageEntity
import com.example.sonicdialer.theme.MarketplaceCatalogItem
import com.example.sonicdialer.theme.MarketplaceCategory
import com.example.sonicdialer.theme.MarketplaceInstallManager
import com.example.sonicdialer.theme.MarketplaceItemType
import com.example.sonicdialer.theme.RemoteThemeCatalogueItem
import com.example.sonicdialer.theme.RemoteThemeRepository
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.TypographyPresetId
import com.example.sonicdialer.theme.TypographyPresets
import com.example.ui.theme.LocalSonicColors

private val REMIX_ACCENTS = listOf(
  0xFF32D74BL, 0xFF64D2FFL, 0xFF00F0FFL, 0xFFFF2A85L,
  0xFFFFB000L, 0xFFC084FCL, 0xFF10B981L, 0xFFFF453AL
)

private val REMIX_BACKGROUNDS = listOf(
  0xFF000000L, 0xFF040811L, 0xFF0D1016L, 0xFF120C05L, 0xFFEBF2FAL
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnlineThemeStoreScreen(
  activeTheme: SonicThemeConfig,
  savedThemes: List<SonicThemeConfig>,
  remoteThemes: List<RemoteThemeCatalogueItem>,
  remoteUrl: String,
  isLoading: Boolean,
  statusMessage: String?,
  onRemoteUrlChange: (String) -> Unit,
  onFetchRemoteThemes: (String) -> Unit,
  onApplyAndSaveTheme: (SonicThemeConfig) -> Unit,
  onImportExternalJson: (String, String) -> Result<SonicThemeConfig>,
  onDeleteSavedTheme: (String) -> Unit,
  onClearRemoteCache: () -> Unit,
  onBack: () -> Unit,
  installedPackages: List<MarketplacePackageEntity> = emptyList(),
  downloadProgress: Map<String, Float> = emptyMap(),
  onInstallMarketplaceItem: (MarketplaceCatalogItem) -> Unit = { item ->
    RemoteThemeRepository.CURATED_SHOWCASE_THEMES.firstOrNull { it.id == item.packageId }?.let {
      onApplyAndSaveTheme(it.config)
    }
  },
  onUninstallMarketplacePackage: (String) -> Unit = {},
  onOpenVersionHistory: () -> Unit = {}
) {
  BackHandler(onBack = onBack)
  val sonic = LocalSonicColors.current
  val colors = MaterialTheme.colorScheme

  var urlInput by remember(remoteUrl) { mutableStateOf(remoteUrl) }
  var searchQuery by remember { mutableStateOf("") }
  var selectedTypeFilter by remember { mutableStateOf<MarketplaceItemType?>(null) }
  var selectedCategoryFilter by remember { mutableStateOf<MarketplaceCategory?>(null) }

  var sandboxItem by remember { mutableStateOf<MarketplaceCatalogItem?>(null) }
  var sandboxSampleIndex by remember { mutableStateOf(0) }
  var sandboxViewMode by remember { mutableStateOf("INCOMING") }
  var sandboxCompareBefore by remember { mutableStateOf(false) }

  var remixBaseTheme by remember { mutableStateOf<SonicThemeConfig?>(null) }
  var remixName by remember { mutableStateOf("") }
  var remixAccentArgb by remember { mutableLongStateOf(0xFF64D2FFL) }
  var remixBgArgb by remember { mutableLongStateOf(0xFF040811L) }
  var remixCallArgb by remember { mutableLongStateOf(0xFF32D74BL) }
  var remixTypoPreset by remember { mutableStateOf(TypographyPresetId.LIQUID_GLASS) }

  var showImportDialog by remember { mutableStateOf(false) }
  var importName by remember { mutableStateOf("") }
  var importJson by remember { mutableStateOf("") }
  var importFeedback by remember { mutableStateOf<String?>(null) }

  val curatedMarketplace = remember { MarketplaceInstallManager.CURATED_MARKETPLACE_ITEMS }
  val curatedShowcaseLegacy = remember { RemoteThemeRepository.CURATED_SHOWCASE_THEMES }
  val installedIds = remember(installedPackages) { installedPackages.map { it.packageId }.toSet() }

  val filteredCatalog = remember(curatedMarketplace, searchQuery, selectedTypeFilter, selectedCategoryFilter) {
    val q = searchQuery.trim().lowercase()
    curatedMarketplace.filter { item ->
      val typeOk = selectedTypeFilter == null || item.itemType == selectedTypeFilter
      val catOk = selectedCategoryFilter == null || item.category == selectedCategoryFilter
      val textOk = q.isEmpty() ||
        item.title.lowercase().contains(q) ||
        item.author.lowercase().contains(q) ||
        item.description.lowercase().contains(q) ||
        item.category.label.lowercase().contains(q)
      typeOk && catOk && textOk
    }
  }

  fun openSandboxForCatalog(item: MarketplaceCatalogItem) {
    sandboxItem = item
    sandboxCompareBefore = false
  }

  fun openSandboxForRemote(item: RemoteThemeCatalogueItem) {
    val json = com.example.sonicdialer.theme.ThemeJsonSerializer.toJson(item.config)
    sandboxItem = MarketplaceCatalogItem(
      packageId = item.id,
      title = item.name,
      author = item.author,
      itemType = MarketplaceItemType.COMPLETE_THEME,
      category = MarketplaceCategory.LIQUID_GLASS,
      versionCode = item.version,
      versionLabel = "${item.version}.0",
      description = item.description,
      payloadJson = json,
      previewPrimaryArgb = item.config.primaryColorArgb,
      previewBgArgb = item.config.backgroundColorArgb,
      previewAccentArgb = item.config.accentColorArgb,
      isCurated = item.isCuratedBuiltIn
    )
    sandboxCompareBefore = false
  }

  fun openRemix(base: SonicThemeConfig) {
    remixBaseTheme = base
    remixName = "${base.name} Remix".take(36)
    remixAccentArgb = base.accentColorArgb
    remixBgArgb = base.backgroundColorArgb
    remixCallArgb = base.callButtonColorArgb
    remixTypoPreset = base.typographyPreset
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Theme & Component Store", fontWeight = FontWeight.Bold)
            Text(
              "Full themes, partial slices, animation packs & Remix Studio",
              style = MaterialTheme.typography.labelSmall,
              color = colors.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("theme_store_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = onOpenVersionHistory,
            modifier = Modifier.testTag("theme_store_history_btn")
          ) {
            Icon(Icons.Default.History, contentDescription = "Version History")
          }
          IconButton(
            onClick = { showImportDialog = true },
            modifier = Modifier.testTag("theme_store_import_btn")
          ) {
            Icon(Icons.Default.Code, contentDescription = "Import or convert JSON")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = Color.Transparent,
          titleContentColor = colors.onBackground
        )
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      contentPadding = PaddingValues(vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Search & Type + Category Filters
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search themes, motion packs, components...") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("marketplace_search_input")
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(
                selected = selectedTypeFilter == null,
                onClick = { selectedTypeFilter = null },
                label = { Text("All Types") }
              )
            }
            items(MarketplaceItemType.entries) { t ->
              FilterChip(
                selected = selectedTypeFilter == t,
                onClick = { selectedTypeFilter = if (selectedTypeFilter == t) null else t },
                label = { Text(t.label) },
                modifier = Modifier.testTag("marketplace_type_${t.name.lowercase()}")
              )
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(
                selected = selectedCategoryFilter == null,
                onClick = { selectedCategoryFilter = null },
                label = { Text("All Categories") }
              )
            }
            items(MarketplaceCategory.entries) { cat ->
              FilterChip(
                selected = selectedCategoryFilter == cat,
                onClick = { selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat },
                label = { Text(cat.label) },
                modifier = Modifier.testTag("marketplace_cat_${cat.name.lowercase()}")
              )
            }
          }
        }
      }

      // Remote HTTPS Theme Catalogue Card
      item {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = colors.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(22.dp))
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = sonic.callGreen, modifier = Modifier.size(18.dp))
              Text(
                "Remote HTTPS Theme Catalogue (SHA-256 Verified)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
              )
            }
            OutlinedTextField(
              value = urlInput,
              onValueChange = { urlInput = it },
              label = { Text("HTTPS Theme JSON URL") },
              placeholder = { Text("https://example.com/sonic-themes.json") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_store_url_input")
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = {
                  onRemoteUrlChange(urlInput)
                  onFetchRemoteThemes(urlInput)
                },
                enabled = !isLoading,
                modifier = Modifier
                  .weight(1f)
                  .testTag("theme_store_fetch_btn")
              ) {
                if (isLoading) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                } else {
                  Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                }
                Text("Fetch")
              }
              OutlinedButton(
                onClick = { showImportDialog = true },
                modifier = Modifier.testTag("theme_store_convert_json_btn")
              ) {
                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import JSON")
              }
              OutlinedButton(
                onClick = { openRemix(activeTheme) },
                modifier = Modifier.testTag("theme_store_remix_active_btn")
              ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remix")
              }
            }
            if (!statusMessage.isNullOrBlank()) {
              Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.primary
              )
            }
          }
        }
      }

      if (remoteThemes.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              "Downloaded / Cached Online Themes (${remoteThemes.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = colors.onBackground
            )
            TextButton(onClick = onClearRemoteCache) { Text("Clear Cache") }
          }
        }
        items(remoteThemes, key = { "remote_${it.id}_${it.name}" }) { item ->
          ThemeStoreItemCard(
            item = item,
            isActive = activeTheme.id == item.id || activeTheme.name == item.name,
            onPreview = { openSandboxForRemote(item) },
            onRemix = { openRemix(item.config) },
            onApply = { onApplyAndSaveTheme(item.config) }
          )
        }
      }

      item {
        Text(
          "Marketplace Catalog (${filteredCatalog.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = colors.onBackground
        )
      }
      items(filteredCatalog, key = { it.packageId }) { pkg ->
        val progress = downloadProgress[pkg.packageId]
        val isInstalled = installedIds.contains(pkg.packageId)
        MarketplaceCatalogCard(
          item = pkg,
          isInstalled = isInstalled,
          downloadProgress = progress,
          onTrySandbox = { openSandboxForCatalog(pkg) },
          onRemix = if (pkg.itemType == MarketplaceItemType.COMPLETE_THEME) {
            {
              val baseCfg = com.example.sonicdialer.theme.ExternalThemeJsonConverter
                .convertToSonicTheme(pkg.payloadJson, pkg.title).getOrNull() ?: activeTheme
              openRemix(baseCfg)
            }
          } else null,
          onInstall = { onInstallMarketplaceItem(pkg) },
          onUninstall = { onUninstallMarketplacePackage(pkg.packageId) }
        )
      }

      // Curated Showcase fallback quick-themes
      if (selectedTypeFilter == null && selectedCategoryFilter == null && searchQuery.isBlank()) {
        item {
          Text(
            "Curated Showcase (${curatedShowcaseLegacy.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
          )
        }
        items(curatedShowcaseLegacy, key = { "curated_${it.id}" }) { item ->
          ThemeStoreItemCard(
            item = item,
            isActive = activeTheme.name == item.name,
            onPreview = { openSandboxForRemote(item) },
            onRemix = { openRemix(item.config) },
            onApply = { onApplyAndSaveTheme(item.config) }
          )
        }
      }

      if (savedThemes.isNotEmpty()) {
        item {
          Text(
            "Saved Custom & Store Library (${savedThemes.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
          )
        }
        items(savedThemes, key = { "saved_${it.id}" }) { saved ->
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(listOf(Color(saved.primaryColorArgb), Color(saved.accentColorArgb))))
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(saved.name, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                Text(
                  "${saved.sourceLabel} • v${saved.version}",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.onSurfaceVariant
                )
              }
              IconButton(onClick = { openRemix(saved) }) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = "Remix ${saved.name}")
              }
              FilledTonalButton(onClick = { onApplyAndSaveTheme(saved) }) {
                Text(if (activeTheme.id == saved.id) "Active" else "Apply")
              }
              IconButton(onClick = { onDeleteSavedTheme(saved.id) }) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete saved theme", tint = sonic.declineRed)
              }
            }
          }
        }
      }
    }
  }

  // Try Before Apply Interactive Sandbox Dialog
  sandboxItem?.let { item ->
    val context = androidx.compose.ui.platform.LocalContext.current
    val previewCandidate = remember(item.packageId, activeTheme, context) {
      val fakeEntity = MarketplacePackageEntity(
        packageId = item.packageId,
        packageType = item.itemType.name,
        category = item.category.name,
        title = item.title,
        author = item.author,
        payloadJson = item.payloadJson,
        assetFilesJson = item.sliceTarget?.name ?: ""
      )
      val mgr = MarketplaceInstallManager(
        context = context,
        packageDao = object : com.example.sonicdialer.data.local.MarketplacePackageDao {
          override fun observeAll() = kotlinx.coroutines.flow.flowOf(emptyList<MarketplacePackageEntity>())
          override suspend fun findById(packageId: String): MarketplacePackageEntity? = null
          override suspend fun upsert(pkg: MarketplacePackageEntity) {}
          override suspend fun updateState(packageId: String, state: String, updatedAt: Long) {}
          override suspend fun deleteById(packageId: String) {}
        }
      )
      mgr.applyPackagePartialOrFull(fakeEntity, activeTheme).getOrDefault(activeTheme)
    }
    val displayCfg = if (sandboxCompareBefore) activeTheme else previewCandidate
    val contacts = listOf("Aarav Sharma" to "+91 98765 43210", "Priya Nair" to "+91 94441 22019", "Unknown Telemarketer" to "+140 8900 1122")
    val (sampleName, sampleNum) = contacts[sandboxSampleIndex % contacts.size]

    AlertDialog(
      onDismissRequest = { sandboxItem = null },
      title = {
        Column {
          Text("Try Before Apply: ${item.title}")
          Text(
            if (item.itemType == MarketplaceItemType.COMPLETE_THEME) {
              "Full Theme Replacement"
            } else {
              "Partial Slice: ${item.sliceTarget?.label ?: item.itemType.label} (preserves your other settings)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary
          )
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = !sandboxCompareBefore,
              onClick = { sandboxCompareBefore = false },
              label = { Text("Candidate") }
            )
            FilterChip(
              selected = sandboxCompareBefore,
              onClick = { sandboxCompareBefore = true },
              label = { Text("Your Current") }
            )
            FilterChip(
              selected = sandboxViewMode == "DIALPAD",
              onClick = { sandboxViewMode = if (sandboxViewMode == "DIALPAD") "INCOMING" else "DIALPAD" },
              label = { Text(if (sandboxViewMode == "DIALPAD") "Dialpad" else "Incoming") }
            )
          }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(displayCfg.cornerRadiusDp.coerceIn(8, 28).dp))
              .background(
                if (displayCfg.gradientEnabled) {
                  Brush.verticalGradient(listOf(Color(displayCfg.gradientStartArgb), Color(displayCfg.gradientEndArgb)))
                } else {
                  Brush.verticalGradient(listOf(Color(displayCfg.backgroundColorArgb), Color(displayCfg.backgroundColorArgb)))
                }
              )
              .border(1.dp, Color(displayCfg.accentColorArgb).copy(alpha = 0.5f), RoundedCornerShape(displayCfg.cornerRadiusDp.coerceIn(8, 28).dp))
              .padding(14.dp)
          ) {
            if (sandboxViewMode == "INCOMING") {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(displayCfg.dynamicIslandBgArgb)) {
                  Text(
                    "Mode: ${displayCfg.incomingPresentation.activeMode.label}",
                    color = Color(displayCfg.dynamicIslandAccentArgb),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                  )
                }
                Text(sampleName, color = Color(displayCfg.textPrimaryArgb), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(sampleNum, color = Color(displayCfg.textSecondaryArgb), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                  Surface(shape = CircleShape, color = Color(displayCfg.declineButtonColorArgb), modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White) }
                  }
                  Surface(shape = CircleShape, color = Color(displayCfg.callButtonColorArgb), modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Call, contentDescription = null, tint = Color.White) }
                  }
                }
              }
            } else {
              val dp = displayCfg.dialPadDesign
              Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  listOf("1", "2", "3").forEach { d ->
                    Box(
                      modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(dp.keyCornerRadiusDp.coerceIn(6, 22).dp))
                        .background(Color(dp.keyBgColorArgb ?: displayCfg.dialpadButtonColorArgb).copy(alpha = dp.keyAlpha)),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(d, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(dp.numberColorArgb ?: displayCfg.dialpadTextColorArgb))
                    }
                  }
                }
                Surface(
                  shape = RoundedCornerShape(dp.callBtnCornerRadiusDp.coerceIn(8, 28).dp),
                  color = Color(dp.callBtnColorArgb ?: displayCfg.callButtonColorArgb)
                ) {
                  Text("Call $sampleName", color = Color.Black, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
              }
            }
          }

          TextButton(onClick = { sandboxSampleIndex++ }) {
            Text("Switch Sample Caller (${sampleName})")
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onInstallMarketplaceItem(item)
            sandboxItem = null
          },
          modifier = Modifier.testTag("sandbox_apply_btn")
        ) {
          Text("Install & Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { sandboxItem = null }) { Text("Discard") }
      }
    )
  }

  // Theme Remix Studio Dialog
  remixBaseTheme?.let { base ->
    AlertDialog(
      onDismissRequest = { remixBaseTheme = null },
      title = { Text("Theme Remix Studio") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = remixName,
            onValueChange = { remixName = it },
            label = { Text("Remixed Theme Name") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("remix_name_input")
          )
          Text("Accent Color", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            REMIX_ACCENTS.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (remixAccentArgb == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                  .clickable { remixAccentArgb = argb }
              )
            }
          }
          Text("Background Canvas", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            REMIX_BACKGROUNDS.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (remixBgArgb == argb) 2.5.dp else 1.dp, colors.primary, CircleShape)
                  .clickable { remixBgArgb = argb }
              )
            }
          }
          Text("Call Button Tint", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            REMIX_ACCENTS.take(5).forEach { argb ->
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (remixCallArgb == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                  .clickable { remixCallArgb = argb }
              )
            }
          }
          Text("Typography Pairing", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
              TypographyPresetId.LIQUID_GLASS,
              TypographyPresetId.AMOLED,
              TypographyPresetId.MINIMAL,
              TypographyPresetId.MODERN,
              TypographyPresetId.BOLD
            ).forEach { preset ->
              FilterChip(
                selected = remixTypoPreset == preset,
                onClick = { remixTypoPreset = preset },
                label = { Text(preset.label) }
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val isLight = remixBgArgb == 0xFFEBF2FAL
            val remixed = base.copy(
              id = "remix_${System.currentTimeMillis() % 100000}",
              name = remixName.trim().ifBlank { "${base.name} Remix" }.take(36),
              isBuiltIn = false,
              isDark = !isLight,
              primaryColorArgb = remixAccentArgb,
              accentColorArgb = remixAccentArgb,
              backgroundColorArgb = remixBgArgb,
              textPrimaryArgb = if (isLight) 0xFF0E1726L else 0xFFF7FAFFL,
              callButtonColorArgb = remixCallArgb,
              typographyPreset = remixTypoPreset,
              elementTypography = TypographyPresets.build(remixTypoPreset),
              sourceLabel = "Remixed"
            )
            onApplyAndSaveTheme(remixed)
            remixBaseTheme = null
          },
          modifier = Modifier.testTag("remix_save_apply_btn")
        ) {
          Text("Save & Apply Remix")
        }
      },
      dismissButton = {
        TextButton(onClick = { remixBaseTheme = null }) { Text("Cancel") }
      }
    )
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Import / Convert External Theme JSON") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Supports SONIC Theme JSON or external Material/flat color token JSON (max 128 KB).",
            style = MaterialTheme.typography.bodySmall
          )
          OutlinedTextField(
            value = importName,
            onValueChange = { importName = it },
            label = { Text("Optional Theme Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = importJson,
            onValueChange = { importJson = it },
            label = { Text("Paste Theme JSON") },
            minLines = 5,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
          )
          if (!importFeedback.isNullOrBlank()) {
            Text(importFeedback!!, style = MaterialTheme.typography.labelSmall, color = colors.primary)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val res = onImportExternalJson(importJson, importName)
            res.onSuccess {
              importFeedback = "Converted & applied '${it.name}'."
              showImportDialog = false
              importJson = ""
              importName = ""
            }.onFailure { err ->
              importFeedback = err.message ?: "Invalid JSON format."
            }
          }
        ) {
          Text("Convert & Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun MarketplaceCatalogCard(
  item: MarketplaceCatalogItem,
  isInstalled: Boolean,
  downloadProgress: Float?,
  onTrySandbox: () -> Unit,
  onRemix: (() -> Unit)?,
  onInstall: () -> Unit,
  onUninstall: () -> Unit
) {
  val sonic = LocalSonicColors.current
  val colors = MaterialTheme.colorScheme
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, if (isInstalled) sonic.callGreen else sonic.dividerSubtle, RoundedCornerShape(20.dp))
      .testTag("marketplace_card_${item.packageId}")
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              Brush.linearGradient(
                listOf(Color(item.previewBgArgb), Color(item.previewPrimaryArgb), Color(item.previewAccentArgb))
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Palette, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.title, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isInstalled) {
              Icon(Icons.Default.CheckCircle, contentDescription = "Installed", tint = sonic.callGreen, modifier = Modifier.size(16.dp))
            }
          }
          Text(
            "${item.itemType.label} • ${item.category.label} • v${item.versionLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary
          )
          Text(
            item.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      if (downloadProgress != null) {
        LinearProgressIndicator(
          progress = { downloadProgress.coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth()
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = onTrySandbox,
          modifier = Modifier
            .weight(1f)
            .testTag("marketplace_try_${item.packageId}")
        ) {
          Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Try")
        }
        if (onRemix != null) {
          IconButton(onClick = onRemix) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = "Remix ${item.title}")
          }
        }
        if (isInstalled) {
          OutlinedButton(
            onClick = onUninstall,
            modifier = Modifier
              .weight(1f)
              .testTag("marketplace_uninstall_${item.packageId}")
          ) {
            Text("Uninstall", color = sonic.declineRed)
          }
        }
        Button(
          onClick = onInstall,
          colors = ButtonDefaults.buttonColors(containerColor = if (isInstalled) colors.primary else sonic.callGreen),
          modifier = Modifier
            .weight(1f)
            .testTag("marketplace_install_${item.packageId}")
        ) {
          Text(if (isInstalled) "Re-Apply" else "Install", color = Color.Black)
        }
      }
    }
  }
}

@Composable
private fun ThemeStoreItemCard(
  item: RemoteThemeCatalogueItem,
  isActive: Boolean,
  onPreview: () -> Unit,
  onRemix: () -> Unit,
  onApply: () -> Unit
) {
  val sonic = LocalSonicColors.current
  val colors = MaterialTheme.colorScheme
  val cfg = item.config
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(20.dp))
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              Brush.linearGradient(
                listOf(
                  Color(cfg.backgroundColorArgb),
                  Color(cfg.primaryColorArgb),
                  Color(cfg.accentColorArgb)
                )
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Palette, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(item.name, color = colors.onSurface, fontWeight = FontWeight.Bold)
          Text(
            "${item.sourceTag} • ${item.author} • v${item.version}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary
          )
          if (item.description.isNotBlank()) {
            Text(
              item.description,
              style = MaterialTheme.typography.bodySmall,
              color = colors.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(onClick = onPreview, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Try")
        }
        IconButton(onClick = onRemix) {
          Icon(Icons.Default.AutoFixHigh, contentDescription = "Remix ${item.name}")
        }
        Button(
          onClick = onApply,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isActive) colors.primary else sonic.callGreen
          ),
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(if (isActive) "Applied" else "Apply")
        }
      }
    }
  }
}
