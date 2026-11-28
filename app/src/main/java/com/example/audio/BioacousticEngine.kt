package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.ecs.TuriConstants
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin Bioacoustic DSP Engine (Doc 2 & Doc 4):
 * - 44.1 kHz, 256-sample blocks (~5.8 ms), single dedicated audio thread.
 * - Completely suspends (Object.wait) when silent -> 0% CPU overhead at rest!
 * - 3-formant biquad source-filter vocal synthesizer scaling with lifecycle stage (VTL)
 *   plus cortisol jitter/shimmer roughness.
 * - 4-mode damped sinusoidal modal foley bank for playground interactions.
 */
class BioacousticEngine {

    private companion object {
        const val SAMPLE_RATE = 44100
        const val BLOCK_SIZE = 256
    }

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    private var isRunning: Boolean = false

    private val lock = Object()
    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    // Pending one-shot trigger (lock-guarded, zero allocation)
    private var pendingCode: Int = TuriConstants.AUDIO_NONE
    private var pendingParamA: Float = 0.5f
    private var pendingParamB: Float = 0.5f
    private var pendingStage: Int = TuriConstants.STAGE_NEONATE
    private var pendingCortisol: Float = 0.15f
    private var hasPending: Boolean = false

    // Active synthesis state (pre-allocated)
    private val pcmBlock = ShortArray(BLOCK_SIZE)
    private val mixBlock = FloatArray(BLOCK_SIZE)

    // 4-mode modal resonator state
    private val modeFreq = FloatArray(4)
    private val modeAmp = FloatArray(4)
    private val modeDecay = FloatArray(4)
    private val modePhase = FloatArray(4)
    private var modalActiveSamples = 0

    // 3-formant vocal biquad state
    private val fZ1 = FloatArray(3)
    private val fZ2 = FloatArray(3)
    private val fB0 = FloatArray(3)
    private val fA1 = FloatArray(3)
    private val fA2 = FloatArray(3)
    private var vocalSamplesRemaining = 0
    private var vocalTotalSamples = 1
    private var vocalPhase = 0f
    private var vocalBasePitch = 280f
    private var vocalPitchSlide = 0f
    private var vocalJitter = 0f
    private var noiseSeed = 1234567

    fun start() {
        if (isRunning) return
        isRunning = true
        workerThread = Thread(::audioLoop, "TuriBioacousticDSP").apply {
            priority = Thread.MAX_PRIORITY - 1
            isDaemon = true
            start()
        }
    }

    fun trigger(
        code: Int,
        paramA: Float,
        paramB: Float,
        lifecycleStage: Int,
        cortisol: Float
    ) {
        if (isMuted || !isRunning || code == TuriConstants.AUDIO_NONE) return
        synchronized(lock) {
            pendingCode = code
            pendingParamA = paramA
            pendingParamB = paramB
            pendingStage = lifecycleStage
            pendingCortisol = cortisol
            hasPending = true
            lock.notify()
        }
    }

    fun stopAndRelease() {
        isRunning = false
        synchronized(lock) {
            lock.notifyAll()
        }
        workerThread = null
        releaseTrack()
    }

    private fun ensureAudioTrack(): AudioTrack? {
        audioTrack?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(BLOCK_SIZE * 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            audioTrack = track
            track
        } catch (_: Throwable) {
            null
        }
    }

    private fun releaseTrack() {
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {
            // Safe cleanup
        }
        audioTrack = null
    }

    private fun audioLoop() {
        while (isRunning) {
            var localCode = TuriConstants.AUDIO_NONE
            var localA = 0.5f
            var localB = 0.5f
            var localStage = TuriConstants.STAGE_NEONATE
            var localCort = 0.15f

            synchronized(lock) {
                while (isRunning && !hasPending && vocalSamplesRemaining <= 0 && modalActiveSamples <= 0) {
                    // Completely suspend thread and pause AudioTrack when silent
                    try {
                        audioTrack?.pause()
                    } catch (_: Throwable) {
                    }
                    try {
                        lock.wait()
                    } catch (_: InterruptedException) {
                        return
                    }
                }
                if (!isRunning) return
                if (hasPending) {
                    localCode = pendingCode
                    localA = pendingParamA
                    localB = pendingParamB
                    localStage = pendingStage
                    localCort = pendingCortisol
                    hasPending = false
                }
            }

            if (isMuted) {
                vocalSamplesRemaining = 0
                modalActiveSamples = 0
                continue
            }

            if (localCode != TuriConstants.AUDIO_NONE) {
                configureSound(localCode, localA, localB, localStage, localCort)
            }

            val track = ensureAudioTrack() ?: continue
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                try {
                    track.play()
                } catch (_: Throwable) {
                    continue
                }
            }

            // Synthesize one 256-sample block with zero heap allocation
            synthesizeBlock()
            try {
                track.write(pcmBlock, 0, BLOCK_SIZE)
            } catch (_: Throwable) {
                vocalSamplesRemaining = 0
                modalActiveSamples = 0
            }
        }
    }

    private fun configureSound(
        code: Int,
        paramA: Float,
        paramB: Float,
        stage: Int,
        cortisol: Float
    ) {
        when (code) {
            TuriConstants.AUDIO_VOCAL_BABBLE -> {
                // VTL (Vocal Tract Length) scales down pitch & formant frequencies from Neonate -> Adult
                val vtlScale = when (stage) {
                    TuriConstants.STAGE_NEONATE -> 1.28f
                    TuriConstants.STAGE_JUVENILE -> 1.08f
                    TuriConstants.STAGE_ADULT -> 0.92f
                    else -> 0.84f
                }
                vocalBasePitch = (240f + paramB * 95f) * vtlScale
                vocalPitchSlide = if (paramA > 0.45f) 65f else -35f
                vocalJitter = (cortisol * 0.08f).coerceIn(0f, 0.12f)
                vocalTotalSamples = (SAMPLE_RATE * 0.17f).toInt()
                vocalSamplesRemaining = vocalTotalSamples

                // Configure 3 biological formants (F1, F2, F3)
                configureBandpass(0, (540f + paramB * 180f) * vtlScale, 75f)
                configureBandpass(1, (1480f + paramA * 420f) * vtlScale, 120f)
                configureBandpass(2, 2650f * vtlScale, 180f)
            }

            TuriConstants.AUDIO_BELL_CHIME -> {
                val gain = (0.28f + paramA * 0.25f).coerceIn(0.2f, 0.55f)
                setModal(0, 528f, gain * 0.55f, 3.2f)
                setModal(1, 1056f, gain * 0.30f, 4.8f)
                setModal(2, 1587f, gain * 0.16f, 6.5f)
                setModal(3, 2376f, gain * 0.08f, 9.0f)
                modalActiveSamples = (SAMPLE_RATE * 0.55f).toInt()
            }

            TuriConstants.AUDIO_BALL_THUD -> {
                val gain = (0.25f + paramA * 0.20f).coerceIn(0.18f, 0.48f)
                setModal(0, 142f, gain * 0.65f, 18f)
                setModal(1, 286f, gain * 0.30f, 24f)
                setModal(2, 460f, gain * 0.12f, 35f)
                setModal(3, 720f, gain * 0.05f, 48f)
                modalActiveSamples = (SAMPLE_RATE * 0.14f).toInt()
            }

            TuriConstants.AUDIO_LEVER_CLICK -> {
                setModal(0, 310f, 0.35f, 28f)
                setModal(1, 890f, 0.25f, 42f)
                setModal(2, 1740f, 0.18f, 65f)
                setModal(3, 2900f, 0.10f, 80f)
                modalActiveSamples = (SAMPLE_RATE * 0.09f).toInt()
            }

            TuriConstants.AUDIO_PELLET_DROP -> {
                setModal(0, 420f + paramA * 120f, 0.26f, 15f)
                setModal(1, 840f + paramA * 180f, 0.18f, 22f)
                setModal(2, 1280f, 0.08f, 30f)
                setModal(3, 1900f, 0.04f, 42f)
                modalActiveSamples = (SAMPLE_RATE * 0.14f).toInt()
            }

            TuriConstants.AUDIO_BREAKER_SIGH -> {
                setModal(0, 118f, 0.38f, 3.8f)
                setModal(1, 177f, 0.24f, 4.6f)
                setModal(2, 265f, 0.14f, 6.2f)
                setModal(3, 390f, 0.07f, 8.0f)
                modalActiveSamples = (SAMPLE_RATE * 0.42f).toInt()
            }
        }
    }

    private fun setModal(idx: Int, freqHz: Float, amp: Float, decayRate: Float) {
        modeFreq[idx] = freqHz
        modeAmp[idx] = amp
        modeDecay[idx] = exp(-decayRate / SAMPLE_RATE.toFloat())
        modePhase[idx] = 0f
    }

    private fun configureBandpass(idx: Int, freqHz: Float, bandwidthHz: Float) {
        val omega = (2.0 * PI * freqHz / SAMPLE_RATE).toFloat()
        val r = exp((-PI * bandwidthHz / SAMPLE_RATE)).toFloat()
        fB0[idx] = (1f - r) * sqrt(1f - 2f * r * cos(2f * omega) + r * r)
        fA1[idx] = -2f * r * cos(omega)
        fA2[idx] = r * r
        fZ1[idx] = 0f
        fZ2[idx] = 0f
    }

    private fun synthesizeBlock() {
        val twoPiOverSr = (2.0 * PI / SAMPLE_RATE).toFloat()
        for (i in 0 until BLOCK_SIZE) {
            var sample = 0f

            // 1. Source-Filter 3-Formant Vocal Synthesizer
            if (vocalSamplesRemaining > 0) {
                val progress = 1f - (vocalSamplesRemaining.toFloat() / vocalTotalSamples.toFloat())
                val env = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
                val jitterNoise = nextWhiteNoise() * vocalJitter
                val pitch = (vocalBasePitch + vocalPitchSlide * progress) * (1f + jitterNoise)
                vocalPhase += pitch * twoPiOverSr
                if (vocalPhase > 2f * PI.toFloat()) vocalPhase -= 2f * PI.toFloat()

                // Soft glottal pulse + slight breath aspiration
                val glottal = sin(vocalPhase) * 0.72f + sin(vocalPhase * 2f) * 0.22f + nextWhiteNoise() * 0.05f
                var vocalOut = 0f
                for (f in 0 until 3) {
                    val y = fB0[f] * glottal - fA1[f] * fZ1[f] - fA2[f] * fZ2[f]
                    fZ2[f] = fZ1[f]
                    fZ1[f] = y
                    vocalOut += y * (if (f == 0) 0.55f else if (f == 1) 0.32f else 0.16f)
                }
                sample += vocalOut * env * 0.34f
                vocalSamplesRemaining--
            }

            // 2. 4-Mode Damped Sinusoidal Modal Foley
            if (modalActiveSamples > 0) {
                var modalOut = 0f
                for (m in 0 until 4) {
                    modePhase[m] += modeFreq[m] * twoPiOverSr
                    modalOut += sin(modePhase[m]) * modeAmp[m]
                    modeAmp[m] *= modeDecay[m]
                }
                sample += modalOut * 0.45f
                modalActiveSamples--
            }

            mixBlock[i] = sample.coerceIn(-0.95f, 0.95f)
            pcmBlock[i] = (mixBlock[i] * 32760f).toInt().toShort()
        }
    }

    private fun nextWhiteNoise(): Float {
        noiseSeed = noiseSeed * 1664525 + 1013904223
        return ((noiseSeed shr 16) and 0x7FFF) / 16384f - 1f
    }
}
