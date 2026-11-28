package com.example.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.ecs.TuriConstants

/**
 * Surgical 5-Pattern Haptic Grammar Engine (Doc 2 & Doc 4):
 * 1. HAPTIC_PET_TICK      -> Low Tick cadence during smooth petting
 * 2. HAPTIC_COLLISION_THUD -> Thud at 0.5 / 0.7 / 1.0 intensity
 * 3. HAPTIC_VIGIL_BREATH  -> Gentle quiet vigil breath envelope
 * 4. HAPTIC_REUNION_WAKE  -> Slow Rise + Quick Fall wake-up reunion
 * 5. HAPTIC_BREAKER_DOUBLE -> Solemn double-pulse (~120ms gap) at 0.7 scale for theta_breaker
 * Gracefully degrades to VibrationEffect.createOneShot / createWaveform when primitives aren't supported.
 */
class HapticGrammarEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile
    var isEnabled: Boolean = true

    private var lastTriggerMs: Long = 0L

    fun play(code: Int, intensity: Float = 0.6f) {
        if (!isEnabled || code == TuriConstants.HAPTIC_NONE) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        val now = System.currentTimeMillis()
        val minCooldownMs = if (code == TuriConstants.HAPTIC_PET_TICK) 110L else 180L
        if (code != TuriConstants.HAPTIC_BREAKER_DOUBLE && now - lastTriggerMs < minCooldownMs) return
        lastTriggerMs = now

        val clampedScale = intensity.coerceIn(0.2f, 1.0f)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val composition = buildPrimitiveComposition(vib, code, clampedScale)
                if (composition != null) {
                    vib.vibrate(composition)
                    return
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(buildFallbackEffect(code, clampedScale))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(if (code == TuriConstants.HAPTIC_PET_TICK) 14L else 28L)
            }
        } catch (_: Throwable) {
            // Never crash on missing hardware haptic support
        }
    }

    private fun buildPrimitiveComposition(vib: Vibrator, code: Int, scale: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val comp = VibrationEffect.startComposition()
        return when (code) {
            TuriConstants.HAPTIC_PET_TICK -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                ) {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale * 0.75f).compose()
                } else if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.6f).compose()
                } else null
            }

            TuriConstants.HAPTIC_COLLISION_THUD -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
                ) {
                    val quantized = when {
                        scale >= 0.85f -> 1.0f
                        scale >= 0.60f -> 0.7f
                        else -> 0.5f
                    }
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, quantized).compose()
                } else null
            }

            TuriConstants.HAPTIC_VIGIL_BREATH -> {
                if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE)) {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.35f).compose()
                } else null
            }

            TuriConstants.HAPTIC_REUNION_WAKE -> {
                if (vib.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
                        VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
                    )
                ) {
                    comp
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.65f)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.55f, 45)
                        .compose()
                } else null
            }

            TuriConstants.HAPTIC_BREAKER_DOUBLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
                ) {
                    comp
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.7f)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.7f, 120)
                        .compose()
                } else null
            }

            else -> null
        }
    }

    private fun buildFallbackEffect(code: Int, scale: Float): VibrationEffect {
        val amp = (scale * 220f).toInt().coerceIn(30, 255)
        return when (code) {
            TuriConstants.HAPTIC_PET_TICK ->
                VibrationEffect.createOneShot(14L, (amp * 0.55f).toInt().coerceIn(25, 160))
            TuriConstants.HAPTIC_COLLISION_THUD ->
                VibrationEffect.createOneShot(26L, amp)
            TuriConstants.HAPTIC_VIGIL_BREATH ->
                VibrationEffect.createWaveform(longArrayOf(0L, 45L, 30L, 35L), intArrayOf(0, 48, 0, 32), -1)
            TuriConstants.HAPTIC_REUNION_WAKE ->
                VibrationEffect.createWaveform(longArrayOf(0L, 60L, 45L, 40L), intArrayOf(0, 95, 0, 145), -1)
            TuriConstants.HAPTIC_BREAKER_DOUBLE ->
                VibrationEffect.createWaveform(longArrayOf(0L, 45L, 120L, 45L), intArrayOf(0, 178, 0, 178), -1)
            else -> VibrationEffect.createOneShot(18L, 80)
        }
    }
}
