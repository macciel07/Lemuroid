package com.swordfish.lemuroid.app.mobile.feature.library

import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private const val FULL_TILT = 3.2f
private const val SMOOTHING = 0.14f
private const val REST_DRIFT = 0.012f

/** How the phone is moving in the hand, from -1 to 1 per axis. The resting pose slowly becomes the center. */
@Composable
fun rememberDeviceTilt(): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context) {
        val lifecycle = context.findActivity()?.lifecycle
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

        @Suppress("DEPRECATION")
        val display = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay

        val listener =
            object : SensorEventListener {
                private var rest: Offset? = null

                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y) = event.values
                    val current =
                        when (display.rotation) {
                            Surface.ROTATION_90 -> Offset(-y, x)
                            Surface.ROTATION_180 -> Offset(-x, -y)
                            Surface.ROTATION_270 -> Offset(y, -x)
                            else -> Offset(x, y)
                        }
                    val center = rest ?: current
                    rest = center + (current - center) * REST_DRIFT
                    val moved = (current - center) / FULL_TILT
                    val target = Offset(moved.x.coerceIn(-1f, 1f), moved.y.coerceIn(-1f, 1f))
                    tilt.value += (target - tilt.value) * SMOOTHING
                }

                override fun onAccuracyChanged(
                    sensor: Sensor?,
                    accuracy: Int,
                ) = Unit
            }

        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME ->
                        sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let {
                            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
                        }
                    Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                    else -> Unit
                }
            }
        lifecycle?.addObserver(observer)

        onDispose {
            lifecycle?.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }
    return tilt
}

/** Grows every time the player comes back to this screen. */
@Composable
fun rememberResumeCount(): State<Int> {
    val context = LocalContext.current
    val count = remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val lifecycle = context.findActivity()?.lifecycle
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) count.intValue++
            }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    return count
}

private tailrec fun Context.findActivity(): ComponentActivity? =
    when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
