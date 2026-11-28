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
    @Query("SELECT * FROM world_state_current WHERE id = 1 LIMIT 1")
    suspend fun getCurrentWorldState(): WorldStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCurrentWorldState(entity: WorldStateEntity)

    @Query("SELECT * FROM episodic_chronicle ORDER BY timestampEpochMs DESC LIMIT 60")
    fun observeChronicle(): Flow<List<EpisodicMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendEpisodicMemory(memory: EpisodicMemoryEntity)

    @Query("SELECT * FROM synaptic_scars ORDER BY timestampEpochMs DESC")
    fun observeScars(): Flow<List<SynapticScarEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendScar(scar: SynapticScarEntity)
}

@Database(
    entities = [
        WorldStateEntity::class,
        EpisodicMemoryEntity::class,
        SynapticScarEntity::class
    ],
    version = 1,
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
                ).build().also { INSTANCE = it }
            }
        }
    }
}

/**
 * Repository Pattern abstracting Room SQLite.
 * Strictly enforces lifecycle-only snapshot writes and irreversible append-only life chronicle.
 */
class TuriRepository(private val dao: TuriDao) {
    val chronicle: Flow<List<EpisodicMemoryEntity>> = dao.observeChronicle()
    val scars: Flow<List<SynapticScarEntity>> = dao.observeScars()

    suspend fun loadCurrentWorld(): WorldStateEntity? = withContext(Dispatchers.IO) {
        dao.getCurrentWorldState()
    }

    suspend fun saveLifecycleSnapshot(world: TuriWorldSoA) = withContext(Dispatchers.IO) {
        val entity = EcsSnapshotSerializer.toValidatedEntity(world)
        dao.saveCurrentWorldState(entity)
    }

    suspend fun recordEpisodic(
        title: String,
        detail: String,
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
}
