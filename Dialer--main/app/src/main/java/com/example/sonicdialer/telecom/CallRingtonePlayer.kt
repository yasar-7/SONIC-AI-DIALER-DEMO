package com.example.sonicdialer.telecom

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reliable ringtone playback controller for InCallService (IN_CALL_SERVICE_RINGING = true).
 *
 * Root causes addressed:
 * - Previously used prepareAsync() returning true immediately, causing async OnErrorListener failures
 *   to release the player silently without falling back to default ringtone or RingtoneManager.
 * - Tracks preparation & playback state safely to prevent duplicate playback while allowing fallback.
 * - Requests transient ringtone AudioFocus and restores previous audio state when the call stops/ends.
 */
class CallRingtonePlayer(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private var mediaPlayer: MediaPlayer? = null
  private var fallbackRingtone: Ringtone? = null
  private var focusRequest: AudioFocusRequest? = null
  private var activeCallId: String? = null
  private var isPreparing: Boolean = false
  private var savedAudioMode: Int? = null

  private val ringtoneAudioAttributes: AudioAttributes by lazy {
    AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .setLegacyStreamType(AudioManager.STREAM_RING)
      .build()
  }

  private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
    when (change) {
      // Only pause on permanent focus loss; transient ducking can fire on Android 13 when call notifications post
      AudioManager.AUDIOFOCUS_LOSS -> {
        pauseOrSilenceForInterruption()
      }
    }
  }

  @Synchronized
  fun startIfAllowed(
    callId: String,
    customUriString: String?,
    isVipBypassDnd: Boolean = false
  ) {
    if (activeCallId == callId && (isPreparing || isPlaying())) {
      return
    }
    stop()

    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
      return
    }
    val ringVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING)
    if (ringVolume <= 0) {
      return
    }
    if (!isAllowedByDnd(isVipBypassDnd)) {
      return
    }

    val uriCandidates = buildUriFallbackList(customUriString)
    if (uriCandidates.isEmpty()) return

    requestRingtoneFocus(audioManager)
    activeCallId = callId
    isPreparing = true

    scope.launch {
      var started = false
      for (candidate in uriCandidates) {
        if (!isCallStillActive(callId)) return@launch
        if (tryStartMediaPlayerSync(callId, candidate)) {
          started = true
          break
        }
      }
      if (!started && isCallStillActive(callId)) {
        tryStartFallbackRingtone(callId, uriCandidates)
      }
      markPreparingDone(callId)
    }
  }

  @Synchronized
  private fun isCallStillActive(callId: String): Boolean = activeCallId == callId

  @Synchronized
  private fun markPreparingDone(callId: String) {
    if (activeCallId == callId) {
      isPreparing = false
    }
  }

  @Synchronized
  private fun pauseOrSilenceForInterruption() {
    mediaPlayer?.let { mp ->
      runCatching { if (mp.isPlaying) mp.pause() }
    }
    fallbackRingtone?.let { rt ->
      runCatching { if (rt.isPlaying) rt.stop() }
    }
  }

  @Synchronized
  fun stop() {
    activeCallId = null
    isPreparing = false
    mediaPlayer?.let { mp ->
      runCatching {
        if (mp.isPlaying) mp.stop()
      }
      runCatching { mp.reset() }
      runCatching { mp.release() }
    }
    mediaPlayer = null

    fallbackRingtone?.let { rt ->
      runCatching {
        if (rt.isPlaying) rt.stop()
      }
    }
    fallbackRingtone = null

    abandonRingtoneFocus()
  }

  @Synchronized
  fun restoreAudioStateAfterCall() {
    stop()
    savedAudioMode = null
  }

  @Synchronized
  fun isPlaying(): Boolean {
    val mpPlaying = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
    val rtPlaying = runCatching { fallbackRingtone?.isPlaying == true }.getOrDefault(false)
    return mpPlaying || rtPlaying
  }

  fun resolveRingtoneUri(customUriString: String?): Uri? {
    return buildUriFallbackList(customUriString).firstOrNull()
  }

  private fun buildUriFallbackList(customUriString: String?): List<Uri> {
    val list = ArrayList<Uri>(4)
    if (!customUriString.isNullOrBlank()) {
      runCatching { Uri.parse(customUriString) }.getOrNull()?.let { list.add(it) }
    }
    RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)?.let {
      if (!list.contains(it)) list.add(it)
    }
    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let {
      if (!list.contains(it)) list.add(it)
    }
    Settings.System.DEFAULT_RINGTONE_URI?.let {
      if (!list.contains(it)) list.add(it)
    }
    return list
  }

  private fun isAllowedByDnd(isVipBypassDnd: Boolean): Boolean {
    if (isVipBypassDnd) return true
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return true
    return when (nm.currentInterruptionFilter) {
      NotificationManager.INTERRUPTION_FILTER_NONE,
      NotificationManager.INTERRUPTION_FILTER_ALARMS -> false
      NotificationManager.INTERRUPTION_FILTER_PRIORITY -> {
        val policy = runCatching { nm.notificationPolicy }.getOrNull()
        policy == null || (policy.priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_CALLS) != 0
      }
      else -> true
    }
  }

  private fun tryStartMediaPlayerSync(callId: String, uri: Uri): Boolean {
    val player = MediaPlayer()
    return runCatching {
      player.setAudioAttributes(ringtoneAudioAttributes)
      player.setDataSource(context, uri)
      player.isLooping = true
      player.prepare()
      synchronized(this@CallRingtonePlayer) {
        if (activeCallId != callId) {
          runCatching { player.release() }
          return false
        }
        player.setOnErrorListener { failed, _, _ ->
          runCatching { failed.release() }
          synchronized(this@CallRingtonePlayer) {
            if (mediaPlayer === failed) mediaPlayer = null
          }
          true
        }
        mediaPlayer = player
        player.start()
      }
      true
    }.getOrElse {
      runCatching { player.release() }
      false
    }
  }

  @Synchronized
  private fun tryStartFallbackRingtone(callId: String, uriCandidates: List<Uri>) {
    if (activeCallId != callId) return
    for (uri in uriCandidates) {
      val ringtone = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull() ?: continue
      val ok = runCatching {
        ringtone.audioAttributes = ringtoneAudioAttributes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          ringtone.isLooping = true
        }
        ringtone.play()
        fallbackRingtone = ringtone
        true
      }.getOrDefault(false)
      if (ok) return
    }
  }

  private fun requestRingtoneFocus(audioManager: AudioManager) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(ringtoneAudioAttributes)
        .setAcceptsDelayedFocusGain(false)
        .setOnAudioFocusChangeListener(audioFocusListener)
        .build()
      focusRequest = req
      runCatching { audioManager.requestAudioFocus(req) }
    } else {
      @Suppress("DEPRECATION")
      runCatching {
        audioManager.requestAudioFocus(audioFocusListener, AudioManager.STREAM_RING, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
      }
    }
  }

  private fun abandonRingtoneFocus() {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      focusRequest?.let { req ->
        runCatching { audioManager.abandonAudioFocusRequest(req) }
      }
      focusRequest = null
    } else {
      @Suppress("DEPRECATION")
      runCatching { audioManager.abandonAudioFocus(audioFocusListener) }
    }
  }

  companion object {
    fun selectCustomRingtoneCandidate(
      contactUri: String?,
      vipGroupUri: String?,
      defaultAppUri: String?,
      isVip: Boolean
    ): String? {
      return contactUri?.takeIf { it.isNotBlank() }
        ?: if (isVip) {
          vipGroupUri?.takeIf { it.isNotBlank() } ?: defaultAppUri?.takeIf { it.isNotBlank() }
        } else {
          defaultAppUri?.takeIf { it.isNotBlank() }
        }
    }
  }
}
