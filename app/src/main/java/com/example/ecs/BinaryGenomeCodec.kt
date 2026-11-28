package com.example.ecs

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * Canonical 256-byte binary genome codec (`genome_v1.bin` — Doc 4 Section 3A).
 * Layout (Big-Endian):
 *   0..3   : Magic "TURI" (4 bytes)
 *   4..5   : Schema version uint16 = 1 (2 bytes)
 *   6..13  : lineageId int64 (8 bytes)
 *   14..17 : lineageGeneration int32 (4 bytes)
 *   18..25 : hatchedAtEpochMs int64 (8 bytes)
 *   26..29 : alphaConsol float32 (4 bytes)
 *   30..33 : lambdaChem float32 (4 bytes)
 *   34..37 : betaCuriosity float32 (4 bytes)
 *   38..41 : thetaBreaker float32 (4 bytes)
 *   42..61 : setpointsHStar[5] float32 (20 bytes)
 *   62..81 : receptorWeightsW[5] float32 (20 bytes)
 *   82..157: instinctWeights[19] float32 (76 bytes)
 *   158..233: instinctScarShifts[19] float32 (76 bytes)
 *   234..237: scarMask int32 (4 bytes)
 *   238..241: lifespanDaysTarget float32 (4 bytes)
 *   242..249: turingSeed int64 (8 bytes)
 *   250..251: reserved uint16 = 0 (2 bytes)
 *   252..255: CRC-32 uint32 over bytes 0..251 (4 bytes)
 * Total: exactly 256 bytes.
 */
object BinaryGenomeCodec {
    const val GENOME_BYTE_SIZE = 256
    const val SCHEMA_VERSION: Short = 1
    private val MAGIC = byteArrayOf(0x54, 0x55, 0x52, 0x49) // "TURI"

    data class DecodedGenome(
        val version: Int,
        val lineageId: Long,
        val lineageGeneration: Int,
        val hatchedAtEpochMs: Long,
        val alphaConsol: Float,
        val lambdaChem: Float,
        val betaCuriosity: Float,
        val thetaBreaker: Float,
        val setpointsHStar: FloatArray,
        val receptorWeightsW: FloatArray,
        val instinctWeights: FloatArray,
        val instinctScarShifts: FloatArray,
        val scarMask: Int,
        val lifespanDaysTarget: Float,
        val turingSeed: Long,
        val crc32: Long
    )

    fun encode(world: TuriWorldSoA): ByteArray {
        val buf = ByteBuffer.allocate(GENOME_BYTE_SIZE).order(ByteOrder.BIG_ENDIAN)
        buf.put(MAGIC)
        buf.putShort(SCHEMA_VERSION)
        buf.putLong(world.lineageId)
        buf.putInt(world.lineageGeneration)
        buf.putLong(world.hatchedAtEpochMs)
        buf.putFloat(world.alphaConsol)
        buf.putFloat(world.lambdaChem)
        buf.putFloat(world.betaCuriosity)
        buf.putFloat(world.thetaBreaker)
        for (i in 0 until 5) buf.putFloat(world.setpointsHStar[i])
        for (i in 0 until 5) buf.putFloat(world.receptorWeightsW[i])
        for (i in 0 until TuriConstants.INSTINCT_COUNT) buf.putFloat(world.instinctWeights[i])
        for (i in 0 until TuriConstants.INSTINCT_COUNT) buf.putFloat(world.instinctScarShifts[i])
        buf.putInt(world.scarMask)
        buf.putFloat(world.lifespanDaysTarget)
        buf.putLong(world.turingSeed)
        buf.putShort(0) // reserved

        val bytes = buf.array()
        val crc = CRC32()
        crc.update(bytes, 0, GENOME_BYTE_SIZE - 4)
        buf.putInt(crc.value.toInt())
        return bytes
    }

    fun decode(bytes: ByteArray): DecodedGenome? {
        if (bytes.size != GENOME_BYTE_SIZE) return null
        for (i in 0 until 4) {
            if (bytes[i] != MAGIC[i]) return null
        }

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        buf.position(GENOME_BYTE_SIZE - 4)
        val storedCrc = buf.int.toLong() and 0xFFFFFFFFL

        val crc = CRC32()
        crc.update(bytes, 0, GENOME_BYTE_SIZE - 4)
        if (crc.value != storedCrc) return null

        buf.position(4)
        val version = buf.short.toInt() and 0xFFFF
        if (version != SCHEMA_VERSION.toInt()) return null

        val lineageId = buf.long
        val lineageGeneration = buf.int
        val hatchedAt = buf.long
        val alphaConsol = buf.float
        val lambdaChem = buf.float
        val betaCuriosity = buf.float
        val thetaBreaker = buf.float

        val hStar = FloatArray(5) { buf.float }
        val recW = FloatArray(5) { buf.float }
        val instincts = FloatArray(TuriConstants.INSTINCT_COUNT) { buf.float }
        val scars = FloatArray(TuriConstants.INSTINCT_COUNT) { buf.float }
        val scarMask = buf.int
        val lifespanDays = buf.float
        val turingSeed = buf.long

        return DecodedGenome(
            version = version,
            lineageId = lineageId,
            lineageGeneration = lineageGeneration,
            hatchedAtEpochMs = hatchedAt,
            alphaConsol = alphaConsol,
            lambdaChem = lambdaChem,
            betaCuriosity = betaCuriosity,
            thetaBreaker = thetaBreaker,
            setpointsHStar = hStar,
            receptorWeightsW = recW,
            instinctWeights = instincts,
            instinctScarShifts = scars,
            scarMask = scarMask,
            lifespanDaysTarget = lifespanDays,
            turingSeed = turingSeed,
            crc32 = storedCrc
        )
    }

    fun applyToWorld(decoded: DecodedGenome, world: TuriWorldSoA) {
        world.lineageId = decoded.lineageId
        world.lineageGeneration = decoded.lineageGeneration
        world.hatchedAtEpochMs = decoded.hatchedAtEpochMs
        world.alphaConsol = decoded.alphaConsol
        world.lambdaChem = decoded.lambdaChem
        world.betaCuriosity = decoded.betaCuriosity
        world.thetaBreaker = decoded.thetaBreaker
        System.arraycopy(decoded.setpointsHStar, 0, world.setpointsHStar, 0, 5)
        System.arraycopy(decoded.receptorWeightsW, 0, world.receptorWeightsW, 0, 5)
        System.arraycopy(decoded.instinctWeights, 0, world.instinctWeights, 0, TuriConstants.INSTINCT_COUNT)
        System.arraycopy(decoded.instinctScarShifts, 0, world.instinctScarShifts, 0, TuriConstants.INSTINCT_COUNT)
        world.scarMask = decoded.scarMask
        world.lifespanDaysTarget = decoded.lifespanDaysTarget
        world.turingSeed = decoded.turingSeed
    }

    fun formatCrcHex(bytes: ByteArray): String {
        if (bytes.size != GENOME_BYTE_SIZE) return "INVALID"
        val buf = ByteBuffer.wrap(bytes, GENOME_BYTE_SIZE - 4, 4).order(ByteOrder.BIG_ENDIAN)
        val v = buf.int.toLong() and 0xFFFFFFFFL
        return v.toString(16).uppercase().padStart(8, '0')
    }
}
