package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.ecs.TuriWorldSoA
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Dao
interface TuriDao {
    // World Snapshot (single row id = 1)
    @Query("SELECT * FROM world_state_current WHERE id = 1 LIMIT 1")
    suspend fun getCurrentWorldState(): WorldStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCurrentWorldState(entity: WorldStateEntity)

    // Episodic Field Gospels
    @Query("SELECT * FROM episodic_chronicle ORDER BY timestampEpochMs DESC LIMIT 80")
    fun observeChronicle(): Flow<List<EpisodicMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendEpisodicMemory(memory: EpisodicMemoryEntity)

    @Query("DELETE FROM episodic_chronicle")
    suspend fun clearEpisodicMemories()

    // Irreversible Scars
    @Query("SELECT * FROM synaptic_scars ORDER BY timestampEpochMs DESC")
    fun observeScars(): Flow<List<SynapticScarEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendScar(scar: SynapticScarEntity)

    @Query("DELETE FROM synaptic_scars")
    suspend fun clearScars()

    // Table 1: Chronicle Events
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChronicleEvent(event: ChronicleEventEntity): Long

    @Query("SELECT * FROM chronicle_events ORDER BY id DESC LIMIT 40")
    suspend fun getRecentChronicleEvents(): List<ChronicleEventEntity>

    @Query("DELETE FROM chronicle_events")
    suspend fun clearChronicleEvents()

    // Table 2: Causal Edges
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCausalEdge(edge: CausalEdgeEntity)

    @Query("SELECT * FROM causal_edges ORDER BY id DESC LIMIT 40")
    fun observeCausalEdges(): Flow<List<CausalEdgeEntity>>

    @Query("DELETE FROM causal_edges")
    suspend fun clearCausalEdges()

    // Table 3: Narrative Diegetic Clocks
    @Query("SELECT * FROM narrative_clocks ORDER BY state ASC, lastUpdatedMs DESC")
    fun observeNarrativeClocks(): Flow<List<NarrativeClockEntity>>

    @Query("SELECT * FROM narrative_clocks")
    suspend fun getAllClocks(): List<NarrativeClockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClock(clock: NarrativeClockEntity)

    @Query("DELETE FROM narrative_clocks")
    suspend fun clearNarrativeClocks()

    // Table 4: Active Hooks / QBN Field Protocols
    @Query("SELECT * FROM active_hooks ORDER BY lastShownEpochMs DESC")
    fun observeActiveHooks(): Flow<List<ActiveHookEntity>>

    @Query("SELECT * FROM active_hooks")
    suspend fun getAllHooks(): List<ActiveHookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHook(hook: ActiveHookEntity)

    @Query("DELETE FROM active_hooks")
    suspend fun clearActiveHooks()

    // Table 5: Taxonomy Discoveries (PERSISTS ACROSS LINEAGES!)
    @Query("SELECT * FROM taxonomy_discoveries ORDER BY constellation ASC, nodeId ASC")
    fun observeTaxonomyDiscoveries(): Flow<List<TaxonomyDiscoveryEntity>>

    @Query("SELECT * FROM taxonomy_discoveries")
    suspend fun getAllTaxonomyDiscoveries(): List<TaxonomyDiscoveryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxonomyDiscovery(discovery: TaxonomyDiscoveryEntity)

    // Memorial Archives (Frozen Lineage Epitaphs)
    @Query("SELECT * FROM memorial_archives ORDER BY archivedAtEpochMs DESC")
    fun observeMemorialArchives(): Flow<List<MemorialArchiveEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMemorialArchive(memorial: MemorialArchiveEntity)
}

@Database(
    entities = [
        WorldStateEntity::class,
        EpisodicMemoryEntity::class,
        SynapticScarEntity::class,
        ChronicleEventEntity::class,
        CausalEdgeEntity::class,
        NarrativeClockEntity::class,
        ActiveHookEntity::class,
        TaxonomyDiscoveryEntity::class,
        MemorialArchiveEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TuriDatabase : RoomDatabase() {
    abstract fun turiDao(): TuriDao

    companion object {
        @Volatile
        private var INSTANCE: TuriDatabase? = null

        fun getInstance(context: Context): TuriDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TuriDatabase::class.java,
                    "turi_organism.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

/**
 * Repository Pattern abstracting Room SQLite.
 * Strictly enforces lifecycle-only ECS snapshot writes, additive narrative journaling,
 * and cross-lineage preservation of Taxonomy Discoveries & Memorial Archives.
 */
class TuriRepository(private val dao: TuriDao) {
    val chronicle: Flow<List<EpisodicMemoryEntity>> = dao.observeChronicle()
    val scars: Flow<List<SynapticScarEntity>> = dao.observeScars()
    val causalEdges: Flow<List<CausalEdgeEntity>> = dao.observeCausalEdges()
    val narrativeClocks: Flow<List<NarrativeClockEntity>> = dao.observeNarrativeClocks()
    val activeHooks: Flow<List<ActiveHookEntity>> = dao.observeActiveHooks()
    val taxonomyDiscoveries: Flow<List<TaxonomyDiscoveryEntity>> = dao.observeTaxonomyDiscoveries()
    val memorialArchives: Flow<List<MemorialArchiveEntity>> = dao.observeMemorialArchives()

    suspend fun loadCurrentWorld(): WorldStateEntity? = withContext(Dispatchers.IO) {
        dao.getCurrentWorldState()
    }

    suspend fun saveLifecycleSnapshot(world: TuriWorldSoA): String = withContext(Dispatchers.IO) {
        val entity = EcsSnapshotSerializer.toValidatedEntity(world)
        dao.saveCurrentWorldState(entity)
        entity.sha256Checksum
    }

    suspend fun recordEpisodic(
        title: String,
        detail: String,
        phenotypicTag: String,
        ageMinutes: Double,
        discomfort: Float,
        isTrauma: Boolean
    ) = withContext(Dispatchers.IO) {
        dao.appendEpisodicMemory(
            EpisodicMemoryEntity(
                timestampEpochMs = System.currentTimeMillis(),
                ageMinutes = ageMinutes,
                title = title,
                detail = detail,
                phenotypicTag = phenotypicTag,
                discomfortAtEvent = discomfort,
                isTrauma = isTrauma
            )
        )
    }

    suspend fun recordScar(
        instinctIndex: Int,
        instinctName: String,
        shift: Float,
        cause: String
    ) = withContext(Dispatchers.IO) {
        dao.appendScar(
            SynapticScarEntity(
                timestampEpochMs = System.currentTimeMillis(),
                instinctIndex = instinctIndex,
                instinctName = instinctName,
                permanentShift = shift,
                cause = cause
            )
        )
    }

    suspend fun insertChronicleEvent(event: ChronicleEventEntity): Long = withContext(Dispatchers.IO) {
        dao.insertChronicleEvent(event)
    }

    suspend fun getRecentChronicleEvents(): List<ChronicleEventEntity> = withContext(Dispatchers.IO) {
        dao.getRecentChronicleEvents()
    }

    suspend fun insertCausalEdge(edge: CausalEdgeEntity) = withContext(Dispatchers.IO) {
        dao.insertCausalEdge(edge)
    }

    suspend fun getAllClocks(): List<NarrativeClockEntity> = withContext(Dispatchers.IO) {
        dao.getAllClocks()
    }

    suspend fun upsertClock(clock: NarrativeClockEntity) = withContext(Dispatchers.IO) {
        dao.upsertClock(clock)
    }

    suspend fun getAllHooks(): List<ActiveHookEntity> = withContext(Dispatchers.IO) {
        dao.getAllHooks()
    }

    suspend fun upsertHook(hook: ActiveHookEntity) = withContext(Dispatchers.IO) {
        dao.upsertHook(hook)
    }

    suspend fun getAllTaxonomyDiscoveries(): List<TaxonomyDiscoveryEntity> = withContext(Dispatchers.IO) {
        dao.getAllTaxonomyDiscoveries()
    }

    suspend fun upsertTaxonomyDiscovery(discovery: TaxonomyDiscoveryEntity) = withContext(Dispatchers.IO) {
        dao.upsertTaxonomyDiscovery(discovery)
    }

    /**
     * Archives the deceased lineage into Memorial Archives and clears operational tables
     * for a new hatching while STRICTLY PRESERVING `taxonomy_discoveries` across lineages!
     */
    suspend fun archiveLineageAndPrepareNewGeneration(memorial: MemorialArchiveEntity) = withContext(Dispatchers.IO) {
        dao.insertMemorialArchive(memorial)
        dao.clearChronicleEvents()
        dao.clearCausalEdges()
        dao.clearNarrativeClocks()
        dao.clearActiveHooks()
        dao.clearEpisodicMemories()
        dao.clearScars()
    }
}
