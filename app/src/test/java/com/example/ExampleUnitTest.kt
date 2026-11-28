package com.example

import com.example.data.EcsSnapshotSerializer
import com.example.ecs.ProcessadorSincronizacaoOffline
import com.example.ecs.SistemaEmbriologico
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    }

    @Test
    fun ecsSerializer_roundTripAndChecksumValidation() {
        val world = TuriWorldSoA()
        SistemaEmbriologico.hatch(world, seed = 99L)
        world.atp = 0.42f
        world.scarCount = 2

        val entity = EcsSnapshotSerializer.toValidatedEntity(world)
        val restoredWorld = TuriWorldSoA()
        assertTrue(EcsSnapshotSerializer.restoreIntoWorld(entity, restoredWorld))
        assertEquals(world.genomeId, restoredWorld.genomeId)
        assertEquals(2, restoredWorld.scarCount)
        assertEquals(TuriConstants.SYNAPSE_COUNT, restoredWorld.stwWeights.size)

        // Tampered payload must fail SHA-256 verification
        val tampered = entity.copy(payloadJson = entity.payloadJson.replace("0.42", "0.99"))
        assertFalse(EcsSnapshotSerializer.restoreIntoWorld(tampered, TuriWorldSoA()))
    }
}
