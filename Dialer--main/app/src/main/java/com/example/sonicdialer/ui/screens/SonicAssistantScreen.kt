package com.example.sonicdialer.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.model.AiLanguageOption
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalSonicColors
import java.util.Locale

data class AssistantChatMessage(
  val id: Long,
  val isUser: Boolean,
  val text: String,
  val modeBadge: String = ""
)

data class PendingAssistantCallConfirmation(
  val number: String,
  val displayName: String?
)

private val QUICK_PROMPTS = listOf(
  "Call the last number",
  "Yesterday's calls",
  "Show missed calls",
  "Show recordings",
  "Open Theme Studio",
  "Remind me in 15 min"
)

@Composable
fun SonicAssistantScreen(
  messages: List<AssistantChatMessage>,
  pendingCallConfirmation: PendingAssistantCallConfirmation?,
  ambiguousCandidates: List<ContactItem>,
  isBusy: Boolean,
  settings: SonicSettings,
  hasAiKeyConfigured: Boolean,
  onSubmitPrompt: (String) -> Unit,
  onConfirmCall: (PendingAssistantCallConfirmation) -> Unit,
  onCancelCall: () -> Unit,
  onSelectAmbiguousContact: (ContactItem) -> Unit,
  onChangeLanguage: (AiLanguageOption) -> Unit,
  onToggleHistory: (Boolean) -> Unit,
  onClearHistory: () -> Unit,
  onToggleTts: (Boolean) -> Unit,
  onOpenAiSettings: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val sonic = LocalSonicColors.current
  val resolved = remember(sonic.themeConfig) {
    sonic.themeConfig.resolveForScreen(ThemeTargetScreen.AI_ASSISTANT)
  }
  var inputText by remember { mutableStateOf("") }
  var voiceError by remember { mutableStateOf<String?>(null) }
  var lastSpokenId by remember { mutableLongStateOf(-1L) }

  var ttsReady by remember { mutableStateOf(false) }
  val ttsEngine = remember(context.applicationContext) {
    var instance: TextToSpeech? = null
    instance = TextToSpeech(context.applicationContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        instance?.language = when (settings.aiPreferredLanguage) {
          AiLanguageOption.TAMIL -> Locale("ta", "IN")
          AiLanguageOption.ENGLISH -> Locale.US
          else -> Locale("en", "IN")
        }
        ttsReady = true
      }
    }
    instance
  }

  DisposableEffect(ttsEngine) {
    onDispose {
      runCatching {
        ttsEngine.stop()
        ttsEngine.shutdown()
      }
    }
  }

  LaunchedEffect(messages.lastOrNull()?.id, settings.voiceTtsFeedbackEnabled, ttsReady) {
    val latest = messages.lastOrNull() ?: return@LaunchedEffect
    if (settings.voiceTtsFeedbackEnabled && ttsReady && !latest.isUser && latest.id != lastSpokenId && latest.id != 1L) {
      lastSpokenId = latest.id
      runCatching {
        ttsEngine.speak(latest.text.take(260), TextToSpeech.QUEUE_FLUSH, null, "sonic_ai_${latest.id}")
      }
    }
  }

  val voiceLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
      if (!spoken.isNullOrBlank()) {
        voiceError = null
        onSubmitPrompt(spoken)
      }
    }
  }

  val launchRecognizer = {
    val speechLang = when (settings.aiPreferredLanguage) {
      AiLanguageOption.TAMIL -> "ta-IN"
      AiLanguageOption.ENGLISH -> "en-US"
      else -> "en-IN"
    }
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang)
      putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in English, Tamil, or Tanglish")
    }
    runCatching { voiceLauncher.launch(intent) }.onFailure {
      voiceError = "Speech recognition unavailable on this device. Use text commands below."
    }
  }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      launchRecognizer()
    } else {
      voiceError = "Microphone permission is required for voice commands."
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("assistant_back_btn")) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = sonic.callGreen, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column {
          Text("Sonic AI Assistant", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            text = if (settings.aiEnabled && hasAiKeyConfigured) {
              "Hybrid: Offline NLU + ${settings.aiProvider.label}"
            } else {
              "Offline Mode (English / Tamil / Tanglish)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClearHistory, modifier = Modifier.testTag("assistant_clear_history_btn")) {
          Icon(Icons.Default.DeleteSweep, contentDescription = "Clear assistant history")
        }
        IconButton(onClick = onOpenAiSettings, modifier = Modifier.testTag("assistant_open_settings_btn")) {
          Icon(Icons.Default.Settings, contentDescription = "AI Settings")
        }
      }
    }

    // Language + History + TTS controls
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(bottom = 8.dp)
    ) {
      items(AiLanguageOption.entries) { lang ->
        FilterChip(
          selected = settings.aiPreferredLanguage == lang,
          onClick = { onChangeLanguage(lang) },
          label = { Text(lang.label, maxLines = 1) }
        )
      }
      item {
        FilterChip(
          selected = settings.voiceHistoryEnabled,
          onClick = { onToggleHistory(!settings.voiceHistoryEnabled) },
          leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text(if (settings.voiceHistoryEnabled) "History On" else "History Off") },
          modifier = Modifier.testTag("assistant_history_toggle")
        )
      }
      item {
        FilterChip(
          selected = settings.voiceTtsFeedbackEnabled,
          onClick = { onToggleTts(!settings.voiceTtsFeedbackEnabled) },
          leadingIcon = {
            Icon(
              if (settings.voiceTtsFeedbackEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
          },
          label = { Text(if (settings.voiceTtsFeedbackEnabled) "TTS On" else "TTS Off") },
          modifier = Modifier.testTag("assistant_tts_toggle")
        )
      }
    }

    // Quick suggestion pills
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(bottom = 8.dp)
    ) {
      items(QUICK_PROMPTS) { prompt ->
        LiquidGlassSurface(
          cornerRadius = 50.dp,
          onClick = { onSubmitPrompt(prompt) }
        ) {
          Text(
            text = prompt,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
          )
        }
      }
    }

    // Ambiguous contact disambiguation chooser
    if (ambiguousCandidates.isNotEmpty()) {
      LiquidGlassSurface(
        cornerRadius = 18.dp,
        accentTint = sonic.warningAmber,
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .testTag("assistant_ambiguity_card")
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Multiple matching contacts found — choose one:",
            style = MaterialTheme.typography.labelLarge,
            color = sonic.warningAmber
          )
          ambiguousCandidates.forEach { c ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectAmbiguousContact(c) }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              ContactAvatar(
                name = c.displayName,
                photoUri = c.photoUri,
                size = 34.dp,
                customPhoto = c.customPhoto
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(c.displayName, style = MaterialTheme.typography.titleSmall)
                Text(c.primaryNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text("Select", color = sonic.callGreen, style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }

    // Mandatory call confirmation card (never auto-dials silently)
    pendingCallConfirmation?.let { pending ->
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = sonic.callGreen.copy(alpha = 0.14f),
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .border(1.5.dp, sonic.callGreen, RoundedCornerShape(18.dp))
          .testTag("assistant_call_confirm_card")
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Confirm Call Placement", style = MaterialTheme.typography.labelLarge, color = sonic.callGreen)
          Text(
            text = pending.displayName?.let { "$it (${pending.number})" } ?: pending.number,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { onConfirmCall(pending) },
              colors = ButtonDefaults.buttonColors(containerColor = sonic.callGreen),
              modifier = Modifier
                .weight(1f)
                .testTag("assistant_confirm_call_btn")
            ) {
              Icon(Icons.Default.Call, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Call Now", color = Color.Black)
            }
            OutlinedButton(
              onClick = onCancelCall,
              modifier = Modifier.testTag("assistant_cancel_call_btn")
            ) {
              Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Cancel")
            }
          }
        }
      }
    }

    voiceError?.let { err ->
      Text(err, color = sonic.warningAmber, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(bottom = 6.dp))
    }

    // Chat messages
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(vertical = 8.dp)
    ) {
      items(messages, key = { it.id }) { msg ->
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
        ) {
          LiquidGlassSurface(
            cornerRadius = 18.dp,
            baseColor = if (msg.isUser) sonic.callGreen.copy(alpha = 0.22f) else Color(resolved.surfaceColorArgb),
            accentTint = if (msg.isUser) sonic.callGreen else Color(resolved.accentColorArgb),
            modifier = Modifier.fillMaxWidth(0.88f)
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              if (!msg.isUser && msg.modeBadge.isNotBlank()) {
                Text(
                  text = msg.modeBadge,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary
                )
              }
              Text(msg.text, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
    }

    // Input bar + Voice recognizer
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      IconButton(
        onClick = {
          val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
          ) == PackageManager.PERMISSION_GRANTED
          if (granted) {
            launchRecognizer()
          } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
          }
        },
        modifier = Modifier
          .size(48.dp)
          .testTag("assistant_voice_btn")
      ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxSize()) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Mic, contentDescription = "Voice command", tint = sonic.callGreen)
          }
        }
      }

      OutlinedTextField(
        value = inputText,
        onValueChange = { inputText = it },
        placeholder = { Text("Ask Sonic AI (EN / தமிழ் / Tanglish)...") },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
          .weight(1f)
          .testTag("assistant_text_input")
      )

      IconButton(
        onClick = {
          val text = inputText.trim()
          if (text.isNotEmpty() && !isBusy) {
            inputText = ""
            onSubmitPrompt(text)
          }
        },
        enabled = inputText.isNotBlank() && !isBusy,
        modifier = Modifier
          .size(48.dp)
          .testTag("assistant_send_btn")
      ) {
        Surface(
          shape = CircleShape,
          color = if (inputText.isNotBlank()) sonic.callGreen else MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxSize()
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.AutoMirrored.Filled.Send,
              contentDescription = "Send",
              tint = if (inputText.isNotBlank()) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}
