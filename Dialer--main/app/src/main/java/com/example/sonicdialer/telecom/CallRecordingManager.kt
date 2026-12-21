package com.example.sonicdialer.telecom

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.local.CallRecordingEntity
import com.example.sonicdialer.data.model.RecordingQualityOption
import com.example.sonicdialer.data.repository.CallRecordingRepository
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecordingState(
  val isRecording: Boolean = false,
  val isPaused: Boolean = false,
  val isSupported: Boolean = true,
  val statusMessage: String? = null,
  val elapsedSeconds: Long = 0L,
  val currentSourceLabel: String = "",
  val peakAmplitude: Int = 0,
  val isAudioSignalDetected: Boolean = false
)

data class RecordingCapabilityReport(
  val hasMicPermission: Boolean,
  val androidApiLevel: Int,
  val deviceLabel: String,
  val voiceCallLineSupported: Boolean,
  val microphoneCaptureTested: Boolean = false,
  val microphoneAudioCaptured: Boolean = false,
  val summary: String,
  val technicalReason: String
)

data class RecordingValidationResult(
  val isValid: Boolean,
  val playableDurationMs: Long,
  val fileSizeBytes: Long,
  val isSilent: Boolean,
  val reason: String
)

object RecordingAudioValidator {
  const val MIN_VALID_AUDIO_BYTES = 1024L
  const val SILENT_DURATION_THRESHOLD_MS = 2500L

  fun computeActiveRecordedMillis(
    startedAtMs: Long,
    nowMs: Long,
    accumulatedPausedMs: Long,
    currentPauseStartedMs: Long
  ): Long {
    val ongoingPause = if (currentPauseStartedMs > 0L) (nowMs - currentPauseStartedMs).coerceAtLeast(0L) else 0L
    return (nowMs - startedAtMs - accumulatedPausedMs - ongoingPause).coerceAtLeast(0L)
  }

  fun evaluateCapturedRecording(
    fileExists: Boolean,
    fileSizeBytes: Long,
    hasAudioTrack: Boolean,
    extractedDurationMs: Long,
    recordedDurationMs: Long,
    peakAmplitude: Int,
    wasMicMuted: Boolean = false
  ): RecordingValidationResult {
    if (!fileExists || fileSizeBytes <= 0L) {
      return RecordingValidationResult(
        isValid = false,
        playableDurationMs = 0L,
        fileSizeBytes = 0L,
        isSilent = true,
        reason = "Recording failed: no audio file was created."
      )
    }
    if (fileSizeBytes < MIN_VALID_AUDIO_BYTES) {
      return RecordingValidationResult(
        isValid = false,
        playableDurationMs = 0L,
        fileSizeBytes = fileSizeBytes,
        isSilent = true,
        reason = "Recording failed: captured file is empty ($fileSizeBytes bytes) — OS/OEM blocked call audio capture."
      )
    }
    val effectiveDuration = if (extractedDurationMs > 0L) extractedDurationMs else recordedDurationMs
    if (!hasAudioTrack || effectiveDuration <= 0L) {
      return RecordingValidationResult(
        isValid = false,
        playableDurationMs = 0L,
        fileSizeBytes = fileSizeBytes,
        isSilent = true,
        reason = "Recording failed: saved file has no playable audio track."
      )
    }
    val silent = peakAmplitude <= 0 && recordedDurationMs >= SILENT_DURATION_THRESHOLD_MS
    if (silent) {
      val reason = if (wasMicMuted) {
        "Recording discarded: microphone was muted, resulting in silent audio."
      } else {
        "Recording discarded: zero audio amplitude captured. Android 13 / Realme OS blocks third-party two-way call audio; enable Speaker to capture via mic."
      }
      return RecordingValidationResult(
        isValid = false,
        playableDurationMs = effectiveDuration,
        fileSizeBytes = fileSizeBytes,
        isSilent = true,
        reason = reason
      )
    }
    return RecordingValidationResult(
      isValid = true,
      playableDurationMs = effectiveDuration,
      fileSizeBytes = fileSizeBytes,
      isSilent = false,
      reason = "Audio verified (${PhoneNumberUtils.formatFileSize(fileSizeBytes)})"
    )
  }

  fun inspectSavedFile(file: File): Pair<Boolean, Long> {
    if (!file.exists() || file.length() < MIN_VALID_AUDIO_BYTES) return false to 0L
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(file.absolutePath)
      val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
      val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
      val durationMs = durationStr?.toLongOrNull() ?: 0L
      val ok = (hasAudio == null || hasAudio.equals("yes", ignoreCase = true)) && durationMs > 0L
      ok to durationMs
    } catch (_: Throwable) {
      false to 0L
    } finally {
      runCatching { retriever.release() }
    }
  }
}

class CallRecordingManager(
  private val context: Context,
  private val recordingRepository: CallRecordingRepository
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var recorder: MediaRecorder? = null
  private var activeFile: File? = null
  private var activeNumber: String = ""
  private var activeContactName: String? = null
  private var activeSourceLabel: String = ""
  private var activeQualityLabel: String = ""
  private var startedAtMillis: Long = 0L
  private var accumulatedPausedMs: Long = 0L
  private var currentPauseStartedMs: Long = 0L
  private var peakAmplitudeObserved: Int = 0
  private var sawMicMutedDuringCall: Boolean = false

  private val _state = MutableStateFlow(RecordingState())
  val state: StateFlow<RecordingState> = _state.asStateFlow()

  fun hasRecordPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  fun startRecording(
    phoneNumber: String,
    contactName: String?,
    quality: RecordingQualityOption
  ): Boolean {
    if (_state.value.isRecording) return true
    if (!hasRecordPermission()) {
      _state.value = RecordingState(
        isRecording = false,
        isSupported = false,
        statusMessage = "Microphone permission (RECORD_AUDIO) is required for call recording."
      )
      return false
    }

    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val micMuted = audioManager?.isMicrophoneMute == true
    sawMicMutedDuringCall = micMuted

    val dir = recordingRepository.getRecordingsDir()
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val safeTarget = (contactName ?: phoneNumber).replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
    val file = File(dir, "Call_${safeTarget}_$stamp.m4a")

    val sources = listOf(
      MediaRecorder.AudioSource.VOICE_CALL to "Two-Way Voice Line",
      MediaRecorder.AudioSource.MIC to "Device Microphone",
      MediaRecorder.AudioSource.VOICE_RECOGNITION to "Voice Recognition Mic",
      MediaRecorder.AudioSource.VOICE_COMMUNICATION to "Voice Communication"
    )

    for ((audioSource, label) in sources) {
      val instance = createRecorder()
      val started = runCatching {
        instance.setAudioSource(audioSource)
        instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        instance.setAudioChannels(1)
        instance.setAudioEncodingBitRate(quality.bitRate)
        instance.setAudioSamplingRate(quality.sampleRate)
        instance.setOutputFile(file.absolutePath)
        instance.prepare()
        instance.start()
        true
      }.getOrElse {
        runCatching { instance.release() }
        false
      }
      if (started) {
        recorder = instance
        activeFile = file
        activeNumber = phoneNumber
        activeContactName = contactName
        activeSourceLabel = label
        activeQualityLabel = quality.label
        startedAtMillis = System.currentTimeMillis()
        accumulatedPausedMs = 0L
        currentPauseStartedMs = 0L
        peakAmplitudeObserved = 0
        runCatching { instance.maxAmplitude }

        val msg = when {
          micMuted -> "Mic is muted — unmute to capture voice ($label)"
          audioSource == MediaRecorder.AudioSource.VOICE_CALL ->
            "Recording two-way voice line (Consent Notice)"
          else ->
            "Recording via $label (Consent Notice; use Speaker if remote voice is faint)"
        }
        _state.value = RecordingState(
          isRecording = true,
          isPaused = false,
          isSupported = true,
          statusMessage = msg,
          currentSourceLabel = label,
          peakAmplitude = 0,
          isAudioSignalDetected = false
        )
        CallNotificationHelper.showRecordingNotification(context, contactName ?: phoneNumber)
        return true
      }
    }

    runCatching { file.delete() }
    _state.value = RecordingState(
      isRecording = false,
      isPaused = false,
      isSupported = false,
      statusMessage = "Call recording failed: this Android / OEM audio policy blocked all recording sources."
    )
    return false
  }

  fun pauseRecording(): Boolean {
    val active = recorder ?: return false
    if (!_state.value.isRecording || _state.value.isPaused) return false
    val ok = runCatching {
      active.pause()
      true
    }.getOrDefault(false)
    if (ok) {
      currentPauseStartedMs = System.currentTimeMillis()
      _state.value = _state.value.copy(
        isPaused = true,
        statusMessage = "Recording paused ($activeSourceLabel)"
      )
    }
    return ok
  }

  fun resumeRecording(): Boolean {
    val active = recorder ?: return false
    if (!_state.value.isRecording || !_state.value.isPaused) return false
    val ok = runCatching {
      active.resume()
      true
    }.getOrDefault(false)
    if (ok) {
      if (currentPauseStartedMs > 0L) {
        accumulatedPausedMs += (System.currentTimeMillis() - currentPauseStartedMs).coerceAtLeast(0L)
        currentPauseStartedMs = 0L
      }
      _state.value = _state.value.copy(
        isPaused = false,
        statusMessage = "Recording resumed ($activeSourceLabel)"
      )
    }
    return ok
  }

  fun togglePauseResume(): Boolean {
    return if (_state.value.isPaused) resumeRecording() else pauseRecording()
  }

  fun stopRecording() {
    val active = recorder ?: run {
      _state.value = _state.value.copy(isRecording = false, isPaused = false)
      return
    }
    val file = activeFile
    val now = System.currentTimeMillis()
    val recordedDurationMs = RecordingAudioValidator.computeActiveRecordedMillis(
      startedAtMs = startedAtMillis,
      nowMs = now,
      accumulatedPausedMs = accumulatedPausedMs,
      currentPauseStartedMs = currentPauseStartedMs
    )
    val finalAmp = runCatching { active.maxAmplitude }.getOrDefault(0)
    peakAmplitudeObserved = maxOf(peakAmplitudeObserved, finalAmp)

    runCatching { active.stop() }
    runCatching { active.release() }
    recorder = null
    activeFile = null
    currentPauseStartedMs = 0L
    accumulatedPausedMs = 0L
    CallNotificationHelper.cancelRecordingNotification(context)

    if (file == null) {
      _state.value = RecordingState(
        isRecording = false,
        isPaused = false,
        isSupported = true,
        statusMessage = "Recording stopped (no output file)"
      )
      return
    }

    val (hasAudioTrack, extractedDurationMs) = RecordingAudioValidator.inspectSavedFile(file)
    val validation = RecordingAudioValidator.evaluateCapturedRecording(
      fileExists = file.exists(),
      fileSizeBytes = file.length(),
      hasAudioTrack = hasAudioTrack,
      extractedDurationMs = extractedDurationMs,
      recordedDurationMs = recordedDurationMs,
      peakAmplitude = peakAmplitudeObserved,
      wasMicMuted = sawMicMutedDuringCall
    )

    if (!validation.isValid) {
      runCatching { file.delete() }
      _state.value = RecordingState(
        isRecording = false,
        isPaused = false,
        isSupported = false,
        statusMessage = validation.reason
      )
      return
    }

    val finalDurationMs = validation.playableDurationMs
    _state.value = RecordingState(
      isRecording = false,
      isPaused = false,
      isSupported = true,
      statusMessage = "Saved (${PhoneNumberUtils.formatFileSize(validation.fileSizeBytes)}) • $activeSourceLabel",
      peakAmplitude = peakAmplitudeObserved,
      isAudioSignalDetected = peakAmplitudeObserved > 0
    )

    val entity = CallRecordingEntity(
      phoneNumber = activeNumber,
      contactName = activeContactName,
      filePath = file.absolutePath,
      fileName = file.name,
      durationMs = finalDurationMs,
      fileSizeBytes = validation.fileSizeBytes,
      audioSourceInfo = activeSourceLabel,
      qualityLabel = activeQualityLabel
    )
    scope.launch {
      recordingRepository.saveRecording(entity)
    }
  }

  fun tickElapsedIfRecording() {
    val cur = _state.value
    if (!cur.isRecording || cur.isPaused) return
    val activeMs = RecordingAudioValidator.computeActiveRecordedMillis(
      startedAtMs = startedAtMillis,
      nowMs = System.currentTimeMillis(),
      accumulatedPausedMs = accumulatedPausedMs,
      currentPauseStartedMs = currentPauseStartedMs
    )
    val secs = (activeMs / 1000L).coerceAtLeast(0L)
    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
    if (amp > peakAmplitudeObserved) {
      peakAmplitudeObserved = amp
    }
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val micMuted = audioManager?.isMicrophoneMute == true
    if (micMuted) sawMicMutedDuringCall = true

    val signalDetected = peakAmplitudeObserved > 0
    val updatedMessage = when {
      micMuted -> "Mic muted — audio capture silent"
      secs >= 3L && !signalDetected ->
        "No audio detected ($activeSourceLabel) — enable Speaker for remote caller"
      signalDetected -> "Capturing audio via $activeSourceLabel"
      else -> cur.statusMessage
    }

    _state.value = cur.copy(
      elapsedSeconds = secs,
      peakAmplitude = peakAmplitudeObserved,
      isAudioSignalDetected = signalDetected,
      statusMessage = updatedMessage
    )
  }

  suspend fun runCapabilityDiagnostics(): RecordingCapabilityReport = withContext(Dispatchers.IO) {
    val micGranted = hasRecordPermission()
    val device = "${Build.MANUFACTURER} ${Build.MODEL}"
    if (!micGranted) {
      return@withContext RecordingCapabilityReport(
        hasMicPermission = false,
        androidApiLevel = Build.VERSION.SDK_INT,
        deviceLabel = device,
        voiceCallLineSupported = false,
        microphoneCaptureTested = false,
        microphoneAudioCaptured = false,
        summary = "Microphone permission not granted",
        technicalReason = "Grant RECORD_AUDIO permission so Sonic AI Dialer can capture call audio where permitted."
      )
    }

    val voiceCallSupported = probeAudioSourceQuick(MediaRecorder.AudioSource.VOICE_CALL)
    val testFile = File(context.cacheDir, "sonic_probe_${System.currentTimeMillis()}.m4a")
    var micTestSucceeded = false
    var micPeak = 0

    val probeRecorder = createRecorder()
    try {
      probeRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
      probeRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      probeRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      probeRecorder.setAudioChannels(1)
      probeRecorder.setAudioEncodingBitRate(64_000)
      probeRecorder.setAudioSamplingRate(16_000)
      probeRecorder.setOutputFile(testFile.absolutePath)
      probeRecorder.prepare()
      probeRecorder.start()
      runCatching { probeRecorder.maxAmplitude }
      repeat(5) {
        delay(120L)
        val a = runCatching { probeRecorder.maxAmplitude }.getOrDefault(0)
        if (a > micPeak) micPeak = a
      }
      runCatching { probeRecorder.stop() }
      val (hasTrack, durMs) = RecordingAudioValidator.inspectSavedFile(testFile)
      micTestSucceeded = hasTrack && durMs > 0L && testFile.length() >= RecordingAudioValidator.MIN_VALID_AUDIO_BYTES
    } catch (_: Throwable) {
      micTestSucceeded = false
    } finally {
      runCatching { probeRecorder.release() }
      runCatching { testFile.delete() }
    }

    val audioDetected = micTestSucceeded && micPeak > 0
    val summary = when {
      voiceCallSupported && micTestSucceeded ->
        "Two-way call line & microphone recording supported"
      micTestSucceeded && audioDetected ->
        "Microphone capture verified (peak $micPeak); two-way line blocked by Android ${Build.VERSION.RELEASE}"
      micTestSucceeded ->
        "Mic encoder works (0 ambient sound during quiet probe); two-way line blocked by Android ${Build.VERSION.RELEASE}"
      else ->
        "Recording blocked or hardware mic busy on $device"
    }

    val reason = if (voiceCallSupported) {
      "Device firmware permitted VOICE_CALL audio capture."
    } else {
      "On Android 10–13 ($device), Android restricts MediaRecorder.AudioSource.VOICE_CALL to privileged system apps. Sonic AI Dialer uses Device Microphone with foregroundServiceType=\"phoneCall|microphone\" — enable Speakerphone during calls to capture the remote caller."
    }

    RecordingCapabilityReport(
      hasMicPermission = true,
      androidApiLevel = Build.VERSION.SDK_INT,
      deviceLabel = device,
      voiceCallLineSupported = voiceCallSupported,
      microphoneCaptureTested = true,
      microphoneAudioCaptured = audioDetected,
      summary = summary,
      technicalReason = reason
    )
  }

  private fun probeAudioSourceQuick(source: Int): Boolean {
    val probeFile = File(context.cacheDir, "sonic_src_probe_${System.currentTimeMillis()}.m4a")
    val r = createRecorder()
    return try {
      r.setAudioSource(source)
      r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      r.setOutputFile(probeFile.absolutePath)
      r.prepare()
      r.start()
      runCatching { r.stop() }
      true
    } catch (_: Throwable) {
      false
    } finally {
      runCatching { r.release() }
      runCatching { probeFile.delete() }
    }
  }

  @Suppress("DEPRECATION")
  private fun createRecorder(): MediaRecorder {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      MediaRecorder(context)
    } else {
      MediaRecorder()
    }
  }
}
