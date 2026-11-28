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

    fun hatch(
        world: TuriWorldSoA,
        seed: Long = System.currentTimeMillis(),
        generation: Int = 1
    ) {
        val rng = Random(seed)
        val now = System.currentTimeMillis()
        val hexCode = (seed and 0xFFFF).toString(16).uppercase().padStart(4, '0')

        world.genomeId = "TURI-$hexCode"
        world.lineageId = seed
        world.lineageGeneration = generation
        world.hatchedAtEpochMs = now
        world.lastTickEpochMs = now
        world.totalTicks = 0L
        world.totalAgeMinutes = 0.0
        world.sleepCyclesCompleted = 0
        world.lifecycleStage = TuriConstants.STAGE_NEONATE
        world.circadianPhase = 0.35f
        world.iecAlertLevel = TuriConstants.IEC_NOMINAL

        // Finite biological lifespan (90..140 days immutable genome horizon)
        world.lifespanDaysTarget = 90f + rng.nextFloat() * 50f
        world.structuralIntegrity = 1.0f
        world.lowAtpDurationSec = 0f

        // 4 Chromosomal Domains (Doc 4 Section 3A bounds)
        world.alphaConsol = 0.012f + rng.nextFloat() * 0.014f       // [0.012 .. 0.026]
        world.lambdaChem = 0.52f + rng.nextFloat() * 0.30f          // [0.52 .. 0.82]
        world.betaCuriosity = 0.25f + rng.nextFloat() * 0.50f       // [0.25 .. 0.75]
        world.thetaBreaker = 0.82f + rng.nextFloat() * 0.12f        // [0.82 .. 0.94]
        world.turingSeed = rng.nextLong()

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
        world.pelletGlucosePending = 0f
        world.pelletDigestionRemainingSec = 0f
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
        world.isEstivating = false
        world.isCatatonic = false
        world.highCortisolContinuousSec = 0f
        world.catatoniaCalmRecoverySec = 0f
        world.scarCount = 0
        world.scarMask = 0
        world.breakerTriggerCount = 0
        world.baselineSampleCursor = 0
        world.baselineSampleCount = 0

        // Seed 8x8 Gray-Scott Turing dorsal pattern
        seedTuringGrid(world, rng)
        buildBrainTopology(world, rng)
        resetPlaygroundEntities(world)
        initMorphologyPose(world)
        world.publishRenderSnapshot()
    }

    fun seedTuringGrid(world: TuriWorldSoA, rng: Random) {
        for (i in 0 until TuriConstants.TURING_GRID_SIZE) {
            world.turingU[i] = 1.0f
            world.turingV[i] = 0.0f
        }
        // Central embryonic morphogen patch
        for (y in 2..5) {
            for (x in 2..5) {
                val idx = y * TuriConstants.TURING_GRID_DIM + x
                world.turingU[idx] = 0.50f + rng.nextFloat() * 0.12f
                world.turingV[idx] = 0.22f + rng.nextFloat() * 0.14f
            }
        }
    }

    fun buildBrainTopology(world: TuriWorldSoA, rng: Random) {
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

        for (s in 0 until TuriConstants.SYNAPSE_COUNT) {
            val preLobe = rng.nextInt(TuriConstants.LOBE_COUNT)
            val postLobe = (preLobe + 1 + rng.nextInt(4)) % TuriConstants.LOBE_COUNT
            val preStart = world.lobeOffsets[preLobe]
            val postStart = world.lobeOffsets[postLobe]
            world.synapsePreLobe[s] = preLobe
            world.synapsePostLobe[s] = postLobe
            world.synapsePre[s] = preStart + rng.nextInt(TuriConstants.LOBE_SIZES[preLobe])
            world.synapsePost[s] = postStart + rng.nextInt(TuriConstants.LOBE_SIZES[postLobe])
            val baseW = (rng.nextFloat() * 0.50f) - 0.12f
            world.ltwWeights[s] = baseW
            world.stwWeights[s] = baseW + (rng.nextFloat() - 0.5f) * 0.08f
            world.eligibilityTraces[s] = 0f
        }

        // Prime initial top-25 connectome tracts immediately
        ProcessadorCerebroPlasticidade.updateTopConnectomeTracts(world)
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
        world.posY[TuriConstants.ENTITY_TURI] = 0.52f
        world.prevPosX[TuriConstants.ENTITY_TURI] = 0.50f
        world.prevPosY[TuriConstants.ENTITY_TURI] = 0.52f
        world.radius[TuriConstants.ENTITY_TURI] = 0.082f
        world.mass[TuriConstants.ENTITY_TURI] = 2.2f

        // 1: Archetype 1 — Elastic Sphere
        world.entityActive[TuriConstants.ENTITY_BALL] = true
        world.entityAffordance[TuriConstants.ENTITY_BALL] = TuriConstants.AFFORDANCE_BOUNCY_TOY
        world.posX[TuriConstants.ENTITY_BALL] = 0.74f
        world.posY[TuriConstants.ENTITY_BALL] = 0.44f
        world.prevPosX[TuriConstants.ENTITY_BALL] = 0.74f
        world.prevPosY[TuriConstants.ENTITY_BALL] = 0.44f
        world.radius[TuriConstants.ENTITY_BALL] = 0.042f
        world.mass[TuriConstants.ENTITY_BALL] = 0.7f

        // 2: Archetype 3 — Photosensitive Lever (casts warm light beam across habitat)
        world.entityActive[TuriConstants.ENTITY_LEVER] = true
        world.entityAffordance[TuriConstants.ENTITY_LEVER] = TuriConstants.AFFORDANCE_MECHANICAL_LEVER
        world.posX[TuriConstants.ENTITY_LEVER] = 0.18f
        world.posY[TuriConstants.ENTITY_LEVER] = 0.70f
        world.prevPosX[TuriConstants.ENTITY_LEVER] = 0.18f
        world.prevPosY[TuriConstants.ENTITY_LEVER] = 0.70f
        world.radius[TuriConstants.ENTITY_LEVER] = 0.050f
        world.mass[TuriConstants.ENTITY_LEVER] = 99f

        // 3: Archetype 2 — Suspended Harmonic Pendulum-Bell
        world.entityActive[TuriConstants.ENTITY_BELL] = true
        world.entityAffordance[TuriConstants.ENTITY_BELL] = TuriConstants.AFFORDANCE_RESONANT_BELL
        world.posX[TuriConstants.ENTITY_BELL] = 0.80f
        world.posY[TuriConstants.ENTITY_BELL] = 0.24f
        world.prevPosX[TuriConstants.ENTITY_BELL] = 0.80f
        world.prevPosY[TuriConstants.ENTITY_BELL] = 0.24f
        world.radius[TuriConstants.ENTITY_BELL] = 0.046f
        world.mass[TuriConstants.ENTITY_BELL] = 99f

        world.lightBeamActive = false
        world.lightBeamTimerSec = 0f
        world.pendulumAngle = 0f
        world.pendulumAngVel = 0f

        // Starter nutrient pellet (+0.28 Glucose over 120s)
        spawnFoodPellet(world, 0.30f, 0.36f)
    }

    fun initMorphologyPose(world: TuriWorldSoA) {
        val cx = world.posX[TuriConstants.ENTITY_TURI]
        val cy = world.posY[TuriConstants.ENTITY_TURI]
        world.headX = cx
        world.headY = cy - 0.03f
        world.torsoX = cx
        world.torsoY = cy + 0.03f
        world.headAngle = 0f
        for (i in 0 until TuriConstants.SPINE_SEGMENTS) {
            world.spineX[i] = cx
            world.spineY[i] = world.torsoY + (i + 1) * 0.026f
        }
        for (f in 0 until TuriConstants.FILAMENT_COUNT) {
            val side = if (f % 2 == 0) -1f else 1f
            world.filamentTipsX[f] = world.headX + side * 0.07f
            world.filamentTipsY[f] = world.headY - 0.02f + (f / 2) * 0.05f
            world.filamentVelX[f] = 0f
            world.filamentVelY[f] = 0f
        }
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
                world.radius[slot] = 0.030f
                world.mass[slot] = 0.45f
                world.entityEnergy[slot] = 0.28f // Doc 4: +0.28 Glucose converted over 120s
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
 * Never allows external code or narrative storylets to mutate internal state directly.
 */
object ProcessadorTransducaoMarkov {

    fun process(
        world: TuriWorldSoA,
        ringBuffer: SensoryRingBuffer,
        chronicleBuffer: ChronicleEventBuffer,
        journal: RamEventJournal,
        dt: Float
    ) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) {
            ringBuffer.drainInto { _, _, _, _, _ -> }
            return
        }

        // Decay transient ripples
        world.touchWarmthRipple = max(0f, world.touchWarmthRipple - dt * 1.4f)
        world.auditoryCueResonance = max(0f, world.auditoryCueResonance - dt * 0.45f)
        world.socialReward *= (1f - dt * 0.85f).coerceIn(0f, 1f)

        // Spotlight warmth from active Vigil or passive music resonance
        val hasSharedAttention = world.presenceMode != TuriConstants.PRESENCE_NONE || world.musicActive
        val spotlightTarget = if (hasSharedAttention) 1f else 0.14f
        world.spotlightIntensity += (spotlightTarget - world.spotlightIntensity) * (dt * 2.0f).coerceAtMost(1f)

        if (!world.isCatatonic && !world.isEstivating) {
            val presenceRate = when {
                world.musicActive && world.presenceMode != TuriConstants.PRESENCE_NONE -> 1.25f
                hasSharedAttention -> 1.0f
                else -> 0.20f
            }
            world.sustainedPresenceSec += dt * presenceRate
            val organicBond = (0.010f * presenceRate * dt * world.lambdaChem)
            world.oxytocin = (world.oxytocin + organicBond).coerceIn(0f, 1f)
            world.loneliness = (world.loneliness - organicBond * 1.55f).coerceIn(0f, 1f)
            if (hasSharedAttention) {
                world.socialReward = (world.socialReward + 0.055f * dt).coerceAtMost(0.45f)
                world.dopamineTonic = (world.dopamineTonic + 0.006f * dt).coerceIn(0f, 1f)
                world.instinctLastFired[12] = 1f // ALINHAMENTO_PRESENCA
            }
        }

        // Passive music session accumulator -> emits quantized CHRON_MUSIC_RITUAL
        if (world.musicActive) {
            world.musicSessionSec += dt
            if (world.musicSessionSec >= 45f && world.chronMusicCooldownSec <= 0f) {
                world.chronMusicCooldownSec = 300f
                chronicleBuffer.push(
                    tick = world.totalTicks,
                    epochMs = world.lastTickEpochMs,
                    eventCode = TuriConstants.CHRON_MUSIC_RITUAL,
                    intensity = world.oxytocin,
                    auxInt = world.lifecycleStage,
                    auxFloat = world.musicSessionSec,
                    tagMask = TuriConstants.TAG_PRESENCE or TuriConstants.TAG_ACOUSTIC
                )
            }
        } else {
            world.musicSessionSec = max(0f, world.musicSessionSec - dt * 0.5f)
        }

        ringBuffer.drainInto { type, a, b, c, text ->
            when (type) {
                TuriConstants.EVENT_TOUCH_WARMTH,
                TuriConstants.EVENT_TOUCH_STILL -> {
                    world.touchRippleX = a.coerceIn(0f, 1f)
                    world.touchRippleY = b.coerceIn(0f, 1f)
                    world.touchWarmthRipple = 0.85f
                    world.gazeTargetX = world.touchRippleX
                    world.gazeTargetY = world.touchRippleY
                    val dx = world.posX[0] - a
                    val dy = world.posY[0] - b
                    val dist = sqrt(dx * dx + dy * dy)
                    val sens = world.lambdaChem * (1f - abs(world.instinctScarShifts[4]) * 0.4f).coerceAtLeast(0.35f)
                    if (dist < 0.24f) {
                        world.oxytocin = (world.oxytocin + 0.032f * sens).coerceIn(0f, 1f)
                        world.warmth = (world.warmth + 0.025f).coerceIn(0f, 1f)
                        world.loneliness = (world.loneliness - 0.045f).coerceIn(0f, 1f)
                        world.cortisol = (world.cortisol - 0.025f * sens).coerceIn(0f, 1f)
                        world.socialReward = (world.socialReward + 0.10f * sens).coerceAtMost(0.6f)
                        world.instinctLastFired[4] = 1f
                        if (world.isCatatonic && world.glucose > 0.45f && world.cortisol < 0.45f) {
                            world.catatoniaCalmRecoverySec += 12f
                        }
                        world.emitHapticTrigger(TuriConstants.HAPTIC_VIGIL_BREATH, 0.35f)
                    } else if (!world.isCatatonic && !world.isSleeping) {
                        // Gentle curiosity approach toward still finger warmth
                        world.velX[0] += (a - world.posX[0]) * 0.14f
                        world.velY[0] += (b - world.posY[0]) * 0.14f
                    }
                    excitePerceptionPatch(world, 0, 20, 0.80f)
                    journal.record(type, 0.04f)
                }

                TuriConstants.EVENT_TOUCH_PET -> {
                    // Smooth drag over Turi's body: oxytocin release + Low Tick tactile cadence
                    world.touchRippleX = a.coerceIn(0f, 1f)
                    world.touchRippleY = b.coerceIn(0f, 1f)
                    world.touchWarmthRipple = 0.95f
                    world.gazeTargetX = world.touchRippleX
                    world.gazeTargetY = world.touchRippleY
                    val sens = world.lambdaChem * (1f - abs(world.instinctScarShifts[4]) * 0.35f).coerceAtLeast(0.4f)
                    world.oxytocin = (world.oxytocin + 0.045f * sens).coerceIn(0f, 1f)
                    world.cortisol = (world.cortisol - 0.030f * sens).coerceIn(0f, 1f)
                    world.loneliness = (world.loneliness - 0.055f).coerceIn(0f, 1f)
                    world.socialReward = (world.socialReward + 0.14f * sens).coerceAtMost(0.6f)
                    world.instinctLastFired[4] = 1f
                    if (world.isCatatonic && world.glucose > 0.45f && world.cortisol < 0.45f) {
                        world.catatoniaCalmRecoverySec += 18f
                    }
                    world.emitHapticTrigger(TuriConstants.HAPTIC_PET_TICK, 0.50f)
                    excitePerceptionPatch(world, 0, 22, 0.88f)
                    journal.record(type, 0.05f)
                }

                TuriConstants.EVENT_TOUCH_JAB -> {
                    // Abrupt aggressive tap on Turi -> adrenaline recoil (respects autonomy!)
                    world.touchRippleX = a.coerceIn(0f, 1f)
                    world.touchRippleY = b.coerceIn(0f, 1f)
                    world.touchWarmthRipple = 1.0f
                    val dx = world.posX[0] - a
                    val dy = world.posY[0] - b
                    val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.01f)
                    val shock = (0.14f * world.lambdaChem).coerceIn(0.06f, 0.25f)
                    world.adrenaline = (world.adrenaline + shock).coerceIn(0f, 1f)
                    world.cortisol = (world.cortisol + shock * 0.72f).coerceIn(0f, 1f)
                    world.pain = (world.pain + shock * 0.45f).coerceIn(0f, 1f)
                    world.isSleeping = false
                    world.velX[0] += (dx / dist) * 0.38f
                    world.velY[0] += (dy / dist) * 0.38f
                    world.instinctLastFired[2] = 1f // RECUO_IMPACTO
                    world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 0.7f)
                    excitePerceptionPatch(world, 90, 112, 0.96f)
                    journal.record(type, shock)
                }

                TuriConstants.EVENT_DROP_FOOD -> {
                    val spawned = SistemaEmbriologico.spawnFoodPellet(world, a, b)
                    if (spawned) {
                        world.touchRippleX = a
                        world.touchRippleY = b
                        world.touchWarmthRipple = 0.7f
                        world.emitAudioTrigger(TuriConstants.AUDIO_PELLET_DROP, a, 0.5f)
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
                            toggleLeverLightBeam(world, chronicleBuffer)
                        } else if (targetId == TuriConstants.ENTITY_BELL) {
                            ringPendulumBell(world, chronicleBuffer, 1.4f)
                        } else if (targetId == TuriConstants.ENTITY_BALL) {
                            world.emitAudioTrigger(TuriConstants.AUDIO_BALL_THUD, 0.6f, 0.5f)
                            world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 0.5f)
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
                        val newStrength = associateAuditoryCueOrganically(world, clean)
                        excitePerceptionPatch(world, 65, 90, 0.88f)
                        world.instinctLastFired[14] = 1f // ECO_AUDITIVO
                        world.emitAudioTrigger(TuriConstants.AUDIO_VOCAL_BABBLE, world.adrenaline, world.oxytocin)
                        if (newStrength >= 0.28f) {
                            chronicleBuffer.push(
                                tick = world.totalTicks,
                                epochMs = world.lastTickEpochMs,
                                eventCode = TuriConstants.CHRON_LEXICAL_COOCCURRENCE,
                                intensity = newStrength,
                                auxInt = world.attentionTargetEntity,
                                auxFloat = world.socialReward,
                                tagMask = TuriConstants.TAG_ACOUSTIC or TuriConstants.TAG_PLASTICITY
                            )
                        }
                        journal.record(type, 1f)
                    }
                }

                TuriConstants.EVENT_SENSOR_LIGHT -> {
                    world.ambientLux = a.coerceIn(0f, 20000f)
                    if (world.ambientLux < 15f) {
                        world.melatonin = (world.melatonin + 0.008f).coerceIn(0f, 1f)
                    } else if (world.ambientLux > 250f) {
                        world.melatonin = (world.melatonin - 0.012f).coerceIn(0f, 1f)
                        world.instinctLastFired[18] = 0.7f // DESPERTAR_LUZ
                    }
                }

                TuriConstants.EVENT_SENSOR_ACCEL -> {
                    world.accelHighPassMagnitude = a.coerceIn(0f, 30f)
                    if (a > 7.5f) {
                        val shock = ((a - 7.5f) / 14f).coerceIn(0.04f, 0.35f) * world.lambdaChem
                        world.adrenaline = (world.adrenaline + shock).coerceIn(0f, 1f)
                        world.cortisol = (world.cortisol + shock * 0.85f).coerceIn(0f, 1f)
                        world.pain = (world.pain + shock * 0.65f).coerceIn(0f, 1f)
                        world.isSleeping = false
                        world.instinctLastFired[2] = 1f
                        world.instinctLastFired[6] = 1f
                        world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 1.0f)
                        excitePerceptionPatch(world, 90, 110, 1f)
                        journal.record(type, shock)
                    } else if (a > 1.2f) {
                        world.dopamineTonic = (world.dopamineTonic + 0.005f).coerceIn(0f, 1f)
                    }
                }

                TuriConstants.EVENT_SENSOR_BATTERY -> {
                    world.batteryPercent = a.coerceIn(0f, 100f)
                    world.isCharging = b > 0.5f
                    if (world.isCharging) {
                        world.warmth = (world.warmth + 0.004f).coerceIn(0f, 0.78f)
                    } else if (world.batteryPercent < 20f) {
                        world.melatonin = (world.melatonin + 0.005f).coerceIn(0f, 1f)
                    }
                }

                TuriConstants.EVENT_SENSOR_MUSIC -> {
                    val active = a > 0.5f
                    if (world.musicActive != active) {
                        world.musicActive = active
                        if (active) {
                            world.presenceMode = TuriConstants.PRESENCE_MUSIC
                            world.emitHapticTrigger(TuriConstants.HAPTIC_VIGIL_BREATH, 0.45f)
                        } else if (world.presenceMode == TuriConstants.PRESENCE_MUSIC) {
                            world.presenceMode = TuriConstants.PRESENCE_NONE
                        }
                    }
                }

                TuriConstants.EVENT_SENSOR_THERMAL -> {
                    applyThermalHeadroom(world, a.coerceIn(0f, 1.35f), chronicleBuffer)
                }

                TuriConstants.EVENT_PRESENCE_PULSE -> {
                    val nextMode = a.toInt().coerceIn(0, TuriConstants.PRESENCE_NIGHT_WATCH)
                    world.presenceMode = nextMode
                    if (nextMode != TuriConstants.PRESENCE_NONE) {
                        world.emitHapticTrigger(TuriConstants.HAPTIC_VIGIL_BREATH, 0.4f)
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
                    world.instinctLastFired[11] = 1f
                }

                TuriConstants.EVENT_REQUEST_SLEEP -> {
                    if (!world.isCatatonic && !world.isEstivating) {
                        if (world.isSleeping) {
                            world.isSleeping = false
                        } else if (world.cortisol < 0.72f && world.adrenaline < 0.65f) {
                            world.isSleeping = true
                            world.instinctLastFired[5] = 1f
                        }
                    }
                }

                TuriConstants.EVENT_QBN_INTERVENTION -> {
                    handleQbnIntervention(world, a.toInt(), chronicleBuffer)
                }
            }
        }
    }

    private fun applyThermalHeadroom(
        world: TuriWorldSoA,
        headroom: Float,
        chronicleBuffer: ChronicleEventBuffer
    ) {
        world.thermalHeadroom = headroom
        // Doc 4 Section 3B — Strict ADPF Downgrade Tiers
        when {
            headroom < 0.85f -> {
                world.targetFps = 60
                world.targetSimHz = 15
                world.isEstivating = false
            }
            headroom < 0.95f -> {
                world.targetFps = 45
                world.targetSimHz = 15
                world.isEstivating = false
            }
            headroom < 1.00f -> {
                world.targetFps = 30
                world.targetSimHz = 10
                world.isEstivating = false
                world.warmth = (world.warmth + 0.04f).coerceIn(0f, 1f)
                world.melatonin = (world.melatonin + 0.02f).coerceIn(0f, 1f)
            }
            else -> {
                world.targetFps = 30
                world.targetSimHz = 5
                val entered = !world.isEstivating
                world.isEstivating = true
                world.isSleeping = true
                world.warmth = (world.warmth + 0.08f).coerceIn(0f, 1f)
                if (entered && world.chronThermalCooldownSec <= 0f) {
                    world.chronThermalCooldownSec = 240f
                    chronicleBuffer.push(
                        tick = world.totalTicks,
                        epochMs = world.lastTickEpochMs,
                        eventCode = TuriConstants.CHRON_THERMAL_ESTIVATION,
                        intensity = headroom,
                        auxInt = world.targetSimHz,
                        auxFloat = world.warmth,
                        tagMask = TuriConstants.TAG_THERMAL or TuriConstants.TAG_METABOLIC
                    )
                }
            }
        }
    }

    private fun handleQbnIntervention(
        world: TuriWorldSoA,
        actionCode: Int,
        chronicleBuffer: ChronicleEventBuffer
    ) {
        when (actionCode) {
            TuriConstants.QBN_ACTION_QUIET_VIGIL -> {
                world.presenceMode = TuriConstants.PRESENCE_CODING
                world.cortisol = (world.cortisol - 0.06f).coerceIn(0f, 1f)
                world.oxytocin = (world.oxytocin + 0.05f).coerceIn(0f, 1f)
                world.emitHapticTrigger(TuriConstants.HAPTIC_VIGIL_BREATH, 0.45f)
            }
            TuriConstants.QBN_ACTION_OFFER_NUTRIENT -> {
                SistemaEmbriologico.spawnFoodPellet(world, 0.48f, 0.34f)
                world.emitAudioTrigger(TuriConstants.AUDIO_PELLET_DROP, 0.5f, 0.5f)
            }
            TuriConstants.QBN_ACTION_COOLING_SHADE -> {
                world.ambientLux = min(world.ambientLux, 12f)
                world.warmth = (world.warmth - 0.08f).coerceIn(0.35f, 1f)
                world.cortisol = (world.cortisol - 0.05f).coerceIn(0f, 1f)
            }
            TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE -> {
                world.isIceSurface = !world.isIceSurface
                world.surfaceFriction = if (world.isIceSurface) TuriConstants.FRICTION_ICE else TuriConstants.FRICTION_MOSS
                world.currentPredictionError = (world.currentPredictionError + 0.22f).coerceIn(0f, 1f)
            }
            TuriConstants.QBN_ACTION_HARMONIC_CHIME -> {
                ringPendulumBell(world, chronicleBuffer, 1.6f)
            }
            TuriConstants.QBN_ACTION_REST_PROTOCOL -> {
                if (!world.isCatatonic && world.cortisol < 0.72f) {
                    world.isSleeping = true
                    world.melatonin = (world.melatonin + 0.12f).coerceIn(0f, 1f)
                }
            }
        }
    }

    fun toggleLeverLightBeam(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer) {
        world.leverState = 1f - world.leverState
        world.entityPulse[TuriConstants.ENTITY_LEVER] = 1f
        world.instinctLastFired[9] = 1f
        world.emitAudioTrigger(TuriConstants.AUDIO_LEVER_CLICK, world.leverState, 0.6f)
        world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 0.5f)
        if (world.leverState > 0.5f) {
            world.lightBeamActive = true
            world.lightBeamTimerSec = 18f
            // Cast warm light beam onto opposite quadrant where ball/pellets sit
            world.lightBeamX = 0.66f
            world.lightBeamY = 0.52f
            if (world.atp < 0.65f) {
                SistemaEmbriologico.spawnFoodPellet(world, world.lightBeamX, world.lightBeamY)
            }
            if (world.chronLeverCooldownSec <= 0f) {
                world.chronLeverCooldownSec = 90f
                chronicleBuffer.push(
                    tick = world.totalTicks,
                    epochMs = world.lastTickEpochMs,
                    eventCode = TuriConstants.CHRON_LEVER_LIGHT_CAUSALITY,
                    intensity = 0.85f,
                    auxInt = world.lifecycleStage,
                    auxFloat = world.learningProgressLP,
                    tagMask = TuriConstants.TAG_CAUSALITY or TuriConstants.TAG_CURIOSITY
                )
            }
        } else {
            world.lightBeamActive = false
            world.lightBeamTimerSec = 0f
        }
    }

    fun ringPendulumBell(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer, impulse: Float) {
        world.bellResonance = 1f
        world.pendulumAngVel = (world.pendulumAngVel + impulse).coerceIn(-3.5f, 3.5f)
        world.entityPulse[TuriConstants.ENTITY_BELL] = 1f
        world.instinctLastFired[10] = 1f
        world.dopamineTonic = ProcessadorBioquimicaHomeostase.clamp01(world.dopamineTonic + 0.04f)
        world.emitAudioTrigger(TuriConstants.AUDIO_BELL_CHIME, abs(world.pendulumAngVel) / 3.5f, world.oxytocin)
        world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 0.5f)
        if (world.chronBellCooldownSec <= 0f) {
            world.chronBellCooldownSec = 75f
            chronicleBuffer.push(
                tick = world.totalTicks,
                epochMs = world.lastTickEpochMs,
                eventCode = TuriConstants.CHRON_BELL_RESONANCE,
                intensity = 0.7f,
                auxInt = world.lifecycleStage,
                auxFloat = world.dopamineTonic,
                tagMask = TuriConstants.TAG_ACOUSTIC or TuriConstants.TAG_CURIOSITY
            )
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

    private fun associateAuditoryCueOrganically(world: TuriWorldSoA, word: String): Float {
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
        if (slot == -1) slot = 7
        world.learnedCueWords[slot] = word
        world.learnedCueAffordance[slot] = affordance
        val boost = 0.08f + world.socialReward * 0.25f
        world.learnedCueLtwStrength[slot] = (world.learnedCueLtwStrength[slot] + boost).coerceIn(0f, 1f)
        world.lexicalVersion++

        val pvStart = world.lobeOffsets[TuriConstants.LOBE_PREVERBAL]
        val pvSize = TuriConstants.LOBE_SIZES[TuriConstants.LOBE_PREVERBAL]
        val hashIdx = abs(word.hashCode()) % pvSize
        world.neuronActivations[pvStart + hashIdx] = 1f
        return world.learnedCueLtwStrength[slot]
    }
}

/**
 * ProcessadorBioquimicaHomeostase:
 * Implements Doc 4 Section 3A operational parameters:
 * - ATP decay: 0.00018/s awake, 0.00007/s sleep, 2.2x intense motor
 * - Pellet +0.28 Glucose converted gradually over 120s
 * - ATP < 0.12 for >300s deducts structuralIntegrity at 0.002/min
 * - Pain Circuit-Breaker (thetaBreaker [0.82..0.94]): continuous Cortisol > thetaBreaker for 15s
 * - Recovery requires Glucose > 0.45, Cortisol < 0.40, and 15 min (900s) calm accumulation
 * - Finite aging lifecycle (Neonate -> Juvenile -> Adult -> Senescent -> Memorial)
 */
object ProcessadorBioquimicaHomeostase {

    fun process(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer, dt: Float) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) {
            world.iecAlertLevel = TuriConstants.IEC_NOMINAL
            return
        }

        // Decay chronicle cooldowns
        world.chronAtpCooldownSec = max(0f, world.chronAtpCooldownSec - dt)
        world.chronCortisolCooldownSec = max(0f, world.chronCortisolCooldownSec - dt)
        world.chronLpCooldownSec = max(0f, world.chronLpCooldownSec - dt)
        world.chronMusicCooldownSec = max(0f, world.chronMusicCooldownSec - dt)
        world.chronThermalCooldownSec = max(0f, world.chronThermalCooldownSec - dt)
        world.chronOverfeedCooldownSec = max(0f, world.chronOverfeedCooldownSec - dt)
        world.chronLeverCooldownSec = max(0f, world.chronLeverCooldownSec - dt)
        world.chronBellCooldownSec = max(0f, world.chronBellCooldownSec - dt)

        world.totalAgeMinutes += (dt / 60.0)
        world.circadianPhase = ((world.totalAgeMinutes % 1440.0) / 1440.0).toFloat()
        world.prevDriveDiscomfortD = world.driveDiscomfortD

        // Micro-season gentle environmental progression (modulated by genetic temperament)
        world.microSeasonTimerSec += dt
        val seasonDuration = 180f + world.betaCuriosity * 140f
        if (world.microSeasonTimerSec >= seasonDuration) {
            world.microSeasonTimerSec = 0f
            world.microSeasonPhase = (world.microSeasonPhase + 1) % 4
        }

        // 1. Exact Doc 4 Section 3A Metabolic Energy Dynamics
        val speedSq = world.velX[0] * world.velX[0] + world.velY[0] * world.velY[0]
        val speed = sqrt(speedSq)
        val baseDecay = if (world.isSleeping || world.isCatatonic || world.isEstivating) {
            0.00007f
        } else {
            0.00018f
        }
        val motorMultiplier = if (speed > 0.22f) 2.2f else (1f + speed * 3.5f)
        val atpBurn = baseDecay * motorMultiplier * dt

        // Gradual 120s digestion of ingested pellets (+0.28 Glucose total per pellet)
        if (world.pelletDigestionRemainingSec > 0f && world.pelletGlucosePending > 0f) {
            val stepSec = min(dt, world.pelletDigestionRemainingSec)
            val released = world.pelletGlucosePending * (stepSec / world.pelletDigestionRemainingSec)
            world.pelletGlucosePending = max(0f, world.pelletGlucosePending - released)
            world.pelletDigestionRemainingSec = max(0f, world.pelletDigestionRemainingSec - stepSec)
            world.glucose = clamp01(world.glucose + released)
        }

        // Convert Glucose -> ATP smoothly
        val conversionRate = if (world.glucose > 0.04f && world.atp < 0.96f) {
            min(world.glucose, 0.0032f * dt)
        } else {
            0f
        }
        world.glucose = clamp01(world.glucose - conversionRate * 1.05f)
        val sleepRecovery = if (world.isSleeping) 0.0038f * dt else 0f
        world.atp = clamp01(world.atp + conversionRate * 1.45f + sleepRecovery - atpBurn)

        // Overfeeding aversion past H*
        val excessGlucose = max(0f, world.glucose - (world.setpointsHStar[1] + 0.22f))
        world.overfeedDiscomfort = clamp01(excessGlucose * 2.4f)
        if (world.overfeedDiscomfort > 0.18f) {
            world.pain = clamp01(world.pain + world.overfeedDiscomfort * 0.035f * dt)
            world.instinctLastFired[1] = 1f
            if (world.overfeedDiscomfort > 0.45f && world.chronOverfeedCooldownSec <= 0f) {
                world.chronOverfeedCooldownSec = 180f
                chronicleBuffer.push(
                    tick = world.totalTicks,
                    epochMs = world.lastTickEpochMs,
                    eventCode = TuriConstants.CHRON_OVERFEED_AVERSION,
                    intensity = world.overfeedDiscomfort,
                    auxInt = world.lifecycleStage,
                    auxFloat = world.glucose,
                    tagMask = TuriConstants.TAG_METABOLIC
                )
            }
        }

        // Severe ATP starvation: ATP < 0.12 for >300s erodes structural_integrity at 0.002/min
        if (world.atp < 0.12f) {
            world.lowAtpDurationSec += dt
            val deficit = (0.12f - world.atp) * 2.5f
            world.pain = clamp01(world.pain + deficit * 0.045f * dt)
            world.cortisol = clamp01(world.cortisol + deficit * 0.040f * dt)
            world.instinctLastFired[15] = 1f
            if (world.lowAtpDurationSec > 300f) {
                world.structuralIntegrity = clamp01(world.structuralIntegrity - (0.002f / 60f) * dt)
            }
            if (world.chronAtpCooldownSec <= 0f) {
                world.chronAtpCooldownSec = 240f
                chronicleBuffer.push(
                    tick = world.totalTicks,
                    epochMs = world.lastTickEpochMs,
                    eventCode = TuriConstants.CHRON_ATP_LOW_BREACH,
                    intensity = 1f - world.atp,
                    auxInt = world.lifecycleStage,
                    auxFloat = world.atp,
                    tagMask = TuriConstants.TAG_METABOLIC
                )
            }
        } else {
            world.lowAtpDurationSec = max(0f, world.lowAtpDurationSec - dt * 2f)
        }

        // Natural finite aging across lifespanDaysTarget (90..140 days)
        val totalLifespanSec = world.lifespanDaysTarget * 86400f
        world.structuralIntegrity = clamp01(world.structuralIntegrity - (dt / totalLifespanSec) * 0.65f)

        // 2. Emotional & Endocrine Dynamics
        val hasPresence = world.presenceMode != TuriConstants.PRESENCE_NONE || world.musicActive
        val lonelinessGain = if (!hasPresence && !world.isSleeping) {
            (0.0018f + world.scarCount * 0.0003f) * dt
        } else {
            -0.0038f * dt
        }
        world.loneliness = clamp01(world.loneliness + lonelinessGain)
        if (world.loneliness > 0.65f) {
            world.cortisol = clamp01(world.cortisol + (world.loneliness - 0.65f) * 0.022f * dt)
            world.instinctLastFired[7] = 1f
        }

        val calmFactor = if (world.isSleeping) 2.2f else 1.0f
        world.adrenaline = clamp01(world.adrenaline - 0.020f * calmFactor * dt)
        world.pain = clamp01(world.pain - 0.015f * calmFactor * dt)
        val cortisolRelax = (0.007f + world.oxytocin * 0.011f) * calmFactor * dt
        world.cortisol = clamp01(world.cortisol - cortisolRelax + world.pain * 0.024f * dt)
        world.oxytocin = clamp01(world.oxytocin - 0.0020f * dt)
        world.dopamineTonic = clamp01(
            world.dopamineTonic + (world.learningProgressLP * 0.08f - 0.004f) * dt
        )

        if (world.cortisol > 0.68f && world.chronCortisolCooldownSec <= 0f) {
            world.chronCortisolCooldownSec = 180f
            chronicleBuffer.push(
                tick = world.totalTicks,
                epochMs = world.lastTickEpochMs,
                eventCode = TuriConstants.CHRON_CORTISOL_SPIKE,
                intensity = world.cortisol,
                auxInt = world.lifecycleStage,
                auxFloat = world.driveDiscomfortD,
                tagMask = TuriConstants.TAG_TRAUMA
            )
        }

        // Circadian Melatonin
        val darkBoost = if (world.ambientLux < 25f) 0.0032f else -0.0014f
        val fatigueBoost = if (world.atp < 0.42f) 0.0028f else 0f
        val sleepClear = if (world.isSleeping) -0.0075f else 0f
        world.melatonin = clamp01(world.melatonin + (darkBoost + fatigueBoost + sleepClear) * dt)

        val seasonWarmthBias = if (world.microSeasonPhase == TuriConstants.SEASON_WARM_DRIFT) 0.05f else 0f
        val targetWarmth = (if (world.isCharging) 0.62f else 0.50f) + seasonWarmthBias
        world.warmth = clamp01(world.warmth + (targetWarmth - world.warmth) * 0.04f * dt)

        // 3. Homeostatic Drive Discomfort D(H_t) = sum(w_i * |h_i - h_i*|^1.5)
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

        // 4. Update 16-Neuron Drive Lobe
        world.driveNeurons[0] = clamp01(1f - world.atp)
        world.driveNeurons[1] = world.pain
        world.driveNeurons[2] = clamp01((world.warmth - 0.65f) * 3f)
        world.driveNeurons[3] = clamp01((0.40f - world.warmth) * 3f)
        world.driveNeurons[4] = clamp01(world.adrenaline * 0.6f + world.cortisol * 0.5f)
        world.driveNeurons[5] = clamp01(world.melatonin * 0.7f + (1f - world.atp) * 0.4f)
        world.driveNeurons[6] = world.loneliness
        world.driveNeurons[7] = clamp01(world.dopamineTonic * 0.6f + world.learningProgressLP * 1.5f)
        world.driveNeurons[8] = world.overfeedDiscomfort
        world.driveNeurons[9] = world.adrenaline
        world.driveNeurons[10] = clamp01(world.oxytocin * 0.7f + world.loneliness * 0.4f)
        world.driveNeurons[11] = clamp01(1f - world.melatonin)
        world.driveNeurons[12] = clamp01(1f - world.cortisol)

        // 5. Pain Circuit-Breaker (Doc 4 Section 3A: Cortisol > thetaBreaker for 15s continuous)
        if (!world.isCatatonic) {
            if (world.cortisol > world.thetaBreaker) {
                world.highCortisolContinuousSec += dt
                if (world.highCortisolContinuousSec >= 15f) {
                    world.highCortisolContinuousSec = 0f
                    triggerCatatonicBreaker(world, chronicleBuffer, isOfflineAbandonment = false)
                }
            } else {
                world.highCortisolContinuousSec = max(0f, world.highCortisolContinuousSec - dt * 0.5f)
            }
        } else {
            world.isSleeping = false
            world.instinctLastFired[16] = 1f
            // Doc 4 recovery: Glucose > 0.45, Cortisol < 0.40, and 15 min (900s) calm presence
            if (world.glucose > 0.45f && world.cortisol < 0.40f) {
                val presenceBoost = if (hasPresence) 1.5f else 1.0f
                world.catatoniaCalmRecoverySec += dt * presenceBoost
                if (world.catatoniaCalmRecoverySec >= 900f) {
                    world.isCatatonic = false
                    world.catatoniaCalmRecoverySec = 0f
                    chronicleBuffer.push(
                        tick = world.totalTicks,
                        epochMs = world.lastTickEpochMs,
                        eventCode = TuriConstants.CHRON_CATATONIA_RECOVERED,
                        intensity = world.oxytocin,
                        auxInt = world.scarCount,
                        auxFloat = world.structuralIntegrity,
                        tagMask = TuriConstants.TAG_TRAUMA or TuriConstants.TAG_PRESENCE
                    )
                }
            }
        }

        // 6. Lifecycle Stage Transitions & IEC 60601-1-8 Alert Evaluation
        updateLifecycleStage(world, chronicleBuffer)
        world.iecAlertLevel = when {
            world.isCatatonic || world.atp < 0.12f || world.cortisol > world.thetaBreaker || world.thermalHeadroom >= 1.0f ->
                TuriConstants.IEC_RED
            world.atp < 0.30f || world.cortisol > 0.58f || world.loneliness > 0.70f || world.thermalHeadroom >= 0.92f ->
                TuriConstants.IEC_AMBER
            else -> TuriConstants.IEC_NOMINAL
        }

        // 7. Rolling Personal Baseline Sampling (every 10s, zero allocation insertion sort)
        world.baselineSampleAccumulatorSec += dt
        if (world.baselineSampleAccumulatorSec >= 10f) {
            world.baselineSampleAccumulatorSec = 0f
            recordPersonalBaselineSample(world)
        }

        for (i in 0 until TuriConstants.INSTINCT_COUNT) {
            world.instinctLastFired[i] = max(0f, world.instinctLastFired[i] - dt * 0.45f)
        }
    }

    private fun updateLifecycleStage(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer) {
        val ageDays = world.totalAgeMinutes / 1440.0
        val nextStage = when {
            world.structuralIntegrity <= 0.001f -> TuriConstants.STAGE_MEMORIAL
            world.structuralIntegrity <= 0.25f || ageDays >= (world.lifespanDaysTarget * 0.78) ->
                TuriConstants.STAGE_SENESCENT
            ageDays >= 14.0 || world.sleepCyclesCompleted >= 6 -> TuriConstants.STAGE_ADULT
            ageDays >= 3.0 || world.sleepCyclesCompleted >= 2 -> TuriConstants.STAGE_JUVENILE
            else -> TuriConstants.STAGE_NEONATE
        }
        if (nextStage > world.lifecycleStage) {
            world.lifecycleStage = nextStage
            val code = if (nextStage == TuriConstants.STAGE_MEMORIAL) {
                TuriConstants.CHRON_MEMORIAL_TRANSITION
            } else {
                TuriConstants.CHRON_STAGE_TRANSITION
            }
            chronicleBuffer.push(
                tick = world.totalTicks,
                epochMs = world.lastTickEpochMs,
                eventCode = code,
                intensity = world.structuralIntegrity,
                auxInt = nextStage,
                auxFloat = ageDays.toFloat(),
                tagMask = TuriConstants.TAG_PLASTICITY or TuriConstants.TAG_METABOLIC
            )
        }
    }

    private fun recordPersonalBaselineSample(world: TuriWorldSoA) {
        val c = world.baselineSampleCursor
        world.baselineSampleRing[0 * 64 + c] = world.atp
        world.baselineSampleRing[1 * 64 + c] = world.cortisol
        world.baselineSampleRing[2 * 64 + c] = world.oxytocin
        world.baselineSampleRing[3 * 64 + c] = clamp01((world.learningProgressLP + 0.4f) / 1.25f)
        world.baselineSampleRing[4 * 64 + c] = world.loneliness

        world.baselineSampleCursor = (c + 1) % 64
        if (world.baselineSampleCount < 64) world.baselineSampleCount++
        val n = world.baselineSampleCount
        if (n < 4) return

        for (b in 0 until TuriConstants.BASELINE_BIOMARKER_COUNT) {
            val base = b * 64
            for (i in 0 until n) {
                world.baselineSortScratch[i] = world.baselineSampleRing[base + i]
            }
            // In-place insertion sort on small N <= 64 (zero allocation!)
            for (i in 1 until n) {
                val key = world.baselineSortScratch[i]
                var j = i - 1
                while (j >= 0 && world.baselineSortScratch[j] > key) {
                    world.baselineSortScratch[j + 1] = world.baselineSortScratch[j]
                    j--
                }
                world.baselineSortScratch[j + 1] = key
            }
            world.baselineP25[b] = world.baselineSortScratch[(n * 25) / 100]
            world.baselineP50[b] = world.baselineSortScratch[(n * 50) / 100]
            world.baselineP75[b] = world.baselineSortScratch[((n * 75) / 100).coerceAtMost(n - 1)]
        }
    }

    fun triggerCatatonicBreaker(
        world: TuriWorldSoA,
        chronicleBuffer: ChronicleEventBuffer?,
        isOfflineAbandonment: Boolean
    ) {
        world.isCatatonic = true
        world.catatoniaCalmRecoverySec = 0f
        world.breakerTriggerCount++
        world.scarCount++
        world.scarMask = world.scarMask or (1 shl ((world.scarCount - 1) % 16))
        // Doc 4 Section 3A: structural_integrity reduced by 0.06
        world.structuralIntegrity = clamp01(world.structuralIntegrity - 0.06f)

        // Shift up to 2 instincts permanently by ±0.08
        val primaryTarget = when (world.scarCount % 3) {
            1 -> 6  // VIGILANCIA_AGITACAO (+0.08)
            2 -> 7  // CHAMADO_SOLIDAO (+0.08)
            else -> 4 // ATRACAO_CALOR_TOQUE (-0.08 guardedness)
        }
        val secondaryTarget = if (isOfflineAbandonment) 16 else 3 // CONGELAR_SOB_MEDO or EXPLORAR_NOVIDADE
        val shift1 = if (primaryTarget == 4) -0.08f else 0.08f
        val shift2 = if (secondaryTarget == 3) -0.08f else 0.08f

        world.instinctScarShifts[primaryTarget] = (world.instinctScarShifts[primaryTarget] + shift1).coerceIn(-0.35f, 0.45f)
        world.instinctWeights[primaryTarget] = clamp01(world.instinctWeights[primaryTarget] + shift1)

        world.instinctScarShifts[secondaryTarget] = (world.instinctScarShifts[secondaryTarget] + shift2).coerceIn(-0.35f, 0.45f)
        world.instinctWeights[secondaryTarget] = clamp01(world.instinctWeights[secondaryTarget] + shift2)

        world.emitHapticTrigger(TuriConstants.HAPTIC_BREAKER_DOUBLE, 0.7f)
        world.emitAudioTrigger(TuriConstants.AUDIO_BREAKER_SIGH, world.cortisol, 0.8f)

        chronicleBuffer?.push(
            tick = world.totalTicks,
            epochMs = world.lastTickEpochMs,
            eventCode = TuriConstants.CHRON_BREAKER_SCAR,
            intensity = world.cortisol,
            auxInt = primaryTarget,
            auxFloat = shift1,
            tagMask = TuriConstants.TAG_TRAUMA or TuriConstants.TAG_PLASTICITY
        )
    }

    fun clamp01(v: Float): Float {
        if (v.isNaN() || v.isInfinite()) return 0.5f
        return v.coerceIn(0f, 1f)
    }
}
