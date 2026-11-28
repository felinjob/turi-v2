package com.example.ecs

import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Pre-allocated Structure-of-Arrays (SoA) memory bank for Turi's entire lifetime.
 * Allocated ONCE by SistemaEmbriologico at hatching; mutated strictly in-place at 15 Hz / 3 Hz.
 * Zero heap allocation inside the simulation tick or RenderFrame publish!
 */
class TuriWorldSoA {
    // 1. Identity, Lineage & Time (with Anti-Tampering Clock Guard)
    var genomeId: String = "TURI-0000"
    var lineageId: Long = 1L
    var lineageGeneration: Int = 1
    var hatchedAtEpochMs: Long = 0L
    var lastTickEpochMs: Long = 0L
    var lastElapsedRealtimeMs: Long = 0L
    var tamperDetectedCount: Int = 0
    var lastTamperEpochMs: Long = 0L
    var totalTicks: Long = 0L
    var totalAgeMinutes: Double = 0.0
    var sleepCyclesCompleted: Int = 0
    var lifecycleStage: Int = TuriConstants.STAGE_NEONATE
    var circadianPhase: Float = 0.35f // [0..1] cycle across 24h
    var iecAlertLevel: Int = TuriConstants.IEC_NOMINAL

    // Finite biological lifespan & structural integrity (Doc 4 Section 3A)
    var lifespanDaysTarget: Float = 112f // immutable 90..140d genome horizon
    var structuralIntegrity: Float = 1.0f // [0..1]; <= 0 -> STAGE_MEMORIAL
    var lowAtpDurationSec: Float = 0f     // starvation counter (>300s erodes integrity)

    // 2. Digital Genome (4 Chromosomal Domains - Immutable after hatching)
    var alphaConsol: Float = 0.018f      // STW -> LTW consolidation rate
    var lambdaChem: Float = 0.65f        // Neuroemitter receptor sensitivity
    var betaCuriosity: Float = 0.54f     // Epistemic vs Pragmatic Active Inference weight [0.25..0.75]
    var thetaBreaker: Float = 0.86f      // Synaptic hardware fuse threshold [0.82..0.94]

    // Homeostatic Ideal Setpoints H* (ATP, Glucose, Warmth, Cortisol, Oxytocin)
    val setpointsHStar = floatArrayOf(0.76f, 0.55f, 0.55f, 0.12f, 0.68f)
    val receptorWeightsW = floatArrayOf(1.45f, 0.85f, 0.70f, 1.35f, 1.15f)

    // 19 Primitive Instincts: base innate weights + permanent irreversible scar offsets
    val instinctWeights = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctScarShifts = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctLastFired = FloatArray(TuriConstants.INSTINCT_COUNT)

    // 3. Biochemistry & Homeostasis
    var atp: Float = 0.78f
    var glucose: Float = 0.60f
    var pelletGlucosePending: Float = 0f
    var pelletDigestionRemainingSec: Float = 0f
    var cortisol: Float = 0.14f
    var adrenaline: Float = 0.10f
    var oxytocin: Float = 0.52f
    var dopamineTonic: Float = 0.45f
    var melatonin: Float = 0.12f
    var loneliness: Float = 0.18f
    var pain: Float = 0.04f
    var warmth: Float = 0.55f

    var driveDiscomfortD: Float = 0.15f
    var prevDriveDiscomfortD: Float = 0.15f
    var homeostaticReward: Float = 0f
    var socialReward: Float = 0f
    var overfeedDiscomfort: Float = 0f

    // Sleep, Thermal Estivation & Catatonia (Hardware Synaptic Fuse)
    var isSleeping: Boolean = false
    var sleepDepth: Float = 0f
    var isEstivating: Boolean = false
    var isCatatonic: Boolean = false
    var highCortisolContinuousSec: Float = 0f // triggers breaker at >= 15s continuous
    var catatoniaCalmRecoverySec: Float = 0f  // requires 900s (15 min) calm + glucose>0.45 + cortisol<0.40
    var scarCount: Int = 0
    var scarMask: Int = 0
    var breakerTriggerCount: Int = 0

    // Personal Rolling Baseline Buffers (64 samples per 5 biomarkers -> p25, p50, p75)
    val baselineSampleRing = FloatArray(TuriConstants.BASELINE_BIOMARKER_COUNT * 64)
    val baselineSortScratch = FloatArray(64)
    var baselineSampleCursor: Int = 0
    var baselineSampleCount: Int = 0
    var baselineSampleAccumulatorSec: Float = 0f
    val baselineP25 = floatArrayOf(0.55f, 0.08f, 0.42f, 0.01f, 0.10f)
    val baselineP50 = floatArrayOf(0.72f, 0.16f, 0.56f, 0.08f, 0.22f)
    val baselineP75 = floatArrayOf(0.84f, 0.28f, 0.70f, 0.18f, 0.38f)

    // Quantized Chronicle Threshold Cooldowns (prevent spamming ChronicleEventBuffer)
    var chronAtpCooldownSec: Float = 0f
    var chronCortisolCooldownSec: Float = 0f
    var chronLpCooldownSec: Float = 0f
    var chronMusicCooldownSec: Float = 0f
    var chronThermalCooldownSec: Float = 0f
    var chronOverfeedCooldownSec: Float = 0f
    var chronLeverCooldownSec: Float = 0f
    var chronBellCooldownSec: Float = 0f

    // 4. Drive Lobe (16 neurons, 13 mapped to physical/emotional drives)
    val driveNeurons = FloatArray(TuriConstants.DRIVE_NEURON_COUNT)

    // 5. Biomimetic 10-Lobe Brain (~900 neurons) & Dual-Weight Synapses (SoA)
    val lobeOffsets = IntArray(TuriConstants.LOBE_COUNT)
    val neuronActivations = FloatArray(TuriConstants.NEURON_COUNT)
    val neuronThresholds = FloatArray(TuriConstants.NEURON_COUNT)
    val neuronLeakage = FloatArray(TuriConstants.NEURON_COUNT)
    val lobeMeanActivity = FloatArray(TuriConstants.LOBE_COUNT)

    // Contiguous Dual-Weight Synaptic Tracts (STW, LTW, Eligibility Traces)
    val synapsePre = IntArray(TuriConstants.SYNAPSE_COUNT)
    val synapsePost = IntArray(TuriConstants.SYNAPSE_COUNT)
    val synapsePreLobe = IntArray(TuriConstants.SYNAPSE_COUNT)
    val synapsePostLobe = IntArray(TuriConstants.SYNAPSE_COUNT)
    val stwWeights = FloatArray(TuriConstants.SYNAPSE_COUNT)
    val ltwWeights = FloatArray(TuriConstants.SYNAPSE_COUNT)
    val eligibilityTraces = FloatArray(TuriConstants.SYNAPSE_COUNT)

    // Aggregated 10x10 Lobe-to-Lobe Connectome Matrices (zero-alloc scratch for Top 25 salient tracts)
    val lobeTractStw = FloatArray(TuriConstants.LOBE_COUNT * TuriConstants.LOBE_COUNT)
    val lobeTractLtw = FloatArray(TuriConstants.LOBE_COUNT * TuriConstants.LOBE_COUNT)
    val lobeTractCounts = IntArray(TuriConstants.LOBE_COUNT * TuriConstants.LOBE_COUNT)
    val topTractPreLobe = IntArray(TuriConstants.TOP_CONNECTOME_TRACTS)
    val topTractPostLobe = IntArray(TuriConstants.TOP_CONNECTOME_TRACTS)
    val topTractStw = FloatArray(TuriConstants.TOP_CONNECTOME_TRACTS)
    val topTractLtw = FloatArray(TuriConstants.TOP_CONNECTOME_TRACTS)

    // 6. Active Inference G(pi) & Oudeyer Learning Progress LP(t) (30s rolling window @ 3Hz = 90 samples)
    val policyExpectedFreeEnergy = FloatArray(TuriConstants.POLICY_COUNT)
    val policyPragmaticCost = FloatArray(TuriConstants.POLICY_COUNT)
    val policyEpistemicValue = FloatArray(TuriConstants.POLICY_COUNT)
    val policyPredictionErrors = FloatArray(TuriConstants.POLICY_COUNT)
    val errorHistoryWindow = FloatArray(90) // 45 prior (15s) vs 45 recent (15s) = 30s window
    var errorWindowCursor: Int = 0
    var currentPredictionError: Float = 0.28f
    var learningProgressLP: Float = 0.06f
    var activePolicy: Int = TuriConstants.POLICY_PLAY_BALL
    var attentionTargetEntity: Int = TuriConstants.ENTITY_BALL

    // Compact Tufte Sparkline Ring Buffers (32 samples)
    val lpSparkline = FloatArray(TuriConstants.SPARKLINE_SAMPLES)
    val pragmaticSparkline = FloatArray(TuriConstants.SPARKLINE_SAMPLES)
    var sparklineCursor: Int = 0
    var sparklineTimerSec: Float = 0f

    // 7. 2D Physics Playground SoA (Normalized world space [0f..1f] x [0f..1f])
    val entityActive = BooleanArray(TuriConstants.MAX_ENTITIES)
    val entityAffordance = IntArray(TuriConstants.MAX_ENTITIES)
    val posX = FloatArray(TuriConstants.MAX_ENTITIES)
    val posY = FloatArray(TuriConstants.MAX_ENTITIES)
    val prevPosX = FloatArray(TuriConstants.MAX_ENTITIES)
    val prevPosY = FloatArray(TuriConstants.MAX_ENTITIES)
    val velX = FloatArray(TuriConstants.MAX_ENTITIES)
    val velY = FloatArray(TuriConstants.MAX_ENTITIES)
    val radius = FloatArray(TuriConstants.MAX_ENTITIES)
    val mass = FloatArray(TuriConstants.MAX_ENTITIES)
    val entityEnergy = FloatArray(TuriConstants.MAX_ENTITIES)
    val entityPulse = FloatArray(TuriConstants.MAX_ENTITIES)
    var surfaceFriction: Float = TuriConstants.FRICTION_MOSS
    var isIceSurface: Boolean = false
    var leverState: Float = 0f
    var lightBeamActive: Boolean = false
    var lightBeamTimerSec: Float = 0f
    var lightBeamX: Float = 0.62f
    var lightBeamY: Float = 0.48f
    var bellResonance: Float = 0f
    var pendulumAngle: Float = 0f
    var pendulumAngVel: Float = 0f
    var microSeasonPhase: Int = TuriConstants.SEASON_CALM
    var microSeasonTimerSec: Float = 0f

    // 8. Procedural Morphology & Kinematics (2-Block Core + 6-Segment Spine + 4 Filaments + 6-Layer Eyes + Turing Grid)
    var headX: Float = 0.50f
    var headY: Float = 0.50f
    var headAngle: Float = 0f
    var torsoX: Float = 0.50f
    var torsoY: Float = 0.56f
    val spineX = FloatArray(TuriConstants.SPINE_SEGMENTS) { 0.50f }
    val spineY = FloatArray(TuriConstants.SPINE_SEGMENTS) { 0.56f + it * 0.025f }
    // 4 Sensory Filaments (2nd-order dynamics position + velocity)
    val filamentTipsX = FloatArray(TuriConstants.FILAMENT_COUNT) { 0.50f }
    val filamentTipsY = FloatArray(TuriConstants.FILAMENT_COUNT) { 0.50f }
    val filamentVelX = FloatArray(TuriConstants.FILAMENT_COUNT)
    val filamentVelY = FloatArray(TuriConstants.FILAMENT_COUNT)
    // 6-layer eye & puppetry micro-timing state
    var pupilDilation: Float = 0.45f
    var eyelidOpenness: Float = 1.0f
    var blinkTimerSec: Float = 3.2f
    var blinkActiveSec: Float = 0f
    var gazeTargetX: Float = 0.72f
    var gazeTargetY: Float = 0.44f
    var breathPhase: Float = 0f
    var headMicroTilt: Float = 0f
    var puppetryPauseSec: Float = 0f
    // Gray-Scott Reaction-Diffusion 8x8 dorsal skin grid (stepped ONLY during sleep consolidation!)
    var turingSeed: Long = 1337L
    val turingU = FloatArray(TuriConstants.TURING_GRID_SIZE) { 1f }
    val turingV = FloatArray(TuriConstants.TURING_GRID_SIZE) { 0f }
    val turingScratchU = FloatArray(TuriConstants.TURING_GRID_SIZE)
    val turingScratchV = FloatArray(TuriConstants.TURING_GRID_SIZE)

    // 9. Markov Blanket Android Sensors, ADPF Thermal Headroom & Shared Attention
    var ambientLux: Float = 180f
    var accelHighPassMagnitude: Float = 0f
    var batteryPercent: Float = 82f
    var isCharging: Boolean = false
    var musicActive: Boolean = false
    var musicSessionSec: Float = 0f
    var thermalHeadroom: Float = 0.35f
    var targetFps: Int = 60
    var targetSimHz: Int = 15
    var presenceMode: Int = TuriConstants.PRESENCE_NONE
    var sustainedPresenceSec: Float = 0f
    var spotlightIntensity: Float = 0.16f
    var touchWarmthRipple: Float = 0f
    var touchRippleX: Float = 0.5f
    var touchRippleY: Float = 0.5f

    // 10. Pre-Verbal Vocalization & Organic Auditory Traces (Strings stay off the RenderFrame!)
    var babbleCategory: Int = TuriConstants.BABBLE_CAT_CALM
    var babbleVariant: Int = 0
    var babbleTimerSec: Float = 0f
    var lastAuditoryCue: String = ""
    var auditoryCueResonance: Float = 0f
    val learnedCueWords = Array(8) { "" }
    val learnedCueLtwStrength = FloatArray(8)
    val learnedCueAffordance = IntArray(8)
    @Volatile
    var lexicalVersion: Int = 0

    // 11. One-shot primitive Bioacoustic & Haptic triggers (polled lock-free by engines)
    var audioEventSeq: Int = 0
    var audioEventCode: Int = TuriConstants.AUDIO_NONE
    var audioEventParamA: Float = 0f
    var audioEventParamB: Float = 0f
    var hapticEventSeq: Int = 0
    var hapticEventCode: Int = TuriConstants.HAPTIC_NONE
    var hapticEventIntensity: Float = 0f

    // 12. Strict Zero-Allocation Double Buffer swapped via AtomicReference (Doc 4 Section 2A)
    private val renderBuffers = Array(2) { RenderFrame() }
    private var backBufferIndex: Int = 1
    private val publishedFrameRef = AtomicReference(renderBuffers[0])

    fun emitAudioTrigger(code: Int, paramA: Float = 0.5f, paramB: Float = 0.5f) {
        audioEventCode = code
        audioEventParamA = paramA
        audioEventParamB = paramB
        audioEventSeq++
    }

    fun emitHapticTrigger(code: Int, intensity: Float = 0.6f) {
        hapticEventCode = code
        hapticEventIntensity = intensity
        hapticEventSeq++
    }

    fun publishRenderSnapshot() {
        val dst = renderBuffers[backBufferIndex]
        dst.tick = totalTicks
        dst.ageMinutes = totalAgeMinutes
        dst.lifecycleStage = lifecycleStage
        dst.circadianPhase = circadianPhase
        dst.iecAlertLevel = iecAlertLevel
        dst.structuralIntegrity = structuralIntegrity
        dst.atp = atp
        dst.glucose = glucose
        dst.cortisol = cortisol
        dst.adrenaline = adrenaline
        dst.oxytocin = oxytocin
        dst.dopamineTonic = dopamineTonic
        dst.melatonin = melatonin
        dst.loneliness = loneliness
        dst.pain = pain
        dst.warmth = warmth
        dst.driveDiscomfortD = driveDiscomfortD
        dst.homeostaticReward = homeostaticReward
        dst.socialReward = socialReward
        dst.overfeedDiscomfort = overfeedDiscomfort
        dst.learningProgressLP = learningProgressLP
        dst.currentPredictionError = currentPredictionError
        dst.isSleeping = isSleeping
        dst.sleepDepth = sleepDepth
        dst.isEstivating = isEstivating
        dst.isCatatonic = isCatatonic
        dst.catatoniaCalmRecoverySec = catatoniaCalmRecoverySec
        dst.scarCount = scarCount
        dst.scarMask = scarMask
        dst.activePolicy = activePolicy
        dst.attentionTargetEntity = attentionTargetEntity
        dst.isIceSurface = isIceSurface
        dst.leverState = leverState
        dst.lightBeamActive = lightBeamActive
        dst.lightBeamX = lightBeamX
        dst.lightBeamY = lightBeamY
        dst.bellResonance = bellResonance
        dst.pendulumAngle = pendulumAngle
        dst.microSeasonPhase = microSeasonPhase
        dst.ambientLux = ambientLux
        dst.accelHighPassMagnitude = accelHighPassMagnitude
        dst.batteryPercent = batteryPercent
        dst.isCharging = isCharging
        dst.musicActive = musicActive
        dst.musicSessionSec = musicSessionSec
        dst.thermalHeadroom = thermalHeadroom
        dst.targetFps = targetFps
        dst.targetSimHz = targetSimHz
        dst.presenceMode = presenceMode
        dst.sustainedPresenceSec = sustainedPresenceSec
        dst.spotlightIntensity = spotlightIntensity
        dst.touchWarmthRipple = touchWarmthRipple
        dst.touchRippleX = touchRippleX
        dst.touchRippleY = touchRippleY
        dst.babbleCategory = babbleCategory
        dst.babbleVariant = babbleVariant
        dst.babbleTimerSec = babbleTimerSec
        dst.auditoryCueResonance = auditoryCueResonance
        dst.sleepCyclesCompleted = sleepCyclesCompleted
        dst.isColdStartCalibration = totalAgeMinutes < (7.0 * 1440.0)
        dst.thetaBreaker = thetaBreaker
        dst.turingSeed = turingSeed
        dst.tamperDetectedCount = tamperDetectedCount

        // Morphology & Kinematics
        dst.headX = headX
        dst.headY = headY
        dst.headAngle = headAngle
        dst.torsoX = torsoX
        dst.torsoY = torsoY
        dst.pupilDilation = pupilDilation
        dst.eyelidOpenness = eyelidOpenness
        dst.gazeTargetX = gazeTargetX
        dst.gazeTargetY = gazeTargetY
        dst.breathPhase = breathPhase
        dst.headMicroTilt = headMicroTilt
        System.arraycopy(spineX, 0, dst.spineX, 0, TuriConstants.SPINE_SEGMENTS)
        System.arraycopy(spineY, 0, dst.spineY, 0, TuriConstants.SPINE_SEGMENTS)
        System.arraycopy(filamentTipsX, 0, dst.filamentTipsX, 0, TuriConstants.FILAMENT_COUNT)
        System.arraycopy(filamentTipsY, 0, dst.filamentTipsY, 0, TuriConstants.FILAMENT_COUNT)
        System.arraycopy(turingV, 0, dst.turingPatternGrid, 0, TuriConstants.TURING_GRID_SIZE)

        // Playground entities (zero allocation copy)
        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            dst.entityActive[i] = entityActive[i]
            dst.entityAffordance[i] = entityAffordance[i]
            dst.posX[i] = posX[i]
            dst.posY[i] = posY[i]
            dst.prevPosX[i] = prevPosX[i]
            dst.prevPosY[i] = prevPosY[i]
            dst.velX[i] = velX[i]
            dst.velY[i] = velY[i]
            dst.radius[i] = radius[i]
            dst.entityPulse[i] = entityPulse[i]
        }

        // Neural, Connectome, Sparkline & Baseline primitives
        System.arraycopy(driveNeurons, 0, dst.driveNeurons, 0, TuriConstants.DRIVE_NEURON_COUNT)
        System.arraycopy(lobeMeanActivity, 0, dst.lobeMeanActivity, 0, TuriConstants.LOBE_COUNT)
        System.arraycopy(policyExpectedFreeEnergy, 0, dst.policyExpectedFreeEnergy, 0, TuriConstants.POLICY_COUNT)
        System.arraycopy(policyPragmaticCost, 0, dst.policyPragmaticCost, 0, TuriConstants.POLICY_COUNT)
        System.arraycopy(policyEpistemicValue, 0, dst.policyEpistemicValue, 0, TuriConstants.POLICY_COUNT)
        System.arraycopy(instinctWeights, 0, dst.instinctWeights, 0, TuriConstants.INSTINCT_COUNT)
        System.arraycopy(instinctScarShifts, 0, dst.instinctScarShifts, 0, TuriConstants.INSTINCT_COUNT)
        System.arraycopy(instinctLastFired, 0, dst.instinctLastFired, 0, TuriConstants.INSTINCT_COUNT)
        System.arraycopy(topTractPreLobe, 0, dst.topTractPreLobe, 0, TuriConstants.TOP_CONNECTOME_TRACTS)
        System.arraycopy(topTractPostLobe, 0, dst.topTractPostLobe, 0, TuriConstants.TOP_CONNECTOME_TRACTS)
        System.arraycopy(topTractStw, 0, dst.topTractStw, 0, TuriConstants.TOP_CONNECTOME_TRACTS)
        System.arraycopy(topTractLtw, 0, dst.topTractLtw, 0, TuriConstants.TOP_CONNECTOME_TRACTS)
        System.arraycopy(lpSparkline, 0, dst.lpSparkline, 0, TuriConstants.SPARKLINE_SAMPLES)
        System.arraycopy(pragmaticSparkline, 0, dst.pragmaticSparkline, 0, TuriConstants.SPARKLINE_SAMPLES)
        dst.sparklineCursor = sparklineCursor
        System.arraycopy(baselineP25, 0, dst.baselineP25, 0, TuriConstants.BASELINE_BIOMARKER_COUNT)
        System.arraycopy(baselineP50, 0, dst.baselineP50, 0, TuriConstants.BASELINE_BIOMARKER_COUNT)
        System.arraycopy(baselineP75, 0, dst.baselineP75, 0, TuriConstants.BASELINE_BIOMARKER_COUNT)
        System.arraycopy(setpointsHStar, 0, dst.setpointsHStar, 0, 5)

        // Audio / Haptic trigger snapshots
        dst.audioEventSeq = audioEventSeq
        dst.audioEventCode = audioEventCode
        dst.audioEventParamA = audioEventParamA
        dst.audioEventParamB = audioEventParamB
        dst.hapticEventSeq = hapticEventSeq
        dst.hapticEventCode = hapticEventCode
        dst.hapticEventIntensity = hapticEventIntensity

        // Strided fast STW/LTW global summary
        var stwSum = 0f
        var ltwSum = 0f
        var divSum = 0f
        var s = 0
        while (s < TuriConstants.SYNAPSE_COUNT) {
            val stw = stwWeights[s]
            val ltw = ltwWeights[s]
            stwSum += abs(stw)
            ltwSum += abs(ltw)
            divSum += abs(stw - ltw)
            s += 4
        }
        val samples = TuriConstants.SYNAPSE_COUNT / 4f
        dst.meanStwMagnitude = stwSum / samples
        dst.meanLtwMagnitude = ltwSum / samples
        dst.stwLtwDivergence = divSum / samples

        // Atomic lock-free buffer swap
        publishedFrameRef.set(dst)
        backBufferIndex = 1 - backBufferIndex
    }

    fun readRenderSnapshot(): RenderFrame = publishedFrameRef.get()
}

/**
 * Strictly primitive RenderSnapshot (Doc 4 Section 2A).
 * Contains ZERO Strings, ZERO Lists, ZERO Maps — guaranteed zero GC pressure across 15 Hz -> 60 fps.
 */
class RenderFrame {
    var tick: Long = 0L
    var ageMinutes: Double = 0.0
    var lifecycleStage: Int = TuriConstants.STAGE_NEONATE
    var circadianPhase: Float = 0.35f
    var iecAlertLevel: Int = TuriConstants.IEC_NOMINAL
    var structuralIntegrity: Float = 1.0f

    var atp: Float = 0.78f
    var glucose: Float = 0.60f
    var cortisol: Float = 0.14f
    var adrenaline: Float = 0.10f
    var oxytocin: Float = 0.52f
    var dopamineTonic: Float = 0.45f
    var melatonin: Float = 0.12f
    var loneliness: Float = 0.18f
    var pain: Float = 0.04f
    var warmth: Float = 0.55f
    var driveDiscomfortD: Float = 0.15f
    var homeostaticReward: Float = 0f
    var socialReward: Float = 0f
    var overfeedDiscomfort: Float = 0f
    var learningProgressLP: Float = 0.06f
    var currentPredictionError: Float = 0.28f

    var isSleeping: Boolean = false
    var sleepDepth: Float = 0f
    var isEstivating: Boolean = false
    var isCatatonic: Boolean = false
    var catatoniaCalmRecoverySec: Float = 0f
    var scarCount: Int = 0
    var scarMask: Int = 0
    var activePolicy: Int = 0
    var attentionTargetEntity: Int = 1
    var isIceSurface: Boolean = false
    var leverState: Float = 0f
    var lightBeamActive: Boolean = false
    var lightBeamX: Float = 0.62f
    var lightBeamY: Float = 0.48f
    var bellResonance: Float = 0f
    var pendulumAngle: Float = 0f
    var microSeasonPhase: Int = TuriConstants.SEASON_CALM

    var ambientLux: Float = 180f
    var accelHighPassMagnitude: Float = 0f
    var batteryPercent: Float = 82f
    var isCharging: Boolean = false
    var musicActive: Boolean = false
    var musicSessionSec: Float = 0f
    var thermalHeadroom: Float = 0.35f
    var targetFps: Int = 60
    var targetSimHz: Int = 15
    var presenceMode: Int = 0
    var sustainedPresenceSec: Float = 0f
    var spotlightIntensity: Float = 0.16f
    var touchWarmthRipple: Float = 0f
    var touchRippleX: Float = 0.5f
    var touchRippleY: Float = 0.5f

    var babbleCategory: Int = TuriConstants.BABBLE_CAT_CALM
    var babbleVariant: Int = 0
    var babbleTimerSec: Float = 0f
    var auditoryCueResonance: Float = 0f
    var sleepCyclesCompleted: Int = 0
    var isColdStartCalibration: Boolean = true
    var thetaBreaker: Float = 0.86f
    var turingSeed: Long = 1337L
    var tamperDetectedCount: Int = 0

    var meanStwMagnitude: Float = 0.2f
    var meanLtwMagnitude: Float = 0.2f
    var stwLtwDivergence: Float = 0.05f

    // Procedural Morphology & Kinematics
    var headX: Float = 0.50f
    var headY: Float = 0.50f
    var headAngle: Float = 0f
    var torsoX: Float = 0.50f
    var torsoY: Float = 0.56f
    var pupilDilation: Float = 0.45f
    var eyelidOpenness: Float = 1.0f
    var gazeTargetX: Float = 0.72f
    var gazeTargetY: Float = 0.44f
    var breathPhase: Float = 0f
    var headMicroTilt: Float = 0f
    val spineX = FloatArray(TuriConstants.SPINE_SEGMENTS) { 0.50f }
    val spineY = FloatArray(TuriConstants.SPINE_SEGMENTS) { 0.56f + it * 0.025f }
    val filamentTipsX = FloatArray(TuriConstants.FILAMENT_COUNT) { 0.50f }
    val filamentTipsY = FloatArray(TuriConstants.FILAMENT_COUNT) { 0.50f }
    val turingPatternGrid = FloatArray(TuriConstants.TURING_GRID_SIZE)

    // Playground Entities
    val entityActive = BooleanArray(TuriConstants.MAX_ENTITIES)
    val entityAffordance = IntArray(TuriConstants.MAX_ENTITIES)
    val posX = FloatArray(TuriConstants.MAX_ENTITIES)
    val posY = FloatArray(TuriConstants.MAX_ENTITIES)
    val prevPosX = FloatArray(TuriConstants.MAX_ENTITIES)
    val prevPosY = FloatArray(TuriConstants.MAX_ENTITIES)
    val velX = FloatArray(TuriConstants.MAX_ENTITIES)
    val velY = FloatArray(TuriConstants.MAX_ENTITIES)
    val radius = FloatArray(TuriConstants.MAX_ENTITIES)
    val entityPulse = FloatArray(TuriConstants.MAX_ENTITIES)

    // Brain, Connectome & Sparklines
    val driveNeurons = FloatArray(TuriConstants.DRIVE_NEURON_COUNT)
    val lobeMeanActivity = FloatArray(TuriConstants.LOBE_COUNT)
    val policyExpectedFreeEnergy = FloatArray(TuriConstants.POLICY_COUNT)
    val policyPragmaticCost = FloatArray(TuriConstants.POLICY_COUNT)
    val policyEpistemicValue = FloatArray(TuriConstants.POLICY_COUNT)
    val instinctWeights = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctScarShifts = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctLastFired = FloatArray(TuriConstants.INSTINCT_COUNT)

    val topTractPreLobe = IntArray(TuriConstants.TOP_CONNECTOME_TRACTS)
    val topTractPostLobe = IntArray(TuriConstants.TOP_CONNECTOME_TRACTS)
    val topTractStw = FloatArray(TuriConstants.TOP_CONNECTOME_TRACTS)
    val topTractLtw = FloatArray(TuriConstants.TOP_CONNECTOME_TRACTS)

    val lpSparkline = FloatArray(TuriConstants.SPARKLINE_SAMPLES)
    val pragmaticSparkline = FloatArray(TuriConstants.SPARKLINE_SAMPLES)
    var sparklineCursor: Int = 0

    // Personal Baselines & Setpoints
    val baselineP25 = FloatArray(TuriConstants.BASELINE_BIOMARKER_COUNT)
    val baselineP50 = FloatArray(TuriConstants.BASELINE_BIOMARKER_COUNT)
    val baselineP75 = FloatArray(TuriConstants.BASELINE_BIOMARKER_COUNT)
    val setpointsHStar = FloatArray(5)

    // One-shot Audio / Haptic sequences
    var audioEventSeq: Int = 0
    var audioEventCode: Int = TuriConstants.AUDIO_NONE
    var audioEventParamA: Float = 0f
    var audioEventParamB: Float = 0f
    var hapticEventSeq: Int = 0
    var hapticEventCode: Int = TuriConstants.HAPTIC_NONE
    var hapticEventIntensity: Float = 0f
}
