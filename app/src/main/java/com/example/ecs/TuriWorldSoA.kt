package com.example.ecs

/**
 * Pre-allocated Structure-of-Arrays (SoA) memory bank for Turi's entire lifetime.
 * Allocated ONCE by SistemaEmbriologico at hatching; mutated strictly in-place at 15 Hz / 3 Hz.
 */
class TuriWorldSoA {
    // 1. Identity & Time
    var genomeId: String = "TURI-0000"
    var hatchedAtEpochMs: Long = 0L
    var lastTickEpochMs: Long = 0L
    var totalTicks: Long = 0L
    var totalAgeMinutes: Double = 0.0
    var sleepCyclesCompleted: Int = 0
    var developmentalStage: Int = 1 // 1: Sensório-Motor & Balbucio, 2: Proto-Léxico

    // 2. Digital Genome (4 Chromosomal Domains - Immutable after hatching)
    var alphaConsol: Float = 0.018f      // STW -> LTW consolidation rate
    var lambdaChem: Float = 0.65f        // Neuroemitter receptor sensitivity
    var betaCuriosity: Float = 0.58f     // Epistemic vs Pragmatic Active Inference weight
    var thetaBreaker: Float = 0.86f      // Synaptic hardware fuse threshold (triggers catatonia + scar)

    // Homeostatic Ideal Setpoints H* (ATP, Glucose, Temp/Warmth, Calm/Cortisol, Social/Oxytocin)
    val setpointsHStar = floatArrayOf(0.76f, 0.55f, 0.55f, 0.12f, 0.68f)
    val receptorWeightsW = floatArrayOf(1.45f, 0.85f, 0.70f, 1.35f, 1.15f)

    // 19 Primitive Instincts: base innate weights + permanent irreversible scar offsets
    val instinctWeights = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctScarShifts = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctLastFired = FloatArray(TuriConstants.INSTINCT_COUNT)

    // 3. Biochemistry & Homeostasis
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
    var prevDriveDiscomfortD: Float = 0.15f
    var homeostaticReward: Float = 0f
    var socialReward: Float = 0f
    var overfeedDiscomfort: Float = 0f

    // Sleep & Catatonia (Hardware Synaptic Fuse)
    var isSleeping: Boolean = false
    var sleepDepth: Float = 0f
    var isCatatonic: Boolean = false
    var catatoniaTimerSec: Float = 0f
    var scarCount: Int = 0
    var breakerTriggerCount: Int = 0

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
    val stwWeights = FloatArray(TuriConstants.SYNAPSE_COUNT)
    val ltwWeights = FloatArray(TuriConstants.SYNAPSE_COUNT)
    val eligibilityTraces = FloatArray(TuriConstants.SYNAPSE_COUNT)

    // Pre-allocated Voronoi / Mycelium 2D node positions (40 macroscopic ganglia across 10 lobes)
    val myceliumCount = 40
    val myceliumX = FloatArray(myceliumCount)
    val myceliumY = FloatArray(myceliumCount)
    val myceliumLobe = IntArray(myceliumCount)
    val myceliumStwEnergy = FloatArray(myceliumCount)
    val myceliumLtwDensity = FloatArray(myceliumCount)

    // 6. Active Inference G(pi) & Oudeyer Learning Progress LP(t)
    val policyExpectedFreeEnergy = FloatArray(TuriConstants.POLICY_COUNT)
    val policyPragmaticCost = FloatArray(TuriConstants.POLICY_COUNT)
    val policyEpistemicValue = FloatArray(TuriConstants.POLICY_COUNT)
    val policyPredictionErrors = FloatArray(TuriConstants.POLICY_COUNT)
    val errorHistoryWindow = FloatArray(24)
    var errorWindowCursor: Int = 0
    var currentPredictionError: Float = 0.25f
    var learningProgressLP: Float = 0.08f
    var activePolicy: Int = TuriConstants.POLICY_PLAY_BALL
    var attentionTargetEntity: Int = TuriConstants.ENTITY_BALL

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
    var bellResonance: Float = 0f

    // 8. Markov Blanket Android Sensors & Shared Attention State
    var ambientLux: Float = 180f
    var accelHighPassMagnitude: Float = 0f
    var batteryPercent: Float = 82f
    var isCharging: Boolean = false
    var presenceMode: Int = TuriConstants.PRESENCE_NONE
    var sustainedPresenceSec: Float = 0f
    var spotlightIntensity: Float = 0f
    var touchWarmthRipple: Float = 0f
    var touchRippleX: Float = 0.5f
    var touchRippleY: Float = 0.5f

    // 9. Pre-Verbal Vocalization & Organic Auditory Traces (No Skinner Homework)
    var currentBabble: String = "o-lo.."
    var babbleTimerSec: Float = 0f
    var lastAuditoryCue: String = ""
    var auditoryCueResonance: Float = 0f
    val learnedCueWords = Array(8) { "" }
    val learnedCueLtwStrength = FloatArray(8)
    val learnedCueAffordance = IntArray(8)

    // 10. Pending Rare Episodic / Scar Signals (drained by ViewModel onto Room IO)
    var pendingEpisodicTitle: String = ""
    var pendingEpisodicDetail: String = ""
    var pendingScarInstinctIndex: Int = -1
    var pendingScarShift: Float = 0f
    var pendingScarCause: String = ""

    // Pre-allocated Double Buffer for 60 fps Lock-Free Compose Canvas Reading
    val renderBuffers = Array(2) { RenderFrame() }
    @Volatile
    var activeRenderIndex: Int = 0

    fun publishRenderSnapshot() {
        val writeIdx = 1 - activeRenderIndex
        val dst = renderBuffers[writeIdx]
        dst.tick = totalTicks
        dst.ageMinutes = totalAgeMinutes
        dst.atp = atp
        dst.glucose = glucose
        dst.cortisol = cortisol
        dst.adrenaline = adrenaline
        dst.oxytocin = oxytocin
        dst.dopamineTonic = dopamineTonic
        dst.melatonin = melatonin
        dst.loneliness = loneliness
        dst.pain = pain
        dst.driveDiscomfortD = driveDiscomfortD
        dst.homeostaticReward = homeostaticReward
        dst.socialReward = socialReward
        dst.learningProgressLP = learningProgressLP
        dst.currentPredictionError = currentPredictionError
        dst.isSleeping = isSleeping
        dst.sleepDepth = sleepDepth
        dst.isCatatonic = isCatatonic
        dst.scarCount = scarCount
        dst.activePolicy = activePolicy
        dst.attentionTargetEntity = attentionTargetEntity
        dst.isIceSurface = isIceSurface
        dst.leverState = leverState
        dst.bellResonance = bellResonance
        dst.ambientLux = ambientLux
        dst.accelHighPassMagnitude = accelHighPassMagnitude
        dst.batteryPercent = batteryPercent
        dst.isCharging = isCharging
        dst.presenceMode = presenceMode
        dst.sustainedPresenceSec = sustainedPresenceSec
        dst.spotlightIntensity = spotlightIntensity
        dst.touchWarmthRipple = touchWarmthRipple
        dst.touchRippleX = touchRippleX
        dst.touchRippleY = touchRippleY
        dst.currentBabble = currentBabble
        dst.babbleTimerSec = babbleTimerSec
        dst.auditoryCueResonance = auditoryCueResonance
        dst.lastAuditoryCue = lastAuditoryCue
        dst.sleepCyclesCompleted = sleepCyclesCompleted

        // Copy primitive SoA slices in-place (zero allocation!)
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
        System.arraycopy(driveNeurons, 0, dst.driveNeurons, 0, TuriConstants.DRIVE_NEURON_COUNT)
        System.arraycopy(lobeMeanActivity, 0, dst.lobeMeanActivity, 0, TuriConstants.LOBE_COUNT)
        System.arraycopy(policyExpectedFreeEnergy, 0, dst.policyExpectedFreeEnergy, 0, TuriConstants.POLICY_COUNT)
        System.arraycopy(policyPragmaticCost, 0, dst.policyPragmaticCost, 0, TuriConstants.POLICY_COUNT)
        System.arraycopy(policyEpistemicValue, 0, dst.policyEpistemicValue, 0, TuriConstants.POLICY_COUNT)
        System.arraycopy(myceliumStwEnergy, 0, dst.myceliumStwEnergy, 0, myceliumCount)
        System.arraycopy(myceliumLtwDensity, 0, dst.myceliumLtwDensity, 0, myceliumCount)
        System.arraycopy(instinctWeights, 0, dst.instinctWeights, 0, TuriConstants.INSTINCT_COUNT)
        System.arraycopy(instinctScarShifts, 0, dst.instinctScarShifts, 0, TuriConstants.INSTINCT_COUNT)
        System.arraycopy(instinctLastFired, 0, dst.instinctLastFired, 0, TuriConstants.INSTINCT_COUNT)
        for (i in 0 until 8) {
            dst.learnedCueWords[i] = learnedCueWords[i]
            dst.learnedCueLtwStrength[i] = learnedCueLtwStrength[i]
        }

        // Compute mean STW and LTW for live Mycelium readout
        var stwSum = 0f
        var ltwSum = 0f
        var divSum = 0f
        var s = 0
        while (s < TuriConstants.SYNAPSE_COUNT) {
            val stw = stwWeights[s]
            val ltw = ltwWeights[s]
            stwSum += kotlin.math.abs(stw)
            ltwSum += kotlin.math.abs(ltw)
            divSum += kotlin.math.abs(stw - ltw)
            s += 4 // Strided fast summary
        }
        val samples = TuriConstants.SYNAPSE_COUNT / 4f
        dst.meanStwMagnitude = stwSum / samples
        dst.meanLtwMagnitude = ltwSum / samples
        dst.stwLtwDivergence = divSum / samples

        activeRenderIndex = writeIdx
    }

    fun readRenderSnapshot(): RenderFrame = renderBuffers[activeRenderIndex]
}

/**
 * Pre-allocated flat frame read by Compose UI at 60 fps with zero heap allocation.
 */
class RenderFrame {
    var tick: Long = 0L
    var ageMinutes: Double = 0.0
    var atp: Float = 0.78f
    var glucose: Float = 0.60f
    var cortisol: Float = 0.14f
    var adrenaline: Float = 0.10f
    var oxytocin: Float = 0.52f
    var dopamineTonic: Float = 0.45f
    var melatonin: Float = 0.12f
    var loneliness: Float = 0.18f
    var pain: Float = 0.04f
    var driveDiscomfortD: Float = 0.15f
    var homeostaticReward: Float = 0f
    var socialReward: Float = 0f
    var learningProgressLP: Float = 0.08f
    var currentPredictionError: Float = 0.25f
    var isSleeping: Boolean = false
    var sleepDepth: Float = 0f
    var isCatatonic: Boolean = false
    var scarCount: Int = 0
    var activePolicy: Int = 0
    var attentionTargetEntity: Int = 1
    var isIceSurface: Boolean = false
    var leverState: Float = 0f
    var bellResonance: Float = 0f
    var ambientLux: Float = 180f
    var accelHighPassMagnitude: Float = 0f
    var batteryPercent: Float = 82f
    var isCharging: Boolean = false
    var presenceMode: Int = 0
    var sustainedPresenceSec: Float = 0f
    var spotlightIntensity: Float = 0f
    var touchWarmthRipple: Float = 0f
    var touchRippleX: Float = 0.5f
    var touchRippleY: Float = 0.5f
    var currentBabble: String = ""
    var babbleTimerSec: Float = 0f
    var auditoryCueResonance: Float = 0f
    var lastAuditoryCue: String = ""
    var sleepCyclesCompleted: Int = 0

    var meanStwMagnitude: Float = 0.2f
    var meanLtwMagnitude: Float = 0.2f
    var stwLtwDivergence: Float = 0.05f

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

    val driveNeurons = FloatArray(TuriConstants.DRIVE_NEURON_COUNT)
    val lobeMeanActivity = FloatArray(TuriConstants.LOBE_COUNT)
    val policyExpectedFreeEnergy = FloatArray(TuriConstants.POLICY_COUNT)
    val policyPragmaticCost = FloatArray(TuriConstants.POLICY_COUNT)
    val policyEpistemicValue = FloatArray(TuriConstants.POLICY_COUNT)
    val myceliumStwEnergy = FloatArray(40)
    val myceliumLtwDensity = FloatArray(40)
    val instinctWeights = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctScarShifts = FloatArray(TuriConstants.INSTINCT_COUNT)
    val instinctLastFired = FloatArray(TuriConstants.INSTINCT_COUNT)
    val learnedCueWords = Array(8) { "" }
    val learnedCueLtwStrength = FloatArray(8)
}
