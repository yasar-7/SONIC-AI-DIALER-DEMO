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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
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
import com.example.sonicdialer.theme.AppLogoBrandingConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.SonicBrandBadge
import com.example.ui.theme.LocalSonicColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val BRAND_BG_SWATCHES = listOf(
  0xFF0A1422L, 0xFF000000L, 0xFF0F2537L, 0xFF1E1233L, 0xFFFFFFFFL
)

private val BRAND_ACCENT_SWATCHES = listOf(
  0xFF00C853L, 0xFF64D2FFL, 0xFFB388FFL, 0xFFFFB300L, 0xFFFF453AL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogoBrandingStudioScreen(
  activeTheme: SonicThemeConfig,
  onUpdateTheme: (SonicThemeConfig) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sonic = LocalSonicColors.current
  val branding = activeTheme.appAppearance.logoBranding
  var statusMsg by remember { mutableStateOf<String?>(null) }

  val logoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        ThemeAssetStorage.importPickedImage(context, uri, prefix = "brand_logo").onSuccess { path ->
          val next = AppLogoBrandingConfig.sanitize(
            branding.copy(presetId = "custom", customLogoPath = path)
          )
          onUpdateTheme(
            activeTheme.copy(
              isBuiltIn = false,
              appAppearance = activeTheme.appAppearance.copy(logoBranding = next)
            )
          )
          statusMsg = "Imported custom in-app logo badge."
        }.onFailure { err ->
          statusMsg = "Import failed: ${err.message}"
        }
      }
    }
  }

  fun updateBranding(transform: (AppLogoBrandingConfig) -> AppLogoBrandingConfig) {
    val next = AppLogoBrandingConfig.sanitize(transform(branding))
    onUpdateTheme(
      activeTheme.copy(
        isBuiltIn = false,
        appAppearance = activeTheme.appAppearance.copy(logoBranding = next)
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("branding_studio_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("Logo & App Branding", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Splash emblem, top header badge, title & tagline",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(onClick = {
          updateBranding { AppLogoBrandingConfig() }
          statusMsg = "Restored original SONIC AI branding."
        }) {
          Icon(Icons.Default.RestartAlt, contentDescription = "Restore Original Branding")
        }
      }
    }

    // Dual Splash & Top Header Live Preview
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Text("Live Splash & Header Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(148.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(Color(sonic.palette.backgroundArgb))
              .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
              .testTag("branding_live_preview"),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
              SonicBrandBadge(branding = branding, size = 58.dp)
              Text(branding.brandTitle, color = Color(sonic.palette.textPrimaryArgb), fontWeight = FontWeight.Bold)
              if (branding.brandTagline.isNotBlank()) {
                Text(branding.brandTagline, color = Color(sonic.palette.textSecondaryArgb), style = MaterialTheme.typography.labelSmall)
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(Color(sonic.palette.navBarArgb))
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            SonicBrandBadge(branding = branding, size = 32.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(branding.brandTitle, color = Color(sonic.palette.textPrimaryArgb), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("In-App Header Bar", color = Color(sonic.palette.textSecondaryArgb), style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }

    statusMsg?.let { msg ->
      item { Text(msg, style = MaterialTheme.typography.labelMedium, color = sonic.callGreen) }
    }

    // Presets, Image Import, Transform & Title
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Brand Emblem Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              "sonic_default" to "Sonic Default",
              "emerald_pulse" to "Emerald Pulse",
              "cyber_glass" to "Cyber Glass",
              "minimal_monogram" to "Monogram",
              "custom" to "Custom Photo"
            ).forEach { (id, label) ->
              FilterChip(
                selected = branding.presetId == id,
                onClick = {
                  if (id == "custom" && !branding.hasCustomLogo) {
                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  } else {
                    updateBranding { it.copy(presetId = id) }
                  }
                },
                label = { Text(label) }
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Image, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Import Logo Photo", color = Color.Black)
            }
            if (branding.hasCustomLogo) {
              OutlinedButton(
                onClick = { updateBranding { it.copy(presetId = "sonic_default", customLogoPath = "") } }
              ) { Text("Clear Logo") }
            }
          }

          OutlinedTextField(
            value = branding.brandTitle,
            onValueChange = { title -> updateBranding { it.copy(brandTitle = title) } },
            label = { Text("App Display Title (max 32 chars)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = branding.brandTagline,
            onValueChange = { tag -> updateBranding { it.copy(brandTagline = tag) } },
            label = { Text("Subtitle / Tagline") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          Text("Corner Radius (${branding.cornerRadiusDp} dp) • Padding (${branding.paddingDp} dp)", style = MaterialTheme.typography.labelMedium)
          Slider(value = branding.cornerRadiusDp.toFloat(), onValueChange = { v -> updateBranding { it.copy(cornerRadiusDp = v.roundToInt()) } }, valueRange = 0f..40f)
          Slider(value = branding.paddingDp.toFloat(), onValueChange = { v -> updateBranding { it.copy(paddingDp = v.roundToInt()) } }, valueRange = 0f..20f)

          if (branding.hasCustomLogo) {
            Text("Logo Zoom (${String.format("%.2fx", branding.zoom)})", style = MaterialTheme.typography.labelMedium)
            Slider(value = branding.zoom, onValueChange = { v -> updateBranding { it.copy(zoom = v) } }, valueRange = 0.6f..3.0f)
          }

          Text("Badge Background", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BRAND_BG_SWATCHES.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (branding.bgColorArgb == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                  .clickable { updateBranding { it.copy(bgColorArgb = argb) } }
              )
            }
          }
          Text("Accent Tint", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BRAND_ACCENT_SWATCHES.forEach { argb ->
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .border(if (branding.accentColorArgb == argb) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                  .clickable { updateBranding { it.copy(accentColorArgb = argb) } }
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Show Branding on Launch Splash", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = branding.showOnSplash, onCheckedChange = { v -> updateBranding { it.copy(showOnSplash = v) } })
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Show Branding in Top Header", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = branding.showInHeader, onCheckedChange = { v -> updateBranding { it.copy(showInHeader = v) } })
          }
        }
      }
    }

    // Honest Android Platform Limitation Disclosure
    item {
      LiquidGlassSurface(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top
        ) {
          Icon(Icons.Default.Info, contentDescription = null, tint = Color(sonic.palette.accentArgb), modifier = Modifier.size(20.dp))
          Text(
            text = "Android OS security restricts changing an installed APK's system home-screen launcher icon dynamically at runtime without an Activity-Alias rebuild. All splash, top header, and workspace branding updates apply live inside SONIC AI Dialer immediately.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}
