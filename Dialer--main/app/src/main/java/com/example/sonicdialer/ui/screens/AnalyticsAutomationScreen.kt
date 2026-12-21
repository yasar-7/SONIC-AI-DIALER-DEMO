package com.example.sonicdialer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sonicdialer.ai.AutomationActionType
import com.example.sonicdialer.ai.AutomationTriggerType
import com.example.sonicdialer.ai.CallAnalyticsSummary
import com.example.sonicdialer.ai.DailyCallBucket
import com.example.sonicdialer.data.local.AutomationRuleEntity
import com.example.sonicdialer.data.local.CallNoteSummaryEntity
import com.example.sonicdialer.data.local.CallReminderEntity
import com.example.sonicdialer.util.PhoneNumberUtils
import com.example.ui.theme.LocalSonicColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsAutomationScreen(
  analytics: CallAnalyticsSummary,
  callSummaries: List<CallNoteSummaryEntity>,
  automationRules: List<AutomationRuleEntity>,
  reminders: List<CallReminderEntity>,
  isSummarizing: Boolean,
  hasAiKeyConfigured: Boolean,
  onSaveAndSummarizeCall: (number: String, name: String?, notes: String, transcript: String, hasConsent: Boolean, useOnlineAi: Boolean) -> Unit,
  onDeleteSummary: (Long) -> Unit,
  onAddAutomationRule: (name: String, trigger: AutomationTriggerType, triggerParam: String, action: AutomationActionType, actionParam: String) -> Unit,
  onToggleAutomationRule: (Long, Boolean) -> Unit,
  onDeleteAutomationRule: (Long) -> Unit,
  onEvaluateBatteryRules: () -> Unit,
  onCreateReminder: (String, String?, String, Int) -> Unit,
  onUpdateReminder: (Long, String, String?, String, Int) -> Unit,
  onCompleteReminder: (Long) -> Unit,
  onDeleteReminder: (Long) -> Unit,
  onCallNumber: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val sonic = LocalSonicColors.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var showNewRuleDialog by remember { mutableStateOf(false) }
  var editingReminder by remember { mutableStateOf<CallReminderEntity?>(null) }
  var showCreateReminderDialog by remember { mutableStateOf(false) }

  // Live Call Notes draft state
  var notePhone by remember { mutableStateOf("") }
  var noteContact by remember { mutableStateOf("") }
  var noteBody by remember { mutableStateOf("") }
  var transcriptBody by remember { mutableStateOf("") }
  var noteConsent by remember { mutableStateOf(true) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("analytics_back_btn")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
      }
      Column {
        Text("Insights, Notes & Rules", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
          "100% real call analytics, summaries, rules & reminders",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Analytics") })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Notes/AI") })
      Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Rules") })
      Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Reminders") })
    }

    Spacer(Modifier.height(10.dp))

    when (selectedTab) {
      0 -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 24.dp)
        ) {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Total Calls", analytics.totalCalls.toString(), sonic.callGreen, Modifier.weight(1f))
              KpiCard("Missed", analytics.missedCount.toString(), sonic.declineRed, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard(
                "Talk Time",
                PhoneNumberUtils.formatDuration(analytics.totalTalkSeconds),
                MaterialTheme.colorScheme.primary,
                Modifier.weight(1f)
              )
              KpiCard(
                "Peak Hour",
                analytics.peakHour24?.let { String.format(Locale.US, "%02d:00", it) } ?: "—",
                sonic.warningAmber,
                Modifier.weight(1f)
              )
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Incoming", analytics.incomingAnswered.toString(), sonic.callGreen, Modifier.weight(1f))
              KpiCard("Outgoing", analytics.outgoingAnswered.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
              KpiCard("Spam/Blocked", (analytics.spamFlaggedCount + analytics.blockedOrRejectedCount).toString(), sonic.declineRed, Modifier.weight(1f))
            }
          }

          item {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
                .testTag("analytics_7day_chart")
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Last 7 Days Call Volume", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (analytics.dailyBuckets.isEmpty()) {
                  Text("No call log records available yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                  WeeklyCallBarChart(
                    buckets = analytics.dailyBuckets,
                    totalColor = sonic.callGreen,
                    missedColor = sonic.declineRed
                  )
                }
              }
            }
          }

          if (analytics.topContacts.isNotEmpty()) {
            item {
              Text("Most Contacted", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(analytics.topContacts, key = { it.number }) { stat ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(14.dp))
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(stat.displayLabel, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                      "${stat.callCount} call(s) • ${PhoneNumberUtils.formatDuration(stat.totalTalkSeconds)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  IconButton(onClick = { onCallNumber(stat.number) }) {
                    Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen)
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 24.dp)
        ) {
          item {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live Call Notes & Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  "Summaries clearly separate your observed notes/transcript from AI-suggested next steps.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = noteContact,
                    onValueChange = { noteContact = it },
                    label = { Text("Caller Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                  )
                  OutlinedTextField(
                    value = notePhone,
                    onValueChange = { notePhone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                  )
                }
                OutlinedTextField(
                  value = noteBody,
                  onValueChange = { noteBody = it },
                  label = { Text("Call Notes") },
                  minLines = 2,
                  maxLines = 5,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("call_note_input")
                )
                OutlinedTextField(
                  value = transcriptBody,
                  onValueChange = { transcriptBody = it },
                  label = { Text("Authorized Transcript Snippet (Optional)") },
                  minLines = 2,
                  maxLines = 4,
                  modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Checkbox(checked = noteConsent, onCheckedChange = { noteConsent = it })
                  Text(
                    "I confirm I have participant permission for these notes/transcript",
                    style = MaterialTheme.typography.labelSmall
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  Button(
                    onClick = {
                      onSaveAndSummarizeCall(notePhone, noteContact.ifBlank { null }, noteBody, transcriptBody, noteConsent, false)
                      noteBody = ""
                      transcriptBody = ""
                    },
                    enabled = (noteBody.isNotBlank() || transcriptBody.isNotBlank()) && !isSummarizing && noteConsent,
                    colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                    modifier = Modifier.weight(1f)
                  ) {
                    Text("Save & Offline Summary", color = Color.Black)
                  }
                  if (hasAiKeyConfigured) {
                    OutlinedButton(
                      onClick = {
                        onSaveAndSummarizeCall(notePhone, noteContact.ifBlank { null }, noteBody, transcriptBody, noteConsent, true)
                        noteBody = ""
                        transcriptBody = ""
                      },
                      enabled = (noteBody.isNotBlank() || transcriptBody.isNotBlank()) && !isSummarizing && noteConsent
                    ) {
                      Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(if (isSummarizing) "..." else "AI Summary")
                    }
                  }
                }
              }
            }
          }

          items(callSummaries, key = { it.id }) { entry ->
            val dateStr = remember(entry.createdAt) {
              SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(entry.createdAt))
            }
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      entry.contactName?.takeIf { it.isNotBlank() } ?: entry.phoneNumber.ifBlank { "Call Note" },
                      style = MaterialTheme.typography.titleMedium
                    )
                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  IconButton(onClick = { onDeleteSummary(entry.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete summary", tint = sonic.declineRed)
                  }
                }
                Text(entry.aiSummaryText, style = MaterialTheme.typography.bodySmall)
              }
            }
          }
        }
      }

      2 -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 24.dp)
        ) {
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = { showNewRuleDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
                modifier = Modifier
                  .weight(1f)
                  .testTag("add_automation_rule_btn")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("New IF/ELSE Rule", color = Color.Black)
              }
              OutlinedButton(onClick = onEvaluateBatteryRules) {
                Icon(Icons.Default.BatteryAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Check Battery")
              }
            }
          }

          if (automationRules.isEmpty()) {
            item {
              Text(
                "Create safe rules like: IF missed call from Mom -> Schedule reminder in 10 min, or IF battery <= 15% -> Enable Low RAM mode.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          } else {
            items(automationRules, key = { it.id }) { rule ->
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
              ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(rule.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                      "IF ${rule.triggerType} (${rule.triggerParam.ifBlank { "Any" }}) -> ${rule.actionType}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                      "Triggered ${rule.triggerCount} time(s)",
                      style = MaterialTheme.typography.labelSmall,
                      color = sonic.callGreen
                    )
                  }
                  Switch(checked = rule.isEnabled, onCheckedChange = { onToggleAutomationRule(rule.id, it) })
                  IconButton(onClick = { onDeleteAutomationRule(rule.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete rule", tint = sonic.declineRed)
                  }
                }
              }
            }
          }
        }
      }

      3 -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 24.dp)
        ) {
          item {
            Button(
              onClick = { showCreateReminderDialog = true },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("add_smart_reminder_btn")
            ) {
              Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("New Smart Callback Reminder", color = Color.Black)
            }
          }

          items(reminders, key = { it.id }) { rem ->
            val timeStr = remember(rem.triggerAtMillis) {
              SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(rem.triggerAtMillis))
            }
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    rem.contactName?.takeIf { it.isNotBlank() } ?: rem.phoneNumber,
                    style = MaterialTheme.typography.titleMedium
                  )
                  Text(
                    "$timeStr • ${rem.note.ifBlank { "Callback reminder" }}" + if (rem.isCompleted) " (Done)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                IconButton(onClick = { onCallNumber(rem.phoneNumber) }) {
                  Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen)
                }
                IconButton(onClick = { editingReminder = rem }) {
                  Icon(Icons.Default.Edit, contentDescription = "Edit reminder")
                }
                if (!rem.isCompleted) {
                  IconButton(onClick = { onCompleteReminder(rem.id) }) {
                    Icon(Icons.Default.Check, contentDescription = "Mark done")
                  }
                }
                IconButton(onClick = { onDeleteReminder(rem.id) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete reminder", tint = sonic.declineRed)
                }
              }
            }
          }
        }
      }
    }
  }

  if (showNewRuleDialog) {
    var ruleName by remember { mutableStateOf("Auto-Remind Missed VIP") }
    var trigger by remember { mutableStateOf(AutomationTriggerType.MISSED_CALL_FROM_CONTACT) }
    var triggerParam by remember { mutableStateOf("") }
    var action by remember { mutableStateOf(AutomationActionType.CREATE_REMINDER) }
    var actionParam by remember { mutableStateOf("15") }

    AlertDialog(
      onDismissRequest = { showNewRuleDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Create IF / ELSE Rule") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = ruleName, onValueChange = { ruleName = it }, label = { Text("Rule Name") }, singleLine = true)
          Text("IF Trigger:", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AutomationTriggerType.entries.forEach { t ->
              FilterChip(selected = trigger == t, onClick = { trigger = t }, label = { Text(t.label) })
            }
          }
          OutlinedTextField(
            value = triggerParam,
            onValueChange = { triggerParam = it },
            label = { Text(if (trigger == AutomationTriggerType.BATTERY_LOW) "Battery % Threshold (e.g. 15)" else "Contact Name / Number (blank = Any)") },
            singleLine = true
          )
          Text("THEN Action:", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AutomationActionType.entries.forEach { a ->
              FilterChip(selected = action == a, onClick = { action = a }, label = { Text(a.label) })
            }
          }
          if (action == AutomationActionType.CREATE_REMINDER) {
            OutlinedTextField(
              value = actionParam,
              onValueChange = { actionParam = it.filter { ch -> ch.isDigit() } },
              label = { Text("Reminder Delay (minutes)") },
              singleLine = true
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onAddAutomationRule(ruleName.ifBlank { trigger.label }, trigger, triggerParam.trim(), action, actionParam.trim())
            showNewRuleDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
        ) {
          Text("Save Rule", color = Color.Black)
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewRuleDialog = false }) { Text("Cancel") }
      }
    )
  }

  editingReminder?.let { target ->
    ReminderEditorDialog(
      title = "Edit Reminder",
      initialNumber = target.phoneNumber,
      initialName = target.contactName.orEmpty(),
      initialNote = target.note,
      initialDelayMins = 15,
      onSave = { num, name, note, mins ->
        onUpdateReminder(target.id, num, name.ifBlank { null }, note, mins)
        editingReminder = null
      },
      onDismiss = { editingReminder = null }
    )
  }

  if (showCreateReminderDialog) {
    ReminderEditorDialog(
      title = "New Smart Reminder",
      initialNumber = "",
      initialName = "",
      initialNote = "",
      initialDelayMins = 15,
      onSave = { num, name, note, mins ->
        onCreateReminder(num, name.ifBlank { null }, note, mins)
        showCreateReminderDialog = false
      },
      onDismiss = { showCreateReminderDialog = false }
    )
  }
}

@Composable
private fun ReminderEditorDialog(
  title: String,
  initialNumber: String,
  initialName: String,
  initialNote: String,
  initialDelayMins: Int,
  onSave: (String, String, String, Int) -> Unit,
  onDismiss: () -> Unit
) {
  val sonic = LocalSonicColors.current
  var number by remember { mutableStateOf(initialNumber) }
  var name by remember { mutableStateOf(initialName) }
  var note by remember { mutableStateOf(initialNote) }
  var delayText by remember { mutableStateOf(initialDelayMins.toString()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Phone Number") }, singleLine = true)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact Name (Optional)") }, singleLine = true)
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, singleLine = false)
        OutlinedTextField(
          value = delayText,
          onValueChange = { delayText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Remind In (Minutes)") },
          singleLine = true
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val mins = delayText.toIntOrNull()?.coerceIn(1, 10_080) ?: 15
          if (number.isNotBlank()) onSave(number.trim(), name.trim(), note.trim(), mins)
        },
        enabled = number.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen)
      ) {
        Text("Save", color = Color.Black)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
private fun KpiCard(
  title: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  val sonic = LocalSonicColors.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = modifier.border(1.dp, sonic.dividerSubtle, RoundedCornerShape(16.dp))
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
    }
  }
}

@Composable
private fun WeeklyCallBarChart(
  buckets: List<DailyCallBucket>,
  totalColor: Color,
  missedColor: Color
) {
  val maxVal = remember(buckets) { (buckets.maxOfOrNull { it.totalCalls } ?: 1).coerceAtLeast(1) }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(130.dp)
    ) {
      val slotWidth = size.width / buckets.size.coerceAtLeast(1)
      val barWidth = (slotWidth * 0.42f).coerceAtMost(34f)
      buckets.forEachIndexed { idx, bucket ->
        val centerX = idx * slotWidth + slotWidth / 2f
        val totalHeight = (bucket.totalCalls.toFloat() / maxVal.toFloat()) * (size.height - 12f)
        if (totalHeight > 0f) {
          drawRoundRect(
            color = totalColor.copy(alpha = 0.85f),
            topLeft = Offset(centerX - barWidth / 2f, size.height - totalHeight),
            size = Size(barWidth, totalHeight),
            cornerRadius = CornerRadius(8f, 8f)
          )
        }
        val missedHeight = (bucket.missedCalls.toFloat() / maxVal.toFloat()) * (size.height - 12f)
        if (missedHeight > 0f) {
          drawRoundRect(
            color = missedColor,
            topLeft = Offset(centerX - barWidth / 2f, size.height - missedHeight),
            size = Size(barWidth, missedHeight),
            cornerRadius = CornerRadius(6f, 6f)
          )
        }
      }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
      buckets.forEach { bucket ->
        Text(
          text = "${bucket.dayLabel}\n${bucket.totalCalls}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}
