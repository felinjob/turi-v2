package com.example.sensors

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import com.example.ecs.SensoryRingBuffer
import com.example.ecs.TuriConstants
import kotlin.math.sqrt

/**
 * Real Android Markov Blanket Sensory Transducer (zero dangerous permissions required).
 * Reads:
 * - Ambient Light (Sensor.TYPE_LIGHT) -> circadian modulation
 * - Accelerometer (Sensor.TYPE_ACCELEROMETER) with digital High-Pass Filter -> gentle motion vs violent shock
 * - Battery & Charging (ACTION_BATTERY_CHANGED / ACTION_BATTERY_LOW) -> thermal nest cue + critical flush trigger
 */
class AndroidMarkovSensors(
    context: Context,
    private val ringBuffer: SensoryRingBuffer,
    private val onBatteryLowFlush: () -> Unit
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    var isListening: Boolean = false
        private set

    val hasLightSensor: Boolean get() = lightSensor != null
    val hasAccelSensor: Boolean get() = accelSensor != null

    // High-pass filter state to strip gravity and isolate dynamic acceleration
    private val gravity = floatArrayOf(0f, 0f, 9.81f)
    private var lastAccelEmitMs = 0L
    private var lastLightEmitMs = 0L

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    val pct = if (level >= 0) (level * 100f / scale) else 80f
                    ringBuffer.enqueue(
                        type = TuriConstants.EVENT_SENSOR_BATTERY,
                        a = pct,
                        b = if (charging) 1f else 0f
                    )
                }

                Intent.ACTION_BATTERY_LOW -> {
                    // Destructive low-battery warning triggers immediate atomic Room flush
                    onBatteryLowFlush()
                }
            }
        }
    }

    fun start() {
        if (isListening) return
        isListening = true
        lightSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        accelSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
        }
        appContext.registerReceiver(batteryReceiver, filter)
    }

    fun stop() {
        if (!isListening) return
        isListening = false
        sensorManager?.unregisterListener(this)
        try {
            appContext.unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver already unregistered
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        val now = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_LIGHT -> {
                if (now - lastLightEmitMs > 400L) {
                    lastLightEmitMs = now
                    ringBuffer.enqueue(TuriConstants.EVENT_SENSOR_LIGHT, a = event.values[0])
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                // Low-pass isolates gravity; subtracting yields High-Pass dynamic motion
                val alpha = 0.82f
                gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]

                val lx = event.values[0] - gravity[0]
                val ly = event.values[1] - gravity[1]
                val lz = event.values[2] - gravity[2]
                val mag = sqrt(lx * lx + ly * ly + lz * lz)

                if (now - lastAccelEmitMs > 180L || mag > 8f) {
                    lastAccelEmitMs = now
                    ringBuffer.enqueue(TuriConstants.EVENT_SENSOR_ACCEL, a = mag)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
