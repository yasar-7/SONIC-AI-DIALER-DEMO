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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.theme.ElementTextAlignment
import com.example.sonicdialer.theme.ElementTypographyConfig
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.TextTransformMode
import com.example.sonicdialer.theme.TypographyPresetId
import com.example.sonicdialer.theme.TypographyPresets
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypographyFontStudioScreen(
  activeTheme: SonicThemeConfig,
  customFonts: List<CustomFontEntity>,
  fontEngine: FontEngine,
  onUpdateTheme: (SonicThemeConfig, String) -> Unit,
  onOpenFontLibrary: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  var selectedElement by remember { mutableStateOf(TextElementId.CALLER_NAME) }

  val currentStyle = remember(activeTheme, selectedElement) {
    activeTheme.resolveTextStyle(selectedElement)
  }

  val updateStyle: ((ElementTypographyConfig) -> ElementTypographyConfig) -> Unit = { transform ->
    val nextStyle = ElementTypographyConfig.sanitize(transform(currentStyle))
    val nextMap = activeTheme.elementTypography.toMutableMap().apply {
      put(selectedElement, nextStyle)
    }
    onUpdateTheme(
      activeTheme.copy(
        isBuiltIn = false,
        typographyPreset = TypographyPresetId.CUSTOM,
        elementTypography = nextMap
      ),
      "Updated typography for ${selectedElement.label}"
    )
  }

  val weightSupport = remember(currentStyle.fontId, currentStyle.weight, customFonts) {
    fontEngine.resolveWeightSupport(currentStyle.fontId, currentStyle.weight, customFonts)
  }

  val resolvedFontFamily = remember(currentStyle.fontId, customFonts) {
    fontEngine.resolveComposeFontFamily(currentStyle.fontId, customFonts, FontFamily.Default)
  }

  BackHandler { onBack() }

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("typo_studio_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Spacer(Modifier.width(4.dp))
          Text("Typography & Fonts", style = MaterialTheme.typography.headlineSmall)
        }
        Button(
          onClick = onOpenFontLibrary,
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
          modifier = Modifier.testTag("open_font_library_btn")
        ) {
          Text("Font Library (${customFonts.size})", color = Color.Black)
        }
      }
    }

    // Live Preview Card
    item {
      val sampleRaw = when (selectedElement) {
        TextElementId.CALLER_NAME -> "Ananya Krishnan"
        TextElementId.CALLER_NUMBER -> "+91 98765 43210"
        TextElementId.CALL_STATUS -> "02:48 • HD Voice"
        TextElementId.INCOMING_LABEL -> "Incoming Call • SIM 1"
        TextElementId.DIALPAD_NUMBERS -> "1  2  3  •  9"
        TextElementId.DIALPAD_LETTERS -> "ABC   DEF   WXYZ"
        TextElementId.BUTTON_LABELS -> "Answer  •  Decline"
        TextElementId.HOME_HEADINGS -> "Recent Calls & Keypad"
        TextElementId.SETTINGS_HEADINGS -> "Appearance Studio"
        TextElementId.NAV_LABELS -> "Recents  Contacts  Shield"
        TextElementId.APP_TITLE -> activeTheme.appAppearance.logoBranding.brandTitle
        TextElementId.NOTIFICATION_TEXT -> "Incoming call from Ananya"
      }
      val previewText = ElementTypographyConfig.applyTransform(sampleRaw, currentStyle.transform)
      val color = currentStyle.textColorArgb?.let { Color(it) } ?: Color(activeTheme.textPrimaryArgb)
      val align = when (currentStyle.alignment) {
        ElementTextAlignment.START -> TextAlign.Start
        ElementTextAlignment.CENTER -> TextAlign.Center
        ElementTextAlignment.END -> TextAlign.End
      }
      val bgMod = if (currentStyle.textBgColorArgb != null && currentStyle.textBgAlpha > 0.01f) {
        Modifier
          .background(
            Color(currentStyle.textBgColorArgb).copy(alpha = currentStyle.textBgAlpha),
            RoundedCornerShape(10.dp)
          )
          .padding(horizontal = 10.dp, vertical = 6.dp)
      } else Modifier

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(activeTheme.surfaceColorArgb),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(20.dp))
          .testTag("typo_live_preview_card")
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "LIVE PREVIEW • ${selectedElement.label.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = Color(activeTheme.accentColorArgb)
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(activeTheme.backgroundColorArgb), RoundedCornerShape(14.dp))
              .padding(16.dp)
          ) {
            val baseStyle = TextStyle(
              fontFamily = resolvedFontFamily,
              fontWeight = FontWeight(currentStyle.weight),
              fontStyle = if (currentStyle.italic) FontStyle.Italic else FontStyle.Normal,
              fontSize = currentStyle.sizeSp.sp,
              letterSpacing = currentStyle.letterSpacingSp.sp,
              lineHeight = (currentStyle.sizeSp * currentStyle.lineHeightMultiplier).sp,
              textAlign = align,
              shadow = if (currentStyle.shadowEnabled) {
                Shadow(
                  color = Color(currentStyle.shadowColorArgb),
                  offset = Offset(0f, 3f),
                  blurRadius = currentStyle.shadowRadiusDp * 2f
                )
              } else null
            )
            Box(modifier = Modifier.fillMaxWidth().then(bgMod).alpha(currentStyle.opacity)) {
              if (currentStyle.outlineEnabled) {
                Text(
                  text = previewText,
                  style = baseStyle.copy(
                    color = Color(currentStyle.outlineColorArgb),
                    drawStyle = Stroke(width = currentStyle.outlineWidthDp * 2f, join = StrokeJoin.Round)
                  ),
                  modifier = Modifier.fillMaxWidth()
                )
              }
              Text(
                text = previewText,
                style = baseStyle.copy(color = color),
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
          if (weightSupport.isSynthesized) {
            Text(
              "Note: Weight ${weightSupport.requestedWeight} is synthesized cleanly (native file weights: ${weightSupport.availableWeights.joinToString()}).",
              style = MaterialTheme.typography.labelSmall,
              color = sonic.warningAmber
            )
          }
        }
      }
    }

    // Typography Presets (8 Presets)
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Typography Presets", style = MaterialTheme.typography.titleMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TypographyPresetId.entries.forEach { preset ->
              FilterChip(
                selected = activeTheme.typographyPreset == preset,
                onClick = {
                  if (preset != TypographyPresetId.CUSTOM) {
                    val presetMap = TypographyPresets.build(preset)
                    onUpdateTheme(
                      activeTheme.copy(
                        isBuiltIn = false,
                        typographyPreset = preset,
                        elementTypography = presetMap
                      ),
                      "Applied ${preset.label} typography preset"
                    )
                  }
                },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("typo_preset_${preset.name.lowercase()}")
              )
            }
          }
        }
      }
    }

    // Element Selector (12 elements)
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Select Text Element", style = MaterialTheme.typography.titleMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextElementId.entries.forEach { el ->
              FilterChip(
                selected = selectedElement == el,
                onClick = { selectedElement = el },
                label = { Text(el.label) },
                modifier = Modifier.testTag("typo_element_${el.name.lowercase()}")
              )
            }
          }
        }
      }
    }

    // Font Family Selector (Built-in + Imported TTF/OTF)
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Font Family (Built-in & Custom)", style = MaterialTheme.typography.titleMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = currentStyle.fontId.isBlank(),
              onClick = { updateStyle { it.copy(fontId = "") } },
              label = { Text("Theme Default") }
            )
            FontChoice.entries.forEach { choice ->
              val id = "builtin:${choice.name}"
              FilterChip(
                selected = currentStyle.fontId == id,
                onClick = { updateStyle { it.copy(fontId = id) } },
                label = { Text(choice.label) }
              )
            }
            customFonts.forEach { custom ->
              FilterChip(
                selected = currentStyle.fontId == custom.fontId,
                onClick = { updateStyle { it.copy(fontId = custom.fontId) } },
                label = { Text("${custom.displayLabel} (${custom.formatType})") }
              )
            }
          }
        }
      }
    }

    // Weight, Size, Auto-Fit, Spacing, Alignment, Transform
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Weight, Size & Metrics", style = MaterialTheme.typography.titleMedium)

          Text("Weight: ${currentStyle.weight}", style = MaterialTheme.typography.bodyMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(300, 400, 500, 600, 700, 800).forEach { w ->
              FilterChip(
                selected = currentStyle.weight == w,
                onClick = { updateStyle { it.copy(weight = w) } },
                label = { Text("$w") }
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Italic Style", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = currentStyle.italic,
              onCheckedChange = { italic -> updateStyle { it.copy(italic = italic) } }
            )
          }

          Text("Font Size: ${currentStyle.sizeSp.roundToInt()} sp", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = currentStyle.sizeSp,
            onValueChange = { s -> updateStyle { it.copy(sizeSp = s) } },
            valueRange = 9f..46f
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Auto-Fit Bounds (Min / Max sp)", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = currentStyle.autoFit,
              onCheckedChange = { on -> updateStyle { it.copy(autoFit = on) } }
            )
          }
          if (currentStyle.autoFit) {
            Text(
              "Min: ${currentStyle.minSizeSp.roundToInt()} sp • Max: ${currentStyle.maxSizeSp.roundToInt()} sp",
              style = MaterialTheme.typography.labelSmall
            )
            Slider(
              value = currentStyle.minSizeSp,
              onValueChange = { v -> updateStyle { it.copy(minSizeSp = v) } },
              valueRange = 8f..30f
            )
            Slider(
              value = currentStyle.maxSizeSp,
              onValueChange = { v -> updateStyle { it.copy(maxSizeSp = v) } },
              valueRange = 14f..54f
            )
          }

          Text("Letter Spacing: ${"%.2f".format(currentStyle.letterSpacingSp)} sp", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = currentStyle.letterSpacingSp,
            onValueChange = { v -> updateStyle { it.copy(letterSpacingSp = v) } },
            valueRange = -1.0f..4.0f
          )

          Text("Line Height Multiplier: ${"%.2f".format(currentStyle.lineHeightMultiplier)}x", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = currentStyle.lineHeightMultiplier,
            onValueChange = { v -> updateStyle { it.copy(lineHeightMultiplier = v) } },
            valueRange = 0.9f..2.0f
          )

          Text("Alignment & Case Transform", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ElementTextAlignment.entries.forEach { al ->
              FilterChip(
                selected = currentStyle.alignment == al,
                onClick = { updateStyle { it.copy(alignment = al) } },
                label = { Text(al.label) }
              )
            }
          }
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextTransformMode.entries.forEach { tm ->
              FilterChip(
                selected = currentStyle.transform == tm,
                onClick = { updateStyle { it.copy(transform = tm) } },
                label = { Text(tm.label) }
              )
            }
          }
        }
      }
    }

    // Color, Opacity, Shadow, Outline, Text Backdrop
    item {
      val paletteColors = listOf(
        null to "Default",
        0xFFFFFFFFL to "White",
        0xFF00E676L to "Emerald",
        0xFF64D2FFL to "Cyan",
        0xFFFFD600L to "Amber",
        0xFFFF453AL to "Coral",
        0xFFB388FFL to "Violet",
        0xFF0E1726L to "Ink"
      )
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Color, Shadow, Outline & Background", style = MaterialTheme.typography.titleMedium)

          FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            paletteColors.forEach { (argb, label) ->
              val selected = currentStyle.textColorArgb == argb
              val chipColor = argb?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurface
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .background(chipColor, CircleShape)
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) sonic.callGreen else sonic.dividerSubtle,
                    shape = CircleShape
                  )
                  .clickable { updateStyle { it.copy(textColorArgb = argb) } },
                contentAlignment = Alignment.Center
              ) {
                if (argb == null) {
                  Text("Auto", fontSize = 9.sp, color = MaterialTheme.colorScheme.surface)
                }
              }
            }
          }

          Text("Opacity: ${(currentStyle.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = currentStyle.opacity,
            onValueChange = { v -> updateStyle { it.copy(opacity = v) } },
            valueRange = 0.2f..1.0f
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Text Shadow", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = currentStyle.shadowEnabled,
              onCheckedChange = { on -> updateStyle { it.copy(shadowEnabled = on) } }
            )
          }
          if (currentStyle.shadowEnabled) {
            Slider(
              value = currentStyle.shadowRadiusDp,
              onValueChange = { v -> updateStyle { it.copy(shadowRadiusDp = v) } },
              valueRange = 1f..16f
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Text Outline (Stroke)", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = currentStyle.outlineEnabled,
              onCheckedChange = { on -> updateStyle { it.copy(outlineEnabled = on) } }
            )
          }
          if (currentStyle.outlineEnabled) {
            Slider(
              value = currentStyle.outlineWidthDp,
              onValueChange = { v -> updateStyle { it.copy(outlineWidthDp = v) } },
              valueRange = 0.5f..5f
            )
          }

          Text("Text Backdrop Pill Alpha: ${(currentStyle.textBgAlpha * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = currentStyle.textBgAlpha,
            onValueChange = { a ->
              updateStyle {
                it.copy(
                  textBgColorArgb = it.textBgColorArgb ?: 0xFF000000L,
                  textBgAlpha = a
                )
              }
            },
            valueRange = 0f..0.95f
          )

          OutlinedButton(
            onClick = {
              val nextMap = activeTheme.elementTypography.toMutableMap().apply { remove(selectedElement) }
              onUpdateTheme(
                activeTheme.copy(isBuiltIn = false, elementTypography = nextMap),
                "Reset ${selectedElement.label} typography"
              )
            },
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reset ${selectedElement.label} to Preset Default")
          }
        }
      }
    }
  }
}
