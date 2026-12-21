package com.example.sonicdialer.ui.screens.stores

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.theme.AnimationEffectStyle
import com.example.sonicdialer.theme.AnimationPackItem
import com.example.sonicdialer.theme.AnimationTarget
import com.example.sonicdialer.theme.shouldRunSonicAnimations
import com.example.sonicdialer.ui.components.SonicAnimationEffectOverlay
import com.example.ui.theme.LocalSonicColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnimationStoreScreen(
  settings: SonicSettings,
  availablePacks: List<AnimationPackItem>,
  targetAssignments: Map<AnimationTarget, AnimationEffectStyle>,
  remoteUrl: String,
  isLoading: Boolean,
  statusMessage: String?,
  onRemoteUrlChange: (String) -> Unit,
  onFetchRemoteCatalogue: (String) -> Unit,
  onDownloadPack: (AnimationPackItem) -> Unit,
  onApplyPackToTargets: (AnimationPackItem, Set<AnimationTarget>) -> Unit,
  onAssignTargetStyle: (AnimationTarget, AnimationEffectStyle) -> Unit,
  onDeleteDownloadedPack: (String) -> Unit,
  onClearAnimationCache: () -> Unit,
  onBack: () -> Unit
) {
  BackHandler(onBack = onBack)
  val sonic = LocalSonicColors.current
  val colors = MaterialTheme.colorScheme
  val animationsActive = remember(settings) { shouldRunSonicAnimations(settings) }
  var urlInput by remember(remoteUrl) { mutableStateOf(remoteUrl) }
  var previewPack by remember { mutableStateOf<AnimationPackItem?>(null) }
  var assignPack by remember { mutableStateOf<AnimationPackItem?>(null) }
  var selectedTargets by remember { mutableStateOf<Set<AnimationTarget>>(emptySet()) }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Animation Store", fontWeight = FontWeight.Bold)
            Text(
              "Built-in & HTTPS lightweight motion packs (<128 KB)",
              style = MaterialTheme.typography.labelSmall,
              color = colors.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("anim_store_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
      if (!animationsActive) {
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = sonic.warningAmber.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sonic.warningAmber)
              Text(
                "Animations are currently paused because Game Mode, Low RAM Mode, or Reduce Motion is enabled.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurface
              )
            }
          }
        }
      }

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
            Text(
              "Online Animation Pack Catalogue",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = colors.onSurface
            )
            OutlinedTextField(
              value = urlInput,
              onValueChange = { urlInput = it },
              label = { Text("HTTPS Animation Manifest URL") },
              placeholder = { Text("https://example.com/sonic-animations.json") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("anim_store_url_input")
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = {
                  onRemoteUrlChange(urlInput)
                  onFetchRemoteCatalogue(urlInput)
                },
                enabled = !isLoading,
                modifier = Modifier
                  .weight(1f)
                  .testTag("anim_store_fetch_btn")
              ) {
                if (isLoading) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                } else {
                  Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                }
                Text("Fetch Packs")
              }
              OutlinedButton(onClick = onClearAnimationCache) {
                Text("Clear Cache")
              }
            }
            if (!statusMessage.isNullOrBlank()) {
              Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = colors.primary)
            }
          }
        }
      }

      item {
        Text(
          "Animation Packs (${availablePacks.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = colors.onBackground
        )
      }

      items(availablePacks, key = { it.id }) { pack ->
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
                  .size(56.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(colors.background)
                  .border(1.dp, Color(pack.primaryColorArgb).copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
              ) {
                SonicAnimationEffectOverlay(
                  style = pack.style,
                  color = Color(pack.primaryColorArgb),
                  intensity = pack.intensity,
                  periodMs = pack.periodMs,
                  enabled = animationsActive,
                  speedOption = settings.animationSpeed,
                  modifier = Modifier.fillMaxSize()
                )
                Icon(
                  Icons.Default.Animation,
                  contentDescription = null,
                  tint = Color(pack.primaryColorArgb),
                  modifier = Modifier.size(22.dp)
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(pack.name, color = colors.onSurface, fontWeight = FontWeight.Bold)
                Text(
                  "${if (pack.isBuiltIn) "Built-in" else "Downloadable"} • ${pack.style.label} • ${pack.sizeBytes} B",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.primary
                )
                if (pack.description.isNotBlank()) {
                  Text(
                    pack.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
              if (!pack.isBuiltIn && pack.isDownloaded) {
                IconButton(onClick = { onDeleteDownloadedPack(pack.id) }) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete pack", tint = sonic.declineRed)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedButton(
                onClick = { previewPack = pack },
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Preview")
              }
              if (!pack.isDownloaded && !pack.isBuiltIn) {
                Button(
                  onClick = { onDownloadPack(pack) },
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Download")
                }
              } else {
                Button(
                  onClick = {
                    selectedTargets = pack.targets
                    assignPack = pack
                  },
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Assign Targets")
                }
              }
            }
          }
        }
      }

      item {
        Text(
          "Per-Target Effect Assignment",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = colors.onBackground
        )
      }

      items(AnimationTarget.entries, key = { it.name }) { target ->
        val assigned = targetAssignments[target] ?: AnimationEffectStyle.NONE
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = colors.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(target.label, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
            Text(target.subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              AnimationEffectStyle.entries.forEach { style ->
                FilterChip(
                  selected = assigned == style,
                  onClick = { onAssignTargetStyle(target, style) },
                  label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                )
              }
            }
          }
        }
      }
    }
  }

  previewPack?.let { pack ->
    AlertDialog(
      onDismissRequest = { previewPack = null },
      title = { Text("Preview: ${pack.name}") },
      text = {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(
            modifier = Modifier
              .size(140.dp)
              .clip(RoundedCornerShape(28.dp))
              .background(colors.background)
              .border(1.dp, Color(pack.primaryColorArgb).copy(alpha = 0.5f), RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
          ) {
            SonicAnimationEffectOverlay(
              style = pack.style,
              color = Color(pack.primaryColorArgb),
              intensity = pack.intensity,
              periodMs = pack.periodMs,
              enabled = true,
              speedOption = settings.animationSpeed,
              modifier = Modifier.fillMaxSize()
            )
            Text(
              pack.style.label,
              color = colors.onBackground,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            "Targets: ${pack.targets.joinToString { it.label }}",
            style = MaterialTheme.typography.bodySmall
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (!pack.isDownloaded && !pack.isBuiltIn) {
              onDownloadPack(pack)
            } else {
              onApplyPackToTargets(pack, pack.targets)
            }
            previewPack = null
          }
        ) {
          Text(if (!pack.isDownloaded && !pack.isBuiltIn) "Download Pack" else "Apply to Defaults")
        }
      },
      dismissButton = {
        TextButton(onClick = { previewPack = null }) { Text("Close") }
      }
    )
  }

  assignPack?.let { pack ->
    AlertDialog(
      onDismissRequest = { assignPack = null },
      title = { Text("Assign '${pack.name}'") },
      text = {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          AnimationTarget.entries.forEach { target ->
            val checked = selectedTargets.contains(target)
            FilterChip(
              selected = checked,
              onClick = {
                selectedTargets = if (checked) selectedTargets - target else selectedTargets + target
              },
              label = { Text(target.label, style = MaterialTheme.typography.labelSmall) }
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onApplyPackToTargets(pack, selectedTargets)
            assignPack = null
          },
          enabled = selectedTargets.isNotEmpty()
        ) {
          Text("Apply Selected")
        }
      },
      dismissButton = {
        TextButton(onClick = { assignPack = null }) { Text("Cancel") }
      }
    )
  }
}
