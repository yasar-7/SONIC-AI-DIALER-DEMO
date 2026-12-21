package com.example.sonicdialer.ui.screens.studios

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.theme.HomeDefaultTab
import com.example.sonicdialer.theme.HomeScreenLayoutConfig
import com.example.sonicdialer.theme.HomeSectionConfig
import com.example.sonicdialer.theme.HomeSectionId
import com.example.sonicdialer.theme.ImageTransformConfig
import com.example.sonicdialer.theme.SonicThemeConfig
import com.example.sonicdialer.theme.ThemeAssetStorage
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.ui.theme.LocalSonicColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreenStudioScreen(
  activeTheme: SonicThemeConfig,
  lowRamMode: Boolean,
  onUpdateTheme: (SonicThemeConfig) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sonic = LocalSonicColors.current
  val home = activeTheme.appAppearance.homeLayout
  val ordered = remember(home) { home.orderedSections() }
  var selectedSectionId by remember { mutableStateOf(HomeSectionId.RECENT_CALLS) }
  var statusMsg by remember { mutableStateOf<String?>(null) }

  val bgPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        ThemeAssetStorage.importPickedImage(context, uri, prefix = "home_bg").onSuccess { path ->
          val nextBg = (home.homeBackground ?: ImageTransformConfig()).copy(imagePath = path)
          val nextHome = HomeScreenLayoutConfig.sanitize(home.copy(homeBackground = nextBg))
          onUpdateTheme(
            activeTheme.copy(
              isBuiltIn = false,
              appAppearance = activeTheme.appAppearance.copy(homeLayout = nextHome)
            )
          )
          statusMsg = "Applied custom Home background wallpaper."
        }.onFailure { err ->
          statusMsg = "Failed: ${err.message}"
        }
      }
    }
  }

  fun updateHome(transform: (HomeScreenLayoutConfig) -> HomeScreenLayoutConfig) {
    val updated = HomeScreenLayoutConfig.sanitize(transform(home))
    onUpdateTheme(
      activeTheme.copy(
        isBuiltIn = false,
        appAppearance = activeTheme.appAppearance.copy(homeLayout = updated)
      )
    )
  }

  fun updateSection(id: HomeSectionId, transform: (HomeSectionConfig) -> HomeSectionConfig) {
    val nextSections = ordered.map { sec ->
      if (sec.id == id) HomeSectionConfig.sanitize(transform(sec)) else sec
    }
    updateHome { it.copy(sections = nextSections) }
  }

  fun moveSection(id: HomeSectionId, delta: Int) {
    val mutable = ordered.toMutableList()
    val idx = mutable.indexOfFirst { it.id == id }
    val target = idx + delta
    if (idx !in mutable.indices || target !in mutable.indices) return
    val moved = mutable.removeAt(idx)
    mutable.add(target, moved)
    val reindexed = mutable.mapIndexed { i, sec -> sec.copy(orderIndex = i) }
    updateHome { it.copy(sections = reindexed) }
  }

  val selectedSec = ordered.firstOrNull { it.id == selectedSectionId } ?: HomeSectionConfig(selectedSectionId)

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("home_studio_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text("Home Screen & Nav Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "Default tab, nav style, section order & home wallpaper",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(onClick = { updateHome { HomeScreenLayoutConfig() } }) {
          Icon(Icons.Default.RestartAlt, contentDescription = "Reset Home Layout")
        }
      }
    }

    // Live Home Layout Preview
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(230.dp)
          .clip(RoundedCornerShape(22.dp))
          .background(Color(sonic.palette.backgroundArgb))
          .border(1.dp, Color(sonic.palette.borderArgb), RoundedCornerShape(22.dp))
          .testTag("home_studio_live_preview")
      ) {
        ThemeBackgroundImageLayer(transform = home.homeBackground, lowRamMode = lowRamMode)
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (home.navStyle == "TOP_TABS") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
              HomeDefaultTab.entries.forEach { t ->
                Text(
                  text = t.label,
                  fontSize = 10.sp,
                  fontWeight = if (t == home.defaultOpeningTab) FontWeight.Bold else FontWeight.Normal,
                  color = if (t == home.defaultOpeningTab) Color(sonic.palette.selectedStateArgb) else Color(sonic.palette.textSecondaryArgb)
                )
              }
            }
          }
          ordered.filter { it.visible }.take(4).forEach { sec ->
            Box(
              modifier = Modifier
                .offset { IntOffset((sec.offsetXDp * 0.4f).roundToInt(), (sec.offsetYDp * 0.3f).roundToInt()) }
                .fillMaxWidth()
                .height((26f * sec.heightScale).coerceIn(22f, 46f).dp)
                .clip(RoundedCornerShape(sec.cornerRadiusDp.coerceIn(6, 24).dp))
                .background(Color(sec.bgColorArgb ?: sonic.palette.cardArgb).copy(alpha = sec.cardAlpha))
                .border(
                  if (sec.id == selectedSectionId) 1.5.dp else 0.5.dp,
                  if (sec.id == selectedSectionId) Color(sonic.palette.accentArgb) else Color.White.copy(alpha = 0.2f),
                  RoundedCornerShape(sec.cornerRadiusDp.coerceIn(6, 24).dp)
                )
                .padding(horizontal = 10.dp),
              contentAlignment = Alignment.CenterStart
            ) {
              Text("${sec.id.label} (#${sec.orderIndex + 1})", fontSize = 11.sp, color = Color(sonic.palette.textPrimaryArgb))
            }
          }
          Spacer(Modifier.weight(1f))
          if (home.navStyle != "TOP_TABS") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Color(sonic.palette.bottomNavArgb))
                .padding(vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceEvenly
            ) {
              HomeDefaultTab.entries.forEach { t ->
                Text(
                  text = t.label,
                  fontSize = 10.sp,
                  fontWeight = if (t == home.defaultOpeningTab) FontWeight.Bold else FontWeight.Normal,
                  color = if (t == home.defaultOpeningTab) Color(sonic.palette.selectedStateArgb) else Color(sonic.palette.textSecondaryArgb)
                )
              }
            }
          }
        }
      }
    }

    statusMsg?.let { msg ->
      item { Text(msg, style = MaterialTheme.typography.labelMedium, color = sonic.callGreen) }
    }

    // Default Opening Tab & Navigation Style
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Opening Tab & Navigation Bar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text("Default Opening Screen", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeDefaultTab.entries.forEach { tab ->
              FilterChip(
                selected = home.defaultOpeningTab == tab,
                onClick = { updateHome { it.copy(defaultOpeningTab = tab) } },
                label = { Text(tab.label) }
              )
            }
          }

          Text("Navigation Style", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              "BOTTOM_BAR" to "Bottom Bar",
              "FLOATING_PILL" to "Floating Pill",
              "TOP_TABS" to "Top Tabs"
            ).forEach { (id, label) ->
              FilterChip(
                selected = home.navStyle == id,
                onClick = { updateHome { it.copy(navStyle = id) } },
                label = { Text(label) }
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Header Studio Shortcut Chip", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = home.showStudioShortcut,
              onCheckedChange = { v -> updateHome { it.copy(showStudioShortcut = v) } }
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Wallpaper, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (home.homeBackground?.hasImage == true) "Change Home BG" else "Pick Home BG", color = Color.Black)
            }
            if (home.homeBackground?.hasImage == true) {
              OutlinedButton(onClick = { updateHome { it.copy(homeBackground = null) } }) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear")
              }
            }
          }
        }
      }
    }

    // Section Ordering & Card Styling
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Section Order & Essential Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          ordered.forEachIndexed { index, sec ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                  if (sec.id == selectedSectionId) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = sec.id.label,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold
                )
                Text(
                  text = if (sec.id.essential) "Essential dialer section (always visible)" else "Optional card",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { moveSection(sec.id, -1) }, enabled = index > 0) {
                  Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up")
                }
                IconButton(onClick = { moveSection(sec.id, 1) }, enabled = index < ordered.lastIndex) {
                  Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down")
                }
                if (sec.id.essential) {
                  Icon(Icons.Default.Lock, contentDescription = "Essential Locked", tint = sonic.callGreen, modifier = Modifier.padding(horizontal = 8.dp).size(18.dp))
                } else {
                  Switch(
                    checked = sec.visible,
                    onCheckedChange = { vis -> updateSection(sec.id) { it.copy(visible = vis) } }
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(4.dp))
          Text("Fine-Tune Section Card", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ordered.forEach { sec ->
              FilterChip(
                selected = selectedSectionId == sec.id,
                onClick = { selectedSectionId = sec.id },
                label = { Text(sec.id.label) }
              )
            }
          }
          Text("Card Height Scale (${String.format("%.2fx", selectedSec.heightScale)})", style = MaterialTheme.typography.labelMedium)
          Slider(value = selectedSec.heightScale, onValueChange = { v -> updateSection(selectedSectionId) { it.copy(heightScale = v) } }, valueRange = 0.75f..1.5f)
          Text("Corner Radius (${selectedSec.cornerRadiusDp} dp) • Opacity (${(selectedSec.cardAlpha * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(value = selectedSec.cornerRadiusDp.toFloat(), onValueChange = { v -> updateSection(selectedSectionId) { it.copy(cornerRadiusDp = v.roundToInt()) } }, valueRange = 6f..36f)
          Slider(value = selectedSec.cardAlpha, onValueChange = { v -> updateSection(selectedSectionId) { it.copy(cardAlpha = v) } }, valueRange = 0.35f..1.0f)
        }
      }
    }
  }
}
