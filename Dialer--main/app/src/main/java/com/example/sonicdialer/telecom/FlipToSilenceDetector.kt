package com.example.sonicdialer.telecom

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs

class FlipToSilenceDetector(
  context: Context,
  private val onFlipFaceDown: () -> Unit
) : SensorEventListener {

  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  private var isListening = false
  private var sawNotFaceDown = false
  private var faceDownStartMs = 0L

  fun start() {
    if (isListening || accelerometer == null) return
    sawNotFaceDown = false
    faceDownStartMs = 0L
    isListening = sensorManager?.registerListener(
      this,
      accelerometer,
      SensorManager.SENSOR_DELAY_NORMAL
    ) ?: false
  }

  fun stop() {
    if (!isListening) return
    sensorManager?.unregisterListener(this)
    isListening = false
    sawNotFaceDown = false
    faceDownStartMs = 0L
  }

  override fun onSensorChanged(event: SensorEvent?) {
    val values = event?.values ?: return
    if (values.size < 3) return
    val x = values[0]
    val y = values[1]
    val z = values[2]

    // Require device to start non-face-down so a phone already resting face-down doesn't false-trigger
    if (z > -3.0f) {
      sawNotFaceDown = true
      faceDownStartMs = 0L
      return
    }

    if (sawNotFaceDown && z < -7.8f && abs(x) < 4.5f && abs(y) < 4.5f) {
      val now = System.currentTimeMillis()
      if (faceDownStartMs == 0L) {
        faceDownStartMs = now
      } else if (now - faceDownStartMs >= 260L) {
        stop()
        onFlipFaceDown()
      }
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
