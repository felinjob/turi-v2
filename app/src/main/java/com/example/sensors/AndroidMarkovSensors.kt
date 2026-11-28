package com.example.sensors

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.ecs.SensoryRingBuffer
import com.example.ecs.TuriConstants
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * Real Android Markov Blanket Sensory Transducer (zero dangerous permissions required):
 * - Ambient Light (Sensor.TYPE_LIGHT) -> circadian melatonin modulation
 * - Accelerometer (Sensor.TYPE_ACCELEROMETER) at SENSOR_DELAY_NORMAL with f_c = 1.5 Hz High-Pass Filter;
 *   automatically suspended during Turi's sleep to save battery!
 * - Passive Music Detection via AudioManager.isMusicActive with strict hysteresis:
 *   12s continuous active -> musica_ativa ON; 8s continuous silence -> OFF (zero mic/notification permissions)
 * - ADPF Thermal Headroom polled strictly once every 10s on a single background thread (anti-NaN rule),
 *   falling back linearly to BatteryManager.EXTRA_TEMPERATURE (35°C -> 0.70 .. 43°C -> 1.00).
 * - Battery & Charging (ACTION_BATTERY_CHANGED / ACTION_BATTERY_LOW) -> thermal nest cue + critical flush.
 */
class AndroidMarkovSensors(
    context: Context,
    private val ringBuffer: SensoryRingBuffer,
    private val onBatteryLowFlush: () -> Unit
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    @Volatile
    var isListening: Boolean = false
        private set

    @Volatile
    private var organismSleeping: Boolean = false
    private var accelRegistered: Boolean = false

    val hasLightSensor: Boolean get() = lightSensor != null
    val hasAccelSensor: Boolean get() = accelSensor != null

    // High-pass filter (f_c = 1.5 Hz) state
    private val gravity = floatArrayOf(0f, 0f, 9.81f)
    private var lastAccelNs = 0L
    private var lastAccelEmitMs = 0L
    private var lastLightEmitMs = 0L

    // Latest battery temperature in tenths of a degree Celsius (e.g., 365 = 36.5°C)
    @Volatile
    private var latestBatteryTempTenthsC: Int = 310

    // Single background polling thread for Music hysteresis (1s) and ADPF Thermal Headroom (10s)
    private var pollThread: Thread? = null
    private var musicActiveAccumulatorSec = 0
    private var musicSilenceAccumulatorSec = 0
    private var musicReportedActive = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310)
                    latestBatteryTempTenthsC = tempTenths
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    val pct = if (level >= 0) (level * 100f / scale) else 80f
                    ringBuffer.enqueuePrimitive(
                        type = TuriConstants.EVENT_SENSOR_BATTERY,
                        a = pct,
                        b = if (charging) 1f else 0f
                    )
                }

                Intent.ACTION_BATTERY_LOW -> {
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
        updateAccelRegistration()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
        }
        appContext.registerReceiver(batteryReceiver, filter)

        pollThread = Thread(::backgroundPollLoop, "TuriAdpfAndMusicPoller").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        if (!isListening) return
        isListening = false
        pollThread?.interrupt()
        pollThread = null
        sensorManager?.unregisterListener(this)
        accelRegistered = false
        try {
            appContext.unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver already unregistered
        }
    }

    /**
     * Auto-suspends the accelerometer during Turi's sleep (Doc 4 Section 3B battery discipline).
     */
    fun setOrganismSleeping(sleeping: Boolean) {
        if (organismSleeping == sleeping) return
        organismSleeping = sleeping
        if (isListening) {
            updateAccelRegistration()
        }
    }

    private fun updateAccelRegistration() {
        val sensor = accelSensor ?: return
        if (!organismSleeping && !accelRegistered) {
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            accelRegistered = true
        } else if (organismSleeping && accelRegistered) {
            sensorManager?.unregisterListener(this, sensor)
            accelRegistered = false
        }
    }

    private fun backgroundPollLoop() {
        var secondsElapsed = 0
        // Poll thermal headroom immediately once, then strictly every 10s
        emitThermalHeadroomSample()

        while (isListening) {
            try {
                Thread.sleep(1000L)
            } catch (_: InterruptedException) {
                return
            }
            if (!isListening) return
            secondsElapsed++

            // 1. Passive Music Detection (12s ON / 8s OFF hysteresis)
            val playingNow = try {
                audioManager?.isMusicActive == true
            } catch (_: Throwable) {
                false
            }
            if (playingNow) {
                musicActiveAccumulatorSec++
                musicSilenceAccumulatorSec = 0
                if (!musicReportedActive && musicActiveAccumulatorSec >= 12) {
                    musicReportedActive = true
                    ringBuffer.enqueuePrimitive(TuriConstants.EVENT_SENSOR_MUSIC, a = 1f)
                }
            } else {
                musicSilenceAccumulatorSec++
                musicActiveAccumulatorSec = 0
                if (musicReportedActive && musicSilenceAccumulatorSec >= 8) {
                    musicReportedActive = false
                    ringBuffer.enqueuePrimitive(TuriConstants.EVENT_SENSOR_MUSIC, a = 0f)
                }
            }

            // 2. Single-thread ADPF Thermal Headroom every 10s (anti-NaN rule)
            if (secondsElapsed % 10 == 0) {
                emitThermalHeadroomSample()
            }
        }
    }

    private fun emitThermalHeadroomSample() {
        val headroom = readThermalHeadroomSafe()
        ringBuffer.enqueuePrimitive(TuriConstants.EVENT_SENSOR_THERMAL, a = headroom)
    }

    private fun readThermalHeadroomSafe(): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val raw = powerManager?.getThermalHeadroom(30) ?: Float.NaN
                if (!raw.isNaN() && !raw.isInfinite() && raw >= 0f) {
                    return raw.coerceIn(0f, 1.30f)
                }
            } catch (_: Throwable) {
                // Fall back to battery temperature
            }
        }
        // Doc 4 linear fallback: 35°C -> 0.70, 43°C -> 1.00
        val tempC = latestBatteryTempTenthsC / 10f
        val mapped = 0.70f + ((tempC - 35f) / 8f) * 0.30f
        return mapped.coerceIn(0.20f, 1.20f)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        val now = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_LIGHT -> {
                if (now - lastLightEmitMs > 400L) {
                    lastLightEmitMs = now
                    ringBuffer.enqueuePrimitive(TuriConstants.EVENT_SENSOR_LIGHT, a = event.values[0])
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                // Exact 1st-order High-Pass Filter with f_c = 1.5 Hz
                val dtSec = if (lastAccelNs > 0L) {
                    ((event.timestamp - lastAccelNs) / 1_000_000_000f).coerceIn(0.01f, 0.5f)
                } else {
                    0.20f
                }
                lastAccelNs = event.timestamp
                val rc = 1f / (2f * PI.toFloat() * 1.5f)
                val alpha = (rc / (rc + dtSec)).coerceIn(0.50f, 0.96f)

                gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]

                val lx = event.values[0] - gravity[0]
                val ly = event.values[1] - gravity[1]
                val lz = event.values[2] - gravity[2]
                val mag = sqrt(lx * lx + ly * ly + lz * lz)

                if (now - lastAccelEmitMs > 180L || mag > 7.5f) {
                    lastAccelEmitMs = now
                    ringBuffer.enqueuePrimitive(TuriConstants.EVENT_SENSOR_ACCEL, a = mag)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
