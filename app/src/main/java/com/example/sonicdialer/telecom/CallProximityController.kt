package com.example.sonicdialer.telecom

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.telecom.CallAudioState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ProximityMath {
  /**
   * Determines whether a TYPE_PROXIMITY reading represents an object (ear/face) near the earpiece.
   * Handles both binary sensors (0f vs maximumRange) and continuous cm sensors safely.
   */
  fun isNearDistance(distanceCm: Float, maxRangeCm: Float): Boolean {
    if (maxRangeCm <= 0f) return distanceCm < 1.0f
    val threshold = minOf(maxRangeCm, 5.0f)
    return distanceCm < threshold && distanceCm < maxRangeCm
  }

  fun shouldEnableProximityScreenOff(
    hasActiveOrDialingCall: Boolean,
    isIncomingRingingOnly: Boolean,
    audioRoute: Int,
    isForegroundCallUi: Boolean
  ): Boolean {
    if (!hasActiveOrDialingCall || isIncomingRingingOnly || !isForegroundCallUi) return false
    return audioRoute == CallAudioState.ROUTE_EARPIECE
  }
}

/**
 * Manages Android PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK and Sensor.TYPE_PROXIMITY
 * during active earpiece calls. Registers only during active earpiece call UI and releases
 * cleanly on speaker/Bluetooth switch, call end, or lifecycle pause to avoid battery drain.
 */
class CallProximityController(context: Context) : SensorEventListener {

  private val appContext = context.applicationContext
  private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  private val proximitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
  private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager

  private val proximityWakeLock: PowerManager.WakeLock? by lazy {
    runCatching {
      if (powerManager != null && powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
        @Suppress("DEPRECATION")
        powerManager.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "SonicAiDialer:Proximity")
      } else {
        null
      }
    }.getOrNull()
  }

  private val _isNear = MutableStateFlow(false)
  val isNear: StateFlow<Boolean> = _isNear.asStateFlow()

  private var isRegistered = false

  val isSensorAvailable: Boolean
    get() = proximitySensor != null

  val isProximityWakeLockSupported: Boolean
    get() = proximityWakeLock != null

  @SuppressLint("WakelockTimeout")
  fun updateState(
    hasActiveOrDialingCall: Boolean,
    isIncomingRingingOnly: Boolean,
    audioRoute: Int,
    isForegroundCallUi: Boolean
  ) {
    val shouldEnable = ProximityMath.shouldEnableProximityScreenOff(
      hasActiveOrDialingCall = hasActiveOrDialingCall,
      isIncomingRingingOnly = isIncomingRingingOnly,
      audioRoute = audioRoute,
      isForegroundCallUi = isForegroundCallUi
    )
    if (shouldEnable) {
      acquireAndListen()
    } else {
      release()
    }
  }

  @SuppressLint("WakelockTimeout")
  private fun acquireAndListen() {
    if (!isRegistered && proximitySensor != null) {
      runCatching {
        sensorManager?.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        isRegistered = true
      }
    }
    proximityWakeLock?.let { wl ->
      if (!wl.isHeld) {
        runCatching { wl.acquire() }
      }
    }
  }

  fun release() {
    if (isRegistered) {
      runCatching { sensorManager?.unregisterListener(this) }
      isRegistered = false
    }
    proximityWakeLock?.let { wl ->
      if (wl.isHeld) {
        runCatching {
          // RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY lets the screen turn back on smoothly when moved away
          wl.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        }.onFailure {
          runCatching { wl.release() }
        }
      }
    }
    _isNear.value = false
  }

  override fun onSensorChanged(event: SensorEvent) {
    if (event.sensor.type != Sensor.TYPE_PROXIMITY) return
    val dist = event.values.firstOrNull() ?: return
    val maxRange = event.sensor.maximumRange
    _isNear.value = ProximityMath.isNearDistance(dist, maxRange)
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
