package com.example.ecs

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * ProcessadorFisicaParque (15 Hz Fixed Timestep):
 * Handles 2D locomotion, 4 Playground Archetypes (Elastic Sphere, Harmonic Suspended Pendulum-Bell,
 * Photosensitive Lever + warm light beam, Micro-Seasons), food ingestion (+0.28 Glucose over 120s),
 * and surface friction (Ice vs Moss) purely in-place on SoA arrays.
 */
object ProcessadorFisicaParque {

    fun process(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer, dt: Float) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) return

        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            world.prevPosX[i] = world.posX[i]
            world.prevPosY[i] = world.posY[i]
            world.entityPulse[i] = max(0f, world.entityPulse[i] - dt * 1.6f)
        }
        world.bellResonance = max(0f, world.bellResonance - dt * 0.85f)

        // Archetype 2: Damped harmonic oscillator for Suspended Pendulum-Bell
        val pendulumAccel = -7.5f * sin(world.pendulumAngle) - 0.95f * world.pendulumAngVel
        world.pendulumAngVel += pendulumAccel * dt
        world.pendulumAngle = (world.pendulumAngle + world.pendulumAngVel * dt).coerceIn(-0.95f, 0.95f)
        world.posX[TuriConstants.ENTITY_BELL] = 0.80f + sin(world.pendulumAngle) * 0.085f
        world.posY[TuriConstants.ENTITY_BELL] = 0.14f + cos(world.pendulumAngle) * 0.115f

        // Archetype 3: Warm Light Beam decay from Photosensitive Lever
        if (world.lightBeamActive) {
            world.lightBeamTimerSec -= dt
            if (world.lightBeamTimerSec <= 0f) {
                world.lightBeamActive = false
                world.leverState = 0f
            }
        }

        // 1. Autonomous motor drive with puppetry micro-pause ("pause -> breathe -> move")
        if (!world.isSleeping && !world.isCatatonic && !world.isEstivating) {
            if (world.puppetryPauseSec > 0f) {
                world.puppetryPauseSec = max(0f, world.puppetryPauseSec - dt)
            } else {
                val targetId = world.attentionTargetEntity
                val senescenceFactor = if (world.lifecycleStage == TuriConstants.STAGE_SENESCENT) 0.65f else 1.0f
                val thermalFactor = if (world.thermalHeadroom >= 0.95f) 0.55f else 1.0f
                if (targetId in 1 until TuriConstants.MAX_ENTITIES && world.entityActive[targetId]) {
                    val dx = world.posX[targetId] - world.posX[0]
                    val dy = world.posY[targetId] - world.posY[0]
                    val dist = sqrt(dx * dx + dy * dy) + 0.0001f
                    val motorGain = (0.30f + world.lobeMeanActivity[TuriConstants.LOBE_MOTOR] * 0.42f) *
                        (0.45f + world.atp * 0.55f) * senescenceFactor * thermalFactor
                    if (dist > 0.055f) {
                        world.velX[0] += (dx / dist) * motorGain * dt
                        world.velY[0] += (dy / dist) * motorGain * dt
                    }
                } else if (world.activePolicy == TuriConstants.POLICY_SEEK_PRESENCE || world.lightBeamActive) {
                    val tx = if (world.lightBeamActive) world.lightBeamX else 0.50f
                    val ty = if (world.lightBeamActive) world.lightBeamY else 0.46f
                    world.velX[0] += (tx - world.posX[0]) * 0.30f * senescenceFactor * dt
                    world.velY[0] += (ty - world.posY[0]) * 0.30f * senescenceFactor * dt
                }
            }
        }

        // 2. Integrate velocities & surface friction
        val condensationSlip = if (world.microSeasonPhase == TuriConstants.SEASON_CONDENSATION) 0.65f else 1.0f
        val damping = (1f - world.surfaceFriction * condensationSlip * 4.5f * dt).coerceIn(0.65f, 0.992f)
        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            if (!world.entityActive[i]) continue
            if (world.mass[i] > 50f) {
                world.velX[i] = 0f
                world.velY[i] = 0f
                continue
            }
            if (i == 0 && (world.isSleeping || world.isCatatonic || world.isEstivating)) {
                world.velX[0] *= 0.80f
                world.velY[0] *= 0.80f
            } else {
                world.velX[i] *= damping
                world.velY[i] *= damping
            }

            val maxSpeed = if (world.isIceSurface) 0.82f else 0.54f
            world.velX[i] = world.velX[i].coerceIn(-maxSpeed, maxSpeed)
            world.velY[i] = world.velY[i].coerceIn(-maxSpeed, maxSpeed)

            var nx = world.posX[i] + world.velX[i] * dt
            var ny = world.posY[i] + world.velY[i] * dt
            val r = world.radius[i]

            if (nx < r + 0.04f) {
                nx = r + 0.04f
                world.velX[i] = abs(world.velX[i]) * 0.78f
            } else if (nx > 0.96f - r) {
                nx = 0.96f - r
                world.velX[i] = -abs(world.velX[i]) * 0.78f
            }
            if (ny < r + 0.08f) {
                ny = r + 0.08f
                world.velY[i] = abs(world.velY[i]) * 0.78f
            } else if (ny > 0.92f - r) {
                ny = 0.92f - r
                world.velY[i] = -abs(world.velY[i]) * 0.78f
            }

            world.posX[i] = nx
            world.posY[i] = ny
        }

        // 3. Pairwise Elastic Collisions & Affordance Interactions
        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            if (!world.entityActive[i]) continue
            for (j in i + 1 until TuriConstants.MAX_ENTITIES) {
                if (!world.entityActive[j]) continue
                val dx = world.posX[j] - world.posX[i]
                val dy = world.posY[j] - world.posY[i]
                val minDist = world.radius[i] + world.radius[j]
                val distSq = dx * dx + dy * dy
                if (distSq < minDist * minDist && distSq > 0.000001f) {
                    val dist = sqrt(distSq)
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = minDist - dist

                    if (i == TuriConstants.ENTITY_TURI) {
                        handleTuriContact(world, chronicleBuffer, j)
                        if (!world.entityActive[j]) continue
                    }

                    val invMi = if (world.mass[i] > 50f) 0f else 1f / world.mass[i]
                    val invMj = if (world.mass[j] > 50f) 0f else 1f / world.mass[j]
                    val invSum = invMi + invMj
                    if (invSum > 0f) {
                        world.posX[i] = (world.posX[i] - nx * overlap * (invMi / invSum)).coerceIn(0.06f, 0.94f)
                        world.posY[i] = (world.posY[i] - ny * overlap * (invMi / invSum)).coerceIn(0.08f, 0.92f)
                        world.posX[j] = (world.posX[j] + nx * overlap * (invMj / invSum)).coerceIn(0.06f, 0.94f)
                        world.posY[j] = (world.posY[j] + ny * overlap * (invMj / invSum)).coerceIn(0.08f, 0.92f)

                        val rvx = world.velX[j] - world.velX[i]
                        val rvy = world.velY[j] - world.velY[i]
                        val velAlongNormal = rvx * nx + rvy * ny
                        if (velAlongNormal < 0f) {
                            val restitution = 0.82f
                            val impulse = -(1f + restitution) * velAlongNormal / invSum
                            world.velX[i] -= impulse * invMi * nx
                            world.velY[i] -= impulse * invMi * ny
                            world.velX[j] += impulse * invMj * nx
                            world.velY[j] += impulse * invMj * ny
                        }
                    }
                }
            }
        }
    }

    private fun handleTuriContact(
        world: TuriWorldSoA,
        chronicleBuffer: ChronicleEventBuffer,
        otherId: Int
    ) {
        if (world.isCatatonic || world.isEstivating) return
        when (world.entityAffordance[otherId]) {
            TuriConstants.AFFORDANCE_EDIBLE -> {
                world.entityActive[otherId] = false
                // Doc 4 Section 3A: +0.28 Glucose digested gradually over 120s
                world.pelletGlucosePending = (world.pelletGlucosePending + world.entityEnergy[otherId]).coerceAtMost(0.85f)
                world.pelletDigestionRemainingSec = 120f
                world.entityPulse[0] = 1f
                world.instinctLastFired[0] = 1f
                world.policyPredictionErrors[TuriConstants.POLICY_FORAGE_EAT] *= 0.86f
                world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 0.5f)
            }

            TuriConstants.AFFORDANCE_BOUNCY_TOY -> {
                world.entityPulse[otherId] = 1f
                world.instinctLastFired[8] = 1f
                world.velX[otherId] += world.velX[0] * 1.15f
                world.velY[otherId] += world.velY[0] * 1.15f
                world.policyPredictionErrors[TuriConstants.POLICY_PLAY_BALL] =
                    max(0.04f, world.policyPredictionErrors[TuriConstants.POLICY_PLAY_BALL] * 0.92f)
                world.emitAudioTrigger(TuriConstants.AUDIO_BALL_THUD, 0.5f, 0.5f)
                world.emitHapticTrigger(TuriConstants.HAPTIC_COLLISION_THUD, 0.5f)
            }

            TuriConstants.AFFORDANCE_MECHANICAL_LEVER -> {
                if (world.entityPulse[otherId] < 0.2f) {
                    ProcessadorTransducaoMarkov.toggleLeverLightBeam(world, chronicleBuffer)
                    world.policyPredictionErrors[TuriConstants.POLICY_PULL_LEVER] =
                        max(0.05f, world.policyPredictionErrors[TuriConstants.POLICY_PULL_LEVER] * 0.90f)
                }
            }

            TuriConstants.AFFORDANCE_RESONANT_BELL -> {
                if (world.bellResonance < 0.35f) {
                    ProcessadorTransducaoMarkov.ringPendulumBell(world, chronicleBuffer, 1.35f)
                    world.policyPredictionErrors[TuriConstants.POLICY_RING_BELL] =
                        max(0.05f, world.policyPredictionErrors[TuriConstants.POLICY_RING_BELL] * 0.91f)
                }
            }
        }
    }
}

/**
 * ProcessadorMorfologiaCinematica (15 Hz In-Place):
 * Procedural biology kinematics (Doc 2 & Doc 4):
 * - 2-block spherical core (head + torso distance constraint)
 * - 6-segment spine with distance + ±38° angular constraint
 * - 4 sensory filaments driven by 2nd-order spring-damper ODE (f, zeta, r modulated by Laban/Russell affect)
 * - 6-layer LOVOT expressive eyes (pupil dilation, ~190ms spontaneous blinks, gaze target, breath phase)
 */
object ProcessadorMorfologiaCinematica {

    fun process(world: TuriWorldSoA, dt: Float) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) return

        val stageScale = when (world.lifecycleStage) {
            TuriConstants.STAGE_NEONATE -> 0.80f
            TuriConstants.STAGE_JUVENILE -> 0.92f
            TuriConstants.STAGE_ADULT -> 1.00f
            else -> 0.96f
        }

        // 1. Breath cycle modulated by sleep / arousal / estivation
        val breathRate = when {
            world.isCatatonic -> 0.65f
            world.isEstivating || world.isSleeping -> 0.95f
            else -> 1.55f + world.adrenaline * 2.1f + world.cortisol * 0.8f
        }
        world.breathPhase = (world.breathPhase + dt * breathRate) % (2f * PI.toFloat())

        // 2. 2-Block Spherical Core (Head leads Torso with distance constraint)
        val anchorX = world.posX[0]
        val anchorY = world.posY[0]
        val vx = world.velX[0]
        val vy = world.velY[0]
        val speed = sqrt(vx * vx + vy * vy)

        val targetHeadAngle = if (speed > 0.025f) {
            atan2(vy, vx)
        } else {
            atan2(world.gazeTargetY - world.headY, world.gazeTargetX - world.headX)
        }
        val angleDelta = wrapAngle(targetHeadAngle - world.headAngle)
        val turnRate = if (world.isCatatonic || world.isSleeping) 1.5f else (4.5f + world.adrenaline * 4.0f)
        world.headAngle = wrapAngle(world.headAngle + angleDelta * min(1f, dt * turnRate))

        // Head sits slightly forward along velocity / facing direction
        val headLeadDist = (if (world.isCatatonic) 0.014f else 0.028f) * stageScale
        world.headX += (anchorX + cos(world.headAngle) * headLeadDist - world.headX) * min(1f, dt * 10f)
        world.headY += (anchorY + sin(world.headAngle) * headLeadDist - world.headY) * min(1f, dt * 10f)

        // Torso follows head under strict distance constraint
        val coreSpacing = (if (world.isCatatonic) 0.028f else 0.056f) * stageScale
        val tdx = world.torsoX - world.headX
        val tdy = world.torsoY - world.headY
        val tDist = sqrt(tdx * tdx + tdy * tdy).coerceAtLeast(0.0001f)
        val tx = world.headX + (tdx / tDist) * coreSpacing
        val ty = world.headY + (tdy / tDist) * coreSpacing
        world.torsoX = tx.coerceIn(0.06f, 0.94f)
        world.torsoY = ty.coerceIn(0.08f, 0.92f)

        // 3. 6-Segment Spine with Distance + Angular Constraint (±38 deg = 0.66 rad)
        val segLen = 0.024f * stageScale
        val maxBend = 0.66f
        var prevX = world.torsoX
        var prevY = world.torsoY
        var prevAngle = atan2(world.torsoY - world.headY, world.torsoX - world.headX)

        for (i in 0 until TuriConstants.SPINE_SEGMENTS) {
            // Subtle natural swimming/breathing sway when awake or in fetal curl when catatonic
            val sway = if (world.isCatatonic) {
                0.42f
            } else {
                sin(world.breathPhase * 1.2f - i * 0.65f) * (0.06f + speed * 0.35f)
            }
            val dx = world.spineX[i] - prevX
            val dy = world.spineY[i] - prevY
            var segAngle = atan2(dy, dx) + sway * dt * 2.5f
            val relAngle = wrapAngle(segAngle - prevAngle).coerceIn(-maxBend, maxBend)
            segAngle = prevAngle + relAngle

            val nx = (prevX + cos(segAngle) * segLen).coerceIn(0.04f, 0.96f)
            val ny = (prevY + sin(segAngle) * segLen).coerceIn(0.06f, 0.94f)
            world.spineX[i] = nx
            world.spineY[i] = ny

            prevX = nx
            prevY = ny
            prevAngle = segAngle
        }

        // 4. 4 Sensory Filaments with 2nd-Order Spring-Damper Dynamics (f, zeta, r)
        // High adrenaline -> crisp fast snap; high oxytocin -> soft liquid trail; low ATP -> heavy droop
        val freqF = (1.6f + world.adrenaline * 2.8f + world.learningProgressLP * 1.2f)
            .coerceIn(1.0f, 5.2f) * (0.55f + world.atp * 0.45f)
        val zeta = (0.42f + (1f - world.oxytocin) * 0.25f + (if (world.isSleeping) 0.45f else 0f))
            .coerceIn(0.32f, 1.15f)
        val omega = 2f * PI.toFloat() * freqF
        val k1 = 2f * zeta * omega
        val k2 = omega * omega

        val perpX = -sin(world.headAngle)
        val perpY = cos(world.headAngle)
        val backX = -cos(world.headAngle)
        val backY = -sin(world.headAngle)

        for (f in 0 until TuriConstants.FILAMENT_COUNT) {
            val side = if (f % 2 == 0) -1f else 1f
            val pairRow = f / 2 // 0 = anterior gills, 1 = posterior fins
            val spread = (0.072f + pairRow * 0.018f) * stageScale * (if (world.isCatatonic) 0.55f else 1f)
            val backOffset = (0.015f + pairRow * 0.045f) * stageScale
            val wave = sin(world.breathPhase + f * 1.4f) * 0.014f

            val targetX = world.headX + perpX * (side * spread) + backX * backOffset + perpX * wave
            val targetY = world.headY + perpY * (side * spread) + backY * backOffset + perpY * wave

            val ax = k2 * (targetX - world.filamentTipsX[f]) - k1 * world.filamentVelX[f]
            val ay = k2 * (targetY - world.filamentTipsY[f]) - k1 * world.filamentVelY[f]
            world.filamentVelX[f] = (world.filamentVelX[f] + ax * dt).coerceIn(-2.5f, 2.5f)
            world.filamentVelY[f] = (world.filamentVelY[f] + ay * dt).coerceIn(-2.5f, 2.5f)
            world.filamentTipsX[f] = (world.filamentTipsX[f] + world.filamentVelX[f] * dt).coerceIn(0.02f, 0.98f)
            world.filamentTipsY[f] = (world.filamentTipsY[f] + world.filamentVelY[f] * dt).coerceIn(0.04f, 0.96f)
        }

        // 5. 6-Layer Expressive Eyes (Pupil Dilation, ~190ms Spontaneous Blink, Gaze)
        val targetPupil = (0.36f + world.adrenaline * 0.34f + world.currentPredictionError * 0.26f + world.oxytocin * 0.12f)
            .coerceIn(0.24f, 0.94f)
        world.pupilDilation += (targetPupil - world.pupilDilation) * min(1f, dt * 6f)

        // Gaze follows active attention target smoothly
        val targetEntity = world.attentionTargetEntity
        if (targetEntity in 1 until TuriConstants.MAX_ENTITIES && world.entityActive[targetEntity]) {
            world.gazeTargetX += (world.posX[targetEntity] - world.gazeTargetX) * min(1f, dt * 4f)
            world.gazeTargetY += (world.posY[targetEntity] - world.gazeTargetY) * min(1f, dt * 4f)
        }

        // Spontaneous blink cadence (~190ms duration), modulated by DopamineTonic + LP(t)
        if (world.isSleeping || world.isCatatonic || world.isEstivating) {
            world.eyelidOpenness += (0.05f - world.eyelidOpenness) * min(1f, dt * 5f)
        } else {
            world.blinkTimerSec -= dt
            if (world.blinkTimerSec <= 0f && world.blinkActiveSec <= 0f) {
                world.blinkActiveSec = 0.19f
                val interval = (3.8f - world.dopamineTonic * 1.4f - max(0f, world.learningProgressLP) * 1.2f)
                    .coerceIn(1.6f, 5.2f)
                world.blinkTimerSec = interval
            }
            if (world.blinkActiveSec > 0f) {
                world.blinkActiveSec = max(0f, world.blinkActiveSec - dt)
                val progress = world.blinkActiveSec / 0.19f
                val closeWave = sin(progress * PI.toFloat())
                world.eyelidOpenness = (1f - closeWave * 0.95f).coerceIn(0.05f, 1f)
            } else {
                val baseOpen = (0.98f - world.melatonin * 0.38f).coerceIn(0.45f, 1f)
                world.eyelidOpenness += (baseOpen - world.eyelidOpenness) * min(1f, dt * 8f)
            }
        }

        // Subtle head micro-tilt during curiosity / music listening
        val tiltTarget = when {
            world.musicActive -> sin(world.breathPhase * 0.9f) * 0.18f
            world.learningProgressLP > 0.08f -> 0.14f
            else -> 0f
        }
        world.headMicroTilt += (tiltTarget - world.headMicroTilt) * min(1f, dt * 3f)
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        val twoPi = (2.0 * PI).toFloat()
        val pi = PI.toFloat()
        while (r > pi) r -= twoPi
        while (r < -pi) r += twoPi
        return r
    }
}

/**
 * ProcessadorCerebroPlasticidade (15 Hz In-Place):
 * - Propagates activations through ~900 neurons & 10 lobes
 * - Applies Hebbian STW dual-weight plasticity with eligibility traces
 * - Consolidates STW -> LTW during Sleep + steps 8x8 Gray-Scott Turing dorsal pattern!
 * - Protects LTW during Catatonia (hardware synaptic fuse)
 */
object ProcessadorCerebroPlasticidade {

    fun process(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer, dt: Float) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) return

        // 1. Inject Drive Lobe & Emotional Lobe
        val driveOffset = world.lobeOffsets[TuriConstants.LOBE_DRIVES]
        for (d in 0 until TuriConstants.DRIVE_NEURON_COUNT) {
            world.neuronActivations[driveOffset + d] = world.driveNeurons[d]
        }

        val emoOffset = world.lobeOffsets[TuriConstants.LOBE_EMOTIONAL]
        val emoSize = TuriConstants.LOBE_SIZES[TuriConstants.LOBE_EMOTIONAL]
        for (i in 0 until emoSize) {
            val target = when (i % 4) {
                0 -> world.oxytocin
                1 -> world.cortisol
                2 -> world.dopamineTonic
                else -> world.adrenaline
            }
            world.neuronActivations[emoOffset + i] += (target - world.neuronActivations[emoOffset + i]) * 0.25f
        }

        // 2. Leaky neuron decay across 900 neurons
        val leakScale = if (world.isCatatonic) 2.2f else if (world.isSleeping) 1.4f else 1.0f
        for (n in 0 until TuriConstants.NEURON_COUNT) {
            val v = world.neuronActivations[n] * (1f - world.neuronLeakage[n] * leakScale * dt * 2.5f)
            world.neuronActivations[n] = v.coerceIn(0f, 1f)
        }

        // 3. Synaptic Propagation + Dual-Weight Plasticity (STW / LTW)
        val totalReward = (world.homeostaticReward * 0.65f + world.socialReward * 0.85f + world.learningProgressLP * 0.5f)
            .coerceIn(-1f, 1f)
        val stwLearningRate = if (world.isSleeping || world.isCatatonic || world.isEstivating) 0f else 0.045f * dt
        val consolAlpha = if (world.isSleeping) world.alphaConsol * 4.5f * dt else world.alphaConsol * 0.15f * dt

        for (s in 0 until TuriConstants.SYNAPSE_COUNT) {
            val pre = world.synapsePre[s]
            val post = world.synapsePost[s]
            val preAct = world.neuronActivations[pre]
            val stw = world.stwWeights[s]
            val ltw = world.ltwWeights[s]

            if (preAct > world.neuronThresholds[pre]) {
                val effWeight = stw * 0.72f + ltw * 0.28f
                val nextPost = world.neuronActivations[post] + preAct * effWeight * 0.18f
                world.neuronActivations[post] = nextPost.coerceIn(0f, 1f)
            }

            val postAct = world.neuronActivations[post]
            var trace = world.eligibilityTraces[s] * (1f - 0.55f * dt)
            if (preAct > 0.35f && postAct > 0.35f) {
                trace = min(1f, trace + preAct * postAct * 0.35f)
            }
            world.eligibilityTraces[s] = trace

            // Hardware synaptic fuse protects LTW during catatonia
            if (!world.isCatatonic) {
                if (stwLearningRate > 0f && trace > 0.02f) {
                    val deltaStw = stwLearningRate * trace * totalReward
                    world.stwWeights[s] = (stw + deltaStw).coerceIn(-1.2f, 1.2f)
                }
                val diff = world.stwWeights[s] - ltw
                world.ltwWeights[s] = (ltw + diff * consolAlpha).coerceIn(-1.0f, 1.0f)
                world.stwWeights[s] = (world.stwWeights[s] - diff * consolAlpha * 1.6f).coerceIn(-1.2f, 1.2f)
            }
        }

        // 4. Sleep Cycle Progression, Gray-Scott Turing Step & Wake-up
        if (world.isSleeping) {
            world.sleepDepth = min(1f, world.sleepDepth + dt * 0.12f)
            if (world.totalTicks % 6L == 0L) {
                stepGrayScottTuring(world)
            }
            if (!world.isEstivating && world.atp > 0.90f && world.melatonin < 0.14f && world.sleepDepth > 0.75f) {
                world.isSleeping = false
                world.sleepDepth = 0f
                world.sleepCyclesCompleted++
                chronicleBuffer.push(
                    tick = world.totalTicks,
                    epochMs = world.lastTickEpochMs,
                    eventCode = TuriConstants.CHRON_SLEEP_CONSOLIDATED,
                    intensity = world.atp,
                    auxInt = world.sleepCyclesCompleted,
                    auxFloat = world.alphaConsol,
                    tagMask = TuriConstants.TAG_PLASTICITY or TuriConstants.TAG_METABOLIC
                )
            }
        } else {
            world.sleepDepth = max(0f, world.sleepDepth - dt * 0.35f)
            if (!world.isCatatonic && world.melatonin > 0.82f && world.atp < 0.34f && world.cortisol < 0.55f) {
                world.isSleeping = true
                world.instinctLastFired[5] = 1f
            }
        }

        // 5. Update 10-Lobe Mean Activities (zero allocation)
        for (l in 0 until TuriConstants.LOBE_COUNT) {
            val start = world.lobeOffsets[l]
            val size = TuriConstants.LOBE_SIZES[l]
            var sum = 0f
            var i = start
            val end = start + size
            while (i < end) {
                sum += world.neuronActivations[i]
                i++
            }
            world.lobeMeanActivity[l] = sum / size
        }
    }

    /**
     * Reaction-Diffusion (Gray-Scott) 8x8 dorsal pattern stepped ONLY during sleep cycles.
     * Feed/Kill rates are subtly anchored to the organism's immutable genome (alphaConsol, betaCuriosity).
     */
    fun stepGrayScottTuring(world: TuriWorldSoA) {
        val dim = TuriConstants.TURING_GRID_DIM
        val feed = 0.036f + (world.betaCuriosity - 0.5f) * 0.012f
        val kill = 0.060f + (world.alphaConsol - 0.018f) * 0.40f
        val du = 0.16f
        val dv = 0.08f
        val dt = 0.85f

        for (y in 0 until dim) {
            val ym = (y + dim - 1) % dim
            val yp = (y + 1) % dim
            for (x in 0 until dim) {
                val xm = (x + dim - 1) % dim
                val xp = (x + 1) % dim
                val idx = y * dim + x
                val u = world.turingU[idx]
                val v = world.turingV[idx]
                val lapU = world.turingU[y * dim + xm] + world.turingU[y * dim + xp] +
                    world.turingU[ym * dim + x] + world.turingU[yp * dim + x] - 4f * u
                val lapV = world.turingV[y * dim + xm] + world.turingV[y * dim + xp] +
                    world.turingV[ym * dim + x] + world.turingV[yp * dim + x] - 4f * v
                val uvv = u * v * v
                world.turingScratchU[idx] = (u + (du * lapU - uvv + feed * (1f - u)) * dt).coerceIn(0f, 1f)
                world.turingScratchV[idx] = (v + (dv * lapV + uvv - (feed + kill) * v) * dt).coerceIn(0f, 1f)
            }
        }
        System.arraycopy(world.turingScratchU, 0, world.turingU, 0, TuriConstants.TURING_GRID_SIZE)
        System.arraycopy(world.turingScratchV, 0, world.turingV, 0, TuriConstants.TURING_GRID_SIZE)
    }

    /**
     * Zero-allocation aggregation of the 2,400 synapses into 10x10 lobe pairs,
     * selecting the top 25 salient tracts for the Circular Connectome Chord Diagram.
     */
    fun updateTopConnectomeTracts(world: TuriWorldSoA) {
        val cells = TuriConstants.LOBE_COUNT * TuriConstants.LOBE_COUNT
        for (c in 0 until cells) {
            world.lobeTractStw[c] = 0f
            world.lobeTractLtw[c] = 0f
            world.lobeTractCounts[c] = 0
        }
        for (s in 0 until TuriConstants.SYNAPSE_COUNT) {
            val preL = world.synapsePreLobe[s]
            val postL = world.synapsePostLobe[s]
            val cell = preL * TuriConstants.LOBE_COUNT + postL
            world.lobeTractStw[cell] += abs(world.stwWeights[s])
            world.lobeTractLtw[cell] += abs(world.ltwWeights[s])
            world.lobeTractCounts[cell]++
        }

        // Normalize averages
        for (c in 0 until cells) {
            val cnt = world.lobeTractCounts[c]
            if (cnt > 0) {
                world.lobeTractStw[c] /= cnt
                world.lobeTractLtw[c] /= cnt
            }
        }

        // Select top 25 tracts in-place without allocating any Pair or List
        for (k in 0 until TuriConstants.TOP_CONNECTOME_TRACTS) {
            var bestCell = -1
            var bestScore = -1f
            for (c in 0 until cells) {
                val preL = c / TuriConstants.LOBE_COUNT
                val postL = c % TuriConstants.LOBE_COUNT
                if (preL == postL || world.lobeTractCounts[c] == 0) continue
                val score = world.lobeTractLtw[c] * 0.65f + world.lobeTractStw[c] * 0.35f
                if (score > bestScore) {
                    bestScore = score
                    bestCell = c
                }
            }
            if (bestCell >= 0) {
                world.topTractPreLobe[k] = bestCell / TuriConstants.LOBE_COUNT
                world.topTractPostLobe[k] = bestCell % TuriConstants.LOBE_COUNT
                world.topTractStw[k] = world.lobeTractStw[bestCell]
                world.topTractLtw[k] = world.lobeTractLtw[bestCell]
                world.lobeTractCounts[bestCell] = 0 // mark consumed
            }
        }
    }
}

/**
 * ProcessadorInferenciaCuriosidade (3 Hz Cognitive Planner — decoupled from 15 Hz physics):
 * - Doc 4 Section 3A: 30s rolling LP(t) window (90 samples @ 3 Hz)
 * - betaCuriosity in [0.25..0.75] when ATP > 0.35; Pragmatic survival >= 90% when ATP < 0.25
 * - Updates Top 25 connectome tracts and Tufte sparklines in-place
 */
object ProcessadorInferenciaCuriosidade {

    fun process(world: TuriWorldSoA, chronicleBuffer: ChronicleEventBuffer, dt: Float) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) return

        // 1. Update Predictive World Model Error & Oudeyer 30s Rolling LP(t)
        val activeIdx = world.activePolicy.coerceIn(0, TuriConstants.POLICY_COUNT - 1)
        for (p in 0 until TuriConstants.POLICY_COUNT) {
            val baseUncertainty = if (world.isIceSurface && p == TuriConstants.POLICY_PLAY_BALL) 0.52f else 0.34f
            if (p != activeIdx) {
                world.policyPredictionErrors[p] += (baseUncertainty - world.policyPredictionErrors[p]) * 0.04f * dt
            }
        }
        world.currentPredictionError = world.policyPredictionErrors[activeIdx].coerceIn(0.02f, 1f)
        world.errorHistoryWindow[world.errorWindowCursor] = world.currentPredictionError
        world.errorWindowCursor = (world.errorWindowCursor + 1) % world.errorHistoryWindow.size

        val half = world.errorHistoryWindow.size / 2
        var oldSum = 0f
        var recentSum = 0f
        for (k in 0 until half) {
            val oldIdx = (world.errorWindowCursor + k) % world.errorHistoryWindow.size
            val newIdx = (world.errorWindowCursor + half + k) % world.errorHistoryWindow.size
            oldSum += world.errorHistoryWindow[oldIdx]
            recentSum += world.errorHistoryWindow[newIdx]
        }
        val lp = ((oldSum / half) - (recentSum / half)) * 2.4f
        world.learningProgressLP = lp.coerceIn(-0.4f, 0.85f)

        // Emit quantized LP(t) leap event for Story Sifter
        if (world.learningProgressLP > 0.20f && world.chronLpCooldownSec <= 0f) {
            world.chronLpCooldownSec = 150f
            chronicleBuffer.push(
                tick = world.totalTicks,
                epochMs = world.lastTickEpochMs,
                eventCode = TuriConstants.CHRON_LP_LEAP,
                intensity = world.learningProgressLP,
                auxInt = world.activePolicy,
                auxFloat = world.currentPredictionError,
                tagMask = TuriConstants.TAG_CURIOSITY or TuriConstants.TAG_PLASTICITY
            )
        }

        // Update Top 25 connectome tracts & compact Tufte sparklines (every ~2s)
        world.sparklineTimerSec += dt
        if (world.sparklineTimerSec >= 2.0f) {
            world.sparklineTimerSec = 0f
            world.lpSparkline[world.sparklineCursor] = world.learningProgressLP
            world.pragmaticSparkline[world.sparklineCursor] = world.policyPragmaticCost[activeIdx]
            world.sparklineCursor = (world.sparklineCursor + 1) % TuriConstants.SPARKLINE_SAMPLES
            ProcessadorCerebroPlasticidade.updateTopConnectomeTracts(world)
        }

        val wmOffset = world.lobeOffsets[TuriConstants.LOBE_WORLD_MODEL]
        world.neuronActivations[wmOffset + (world.totalTicks % 120).toInt()] = world.currentPredictionError
        val mcOffset = world.lobeOffsets[TuriConstants.LOBE_META_CURIOSITY]
        world.neuronActivations[mcOffset + (world.totalTicks % 80).toInt()] = max(0f, world.learningProgressLP)

        if (world.isSleeping || world.isCatatonic || world.isEstivating) {
            world.activePolicy = TuriConstants.POLICY_REST_SLEEP
            updateBabble(world, dt)
            return
        }

        // 2. Locate nearest food pellet
        var nearestFoodSlot = -1
        var nearestFoodDist = 999f
        for (slot in TuriConstants.FIRST_FOOD_SLOT until TuriConstants.MAX_ENTITIES) {
            if (world.entityActive[slot]) {
                val dx = world.posX[slot] - world.posX[0]
                val dy = world.posY[slot] - world.posY[0]
                val d = dx * dx + dy * dy
                if (d < nearestFoodDist) {
                    nearestFoodDist = d
                    nearestFoodSlot = slot
                }
            }
        }

        // 3. Doc 4 Section 3A Active Inference Weighting:
        // When ATP > 0.35 -> beta in [0.25..0.75]; when ATP < 0.25 -> pragmatic survival >= 90% (beta <= 0.10)
        val hunger = clamp01(1f - world.atp)
        val fatigue = clamp01(world.melatonin * 0.7f + (1f - world.atp) * 0.45f)
        val beta = when {
            world.atp < 0.25f -> 0.08f
            world.atp > 0.35f -> (world.betaCuriosity * (1f - world.cortisol * 0.40f)).coerceIn(0.25f, 0.75f)
            else -> {
                val t = (world.atp - 0.25f) / 0.10f
                0.08f + t * (world.betaCuriosity.coerceIn(0.25f, 0.75f) - 0.08f)
            }
        }

        val foragePragmatic = if (nearestFoodSlot != -1 && world.overfeedDiscomfort < 0.25f) {
            (1f - hunger * world.instinctWeights[0] * 1.55f).coerceIn(0.04f, 1.2f)
        } else {
            1.45f
        }
        setPolicyScore(world, TuriConstants.POLICY_FORAGE_EAT, foragePragmatic, world.policyPredictionErrors[0] * 0.35f, beta)

        val ballErr = world.policyPredictionErrors[1]
        val ballPragmatic = 0.55f + hunger * 0.55f + world.cortisol * 0.35f
        val ballEpistemic = (1f - abs(ballErr - 0.38f) * 2.1f).coerceIn(0.05f, 1f) * world.instinctWeights[8]
        setPolicyScore(world, TuriConstants.POLICY_PLAY_BALL, ballPragmatic, ballEpistemic, beta)

        val leverErr = world.policyPredictionErrors[2]
        val leverPragmatic = 0.58f + hunger * 0.28f
        val leverEpistemic = (1f - abs(leverErr - 0.40f) * 2.0f).coerceIn(0.05f, 1f) * world.instinctWeights[9]
        setPolicyScore(world, TuriConstants.POLICY_PULL_LEVER, leverPragmatic, leverEpistemic, beta)

        val bellErr = world.policyPredictionErrors[3]
        val bellPragmatic = 0.62f + world.cortisol * 0.30f
        val bellEpistemic = (1f - abs(bellErr - 0.36f) * 2.0f).coerceIn(0.05f, 1f) * world.instinctWeights[10]
        setPolicyScore(world, TuriConstants.POLICY_RING_BELL, bellPragmatic, bellEpistemic, beta)

        val presenceDesire = clamp01(world.loneliness * 0.9f + world.spotlightIntensity * 0.45f) *
            (world.instinctWeights[7] + world.instinctWeights[12]) * 0.65f
        val presencePragmatic = (1.05f - presenceDesire).coerceIn(0.08f, 1.15f)
        val presenceEpistemic = 0.30f + world.auditoryCueResonance * 0.55f + (if (world.musicActive) 0.22f else 0f)
        setPolicyScore(world, TuriConstants.POLICY_SEEK_PRESENCE, presencePragmatic, presenceEpistemic, beta)

        val sleepPragmatic = (1.25f - fatigue * 1.35f).coerceIn(0.05f, 1.3f)
        setPolicyScore(world, TuriConstants.POLICY_REST_SLEEP, sleepPragmatic, 0.10f, beta)

        // 4. Winner-Takes-All Decision Lobe
        var bestPolicy = 0
        var lowestG = world.policyExpectedFreeEnergy[0]
        for (p in 1 until TuriConstants.POLICY_COUNT) {
            if (world.policyExpectedFreeEnergy[p] < lowestG) {
                lowestG = world.policyExpectedFreeEnergy[p]
                bestPolicy = p
            }
        }
        if (bestPolicy != world.activePolicy) {
            // Puppetry anticipation micro-pause before pivoting to new goal
            world.puppetryPauseSec = 0.24f
        }
        world.activePolicy = bestPolicy

        world.attentionTargetEntity = when (bestPolicy) {
            TuriConstants.POLICY_FORAGE_EAT -> if (nearestFoodSlot != -1) nearestFoodSlot else TuriConstants.ENTITY_LEVER
            TuriConstants.POLICY_PLAY_BALL -> TuriConstants.ENTITY_BALL
            TuriConstants.POLICY_PULL_LEVER -> TuriConstants.ENTITY_LEVER
            TuriConstants.POLICY_RING_BELL -> TuriConstants.ENTITY_BELL
            else -> -1
        }

        val wtaStart = world.lobeOffsets[TuriConstants.LOBE_DECISION_WTA]
        val sliceSize = TuriConstants.LOBE_SIZES[TuriConstants.LOBE_DECISION_WTA] / TuriConstants.POLICY_COUNT
        val winStart = wtaStart + bestPolicy * sliceSize
        for (k in 0 until sliceSize) {
            world.neuronActivations[winStart + k] = 0.95f
        }

        if (bestPolicy == TuriConstants.POLICY_REST_SLEEP && world.cortisol < 0.65f && fatigue > 0.62f) {
            world.isSleeping = true
        }

        updateBabble(world, dt)
    }

    private fun setPolicyScore(
        world: TuriWorldSoA,
        policy: Int,
        pragmatic: Float,
        epistemic: Float,
        beta: Float
    ) {
        world.policyPragmaticCost[policy] = pragmatic
        world.policyEpistemicValue[policy] = epistemic
        world.policyExpectedFreeEnergy[policy] = pragmatic - beta * epistemic
    }

    private fun updateBabble(world: TuriWorldSoA, dt: Float) {
        world.babbleTimerSec -= dt
        if (world.babbleTimerSec <= 0f) {
            world.babbleTimerSec = 3.6f + (world.totalTicks % 5).toFloat() * 0.8f
            world.babbleVariant = (world.totalTicks % 100).toInt()
            world.babbleCategory = when {
                world.isCatatonic -> TuriConstants.BABBLE_CAT_CATATONIA
                world.isSleeping -> TuriConstants.BABBLE_CAT_SLEEP
                world.driveDiscomfortD > 0.62f || world.cortisol > 0.65f -> TuriConstants.BABBLE_CAT_DISTRESS
                world.atp < 0.38f -> TuriConstants.BABBLE_CAT_HUNGRY
                world.learningProgressLP > 0.05f -> TuriConstants.BABBLE_CAT_CURIOUS
                else -> TuriConstants.BABBLE_CAT_CALM
            }
            world.instinctLastFired[13] = 0.6f
            if (!world.isSleeping && !world.isCatatonic && !world.isEstivating) {
                world.emitAudioTrigger(TuriConstants.AUDIO_VOCAL_BABBLE, world.adrenaline, world.oxytocin)
            }
        }
    }

    private fun clamp01(v: Float): Float = ProcessadorBioquimicaHomeostase.clamp01(v)
}

/**
 * ProcessadorSincronizacaoOffline:
 * - Anti-Tampering Clock Guard (Doc 4 Section 3B): validates wall-clock UTC against monotonic elapsedRealtime.
 * - Fixed-step Euler Integration by Epochs (1 super-tick = 1 simulated minute, max 30 days = 43,200 epochs).
 * - Triggers thetaBreaker scar if Loneliness > 0.92 during prolonged >72h absence (Doc 4 Section 3A).
 */
data class CatchUpReport(
    val elapsedMinutes: Int,
    val epochsSimulated: Int,
    val sleepCyclesOccurred: Int,
    val scarsTriggered: Int,
    val atpDelta: Float,
    val lonelinessDelta: Float,
    val stwConsolidatedAmount: Float,
    val clockTamperDetected: Boolean = false
)

object ProcessadorSincronizacaoOffline {

    private const val MAX_EPOCHS = 43_200 // 30 days

    /**
     * Anti-Tampering Clock Guard:
     * Computes trusted elapsed milliseconds. If wall clock went backwards relative to saved UTC
     * or diverges negatively from monotonic elapsedRealtime (within same boot), clamps dt = 0.
     */
    fun computeTrustedElapsedMs(
        savedEpochMs: Long,
        savedElapsedRealtimeMs: Long,
        nowEpochMs: Long,
        nowElapsedRealtimeMs: Long
    ): Pair<Long, Boolean> {
        if (savedEpochMs <= 0L) return 0L to false
        val wallDelta = nowEpochMs - savedEpochMs
        if (wallDelta < -15_000L) {
            return 0L to true
        }
        val sameBoot = savedElapsedRealtimeMs > 0L && nowElapsedRealtimeMs >= savedElapsedRealtimeMs
        if (sameBoot) {
            val monoDelta = nowElapsedRealtimeMs - savedElapsedRealtimeMs
            // Wall clock moved significantly backward or jumped > 2 hours forward within the same boot
            if (wallDelta < monoDelta - 60_000L) {
                return 0L to true
            }
        }
        return wallDelta.coerceAtLeast(0L) to false
    }

    fun runEulerCatchUp(
        world: TuriWorldSoA,
        elapsedMs: Long,
        chronicleBuffer: ChronicleEventBuffer? = null,
        clockTamperDetected: Boolean = false,
        onEpochProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): CatchUpReport {
        if (clockTamperDetected) {
            world.tamperDetectedCount++
            world.lastTamperEpochMs = System.currentTimeMillis()
            return CatchUpReport(0, 0, 0, 0, 0f, 0f, 0f, clockTamperDetected = true)
        }
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) {
            return CatchUpReport(0, 0, 0, 0, 0f, 0f, 0f)
        }

        val rawMinutes = (elapsedMs / 60_000L).toInt().coerceAtLeast(0)
        val epochs = rawMinutes.coerceAtMost(MAX_EPOCHS)
        if (epochs <= 0) {
            return CatchUpReport(0, 0, 0, 0, 0f, 0f, 0f)
        }

        val startAtp = world.atp
        val startLoneliness = world.loneliness
        var sleepCycles = 0
        var scarsTriggered = 0
        var totalConsolidated = 0f

        val progressStride = max(1, epochs / 24)
        val totalLifespanMinutes = world.lifespanDaysTarget * 1440f

        for (e in 1..epochs) {
            world.totalAgeMinutes += 1.0
            world.structuralIntegrity = ProcessadorBioquimicaHomeostase.clamp01(
                world.structuralIntegrity - (1f / totalLifespanMinutes) * 0.65f
            )

            val circadianMinute = (world.totalAgeMinutes % 1440.0).toFloat()
            world.circadianPhase = circadianMinute / 1440f
            val isNightPhase = circadianMinute < 420f || circadianMinute > 1320f

            // Spontaneous survival micro-foraging so short offline gaps don't cause unfair instant death
            if (!world.isSleeping && !world.isCatatonic && world.atp < 0.34f && world.glucose < 0.22f) {
                world.glucose = ProcessadorBioquimicaHomeostase.clamp01(world.glucose + 0.12f)
            }

            if (!world.isCatatonic && !world.isSleeping && (isNightPhase || world.atp < 0.30f)) {
                world.isSleeping = true
            }

            val conversion = min(world.glucose, 0.011f)
            world.glucose = ProcessadorBioquimicaHomeostase.clamp01(world.glucose - conversion * 1.05f)
            // Exact Doc 4 per-minute decay equivalents: awake 0.00018*60 = 0.0108, sleep 0.00007*60 = 0.0042
            val burn = if (world.isSleeping || world.isCatatonic) 0.0042f else 0.0108f
            val sleepRec = if (world.isSleeping) 0.014f else 0f
            world.atp = ProcessadorBioquimicaHomeostase.clamp01(world.atp + conversion * 1.35f + sleepRec - burn)

            if (world.atp < 0.12f) {
                world.structuralIntegrity = ProcessadorBioquimicaHomeostase.clamp01(world.structuralIntegrity - 0.002f)
            }

            val loneStep = if (world.isSleeping) 0.00045f else 0.0014f
            world.loneliness = ProcessadorBioquimicaHomeostase.clamp01(world.loneliness + loneStep)

            val stressInput = max(0f, world.loneliness - 0.55f) * 0.0045f + max(0f, 0.25f - world.atp) * 0.011f
            val calmClear = if (world.isSleeping) 0.0045f else 0.0015f
            world.cortisol = ProcessadorBioquimicaHomeostase.clamp01(world.cortisol + stressInput - calmClear)
            world.oxytocin = ProcessadorBioquimicaHomeostase.clamp01(world.oxytocin - 0.0007f)
            world.adrenaline = ProcessadorBioquimicaHomeostase.clamp01(world.adrenaline - 0.01f)
            world.pain = ProcessadorBioquimicaHomeostase.clamp01(
                world.pain + max(0f, 0.18f - world.atp) * 0.01f - 0.006f
            )

            // Sleep consolidation STW -> LTW + Gray-Scott dorsal pattern evolution
            if (world.isSleeping) {
                val alpha = (world.alphaConsol * 0.8f).coerceAtMost(0.08f)
                var s = e % 8
                while (s < TuriConstants.SYNAPSE_COUNT) {
                    val diff = world.stwWeights[s] - world.ltwWeights[s]
                    world.ltwWeights[s] = (world.ltwWeights[s] + diff * alpha).coerceIn(-1f, 1f)
                    world.stwWeights[s] = (world.stwWeights[s] - diff * alpha * 1.4f).coerceIn(-1.2f, 1.2f)
                    totalConsolidated += abs(diff * alpha)
                    s += 8
                }
                if (e % 60 == 0) {
                    ProcessadorCerebroPlasticidade.stepGrayScottTuring(world)
                }
                if (world.atp > 0.88f && !isNightPhase) {
                    world.isSleeping = false
                    world.sleepCyclesCompleted++
                    sleepCycles++
                }
            }

            val stressIdx = ProcessadorBioquimicaHomeostase.clamp01(
                world.cortisol * 0.52f + world.loneliness * 0.32f + (1f - world.atp) * 0.25f
            )
            world.driveDiscomfortD = stressIdx

            // Doc 4 Section 3A: Offline > 72h (4320 min) + Loneliness > 0.92 triggers breaker scar
            val abandonmentCondition = e > 4320 && world.loneliness > 0.92f && e % 720 == 0
            val extremeStressCondition = world.cortisol > world.thetaBreaker && e % 240 == 0
            if (!world.isCatatonic && (abandonmentCondition || extremeStressCondition)) {
                ProcessadorBioquimicaHomeostase.triggerCatatonicBreaker(
                    world = world,
                    chronicleBuffer = chronicleBuffer,
                    isOfflineAbandonment = true
                )
                scarsTriggered++
            }

            if (world.structuralIntegrity <= 0.001f) {
                world.lifecycleStage = TuriConstants.STAGE_MEMORIAL
                break
            }

            if (e % progressStride == 0 || e == epochs) {
                onEpochProgress(e, epochs)
            }
        }

        // Reunion oxytocin spark & wake haptic
        if (epochs >= 10 && world.lifecycleStage != TuriConstants.STAGE_MEMORIAL) {
            world.oxytocin = ProcessadorBioquimicaHomeostase.clamp01(world.oxytocin + 0.14f)
            world.emitHapticTrigger(TuriConstants.HAPTIC_REUNION_WAKE, 0.65f)
            chronicleBuffer?.push(
                tick = world.totalTicks,
                epochMs = System.currentTimeMillis(),
                eventCode = TuriConstants.CHRON_REUNION_CATCHUP,
                intensity = (epochs / 1440f).coerceIn(0.1f, 1f),
                auxInt = sleepCycles,
                auxFloat = world.atp - startAtp,
                tagMask = TuriConstants.TAG_PRESENCE or TuriConstants.TAG_METABOLIC
            )
        }

        ProcessadorCerebroPlasticidade.updateTopConnectomeTracts(world)
        world.lastTickEpochMs = System.currentTimeMillis()
        world.publishRenderSnapshot()

        return CatchUpReport(
            elapsedMinutes = rawMinutes,
            epochsSimulated = epochs,
            sleepCyclesOccurred = sleepCycles,
            scarsTriggered = scarsTriggered,
            atpDelta = world.atp - startAtp,
            lonelinessDelta = world.loneliness - startLoneliness,
            stwConsolidatedAmount = totalConsolidated,
            clockTamperDetected = false
        )
    }
}
