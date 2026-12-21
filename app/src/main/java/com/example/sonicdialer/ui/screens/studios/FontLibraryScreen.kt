package com.example.sonicdialer.ui.screens.studios

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeManager
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontLibraryScreen(
  customFonts: List<CustomFontEntity>,
  activeTheme: SonicThemeConfig,
  fontEngine: FontEngine,
  themeManager: ThemeManager,
  onRestoreSystemDefault: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  val scope = rememberCoroutineScope()

  var searchQuery by remember { mutableStateOf("") }
  var favoritesOnly by remember { mutableStateOf(false) }
  var previewSample by remember { mutableStateOf("Sonic AI Dialer • +91 98765 43210") }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isErrorStatus by remember { mutableStateOf(false) }

  var inspectFont by remember { mutableStateOf<CustomFontEntity?>(null) }
  var renameTarget by remember { mutableStateOf<CustomFontEntity?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<CustomFontEntity?>(null) }
  var replacementFontId by remember { mutableStateOf("builtin:PLUS_JAKARTA") }

  val fontPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments()
  ) { uris ->
    if (uris.isEmpty()) return@rememberLauncherForActivityResult
    scope.launch {
      var imported = 0
      var duplicates = 0
      val errors = mutableListOf<String>()
      uris.forEach { uri ->
        val res = fontEngine.importFromUri(uri)
        res.onSuccess { r ->
          if (r.wasDuplicate) duplicates++ else imported++
        }.onFailure { err ->
          errors.add(err.message ?: "Unsupported font file")
        }
      }
      isErrorStatus = errors.isNotEmpty() && imported == 0
      statusMessage = buildString {
        if (imported > 0) append("Imported $imported font(s). ")
        if (duplicates > 0) append("$duplicates duplicate(s) already in library. ")
        if (errors.isNotEmpty()) append("Rejected: ${errors.first()}")
      }.trim()
    }
  }

  BackHandler { onBack() }

  val filteredFonts = remember(customFonts, searchQuery, favoritesOnly) {
    val q = searchQuery.trim().lowercase()
    customFonts.filter { f ->
      val favOk = !favoritesOnly || f.isFavorite
      val qOk = q.isEmpty() ||
        f.displayLabel.lowercase().contains(q) ||
        f.familyName.lowercase().contains(q) ||
        f.formatType.lowercase().contains(q)
      favOk && qOk
    }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("font_library_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Spacer(Modifier.width(4.dp))
          Column {
            Text("Custom Font Library", style = MaterialTheme.typography.headlineSmall)
            Text(
              "${customFonts.size} imported • TTF & OTF validated",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        Button(
          onClick = {
            fontPickerLauncher.launch(
              arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-opentype",
                "application/octet-stream"
              )
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
          modifier = Modifier.testTag("import_font_btn")
        ) {
          Icon(Icons.Default.Add, contentDescription = "Import Font", tint = Color.Black, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("Import", color = Color.Black)
        }
      }
    }

    statusMessage?.let { msg ->
      item {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isErrorStatus) sonic.declineRed.copy(alpha = 0.14f) else sonic.callGreen.copy(alpha = 0.14f),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              1.dp,
              if (isErrorStatus) sonic.declineRed.copy(alpha = 0.5f) else sonic.callGreen.copy(alpha = 0.5f),
              RoundedCornerShape(14.dp)
            )
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = if (isErrorStatus) sonic.declineRed else sonic.callGreen,
            modifier = Modifier.padding(12.dp)
          )
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search fonts by name or format...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("font_library_search_input")
          )
          OutlinedTextField(
            value = previewSample,
            onValueChange = { previewSample = it.take(70) },
            label = { Text("Live Preview Sample Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            FilterChip(
              selected = favoritesOnly,
              onClick = { favoritesOnly = !favoritesOnly },
              label = { Text("Favorites Only") }
            )
            OutlinedButton(
              onClick = {
                onRestoreSystemDefault()
                isErrorStatus = false
                statusMessage = "Restored system default font across typography elements."
              },
              modifier = Modifier.testTag("restore_system_fonts_btn")
            ) {
              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("System Default")
            }
          }
        }
      }
    }

    if (filteredFonts.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text("No custom fonts match", style = MaterialTheme.typography.titleMedium)
            Text(
              "Tap Import above to select valid .ttf or .otf fonts via Android Storage Access Framework. Unsupported or corrupted files are rejected automatically.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(filteredFonts, key = { it.fontId }) { font ->
        val usedBy = remember(font.fontId, activeTheme) {
          fontEngine.findWhereFontIsUsed(font.fontId, activeTheme)
        }
        val composeFamily = remember(font.fontId) {
          fontEngine.resolveComposeFontFamily(font.fontId, customFonts, FontFamily.Default)
        }
        val weights = remember(font.supportedWeightsCsv) {
          FontEngine.parseWeightsCsv(font.supportedWeightsCsv)
        }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
            .testTag("font_card_${font.fontId}")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(font.displayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  "${font.formatType} • Weights: ${weights.joinToString(", ")}${if (font.supportsItalic) " • Italic" else ""} • ${formatFontSize(font.fileSizeBytes)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Row {
                IconButton(
                  onClick = { scope.launch { fontEngine.toggleFavorite(font.fontId, !font.isFavorite) } }
                ) {
                  Icon(
                    imageVector = if (font.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (font.isFavorite) "Remove favorite" else "Favorite",
                    tint = if (font.isFavorite) sonic.declineRed else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                IconButton(onClick = { inspectFont = font }) {
                  Icon(Icons.Default.Info, contentDescription = "Font details")
                }
                IconButton(onClick = {
                  renameTarget = font
                  renameText = font.displayLabel
                }) {
                  Icon(Icons.Default.Edit, contentDescription = "Rename font")
                }
                IconButton(onClick = {
                  replacementFontId = "builtin:PLUS_JAKARTA"
                  deleteTarget = font
                }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete font", tint = sonic.declineRed)
                }
              }
            }

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(12.dp)
            ) {
              Text(
                text = previewSample.ifBlank { "1234567890 AaBbCc" },
                fontFamily = composeFamily,
                fontWeight = FontWeight(weights.firstOrNull() ?: 400),
                fontSize = 19.sp,
                color = MaterialTheme.colorScheme.onSurface
              )
            }

            if (usedBy.isNotEmpty()) {
              Text(
                text = "Used in: ${usedBy.joinToString(", ") { it.label }}",
                style = MaterialTheme.typography.labelSmall,
                color = sonic.callGreen
              )
            }
          }
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Bundled Dialer Typefaces", style = MaterialTheme.typography.titleMedium)
          FontChoice.entries.forEach { choice ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Text(choice.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                  previewSample.take(36),
                  fontFamily = choice.toFontFamily(),
                  fontSize = 15.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Text("Built-in", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }

  inspectFont?.let { font ->
    val usedBy = fontEngine.findWhereFontIsUsed(font.fontId, activeTheme)
    AlertDialog(
      onDismissRequest = { inspectFont = null },
      title = { Text(font.displayLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Family: ${font.familyName}", style = MaterialTheme.typography.bodyMedium)
          Text("Format: ${font.formatType}", style = MaterialTheme.typography.bodySmall)
          Text("Original file: ${font.originalFileName}", style = MaterialTheme.typography.bodySmall)
          Text("Native weights: ${font.supportedWeightsCsv}", style = MaterialTheme.typography.bodySmall)
          Text("Italic metrics: ${if (font.supportsItalic) "Present" else "Not present (synthesized if italic enabled)"}", style = MaterialTheme.typography.bodySmall)
          Text("Size: ${formatFontSize(font.fileSizeBytes)}", style = MaterialTheme.typography.bodySmall)
          Text("SHA-256: ${font.sha256.take(20)}...", style = MaterialTheme.typography.labelSmall)
          Text(
            "Where used: ${if (usedBy.isEmpty()) "Not currently assigned" else usedBy.joinToString { it.label }}",
            style = MaterialTheme.typography.bodySmall,
            color = sonic.callGreen
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { inspectFont = null }) { Text("Close") }
      }
    )
  }

  renameTarget?.let { font ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Font Display Name") },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it.take(64) },
          label = { Text("Display Label") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(onClick = {
          scope.launch {
            fontEngine.renameFont(font.fontId, renameText)
            renameTarget = null
          }
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      }
    )
  }

  deleteTarget?.let { font ->
    val usedBy = fontEngine.findWhereFontIsUsed(font.fontId, activeTheme)
    val replacementOptions = buildList {
      add("builtin:PLUS_JAKARTA" to "Plus Jakarta Sans (Default)")
      add("builtin:SYSTEM" to "System Default")
      FontChoice.entries.filter { it != FontChoice.PLUS_JAKARTA && it != FontChoice.SYSTEM }.forEach {
        add("builtin:${it.name}" to it.label)
      }
      customFonts.filter { it.fontId != font.fontId }.forEach {
        add(it.fontId to it.displayLabel)
      }
    }
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = sonic.warningAmber) },
      title = { Text("Delete '${font.displayLabel}'?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (usedBy.isNotEmpty()) {
            Text(
              "Currently used in ${usedBy.size} element(s): ${usedBy.joinToString { it.label }}. Select replacement font before removing:",
              style = MaterialTheme.typography.bodySmall
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              replacementOptions.take(6).forEach { (id, label) ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { replacementFontId = id }
                    .background(
                      if (replacementFontId == id) sonic.callGreen.copy(alpha = 0.16f) else Color.Transparent,
                      RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(label, style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          } else {
            Text("Remove this imported font file from your device library?", style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              val replaced = fontEngine.deleteFontSafely(font.fontId, replacementFontId, themeManager)
              isErrorStatus = false
              statusMessage = if (replaced > 0) {
                "Deleted '${font.displayLabel}' and updated $replaced element(s)."
              } else {
                "Deleted '${font.displayLabel}'."
              }
              deleteTarget = null
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed)
        ) {
          Text("Delete", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
      }
    )
  }
}

private fun formatFontSize(bytes: Long): String {
  return if (bytes >= 1024 * 1024) "%.1f MB".format(bytes / (1024f * 1024f))
  else "${(bytes / 1024L).coerceAtLeast(1)} KB"
}
