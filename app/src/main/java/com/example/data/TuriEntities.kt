package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Single-row atomic ECS world snapshot (id = 1 always).
 * Written ONLY on destructive Android lifecycle events (onPause/onStop/ACTION_BATTERY_LOW)
 * to protect flash NAND longevity. Strictly NO rollback checkpoints exist.
 */
@Entity(tableName = "world_state_current")
data class WorldStateEntity(
    @PrimaryKey val id: Int = 1,
    val genomeId: String,
    val schemaVersion: Int,
    val lastTickEpochMs: Long,
    val totalAgeMinutes: Double,
    val sha256Checksum: String,
    val payloadJson: String
)

/**
 * Strictly append-only episodic autobiography of Turi's finite, irreversible existence.
 */
@Entity(tableName = "episodic_chronicle")
data class EpisodicMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMs: Long,
    val ageMinutes: Double,
    val title: String,
    val detail: String,
    val discomfortAtEvent: Float,
    val isTrauma: Boolean
)

/**
 * Permanent irreversible scars carved by the synaptic hardware fuse (theta_breaker).
 */
@Entity(tableName = "synaptic_scars")
data class SynapticScarEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMs: Long,
    val instinctIndex: Int,
    val instinctName: String,
    val permanentShift: Float,
    val cause: String
)
