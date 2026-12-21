package com.example.sonicdialer.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.local.CallRecordingEntity
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object PlaybackMath {
  val SUPPORTED_SPEEDS = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
  const val SEEK_STEP_MS = 10_000

  fun clampSeekPosition(targetMs: Int, durationMs: Int): Int {
    if (durationMs <= 0) return 0
    return targetMs.coerceIn(0, durationMs)
  }

  fun seekByDelta(currentMs: Int, deltaMs: Int, durationMs: Int): Int {
    return clampSeekPosition(currentMs + deltaMs, durationMs)
  }

  fun remainingMillis(positionMs: Int, durationMs: Int): Int {
    if (durationMs <= 0) return 0
    return (durationMs - positionMs.coerceIn(0, durationMs)).coerceAtLeast(0)
  }

  fun progressFraction(positionMs: Int, durationMs: Int): Float {
    if (durationMs <= 0) return 0f
    return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  }

  fun formatSpeedLabel(speed: Float): String {
    return when (speed) {
      1.0f -> "1x"
      2.0f -> "2x"
      else -> "${speed}x"
    }
  }

  fun validatePlayableFile(file: File, inspectMetadata: Boolean = true): String? {
    if (!file.exists() || !file.isFile) {
      return "Recording file is missing from device storage."
    }
    val size = file.length()
    if (size <= 0L) {
      return "Recording file is empty (0 bytes) and cannot be played."
    }
    if (size < RecordingAudioValidator.MIN_VALID_AUDIO_BYTES) {
      return "Recording file is too small ($size bytes) and contains no playable audio."
    }
    if (inspectMetadata) {
      val retriever = MediaMetadataRetriever()
      val valid = try {
        retriever.setDataSource(file.absolutePath)
        val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull() ?: 0L
        (hasAudio == null || hasAudio.equals("yes", ignoreCase = true)) && durationMs > 0L
      } catch (_: Throwable) {
        false
      } finally {
        runCatching { retriever.release() }
      }
      if (!valid) {
        return "Recording file is corrupted or uses an unsupported audio format."
      }
    }
    return null
  }
}

data class PlayerSnapshot(
  val playingId: Long? = null,
  val isPlaying: Boolean = false,
  val positionMs: Int = 0,
  val durationMs: Int = 0,
  val playbackSpeed: Float = 1.0f,
  val isSpeedSupported: Boolean = true,
  val errorMessage: String? = null
)

class RecordingPlayerController(
  private val context: Context? = null,
  private val onSnapshotChanged: (PlayerSnapshot) -> Unit,
  private val onCompleted: () -> Unit,
  private val onPositionCheckpoint: (recordingId: Long, positionMs: Int, speed: Float) -> Unit = { _, _, _ -> }
) {
  private var mediaPlayer: MediaPlayer? = null
  private var currentRecordingId: Long? = null
  private var currentSpeed: Float = 1.0f
  private var speedSupported: Boolean = true
  private var cachedDurationMs: Int = 0
  private var isPaused: Boolean = false

  private val savedPositionsMs = ConcurrentHashMap<Long, Int>()
  private var focusRequest: AudioFocusRequest? = null
  private var noisyReceiverRegistered = false

  private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
    when (focusChange) {
      AudioManager.AUDIOFOCUS_LOSS,
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        if (mediaPlayer != null && !isPaused) {
          pause()
        }
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
      }
      AudioManager.AUDIOFOCUS_GAIN -> {
        runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
      }
    }
  }

  private val becomingNoisyReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && mediaPlayer != null && !isPaused) {
        pause()
      }
    }
  }

  fun seedSavedState(recordingId: Long, positionMs: Int, speed: Float) {
    if (recordingId > 0L && positionMs > 0) {
      savedPositionsMs[recordingId] = positionMs
    }
    if (speed in PlaybackMath.SUPPORTED_SPEEDS) {
      currentSpeed = speed
    }
  }

  fun savedPositionFor(recordingId: Long): Int = savedPositionsMs[recordingId] ?: 0

  fun togglePlayPause(recording: CallRecordingEntity): PlayerSnapshot {
    if (currentRecordingId == recording.id && mediaPlayer != null) {
      val player = mediaPlayer!!
      return if (!isPaused && runCatching { player.isPlaying }.getOrDefault(false)) {
        pause()
      } else {
        resume()
      }
    }
    return play(recording)
  }

  fun play(recording: CallRecordingEntity): PlayerSnapshot {
    saveCurrentPositionCheckpoint()
    stopInternal(clearError = true)
    val file = File(recording.filePath)
    val validationError = PlaybackMath.validatePlayableFile(file, inspectMetadata = true)
    if (validationError != null) {
      val snapshot = PlayerSnapshot(
        playingId = recording.id,
        isPlaying = false,
        positionMs = 0,
        durationMs = recording.durationMs.toInt().coerceAtLeast(0),
        playbackSpeed = currentSpeed,
        isSpeedSupported = speedSupported,
        errorMessage = validationError
      )
      onSnapshotChanged(snapshot)
      return snapshot
    }

    val player = MediaPlayer()
    val prepared = runCatching {
      player.setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()
      )
      player.setDataSource(file.absolutePath)
      player.prepare()
      true
    }.getOrDefault(false)

    if (!prepared) {
      runCatching { player.release() }
      val snapshot = PlayerSnapshot(
        playingId = recording.id,
        isPlaying = false,
        positionMs = 0,
        durationMs = 0,
        playbackSpeed = currentSpeed,
        isSpeedSupported = speedSupported,
        errorMessage = "Unable to decode recording file: format unsupported or file corrupted."
      )
      onSnapshotChanged(snapshot)
      return snapshot
    }

    cachedDurationMs = player.duration.coerceAtLeast(recording.durationMs.toInt().coerceAtLeast(0))
    val resumePos = (savedPositionsMs[recording.id] ?: 0).let { pos ->
      if (pos in 1 until (cachedDurationMs - 750).coerceAtLeast(1)) pos else 0
    }
    if (resumePos > 0) {
      runCatching { player.seekTo(resumePos) }
    }

    if (!requestAudioFocus()) {
      runCatching { player.release() }
      val snapshot = PlayerSnapshot(
        playingId = recording.id,
        isPlaying = false,
        positionMs = resumePos,
        durationMs = cachedDurationMs,
        playbackSpeed = currentSpeed,
        isSpeedSupported = speedSupported,
        errorMessage = "Audio focus unavailable right now (another call or media session is active)."
      )
      onSnapshotChanged(snapshot)
      return snapshot
    }

    speedSupported = applySpeedSafely(player, currentSpeed)
    val started = runCatching {
      player.start()
      true
    }.getOrDefault(false)

    if (!started) {
      abandonAudioFocus()
      runCatching { player.release() }
      val snapshot = PlayerSnapshot(
        playingId = recording.id,
        isPlaying = false,
        positionMs = 0,
        durationMs = cachedDurationMs,
        playbackSpeed = currentSpeed,
        isSpeedSupported = speedSupported,
        errorMessage = "Audio playback failed to start on this device."
      )
      onSnapshotChanged(snapshot)
      return snapshot
    }

    mediaPlayer = player
    currentRecordingId = recording.id
    isPaused = false
    registerNoisyReceiver()

    player.setOnCompletionListener {
      savedPositionsMs.remove(recording.id)
      onPositionCheckpoint(-1L, 0, currentSpeed)
      stop()
      onCompleted()
    }
    player.setOnErrorListener { _, _, _ ->
      stopInternal(clearError = false)
      onSnapshotChanged(
        PlayerSnapshot(
          playingId = recording.id,
          isPlaying = false,
          positionMs = 0,
          durationMs = cachedDurationMs,
          playbackSpeed = currentSpeed,
          isSpeedSupported = speedSupported,
          errorMessage = "Playback stopped due to an audio decoding error."
        )
      )
      true
    }

    val snapshot = PlayerSnapshot(
      playingId = recording.id,
      isPlaying = true,
      positionMs = resumePos,
      durationMs = cachedDurationMs,
      playbackSpeed = if (speedSupported) currentSpeed else 1.0f,
      isSpeedSupported = speedSupported,
      errorMessage = null
    )
    onSnapshotChanged(snapshot)
    return snapshot
  }

  fun pause(): PlayerSnapshot {
    val player = mediaPlayer ?: return currentSnapshot()
    val pos = runCatching {
      val current = player.currentPosition.coerceAtLeast(0)
      if (player.isPlaying) player.pause()
      isPaused = true
      current
    }.getOrDefault(0)
    currentRecordingId?.let { recId ->
      savedPositionsMs[recId] = pos
      onPositionCheckpoint(recId, pos, currentSpeed)
    }
    val snapshot = PlayerSnapshot(
      playingId = currentRecordingId,
      isPlaying = false,
      positionMs = pos,
      durationMs = cachedDurationMs,
      playbackSpeed = currentSpeed,
      isSpeedSupported = speedSupported,
      errorMessage = null
    )
    onSnapshotChanged(snapshot)
    return snapshot
  }

  fun resume(): PlayerSnapshot {
    val player = mediaPlayer ?: return currentSnapshot()
    if (!requestAudioFocus()) {
      return currentSnapshot().copy(
        errorMessage = "Cannot resume playback while audio focus is held by an active call."
      )
    }
    registerNoisyReceiver()
    speedSupported = applySpeedSafely(player, currentSpeed)
    runCatching {
      player.start()
      isPaused = false
    }
    val pos = runCatching { player.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
    val snapshot = PlayerSnapshot(
      playingId = currentRecordingId,
      isPlaying = true,
      positionMs = pos,
      durationMs = cachedDurationMs,
      playbackSpeed = if (speedSupported) currentSpeed else 1.0f,
      isSpeedSupported = speedSupported,
      errorMessage = null
    )
    onSnapshotChanged(snapshot)
    return snapshot
  }

  fun seekTo(targetMs: Int): PlayerSnapshot {
    val player = mediaPlayer ?: return currentSnapshot()
    val clamped = PlaybackMath.clampSeekPosition(targetMs, cachedDurationMs)
    runCatching { player.seekTo(clamped) }
    currentRecordingId?.let { recId ->
      savedPositionsMs[recId] = clamped
      onPositionCheckpoint(recId, clamped, currentSpeed)
    }
    val snapshot = PlayerSnapshot(
      playingId = currentRecordingId,
      isPlaying = !isPaused && runCatching { player.isPlaying }.getOrDefault(false),
      positionMs = clamped,
      durationMs = cachedDurationMs,
      playbackSpeed = if (speedSupported) currentSpeed else 1.0f,
      isSpeedSupported = speedSupported,
      errorMessage = null
    )
    onSnapshotChanged(snapshot)
    return snapshot
  }

  fun seekBy(deltaMs: Int): PlayerSnapshot {
    val player = mediaPlayer ?: return currentSnapshot()
    val current = runCatching { player.currentPosition }.getOrDefault(0)
    return seekTo(PlaybackMath.seekByDelta(current, deltaMs, cachedDurationMs))
  }

  fun setSpeed(speed: Float): PlayerSnapshot {
    currentSpeed = speed
    val player = mediaPlayer
    if (player != null) {
      if (!isPaused && runCatching { player.isPlaying }.getOrDefault(false)) {
        speedSupported = applySpeedSafely(player, speed)
      }
      val pos = runCatching { player.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
      currentRecordingId?.let { onPositionCheckpoint(it, pos, currentSpeed) }
      val snapshot = PlayerSnapshot(
        playingId = currentRecordingId,
        isPlaying = !isPaused,
        positionMs = pos,
        durationMs = cachedDurationMs,
        playbackSpeed = if (speedSupported) currentSpeed else 1.0f,
        isSpeedSupported = speedSupported,
        errorMessage = if (!speedSupported) "Variable playback speed is not supported by this codec." else null
      )
      onSnapshotChanged(snapshot)
      return snapshot
    }
    val snapshot = PlayerSnapshot(playbackSpeed = currentSpeed, isSpeedSupported = speedSupported)
    onSnapshotChanged(snapshot)
    return snapshot
  }

  fun pollProgress(): PlayerSnapshot? {
    val player = mediaPlayer ?: return null
    if (isPaused) return null
    val playing = runCatching { player.isPlaying }.getOrDefault(false)
    val pos = runCatching { player.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
    currentRecordingId?.let { recId ->
      savedPositionsMs[recId] = pos
    }
    return PlayerSnapshot(
      playingId = currentRecordingId,
      isPlaying = playing,
      positionMs = pos,
      durationMs = cachedDurationMs,
      playbackSpeed = if (speedSupported) currentSpeed else 1.0f,
      isSpeedSupported = speedSupported,
      errorMessage = null
    )
  }

  fun stop() {
    saveCurrentPositionCheckpoint()
    stopInternal(clearError = true)
    onSnapshotChanged(PlayerSnapshot(playbackSpeed = currentSpeed, isSpeedSupported = speedSupported))
  }

  fun release() {
    saveCurrentPositionCheckpoint()
    stopInternal(clearError = true)
  }

  fun currentRecordingIdOrNull(): Long? = currentRecordingId

  private fun saveCurrentPositionCheckpoint() {
    val recId = currentRecordingId ?: return
    val pos = runCatching { mediaPlayer?.currentPosition?.coerceAtLeast(0) }.getOrNull() ?: return
    savedPositionsMs[recId] = pos
    onPositionCheckpoint(recId, pos, currentSpeed)
  }

  private fun stopInternal(clearError: Boolean) {
    unregisterNoisyReceiver()
    abandonAudioFocus()
    val active = mediaPlayer
    mediaPlayer = null
    currentRecordingId = null
    cachedDurationMs = 0
    isPaused = false
    if (active != null) {
      runCatching {
        if (active.isPlaying) active.stop()
      }
      runCatching { active.release() }
    }
    if (clearError) {
      speedSupported = true
    }
  }

  private fun requestAudioFocus(): Boolean {
    val ctx = context ?: return true
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()
      )
      .setOnAudioFocusChangeListener(audioFocusChangeListener)
      .build()
    focusRequest = req
    return runCatching {
      am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }.getOrDefault(true)
  }

  private fun abandonAudioFocus() {
    val ctx = context ?: return
    val req = focusRequest ?: return
    focusRequest = null
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching { am.abandonAudioFocusRequest(req) }
  }

  private fun registerNoisyReceiver() {
    val ctx = context ?: return
    if (noisyReceiverRegistered) return
    runCatching {
      ContextCompat.registerReceiver(
        ctx,
        becomingNoisyReceiver,
        IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
        ContextCompat.RECEIVER_NOT_EXPORTED
      )
      noisyReceiverRegistered = true
    }
  }

  private fun unregisterNoisyReceiver() {
    val ctx = context ?: return
    if (!noisyReceiverRegistered) return
    noisyReceiverRegistered = false
    runCatching { ctx.unregisterReceiver(becomingNoisyReceiver) }
  }

  private fun applySpeedSafely(player: MediaPlayer, speed: Float): Boolean {
    return runCatching {
      val params = player.playbackParams
      params.speed = speed
      player.playbackParams = params
      true
    }.getOrDefault(false)
  }

  private fun currentSnapshot(): PlayerSnapshot {
    val pos = currentRecordingId?.let { savedPositionsMs[it] } ?: 0
    return PlayerSnapshot(
      playingId = currentRecordingId,
      isPlaying = false,
      positionMs = pos,
      durationMs = cachedDurationMs,
      playbackSpeed = currentSpeed,
      isSpeedSupported = speedSupported,
      errorMessage = null
    )
  }
}
