package com.example.sonicdialer.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.RemoteThemeCatalogueItem
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.SonicThemePresets
import com.example.sonicdialer.theme.ThemeJsonSerializer
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

private val STUDIO_SWATCHES = listOf(
  0xFF32D74BL, 0xFF00C853L, 0xFF64D2FFL, 0xFFB388FFL,
  0xFFFF453AL, 0xFFFFB300L, 0xFF000000L, 0xFF0A1019L,
  0xFF101928L, 0xFF050A14L, 0xFFEBF2FAL, 0xFFFFFFFFL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioScreen(
  activeTheme: SonicThemeConfig,
  previousTheme: SonicThemeConfig?,
  savedThemes: List<SonicThemeConfig>,
  canUndo: Boolean,
  canRedo: Boolean,
  remoteThemes: List<RemoteThemeCatalogueItem>,
  remoteThemeStatus: String?,
  isRemoteLoading: Boolean,
  remoteManifestUrl: String,
  settings: SonicSettings,
  hasAiKeyConfigured: Boolean,
  isPhotoThemeGenerating: Boolean,
  photoThemeStatus: String?,
  onApplyTheme: (SonicThemeConfig) -> Unit,
  onUndoTheme: () -> Unit,
  onRedoTheme: () -> Unit,
  onRollbackTheme: () -> Unit,
  onResetTheme: () -> Unit,
  onSaveCustomTheme: (SonicThemeConfig) -> Unit,
  onDuplicateTheme: (SonicThemeConfig) -> Unit,
  onRenameSavedTheme: (String, String) -> Unit,
  onDeleteSavedTheme: (String) -> Unit,
  onImportThemeJson: (String) -> Result<SonicThemeConfig>,
  onExtractOfflinePhotoTheme: (Uri, Boolean) -> Unit,
  onGenerateAiPhotoTheme: (Uri, Boolean) -> Unit,
  onImportScreenBgPhoto: (Uri, ThemeTargetScreen) -> Unit,
  onClearScreenBgPhoto: (ThemeTargetScreen) -> Unit,
  onApplyScreenGlobally: (ThemeTargetScreen) -> Unit,
  onOpenVisualPositionEditor: (ThemeTargetScreen) -> Unit,
  onOpenCallThemeEditor: (ThemeTargetScreen) -> Unit,
  onFetchRemoteThemes: (String) -> Unit,
  onApplyRemoteTheme: (RemoteThemeCatalogueItem) -> Unit,
  onDeleteRemoteTheme: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val sonic = LocalSonicColors.current

  var customNameDraft by remember(activeTheme.id) { mutableStateOf(activeTheme.name) }
  var selectedTargetScreen by remember { mutableStateOf(ThemeTargetScreen.GLOBAL) }
  var showImportDialog by remember { mutableStateOf(false) }
  var importJsonInput by remember { mutableStateOf("") }
  var importError by remember { mutableStateOf<String?>(null) }
  var showExportDialog by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<SonicThemeConfig?>(null) }
  var renameDraft by remember { mutableStateOf("") }
  var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
  var preferDarkPhoto by remember { mutableStateOf(true) }
  var manifestUrlDraft by remember(remoteManifestUrl) { mutableStateOf(remoteManifestUrl) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) pendingPhotoUri = uri
  }

  val screenBgPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) onImportScreenBgPhoto(uri, selectedTargetScreen)
  }

  val targetResolved = remember(activeTheme, selectedTargetScreen) {
    activeTheme.resolveForScreen(selectedTargetScreen)
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("theme_studio_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("Ultra Theme Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
              "${activeTheme.name} • v${activeTheme.schemaVersion}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        Row {
          IconButton(onClick = onUndoTheme, enabled = canUndo, modifier = Modifier.testTag("theme_undo_btn")) {
            Icon(Icons.Default.Undo, contentDescription = "Undo")
          }
          IconButton(onClick = onRedoTheme, enabled = canRedo, modifier = Modifier.testTag("theme_redo_btn")) {
            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
          }
          if (previousTheme != null && !canUndo) {
            IconButton(onClick = onRollbackTheme, modifier = Modifier.testTag("theme_rollback_btn")) {
              Icon(Icons.Default.Undo, contentDescription = "Rollback previous theme")
            }
          }
          IconButton(onClick = onResetTheme, modifier = Modifier.testTag("theme_reset_btn")) {
            Icon(Icons.Default.Refresh, contentDescription = "Reset default Liquid Glass theme")
          }
        }
      }
    }

    // Specialized Editors Launcher Card
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        LiquidGlassSurface(
          cornerRadius = 18.dp,
          onClick = { onOpenVisualPositionEditor(selectedTargetScreen) },
          modifier = Modifier
            .weight(1f)
            .testTag("open_visual_editor_btn")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.OpenWith, contentDescription = null, tint = sonic.callGreen)
            Text("Visual Layout Editor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Drag buttons, grid snap & resize", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        LiquidGlassSurface(
          cornerRadius = 18.dp,
          onClick = { onOpenCallThemeEditor(ThemeTargetScreen.INCOMING_CALL) },
          modifier = Modifier
            .weight(1f)
            .testTag("open_call_theme_editor_btn")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = Color(activeTheme.accentColorArgb))
            Text("Call & Button Studio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Safe live preview & button photos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    // Live Preview Banner + Dynamic Island Preview
    item {
      val previewBgModifier = if (activeTheme.gradientEnabled) {
        Modifier.background(
          Brush.verticalGradient(listOf(Color(activeTheme.gradientStartArgb), Color(activeTheme.gradientEndArgb)))
        )
      } else {
        Modifier.background(Color(activeTheme.backgroundColorArgb))
      }

      Surface(
        shape = RoundedCornerShape(activeTheme.cornerRadiusDp.dp),
        color = Color.Transparent,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, Color(activeTheme.dividerColorArgb), RoundedCornerShape(activeTheme.cornerRadiusDp.dp))
          .testTag("theme_studio_preview_card")
      ) {
        Column(
          modifier = previewBgModifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(activeTheme.dynamicIslandCornerRadiusDp.dp),
            color = Color(activeTheme.dynamicIslandBgArgb).copy(alpha = activeTheme.dynamicIslandAlpha),
            modifier = Modifier
              .fillMaxWidth()
              .border(
                1.dp,
                Color(activeTheme.dynamicIslandAccentArgb).copy(alpha = 0.55f),
                RoundedCornerShape(activeTheme.dynamicIslandCornerRadiusDp.dp)
              )
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("Dynamic Island • 01:24", color = Color.White, style = MaterialTheme.typography.labelMedium)
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(Color(activeTheme.dynamicIslandAccentArgb))
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(activeTheme.cornerRadiusDp.dp),
            color = Color(activeTheme.surfaceColorArgb).copy(alpha = activeTheme.glassOpacity),
            modifier = Modifier
              .fillMaxWidth()
              .border(
                1.dp,
                Color.White.copy(alpha = activeTheme.specularHighlightAlpha),
                RoundedCornerShape(activeTheme.cornerRadiusDp.dp)
              )
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Text(
                  text = "Priya Raman",
                  color = Color(activeTheme.textPrimaryArgb),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold
                )
                Text(
                  text = "+91 98400 12345 • ${activeTheme.sourceLabel}",
                  color = Color(activeTheme.textSecondaryArgb),
                  style = MaterialTheme.typography.labelSmall
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(activeTheme.callButtonColorArgb)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                }
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(activeTheme.declineButtonColorArgb)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    }

    // All 10 Built-in Presets
    item {
      StudioSectionCard("Built-In Theme Presets (${SonicThemePresets.builtIns.size})") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(SonicThemePresets.builtIns, key = { it.id }) { preset ->
            val selected = activeTheme.id == preset.id
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = Color(preset.surfaceColorArgb),
              modifier = Modifier
                .border(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) Color(preset.primaryColorArgb) else Color(preset.dividerColorArgb),
                  shape = RoundedCornerShape(16.dp)
                )
                .clickable { onApplyTheme(preset) }
                .testTag("preset_theme_${preset.id}")
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.backgroundColorArgb)))
                  Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.primaryColorArgb)))
                  Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.accentColorArgb)))
                  Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.callButtonColorArgb)))
                }
                Text(
                  text = preset.name,
                  color = Color(preset.textPrimaryArgb),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
              }
            }
          }
        }
      }
    }

    // Per-Screen Background & Target Customization
    item {
      StudioSectionCard("Per-Screen Background & Global Apply") {
        Text(
          "Select Global or an individual screen to attach a gallery photo wallpaper or customize its layer.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(ThemeTargetScreen.entries) { scr ->
            FilterChip(
              selected = selectedTargetScreen == scr,
              onClick = { selectedTargetScreen = scr },
              label = { Text(scr.label, maxLines = 1) }
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = {
              screenBgPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
            modifier = Modifier
              .weight(1f)
              .testTag("studio_pick_screen_wallpaper_btn")
          ) {
            Icon(Icons.Default.Wallpaper, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Set Photo Background", color = Color.Black)
          }
          if (targetResolved.bgImage?.hasImage == true) {
            OutlinedButton(onClick = { onClearScreenBgPhoto(selectedTargetScreen) }) {
              Text("Clear")
            }
          }
        }
        if (selectedTargetScreen != ThemeTargetScreen.GLOBAL) {
          OutlinedButton(
            onClick = { onApplyScreenGlobally(selectedTargetScreen) },
            modifier = Modifier.fillMaxWidth()
          ) {
            Text("Apply ${selectedTargetScreen.label} Style Globally")
          }
        }
      }
    }

    // Liquid Glass, Specular Rim, Typography & Dynamic Color Controls
    item {
      StudioSectionCard("Liquid Glass, Typography & Material You") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Android 12+ Dynamic Colors", style = MaterialTheme.typography.bodyMedium)
              Text("Follow system wallpaper accent tokens", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = activeTheme.useDynamicSystemColors,
              onCheckedChange = { enabled ->
                onApplyTheme(activeTheme.copy(useDynamicSystemColors = enabled, isBuiltIn = false))
              }
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Liquid Glass Frost & Specular Rims", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = activeTheme.glassEnabled,
            onCheckedChange = { enabled -> onApplyTheme(activeTheme.copy(glassEnabled = enabled, isBuiltIn = false)) }
          )
        }
        Text("Glass Opacity (${(activeTheme.glassOpacity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.glassOpacity,
          onValueChange = { v -> onApplyTheme(activeTheme.copy(glassOpacity = v, isBuiltIn = false)) },
          valueRange = 0.25f..1.0f
        )
        Text("Backdrop Blur (${activeTheme.blurRadiusDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.blurRadiusDp,
          onValueChange = { v -> onApplyTheme(activeTheme.copy(blurRadiusDp = v, isBuiltIn = false)) },
          valueRange = 0f..28f
        )
        Text("Specular Rim Glow (${(activeTheme.specularHighlightAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.specularHighlightAlpha,
          onValueChange = { v -> onApplyTheme(activeTheme.copy(specularHighlightAlpha = v, isBuiltIn = false)) },
          valueRange = 0.05f..0.85f
        )
        Text("Typography Scale (${String.format("%.2fx", activeTheme.fontSizeScale)})", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.fontSizeScale,
          onValueChange = { v -> onApplyTheme(activeTheme.copy(fontSizeScale = v, isBuiltIn = false)) },
          valueRange = 0.85f..1.30f
        )
        Text("Letter Spacing (${String.format("%.2f", activeTheme.letterSpacingSp)} sp)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.letterSpacingSp,
          onValueChange = { v -> onApplyTheme(activeTheme.copy(letterSpacingSp = v, isBuiltIn = false)) },
          valueRange = -0.2f..2.0f
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Bold Typography Mode", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = activeTheme.boldTypography,
            onCheckedChange = { b -> onApplyTheme(activeTheme.copy(boldTypography = b, isBuiltIn = false)) }
          )
        }
      }
    }

    // Photo-to-Theme Generator
    item {
      StudioSectionCard("AI Photo-to-Theme Generator") {
        Text(
          "Pick a photo to extract a cohesive theme palette offline or using a Vision-capable AI model.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          FilterChip(
            selected = preferDarkPhoto,
            onClick = { preferDarkPhoto = true },
            label = { Text("AMOLED Dark Base") }
          )
          FilterChip(
            selected = !preferDarkPhoto,
            onClick = { preferDarkPhoto = false },
            label = { Text("Light Base") }
          )
        }
        Button(
          onClick = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          enabled = !isPhotoThemeGenerating,
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("pick_photo_theme_btn")
        ) {
          Icon(Icons.Default.Image, contentDescription = null, tint = Color.Black)
          Spacer(Modifier.width(8.dp))
          Text(
            if (isPhotoThemeGenerating) "Generating Theme..." else "Choose Photo to Generate Palette",
            color = Color.Black,
            fontWeight = FontWeight.SemiBold
          )
        }
        photoThemeStatus?.let { status ->
          Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
      }
    }

    // Live Token & Dustbin Customization
    item {
      StudioSectionCard("Colors, Shapes & Popup Dustbin") {
        StudioColorPickerRow(
          label = "Primary / Accent",
          selectedArgb = activeTheme.primaryColorArgb,
          onSelect = { c -> onApplyTheme(activeTheme.copy(primaryColorArgb = c, accentColorArgb = c, isBuiltIn = false)) }
        )
        StudioColorPickerRow(
          label = "Background Canvas",
          selectedArgb = activeTheme.backgroundColorArgb,
          onSelect = { c ->
            val dark = isDarkColor(c)
            onApplyTheme(
              activeTheme.copy(
                backgroundColorArgb = c,
                isDark = dark,
                textPrimaryArgb = if (dark) 0xFFFFFFFFL else 0xFF111316L,
                textSecondaryArgb = if (dark) 0xFF9AA0A6L else 0xFF5F6368L,
                dialpadTextColorArgb = if (dark) 0xFFFFFFFFL else 0xFF111316L,
                isBuiltIn = false
              )
            )
          }
        )
        StudioColorPickerRow(
          label = "Card / Dialpad Surface",
          selectedArgb = activeTheme.surfaceColorArgb,
          onSelect = { c -> onApplyTheme(activeTheme.copy(surfaceColorArgb = c, dialpadButtonColorArgb = c, isBuiltIn = false)) }
        )
        StudioColorPickerRow(
          label = "Call Button Color",
          selectedArgb = activeTheme.callButtonColorArgb,
          onSelect = { c -> onApplyTheme(activeTheme.copy(callButtonColorArgb = c, isBuiltIn = false)) }
        )
        StudioColorPickerRow(
          label = "Popup Dustbin Accent",
          selectedArgb = activeTheme.dustbinAccentArgb,
          onSelect = { c -> onApplyTheme(activeTheme.copy(dustbinAccentArgb = c, isBuiltIn = false)) }
        )

        Text("Dialpad Key Shape", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          DialpadShapeStyle.entries.forEach { shape ->
            FilterChip(
              selected = activeTheme.dialpadShapeStyle == shape,
              onClick = { onApplyTheme(activeTheme.copy(dialpadShapeStyle = shape, isBuiltIn = false)) },
              label = { Text(shape.label) }
            )
          }
        }
        Text("Card Corner Radius (${activeTheme.cornerRadiusDp} dp)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.cornerRadiusDp.toFloat(),
          onValueChange = { v -> onApplyTheme(activeTheme.copy(cornerRadiusDp = v.toInt(), isBuiltIn = false)) },
          valueRange = 4f..34f
        )
        Text("Dynamic Island Corner Radius (${activeTheme.dynamicIslandCornerRadiusDp} dp)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.dynamicIslandCornerRadiusDp.toFloat(),
          onValueChange = { v -> onApplyTheme(activeTheme.copy(dynamicIslandCornerRadiusDp = v.toInt(), isBuiltIn = false)) },
          valueRange = 12f..36f
        )
        Text("Dustbin Size (${activeTheme.dustbinSizeDp} dp)", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = activeTheme.dustbinSizeDp.toFloat(),
          onValueChange = { v -> onApplyTheme(activeTheme.copy(dustbinSizeDp = v.toInt(), isBuiltIn = false)) },
          valueRange = 44f..80f
        )
      }
    }

    // Save / Duplicate / Import / Export / Share JSON
    item {
      StudioSectionCard("Save, Duplicate, Share & Export JSON") {
        OutlinedTextField(
          value = customNameDraft,
          onValueChange = { customNameDraft = it.take(40) },
          label = { Text("Theme Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              onSaveCustomTheme(activeTheme.copy(name = customNameDraft.ifBlank { "Custom Theme" }))
            },
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
            modifier = Modifier.testTag("save_custom_theme_btn")
          ) {
            Icon(Icons.Default.Save, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save", color = Color.Black)
          }
          OutlinedButton(onClick = { onDuplicateTheme(activeTheme) }) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Duplicate")
          }
          OutlinedButton(
            onClick = { showImportDialog = true },
            modifier = Modifier.testTag("import_theme_json_btn")
          ) {
            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Import")
          }
          OutlinedButton(
            onClick = { showExportDialog = true },
            modifier = Modifier.testTag("export_theme_json_btn")
          ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Export / Share")
          }
        }
      }
    }

    // Saved Themes Library
    if (savedThemes.isNotEmpty()) {
      item {
        StudioSectionCard("My Saved Themes (${savedThemes.size})") {
          savedThemes.forEach { item ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onApplyTheme(item) }
                .padding(vertical = 6.dp, horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(item.primaryColorArgb))
                  .border(1.dp, Color(item.dividerColorArgb), CircleShape)
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                  "v${item.version} • ${item.sourceLabel}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              if (activeTheme.id == item.id) {
                Text("Active", color = sonic.callGreen, style = MaterialTheme.typography.labelMedium)
              }
              IconButton(onClick = {
                renameTarget = item
                renameDraft = item.name
              }) {
                Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename saved theme")
              }
              IconButton(onClick = { onDeleteSavedTheme(item.id) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete saved theme", tint = sonic.declineRed)
              }
            }
          }
        }
      }
    }

    // Online Theme Catalogue
    item {
      StudioSectionCard("Online Theme Catalogue (HTTPS JSON)") {
        Text(
          "Fetch verified JSON themes without rebuilding APK. Cached catalogue remains available offline.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = manifestUrlDraft,
          onValueChange = { manifestUrlDraft = it },
          label = { Text("HTTPS Theme Catalogue URL") },
          placeholder = { Text("https://example.com/sonic-themes.json") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("remote_theme_url_input")
        )
        Button(
          onClick = { onFetchRemoteThemes(manifestUrlDraft.trim()) },
          enabled = !isRemoteLoading,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("fetch_remote_themes_btn")
        ) {
          Icon(Icons.Default.CloudDownload, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(if (isRemoteLoading) "Fetching Catalogue..." else "Fetch / Refresh Themes")
        }
        remoteThemeStatus?.let { msg ->
          Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        remoteThemes.forEach { remote ->
          val installed = savedThemes.firstOrNull { it.id == remote.id }
          val hasUpdate = installed != null && remote.version > installed.version
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
              Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(remote.config.primaryColorArgb)))
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(remote.name, style = MaterialTheme.typography.titleSmall)
                Text(
                  "v${remote.version} • ${remote.author}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              TextButton(onClick = { onApplyRemoteTheme(remote) }) {
                Text(if (hasUpdate) "Update" else if (installed != null) "Apply" else "Install")
              }
              if (installed != null) {
                IconButton(onClick = { onDeleteRemoteTheme(remote.id) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Remove remote theme", tint = sonic.declineRed)
                }
              }
            }
          }
        }
      }
    }
  }

  pendingPhotoUri?.let { uri ->
    AlertDialog(
      onDismissRequest = { pendingPhotoUri = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Choose Photo-to-Theme Mode") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Extract a theme palette locally on this device (0 bytes uploaded), or send a downscaled photo to your configured Vision AI model.")
          if (!hasAiKeyConfigured) {
            Text(
              "Online AI (${settings.aiProvider.label}) has no API key saved yet — offline extraction works immediately.",
              style = MaterialTheme.typography.labelSmall,
              color = sonic.warningAmber
            )
          }
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (hasAiKeyConfigured) {
            TextButton(onClick = {
              pendingPhotoUri = null
              onGenerateAiPhotoTheme(uri, preferDarkPhoto)
            }) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Consent & Use AI")
            }
          }
          Button(
            onClick = {
              pendingPhotoUri = null
              onExtractOfflinePhotoTheme(uri, preferDarkPhoto)
            },
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
          ) {
            Text("Offline Local", color = Color.Black)
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancel") }
      }
    )
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Rename Saved Theme") },
      text = {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it.take(40) },
          label = { Text("New Theme Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (renameDraft.isNotBlank()) {
              onRenameSavedTheme(target.id, renameDraft)
            }
            renameTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
        ) {
          Text("Save Name", color = Color.Black)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      }
    )
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false; importError = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Import Theme JSON (v1 / v2)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = importJsonInput,
            onValueChange = { importJsonInput = it; importError = null },
            label = { Text("Paste Sonic Theme JSON") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
          )
          importError?.let { err ->
            Text(err, color = sonic.declineRed, style = MaterialTheme.typography.labelSmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val res = onImportThemeJson(importJsonInput)
            res.onSuccess {
              showImportDialog = false
              importJsonInput = ""
              importError = null
            }.onFailure {
              importError = it.message ?: "Invalid theme JSON"
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
        ) {
          Text("Validate & Apply", color = Color.Black)
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false; importError = null }) { Text("Cancel") }
      }
    )
  }

  if (showExportDialog) {
    val exportedJson = remember(activeTheme) { ThemeJsonSerializer.toJson(activeTheme) }
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Export / Share Theme JSON") },
      text = {
        Text(
          text = exportedJson,
          style = MaterialTheme.typography.labelSmall,
          maxLines = 14,
          overflow = TextOverflow.Ellipsis
        )
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Sonic AI Dialer Theme: ${activeTheme.name}")
                putExtra(Intent.EXTRA_TEXT, exportedJson)
              }
              context.startActivity(Intent.createChooser(shareIntent, "Share Theme JSON"))
              showExportDialog = false
            }
          ) {
            Text("Share")
          }
          Button(
            onClick = {
              clipboard.setText(AnnotatedString(exportedJson))
              showExportDialog = false
            },
            colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
          ) {
            Text("Copy JSON", color = Color.Black)
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { showExportDialog = false }) { Text("Close") }
      }
    )
  }
}

@Composable
private fun StudioSectionCard(
  title: String,
  content: @Composable () -> Unit
) {
  LiquidGlassSurface(
    cornerRadius = 20.dp,
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
      content()
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioColorPickerRow(
  label: String,
  selectedArgb: Long,
  onSelect: (Long) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      STUDIO_SWATCHES.forEach { argb ->
        val selected = argb == selectedArgb
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
              width = if (selected) 2.5.dp else 1.dp,
              color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
              shape = CircleShape
            )
            .clickable { onSelect(argb) }
        )
      }
    }
  }
}

private fun isDarkColor(argb: Long): Boolean {
  val r = ((argb shr 16) and 0xFF) / 255.0
  val g = ((argb shr 8) and 0xFF) / 255.0
  val b = (argb and 0xFF) / 255.0
  val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
  return lum < 0.45
}
