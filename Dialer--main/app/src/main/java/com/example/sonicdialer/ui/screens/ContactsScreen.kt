package com.example.sonicdialer.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.data.local.ContactPreferenceEntity
import com.example.sonicdialer.data.model.CallLogItem
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.ui.components.AddEditContactDialog
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.SimSelectionDialog
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
  contacts: List<ContactItem>,
  searchQuery: String,
  contactPreferences: List<ContactPreferenceEntity>,
  hasContactsPermission: Boolean,
  sims: List<SimAccountInfo>,
  settings: SonicSettings,
  onSearchChange: (String) -> Unit,
  onRequestPermission: () -> Unit,
  onPlaceCall: (String, Int?, Boolean, (List<SimAccountInfo>) -> Unit) -> Unit,
  onToggleFavorite: (ContactItem) -> Unit,
  onSaveNewContact: (String, List<String>) -> Unit,
  onUpdateContact: (Long, String, List<String>) -> Unit,
  onDeleteContact: (Long) -> Unit,
  onSaveContactPref: (ContactPreferenceEntity) -> Unit,
  callLogs: List<CallLogItem> = emptyList(),
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val sonic = LocalSonicColors.current
  var showOnlyFavorites by remember { mutableStateOf(false) }
  var selectedContact by remember { mutableStateOf<ContactItem?>(null) }
  var showAddDialog by remember { mutableStateOf(false) }
  var editingContact by remember { mutableStateOf<ContactItem?>(null) }
  var deletingContact by remember { mutableStateOf<ContactItem?>(null) }
  var simChooser by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

  val visibleContacts = remember(contacts, showOnlyFavorites) {
    if (showOnlyFavorites) contacts.filter { it.isStarred } else contacts
  }

  val ringtonePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    val target = selectedContact ?: return@rememberLauncherForActivityResult
    if (result.resultCode == Activity.RESULT_OK) {
      val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
      } else {
        @Suppress("DEPRECATION")
        result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
      }
      val title = uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) } ?: "System Default"
      val existing = contactPreferences.firstOrNull { it.contactLookupKey == target.lookupKey }
      onSaveContactPref(
        (existing ?: ContactPreferenceEntity(target.lookupKey, target.primaryNumber)).copy(
          customRingtoneUri = uri?.toString().orEmpty(),
          customRingtoneTitle = title
        )
      )
    }
  }

  Scaffold(
    modifier = modifier,
    containerColor = Color.Transparent,
    floatingActionButton = {
      if (hasContactsPermission) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          containerColor = sonic.callGreen,
          contentColor = Color.Black,
          modifier = Modifier.testTag("add_contact_fab")
        ) {
          Icon(Icons.Default.Add, contentDescription = "Add Contact")
        }
      }
    }
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Contacts", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = !showOnlyFavorites,
            onClick = { showOnlyFavorites = false },
            label = { Text("All") }
          )
          FilterChip(
            selected = showOnlyFavorites,
            onClick = { showOnlyFavorites = true },
            label = { Text("Favourites") }
          )
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Search name or number") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChange("") }) {
              Icon(Icons.Default.Close, contentDescription = "Clear")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp)
          .testTag("contacts_search_input")
      )

      if (!hasContactsPermission) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Text("Contacts Permission Needed", style = MaterialTheme.typography.titleMedium)
            Text(
              "Sonic Dialer uses Android Contacts Provider directly without duplicating your address book.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
              onClick = onRequestPermission,
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
            ) {
              Text("Grant Access", color = Color.Black)
            }
          }
        }
      } else if (visibleContacts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = if (showOnlyFavorites) "No favourite contacts yet" else "No contacts found",
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 84.dp)
        ) {
          items(visibleContacts, key = { it.id }) { contact ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                .clickable { selectedContact = contact }
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                ContactAvatar(
                  name = contact.displayName,
                  photoUri = contact.photoUri,
                  size = 44.dp,
                  customPhoto = contact.customPhoto
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = contact.primaryNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = settings.numberFont.toFontFamily(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                IconButton(onClick = { onToggleFavorite(contact) }) {
                  Icon(
                    imageVector = if (contact.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Toggle Favourite",
                    tint = if (contact.isStarred) sonic.callGreen else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                IconButton(
                  onClick = {
                    if (contact.primaryNumber.isNotEmpty()) {
                      onPlaceCall(contact.primaryNumber, null, false) {
                        simChooser = contact.primaryNumber to false
                      }
                    }
                  }
                ) {
                  Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen)
                }
              }
            }
          }
        }
      }
    }
  }

  selectedContact?.let { contact ->
    val liveContact = contacts.firstOrNull { it.id == contact.id } ?: contact
    val pref = contactPreferences.firstOrNull { it.contactLookupKey == liveContact.lookupKey }
      ?: ContactPreferenceEntity(liveContact.lookupKey, liveContact.primaryNumber)
    val contactCallHistory = remember(callLogs, liveContact) {
      callLogs.filter { log ->
        liveContact.phoneNumbers.any { PhoneNumberUtils.numbersMatch(it.number, log.number) }
      }.take(8)
    }

    ModalBottomSheet(
      onDismissRequest = { selectedContact = null },
      containerColor = MaterialTheme.colorScheme.surface
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          ContactAvatar(
            name = liveContact.displayName,
            photoUri = liveContact.photoUri,
            size = 56.dp,
            customPhoto = liveContact.customPhoto
          )
          Spacer(Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(liveContact.displayName, style = MaterialTheme.typography.titleLarge)
            Text(
              "${liveContact.phoneNumbers.size} phone number(s)",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(onClick = { onToggleFavorite(liveContact) }) {
            Icon(
              if (liveContact.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
              contentDescription = "Favourite",
              tint = if (liveContact.isStarred) sonic.callGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(onClick = { editingContact = liveContact }) {
            Icon(Icons.Default.Edit, contentDescription = "Edit contact")
          }
          IconButton(onClick = { deletingContact = liveContact }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete contact", tint = sonic.declineRed)
          }
        }

        HorizontalDivider(color = sonic.dividerSubtle)

        liveContact.phoneNumbers.forEach { entry ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                entry.number,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = settings.numberFont.toFontFamily()
              )
              Text(entry.typeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = {
              onPlaceCall(entry.number, null, false) { simChooser = entry.number to false }
            }) {
              Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen)
            }
            IconButton(onClick = {
              onPlaceCall(entry.number, null, true) { simChooser = entry.number to true }
            }) {
              Icon(Icons.Default.Videocam, contentDescription = "Video Call")
            }
            IconButton(onClick = { SystemTelephonyHelper.openSmsApp(context, entry.number) }) {
              Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Message")
            }
          }
        }

        HorizontalDivider(color = sonic.dividerSubtle)

        Text("Per-Contact Call Settings", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

        // Preferred SIM
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(-1 to "Auto", 0 to settings.sim1Label, 1 to settings.sim2Label).forEach { (slot, label) ->
            FilterChip(
              selected = pref.preferredSimSlot == slot,
              onClick = { onSaveContactPref(pref.copy(preferredSimSlot = slot)) },
              label = { Text(label) }
            )
          }
        }

        // Speed dial slot 2..9
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("Speed Dial Key", style = MaterialTheme.typography.bodyLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(null, 2, 3, 4, 5).forEach { slot ->
              FilterChip(
                selected = pref.speedDialDigit == slot,
                onClick = { onSaveContactPref(pref.copy(speedDialDigit = slot)) },
                label = { Text(slot?.toString() ?: "Off") }
              )
            }
          }
        }

        // Contact-specific ringtone
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Ringtone for ${liveContact.displayName}")
                putExtra(
                  RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                  pref.customRingtoneUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
                )
              }
              ringtonePickerLauncher.launch(intent)
            }
            .padding(vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.MusicNote, contentDescription = null)
            Column {
              Text("Contact Ringtone", style = MaterialTheme.typography.bodyLarge)
              Text(
                pref.customRingtoneTitle.ifBlank { "Default Ringtone" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          Text("Change", color = MaterialTheme.colorScheme.primary)
        }

        // Per-contact auto-record toggle where lawful
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Auto-Record Calls (Where Lawful)", style = MaterialTheme.typography.bodyLarge)
            Text(
              "Attempts recording when connected if mic permission granted",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(
            checked = pref.autoRecordAllowed,
            onCheckedChange = { onSaveContactPref(pref.copy(autoRecordAllowed = it)) }
          )
        }

        HorizontalDivider(color = sonic.dividerSubtle)

        Text(
          "Recent Call History (${contactCallHistory.size})",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("contact_call_history_header")
        )
        if (contactCallHistory.isEmpty()) {
          Text(
            "No recent calls recorded with this contact.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            contactCallHistory.forEach { log ->
              val timeStr = remember(log.dateMillis) {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(log.dateMillis))
              }
              val (icon, tint) = when (log.callType) {
                CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade to sonic.callGreen
                CallLog.Calls.MISSED_TYPE -> Icons.AutoMirrored.Filled.CallMissed to sonic.declineRed
                CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> Icons.Default.Block to sonic.declineRed
                else -> Icons.AutoMirrored.Filled.CallReceived to MaterialTheme.colorScheme.onSurfaceVariant
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    onPlaceCall(log.number, null, false) { simChooser = log.number to false }
                  }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = timeStr,
                      style = MaterialTheme.typography.bodyMedium,
                      color = if (log.callType == CallLog.Calls.MISSED_TYPE) sonic.declineRed else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                      text = buildString {
                        append(log.number)
                        append(" • ")
                        append(PhoneNumberUtils.formatDuration(log.durationSeconds))
                        log.simDisplayLabel?.let { append(" • $it") }
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }

        Spacer(Modifier.height(16.dp))
      }
    }
  }

  if (showAddDialog) {
    AddEditContactDialog(
      title = "New Contact",
      onSave = { name, nums ->
        onSaveNewContact(name, nums)
        showAddDialog = false
      },
      onDismiss = { showAddDialog = false }
    )
  }

  editingContact?.let { target ->
    AddEditContactDialog(
      initialName = target.displayName,
      initialNumbers = target.phoneNumbers.map { it.number },
      title = "Edit Contact",
      onSave = { name, nums ->
        onUpdateContact(target.id, name, nums)
        editingContact = null
      },
      onDismiss = { editingContact = null }
    )
  }

  deletingContact?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingContact = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Delete ${target.displayName}?") },
      text = { Text("This removes the contact from your Android address book.") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteContact(target.id)
            deletingContact = null
            selectedContact = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.declineRed)
        ) {
          Text("Delete", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingContact = null }) { Text("Cancel") }
      }
    )
  }

  simChooser?.let { (number, isVideo) ->
    SimSelectionDialog(
      number = number,
      sims = sims,
      onSelectSim = { slot ->
        simChooser = null
        onPlaceCall(number, slot, isVideo) {}
      },
      onDismiss = { simChooser = null }
    )
  }
}
