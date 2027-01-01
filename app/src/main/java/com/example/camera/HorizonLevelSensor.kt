package com.example.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Observes device gravity/accelerometer to compute smooth horizon roll and pitch
 * angles remapped cleanly against DisplayManager rotation.
 */
class HorizonLevelSensor(private val context: Context) {

    fun observeLevel(): Flow<SensorLevelState> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            trySend(SensorLevelState())
            awaitClose { }
            return@callbackFlow
        }

        var smoothRoll = 0f
        var smoothPitch = 0f
        val alpha = 0.16f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rawZ = event.values[2]

                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val x: Float
                val y: Float
                when (rotation) {
                    Surface.ROTATION_90 -> {
                        x = -rawY
                        y = rawX
                    }
                    Surface.ROTATION_180 -> {
                        x = -rawX
                        y = -rawY
                    }
                    Surface.ROTATION_270 -> {
                        x = rawY
                        y = -rawX
                    }
                    else -> {
                        x = rawX
                        y = rawY
                    }
                }

                val xyNorm = sqrt(x * x + y * y)
                val rollDeg = Math.toDegrees(atan2(-x.toDouble(), y.toDouble())).toFloat()
                    .let { raw ->
                        when {
                            raw > 90f -> raw - 180f
                            raw < -90f -> raw + 180f
                            else -> raw
                        }
                    }
                val pitchDeg = Math.toDegrees(atan2(rawZ.toDouble(), xyNorm.toDouble())).toFloat()

                smoothRoll += alpha * (rollDeg - smoothRoll)
                smoothPitch += alpha * (pitchDeg - smoothPitch)

                val isLevel = abs(smoothRoll) <= 1.2f
                trySend(
                    SensorLevelState(
                        rollDegrees = smoothRoll,
                        pitchDegrees = smoothPitch,
                        isLevel = isLevel,
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
