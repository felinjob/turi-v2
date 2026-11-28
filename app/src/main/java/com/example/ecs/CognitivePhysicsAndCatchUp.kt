package com.example.ecs

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * ProcessadorFisicaParque (15 Hz Fixed Timestep):
 * Handles 2D locomotion, wall bounces, object collisions, surface friction (Ice vs Moss),
 * food ingestion, lever actuation, and bell resonance purely in-place on SoA arrays.
 */
object ProcessadorFisicaParque {

    fun process(world: TuriWorldSoA, dt: Float) {
        // Save previous positions for smooth 60 fps Canvas interpolation
        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            world.prevPosX[i] = world.posX[i]
            world.prevPosY[i] = world.posY[i]
            world.entityPulse[i] = max(0f, world.entityPulse[i] - dt * 1.6f)
        }
        world.bellResonance = max(0f, world.bellResonance - dt * 0.9f)

        // 1. Autonomous motor drive for Turi based on Winner-Takes-All Policy & Attention Target
        if (!world.isSleeping && !world.isCatatonic) {
            val targetId = world.attentionTargetEntity
            if (targetId in 1 until TuriConstants.MAX_ENTITIES && world.entityActive[targetId]) {
                val dx = world.posX[targetId] - world.posX[0]
                val dy = world.posY[targetId] - world.posY[0]
                val dist = sqrt(dx * dx + dy * dy) + 0.0001f
                // Motor drive modulated by ATP and Motor Lobe activation
                val motorGain = (0.34f + world.lobeMeanActivity[TuriConstants.LOBE_MOTOR] * 0.45f) *
                    (0.45f + world.atp * 0.55f)
                if (dist > 0.05f) {
                    world.velX[0] += (dx / dist) * motorGain * dt
                    world.velY[0] += (dy / dist) * motorGain * dt
                }
            } else if (world.activePolicy == TuriConstants.POLICY_SEEK_PRESENCE) {
                // Drift toward the center warm spotlight
                val dx = 0.50f - world.posX[0]
                val dy = 0.46f - world.posY[0]
                world.velX[0] += dx * 0.35f * dt
                world.velY[0] += dy * 0.35f * dt
            }
        }

        // 2. Integrate velocities & surface friction (Ice vs Moss)
        val damping = (1f - world.surfaceFriction * 4.5f * dt).coerceIn(0.65f, 0.992f)
        for (i in 0 until TuriConstants.MAX_ENTITIES) {
            if (!world.entityActive[i]) continue
            if (world.mass[i] > 50f) {
                world.velX[i] = 0f
                world.velY[i] = 0f
                continue
            }
            if (i == 0 && (world.isSleeping || world.isCatatonic)) {
                world.velX[0] *= 0.80f
                world.velY[0] *= 0.80f
            } else {
                world.velX[i] *= damping
                world.velY[i] *= damping
            }

            // Clamp maximum speed
            val maxSpeed = if (world.isIceSurface) 0.85f else 0.58f
            world.velX[i] = world.velX[i].coerceIn(-maxSpeed, maxSpeed)
            world.velY[i] = world.velY[i].coerceIn(-maxSpeed, maxSpeed)

            var nx = world.posX[i] + world.velX[i] * dt
            var ny = world.posY[i] + world.velY[i] * dt
            val r = world.radius[i]

            // Boundary wall bounce
            if (nx < r + 0.03f) {
                nx = r + 0.03f
                world.velX[i] = abs(world.velX[i]) * 0.78f
            } else if (nx > 0.97f - r) {
                nx = 0.97f - r
                world.velX[i] = -abs(world.velX[i]) * 0.78f
            }
            if (ny < r + 0.06f) {
                ny = r + 0.06f
                world.velY[i] = abs(world.velY[i]) * 0.78f
            } else if (ny > 0.94f - r) {
                ny = 0.94f - r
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

                    // Check Turi (entity 0) affordance interaction
                    if (i == TuriConstants.ENTITY_TURI) {
                        handleTuriContact(world, j)
                        if (!world.entityActive[j]) continue
                    }

                    // Separate and apply impulse
                    val invMi = if (world.mass[i] > 50f) 0f else 1f / world.mass[i]
                    val invMj = if (world.mass[j] > 50f) 0f else 1f / world.mass[j]
                    val invSum = invMi + invMj
                    if (invSum > 0f) {
                        world.posX[i] = (world.posX[i] - nx * overlap * (invMi / invSum)).coerceIn(0.05f, 0.95f)
                        world.posY[i] = (world.posY[i] - ny * overlap * (invMi / invSum)).coerceIn(0.08f, 0.92f)
                        world.posX[j] = (world.posX[j] + nx * overlap * (invMj / invSum)).coerceIn(0.05f, 0.95f)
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

    private fun handleTuriContact(world: TuriWorldSoA, otherId: Int) {
        if (world.isCatatonic) return
        when (world.entityAffordance[otherId]) {
            TuriConstants.AFFORDANCE_EDIBLE -> {
                // Consume food pellet -> raises Glucose (which converts to ATP gradually!)
                // If already full, overfeeding still happens if pushed -> raises discomfort!
                world.entityActive[otherId] = false
                world.glucose = ProcessadorBioquimicaHomeostase.clamp01(world.glucose + world.entityEnergy[otherId])
                world.entityPulse[0] = 1f
                world.instinctLastFired[0] = 1f // BUSCAR_GLICOSE_FOME
                // Predictable eating lowers error when hungry
                world.policyPredictionErrors[TuriConstants.POLICY_FORAGE_EAT] *= 0.86f
            }

            TuriConstants.AFFORDANCE_BOUNCY_TOY -> {
                world.entityPulse[otherId] = 1f
                world.instinctLastFired[8] = 1f // PERSEGUIR_BOLA
                // Kick the ball playfully and improve world model prediction slightly
                world.velX[otherId] += world.velX[0] * 1.15f
                world.velY[otherId] += world.velY[0] * 1.15f
                world.policyPredictionErrors[TuriConstants.POLICY_PLAY_BALL] =
                    max(0.04f, world.policyPredictionErrors[TuriConstants.POLICY_PLAY_BALL] * 0.92f)
            }

            TuriConstants.AFFORDANCE_MECHANICAL_LEVER -> {
                if (world.entityPulse[otherId] < 0.2f) {
                    world.leverState = 1f - world.leverState
                    world.entityPulse[otherId] = 1f
                    world.instinctLastFired[9] = 1f // ACIONAR_ALAVANCA
                    // Lever spawns a tiny snack occasionally or toggles physical surprise!
                    if (world.leverState > 0.5f && world.atp < 0.65f) {
                        SistemaEmbriologico.spawnFoodPellet(world, 0.34f, 0.28f)
                    }
                    world.policyPredictionErrors[TuriConstants.POLICY_PULL_LEVER] =
                        max(0.05f, world.policyPredictionErrors[TuriConstants.POLICY_PULL_LEVER] * 0.90f)
                }
            }

            TuriConstants.AFFORDANCE_RESONANT_BELL -> {
                if (world.bellResonance < 0.35f) {
                    world.bellResonance = 1f
                    world.entityPulse[otherId] = 1f
                    world.instinctLastFired[10] = 1f // ESCUTAR_SINO
                    world.dopamineTonic = ProcessadorBioquimicaHomeostase.clamp01(world.dopamineTonic + 0.04f)
                    world.policyPredictionErrors[TuriConstants.POLICY_RING_BELL] =
                        max(0.05f, world.policyPredictionErrors[TuriConstants.POLICY_RING_BELL] * 0.91f)
                }
            }
        }
    }
}

/**
 * ProcessadorCerebroPlasticidade (15 Hz In-Place):
 * - Propagates activations through ~900 neurons & 10 lobes
 * - Applies Hebbian STW dual-weight plasticity with eligibility traces
 * - Consolidates STW -> LTW during Sleep (Mycelium healing!)
 * - Protects LTW during Catatonia (hardware synaptic fuse)
 */
object ProcessadorCerebroPlasticidade {

    fun process(world: TuriWorldSoA, dt: Float) {
        // 1. Inject Drive Lobe (16 neurons) into Lobe 1
        val driveOffset = world.lobeOffsets[TuriConstants.LOBE_DRIVES]
        for (d in 0 until TuriConstants.DRIVE_NEURON_COUNT) {
            world.neuronActivations[driveOffset + d] = world.driveNeurons[d]
        }

        // Inject Emotional Lobe (Lobe 7) from endocrine chemistry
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

        // 2. Leaky neuron decay across all 900 neurons
        val leakScale = if (world.isCatatonic) 2.2f else if (world.isSleeping) 1.4f else 1.0f
        for (n in 0 until TuriConstants.NEURON_COUNT) {
            val v = world.neuronActivations[n] * (1f - world.neuronLeakage[n] * leakScale * dt * 2.5f)
            world.neuronActivations[n] = v.coerceIn(0f, 1f)
        }

        // 3. Synaptic Propagation + Dual-Weight Plasticity (STW / LTW)
        val totalReward = (world.homeostaticReward * 0.65f + world.socialReward * 0.85f + world.learningProgressLP * 0.5f)
            .coerceIn(-1f, 1f)
        val stwLearningRate = if (world.isSleeping || world.isCatatonic) 0f else 0.045f * dt
        // During sleep, STW relaxes strongly toward LTW while LTW slowly absorbs STW (consolidation!)
        val consolAlpha = if (world.isSleeping) world.alphaConsol * 4.5f * dt else world.alphaConsol * 0.15f * dt

        for (s in 0 until TuriConstants.SYNAPSE_COUNT) {
            val pre = world.synapsePre[s]
            val post = world.synapsePost[s]
            val preAct = world.neuronActivations[pre]
            val stw = world.stwWeights[s]
            val ltw = world.ltwWeights[s]

            // Forward drive into postsynaptic neuron
            if (preAct > world.neuronThresholds[pre]) {
                val effWeight = stw * 0.72f + ltw * 0.28f
                val nextPost = world.neuronActivations[post] + preAct * effWeight * 0.18f
                world.neuronActivations[post] = nextPost.coerceIn(0f, 1f)
            }

            // Eligibility trace decays exponentially & spikes on pre-post co-firing
            val postAct = world.neuronActivations[post]
            var trace = world.eligibilityTraces[s] * (1f - 0.55f * dt)
            if (preAct > 0.35f && postAct > 0.35f) {
                trace = min(1f, trace + preAct * postAct * 0.35f)
            }
            world.eligibilityTraces[s] = trace

            // Catatonia hardware fuse freezes LTW updates so extreme trauma cannot corrupt LTW into NaN
            if (!world.isCatatonic) {
                if (stwLearningRate > 0f && trace > 0.02f) {
                    val deltaStw = stwLearningRate * trace * totalReward
                    world.stwWeights[s] = (stw + deltaStw).coerceIn(-1.2f, 1.2f)
                }
                // Sleep consolidation: STW & LTW converge smoothly toward each other
                val diff = world.stwWeights[s] - ltw
                world.ltwWeights[s] = (ltw + diff * consolAlpha).coerceIn(-1.0f, 1.0f)
                world.stwWeights[s] = (world.stwWeights[s] - diff * consolAlpha * 1.6f).coerceIn(-1.2f, 1.2f)
            }
        }

        // 4. Sleep Cycle Progression & Automatic Wake-up
        if (world.isSleeping) {
            world.sleepDepth = min(1f, world.sleepDepth + dt * 0.12f)
            if (world.atp > 0.90f && world.melatonin < 0.12f && world.sleepDepth > 0.75f) {
                world.isSleeping = false
                world.sleepDepth = 0f
                world.sleepCyclesCompleted++
                world.pendingEpisodicTitle = "SONO CONSOLIDADO #${world.sleepCyclesCompleted}"
                world.pendingEpisodicDetail =
                    "Pesos STW relaxaram em direção a LTW. ATP restaurado para ${(world.atp * 100).toInt()}%."
            }
        } else {
            world.sleepDepth = max(0f, world.sleepDepth - dt * 0.35f)
            // Spontaneous biological sleep if exhausted and safe
            if (!world.isCatatonic && world.melatonin > 0.82f && world.atp < 0.34f && world.cortisol < 0.55f) {
                world.isSleeping = true
                world.instinctLastFired[5] = 1f
            }
        }

        // 5. Update 10-Lobe Mean Activities & 40 Mycelium Ganglion Densities (zero allocation)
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

        val synPerNode = TuriConstants.SYNAPSE_COUNT / world.myceliumCount
        for (m in 0 until world.myceliumCount) {
            val lobe = world.myceliumLobe[m]
            val sStart = m * synPerNode
            var stwAcc = 0f
            var ltwAcc = 0f
            var k = 0
            while (k < synPerNode) {
                stwAcc += abs(world.stwWeights[sStart + k])
                ltwAcc += abs(world.ltwWeights[sStart + k])
                k += 3
            }
            val nSamples = (synPerNode / 3f).coerceAtLeast(1f)
            world.myceliumStwEnergy[m] = ((stwAcc / nSamples) * 0.7f + world.lobeMeanActivity[lobe] * 0.5f)
                .coerceIn(0.05f, 1f)
            world.myceliumLtwDensity[m] = (ltwAcc / nSamples).coerceIn(0.08f, 1f)
        }
    }
}

/**
 * ProcessadorInferenciaCuriosidade (3 Hz Cognitive Planner — decoupled from 15 Hz physics):
 * - Evaluates Active Inference Expected Free Energy G(pi) = PragmaticCost - beta_curiosity * EpistemicValue
 * - Computes Oudeyer Intelligent Adaptive Curiosity Learning Progress LP(t) = E_bar(t - dt) - E_bar(t)
 * - Runs Winner-Takes-All decision selection and pre-verbal syllabic babbling.
 */
object ProcessadorInferenciaCuriosidade {

    fun process(world: TuriWorldSoA, dt: Float) {
        // 1. Update Predictive World Model Error & Oudeyer LP(t)
        val activeIdx = world.activePolicy.coerceIn(0, TuriConstants.POLICY_COUNT - 1)
        // Gently drift non-explored policies back toward moderate uncertainty
        for (p in 0 until TuriConstants.POLICY_COUNT) {
            val baseUncertainty = if (world.isIceSurface && p == TuriConstants.POLICY_PLAY_BALL) 0.52f else 0.34f
            if (p != activeIdx) {
                world.policyPredictionErrors[p] += (baseUncertainty - world.policyPredictionErrors[p]) * 0.04f * dt
            }
        }
        world.currentPredictionError = world.policyPredictionErrors[activeIdx].coerceIn(0.02f, 1f)
        world.errorHistoryWindow[world.errorWindowCursor] = world.currentPredictionError
        world.errorWindowCursor = (world.errorWindowCursor + 1) % world.errorHistoryWindow.size

        // Compute E_bar(t - delta) vs E_bar(t) across rolling window
        val half = world.errorHistoryWindow.size / 2
        var oldSum = 0f
        var recentSum = 0f
        for (k in 0 until half) {
            val oldIdx = (world.errorWindowCursor + k) % world.errorHistoryWindow.size
            val newIdx = (world.errorWindowCursor + half + k) % world.errorHistoryWindow.size
            oldSum += world.errorHistoryWindow[oldIdx]
            recentSum += world.errorHistoryWindow[newIdx]
        }
        val lp = ((oldSum / half) - (recentSum / half)) * 2.2f
        world.learningProgressLP = lp.coerceIn(-0.4f, 0.85f)

        // Excite World Model & Meta-Curiosity Lobes
        val wmOffset = world.lobeOffsets[TuriConstants.LOBE_WORLD_MODEL]
        world.neuronActivations[wmOffset + (world.totalTicks % 120).toInt()] = world.currentPredictionError
        val mcOffset = world.lobeOffsets[TuriConstants.LOBE_META_CURIOSITY]
        world.neuronActivations[mcOffset + (world.totalTicks % 80).toInt()] = max(0f, world.learningProgressLP)

        if (world.isSleeping || world.isCatatonic) {
            world.activePolicy = TuriConstants.POLICY_REST_SLEEP
            updateBabble(world, dt)
            return
        }

        // 2. Check if any edible food pellet exists in habitat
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

        // 3. Evaluate Expected Free Energy G(pi) = Pragmatic(pi) - beta_curiosity * Epistemic(pi)
        val hunger = clamp01(1f - world.atp)
        val fatigue = clamp01(world.melatonin * 0.7f + (1f - world.atp) * 0.45f)
        val beta = world.betaCuriosity * (1f - world.cortisol * 0.55f).coerceAtLeast(0.15f)

        // Policy 0: FORAGE_EAT
        val foragePragmatic = if (nearestFoodSlot != -1 && world.overfeedDiscomfort < 0.25f) {
            (1f - hunger * world.instinctWeights[0] * 1.45f).coerceIn(0.05f, 1.2f)
        } else {
            1.45f
        }
        val forageEpistemic = world.policyPredictionErrors[0] * 0.35f
        setPolicyScore(world, TuriConstants.POLICY_FORAGE_EAT, foragePragmatic, forageEpistemic, beta)

        // Policy 1: PLAY_BALL
        val ballErr = world.policyPredictionErrors[1]
        val ballPragmatic = 0.55f + hunger * 0.5f + world.cortisol * 0.35f
        // Oudeyer Goldilocks sweet spot: avoids trivial (err < 0.08) and impossible (err > 0.85)
        val ballEpistemic = (1f - abs(ballErr - 0.38f) * 2.1f).coerceIn(0.05f, 1f) * world.instinctWeights[8]
        setPolicyScore(world, TuriConstants.POLICY_PLAY_BALL, ballPragmatic, ballEpistemic, beta)

        // Policy 2: PULL_LEVER
        val leverErr = world.policyPredictionErrors[2]
        val leverPragmatic = 0.60f + hunger * 0.32f
        val leverEpistemic = (1f - abs(leverErr - 0.40f) * 2.0f).coerceIn(0.05f, 1f) * world.instinctWeights[9]
        setPolicyScore(world, TuriConstants.POLICY_PULL_LEVER, leverPragmatic, leverEpistemic, beta)

        // Policy 3: RING_BELL
        val bellErr = world.policyPredictionErrors[3]
        val bellPragmatic = 0.62f + world.cortisol * 0.30f
        val bellEpistemic = (1f - abs(bellErr - 0.36f) * 2.0f).coerceIn(0.05f, 1f) * world.instinctWeights[10]
        setPolicyScore(world, TuriConstants.POLICY_RING_BELL, bellPragmatic, bellEpistemic, beta)

        // Policy 4: SEEK_PRESENCE
        val presenceDesire = clamp01(world.loneliness * 0.9f + world.spotlightIntensity * 0.45f) *
            (world.instinctWeights[7] + world.instinctWeights[12]) * 0.65f
        val presencePragmatic = (1.05f - presenceDesire).coerceIn(0.08f, 1.15f)
        val presenceEpistemic = 0.30f + world.auditoryCueResonance * 0.55f
        setPolicyScore(world, TuriConstants.POLICY_SEEK_PRESENCE, presencePragmatic, presenceEpistemic, beta)

        // Policy 5: REST_SLEEP
        val sleepPragmatic = (1.25f - fatigue * 1.35f).coerceIn(0.05f, 1.3f)
        val sleepEpistemic = 0.10f
        setPolicyScore(world, TuriConstants.POLICY_REST_SLEEP, sleepPragmatic, sleepEpistemic, beta)

        // 4. Winner-Takes-All Decision Lobe selects lowest Expected Free Energy G(pi)
        var bestPolicy = 0
        var lowestG = world.policyExpectedFreeEnergy[0]
        for (p in 1 until TuriConstants.POLICY_COUNT) {
            if (world.policyExpectedFreeEnergy[p] < lowestG) {
                lowestG = world.policyExpectedFreeEnergy[p]
                bestPolicy = p
            }
        }
        world.activePolicy = bestPolicy

        // Map winning policy to Attention Target Entity
        world.attentionTargetEntity = when (bestPolicy) {
            TuriConstants.POLICY_FORAGE_EAT -> if (nearestFoodSlot != -1) nearestFoodSlot else TuriConstants.ENTITY_LEVER
            TuriConstants.POLICY_PLAY_BALL -> TuriConstants.ENTITY_BALL
            TuriConstants.POLICY_PULL_LEVER -> TuriConstants.ENTITY_LEVER
            TuriConstants.POLICY_RING_BELL -> TuriConstants.ENTITY_BELL
            else -> -1
        }

        // Excite Decision WTA Lobe neurons for winning policy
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
            world.babbleTimerSec = 3.2f + (world.totalTicks % 5).toFloat() * 0.7f
            val idx = (world.totalTicks % 100).toInt()
            world.currentBabble = when {
                world.isCatatonic -> "...[0x00]..."
                world.isSleeping -> TuriConstants.BABBLE_SLEEP[idx % TuriConstants.BABBLE_SLEEP.size]
                world.driveDiscomfortD > 0.62f || world.cortisol > 0.65f ->
                    TuriConstants.BABBLE_DISTRESS[idx % TuriConstants.BABBLE_DISTRESS.size]
                world.atp < 0.38f ->
                    TuriConstants.BABBLE_HUNGRY[idx % TuriConstants.BABBLE_HUNGRY.size]
                world.auditoryCueResonance > 0.3f && world.lastAuditoryCue.isNotEmpty() -> {
                    // Phonetic echo of recent auditory cue (Stage 1 pre-verbal mimicry)
                    val prefix = world.lastAuditoryCue.take(3)
                    "$prefix..${prefix.takeLast(2)}?"
                }
                world.learningProgressLP > 0.05f ->
                    TuriConstants.BABBLE_CURIOUS[idx % TuriConstants.BABBLE_CURIOUS.size]
                else -> TuriConstants.BABBLE_CALM[idx % TuriConstants.BABBLE_CALM.size]
            }
            world.instinctLastFired[13] = 0.6f // BALBUCIO_EXPLORATORIO
        }
    }

    private fun clamp01(v: Float): Float = ProcessadorBioquimicaHomeostase.clamp01(v)
}

/**
 * ProcessadorSincronizacaoOffline:
 * Implements fixed-step Euler Integration by Epochs (1 virtual super-tick = 1 simulated minute)
 * during Splash wake-up to prevent differential equation NaN explosions and artificial instant death.
 */
data class CatchUpReport(
    val elapsedMinutes: Int,
    val epochsSimulated: Int,
    val sleepCyclesOccurred: Int,
    val scarsTriggered: Int,
    val atpDelta: Float,
    val lonelinessDelta: Float,
    val stwConsolidatedAmount: Float
)

object ProcessadorSincronizacaoOffline {

    // Up to 30 days (43,200 1-minute epochs) runs in < 120 ms on-device with zero NaN risk
    private const val MAX_EPOCHS = 43_200

    fun runEulerCatchUp(
        world: TuriWorldSoA,
        elapsedMs: Long,
        onEpochProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): CatchUpReport {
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

        // Each epoch = 1 simulated minute using damped Euler integration
        for (e in 1..epochs) {
            world.totalAgeMinutes += 1.0

            // Circadian cycle approximation across minutes
            val circadianMinute = (world.totalAgeMinutes % 1440.0).toFloat()
            val isNightPhase = circadianMinute < 420f || circadianMinute > 1320f

            // Spontaneous survival foraging from environment reserves so Turi doesn't die artificially
            if (!world.isSleeping && !world.isCatatonic && world.atp < 0.36f && world.glucose < 0.25f) {
                world.glucose = ProcessadorBioquimicaHomeostase.clamp01(world.glucose + 0.14f)
            }

            // Sleep induction during night or fatigue
            if (!world.isCatatonic && !world.isSleeping && (isNightPhase || world.atp < 0.30f)) {
                world.isSleeping = true
            }

            // 1-minute damped metabolic Euler step
            val conversion = min(world.glucose, 0.012f)
            world.glucose = ProcessadorBioquimicaHomeostase.clamp01(world.glucose - conversion * 1.05f)
            val burn = if (world.isSleeping || world.isCatatonic) 0.0022f else 0.0062f
            val sleepRec = if (world.isSleeping) 0.014f else 0f
            world.atp = ProcessadorBioquimicaHomeostase.clamp01(world.atp + conversion * 1.3f + sleepRec - burn)

            // Loneliness climbs smoothly during prolonged absence
            val loneStep = if (world.isSleeping) 0.0005f else 0.0019f
            world.loneliness = ProcessadorBioquimicaHomeostase.clamp01(world.loneliness + loneStep)

            // Cortisol rises if lonely or starving; recovers slightly in sleep
            val stressInput = max(0f, world.loneliness - 0.55f) * 0.005f + max(0f, 0.25f - world.atp) * 0.012f
            val calmClear = if (world.isSleeping) 0.0045f else 0.0015f
            world.cortisol = ProcessadorBioquimicaHomeostase.clamp01(world.cortisol + stressInput - calmClear)
            world.oxytocin = ProcessadorBioquimicaHomeostase.clamp01(world.oxytocin - 0.0008f)
            world.adrenaline = ProcessadorBioquimicaHomeostase.clamp01(world.adrenaline - 0.01f)
            world.pain = ProcessadorBioquimicaHomeostase.clamp01(
                world.pain + max(0f, 0.18f - world.atp) * 0.01f - 0.006f
            )

            // Sleep consolidation STW -> LTW during offline rest (strided fast pass)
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
                if (world.atp > 0.88f && !isNightPhase) {
                    world.isSleeping = false
                    world.sleepCyclesCompleted++
                    sleepCycles++
                }
            }

            // Recompute discomfort & check irreversible Pain Circuit-Breaker (neglect trauma!)
            val stressIdx = ProcessadorBioquimicaHomeostase.clamp01(
                world.cortisol * 0.52f + world.loneliness * 0.32f + (1f - world.atp) * 0.25f
            )
            world.driveDiscomfortD = stressIdx
            if (!world.isCatatonic && stressIdx >= world.thetaBreaker && e % 180 == 0) {
                ProcessadorBioquimicaHomeostase.triggerCatatonicBreaker(
                    world,
                    "Abandono prolongado durante ausência offline ($e min)"
                )
                scarsTriggered++
            } else if (world.isCatatonic && stressIdx < world.thetaBreaker * 0.82f) {
                world.isCatatonic = false
            }

            if (e % progressStride == 0 || e == epochs) {
                onEpochProgress(e, epochs)
            }
        }

        // Reunion oxytocin spark when creator finally returns
        if (epochs >= 10) {
            world.oxytocin = ProcessadorBioquimicaHomeostase.clamp01(world.oxytocin + 0.14f)
        }
        world.lastTickEpochMs = System.currentTimeMillis()
        world.publishRenderSnapshot()

        return CatchUpReport(
            elapsedMinutes = rawMinutes,
            epochsSimulated = epochs,
            sleepCyclesOccurred = sleepCycles,
            scarsTriggered = scarsTriggered,
            atpDelta = world.atp - startAtp,
            lonelinessDelta = world.loneliness - startLoneliness,
            stwConsolidatedAmount = totalConsolidated
        )
    }
}
