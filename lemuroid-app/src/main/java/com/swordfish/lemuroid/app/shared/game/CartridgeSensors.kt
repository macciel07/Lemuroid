package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.swordfish.libretrodroid.session.LibretroDroidSession
import kotlinx.coroutines.delay

/**
 * Stands in for the sensors some cartridges carried: tilt (Yoshi Topsy-Turvy), rotation (WarioWare: Twisted!)
 * and sunlight (Boktai). Nothing is switched on until the running game actually reads one of them.
 */
class CartridgeSensors(
    private val activity: Activity,
) : SensorEventListener {
    private val sensorManager = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private var tiltX = 0f
    private var tiltY = 0f
    private var restSamples = 0
    private var restY = 0f

    /** Runs while the game is in front of the player and cleans up when cancelled. */
    suspend fun run() {
        var motionActive = false
        var lightActive = false
        try {
            while (true) {
                val used = LibretroDroidSession.usedSensors
                if (!motionActive && used and MOTION_MASK != 0) {
                    motionActive = true
                    listen(Sensor.TYPE_ACCELEROMETER)
                    listen(Sensor.TYPE_GYROSCOPE)
                    // Time to settle in a position; after that, turning the phone must not turn the screen.
                    delay(ORIENTATION_GRACE_MILLIS)
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
                }
                if (!lightActive && used and LIGHT_MASK != 0) {
                    lightActive = true
                    listen(Sensor.TYPE_LIGHT)
                }
                delay(POLL_MILLIS)
            }
        } finally {
            sensorManager.unregisterListener(this)
            if (motionActive) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    private fun listen(type: Int) {
        sensorManager.getDefaultSensor(type)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> onAcceleration(event.values[0], event.values[1])
            Sensor.TYPE_GYROSCOPE ->
                LibretroDroidSession.setSensorValue(LibretroDroidSession.SENSOR_GYROSCOPE_Z, event.values[2])
            Sensor.TYPE_LIGHT ->
                LibretroDroidSession.setSensorValue(
                    LibretroDroidSession.SENSOR_ILLUMINANCE,
                    event.values[0].coerceAtMost(MAX_LUX),
                )
        }
    }

    private fun onAcceleration(
        deviceX: Float,
        deviceY: Float,
    ) {
        val x: Float
        val y: Float
        @Suppress("DEPRECATION")
        when (activity.windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_90 -> {
                x = -deviceY
                y = deviceX
            }
            Surface.ROTATION_180 -> {
                x = -deviceX
                y = -deviceY
            }
            Surface.ROTATION_270 -> {
                x = deviceY
                y = -deviceX
            }
            else -> {
                x = deviceX
                y = deviceY
            }
        }

        // Nobody holds a phone flat: the angle at which the game starts counts as level.
        if (restSamples < REST_SAMPLES) {
            restSamples++
            restY += (y - restY) / restSamples
        }

        tiltX += (x - tiltX) * SMOOTHING
        tiltY += (y - restY - tiltY) * SMOOTHING
        LibretroDroidSession.setSensorValue(LibretroDroidSession.SENSOR_ACCELEROMETER_X, tiltX)
        LibretroDroidSession.setSensorValue(LibretroDroidSession.SENSOR_ACCELEROMETER_Y, tiltY)
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int,
    ) = Unit

    companion object {
        private const val POLL_MILLIS = 250L
        private const val ORIENTATION_GRACE_MILLIS = 1500L
        private const val REST_SAMPLES = 15
        private const val SMOOTHING = 0.45f

        // The core turns lux into one byte and wraps around above roughly 32000.
        private const val MAX_LUX = 30_000f

        private const val LIGHT_MASK = 1 shl LibretroDroidSession.SENSOR_ILLUMINANCE
        private const val MOTION_MASK =
            (1 shl LibretroDroidSession.SENSOR_ACCELEROMETER_X) or
                (1 shl LibretroDroidSession.SENSOR_ACCELEROMETER_Y) or
                (1 shl LibretroDroidSession.SENSOR_GYROSCOPE_Z)
    }
}
