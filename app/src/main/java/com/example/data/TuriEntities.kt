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
    val lastElapsedRealtimeMs: Long,
    val totalAgeMinutes: Double,
    val sha256Checksum: String,
    val payloadJson: String
)

/**
 * Strictly append-only episodic Field Gospel autobiography of Turi's finite, irreversible existence.
 */
@Entity(tableName = "episodic_chronicle")
data class EpisodicMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMs: Long,
    val ageMinutes: Double,
    val title: String,
    val detail: String,
    val phenotypicTag: String,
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

// ============================================================================
// 5 Additive Narrative Tables (Doc 4 Sprint 1 — Emergent Narrative Engine)
// ============================================================================

/** Table 1: Quantized physiological/cognitive boundary crossings drained from ChronicleEventBuffer. */
@Entity(tableName = "chronicle_events")
data class ChronicleEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val lineageId: Long,
    val tick: Long,
    val timestampEpochMs: Long,
    val eventCode: Int,
    val intensity: Float,
    val auxInt: Int,
    val auxFloat: Float,
    val tagMask: Int
)

/** Table 2: Directed causal links inferred by CausalChroniclerProcessor. */
@Entity(tableName = "causal_edges")
data class CausalEdgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceEventId: Long,
    val targetEventId: Long,
    val relation: String, // "triggered" | "enabled" | "mitigated" | "escalated"
    val confidence: Float,
    val timestampEpochMs: Long
)

/** Table 3: Citizen Sleeper-inspired Diegetic Clocks (4..8 segments). */
@Entity(tableName = "narrative_clocks")
data class NarrativeClockEntity(
    @PrimaryKey val clockId: String,
    val title: String,
    val category: String,
    val segmentsFilled: Int,
    val segmentsTotal: Int,
    val state: String, // "active" | "completed" | "archived"
    val description: String,
    val lastUpdatedMs: Long
)

/** Table 4: Active Winnow foreshadowing hooks & surfaced QBN Field Protocols. */
@Entity(tableName = "active_hooks")
data class ActiveHookEntity(
    @PrimaryKey val hookId: String,
    val patternId: String,
    val storyletId: String,
    val state: String, // "in_progress" | "surfaced" | "resolved"
    val salienceScore: Int,
    val timesShown: Int,
    val lastShownEpochMs: Long,
    val title: String,
    val body: String,
    val optionALabel: String,
    val optionACode: Int,
    val optionBLabel: String,
    val optionBCode: Int,
    val optionCLabel: String,
    val optionCCode: Int
)

/**
 * Table 5: Outer Wilds Rumor Mode Discovery Map (4 Constellations, 16 Nodes).
 * PERSISTS ACROSS LINEAGES as permanent ethological knowledge unlocked by the creator!
 */
@Entity(tableName = "taxonomy_discoveries")
data class TaxonomyDiscoveryEntity(
    @PrimaryKey val nodeId: String,
    val constellation: String,
    val title: String,
    val stage: String, // "unknown" | "rumor" | "observed" | "understood"
    val clinicalHypothesis: String,
    val evidenceCount: Int,
    val linkedNodeIds: String, // comma-separated neighbor IDs
    val updatedAtMs: Long
)

/**
 * Frozen Memorial Archive preserving deceased lineages' epitaphs & genetic CRC-32.
 */
@Entity(tableName = "memorial_archives")
data class MemorialArchiveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val genomeId: String,
    val lineageGeneration: Int,
    val hatchedAtEpochMs: Long,
    val archivedAtEpochMs: Long,
    val totalAgeDays: Float,
    val sleepCyclesCompleted: Int,
    val scarCount: Int,
    val genomeCrcHex: String,
    val dominantDomain: String,
    val epitaphSummary: String
)
