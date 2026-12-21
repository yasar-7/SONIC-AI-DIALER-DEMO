package com.example.sonicdialer.ui.screens.studios

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.model.AvatarShapeOption
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.ContactPhotoCustomization
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.InteractivePhotoCropBox
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.avatarShapeFromOption
import com.example.ui.theme.LocalSonicColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactPhotoStudioScreen(
  contacts: List<ContactItem>,
  settings: SonicSettings,
  onUpdateSettings: ((SonicSettings) -> SonicSettings) -> Unit,
  onSaveContactPhoto: (ContactItem, Uri?, AvatarShapeOption, Float, Float, Float, Int) -> Unit,
  onClearContactPhoto: (ContactItem) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  var query by remember { mutableStateOf("") }
  var selectedContactId by remember { mutableStateOf(contacts.firstOrNull()?.id) }

  val filtered = remember(contacts, query) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) contacts.take(40)
    else contacts.filter {
      it.displayName.lowercase().contains(q) ||
        it.phoneNumbers.any { p -> p.number.contains(q) }
    }.take(40)
  }

  val selectedContact = remember(contacts, selectedContactId) {
    contacts.firstOrNull { it.id == selectedContactId } ?: filtered.firstOrNull()
  }

  var pendingUri by remember(selectedContact?.id) { mutableStateOf<Uri?>(null) }
  var cropShape by remember(selectedContact?.id) {
    mutableStateOf(selectedContact?.customPhoto?.shape ?: settings.avatarShape)
  }
  var cropZoom by remember(selectedContact?.id) {
    mutableFloatStateOf(selectedContact?.customPhoto?.zoom ?: 1f)
  }
  var cropOffsetX by remember(selectedContact?.id) {
    mutableFloatStateOf(selectedContact?.customPhoto?.offsetX ?: 0f)
  }
  var cropOffsetY by remember(selectedContact?.id) {
    mutableFloatStateOf(selectedContact?.customPhoto?.offsetY ?: 0f)
  }
  var customCornerDp by remember(selectedContact?.id) {
    mutableIntStateOf(selectedContact?.customPhoto?.cornerRadiusDp ?: 14)
  }

  val picker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pendingUri = uri
      cropZoom = 1f
      cropOffsetX = 0f
      cropOffsetY = 0f
      selectedContact?.let { c ->
        onSaveContactPhoto(c, uri, cropShape, cropZoom, cropOffsetX, cropOffsetY, customCornerDp)
      }
    }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp)
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("contact_photo_studio_back")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column {
          Text("Contact Photo Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            "Custom cropped photos synced across Dial Pad, Contacts, Recents & Calls",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // Global Photo Visibility Toggles
    item {
      LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Global Contact Photo Display", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          PhotoToggleRow("Show Photos in Dial Pad & Suggestions", settings.showContactPhotosInDialpad) { b ->
            onUpdateSettings { it.copy(showContactPhotosInDialpad = b) }
          }
          PhotoToggleRow("Show Photos in Call Recents", settings.showContactPhotosInRecents) { b ->
            onUpdateSettings { it.copy(showContactPhotosInRecents = b) }
          }
          PhotoToggleRow("Show Photos on Call Screens", settings.showContactPhotosInCalls) { b ->
            onUpdateSettings { it.copy(showContactPhotosInCalls = b) }
          }
        }
      }
    }

    // Selected Contact Custom Cropper
    selectedContact?.let { contact ->
      val previewCustom = ContactPhotoCustomization(
        customPhotoPath = contact.customPhoto?.customPhotoPath.orEmpty(),
        shape = cropShape,
        zoom = cropZoom,
        offsetX = cropOffsetX,
        offsetY = cropOffsetY,
        cornerRadiusDp = customCornerDp
      ).takeIf { it.hasCustomPhoto }

      item {
        LiquidGlassSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              ContactAvatar(
                name = contact.displayName,
                photoUri = contact.photoUri,
                customPhoto = previewCustom,
                showPhoto = true,
                size = 56.dp
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(contact.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(contact.primaryNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                modifier = Modifier.weight(1f).testTag("pick_contact_custom_photo_btn")
              ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Assign Custom Photo", color = Color.Black)
              }
              if (contact.customPhoto?.hasCustomPhoto == true) {
                OutlinedButton(onClick = { onClearContactPhoto(contact) }) {
                  Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Clear")
                }
              }
            }

            Text("Frame Shape", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              AvatarShapeOption.entries.forEach { sh ->
                FilterChip(
                  selected = cropShape == sh,
                  onClick = { cropShape = sh },
                  label = { Text(sh.label) }
                )
              }
            }
            if (cropShape == AvatarShapeOption.ROUNDED_SQUARE) {
              Text("Corner Radius ($customCornerDp dp)", style = MaterialTheme.typography.labelMedium)
              Slider(
                value = customCornerDp.toFloat(),
                onValueChange = { v -> customCornerDp = v.roundToInt() },
                valueRange = 4f..32f
              )
            }

            val savedPath = contact.customPhoto?.customPhotoPath.orEmpty()
            if (savedPath.isNotBlank()) {
              InteractivePhotoCropBox(
                imagePath = savedPath,
                zoom = cropZoom,
                offsetX = cropOffsetX,
                offsetY = cropOffsetY,
                previewShape = avatarShapeFromOption(cropShape, customCornerDp),
                onTransformChange = { z, ox, oy ->
                  cropZoom = z
                  cropOffsetX = ox
                  cropOffsetY = oy
                },
                onResetCrop = {
                  cropZoom = 1f
                  cropOffsetX = 0f
                  cropOffsetY = 0f
                }
              )
              Button(
                onClick = {
                  onSaveContactPhoto(contact, pendingUri, cropShape, cropZoom, cropOffsetX, cropOffsetY, customCornerDp)
                },
                colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                modifier = Modifier.fillMaxWidth().testTag("save_contact_crop_btn")
              ) {
                Text("Save Cropped Photo Settings", color = Color.Black, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }
    }

    // Contact Selector List
    item {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text("Search contact to customize photo") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("contact_photo_search_input")
      )
    }

    items(filtered, key = { it.id }) { contact ->
      val selected = contact.id == selectedContact?.id
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) sonic.callGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .clickable { selectedContactId = contact.id }
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          ContactAvatar(
            name = contact.displayName,
            photoUri = contact.photoUri,
            customPhoto = contact.customPhoto,
            showPhoto = true,
            size = 42.dp
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(contact.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(contact.primaryNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          if (contact.customPhoto?.hasCustomPhoto == true) {
            Text("Custom", style = MaterialTheme.typography.labelSmall, color = sonic.callGreen)
          }
        }
      }
    }
  }
}

@Composable
private fun PhotoToggleRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
