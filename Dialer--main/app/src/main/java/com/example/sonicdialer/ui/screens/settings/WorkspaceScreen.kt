package com.example.sonicdialer.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.local.WorkspaceRecordEntity
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.workspace.SelectiveMergeOptions
import com.example.sonicdialer.workspace.WorkspaceConflictPolicy
import com.example.sonicdialer.workspace.WorkspaceImportMode
import com.example.sonicdialer.workspace.WorkspaceImportPreview
import com.example.ui.theme.LocalSonicColors
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(
  activeTheme: SonicThemeConfig,
  workspaces: List<WorkspaceRecordEntity>,
  pendingExternalUri: Uri?,
  onConsumePendingExternalUri: () -> Unit,
  onExportWorkspace: suspend (title: String, wDp: Int, hDp: Int, dpi: Int) -> Result<WorkspaceRecordEntity>,
  onInspectWorkspaceUri: suspend (Uri) -> Result<WorkspaceImportPreview>,
  onInspectWorkspaceFile: suspend (File) -> Result<WorkspaceImportPreview>,
  onApplyWorkspaceImport: suspend (
    preview: WorkspaceImportPreview,
    mode: WorkspaceImportMode,
    options: SelectiveMergeOptions,
    wDp: Int,
    hDp: Int,
    dpi: Int
  ) -> Result<SonicThemeConfig>,
  onCopyArchiveToUri: suspend (String, Uri) -> Result<Unit>,
  onGetShareUri: (File) -> Uri,
  onRenameWorkspace: (String, String) -> Unit,
  onDuplicateWorkspace: (WorkspaceRecordEntity) -> Unit,
  onDeleteWorkspace: (WorkspaceRecordEntity) -> Unit,
  onBack: () -> Unit
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sonic = LocalSonicColors.current
  val colors = MaterialTheme.colorScheme
  val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

  val displayMetrics = remember(context) { context.resources.displayMetrics }
  val screenWidthDp = remember(displayMetrics) { (displayMetrics.widthPixels / displayMetrics.density).toInt().coerceAtLeast(320) }
  val screenHeightDp = remember(displayMetrics) { (displayMetrics.heightPixels / displayMetrics.density).toInt().coerceAtLeast(560) }
  val densityDpi = displayMetrics.densityDpi

  var exportTitle by remember(activeTheme.name) { mutableStateOf("${activeTheme.name} Setup".take(36)) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isBusy by remember { mutableStateOf(false) }

  var activePreview by remember { mutableStateOf<WorkspaceImportPreview?>(null) }
  var importMode by remember { mutableStateOf(WorkspaceImportMode.FULL_REPLACE) }
  var mergeOptions by remember { mutableStateOf(SelectiveMergeOptions()) }

  var pendingSaveArchivePath by remember { mutableStateOf<String?>(null) }
  var renameTarget by remember { mutableStateOf<WorkspaceRecordEntity?>(null) }
  var renameDraft by remember { mutableStateOf("") }
  var compareSelection by remember { mutableStateOf<List<WorkspaceRecordEntity>>(emptyList()) }
  var showCompareDialog by remember { mutableStateOf(false) }

  val openWorkspaceLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isBusy = true
        onInspectWorkspaceUri(uri).onSuccess { preview ->
          activePreview = preview
          statusMessage = "Verified '${preview.title}' (${preview.checksumsVerified} asset checksum(s) OK)."
        }.onFailure { err ->
          statusMessage = "Import rejected: ${err.message}"
        }
        isBusy = false
      }
    }
  }

  val saveWorkspaceCopyLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/octet-stream")
  ) { destUri: Uri? ->
    val path = pendingSaveArchivePath
    pendingSaveArchivePath = null
    if (destUri != null && path != null) {
      scope.launch {
        onCopyArchiveToUri(path, destUri).onSuccess {
          statusMessage = "Saved .sonicworkspace file to chosen folder."
        }.onFailure { err ->
          statusMessage = "Save copy failed: ${err.message}"
        }
      }
    }
  }

  LaunchedEffect(pendingExternalUri) {
    val uri = pendingExternalUri ?: return@LaunchedEffect
    onConsumePendingExternalUri()
    isBusy = true
    onInspectWorkspaceUri(uri).onSuccess { preview ->
      activePreview = preview
      statusMessage = "Opened external workspace '${preview.title}'."
    }.onFailure { err ->
      statusMessage = "External file rejected: ${err.message}"
    }
    isBusy = false
  }

  fun shareArchive(record: WorkspaceRecordEntity) {
    val file = File(record.archiveFilePath)
    if (!file.exists()) {
      statusMessage = "Archive file missing on disk."
      return
    }
    runCatching {
      val uri = onGetShareUri(file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "${record.title}.sonicworkspace")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share SONIC Workspace"))
    }.onFailure { err ->
      statusMessage = "Share failed: ${err.message}"
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Workspace", fontWeight = FontWeight.Bold)
            Text(
              "Portable .sonicworkspace ZIP export, sharing & safe import",
              style = MaterialTheme.typography.labelSmall,
              color = colors.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (compareSelection.size == 2) {
            IconButton(
              onClick = { showCompareDialog = true },
              modifier = Modifier.testTag("workspace_compare_btn")
            ) {
              Icon(Icons.Default.CompareArrows, contentDescription = "Compare workspaces")
            }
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
      // Privacy Badge
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = sonic.callGreen.copy(alpha = 0.12f),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.callGreen.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.Security, contentDescription = null, tint = sonic.callGreen)
            Text(
              "Privacy Verified: Workspace archives export ONLY themes, fonts, layouts, animations, and custom wallpapers — never contacts, call logs, recordings, or API keys.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.onSurface
            )
          }
        }
      }

      statusMessage?.let { msg ->
        item {
          Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
      }

      // Export & Share Card
      item {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = colors.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(22.dp))
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.FolderZip, contentDescription = null, tint = colors.primary)
              Text("Export & Share Current Workspace", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
              value = exportTitle,
              onValueChange = { exportTitle = it },
              label = { Text("Workspace Name") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_title_input")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                enabled = !isBusy,
                onClick = {
                  scope.launch {
                    isBusy = true
                    onExportWorkspace(exportTitle, screenWidthDp, screenHeightDp, densityDpi).onSuccess { rec ->
                      statusMessage = "Exported '${rec.title}' (${(rec.totalBytes / 1024).coerceAtLeast(1)} KB, ${rec.assetCount} asset(s))."
                    }.onFailure { err ->
                      statusMessage = "Export failed: ${err.message}"
                    }
                    isBusy = false
                  }
                },
                colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                modifier = Modifier
                  .weight(1f)
                  .testTag("workspace_export_btn")
              ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Archive", color = Color.Black)
              }

              OutlinedButton(
                enabled = !isBusy,
                onClick = {
                  openWorkspaceLauncher.launch(arrayOf("*/*"))
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("workspace_import_btn")
              ) {
                Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import File")
              }
            }
          }
        }
      }

      // Saved Workspaces History List
      item {
        Text(
          "Saved & Imported Workspaces (${workspaces.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = colors.onBackground
        )
      }

      if (workspaces.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
              .testTag("workspace_empty_list")
          ) {
            Column(
              modifier = Modifier.padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text("No Workspace Archives Yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                "Tap Create Archive above to package your full SONIC Dialer setup into a portable .sonicworkspace file.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
              )
            }
          }
        }
      } else {
        items(workspaces, key = { it.workspaceId }) { rec ->
          val selectedCompare = compareSelection.any { it.workspaceId == rec.workspaceId }
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            modifier = Modifier
              .fillMaxWidth()
              .border(
                width = if (selectedCompare) 1.5.dp else 1.dp,
                color = if (selectedCompare) colors.primary else sonic.dividerSubtle,
                shape = RoundedCornerShape(20.dp)
              )
              .testTag("workspace_card_${rec.workspaceId}")
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                  Text(rec.sourceType, style = MaterialTheme.typography.labelSmall, color = colors.primary, fontWeight = FontWeight.Bold)
                }
                Text(rec.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(dateFmt.format(Date(rec.createdAtMillis)), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
              }
              Text(
                "${(rec.totalBytes / 1024).coerceAtLeast(1)} KB • ${rec.assetCount} asset(s) • ${rec.sourceDeviceLabel.ifBlank { "Android" }}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                  onClick = {
                    scope.launch {
                      isBusy = true
                      onInspectWorkspaceFile(File(rec.archiveFilePath)).onSuccess { p ->
                        activePreview = p
                      }.onFailure { err ->
                        statusMessage = "Could not inspect archive: ${err.message}"
                      }
                      isBusy = false
                    }
                  },
                  modifier = Modifier.weight(1f)
                ) {
                  Text("Inspect / Apply")
                }
                IconButton(onClick = { shareArchive(rec) }) {
                  Icon(Icons.Default.Share, contentDescription = "Share ${rec.title}")
                }
                IconButton(
                  onClick = {
                    pendingSaveArchivePath = rec.archiveFilePath
                    val cleanSlug = rec.title.lowercase().replace(Regex("[^a-z0-9_-]"), "_").ifBlank { "sonic" }
                    saveWorkspaceCopyLauncher.launch("$cleanSlug.sonicworkspace")
                  }
                ) {
                  Icon(Icons.Default.FileDownload, contentDescription = "Save ${rec.title} to device")
                }
                IconButton(
                  onClick = {
                    compareSelection = when {
                      selectedCompare -> compareSelection.filterNot { it.workspaceId == rec.workspaceId }
                      compareSelection.size >= 2 -> listOf(compareSelection.last(), rec)
                      else -> compareSelection + rec
                    }
                  }
                ) {
                  Icon(Icons.Default.CompareArrows, contentDescription = "Compare ${rec.title}")
                }
                IconButton(onClick = {
                  renameTarget = rec
                  renameDraft = rec.title
                }) {
                  Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename ${rec.title}")
                }
                IconButton(onClick = { onDuplicateWorkspace(rec) }) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate ${rec.title}")
                }
                IconButton(onClick = { onDeleteWorkspace(rec) }) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${rec.title}", tint = sonic.declineRed)
                }
              }
            }
          }
        }
      }
    }
  }

  // Import Preview & Merge Configuration Dialog
  activePreview?.let { preview ->
    AlertDialog(
      onDismissRequest = { activePreview = null },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Verified, contentDescription = null, tint = sonic.callGreen)
          Text("Workspace: ${preview.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Source: ${preview.sourceDeviceLabel} (${preview.sourceScreenWidthDp}×${preview.sourceScreenHeightDp}dp → ${screenWidthDp}×${screenHeightDp}dp) • ${preview.checksumsVerified} checksum(s) OK • ${preview.fontRefs.size} font(s)",
            style = MaterialTheme.typography.bodySmall
          )
          if (preview.sourceScreenWidthDp != screenWidthDp || preview.sourceScreenHeightDp != screenHeightDp) {
            Text(
              "Cross-device canvas coordinates will scale automatically to fit this screen.",
              style = MaterialTheme.typography.labelSmall,
              color = colors.primary
            )
          }
          preview.warnings.forEach { warn ->
            Text("⚠ $warn", style = MaterialTheme.typography.labelSmall, color = sonic.warningAmber)
          }
          Text("Import Mode", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WorkspaceImportMode.entries.forEach { mode ->
              FilterChip(
                selected = importMode == mode,
                onClick = { importMode = mode },
                label = { Text(mode.label) }
              )
            }
          }
          if (importMode == WorkspaceImportMode.SELECTIVE_MERGE) {
            Text("Include Categories", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            val toggles = listOf(
              Triple("Theme Colors", mergeOptions.includeThemeColors) { v: Boolean -> mergeOptions = mergeOptions.copy(includeThemeColors = v) },
              Triple("Custom Fonts", mergeOptions.includeFonts) { v: Boolean -> mergeOptions = mergeOptions.copy(includeFonts = v) },
              Triple("Wallpapers", mergeOptions.includeWallpapers) { v: Boolean -> mergeOptions = mergeOptions.copy(includeWallpapers = v) },
              Triple("Home Layout", mergeOptions.includeHomeLayout) { v: Boolean -> mergeOptions = mergeOptions.copy(includeHomeLayout = v) },
              Triple("Branding", mergeOptions.includeBranding) { v: Boolean -> mergeOptions = mergeOptions.copy(includeBranding = v) },
              Triple("Dial Pad", mergeOptions.includeDialPad) { v: Boolean -> mergeOptions = mergeOptions.copy(includeDialPad = v) },
              Triple("Incoming Modes", mergeOptions.includeIncomingModes) { v: Boolean -> mergeOptions = mergeOptions.copy(includeIncomingModes = v) },
              Triple("Animations", mergeOptions.includeAnimations) { v: Boolean -> mergeOptions = mergeOptions.copy(includeAnimations = v) }
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              toggles.forEach { (label, checked, setter) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Checkbox(checked = checked, onCheckedChange = setter)
                  Text(label, style = MaterialTheme.typography.labelSmall)
                }
              }
            }
            Text("Conflict Resolution", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              WorkspaceConflictPolicy.entries.forEach { policy ->
                FilterChip(
                  selected = mergeOptions.conflictPolicy == policy,
                  onClick = { mergeOptions = mergeOptions.copy(conflictPolicy = policy) },
                  label = { Text(policy.label) }
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val prev = preview
            activePreview = null
            if (importMode != WorkspaceImportMode.PREVIEW_ONLY) {
              scope.launch {
                isBusy = true
                onApplyWorkspaceImport(
                  prev, importMode, mergeOptions, screenWidthDp, screenHeightDp, densityDpi
                ).onSuccess { applied ->
                  statusMessage = "Applied workspace '${prev.title}' (${applied.name}). Auto-backup created."
                }.onFailure { err ->
                  statusMessage = "Import failed safely (no changes applied): ${err.message}"
                }
                isBusy = false
              }
            }
          },
          modifier = Modifier.testTag("workspace_apply_confirm_btn")
        ) {
          Text(if (importMode == WorkspaceImportMode.PREVIEW_ONLY) "Done Previewing" else "Apply Workspace")
        }
      },
      dismissButton = {
        TextButton(onClick = { activePreview = null }) { Text("Cancel") }
      }
    )
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Workspace") },
      text = {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it },
          label = { Text("Workspace Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameWorkspace(target.workspaceId, renameDraft)
            renameTarget = null
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      }
    )
  }

  if (showCompareDialog && compareSelection.size == 2) {
    val a = compareSelection[0]
    val b = compareSelection[1]
    AlertDialog(
      onDismissRequest = { showCompareDialog = false },
      title = { Text("Compare Workspaces") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("A: ${a.title} (${a.sourceType})", fontWeight = FontWeight.Bold)
          Text("  Size: ${a.totalBytes / 1024} KB • Assets: ${a.assetCount} • Device: ${a.sourceDeviceLabel}")
          Text("  SHA-256: ${a.manifestSha256.take(16)}…", style = MaterialTheme.typography.labelSmall)
          Text("B: ${b.title} (${b.sourceType})", fontWeight = FontWeight.Bold)
          Text("  Size: ${b.totalBytes / 1024} KB • Assets: ${b.assetCount} • Device: ${b.sourceDeviceLabel}")
          Text("  SHA-256: ${b.manifestSha256.take(16)}…", style = MaterialTheme.typography.labelSmall)
        }
      },
      confirmButton = {
        TextButton(onClick = { showCompareDialog = false }) { Text("Close") }
      }
    )
  }
}
