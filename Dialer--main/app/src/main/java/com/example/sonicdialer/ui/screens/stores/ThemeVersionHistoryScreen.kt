package com.example.sonicdialer.ui.screens.stores

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.local.CustomizationVersionEntity
import com.example.sonicdialer.theme.VersionDiffItem
import com.example.ui.theme.LocalSonicColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeVersionHistoryScreen(
  versions: List<CustomizationVersionEntity>,
  onCreateCheckpoint: (String) -> Unit,
  onRollbackVersion: (Long) -> Unit,
  onDeleteVersion: (Long) -> Unit,
  onCompareVersions: (CustomizationVersionEntity, CustomizationVersionEntity) -> List<VersionDiffItem>,
  onValidateMissingAssets: (CustomizationVersionEntity) -> List<String>,
  onBack: () -> Unit
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  val colors = MaterialTheme.colorScheme
  val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

  var showCheckpointDialog by remember { mutableStateOf(false) }
  var checkpointLabel by remember { mutableStateOf("") }
  var compareSelection by remember { mutableStateOf<List<CustomizationVersionEntity>>(emptyList()) }
  var showCompareDialog by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Version History & Rollback", fontWeight = FontWeight.Bold)
            Text(
              "Persistent Room checkpoints • ${versions.size} saved",
              style = MaterialTheme.typography.labelSmall,
              color = colors.onSurfaceVariant
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("version_history_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (compareSelection.size == 2) {
            IconButton(
              onClick = { showCompareDialog = true },
              modifier = Modifier.testTag("version_compare_open_btn")
            ) {
              Icon(Icons.Default.CompareArrows, contentDescription = "Compare selected versions")
            }
          }
          IconButton(
            onClick = { showCheckpointDialog = true },
            modifier = Modifier.testTag("version_create_checkpoint_btn")
          ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save checkpoint")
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
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      item {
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
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                if (compareSelection.size == 2) {
                  "Comparing v${compareSelection[0].versionNumber} ↔ v${compareSelection[1].versionNumber}"
                } else {
                  "Select up to 2 versions to compare (${compareSelection.size}/2)"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
              )
              Text(
                "Tap Bookmark to snapshot your current customization before major edits.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
              )
            }
            if (compareSelection.size == 2) {
              Button(
                onClick = { showCompareDialog = true },
                modifier = Modifier.testTag("version_compare_action_btn")
              ) {
                Text("Diff")
              }
            } else {
              FilledTonalButton(
                onClick = { showCheckpointDialog = true },
                modifier = Modifier.testTag("version_checkpoint_chip_btn")
              ) {
                Text("Save Now")
              }
            }
          }
        }
      }

      if (versions.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(20.dp))
              .testTag("version_history_empty")
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(34.dp), tint = colors.primary)
              Text("No Saved Snapshots Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                "Snapshots are created automatically when saving Studio edits, installing Store packages, or importing Workspaces.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
              )
            }
          }
        }
      } else {
        items(versions, key = { it.id }) { ver ->
          val missingAssets = remember(ver.id, ver.assetRefsJson) { onValidateMissingAssets(ver) }
          val isSelectedForCompare = compareSelection.any { it.id == ver.id }
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            modifier = Modifier
              .fillMaxWidth()
              .border(
                width = if (ver.isActiveSnapshot || isSelectedForCompare) 1.5.dp else 1.dp,
                color = when {
                  isSelectedForCompare -> colors.primary
                  ver.isActiveSnapshot -> sonic.callGreen
                  else -> sonic.dividerSubtle
                },
                shape = RoundedCornerShape(20.dp)
              )
              .testTag("version_item_${ver.versionNumber}")
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  Text(
                    "v${ver.versionNumber} • ${ver.category}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary
                  )
                }
                if (ver.isActiveSnapshot) {
                  Icon(Icons.Default.CheckCircle, contentDescription = "Active version", tint = sonic.callGreen, modifier = Modifier.size(16.dp))
                  Text("Active", style = MaterialTheme.typography.labelSmall, color = sonic.callGreen, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text(
                  dateFmt.format(Date(ver.createdAtMillis)),
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.onSurfaceVariant
                )
              }

              Text(
                ver.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                ver.changedFieldsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )

              if (missingAssets.isNotEmpty() || ver.compatibilityStatus != "COMPATIBLE") {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(Icons.Default.Warning, contentDescription = "Warning", tint = sonic.warningAmber, modifier = Modifier.size(16.dp))
                  Text(
                    buildString {
                      if (ver.compatibilityStatus != "COMPATIBLE") append("${ver.compatibilityStatus} • ")
                      if (missingAssets.isNotEmpty()) append("${missingAssets.size} missing asset(s) will clear safely on rollback")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = sonic.warningAmber
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                OutlinedButton(
                  onClick = {
                    compareSelection = when {
                      isSelectedForCompare -> compareSelection.filterNot { it.id == ver.id }
                      compareSelection.size >= 2 -> listOf(compareSelection.last(), ver)
                      else -> compareSelection + ver
                    }
                  },
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (isSelectedForCompare) "Selected" else "Compare")
                }

                Button(
                  onClick = { onRollbackVersion(ver.id) },
                  enabled = !ver.isActiveSnapshot,
                  colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("version_rollback_btn_${ver.versionNumber}")
                ) {
                  Icon(Icons.Default.Restore, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Rollback", color = Color.Black)
                }

                if (!ver.isActiveSnapshot) {
                  IconButton(onClick = { onDeleteVersion(ver.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete snapshot", tint = sonic.declineRed)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCheckpointDialog) {
    AlertDialog(
      onDismissRequest = { showCheckpointDialog = false },
      title = { Text("Create Customization Checkpoint") },
      text = {
        OutlinedTextField(
          value = checkpointLabel,
          onValueChange = { checkpointLabel = it },
          label = { Text("Checkpoint Label") },
          placeholder = { Text("e.g. Dark Neon Setup") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("checkpoint_label_input")
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onCreateCheckpoint(checkpointLabel.ifBlank { "Manual Checkpoint" })
            checkpointLabel = ""
            showCheckpointDialog = false
          },
          modifier = Modifier.testTag("checkpoint_confirm_btn")
        ) {
          Text("Save Snapshot")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCheckpointDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showCompareDialog && compareSelection.size == 2) {
    val older = minOf(compareSelection[0], compareSelection[1], compareBy { it.versionNumber })
    val newer = maxOf(compareSelection[0], compareSelection[1], compareBy { it.versionNumber })
    val diffs = remember(older.id, newer.id) { onCompareVersions(older, newer) }
    AlertDialog(
      onDismissRequest = { showCompareDialog = false },
      title = { Text("Diff: v${older.versionNumber} → v${newer.versionNumber}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          diffs.forEach { d ->
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                  if (d.changed) colors.primary.copy(alpha = 0.12f) else colors.surfaceVariant.copy(alpha = 0.5f)
                )
                .padding(8.dp)
            ) {
              Text(
                text = if (d.changed) "${d.section} (Changed)" else "${d.section} (Unchanged)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (d.changed) colors.primary else colors.onSurfaceVariant
              )
              if (d.changed) {
                Text("Before: ${d.beforeSummary}", style = MaterialTheme.typography.labelSmall)
                Text("After:  ${d.afterSummary}", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showCompareDialog = false }) { Text("Close") }
      }
    )
  }
}
