package com.example.sonicdialer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.data.model.BlockRuleType
import com.example.sonicdialer.data.model.CallerIdSource
import com.example.sonicdialer.data.model.ContactPhotoCustomization
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SpamStatus
import com.example.ui.theme.LocalSonicColors
import java.io.File

fun avatarShapeFor(option: AvatarShapeOption, customCornerDp: Int = 14): Shape = when (option) {
  AvatarShapeOption.CIRCLE -> CircleShape
  AvatarShapeOption.SQUIRCLE -> RoundedCornerShape(16.dp)
  AvatarShapeOption.ROUNDED_SQUARE -> RoundedCornerShape(customCornerDp.coerceIn(4, 32).dp)
}

@Composable
fun ContactAvatar(
  name: String?,
  photoUri: String?,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
  customPhoto: ContactPhotoCustomization? = null,
  showPhoto: Boolean = true
) {
  val sonic = LocalSonicColors.current
  val effectiveShapeOption = customPhoto?.takeIf { it.hasCustomPhoto }?.shape ?: sonic.settings.avatarShape
  val effectiveRadiusDp = customPhoto?.cornerRadiusDp ?: 14
  val shape = avatarShapeFor(effectiveShapeOption, effectiveRadiusDp)
  val initials = remember(name) {
    name?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }
      ?.take(2)?.joinToString("") { it.first().uppercase() }?.ifEmpty { "?" } ?: "?"
  }
  val customFile = remember(customPhoto?.customPhotoPath) {
    customPhoto?.customPhotoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
  }
  val showCustom = showPhoto && customFile != null
  val showSystem = showPhoto && !showCustom && !photoUri.isNullOrBlank() && !sonic.settings.lowRamMode

  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .border(1.dp, sonic.dividerSubtle, shape),
    contentAlignment = Alignment.Center
  ) {
    if (showCustom && customPhoto != null) {
      AsyncImage(
        model = customFile,
        contentDescription = name ?: "Custom contact photo",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .matchParentSize()
          .graphicsLayer {
            scaleX = customPhoto.zoom.coerceIn(0.6f, 3.0f)
            scaleY = customPhoto.zoom.coerceIn(0.6f, 3.0f)
            translationX = customPhoto.offsetX
            translationY = customPhoto.offsetY
          }
      )
    } else if (showSystem) {
      AsyncImage(
        model = photoUri,
        contentDescription = name ?: "Contact photo",
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize()
      )
    } else {
      Text(
        text = initials,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold
      )
    }
  }
}

@Composable
fun CallerIdBadge(
  source: CallerIdSource,
  spamStatus: SpamStatus,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  val (label, tint) = when (spamStatus) {
    SpamStatus.BLOCKED -> "Blocked" to sonic.declineRed
    SpamStatus.REPORTED_SPAM -> "Reported Spam" to sonic.declineRed
    SpamStatus.SUSPICIOUS -> "Suspicious" to sonic.warningAmber
    SpamStatus.CLEAN -> source.label to sonic.callGreen
    SpamStatus.UNKNOWN -> if (source != CallerIdSource.UNKNOWN) {
      source.label to MaterialTheme.colorScheme.onSurfaceVariant
    } else {
      "Unknown" to MaterialTheme.colorScheme.onSurfaceVariant
    }
  }

  Surface(
    shape = RoundedCornerShape(50),
    color = tint.copy(alpha = 0.14f),
    modifier = modifier
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (spamStatus == SpamStatus.REPORTED_SPAM || spamStatus == SpamStatus.SUSPICIOUS || spamStatus == SpamStatus.BLOCKED) {
        Icon(
          imageVector = Icons.Default.Warning,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(12.dp)
        )
      } else {
        Icon(
          imageVector = Icons.Default.Shield,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(12.dp)
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun SimSelectionDialog(
  number: String,
  sims: List<SimAccountInfo>,
  onSelectSim: (Int) -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Choose SIM to Call", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = number,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        sims.forEach { sim ->
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onSelectSim(sim.slotIndex) }
              .testTag("sim_pick_${sim.slotIndex}")
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.SimCard,
                contentDescription = sim.displayName,
                tint = Color(sim.colorArgb),
                modifier = Modifier.size(24.dp)
              )
              Spacer(Modifier.width(12.dp))
              Column {
                Text(sim.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                  sim.carrierName + (sim.number?.let { " • $it" } ?: ""),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
fun AddEditContactDialog(
  initialName: String = "",
  initialNumbers: List<String> = listOf(""),
  title: String,
  onSave: (String, List<String>) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember { mutableStateOf(initialName) }
  val numbers = remember {
    mutableStateListOf<String>().apply {
      if (initialNumbers.isEmpty()) add("") else addAll(initialNumbers)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Contact Name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("contact_name_input")
        )
        numbers.forEachIndexed { index, num ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            OutlinedTextField(
              value = num,
              onValueChange = { numbers[index] = it },
              label = { Text("Phone ${index + 1}") },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            if (numbers.size > 1) {
              IconButton(onClick = { numbers.removeAt(index) }) {
                Icon(Icons.Default.Delete, contentDescription = "Remove number")
              }
            }
          }
        }
        TextButton(onClick = { numbers.add("") }) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Add another number")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, numbers.toList()) },
        enabled = name.isNotBlank() && numbers.any { it.isNotBlank() },
        colors = ButtonDefaults.buttonColors(containerColor = LocalSonicColors.current.callGreen),
        modifier = Modifier.testTag("save_contact_button")
      ) {
        Text("Save", color = Color.Black)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBlockRuleDialog(
  initialNumber: String = "",
  onSave: (BlockRuleType, String, String) -> Unit,
  onDismiss: () -> Unit
) {
  var selectedType by remember {
    mutableStateOf(if (initialNumber.isNotBlank()) BlockRuleType.EXACT_NUMBER else BlockRuleType.SERIES_PREFIX)
  }
  var pattern by remember { mutableStateOf(initialNumber) }
  var label by remember { mutableStateOf("") }
  var expanded by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Add Call Block Rule", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ExposedDropdownMenuBox(
          expanded = expanded,
          onExpandedChange = { expanded = !expanded }
        ) {
          OutlinedTextField(
            value = selectedType.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Rule Type") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
              .menuAnchor()
              .fillMaxWidth()
          )
          ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            BlockRuleType.entries.forEach { type ->
              DropdownMenuItem(
                text = { Text(type.label) },
                onClick = {
                  selectedType = type
                  expanded = false
                }
              )
            }
          }
        }
        OutlinedTextField(
          value = pattern,
          onValueChange = { pattern = it },
          label = {
            Text(
              when (selectedType) {
                BlockRuleType.EXACT_NUMBER -> "Phone number (e.g. +919876543210)"
                BlockRuleType.SERIES_PREFIX -> "Starting prefix (e.g. 140, 1800)"
                BlockRuleType.CONTAINS -> "Contains digits (e.g. 9999)"
                BlockRuleType.COUNTRY_CODE -> "Country code (e.g. +44, +91)"
                BlockRuleType.NAME_MATCH -> "Caller name contains (e.g. Loan)"
              }
            )
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("block_pattern_input")
        )
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Reason / Label (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(selectedType, pattern, label) },
        enabled = pattern.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = LocalSonicColors.current.declineRed),
        modifier = Modifier.testTag("save_block_rule_button")
      ) {
        Text("Block", color = Color.White)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
fun ScheduleReminderDialog(
  number: String,
  name: String?,
  onSchedule: (String, Int) -> Unit,
  onDismiss: () -> Unit
) {
  var note by remember { mutableStateOf("") }
  var selectedMinutes by remember { mutableStateOf(15) }
  val options = listOf(5 to "5 min", 15 to "15 min", 30 to "30 min", 60 to "1 hour", 180 to "3 hours")

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Call Reminder", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = name?.takeIf { it.isNotBlank() } ?: number,
          style = MaterialTheme.typography.titleMedium
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          options.take(3).forEach { (mins, text) ->
            val selected = selectedMinutes == mins
            Surface(
              shape = RoundedCornerShape(50),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .weight(1f)
                .clickable { selectedMinutes = mins }
            ) {
              Text(
                text = text,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
              )
            }
          }
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          options.drop(3).forEach { (mins, text) ->
            val selected = selectedMinutes == mins
            Surface(
              shape = RoundedCornerShape(50),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .weight(1f)
                .clickable { selectedMinutes = mins }
            ) {
              Text(
                text = text,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
              )
            }
          }
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSchedule(note, selectedMinutes) },
        colors = ButtonDefaults.buttonColors(containerColor = LocalSonicColors.current.callGreen)
      ) {
        Text("Remind Me", color = Color.Black)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
