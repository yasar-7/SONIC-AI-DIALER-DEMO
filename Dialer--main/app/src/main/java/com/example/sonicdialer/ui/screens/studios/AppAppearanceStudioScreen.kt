package com.example.sonicdialer.ui.screens.studios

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.RestartAlt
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.theme.AppAppearanceConfig
import com.example.sonicdialer.theme.AppAppearancePresetId
import com.example.sonicdialer.theme.AppColorPaletteConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeJsonSerializer
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.SonicBrandBadge
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

private data class PaletteSlotDescriptor(
  val label: String,
  val get: (AppColorPaletteConfig) -> Long,
  val set: (AppColorPaletteConfig, Long) -> AppColorPaletteConfig
)

private val PALETTE_SLOTS = listOf(
  PaletteSlotDescriptor("Primary", { it.primaryArgb }, { p, c -> p.copy(primaryArgb = c) }),
  PaletteSlotDescriptor("Secondary", { it.secondaryArgb }, { p, c -> p.copy(secondaryArgb = c) }),
  PaletteSlotDescriptor("Accent", { it.accentArgb }, { p, c -> p.copy(accentArgb = c) }),
  PaletteSlotDescriptor("Background", { it.backgroundArgb }, { p, c -> p.copy(backgroundArgb = c) }),
  PaletteSlotDescriptor("Surface", { it.surfaceArgb }, { p, c -> p.copy(surfaceArgb = c) }),
  PaletteSlotDescriptor("Card", { it.cardArgb }, { p, c -> p.copy(cardArgb = c) }),
  PaletteSlotDescriptor("Text Primary", { it.textPrimaryArgb }, { p, c -> p.copy(textPrimaryArgb = c) }),
  PaletteSlotDescriptor("Text Secondary", { it.textSecondaryArgb }, { p, c -> p.copy(textSecondaryArgb = c) }),
  PaletteSlotDescriptor("Icon", { it.iconArgb }, { p, c -> p.copy(iconArgb = c) }),
  PaletteSlotDescriptor("Button", { it.buttonArgb }, { p, c -> p.copy(buttonArgb = c) }),
  PaletteSlotDescriptor("Border", { it.borderArgb }, { p, c -> p.copy(borderArgb = c) }),
  PaletteSlotDescriptor("Selected", { it.selectedStateArgb }, { p, c -> p.copy(selectedStateArgb = c) }),
  PaletteSlotDescriptor("Nav Bar", { it.navBarArgb }, { p, c -> p.copy(navBarArgb = c) }),
  PaletteSlotDescriptor("Status Bar", { it.statusBarArgb }, { p, c -> p.copy(statusBarArgb = c) }),
  PaletteSlotDescriptor("Dialog", { it.dialogArgb }, { p, c -> p.copy(dialogArgb = c) }),
  PaletteSlotDescriptor("Bottom Nav", { it.bottomNavArgb }, { p, c -> p.copy(bottomNavArgb = c) })
)

private val QUICK_COLOR_PICKS = listOf(
  0xFF32D74BL, 0xFF00C853L, 0xFF64D2FFL, 0xFF40C4FFL,
  0xFFB388FFL, 0xFFEA80FCL, 0xFFFF453AL, 0xFFFFB300L,
  0xFF000000L, 0xFF040811L, 0xFF101928L, 0xFF1A263BL,
  0xFF2B3A52L, 0xFFA6B6CCL, 0xFFF7FAFFL, 0xFFFFFFFFL
)

private fun presetPaletteFor(preset: AppAppearancePresetId): AppColorPaletteConfig = when (preset) {
  AppAppearancePresetId.AMOLED -> AppColorPaletteConfig(
    overrideActive = true,
    primaryArgb = 0xFF00E676L,
    secondaryArgb = 0xFF00B0FFL,
    accentArgb = 0xFF00E676L,
    backgroundArgb = 0xFF000000L,
    surfaceArgb = 0xFF080A0EL,
    cardArgb = 0xFF11141BL,
    textPrimaryArgb = 0xFFFFFFFFL,
    textSecondaryArgb = 0xFF9EA7B4L,
    iconArgb = 0xFFFFFFFFL,
    buttonArgb = 0xFF00C853L,
    borderArgb = 0xFF1E2430L,
    selectedStateArgb = 0xFF00E676L,
    navBarArgb = 0xFF000000L,
    statusBarArgb = 0xFF000000L,
    dialogArgb = 0xFF10131AL,
    bottomNavArgb = 0xFF07090DL
  )
  AppAppearancePresetId.CLASSIC -> AppColorPaletteConfig(
    overrideActive = true,
    primaryArgb = 0xFF1E88E5L,
    secondaryArgb = 0xFF00C853L,
    accentArgb = 0xFF1E88E5L,
    backgroundArgb = 0xFF0B111AL,
    surfaceArgb = 0xFF141D2BL,
    cardArgb = 0xFF1D293CL,
    bottomNavArgb = 0xFF121A26L
  )
  AppAppearancePresetId.MINIMAL -> AppColorPaletteConfig(
    overrideActive = true,
    primaryArgb = 0xFFE5E9F0L,
    secondaryArgb = 0xFF88C0D0L,
    accentArgb = 0xFF88C0D0L,
    backgroundArgb = 0xFF0E1014L,
    surfaceArgb = 0xFF16191FL,
    cardArgb = 0xFF1F232BL,
    globalOpacity = 0.96f
  )
  AppAppearancePresetId.MODERN -> AppColorPaletteConfig(
    overrideActive = true,
    primaryArgb = 0xFFB388FFL,
    secondaryArgb = 0xFF64D2FFL,
    accentArgb = 0xFFEA80FCL,
    backgroundArgb = 0xFF0B0618L,
    surfaceArgb = 0xFF17102BL,
    cardArgb = 0xFF221840L,
    selectedStateArgb = 0xFFEA80FCL,
    bottomNavArgb = 0xFF120C22L
  )
  else -> AppColorPaletteConfig(overrideActive = preset != AppAppearancePresetId.LIQUID_GLASS)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppAppearanceStudioScreen(
  activeTheme: SonicThemeConfig,
  onUpdateTheme: (SonicThemeConfig) -> Unit,
  onOpenTypographyStudio: () -> Unit,
  onOpenHomeLayoutStudio: () -> Unit,
  onOpenLogoBrandingStudio: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  val appearance = activeTheme.appAppearance
  val palette = activeTheme.resolveEffectiveColorPalette()
  var activeSlotIndex by remember { mutableIntStateOf(-1) }
  var hexDraft by remember { mutableStateOf("") }
  var tempColor by remember { mutableLongStateOf(0xFF64D2FFL) }

  fun updatePalette(presetId: AppAppearancePresetId = AppAppearancePresetId.CUSTOM, next: AppColorPaletteConfig) {
    onUpdateTheme(
      activeTheme.copy(
        isBuiltIn = false,
        appAppearance = appearance.copy(
          presetId = presetId,
          colorPalette = AppColorPaletteConfig.sanitize(next)
        )
      )
    )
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("appearance_studio_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("App Appearance Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "16 independent UI color slots, presets, home layout & branding",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(onClick = {
          onUpdateTheme(activeTheme.copy(isBuiltIn = false, appAppearance = AppAppearanceConfig()))
        }) {
          Icon(Icons.Default.RestartAlt, contentDescription = "Reset Appearance")
        }
      }
    }

    // Live Multi-Component App Preview
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(Color(palette.backgroundArgb))
          .border(1.dp, Color(palette.borderArgb), RoundedCornerShape(22.dp))
          .padding(14.dp)
          .testTag("appearance_live_preview")
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(Color(palette.navBarArgb))
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              SonicBrandBadge(branding = appearance.logoBranding, size = 28.dp)
              Text(appearance.logoBranding.brandTitle, color = Color(palette.textPrimaryArgb), fontWeight = FontWeight.Bold)
            }
            Text("LIVE UI", color = Color(palette.accentArgb), style = MaterialTheme.typography.labelSmall)
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(Color(palette.cardArgb).copy(alpha = palette.globalOpacity))
              .border(1.dp, Color(palette.borderArgb), RoundedCornerShape(16.dp))
              .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Card Surface Preview", color = Color(palette.textPrimaryArgb), fontWeight = FontWeight.SemiBold)
              Text("Secondary metadata & icon tint", color = Color(palette.textSecondaryArgb), style = MaterialTheme.typography.labelSmall)
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(palette.buttonArgb))
                .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.Call, contentDescription = null, tint = Color(palette.iconArgb), modifier = Modifier.size(14.dp))
                Text("Call", color = Color(palette.iconArgb), style = MaterialTheme.typography.labelSmall)
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(50))
              .background(Color(palette.bottomNavArgb))
              .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            Text("Keypad", color = Color(palette.selectedStateArgb), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
            Text("Recents", color = Color(palette.textSecondaryArgb), style = MaterialTheme.typography.labelSmall)
            Text("Contacts", color = Color(palette.textSecondaryArgb), style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }

    // Presets & Override Toggle
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Appearance Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppAppearancePresetId.entries.forEach { preset ->
              FilterChip(
                selected = appearance.presetId == preset,
                onClick = {
                  if (preset == AppAppearancePresetId.CUSTOM) {
                    updatePalette(preset, palette.copy(overrideActive = true))
                  } else {
                    updatePalette(preset, presetPaletteFor(preset))
                  }
                },
                label = { Text(preset.label) }
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Override Active Theme Colors", style = MaterialTheme.typography.bodyMedium)
              Text("Applies all 16 custom color slots globally", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = appearance.colorPalette.overrideActive,
              onCheckedChange = { enabled ->
                updatePalette(
                  if (enabled) appearance.presetId else AppAppearancePresetId.LIQUID_GLASS,
                  palette.copy(overrideActive = enabled)
                )
              }
            )
          }

          Text("Global Surface Opacity (${(palette.globalOpacity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = palette.globalOpacity,
            onValueChange = { v -> updatePalette(AppAppearancePresetId.CUSTOM, palette.copy(overrideActive = true, globalOpacity = v)) },
            valueRange = 0.45f..1.0f
          )
        }
      }
    }

    // 16 Independent Color Slots
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("16 Independent Color Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            PALETTE_SLOTS.forEachIndexed { idx, slot ->
              val currentColor = slot.get(palette)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                  .clickable {
                    activeSlotIndex = idx
                    tempColor = currentColor
                    hexDraft = ThemeJsonSerializer.argbToHex(currentColor)
                  }
                  .padding(horizontal = 10.dp, vertical = 8.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(currentColor))
                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                )
                Text(slot.label, style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }
    }

    // Sub-Studio Launchers
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Connected Appearance Studios", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          OutlinedButton(onClick = onOpenTypographyStudio, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.FontDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Typography & Custom Font Studio")
          }
          OutlinedButton(onClick = onOpenHomeLayoutStudio, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.DashboardCustomize, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Home Screen Layout & Navigation Studio")
          }
          OutlinedButton(onClick = onOpenLogoBrandingStudio, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Logo & App Branding Studio")
          }
        }
      }
    }
  }

  if (activeSlotIndex in PALETTE_SLOTS.indices) {
    val slot = PALETTE_SLOTS[activeSlotIndex]
    AlertDialog(
      onDismissRequest = { activeSlotIndex = -1 },
      title = { Text("Edit ${slot.label} Color") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(tempColor))
              .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
          )
          OutlinedTextField(
            value = hexDraft,
            onValueChange = { raw ->
              hexDraft = raw
              val cleaned = raw.trim().removePrefix("#")
              if (cleaned.length == 6 || cleaned.length == 8) {
                runCatching {
                  val parsed = cleaned.toLong(16)
                  tempColor = if (cleaned.length == 6) (0xFF000000L or parsed) else parsed
                }
              }
            },
            label = { Text("Hex (#AARRGGBB or #RRGGBB)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_COLOR_PICKS.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (tempColor == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                  .clickable {
                    tempColor = argb
                    hexDraft = ThemeJsonSerializer.argbToHex(argb)
                  }
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val nextPalette = slot.set(palette.copy(overrideActive = true), tempColor)
            updatePalette(AppAppearancePresetId.CUSTOM, nextPalette)
            activeSlotIndex = -1
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
        ) { Text("Apply", color = Color.Black) }
      },
      dismissButton = {
        TextButton(onClick = { activeSlotIndex = -1 }) { Text("Cancel") }
      }
    )
  }
}
