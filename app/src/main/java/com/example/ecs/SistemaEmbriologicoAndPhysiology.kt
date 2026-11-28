package com.example.ecs

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * SistemaEmbriologico: Executed ONCE at hatching (or topology rebuild after load)
 * to pre-allocate/populate all contiguous SoA buffers with zero subsequent tick allocations.
 */
object SistemaEmbriologico {

    fun hatch(world: TuriWorldSoA, seed: Long = System.currentTimeMillis()) {
        val rng = Random(seed)
        val now = System.currentTimeMillis()
        val hexCode = (seed and 0xFFFF).toString(16).uppercase().padStart(4, '0')

        world.genomeId = "TURI-$hexCode"
        world.hatchedAtEpochMs = now
        world.lastTickEpochMs = now
        world.totalTicks = 0L
        world.totalAgeMinutes = 0.0
        world.sleepCyclesCompleted = 0
        world.developmentalStage = 1

        // 4 Chromosomal Domains
        world.alphaConsol = 0.012f + rng.nextFloat() * 0.014f       // [0.012 .. 0.026]
        world.lambdaChem = 0.52f + rng.nextFloat() * 0.30f          // [0.52 .. 0.82]
        world.betaCuriosity = 0.45f + rng.nextFloat() * 0.35f       // [0.45 .. 0.80]
        world.thetaBreaker = 0.82f + rng.nextFloat() * 0.10f        // [0.82 .. 0.92]

        // Ideal homeostatic setpoints H*
        world.setpointsHStar[0] = 0.74f + rng.nextFloat() * 0.08f   // ATP ideal
        world.setpointsHStar[1] = 0.52f + rng.nextFloat() * 0.08f   // Glucose ideal
        world.setpointsHStar[2] = 0.52f + rng.nextFloat() * 0.08f   // Warmth ideal
        world.setpointsHStar[3] = 0.10f + rng.nextFloat() * 0.06f   // Cortisol ideal
        world.setpointsHStar[4] = 0.62f + rng.nextFloat() * 0.12f   // Oxytocin ideal

        // 19 Primitive Instincts
        for (i in 0 until TuriConstants.INSTINCT_COUNT) {
            world.instinctWeights[i] = 0.38f + rng.nextFloat() * 0.38f
            world.instinctScarShifts[i] = 0f
            world.instinctLastFired[i] = 0f
        }

        // Initial Biochemistry
        world.atp = 0.76f
        world.glucose = 0.58f
        world.cortisol = 0.14f
        world.adrenaline = 0.10f
        world.oxytocin = 0.48f
        world.dopamineTonic = 0.44f
        world.melatonin = 0.10f
        world.loneliness = 0.16f
        world.pain = 0.03f
        world.warmth = 0.54f
        world.isSleeping = false
        world.sleepDepth = 0f
        world.isCatatonic = false
        world.catatoniaTimerSec = 0f
        world.scarCount = 0
        world.breakerTriggerCount = 0

        buildBrainTopology(world, rng)
        resetPlaygroundEntities(world)
        world.publishRenderSnapshot()
    }

    fun buildBrainTopology(world: TuriWorldSoA, rng: Random) {
        // Compute lobe offsets across 900 neurons
        var offset = 0
        for (l in 0 until TuriConstants.LOBE_COUNT) {
            world.lobeOffsets[l] = offset
            offset += TuriConstants.LOBE_SIZES[l]
        }

        for (n in 0 until TuriConstants.NEURON_COUNT) {
            world.neuronActivations[n] = 0.05f + rng.nextFloat() * 0.12f
            world.neuronThresholds[n] = 0.22f + rng.nextFloat() * 0.30f
            world.neuronLeakage[n] = 0.08f + rng.nextFloat() * 0.14f
        }

        // Build sparse biomimetic tracts (Perception -> Concepts -> Decision/WorldModel/Motor)
        for (s in 0 until TuriConstants.SYNAPSE_COUNT) {
            val preLobe = rng.nextInt(TuriConstants.LOBE_COUNT)
            val postLobe = (preLobe + 1 + rng.nextInt(3)) % TuriConstants.LOBE_COUNT
            val preStart = world.lobeOffsets[preLobe]
            val postStart = world.lobeOffsets[postLobe]
            world.synapsePre[s] = preStart + rng.nextInt(TuriConstants.LOBE_SIZES[preLobe])
            world.synapsePost[s] = postStart + rng.nextInt(TuriConstants.LOBE_SIZES[postLobe])
            val baseW = (rng.nextFloat() * 0.50f) - 0.12f
            world.ltwWeights[s] = baseW
            world.stwWeights[s] = baseW + (rng.nextFloat() - 0.5f) * 0.08f
            world.eligibilityTraces[s] = 0f
        }

        // Pre-compute organic Voronoi / Mycelium 2D ganglion coordinates (4 nodes per lobe = 40 nodes)
        var idx = 0
        for (l in 0 until TuriConstants.LOBE_COUNT) {
            val lobeAngle = (l.toFloat() / TuriConstants.LOBE_COUNT) * 6.283185f - 1.570796f
            val ringRadius = if (l % 2 == 0) 0.34f else 0.21f
            val cx = 0.5f + cos(lobeAngle) * ringRadius
            val cy = 0.5f + sin(lobeAngle) * ringRadius
            for (k in 0 until 4) {
                val subAngle = lobeAngle + (k - 1.5f) * 0.52f
                val subR = 0.06f + rng.nextFloat() * 0.07f
                world.myceliumX[idx] = (cx + cos(subAngle) * subR).coerceIn(0.08f, 0.92f)
                world.myceliumY[idx] = (cy + sin(subAngle) * subR).coerceIn(0.08f, 0.92f)
                world.myceliumLobe[idx] = l
                world.myceliumStwEnergy[idx] = 0.25f
                world.myceliumLtwDensity[idx] = 0.30f
                idx++
            }
        }
    }

    fun resetPlaygroundEntities(world: TuriWorldSoA) {
        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            world.entityActive[i] = false
            world.entityAffordance[i] = TuriConstants.AFFORDANCE_NONE
            world.velX[i] = 0f
            world.velY[i] = 0f
            world.entityPulse[i] = 0f
        }

        // 0: Turi organism
        world.entityActive[TuriConstants.ENTITY_TURI] = true
        world.entityAffordance[TuriConstants.ENTITY_TURI] = TuriConstants.AFFORDANCE_SELF
        world.posX[TuriConstants.ENTITY_TURI] = 0.50f
        world.posY[TuriConstants.ENTITY_TURI] = 0.54f
        world.prevPosX[TuriConstants.ENTITY_TURI] = 0.50f
        world.prevPosY[TuriConstants.ENTITY_TURI] = 0.54f
        world.radius[TuriConstants.ENTITY_TURI] = 0.082f
        world.mass[TuriConstants.ENTITY_TURI] = 2.2f

        // 1: Elastic Ball
        world.entityActive[TuriConstants.ENTITY_BALL] = true
        world.entityAffordance[TuriConstants.ENTITY_BALL] = TuriConstants.AFFORDANCE_BOUNCY_TOY
        world.posX[TuriConstants.ENTITY_BALL] = 0.76f
        world.posY[TuriConstants.ENTITY_BALL] = 0.42f
        world.prevPosX[TuriConstants.ENTITY_BALL] = 0.76f
        world.prevPosY[TuriConstants.ENTITY_BALL] = 0.42f
        world.radius[TuriConstants.ENTITY_BALL] = 0.044f
        world.mass[TuriConstants.ENTITY_BALL] = 0.7f

        // 2: Mechanical Lever
        world.entityActive[TuriConstants.ENTITY_LEVER] = true
        world.entityAffordance[TuriConstants.ENTITY_LEVER] = TuriConstants.AFFORDANCE_MECHANICAL_LEVER
        world.posX[TuriConstants.ENTITY_LEVER] = 0.22f
        world.posY[TuriConstants.ENTITY_LEVER] = 0.72f
        world.prevPosX[TuriConstants.ENTITY_LEVER] = 0.22f
        world.prevPosY[TuriConstants.ENTITY_LEVER] = 0.72f
        world.radius[TuriConstants.ENTITY_LEVER] = 0.052f
        world.mass[TuriConstants.ENTITY_LEVER] = 99f

        // 3: Resonant Bell
        world.entityActive[TuriConstants.ENTITY_BELL] = true
        world.entityAffordance[TuriConstants.ENTITY_BELL] = TuriConstants.AFFORDANCE_RESONANT_BELL
        world.posX[TuriConstants.ENTITY_BELL] = 0.78f
        world.posY[TuriConstants.ENTITY_BELL] = 0.74f
        world.prevPosX[TuriConstants.ENTITY_BELL] = 0.78f
        world.prevPosY[TuriConstants.ENTITY_BELL] = 0.74f
        world.radius[TuriConstants.ENTITY_BELL] = 0.046f
        world.mass[TuriConstants.ENTITY_BELL] = 99f

        // 4: One starter food pellet in habitat
        spawnFoodPellet(world, 0.28f, 0.34f)
    }

    fun spawnFoodPellet(world: TuriWorldSoA, x: Float, y: Float): Boolean {
        for (slot in TuriConstants.FIRST_FOOD_SLOT until TuriConstants.MAX_ENTITIES) {
            if (!world.entityActive[slot]) {
                val cx = x.coerceIn(0.10f, 0.90f)
                val cy = y.coerceIn(0.14f, 0.86f)
                world.entityActive[slot] = true
                world.entityAffordance[slot] = TuriConstants.AFFORDANCE_EDIBLE
                world.posX[slot] = cx
                world.posY[slot] = cy
                world.prevPosX[slot] = cx
                world.prevPosY[slot] = cy
                world.velX[slot] = 0f
                world.velY[slot] = 0f
                world.radius[slot] = 0.032f
                world.mass[slot] = 0.45f
                world.entityEnergy[slot] = 0.26f
                world.entityPulse[slot] = 1f
                return true
            }
        }
        return false
    }
}

/**
 * ProcessadorTransducaoMarkov: Strict Markov Blanket boundary.
 * Drains the pre-allocated SensoryRingBuffer into perception neurons and neuroemitter waves.
 */
object ProcessadorTransducaoMarkov {

    fun process(world: TuriWorldSoA, ringBuffer: SensoryRingBuffer, journal: RamEventJournal, dt: Float) {
        // Decay transient ripples
        world.touchWarmthRipple = max(0f, world.touchWarmthRipple - dt * 1.4f)
        world.auditoryCueResonance = max(0f, world.auditoryCueResonance - dt * 0.45f)
        world.socialReward *= (1f - dt * 0.85f).coerceIn(0f, 1f)

        // Sustained presence grows R_social organically over real time spent together (Fausto principle)
        val spotlightTarget = if (world.presenceMode != TuriConstants.PRESENCE_NONE) 1f else 0.16f
        world.spotlightIntensity += (spotlightTarget - world.spotlightIntensity) * (dt * 2.2f).coerceAtMost(1f)

        if (!world.isCatatonic) {
            val presenceRate = if (world.presenceMode != TuriConstants.PRESENCE_NONE) 1.0f else 0.22f
            world.sustainedPresenceSec += dt * presenceRate
            // Organic social reinforcement builds gently from sustained real presence (no Skinner buttons!)
            val organicBond = (0.012f * presenceRate * dt * world.lambdaChem)
            world.oxytocin = (world.oxytocin + organicBond).coerceIn(0f, 1f)
            world.loneliness = (world.loneliness - organicBond * 1.6f).coerceIn(0f, 1f)
            if (world.presenceMode != TuriConstants.PRESENCE_NONE) {
                world.socialReward = (world.socialReward + 0.06f * dt).coerceAtMost(0.45f)
                world.dopamineTonic = (world.dopamineTonic + 0.008f * dt).coerceIn(0f, 1f)
                world.instinctLastFired[12] = 1f // ALINHAMENTO_PRESENCA
            }
        }

        ringBuffer.drainInto { type, a, b, c, text ->
            when (type) {
                TuriConstants.EVENT_TOUCH_WARMTH -> {
                    world.touchRippleX = a.coerceIn(0f, 1f)
                    world.touchRippleY = b.coerceIn(0f, 1f)
                    world.touchWarmthRipple = 1f
                    val dx = world.posX[TuriConstants.ENTITY_TURI] - a
                    val dy = world.posY[TuriConstants.ENTITY_TURI] - b
                    val dist = sqrt(dx * dx + dy * dy)
                    if (dist < 0.22f) {
                        val sens = world.lambdaChem * (1f - world.instinctScarShifts[4] * 0.5f).coerceAtLeast(0.35f)
                        world.oxytocin = (world.oxytocin + 0.055f * sens).coerceIn(0f, 1f)
                        world.warmth = (world.warmth + 0.04f).coerceIn(0f, 1f)
                        world.loneliness = (world.loneliness - 0.07f).coerceIn(0f, 1f)
                        world.cortisol = (world.cortisol - 0.035f * sens).coerceIn(0f, 1f)
                        world.socialReward = (world.socialReward + 0.14f * sens).coerceAtMost(0.6f)
                        world.instinctLastFired[4] = 1f // ATRACAO_CALOR_TOQUE
                        if (world.isCatatonic && world.oxytocin > 0.45f && world.atp > 0.28f) {
                            world.catatoniaTimerSec = max(0f, world.catatoniaTimerSec - 4f)
                        }
                        journal.record(type, 0.055f)
                    } else {
                        // Gentle curiosity pull toward touch location
                        world.velX[TuriConstants.ENTITY_TURI] += (a - world.posX[TuriConstants.ENTITY_TURI]) * 0.18f
                        world.velY[TuriConstants.ENTITY_TURI] += (b - world.posY[TuriConstants.ENTITY_TURI]) * 0.18f
                    }
                    excitePerceptionPatch(world, 0, 20, 0.85f)
                }

                TuriConstants.EVENT_DROP_FOOD -> {
                    val spawned = SistemaEmbriologico.spawnFoodPellet(world, a, b)
                    if (spawned) {
                        world.touchRippleX = a
                        world.touchRippleY = b
                        world.touchWarmthRipple = 0.7f
                        excitePerceptionPatch(world, 20, 40, 0.9f)
                        journal.record(type, 1f)
                    }
                }

                TuriConstants.EVENT_IMPULSE_TOY -> {
                    val targetId = a.toInt().coerceIn(1, TuriConstants.ENTITY_BELL)
                    if (world.entityActive[targetId]) {
                        world.velX[targetId] += b
                        world.velY[targetId] += c
                        world.entityPulse[targetId] = 1f
                        if (targetId == TuriConstants.ENTITY_LEVER) {
                            world.leverState = 1f - world.leverState
                            world.instinctLastFired[9] = 1f
                        } else if (targetId == TuriConstants.ENTITY_BELL) {
                            world.bellResonance = 1f
                            world.instinctLastFired[10] = 1f
                        }
                        world.currentPredictionError = (world.currentPredictionError + 0.12f).coerceIn(0f, 1f)
                        excitePerceptionPatch(world, 40, 65, 0.92f)
                        journal.record(type, targetId.toFloat())
                    }
                }

                TuriConstants.EVENT_AUDITORY_CUE -> {
                    val clean = text.trim().lowercase().take(18)
                    if (clean.isNotEmpty()) {
                        world.lastAuditoryCue = clean
                        world.auditoryCueResonance = 1f
                        associateAuditoryCueOrganically(world, clean)
                        excitePerceptionPatch(world, 65, 90, 0.88f)
                        world.instinctLastFired[14] = 1f // ECO_AUDITIVO
                        journal.record(type, 1f)
                    }
                }

                TuriConstants.EVENT_SENSOR_LIGHT -> {
                    world.ambientLux = a.coerceIn(0f, 20000f)
                    if (world.ambientLux < 15f) {
                        // Darkness promotes circadian melatonin gently
                        world.melatonin = (world.melatonin + 0.008f).coerceIn(0f, 1f)
                    } else if (world.ambientLux > 250f) {
                        world.melatonin = (world.melatonin - 0.012f).coerceIn(0f, 1f)
                        world.instinctLastFired[18] = 0.7f // DESPERTAR_LUZ
                    }
                }

                TuriConstants.EVENT_SENSOR_ACCEL -> {
                    world.accelHighPassMagnitude = a.coerceIn(0f, 30f)
                    if (a > 7.5f) {
                        // Violent shaking triggers real adrenaline, pain and fear through receptors
                        val shock = ((a - 7.5f) / 14f).coerceIn(0.04f, 0.35f) * world.lambdaChem
                        world.adrenaline = (world.adrenaline + shock).coerceIn(0f, 1f)
                        world.cortisol = (world.cortisol + shock * 0.85f).coerceIn(0f, 1f)
                        world.pain = (world.pain + shock * 0.65f).coerceIn(0f, 1f)
                        world.isSleeping = false
                        world.instinctLastFired[2] = 1f // RECUO_IMPACTO
                        world.instinctLastFired[6] = 1f // VIGILANCIA_AGITACAO
                        excitePerceptionPatch(world, 90, 110, 1f)
                        journal.record(type, shock)
                    } else if (a > 1.2f) {
                        // Gentle movement stimulates curiosity
                        world.dopamineTonic = (world.dopamineTonic + 0.006f).coerceIn(0f, 1f)
                    }
                }

                TuriConstants.EVENT_SENSOR_BATTERY -> {
                    world.batteryPercent = a.coerceIn(0f, 100f)
                    world.isCharging = b > 0.5f
                    if (world.isCharging) {
                        world.warmth = (world.warmth + 0.004f).coerceIn(0f, 0.75f)
                    } else if (world.batteryPercent < 20f) {
                        world.melatonin = (world.melatonin + 0.005f).coerceIn(0f, 1f)
                    }
                }

                TuriConstants.EVENT_PRESENCE_PULSE -> {
                    val nextMode = a.toInt().coerceIn(0, TuriConstants.PRESENCE_NIGHT_WATCH)
                    if (world.presenceMode != nextMode) {
                        world.presenceMode = nextMode
                        if (nextMode != TuriConstants.PRESENCE_NONE) {
                            world.pendingEpisodicTitle = "PRESENÇA // ${TuriConstants.PRESENCE_LABELS[nextMode]}"
                            world.pendingEpisodicDetail =
                                "Holofote de atenção compartilhada aceso no Cobertor de Markov."
                        }
                    }
                }

                TuriConstants.EVENT_TOGGLE_SURFACE -> {
                    world.isIceSurface = !world.isIceSurface
                    world.surfaceFriction = if (world.isIceSurface) {
                        TuriConstants.FRICTION_ICE
                    } else {
                        TuriConstants.FRICTION_MOSS
                    }
                    world.currentPredictionError = (world.currentPredictionError + 0.20f).coerceIn(0f, 1f)
                    world.instinctLastFired[11] = 1f // TESTAR_ATRITO
                }

                TuriConstants.EVENT_REQUEST_SLEEP -> {
                    if (!world.isCatatonic) {
                        if (world.isSleeping) {
                            world.isSleeping = false
                        } else if (world.cortisol < 0.72f && world.adrenaline < 0.65f) {
                            world.isSleeping = true
                            world.instinctLastFired[5] = 1f
                        }
                    }
                }
            }
        }
    }

    private fun excitePerceptionPatch(world: TuriWorldSoA, startOffset: Int, endOffset: Int, level: Float) {
        val base = world.lobeOffsets[TuriConstants.LOBE_PERCEPTION]
        val end = min(base + TuriConstants.LOBE_SIZES[TuriConstants.LOBE_PERCEPTION], base + endOffset)
        var i = base + startOffset
        while (i < end) {
            world.neuronActivations[i] = max(world.neuronActivations[i], level)
            i++
        }
    }

    /**
     * Organic lexical co-occurrence inside the Terrário (no Skinner praise buttons):
     * Associates a spoken/typed cue with whatever entity is currently in Turi's Attention Lobe.
     */
    private fun associateAuditoryCueOrganically(world: TuriWorldSoA, word: String) {
        val currentTarget = world.attentionTargetEntity.coerceIn(0, TuriConstants.MAX_ENTITIES - 1)
        val affordance = world.entityAffordance[currentTarget]
        var slot = -1
        for (i in 0 until 8) {
            if (world.learnedCueWords[i] == word) {
                slot = i
                break
            }
            if (slot == -1 && world.learnedCueWords[i].isEmpty()) {
                slot = i
            }
        }
        if (slot == -1) slot = 7 // Reuse weakest slot
        world.learnedCueWords[slot] = word
        world.learnedCueAffordance[slot] = affordance
        val boost = 0.07f + world.socialReward * 0.25f
        world.learnedCueLtwStrength[slot] = (world.learnedCueLtwStrength[slot] + boost).coerceIn(0f, 1f)

        // Excite Pre-Verbal lobe
        val pvStart = world.lobeOffsets[TuriConstants.LOBE_PREVERBAL]
        val pvSize = TuriConstants.LOBE_SIZES[TuriConstants.LOBE_PREVERBAL]
        val hashIdx = abs(word.hashCode()) % pvSize
        world.neuronActivations[pvStart + hashIdx] = 1f
    }
}

/**
 * ProcessadorBioquimicaHomeostase:
 * - Converts Glucose -> ATP (metabolic energy)
 * - Evaluates Homeostatic Drive Discomfort D(H_t) and Intrinsic Reward R_homeo = D(H_t) - D(H_{t+1})
 * - Overfeeding past H* creates real discomfort/aversion
 * - Redesigned Pain Circuit-Breaker (theta_breaker): NEVER cancels pain/cortisol!
 *   Acts strictly as a synaptic hardware fuse triggering Catatonia and carving permanent Scars.
 */
object ProcessadorBioquimicaHomeostase {

    fun process(world: TuriWorldSoA, dt: Float) {
        world.totalAgeMinutes += (dt / 60.0)
        world.prevDriveDiscomfortD = world.driveDiscomfortD

        // 1. Metabolic Energy Dynamics (ATP & Glucose)
        val speedSq = world.velX[0] * world.velX[0] + world.velY[0] * world.velY[0]
        val motorCost = sqrt(speedSq) * 0.0085f
        val cognitiveCost = if (world.isSleeping || world.isCatatonic) 0.0007f else 0.0022f
        val atpBurn = (motorCost + cognitiveCost) * dt

        // Convert available glucose into ATP gradually
        val conversionRate = if (world.glucose > 0.05f && world.atp < 0.96f) {
            min(world.glucose, 0.0065f * dt)
        } else {
            0f
        }
        world.glucose = clamp01(world.glucose - conversionRate * 1.15f)
        val sleepRecovery = if (world.isSleeping) 0.011f * dt else 0f
        world.atp = clamp01(world.atp + conversionRate * 1.45f + sleepRecovery - atpBurn)

        // Overfeeding discomfort if glucose exceeds ideal setpoint significantly
        val excessGlucose = max(0f, world.glucose - (world.setpointsHStar[1] + 0.22f))
        world.overfeedDiscomfort = clamp01(excessGlucose * 2.4f)
        if (world.overfeedDiscomfort > 0.15f) {
            world.pain = clamp01(world.pain + world.overfeedDiscomfort * 0.04f * dt)
            world.instinctLastFired[1] = 1f // AVERSAO_EXCESSO
        }

        // Severe ATP starvation causes direct brain pain & stress
        if (world.atp < 0.22f) {
            val deficit = (0.22f - world.atp) * 1.8f
            world.pain = clamp01(world.pain + deficit * 0.045f * dt)
            world.cortisol = clamp01(world.cortisol + deficit * 0.04f * dt)
            world.instinctLastFired[15] = 1f // POUPAR_ATP_CRITICO
        }

        // 2. Emotional & Endocrine Dynamics
        val lonelinessGain = if (world.presenceMode == TuriConstants.PRESENCE_NONE && !world.isSleeping) {
            (0.0024f + world.scarCount * 0.0004f) * dt
        } else {
            -0.004f * dt
        }
        world.loneliness = clamp01(world.loneliness + lonelinessGain)
        if (world.loneliness > 0.65f) {
            world.cortisol = clamp01(world.cortisol + (world.loneliness - 0.65f) * 0.025f * dt)
            world.instinctLastFired[7] = 1f // CHAMADO_SOLIDAO
        }

        // Natural clearance of adrenaline, cortisol, pain, and warmth equilibration
        val calmFactor = if (world.isSleeping) 2.2f else 1.0f
        world.adrenaline = clamp01(world.adrenaline - 0.022f * calmFactor * dt)
        world.pain = clamp01(world.pain - 0.016f * calmFactor * dt)
        val cortisolRelax = (0.008f + world.oxytocin * 0.012f) * calmFactor * dt
        world.cortisol = clamp01(world.cortisol - cortisolRelax + world.pain * 0.025f * dt)
        world.oxytocin = clamp01(world.oxytocin - 0.0025f * dt)
        world.dopamineTonic = clamp01(
            world.dopamineTonic + (world.learningProgressLP * 0.08f - 0.005f) * dt
        )

        // Circadian Melatonin
        val darkBoost = if (world.ambientLux < 25f) 0.0035f else -0.0015f
        val fatigueBoost = if (world.atp < 0.42f) 0.003f else 0f
        val sleepClear = if (world.isSleeping) -0.008f else 0f
        world.melatonin = clamp01(world.melatonin + (darkBoost + fatigueBoost + sleepClear) * dt)

        val targetWarmth = if (world.isCharging) 0.62f else 0.50f
        world.warmth = clamp01(world.warmth + (targetWarmth - world.warmth) * 0.04f * dt)

        // 3. Homeostatic Drive Discomfort D(H_t) = sum(w_i * |h_i - h_i*|^p) with p = 1.5
        val dAtp = abs(world.atp - world.setpointsHStar[0])
        val dGluc = abs(world.glucose - world.setpointsHStar[1])
        val dWarm = abs(world.warmth - world.setpointsHStar[2])
        val dCort = abs(world.cortisol - world.setpointsHStar[3])
        val dOxy = abs(world.oxytocin - world.setpointsHStar[4])

        val rawD =
            world.receptorWeightsW[0] * dAtp * sqrt(dAtp + 0.0001f) +
                world.receptorWeightsW[1] * dGluc * sqrt(dGluc + 0.0001f) +
                world.receptorWeightsW[2] * dWarm * sqrt(dWarm + 0.0001f) +
                world.receptorWeightsW[3] * dCort * sqrt(dCort + 0.0001f) +
                world.receptorWeightsW[4] * dOxy * sqrt(dOxy + 0.0001f) +
                world.pain * 0.9f +
                world.overfeedDiscomfort * 0.55f

        world.driveDiscomfortD = clamp01(rawD / 2.2f)
        world.homeostaticReward = ((world.prevDriveDiscomfortD - world.driveDiscomfortD) * 14f)
            .coerceIn(-1f, 1f)

        // 4. Update 16-Neuron Drive Lobe (13 mapped active biological drives)
        world.driveNeurons[0] = clamp01(1f - world.atp)                      // FOME_ATP
        world.driveNeurons[1] = world.pain                                    // DOR
        world.driveNeurons[2] = clamp01((world.warmth - 0.65f) * 3f)          // CALOR
        world.driveNeurons[3] = clamp01((0.40f - world.warmth) * 3f)          // FRIO
        world.driveNeurons[4] = clamp01(world.adrenaline * 0.6f + world.cortisol * 0.5f) // MEDO
        world.driveNeurons[5] = clamp01(world.melatonin * 0.7f + (1f - world.atp) * 0.4f) // FADIGA
        world.driveNeurons[6] = world.loneliness                              // SOLIDAO
        world.driveNeurons[7] = clamp01(world.dopamineTonic * 0.6f + world.learningProgressLP * 1.5f) // CURIOSIDADE
        world.driveNeurons[8] = world.overfeedDiscomfort                      // EXCESSO
        world.driveNeurons[9] = world.adrenaline                              // AGITACAO
        world.driveNeurons[10] = clamp01(world.oxytocin * 0.7f + world.loneliness * 0.4f) // APEGO
        world.driveNeurons[11] = clamp01(1f - world.melatonin)                // VIGILIA
        world.driveNeurons[12] = clamp01(1f - world.cortisol)                 // CALMA

        // 5. Redesigned Pain Circuit-Breaker (theta_breaker):
        // NEVER suppresses pain or cortisol! Acts purely as a synaptic hardware fuse
        // to save LTW from numerical collapse, forcing Catatonia & carving permanent Scars.
        val stressIndex = clamp01(world.cortisol * 0.48f + world.pain * 0.36f + world.driveDiscomfortD * 0.30f)
        if (!world.isCatatonic && stressIndex >= world.thetaBreaker) {
            triggerCatatonicBreaker(world, "Estresse extremo (D=${"%.2f".format(world.driveDiscomfortD)}, Cortisol=${"%.2f".format(world.cortisol)})")
        }

        if (world.isCatatonic) {
            world.isSleeping = false
            world.catatoniaTimerSec = max(0f, world.catatoniaTimerSec - dt)
            world.instinctLastFired[16] = 1f // CONGELAR_SOB_MEDO
            if (world.catatoniaTimerSec <= 0f && stressIndex < world.thetaBreaker * 0.78f) {
                world.isCatatonic = false
                world.pendingEpisodicTitle = "DESPERTAR DE CATATONIA"
                world.pendingEpisodicDetail =
                    "Fuso sináptico rearmado. A rede LTW sobreviveu, mas as cicatrizes permanecem."
            }
        }

        // Decay instinct fire indicators smoothly
        for (i in 0 until TuriConstants.INSTINCT_COUNT) {
            world.instinctLastFired[i] = max(0f, world.instinctLastFired[i] - dt * 0.45f)
        }
    }

    fun triggerCatatonicBreaker(world: TuriWorldSoA, cause: String) {
        world.isCatatonic = true
        world.catatoniaTimerSec = 28f
        world.breakerTriggerCount++
        world.scarCount++

        // Carve permanent irreversible scar into instinct priorities:
        // Turi becomes permanently more cautious (fear/vigilance up) and more attachment-needy!
        val scarTarget = when (world.scarCount % 3) {
            1 -> 6  // VIGILANCIA_AGITACAO
            2 -> 7  // CHAMADO_SOLIDAO
            else -> 4 // ATRACAO_CALOR_TOQUE (guardedness)
        }
        val shift = if (scarTarget == 4) -0.08f else 0.11f
        world.instinctScarShifts[scarTarget] = (world.instinctScarShifts[scarTarget] + shift).coerceIn(-0.35f, 0.45f)
        world.instinctWeights[scarTarget] = clamp01(world.instinctWeights[scarTarget] + shift)

        world.pendingScarInstinctIndex = scarTarget
        world.pendingScarShift = shift
        world.pendingScarCause = cause
        world.pendingEpisodicTitle = "CICATRIZ #${world.scarCount} // FUSÍVEL θ_breaker"
        world.pendingEpisodicDetail =
            "$cause. Catatonia ativada para preservar LTW; instinto ${TuriConstants.INSTINCT_NAMES[scarTarget]} alterado permanentemente."
    }

    fun clamp01(v: Float): Float {
        if (v.isNaN() || v.isInfinite()) return 0.5f
        return v.coerceIn(0f, 1f)
    }
}
