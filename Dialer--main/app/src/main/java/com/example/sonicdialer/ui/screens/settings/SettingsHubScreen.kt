package com.example.sonicdialer.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily

@Composable
fun SettingsHubScreen(
  settings: SonicSettings,
  isDefaultDialer: Boolean,
  isCallScreeningHeld: Boolean,
  onNavigateSection: (SettingsSectionId) -> Unit,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onResetAll: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  var searchQuery by remember { mutableStateOf("") }
  var showResetConfirm by remember { mutableStateOf(false) }

  val filteredSections = remember(searchQuery) {
    SettingsRegistry.search(searchQuery)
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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Settings Hub", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
          Text(
            "${SettingsRegistry.allSections.size} modular studios & controls • Tap or search any feature",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        IconButton(
          onClick = { showResetConfirm = true },
          modifier = Modifier.testTag("reset_settings_button")
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "Reset all settings")
        }
      }
    }

    // Global Settings Search Bar
    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(Icons.Default.Clear, contentDescription = "Clear search")
            }
          }
        },
        placeholder = { Text("Search settings (e.g. Ringtone, Photo, Game Mode, AI)...") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("settings_global_search_input")
      )
    }

    // Quick Status & Game Mode Toggle Card when not searching
    if (searchQuery.isBlank()) {
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(20.dp))
            .testTag("settings_live_preview")
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              ContactAvatar(name = "Alex Mercer", photoUri = null, size = 46.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text("Alex Mercer", style = MaterialTheme.typography.titleMedium, fontFamily = settings.contactFont.toFontFamily())
                Text(
                  "Display: ${settings.callDisplayMode.label} • Answer: ${settings.answerGestureMode.label}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Box(
                modifier = Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(Color(settings.callButtonColorArgb)),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
              }
              Box(
                modifier = Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(Color(settings.declineButtonColorArgb)),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              }
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                  if (settings.gameModeEnabled) sonic.callGreen.copy(alpha = 0.14f)
                  else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Icon(
                  Icons.Default.SportsEsports,
                  contentDescription = null,
                  tint = if (settings.gameModeEnabled) sonic.callGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column {
                  Text("Game Mode Quick Switch", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                  Text(
                    if (settings.gameModeEnabled) "Active: blur off, animations paused, low image cache"
                    else "Tap to minimize interruptions & CPU/RAM load",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              Switch(
                checked = settings.gameModeEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(gameModeEnabled = v) } },
                modifier = Modifier.testTag("hub_game_mode_switch")
              )
            }
            if (!isDefaultDialer || !isCallScreeningHeld) {
              Text(
                "System roles: Default Phone=${if (isDefaultDialer) "Active" else "Off"} • Screening=${if (isCallScreeningHeld) "Active" else "Off"}",
                style = MaterialTheme.typography.labelSmall,
                color = sonic.warningAmber
              )
            }
          }
        }
      }
    }

    if (filteredSections.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
            .testTag("settings_search_empty_state")
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              Icons.Default.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp)
            )
            Text("No matching settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
              "No section matched \"$searchQuery\". Try keywords like Ringtone, Photo, AI, Shield, Game Mode, or Performance.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else if (searchQuery.isNotBlank()) {
      item {
        Text(
          "Search Results (${filteredSections.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary
        )
      }
      items(filteredSections, key = { it.name }) { section ->
        SettingsSectionRowCard(
          section = section,
          onClick = { onNavigateSection(section) }
        )
      }
    } else {
      SettingsCategory.entries.forEach { category ->
        val categoryItems = filteredSections.filter { it.category == category }
        if (categoryItems.isNotEmpty()) {
          item(key = "cat_${category.name}") {
            Text(
              category.title,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(top = 6.dp)
            )
          }
          items(categoryItems, key = { it.name }) { section ->
            SettingsSectionRowCard(
              section = section,
              onClick = { onNavigateSection(section) }
            )
          }
        }
      }
    }
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Reset All Settings?") },
      text = { Text("Restores Super AMOLED defaults, fonts, gesture protection, and SIM labels.") },
      confirmButton = {
        Button(
          onClick = {
            onResetAll()
            showResetConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed)
        ) {
          Text("Reset", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun SettingsSectionRowCard(
  section: SettingsSectionId,
  onClick: () -> Unit
) {
  val sonic = LocalSonicColors.current
  val icon = sectionIcon(section)
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .testTag("settings_nav_${section.name.lowercase()}")
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          section.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          section.subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
      Icon(
        Icons.Default.ChevronRight,
        contentDescription = "Open ${section.title}",
        tint = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

private fun sectionIcon(section: SettingsSectionId): ImageVector = when (section) {
  SettingsSectionId.GENERAL -> Icons.Default.Settings
  SettingsSectionId.DIAL_PAD -> Icons.Default.Dialpad
  SettingsSectionId.CONTACTS -> Icons.Default.Contacts
  SettingsSectionId.CALLS -> Icons.Default.Call
  SettingsSectionId.INCOMING_CALL_STUDIO -> Icons.Default.CallReceived
  SettingsSectionId.INCOMING_DISPLAY_STUDIO -> Icons.Default.CallReceived
  SettingsSectionId.OUTGOING_CALL_STUDIO -> Icons.Default.PhoneInTalk
  SettingsSectionId.ACTIVE_CALL_STUDIO -> Icons.Default.Call
  SettingsSectionId.ACCEPT_BUTTON_STUDIO -> Icons.Default.TouchApp
  SettingsSectionId.DECLINE_BUTTON_STUDIO -> Icons.Default.CallEnd
  SettingsSectionId.CONTACT_PHOTO_STUDIO -> Icons.Default.PhotoCamera
  SettingsSectionId.DYNAMIC_ISLAND -> Icons.Default.TouchApp
  SettingsSectionId.NOTIFICATIONS -> Icons.Default.Notifications
  SettingsSectionId.THEME_STUDIO -> Icons.Default.Palette
  SettingsSectionId.APP_APPEARANCE_STUDIO -> Icons.Default.ColorLens
  SettingsSectionId.TYPOGRAPHY_STUDIO -> Icons.Default.TextFields
  SettingsSectionId.FONT_LIBRARY -> Icons.Default.FontDownload
  SettingsSectionId.DIALPAD_WALLPAPER_STUDIO -> Icons.Default.Wallpaper
  SettingsSectionId.HOME_SCREEN_STUDIO -> Icons.Default.ViewQuilt
  SettingsSectionId.LOGO_BRANDING_STUDIO -> Icons.Default.BrandingWatermark
  SettingsSectionId.ANIMATION_TIMELINE_STUDIO -> Icons.Default.Timeline
  SettingsSectionId.ONLINE_THEME_STORE -> Icons.Default.CloudDownload
  SettingsSectionId.ASSET_DISCOVERY_LIBRARY -> Icons.Default.FolderOpen
  SettingsSectionId.ANIMATION_STORE -> Icons.Default.Animation
  SettingsSectionId.VERSION_HISTORY -> Icons.Default.History
  SettingsSectionId.AI_SETTINGS -> Icons.Default.AutoAwesome
  SettingsSectionId.SONIC_SHIELD -> Icons.Default.Security
  SettingsSectionId.VOICE_ASSISTANT -> Icons.Default.GraphicEq
  SettingsSectionId.GAME_MODE -> Icons.Default.SportsEsports
  SettingsSectionId.PRIVACY_PERMISSIONS -> Icons.Default.PrivacyTip
  SettingsSectionId.STORAGE_DOWNLOADS -> Icons.Default.Storage
  SettingsSectionId.PERFORMANCE -> Icons.Default.Speed
  SettingsSectionId.WORKSPACE -> Icons.Default.FolderZip
}
