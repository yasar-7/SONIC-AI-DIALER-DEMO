package com.example.sonicdialer.ui.screens.studios

import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.local.CustomFontEntity
import com.example.sonicdialer.data.model.FontChoice
import com.example.sonicdialer.theme.DialPadDesignConfig
import com.example.sonicdialer.theme.DialPadWallpaperPlacement
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.FontEngine
import com.example.sonicdialer.theme.ImageFitMode
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.sonicdialer.ui.components.ColorContrastMath
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val DIALPAD_SWATCHES = listOf(
  0xFF131D2DL, 0xFF0A0D12L, 0xFF1F2A3DL, 0xFFFFFFFFL,
  0xFF00C853L, 0xFF64D2FFL, 0xFFB388FFL, 0xFFFF453AL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialPadWallpaperStudioScreen(
  activeTheme: SonicThemeConfig,
  customFonts: List<CustomFontEntity>,
  fontEngine: FontEngine,
  lowRamMode: Boolean,
  onUpdateTheme: (SonicThemeConfig) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sonic = LocalSonicColors.current
  val design = activeTheme.dialPadDesign
  val bg = design.wallpaper
  var previewDigits by remember { mutableStateOf("9840") }
  var statusMsg by remember { mutableStateOf<String?>(null) }

  val wallpaperPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        ThemeAssetStorage.importPickedImage(context, uri, prefix = "dialpad_wp").onSuccess { path ->
          val nextBg = (design.wallpaper ?: ImageTransformConfig()).copy(imagePath = path)
          onUpdateTheme(
            activeTheme.copy(
              isBuiltIn = false,
              dialPadDesign = DialPadDesignConfig.sanitize(design.copy(wallpaper = nextBg))
            )
          )
          statusMsg = "Imported dial pad wallpaper."
        }.onFailure { err ->
          statusMsg = "Import failed: ${err.message}"
        }
      }
    }
  }

  fun updateDesign(transform: (DialPadDesignConfig) -> DialPadDesignConfig) {
    onUpdateTheme(
      activeTheme.copy(
        isBuiltIn = false,
        dialPadDesign = DialPadDesignConfig.sanitize(transform(design))
      )
    )
  }

  fun updateWallpaper(transform: (ImageTransformConfig) -> ImageTransformConfig) {
    val base = design.wallpaper ?: ImageTransformConfig()
    updateDesign { it.copy(wallpaper = ImageTransformConfig.sanitize(transform(base))) }
  }

  val numTypo = activeTheme.resolveTextStyle(TextElementId.DIALPAD_NUMBERS)
  val letTypo = activeTheme.resolveTextStyle(TextElementId.DIALPAD_LETTERS)
  val numFontFamily = remember(numTypo.fontId, customFonts) {
    fontEngine.resolveComposeFontFamily(numTypo.fontId, customFonts, sonic.settings.numberFont.toFontFamily())
  }
  val letFontFamily = remember(letTypo.fontId, customFonts) {
    fontEngine.resolveComposeFontFamily(letTypo.fontId, customFonts, sonic.settings.contactFont.toFontFamily())
  }

  val rawKeyBg = Color(design.keyBgColorArgb ?: activeTheme.dialpadButtonColorArgb)
  val rawNumColor = Color(design.numberColorArgb ?: activeTheme.dialpadTextColorArgb)
  val resolvedNumColor = if (design.autoContrastText) {
    ColorContrastMath.ensureContrastTextColor(rawNumColor, rawKeyBg, activeTheme.isDark)
  } else rawNumColor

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("dialpad_studio_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("Dial Pad & Wallpaper Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Custom wallpaper, saturation, WCAG contrast & key geometry",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(
          onClick = {
            onUpdateTheme(activeTheme.copy(isBuiltIn = false, dialPadDesign = DialPadDesignConfig()))
            statusMsg = "Reset dial pad design to defaults."
          },
          modifier = Modifier.testTag("dialpad_studio_reset_btn")
        ) {
          Icon(Icons.Default.RestartAlt, contentDescription = "Reset Dial Pad Design")
        }
      }
    }

    // Live Interactive Dial Pad Preview
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(310.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(Color(activeTheme.backgroundColorArgb))
          .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
          .testTag("dialpad_studio_live_preview")
      ) {
        if (design.wallpaperPlacement == DialPadWallpaperPlacement.FULL_SCREEN && bg != null && bg.hasImage) {
          ThemeBackgroundImageLayer(transform = bg, lowRamMode = lowRamMode)
        }
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = previewDigits.ifBlank { "Tap keys to test" },
            color = resolvedNumColor,
            fontFamily = numFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
          )

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .padding(top = 6.dp)
              .clip(RoundedCornerShape(20.dp))
          ) {
            if (design.wallpaperPlacement == DialPadWallpaperPlacement.DIALPAD_ONLY && bg != null && bg.hasImage) {
              ThemeBackgroundImageLayer(transform = bg, lowRamMode = lowRamMode)
            }
            if (bg != null && bg.hasImage && design.amoledDarken > 0.01f) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Color.Black.copy(alpha = design.amoledDarken))
              )
            }
            val keyShape = when (design.keyShape) {
              DialpadShapeStyle.CIRCLE -> CircleShape
              DialpadShapeStyle.OVAL -> RoundedCornerShape(percent = 45)
              DialpadShapeStyle.PILL -> RoundedCornerShape(50)
              DialpadShapeStyle.SQUIRCLE, DialpadShapeStyle.CUSTOM ->
                RoundedCornerShape(design.keyCornerRadiusDp.dp)
            }
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
              verticalArrangement = Arrangement.spacedBy((design.keySpacingDp * 0.55f).dp, Alignment.CenterVertically),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              val rows = listOf(
                listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                listOf("*" to "", "0" to "+", "#" to "")
              )
              rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy((design.keySpacingDp * 0.7f).dp)) {
                  r.forEach { (d, sub) ->
                    Box(
                      modifier = Modifier
                        .size(width = (design.keyWidthDp * 0.76f).dp, height = (design.keyHeightDp * 0.66f).dp)
                        .clip(keyShape)
                        .background(rawKeyBg.copy(alpha = design.keyAlpha))
                        .border(design.keyBorderWidthDp.dp, Color(design.keyBorderColorArgb ?: 0x33FFFFFFL), keyShape)
                        .clickable { if (previewDigits.length < 14) previewDigits += d },
                      contentAlignment = Alignment.Center
                    ) {
                      Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d, fontFamily = numFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = resolvedNumColor)
                        if (sub.isNotBlank()) {
                          Text(
                            sub,
                            fontFamily = letFontFamily,
                            fontSize = 8.sp,
                            color = Color(design.letterColorArgb ?: activeTheme.textSecondaryArgb)
                          )
                        }
                      }
                    }
                  }
                }
              }
              Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(
                  modifier = Modifier
                    .size(width = 92.dp, height = 40.dp)
                    .clip(RoundedCornerShape(design.callBtnCornerRadiusDp.dp))
                    .background(Color(design.callBtnColorArgb ?: activeTheme.callButtonColorArgb)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(Icons.Default.Call, contentDescription = "Call", tint = Color(design.callBtnIconTintArgb ?: 0xFFFFFFFFL), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { if (previewDigits.isNotEmpty()) previewDigits = previewDigits.dropLast(1) }) {
                  Icon(
                    Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = Color(design.deleteBtnIconTintArgb ?: 0xFFFFFFFFL)
                  )
                }
              }
            }
          }
        }
      }
    }

    statusMsg?.let { msg ->
      item {
        Text(msg, style = MaterialTheme.typography.labelMedium, color = sonic.callGreen)
      }
    }

    // Wallpaper Picker & Image Adjustments (including Saturation!)
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Dial Pad Background Wallpaper", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = {
                wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier
                .weight(1f)
                .testTag("dialpad_pick_wallpaper_btn")
            ) {
              Icon(Icons.Default.Wallpaper, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (bg?.hasImage == true) "Change Photo" else "Pick Photo", color = Color.Black)
            }
            if (bg?.hasImage == true) {
              OutlinedButton(
                onClick = { updateDesign { it.copy(wallpaper = null) } }
              ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear")
              }
            }
          }

          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialPadWallpaperPlacement.entries.forEach { placement ->
              FilterChip(
                selected = design.wallpaperPlacement == placement,
                onClick = { updateDesign { it.copy(wallpaperPlacement = placement) } },
                label = { Text(placement.label) }
              )
            }
          }

          Text("AMOLED Darkening Scrim (${(design.amoledDarken * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = design.amoledDarken,
            onValueChange = { v -> updateDesign { it.copy(amoledDarken = v) } },
            valueRange = 0f..0.9f
          )

          if (bg?.hasImage == true) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ImageFitMode.entries.forEach { fit ->
                FilterChip(
                  selected = bg.fitMode == fit,
                  onClick = { updateWallpaper { it.copy(fitMode = fit) } },
                  label = { Text(fit.label) }
                )
              }
            }
            Text("Zoom (${String.format("%.2fx", bg.zoom)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.zoom, onValueChange = { v -> updateWallpaper { it.copy(zoom = v) } }, valueRange = 0.5f..3.0f)
            Text("Blur (${bg.blurDp.roundToInt()} dp)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.blurDp, onValueChange = { v -> updateWallpaper { it.copy(blurDp = v) } }, valueRange = 0f..25f)
            Text("Opacity (${(bg.opacity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.opacity, onValueChange = { v -> updateWallpaper { it.copy(opacity = v) } }, valueRange = 0.15f..1.0f)
            Text("Brightness (${String.format("%+.2f", bg.brightness)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.brightness, onValueChange = { v -> updateWallpaper { it.copy(brightness = v) } }, valueRange = -0.6f..0.6f)
            Text("Contrast (${String.format("%.2fx", bg.contrast)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.contrast, onValueChange = { v -> updateWallpaper { it.copy(contrast = v) } }, valueRange = 0.5f..2.0f)
            Text("Saturation (${String.format("%.2fx", bg.saturation)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.saturation, onValueChange = { v -> updateWallpaper { it.copy(saturation = v) } }, valueRange = 0f..2.0f)
            Text("Rotate (${bg.rotationDeg.roundToInt()}°)", style = MaterialTheme.typography.labelMedium)
            Slider(value = bg.rotationDeg, onValueChange = { v -> updateWallpaper { it.copy(rotationDeg = v) } }, valueRange = -180f..180f)
          }
        }
      }
    }

    // Key Shapes, Typography & Contrast
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Keys, Numbers, Letters & Buttons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Auto WCAG Text Contrast", style = MaterialTheme.typography.bodyMedium)
              Text("Guarantees readable digit labels over bright wallpapers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = design.autoContrastText,
              onCheckedChange = { v -> updateDesign { it.copy(autoContrastText = v) } }
            )
          }

          Text("Key Shape", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialpadShapeStyle.entries.forEach { st ->
              FilterChip(
                selected = design.keyShape == st,
                onClick = { updateDesign { it.copy(keyShape = st) } },
                label = { Text(st.label) }
              )
            }
          }

          Text("Key Width (${design.keyWidthDp} dp) / Height (${design.keyHeightDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = design.keyWidthDp.toFloat(), onValueChange = { v -> updateDesign { it.copy(keyWidthDp = v.roundToInt()) } }, valueRange = 54f..116f)
          Slider(value = design.keyHeightDp.toFloat(), onValueChange = { v -> updateDesign { it.copy(keyHeightDp = v.roundToInt()) } }, valueRange = 48f..92f)
          Text("Key Spacing (${design.keySpacingDp} dp) • Transparency (${(design.keyAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(value = design.keySpacingDp.toFloat(), onValueChange = { v -> updateDesign { it.copy(keySpacingDp = v.roundToInt()) } }, valueRange = 4f..24f)
          Slider(value = design.keyAlpha, onValueChange = { v -> updateDesign { it.copy(keyAlpha = v) } }, valueRange = 0.2f..1.0f)

          Text("Number Font Quick Pick", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FontChoice.entries.forEach { fc ->
              val fid = "builtin:${fc.name}"
              FilterChip(
                selected = numTypo.fontId == fid,
                onClick = {
                  val nextMap = activeTheme.elementTypography.toMutableMap().apply {
                    put(TextElementId.DIALPAD_NUMBERS, numTypo.copy(fontId = fid))
                  }
                  onUpdateTheme(activeTheme.copy(isBuiltIn = false, elementTypography = nextMap))
                },
                label = { Text(fc.label) }
              )
            }
            customFonts.forEach { cf ->
              FilterChip(
                selected = numTypo.fontId == cf.fontId,
                onClick = {
                  val nextMap = activeTheme.elementTypography.toMutableMap().apply {
                    put(TextElementId.DIALPAD_NUMBERS, numTypo.copy(fontId = cf.fontId))
                  }
                  onUpdateTheme(activeTheme.copy(isBuiltIn = false, elementTypography = nextMap))
                },
                label = { Text(cf.displayLabel) }
              )
            }
          }

          Text("Key Surface Color", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIALPAD_SWATCHES.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (design.keyBgColorArgb == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                  .clickable { updateDesign { it.copy(keyBgColorArgb = argb) } }
              )
            }
          }
          Text("Call Button Color", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIALPAD_SWATCHES.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (design.callBtnColorArgb == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                  .clickable { updateDesign { it.copy(callBtnColorArgb = argb) } }
              )
            }
          }
        }
      }
    }
  }
}
