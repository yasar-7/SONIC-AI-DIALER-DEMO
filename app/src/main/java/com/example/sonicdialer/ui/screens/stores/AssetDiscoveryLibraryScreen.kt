package com.example.sonicdialer.ui.screens.stores

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sonicdialer.assets.AssetCategory
import com.example.sonicdialer.assets.AssetDiscoveryRepository
import com.example.sonicdialer.assets.GitHubBrowseResult
import com.example.sonicdialer.data.local.ImportedAssetEntity
import com.example.sonicdialer.theme.ExternalThemeJsonConverter
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class LibraryFilter(val label: String) {
  ALL("All"),
  FAVORITES("Favourites"),
  RECENT("Recent"),
  PHOTOS("Photos"),
  FONTS("Fonts"),
  BACKGROUNDS("Backgrounds"),
  ANIMATIONS("Animations"),
  THEMES("Themes"),
  COMPONENTS("Components"),
  PRESETS("Presets")
}

@Composable
fun AssetDiscoveryLibraryScreen(
  repository: AssetDiscoveryRepository,
  fontEngine: FontEngine,
  activeTheme: SonicThemeConfig,
  onSaveTheme: (SonicThemeConfig) -> Unit,
  onBack: () -> Unit
) {
  BackHandler { onBack() }
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val assets by repository.observeAllAssets().collectAsStateWithLifecycle(initialValue = emptyList())

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Discover, 1 = My Library
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isBusy by remember { mutableStateOf(false) }

  // GitHub browser state
  var repoInput by remember { mutableStateOf("yazzr-user/sonic-themes") }
  var branchInput by remember { mutableStateOf("main") }
  var browseResult by remember { mutableStateOf<GitHubBrowseResult?>(null) }
  var directUrlInput by remember { mutableStateOf("") }

  // Library filters & dialogs
  var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
  var selectedFolder by remember { mutableStateOf<String?>(null) }
  var renameTarget by remember { mutableStateOf<ImportedAssetEntity?>(null) }
  var moveTarget by remember { mutableStateOf<ImportedAssetEntity?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isBusy = true
        statusMessage = "Validating & importing photo..."
        repository.importFromUri(uri, preferredCategory = AssetCategory.BACKGROUNDS, folderName = "Photos")
          .onSuccess { statusMessage = "Imported \"${it.name}\" offline." }
          .onFailure { statusMessage = it.message ?: "Photo import failed." }
        isBusy = false
      }
    }
  }

  val documentPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isBusy = true
        statusMessage = "Scanning & importing file..."
        repository.importFromUri(uri, folderName = "Local")
          .onSuccess { statusMessage = "Imported \"${it.name}\" (${it.mimeOrExt})." }
          .onFailure { statusMessage = it.message ?: "Import failed." }
        isBusy = false
      }
    }
  }

  val folders = remember(assets) {
    assets.map { it.folderName }.distinct().sorted()
  }
  val filteredAssets = remember(assets, activeFilter, selectedFolder) {
    val byFolder = if (selectedFolder == null) assets else assets.filter { it.folderName == selectedFolder }
    when (activeFilter) {
      LibraryFilter.ALL -> byFolder
      LibraryFilter.FAVORITES -> byFolder.filter { it.isFavorite }
      LibraryFilter.RECENT -> byFolder.sortedByDescending { maxOf(it.lastUsedAtMillis, it.importedAtMillis) }
      LibraryFilter.PHOTOS -> byFolder.filter { it.category == AssetCategory.PHOTOS.name }
      LibraryFilter.FONTS -> byFolder.filter { it.category == AssetCategory.FONTS.name }
      LibraryFilter.BACKGROUNDS -> byFolder.filter { it.category == AssetCategory.BACKGROUNDS.name }
      LibraryFilter.ANIMATIONS -> byFolder.filter { it.category == AssetCategory.ANIMATIONS.name }
      LibraryFilter.THEMES -> byFolder.filter { it.category == AssetCategory.THEMES.name }
      LibraryFilter.COMPONENTS -> byFolder.filter { it.category == AssetCategory.COMPONENTS.name }
      LibraryFilter.PRESETS -> byFolder.filter { it.category == AssetCategory.PRESETS.name }
    }
  }
  val totalBytes = remember(assets) { assets.sumOf { it.fileSizeBytes.coerceAtLeast(0L) } }

  fun browseGitHub(path: String = "") {
    scope.launch {
      isBusy = true
      statusMessage = "Contacting public GitHub repository..."
      repository.browseGitHubRepo(repoInput, path = path, branch = branchInput.ifBlank { "main" })
        .onSuccess {
          browseResult = it
          statusMessage = it.statusMessage
        }
        .onFailure {
          statusMessage = it.message ?: "GitHub request failed."
        }
      isBusy = false
    }
  }

  fun applyAsset(asset: ImportedAssetEntity) {
    scope.launch {
      repository.markUsed(asset.assetId)
      val file = File(asset.localFilePath)
      if (!file.exists()) {
        statusMessage = "Offline file missing — re-import \"${asset.name}\"."
        return@launch
      }
      when (asset.category) {
        AssetCategory.BACKGROUNDS.name, AssetCategory.PHOTOS.name -> {
          val updated = activeTheme.copy(
            dialPadDesign = activeTheme.dialPadDesign.copy(
              wallpaper = ImageTransformConfig(imagePath = file.absolutePath)
            )
          )
          onSaveTheme(updated)
          statusMessage = "Applied \"${asset.name}\" as Dial Pad wallpaper."
        }
        AssetCategory.THEMES.name -> {
          val rawJson = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrDefault("") }
          ExternalThemeJsonConverter.convertToSonicTheme(rawJson, preferredName = asset.name)
            .onSuccess { parsed ->
              onSaveTheme(parsed)
              statusMessage = "Applied theme \"${parsed.name}\"."
            }
            .onFailure { statusMessage = it.message ?: "Invalid theme JSON." }
        }
        AssetCategory.FONTS.name -> {
          val ext = asset.mimeOrExt.lowercase().ifBlank { "ttf" }
          fontEngine.importFromFile(file, originalName = "${asset.name}.$ext")
            .onSuccess { statusMessage = "Font \"${it.record.displayLabel}\" registered in Font Library." }
            .onFailure { statusMessage = it.message ?: "Could not register font." }
        }
        else -> {
          statusMessage = "\"${asset.name}\" is stored offline and ready in its studio."
        }
      }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .safeDrawingPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp)
        .align(Alignment.TopCenter)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("asset_library_back_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "Asset Discovery & Library",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
          )
          Text(
            "${assets.size} offline asset(s) • ${formatBytes(totalBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(12.dp))
        }
      }

      TabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text("Discover & Import") },
          modifier = Modifier.testTag("asset_tab_discover")
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("My Library (${assets.size})") },
          modifier = Modifier.testTag("asset_tab_library")
        )
      }

      if (!statusMessage.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
          Text(
            statusMessage ?: "",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp)
          )
        }
      }

      if (selectedTab == 0) {
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Local Device Import Card
          item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Text(
                  "Import from Device Storage",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold
                )
                Text(
                  "Uses Android Photo Picker & SAF (zero broad storage permissions). Supports PNG, JPG, WebP, GIF, TTF/OTF fonts, JSON/Lottie animations, themes & safe ZIP packs.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Button(
                    onClick = {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("asset_import_photo_btn")
                  ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Photo", maxLines = 1)
                  }
                  OutlinedButton(
                    onClick = {
                      documentPickerLauncher.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("asset_import_file_btn")
                  ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Font / ZIP / JSON", maxLines = 1)
                  }
                }
              }
            }
          }

          // Public GitHub Repository Browser Card
          item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    "Browse Public GitHub Repository",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                  )
                }
                OutlinedTextField(
                  value = repoInput,
                  onValueChange = { repoInput = it },
                  label = { Text("owner/repo or https://github.com/...") },
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_repo_input")
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  OutlinedTextField(
                    value = branchInput,
                    onValueChange = { branchInput = it },
                    label = { Text("Branch") },
                    singleLine = true,
                    modifier = Modifier.weight(0.45f)
                  )
                  Button(
                    onClick = { browseGitHub("") },
                    enabled = !isBusy,
                    modifier = Modifier
                      .weight(0.55f)
                      .heightIn(min = 52.dp)
                      .testTag("github_browse_btn")
                  ) {
                    Text("Browse Repo")
                  }
                }
                val currentBrowse = browseResult
                if (currentBrowse != null) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      "${currentBrowse.owner}/${currentBrowse.repo}/${currentBrowse.path}",
                      style = MaterialTheme.typography.labelMedium,
                      modifier = Modifier.weight(1f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    if (currentBrowse.path.isNotBlank()) {
                      TextButton(onClick = {
                        val parent = currentBrowse.path.substringBeforeLast('/', "")
                        browseGitHub(parent)
                      }) {
                        Text("Up")
                      }
                    }
                  }
                  currentBrowse.entries.forEach { entry ->
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                          if (entry.isDirectory) {
                            browseGitHub(entry.path)
                          } else if (entry.downloadUrl.isNotBlank()) {
                            scope.launch {
                              isBusy = true
                              statusMessage = "Downloading ${entry.name}..."
                              repository.importFromHttpsUrl(
                                rawUrl = entry.downloadUrl,
                                preferredName = entry.name,
                                folderName = "GitHub",
                                sourceType = "GITHUB",
                                creator = currentBrowse.owner
                              ).onSuccess {
                                statusMessage = "Imported \"${it.name}\" from GitHub."
                              }.onFailure {
                                statusMessage = it.message ?: "Download failed."
                              }
                              isBusy = false
                            }
                          }
                        }
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Icon(
                          imageVector = if (entry.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                          contentDescription = null,
                          modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                          Text(entry.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                          Text(
                            if (entry.isDirectory) "Folder" else formatBytes(entry.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                          )
                        }
                        if (!entry.isDirectory) {
                          Icon(Icons.Default.CloudDownload, contentDescription = "Import ${entry.name}")
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          // Direct HTTPS URL Import Card
          item {
            LiquidGlassSurface(
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
              cornerRadius = 22.dp
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    "Import from Direct HTTPS URL",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                  )
                }
                Text(
                  "GitHub blob links are automatically converted to raw downloads. All files are verified for safe format and SHA-256.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                  value = directUrlInput,
                  onValueChange = { directUrlInput = it },
                  label = { Text("https://... (image, font, JSON, animation)") },
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("direct_url_input")
                )
                Button(
                  onClick = {
                    scope.launch {
                      isBusy = true
                      statusMessage = "Downloading & verifying URL..."
                      repository.importFromHttpsUrl(directUrlInput)
                        .onSuccess {
                          statusMessage = "Imported \"${it.name}\" offline."
                          directUrlInput = ""
                        }
                        .onFailure {
                          statusMessage = it.message ?: "URL import failed."
                        }
                      isBusy = false
                    }
                  },
                  enabled = !isBusy && directUrlInput.isNotBlank(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("direct_url_import_btn")
                ) {
                  Text("Download & Import")
                }
              }
            }
          }
        }
      } else {
        // My Imported Library Tab
        Column(modifier = Modifier.fillMaxSize()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            LibraryFilter.entries.forEach { f ->
              FilterChip(
                selected = activeFilter == f,
                onClick = { activeFilter = f },
                label = { Text(f.label) },
                modifier = Modifier.heightIn(min = 48.dp)
              )
            }
          }
          if (folders.size > 1) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              FilterChip(
                selected = selectedFolder == null,
                onClick = { selectedFolder = null },
                label = { Text("All Folders") },
                leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.heightIn(min = 48.dp)
              )
              folders.forEach { folder ->
                FilterChip(
                  selected = selectedFolder == folder,
                  onClick = { selectedFolder = folder },
                  label = { Text(folder) },
                  modifier = Modifier.heightIn(min = 48.dp)
                )
              }
            }
          }

          if (filteredAssets.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                "No imported assets here yet. Use Discover & Import to add photos, fonts, animations, themes, or GitHub packs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              items(filteredAssets, key = { it.assetId }) { asset ->
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(
                        imageVector = when (asset.category) {
                          AssetCategory.PHOTOS.name, AssetCategory.BACKGROUNDS.name -> Icons.Default.Image
                          else -> Icons.Default.InsertDriveFile
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                      )
                      Spacer(Modifier.width(10.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(asset.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(
                          "${asset.category} • ${asset.mimeOrExt} • ${formatBytes(asset.fileSizeBytes)} • ${asset.folderName}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1
                        )
                      }
                      IconButton(onClick = { scope.launch { repository.setFavorite(asset.assetId, !asset.isFavorite) } }) {
                        Icon(
                          imageVector = if (asset.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                          contentDescription = "Toggle favourite",
                          tint = if (asset.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                    }

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Button(
                        onClick = { applyAsset(asset) },
                        modifier = Modifier
                          .weight(1f)
                          .heightIn(min = 48.dp)
                      ) {
                        Text("Apply / Use", maxLines = 1)
                      }
                      IconButton(onClick = { renameTarget = asset }) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename")
                      }
                      IconButton(onClick = { moveTarget = asset }) {
                        Icon(Icons.Default.DriveFileMove, contentDescription = "Move folder")
                      }
                      IconButton(onClick = {
                        scope.launch {
                          repository.deleteAsset(asset.assetId)
                          statusMessage = "Deleted \"${asset.name}\"."
                        }
                      }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    var draft by remember(target.assetId) { mutableStateOf(target.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Asset") },
      text = { OutlinedTextField(value = draft, onValueChange = { draft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = {
          scope.launch { repository.renameAsset(target.assetId, draft) }
          renameTarget = null
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
    )
  }

  moveTarget?.let { target ->
    var draft by remember(target.assetId) { mutableStateOf(target.folderName) }
    AlertDialog(
      onDismissRequest = { moveTarget = null },
      title = { Text("Move to Folder") },
      text = { OutlinedTextField(value = draft, onValueChange = { draft = it }, singleLine = true, label = { Text("Folder name") }) },
      confirmButton = {
        TextButton(onClick = {
          scope.launch { repository.moveToFolder(target.assetId, draft) }
          moveTarget = null
        }) { Text("Move") }
      },
      dismissButton = { TextButton(onClick = { moveTarget = null }) { Text("Cancel") } }
    )
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format("%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format("%.2f MB", mb)
}
