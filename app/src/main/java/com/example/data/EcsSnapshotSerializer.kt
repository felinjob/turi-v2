package com.example.data

import android.os.SystemClock
import com.example.ecs.BinaryGenomeCodec
import com.example.ecs.ChronicleEventBuffer
import com.example.ecs.ProcessadorBioquimicaHomeostase
import com.example.ecs.ProcessadorCerebroPlasticidade
import com.example.ecs.SistemaEmbriologico
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.security.MessageDigest
import kotlin.math.roundToInt
import kotlin.random.Random

@JsonClass(generateAdapter = true)
data class WorldSnapshotDto(
    val schemaVersion: Int = 2,
    val genomeId: String,
    val lineageId: Long = 1L,
    val lineageGeneration: Int = 1,
    val hatchedAtEpochMs: Long,
    val lastTickEpochMs: Long,
    val lastElapsedRealtimeMs: Long = 0L,
    val tamperDetectedCount: Int = 0,
    val totalTicks: Long,
    val totalAgeMinutes: Double,
    val sleepCyclesCompleted: Int,
    val lifecycleStage: Int = 0,
    val lifespanDaysTarget: Float = 112f,
    val structuralIntegrity: Float = 1.0f,
    val alphaConsol: Float,
    val lambdaChem: Float,
    val betaCuriosity: Float,
    val thetaBreaker: Float,
    val setpointsHStar: List<Float>,
    val instinctWeights: List<Float>,
    val instinctScarShifts: List<Float>,
    val atp: Float,
    val glucose: Float,
    val pelletGlucosePending: Float = 0f,
    val pelletDigestionRemainingSec: Float = 0f,
    val cortisol: Float,
    val adrenaline: Float,
    val oxytocin: Float,
    val dopamineTonic: Float,
    val melatonin: Float,
    val loneliness: Float,
    val pain: Float,
    val warmth: Float,
    val isSleeping: Boolean,
    val isCatatonic: Boolean,
    val catatoniaCalmRecoverySec: Float = 0f,
    val scarCount: Int,
    val scarMask: Int = 0,
    val breakerTriggerCount: Int,
    val isIceSurface: Boolean,
    val microSeasonPhase: Int = 0,
    val turiX: Float,
    val turiY: Float,
    val ballX: Float,
    val ballY: Float,
    val sustainedPresenceSec: Float,
    val turingSeed: Long = 1337L,
    val turingVQuantized: List<Int> = emptyList(),
    val learnedCueWords: List<String>,
    val learnedCueLtwStrength: List<Float>,
    val stwQuantized: List<Int>,
    val ltwQuantized: List<Int>,
    val genomeBinaryHex: String = ""
)

/**
 * Pragmatic schema-validated ECS serializer (Moshi codegen + SHA-256 checksum + 256-byte genome_v1.bin).
 */
object EcsSnapshotSerializer {
    const val SCHEMA_VERSION = 2

    private val moshi: Moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter(WorldSnapshotDto::class.java)

    fun toValidatedEntity(
        world: TuriWorldSoA,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowElapsedRealtimeMs: Long = safeElapsedRealtime()
    ): WorldStateEntity {
        val stwList = ArrayList<Int>(TuriConstants.SYNAPSE_COUNT)
        val ltwList = ArrayList<Int>(TuriConstants.SYNAPSE_COUNT)
        for (i in 0 until TuriConstants.SYNAPSE_COUNT) {
            val s = safeFloat(world.stwWeights[i], -1.2f, 1.2f)
            val l = safeFloat(world.ltwWeights[i], -1.0f, 1.0f)
            stwList.add((s * 1000f).roundToInt())
            ltwList.add((l * 1000f).roundToInt())
        }
        val turingList = ArrayList<Int>(TuriConstants.TURING_GRID_SIZE)
        for (i in 0 until TuriConstants.TURING_GRID_SIZE) {
            turingList.add((safeFloat(world.turingV[i], 0f, 1f) * 1000f).roundToInt())
        }

        val genomeBinHex = bytesToHex(BinaryGenomeCodec.encode(world))

        val dto = WorldSnapshotDto(
            schemaVersion = SCHEMA_VERSION,
            genomeId = world.genomeId,
            lineageId = world.lineageId,
            lineageGeneration = world.lineageGeneration,
            hatchedAtEpochMs = world.hatchedAtEpochMs,
            lastTickEpochMs = nowEpochMs,
            lastElapsedRealtimeMs = nowElapsedRealtimeMs,
            tamperDetectedCount = world.tamperDetectedCount,
            totalTicks = world.totalTicks,
            totalAgeMinutes = if (world.totalAgeMinutes.isFinite()) world.totalAgeMinutes else 0.0,
            sleepCyclesCompleted = world.sleepCyclesCompleted,
            lifecycleStage = world.lifecycleStage,
            lifespanDaysTarget = safeFloat(world.lifespanDaysTarget, 90f, 140f),
            structuralIntegrity = safeFloat(world.structuralIntegrity, 0f, 1f),
            alphaConsol = safeFloat(world.alphaConsol, 0.005f, 0.1f),
            lambdaChem = safeFloat(world.lambdaChem, 0.2f, 1.0f),
            betaCuriosity = safeFloat(world.betaCuriosity, 0.25f, 0.75f),
            thetaBreaker = safeFloat(world.thetaBreaker, 0.82f, 0.94f),
            setpointsHStar = world.setpointsHStar.map { safeFloat(it, 0.05f, 0.95f) },
            instinctWeights = world.instinctWeights.map { safeFloat(it, 0f, 1f) },
            instinctScarShifts = world.instinctScarShifts.map { safeFloat(it, -0.5f, 0.5f) },
            atp = safeFloat(world.atp, 0f, 1f),
            glucose = safeFloat(world.glucose, 0f, 1f),
            pelletGlucosePending = safeFloat(world.pelletGlucosePending, 0f, 1f),
            pelletDigestionRemainingSec = safeFloat(world.pelletDigestionRemainingSec, 0f, 240f),
            cortisol = safeFloat(world.cortisol, 0f, 1f),
            adrenaline = safeFloat(world.adrenaline, 0f, 1f),
            oxytocin = safeFloat(world.oxytocin, 0f, 1f),
            dopamineTonic = safeFloat(world.dopamineTonic, 0f, 1f),
            melatonin = safeFloat(world.melatonin, 0f, 1f),
            loneliness = safeFloat(world.loneliness, 0f, 1f),
            pain = safeFloat(world.pain, 0f, 1f),
            warmth = safeFloat(world.warmth, 0f, 1f),
            isSleeping = world.isSleeping,
            isCatatonic = world.isCatatonic,
            catatoniaCalmRecoverySec = safeFloat(world.catatoniaCalmRecoverySec, 0f, 1200f),
            scarCount = world.scarCount,
            scarMask = world.scarMask,
            breakerTriggerCount = world.breakerTriggerCount,
            isIceSurface = world.isIceSurface,
            microSeasonPhase = world.microSeasonPhase.coerceIn(0, 3),
            turiX = safeFloat(world.posX[TuriConstants.ENTITY_TURI], 0.08f, 0.92f),
            turiY = safeFloat(world.posY[TuriConstants.ENTITY_TURI], 0.10f, 0.90f),
            ballX = safeFloat(world.posX[TuriConstants.ENTITY_BALL], 0.08f, 0.92f),
            ballY = safeFloat(world.posY[TuriConstants.ENTITY_BALL], 0.10f, 0.90f),
            sustainedPresenceSec = safeFloat(world.sustainedPresenceSec, 0f, 1e9f),
            turingSeed = world.turingSeed,
            turingVQuantized = turingList,
            learnedCueWords = world.learnedCueWords.toList(),
            learnedCueLtwStrength = world.learnedCueLtwStrength.map { safeFloat(it, 0f, 1f) },
            stwQuantized = stwList,
            ltwQuantized = ltwList,
            genomeBinaryHex = genomeBinHex
        )

        val json = adapter.toJson(dto)
        val sha = sha256Hex(json)
        return WorldStateEntity(
            id = 1,
            genomeId = dto.genomeId,
            schemaVersion = SCHEMA_VERSION,
            lastTickEpochMs = nowEpochMs,
            lastElapsedRealtimeMs = nowElapsedRealtimeMs,
            totalAgeMinutes = dto.totalAgeMinutes,
            sha256Checksum = sha,
            payloadJson = json
        )
    }

    fun restoreIntoWorld(entity: WorldStateEntity, world: TuriWorldSoA): Boolean {
        val computed = sha256Hex(entity.payloadJson)
        if (computed != entity.sha256Checksum) return false
        val dto = try {
            adapter.fromJson(entity.payloadJson)
        } catch (_: Exception) {
            return false
        } ?: return false

        SistemaEmbriologico.buildBrainTopology(world, Random(dto.hatchedAtEpochMs))
        SistemaEmbriologico.seedTuringGrid(world, Random(dto.turingSeed))
        SistemaEmbriologico.resetPlaygroundEntities(world)

        world.genomeId = dto.genomeId
        world.lineageId = dto.lineageId
        world.lineageGeneration = dto.lineageGeneration
        world.hatchedAtEpochMs = dto.hatchedAtEpochMs
        world.lastTickEpochMs = dto.lastTickEpochMs
        world.lastElapsedRealtimeMs = dto.lastElapsedRealtimeMs
        world.tamperDetectedCount = dto.tamperDetectedCount
        world.totalTicks = dto.totalTicks
        world.totalAgeMinutes = if (dto.totalAgeMinutes.isFinite()) dto.totalAgeMinutes else 0.0
        world.sleepCyclesCompleted = dto.sleepCyclesCompleted
        world.lifecycleStage = dto.lifecycleStage.coerceIn(0, TuriConstants.STAGE_MEMORIAL)
        world.lifespanDaysTarget = safeFloat(dto.lifespanDaysTarget, 90f, 140f)
        world.structuralIntegrity = safeFloat(dto.structuralIntegrity, 0f, 1f)

        // Validate and apply binary genome if present
        if (dto.genomeBinaryHex.length == BinaryGenomeCodec.GENOME_BYTE_SIZE * 2) {
            val decoded = BinaryGenomeCodec.decode(hexToBytes(dto.genomeBinaryHex))
            if (decoded != null) {
                BinaryGenomeCodec.applyToWorld(decoded, world)
            }
        } else {
            world.alphaConsol = safeFloat(dto.alphaConsol, 0.005f, 0.1f)
            world.lambdaChem = safeFloat(dto.lambdaChem, 0.2f, 1.0f)
            world.betaCuriosity = safeFloat(dto.betaCuriosity, 0.25f, 0.75f)
            world.thetaBreaker = safeFloat(dto.thetaBreaker, 0.82f, 0.94f)
            for (i in 0 until minOf(dto.setpointsHStar.size, world.setpointsHStar.size)) {
                world.setpointsHStar[i] = safeFloat(dto.setpointsHStar[i], 0.05f, 0.95f)
            }
            for (i in 0 until minOf(dto.instinctWeights.size, TuriConstants.INSTINCT_COUNT)) {
                world.instinctWeights[i] = safeFloat(dto.instinctWeights[i], 0f, 1f)
            }
            for (i in 0 until minOf(dto.instinctScarShifts.size, TuriConstants.INSTINCT_COUNT)) {
                world.instinctScarShifts[i] = safeFloat(dto.instinctScarShifts[i], -0.5f, 0.5f)
            }
            world.scarMask = dto.scarMask
            world.turingSeed = dto.turingSeed
        }

        world.atp = safeFloat(dto.atp, 0f, 1f)
        world.glucose = safeFloat(dto.glucose, 0f, 1f)
        world.pelletGlucosePending = safeFloat(dto.pelletGlucosePending, 0f, 1f)
        world.pelletDigestionRemainingSec = safeFloat(dto.pelletDigestionRemainingSec, 0f, 240f)
        world.cortisol = safeFloat(dto.cortisol, 0f, 1f)
        world.adrenaline = safeFloat(dto.adrenaline, 0f, 1f)
        world.oxytocin = safeFloat(dto.oxytocin, 0f, 1f)
        world.dopamineTonic = safeFloat(dto.dopamineTonic, 0f, 1f)
        world.melatonin = safeFloat(dto.melatonin, 0f, 1f)
        world.loneliness = safeFloat(dto.loneliness, 0f, 1f)
        world.pain = safeFloat(dto.pain, 0f, 1f)
        world.warmth = safeFloat(dto.warmth, 0f, 1f)
        world.isSleeping = dto.isSleeping
        world.isCatatonic = dto.isCatatonic
        world.catatoniaCalmRecoverySec = safeFloat(dto.catatoniaCalmRecoverySec, 0f, 1200f)
        world.scarCount = dto.scarCount
        world.breakerTriggerCount = dto.breakerTriggerCount
        world.isIceSurface = dto.isIceSurface
        world.surfaceFriction = if (dto.isIceSurface) TuriConstants.FRICTION_ICE else TuriConstants.FRICTION_MOSS
        world.microSeasonPhase = dto.microSeasonPhase.coerceIn(0, 3)
        world.sustainedPresenceSec = safeFloat(dto.sustainedPresenceSec, 0f, 1e9f)

        world.posX[TuriConstants.ENTITY_TURI] = safeFloat(dto.turiX, 0.08f, 0.92f)
        world.posY[TuriConstants.ENTITY_TURI] = safeFloat(dto.turiY, 0.10f, 0.90f)
        world.prevPosX[TuriConstants.ENTITY_TURI] = world.posX[TuriConstants.ENTITY_TURI]
        world.prevPosY[TuriConstants.ENTITY_TURI] = world.posY[TuriConstants.ENTITY_TURI]
        world.posX[TuriConstants.ENTITY_BALL] = safeFloat(dto.ballX, 0.08f, 0.92f)
        world.posY[TuriConstants.ENTITY_BALL] = safeFloat(dto.ballY, 0.10f, 0.90f)

        for (i in 0 until minOf(8, dto.learnedCueWords.size)) {
            world.learnedCueWords[i] = dto.learnedCueWords[i]
            world.learnedCueLtwStrength[i] = safeFloat(dto.learnedCueLtwStrength.getOrElse(i) { 0f }, 0f, 1f)
        }
        world.lexicalVersion++

        val turingCount = minOf(TuriConstants.TURING_GRID_SIZE, dto.turingVQuantized.size)
        for (i in 0 until turingCount) {
            world.turingV[i] = safeFloat(dto.turingVQuantized[i] / 1000f, 0f, 1f)
        }

        val synCount = minOf(TuriConstants.SYNAPSE_COUNT, dto.stwQuantized.size, dto.ltwQuantized.size)
        for (s in 0 until synCount) {
            world.stwWeights[s] = safeFloat(dto.stwQuantized[s] / 1000f, -1.2f, 1.2f)
            world.ltwWeights[s] = safeFloat(dto.ltwQuantized[s] / 1000f, -1.0f, 1.0f)
        }

        SistemaEmbriologico.initMorphologyPose(world)
        ProcessadorCerebroPlasticidade.updateTopConnectomeTracts(world)
        ProcessadorBioquimicaHomeostase.process(world, ChronicleEventBuffer(4), 0.001f)
        world.publishRenderSnapshot()
        return true
    }

    private fun safeElapsedRealtime(): Long {
        return try {
            SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            0L // Safe fallback under pure JVM unit tests
        }
    }

    private fun safeFloat(v: Float, minVal: Float, maxVal: Float): Float {
        if (v.isNaN() || v.isInfinite()) return (minVal + maxVal) * 0.5f
        return v.coerceIn(minVal, maxVal)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytesToHex(digest)
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        var i = 0
        while (i < out.size) {
            out[i] = ((Character.digit(hex[i * 2], 16) shl 4) + Character.digit(hex[i * 2 + 1], 16)).toByte()
            i++
        }
        return out
    }
}
