package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EcsSnapshotSerializer
import com.example.data.EpisodicMemoryEntity
import com.example.data.SynapticScarEntity
import com.example.data.TuriDatabase
import com.example.data.TuriRepository
import com.example.ecs.CatchUpReport
import com.example.ecs.ProcessadorBioquimicaHomeostase
import com.example.ecs.ProcessadorCerebroPlasticidade
import com.example.ecs.ProcessadorFisicaParque
import com.example.ecs.ProcessadorInferenciaCuriosidade
import com.example.ecs.ProcessadorSincronizacaoOffline
import com.example.ecs.ProcessadorTransducaoMarkov
import com.example.ecs.RamEventJournal
import com.example.ecs.RenderFrame
import com.example.ecs.SensoryRingBuffer
import com.example.ecs.SistemaEmbriologico
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.example.sensors.AndroidMarkovSensors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface TuriBootState {
    data object Hatching : TuriBootState
    data class CatchingUp(val epochsDone: Int, val epochsTotal: Int) : TuriBootState
    data class CatchUpSummary(val report: CatchUpReport, val genomeId: String) : TuriBootState
    data object Running : TuriBootState
}

enum class TuriTab {
    MIRROR,
    MYCELIUM,
    MARKOV,
    GENOME
}

class TuriViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TuriRepository =
        TuriRepository(TuriDatabase.getInstance(application).turiDao())

    // Pre-allocated SoA memory bank (allocated ONCE for Turi's entire life)
    val world = TuriWorldSoA()
    private val sensoryRingBuffer = SensoryRingBuffer(capacity = 128)
    private val ramJournal = RamEventJournal(capacity = 256)

    private val sensors = AndroidMarkovSensors(
        context = application,
        ringBuffer = sensoryRingBuffer,
        onBatteryLowFlush = { persistLifecycleSnapshot() }
    )

    private val _bootState = MutableStateFlow<TuriBootState>(TuriBootState.Hatching)
    val bootState: StateFlow<TuriBootState> = _bootState.asStateFlow()

    private val _selectedTab = MutableStateFlow(TuriTab.MIRROR)
    val selectedTab: StateFlow<TuriTab> = _selectedTab.asStateFlow()

    // Lock-free monotonic tick counter signaling Compose to read the pre-allocated RenderFrame
    private val _renderTick = MutableStateFlow(0L)
    val renderTick: StateFlow<Long> = _renderTick.asStateFlow()

    private val _sensorsEnabled = MutableStateFlow(true)
    val sensorsEnabled: StateFlow<Boolean> = _sensorsEnabled.asStateFlow()

    private val _lastSavedEpochMs = MutableStateFlow(0L)
    val lastSavedEpochMs: StateFlow<Long> = _lastSavedEpochMs.asStateFlow()

    private val _journalCount = MutableStateFlow(0)
    val journalCount: StateFlow<Int> = _journalCount.asStateFlow()

    val chronicle: StateFlow<List<EpisodicMemoryEntity>> = repository.chronicle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scars: StateFlow<List<SynapticScarEntity>> = repository.scars
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasLightSensor: Boolean get() = sensors.hasLightSensor
    val hasAccelSensor: Boolean get() = sensors.hasAccelSensor

    private var simJob: Job? = null
    private var isBootstrapped = false

    init {
        bootstrapOrganism()
    }

    fun currentRenderFrame(): RenderFrame = world.readRenderSnapshot()

    fun selectTab(tab: TuriTab) {
        _selectedTab.value = tab
    }

    fun acknowledgeCatchUp() {
        _bootState.value = TuriBootState.Running
        startSimulationLoop()
    }

    private fun bootstrapOrganism() {
        viewModelScope.launch {
            val saved = repository.loadCurrentWorld()
            if (saved == null) {
                // Embryological hatching: allocate and initialize once
                withContext(Dispatchers.Default) {
                    SistemaEmbriologico.hatch(world)
                }
                repository.saveLifecycleSnapshot(world)
                _lastSavedEpochMs.value = System.currentTimeMillis()
                repository.recordEpisodic(
                    title = "ECLOSÃO // ${world.genomeId}",
                    detail = "Sistema Embriológico alocou 900 neurónios em 10 lóbulos SoA. Fase 1: Sensório-Motor & Balbucio iniciada.",
                    ageMinutes = 0.0,
                    discomfort = world.driveDiscomfortD,
                    isTrauma = false
                )
                isBootstrapped = true
                delay(750L) // Brief visceral oscilloscope reveal on first hatch
                _bootState.value = TuriBootState.Running
                startSimulationLoop()
            } else {
                val restored = withContext(Dispatchers.Default) {
                    EcsSnapshotSerializer.restoreIntoWorld(saved, world)
                }
                if (!restored) {
                    // Corrupted checksum fallback -> hatch fresh organism and log failure
                    withContext(Dispatchers.Default) {
                        SistemaEmbriologico.hatch(world)
                    }
                    repository.recordEpisodic(
                        title = "COLAPSO DE INTEGRIDADE // NOVA ECLOSÃO",
                        detail = "Checksum SHA-256 inválido detectado. Novo organismo ${world.genomeId} eclodido.",
                        ageMinutes = 0.0,
                        discomfort = world.driveDiscomfortD,
                        isTrauma = true
                    )
                    repository.saveLifecycleSnapshot(world)
                    isBootstrapped = true
                    _bootState.value = TuriBootState.Running
                    startSimulationLoop()
                } else {
                    _lastSavedEpochMs.value = saved.lastTickEpochMs
                    val elapsedMs = (System.currentTimeMillis() - saved.lastTickEpochMs).coerceAtLeast(0L)
                    val elapsedMin = (elapsedMs / 60_000L).toInt()
                    if (elapsedMin >= 1) {
                        _bootState.value = TuriBootState.CatchingUp(0, elapsedMin)
                        val report = withContext(Dispatchers.Default) {
                            ProcessadorSincronizacaoOffline.runEulerCatchUp(
                                world = world,
                                elapsedMs = elapsedMs,
                                onEpochProgress = { done, total ->
                                    _bootState.value = TuriBootState.CatchingUp(done, total)
                                }
                            )
                        }
                        drainPendingChronicleAndScars()
                        repository.recordEpisodic(
                            title = "DESPERTAR // ${report.epochsSimulated} ÉPOCAS DE EULER",
                            detail = "Ausência de ${report.elapsedMinutes} min integrada. Ciclos de sono: ${report.sleepCyclesOccurred}, cicatrizes: ${report.scarsTriggered}.",
                            ageMinutes = world.totalAgeMinutes,
                            discomfort = world.driveDiscomfortD,
                            isTrauma = report.scarsTriggered > 0
                        )
                        repository.saveLifecycleSnapshot(world)
                        _lastSavedEpochMs.value = System.currentTimeMillis()
                        isBootstrapped = true
                        _bootState.value = TuriBootState.CatchUpSummary(report, world.genomeId)
                    } else {
                        isBootstrapped = true
                        _bootState.value = TuriBootState.Running
                        startSimulationLoop()
                    }
                }
            }
            if (_sensorsEnabled.value) {
                sensors.start()
            }
        }
    }

    /**
     * Multi-Rate Fixed-Timestep Engine (15 Hz physics/biochem/plasticity, 3 Hz Active Inference/LP).
     * Mutates pre-allocated SoA arrays strictly in-place. Zero per-tick heap allocations.
     */
    private fun startSimulationLoop() {
        if (simJob?.isActive == true) return
        simJob = viewModelScope.launch(Dispatchers.Default) {
            val stepMs = 1000L / TuriConstants.PHYSICS_HZ
            var subCounter = 0
            while (isActive) {
                val loopStart = System.currentTimeMillis()
                val dt = TuriConstants.PHYSICS_DT

                // 1. Markov Blanket Sensory Transduction
                ProcessadorTransducaoMarkov.process(world, sensoryRingBuffer, ramJournal, dt)
                // 2. Homeostatic Biochemistry & Synaptic Hardware Fuse (theta_breaker)
                ProcessadorBioquimicaHomeostase.process(world, dt)
                // 3. 2D Playground Fixed-Timestep Physics & Friction
                ProcessadorFisicaParque.process(world, dt)
                // 4. 900-Neuron 10-Lobe Propagation & Dual-Weight STW/LTW Plasticity
                ProcessadorCerebroPlasticidade.process(world, dt)

                // 5. Decoupled 3 Hz Cognitive Planner (Active Inference G(pi) & Oudeyer LP(t))
                subCounter++
                if (subCounter >= TuriConstants.COGNITIVE_DIVIDER) {
                    subCounter = 0
                    ProcessadorInferenciaCuriosidade.process(world, dt * TuriConstants.COGNITIVE_DIVIDER)
                }

                world.totalTicks++
                world.lastTickEpochMs = loopStart
                world.publishRenderSnapshot()

                _renderTick.value = world.totalTicks
                _journalCount.value = ramJournal.totalRecorded

                // Drain rare episodic/scar milestones asynchronously
                if (world.pendingEpisodicTitle.isNotEmpty() || world.pendingScarInstinctIndex != -1) {
                    drainPendingChronicleAndScars()
                }

                val elapsed = System.currentTimeMillis() - loopStart
                val sleepMs = (stepMs - elapsed).coerceAtLeast(8L)
                delay(sleepMs)
            }
        }
    }

    private fun drainPendingChronicleAndScars() {
        val epTitle = world.pendingEpisodicTitle
        val epDetail = world.pendingEpisodicDetail
        val scarIdx = world.pendingScarInstinctIndex
        val scarShift = world.pendingScarShift
        val scarCause = world.pendingScarCause
        val age = world.totalAgeMinutes
        val discomfort = world.driveDiscomfortD

        world.pendingEpisodicTitle = ""
        world.pendingEpisodicDetail = ""
        world.pendingScarInstinctIndex = -1
        world.pendingScarShift = 0f
        world.pendingScarCause = ""

        viewModelScope.launch(Dispatchers.IO) {
            if (scarIdx in 0 until TuriConstants.INSTINCT_COUNT) {
                repository.recordScar(
                    instinctIndex = scarIdx,
                    instinctName = TuriConstants.INSTINCT_NAMES[scarIdx],
                    shift = scarShift,
                    cause = scarCause
                )
            }
            if (epTitle.isNotEmpty()) {
                repository.recordEpisodic(
                    title = epTitle,
                    detail = epDetail,
                    ageMinutes = age,
                    discomfort = discomfort,
                    isTrauma = scarIdx != -1
                )
            }
        }
    }

    // --- Lifecycle Hooks (Flash-Safe Persistence: ONLY onPause / onStop / BatteryLow) ---

    fun onAppResumed() {
        if (_sensorsEnabled.value) {
            sensors.start()
        }
        if (isBootstrapped && _bootState.value == TuriBootState.Running) {
            startSimulationLoop()
        }
    }

    fun onAppPausedOrStopped() {
        sensors.stop()
        simJob?.cancel()
        simJob = null
        persistLifecycleSnapshot()
    }

    fun persistLifecycleSnapshot() {
        if (!isBootstrapped) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveLifecycleSnapshot(world)
            ramJournal.clear()
            _lastSavedEpochMs.value = System.currentTimeMillis()
            _journalCount.value = 0
        }
    }

    override fun onCleared() {
        sensors.stop()
        simJob?.cancel()
        super.onCleared()
    }

    // --- Markov Blanket User Interactions (Strictly via SensoryRingBuffer!) ---

    fun onTerrarioTouch(normX: Float, normY: Float) {
        sensoryRingBuffer.enqueue(TuriConstants.EVENT_TOUCH_WARMTH, a = normX, b = normY)
    }

    fun onDropFood(normX: Float, normY: Float) {
        sensoryRingBuffer.enqueue(TuriConstants.EVENT_DROP_FOOD, a = normX, b = normY)
    }

    fun onImpulseToy(entityId: Int, vx: Float, vy: Float) {
        sensoryRingBuffer.enqueue(
            TuriConstants.EVENT_IMPULSE_TOY,
            a = entityId.toFloat(),
            b = vx,
            c = vy
        )
    }

    fun onEmitAuditoryCue(text: String) {
        if (text.isNotBlank()) {
            sensoryRingBuffer.enqueue(TuriConstants.EVENT_AUDITORY_CUE, text = text)
        }
    }

    fun onToggleSurface() {
        sensoryRingBuffer.enqueue(TuriConstants.EVENT_TOGGLE_SURFACE)
    }

    fun onToggleSleep() {
        sensoryRingBuffer.enqueue(TuriConstants.EVENT_REQUEST_SLEEP)
    }

    fun onSetPresenceMode(mode: Int) {
        sensoryRingBuffer.enqueue(TuriConstants.EVENT_PRESENCE_PULSE, a = mode.toFloat())
    }

    fun onToggleSensors(enabled: Boolean) {
        _sensorsEnabled.value = enabled
        if (enabled) sensors.start() else sensors.stop()
    }
}
