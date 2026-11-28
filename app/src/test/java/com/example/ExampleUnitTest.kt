package com.example

import com.example.data.EcsSnapshotSerializer
import com.example.ecs.BinaryGenomeCodec
import com.example.ecs.ProcessadorSincronizacaoOffline
import com.example.ecs.SistemaEmbriologico
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.example.narrative.FieldGospelRenderer
import com.example.narrative.NarrativeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun eulerCatchUp_10Hours_remainsNumericallyStable() {
        val world = TuriWorldSoA()
        SistemaEmbriologico.hatch(world, seed = 42L)

        // 10 hours = 600 Euler epochs
        val report = ProcessadorSincronizacaoOffline.runEulerCatchUp(
            world = world,
            elapsedMs = 10L * 60L * 60_000L
        )

        assertEquals(600, report.epochsSimulated)
        assertFalse(world.atp.isNaN())
        assertFalse(world.cortisol.isNaN())
        assertFalse(world.driveDiscomfortD.isNaN())
        assertTrue(world.atp in 0f..1f)
        assertTrue(world.loneliness in 0f..1f)

        // Splash Catch-Up contract: ALWAYS emits exactly 3 factual Field Gospel lines
        val lines = FieldGospelRenderer.renderCatchUpThreeLines(report, world)
        assertEquals(3, lines.size)
        assertTrue(lines.all { it.isNotBlank() })
    }

    @Test
    fun ecsSerializer_roundTripAndChecksumValidation() {
        val world = TuriWorldSoA()
        SistemaEmbriologico.hatch(world, seed = 99L)
        world.atp = 0.42f
        world.scarCount = 2
        world.scarMask = 0b11

        val entity = EcsSnapshotSerializer.toValidatedEntity(world)
        val restoredWorld = TuriWorldSoA()
        assertTrue(EcsSnapshotSerializer.restoreIntoWorld(entity, restoredWorld))
        assertEquals(world.genomeId, restoredWorld.genomeId)
        assertEquals(2, restoredWorld.scarCount)
        assertEquals(0b11, restoredWorld.scarMask)
        assertEquals(TuriConstants.SYNAPSE_COUNT, restoredWorld.stwWeights.size)

        // Tampered payload must fail SHA-256 verification
        val tampered = entity.copy(payloadJson = entity.payloadJson.replace("0.42", "0.99"))
        assertFalse(EcsSnapshotSerializer.restoreIntoWorld(tampered, TuriWorldSoA()))
    }

    @Test
    fun binaryGenomeCodec_256Bytes_andCrc32Integrity() {
        val world = TuriWorldSoA()
        SistemaEmbriologico.hatch(world, seed = 777L, generation = 3)
        world.scarMask = 0b101

        val encoded = BinaryGenomeCodec.encode(world)
        assertEquals(BinaryGenomeCodec.GENOME_BYTE_SIZE, encoded.size)
        assertEquals(256, encoded.size)

        val decoded = BinaryGenomeCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(777L, decoded!!.lineageId)
        assertEquals(3, decoded.lineageGeneration)
        assertEquals(0b101, decoded.scarMask)
        assertEquals(world.thetaBreaker, decoded.thetaBreaker, 0.0001f)

        // Flip 1 byte -> CRC-32 must reject corruption
        val corrupted = encoded.copyOf()
        corrupted[40] = (corrupted[40].toInt() xor 0xFF).toByte()
        assertNull(BinaryGenomeCodec.decode(corrupted))
    }

    @Test
    fun antiTamperingClockGuard_rejectsNegativeClockRollback() {
        val savedEpoch = 1_750_000_000_000L
        val savedMono = 500_000L

        // User rolls system clock backward by 3 hours
        val (elapsedMs, tampered) = ProcessadorSincronizacaoOffline.computeTrustedElapsedMs(
            savedEpochMs = savedEpoch,
            savedElapsedRealtimeMs = savedMono,
            nowEpochMs = savedEpoch - 3L * 3_600_000L,
            nowElapsedRealtimeMs = savedMono + 60_000L
        )

        assertTrue(tampered)
        assertEquals(0L, elapsedMs)

        // Ensure catch-up clamps dt = 0 and never reverts state
        val world = TuriWorldSoA()
        SistemaEmbriologico.hatch(world, seed = 101L)
        val initialAtp = world.atp
        val report = ProcessadorSincronizacaoOffline.runEulerCatchUp(
            world = world,
            elapsedMs = elapsedMs,
            clockTamperDetected = tampered
        )
        assertTrue(report.clockTamperDetected)
        assertEquals(0, report.epochsSimulated)
        assertEquals(initialAtp, world.atp, 0.0001f)
        assertEquals(1, world.tamperDetectedCount)
    }

    @Test
    fun narrativeSpaceAudit_verifiesReachabilityCoverageAndClockBounds() {
        val audit = NarrativeEngine.verifyNarrativeSpace()
        assertTrue("Unreachable storylets: ${audit.unreachableStoryletIds}", audit.allStoryletsReachable)
        assertTrue("Unreachable taxonomy nodes: ${audit.unreachableTaxonomyIds}", audit.allTaxonomyNodesReachable)
        assertTrue(
            "Expected >= 3 eligible storylets in every valid state, got ${audit.minEligibleStoryletsInAnyState}",
            audit.minEligibleStoryletsInAnyState >= 3
        )
        assertTrue("Diegetic clocks outside 4..8 segments / 3..21 cycles pacing bounds", audit.allClocksWithinPacingBounds)
    }
}
