package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.BioacousticEngine
import com.example.audio.HapticGrammarEngine
import com.example.data.ActiveHookEntity
import com.example.data.EcsSnapshotSerializer
import com.example.data.EpisodicMemoryEntity
import com.example.data.MemorialArchiveEntity
import com.example.data.NarrativeClockEntity
import com.example.data.SynapticScarEntity
import com.example.data.TaxonomyDiscoveryEntity
import com.example.data.TuriDatabase
import com.example.data.TuriRepository
import com.example.ecs.BinaryGenomeCodec
import com.example.ecs.CatchUpReport
import com.example.ecs.ChronicleEventBuffer
import com.example.ecs.ProcessadorBioquimicaHomeostase
import com.example.ecs.ProcessadorCerebroPlasticidade
import com.example.ecs.ProcessadorFisicaParque
import com.example.ecs.ProcessadorInferenciaCuriosidade
import com.example.ecs.ProcessadorMorfologiaCinematica
import com.example.ecs.ProcessadorSincronizacaoOffline
import com.example.ecs.ProcessadorTransducaoMarkov
import com.example.ecs.RamEventJournal
import com.example.ecs.RenderFrame
import com.example.ecs.SensoryRingBuffer
import com.example.ecs.SistemaEmbriologico
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.example.narrative.FieldGospelRenderer
import com.example.narrative.NarrativeEngine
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

enum class TuriTab {
    MIRROR,
    MYCELIUM,
    MARKOV,
    GENOME
}

sealed interface TuriBootState {
    data object Loading : TuriBootState
    data class CatchingUp(val done: Int, val total: Int) : TuriBootState
    data class CatchUpSummary(
        val report: CatchUpReport,
        val threeFactualLines: List<String>
    ) : TuriBootState
    data object Running : TuriBootState
}

data class LearnedCueEntry(
    val word: String,
    val strength: Float
)

class TuriViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TuriDatabase.getInstance(application)
    private val repository = TuriRepository(database.turiDao())
    private val narrativeEngine = NarrativeEngine(repository)

    val world = TuriWorldSoA()
    val sensoryRingBuffer = SensoryRingBuffer(128)
    val chronicleEventBuffer = ChronicleEventBuffer(64)
    val ramJournal = RamEventJournal(256)

    private val bioacousticEngine = BioacousticEngine()
    private val hapticEngine = HapticGrammarEngine(application)

    private val sensors = AndroidMarkovSensors(
        context = application,
        ringBuffer = sensoryRingBuffer,
        onBatteryLowFlush = { flushSnapshotNow() }
    )

    private val _bootState = MutableStateFlow<TuriBootState>(TuriBootState.Loading)
    val bootState: StateFlow<TuriBootState> = _bootState.asStateFlow()

    private val _selectedTab = MutableStateFlow(TuriTab.MIRROR)
    val selectedTab: StateFlow<TuriTab> = _selectedTab.asStateFlow()

    private val _renderTick = MutableStateFlow(0L)
    val renderTick: StateFlow<Long> = _renderTick.asStateFlow()

    private val _sensorsEnabled = MutableStateFlow(true)
    val sensorsEnabled: StateFlow<Boolean> = _sensorsEnabled.asStateFlow()

    private val _audioMuted = MutableStateFlow(false)
    val audioMuted: StateFlow<Boolean> = _audioMuted.asStateFlow()

    private val _godModeVisible = MutableStateFlow(false)
    val godModeVisible: StateFlow<Boolean> = _godModeVisible.asStateFlow()

    private val _lastSavedEpochMs = MutableStateFlow(0L)
    val lastSavedEpochMs: StateFlow<Long> = _lastSavedEpochMs.asStateFlow()

    private val _lastSavedSha256 = MutableStateFlow("")
    val lastSavedSha256: StateFlow<String> = _lastSavedSha256.asStateFlow()

    private val _journalCount = MutableStateFlow(0)
    val journalCount: StateFlow<Int> = _journalCount.asStateFlow()

    private val _lexicalEntries = MutableStateFlow<List<LearnedCueEntry>>(emptyList())
    val lexicalEntries: StateFlow<List<LearnedCueEntry>> = _lexicalEntries.asStateFlow()

    val chronicle: StateFlow<List<EpisodicMemoryEntity>> = repository.chronicle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val scars: StateFlow<List<SynapticScarEntity>> = repository.scars
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val narrativeClocks: StateFlow<List<NarrativeClockEntity>> = repository.narrativeClocks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeHooks: StateFlow<List<ActiveHookEntity>> = repository.activeHooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taxonomyDiscoveries: StateFlow<List<TaxonomyDiscoveryEntity>> = repository.taxonomyDiscoveries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memorialArchives: StateFlow<List<MemorialArchiveEntity>> = repository.memorialArchives
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hasLightSensor: Boolean get() = sensors.hasLightSensor
    val hasAccelSensor: Boolean get() = sensors.hasAccelSensor

    private var simJob: Job? = null
    private var chronicleJob: Job? = null
    private var lastAudioSeqProcessed = 0
    private var lastHapticSeqProcessed = 0
    private var lastLexicalVersion = -1
    private var godModeTapCount = 0
    private var lastGodTapMs = 0L

    init {
        bioacousticEngine.start()
        bootOrganism()
    }

    private fun bootOrganism() {
        viewModelScope.launch(Dispatchers.Default) {
            narrativeEngine.bootstrapIfNeeded()

            val existing = repository.loadCurrentWorld()
            if (existing == null || !EcsSnapshotSerializer.restoreIntoWorld(existing, world)) {
                SistemaEmbriologico.hatch(world)
                val sha = repository.saveLifecycleSnapshot(world)
                _lastSavedEpochMs.value = System.currentTimeMillis()
                _lastSavedSha256.value = sha
                val domains = FieldGospelRenderer.classifyPhenotypicDomains(world).joinToString(" · ") { it.label }
                repository.recordEpisodic(
                    title = "ECLOSÃO // ${world.genomeId}",
                    detail = "Genoma de 256 bytes inicializado (α=${"%.3f".format(world.alphaConsol)}, β=${"%.2f".format(world.betaCuriosity)}, θ=${"%.2f".format(world.thetaBreaker)}). Fase de calibração basal de 7 dias iniciada.",
                    phenotypicTag = domains,
                    ageMinutes = 0.0,
                    discomfort = world.driveDiscomfortD,
                    isTrauma = false
                )
                narrativeEngine.runStorySifterAndSelectProtocol(world, forceSurface = true)
                refreshLexicalSnapshot()
                _bootState.value = TuriBootState.Running
                startSimulationLoops()
            } else {
                _lastSavedEpochMs.value = existing.lastTickEpochMs
                _lastSavedSha256.value = existing.sha256Checksum
                val nowEpoch = System.currentTimeMillis()
                val nowMono = SystemClock.elapsedRealtime()
                val (trustedElapsedMs, tamperDetected) = ProcessadorSincronizacaoOffline.computeTrustedElapsedMs(
                    savedEpochMs = existing.lastTickEpochMs,
                    savedElapsedRealtimeMs = existing.lastElapsedRealtimeMs,
                    nowEpochMs = nowEpoch,
                    nowElapsedRealtimeMs = nowMono
                )

                refreshLexicalSnapshot()

                if (tamperDetected || trustedElapsedMs >= 120_000L) {
                    val totalEst = ((trustedElapsedMs / 60_000L).toInt()).coerceIn(1, 43_200)
                    _bootState.value = TuriBootState.CatchingUp(0, totalEst)
                    val report = ProcessadorSincronizacaoOffline.runEulerCatchUp(
                        world = world,
                        elapsedMs = trustedElapsedMs,
                        chronicleBuffer = chronicleEventBuffer,
                        clockTamperDetected = tamperDetected
                    ) { done, total ->
                        _bootState.value = TuriBootState.CatchingUp(done, total)
                    }
                    narrativeEngine.drainAndProcess(world, chronicleEventBuffer)
                    val threeLines = FieldGospelRenderer.renderCatchUpThreeLines(report, world)
                    _bootState.value = TuriBootState.CatchUpSummary(report, threeLines)
                    // Play reunion wake haptic
                    if (!tamperDetected && report.epochsSimulated >= 10) {
                        hapticEngine.play(TuriConstants.HAPTIC_REUNION_WAKE, 0.65f)
                    }
                } else {
                    _bootState.value = TuriBootState.Running
                }
                startSimulationLoops()
            }
        }
    }

    fun acknowledgeCatchUp() {
        _bootState.value = TuriBootState.Running
    }

    fun selectTab(tab: TuriTab) {
        _selectedTab.value = tab
    }

    fun onAppResumed() {
        if (_sensorsEnabled.value) {
            sensors.start()
        }
        bioacousticEngine.start()
    }

    fun onAppPausedOrStopped() {
        sensors.stop()
        flushSnapshotNow()
    }

    fun onToggleSensors(enabled: Boolean) {
        _sensorsEnabled.value = enabled
        if (enabled) sensors.start() else sensors.stop()
    }

    fun onToggleAudioMuted() {
        val next = !_audioMuted.value
        _audioMuted.value = next
        bioacousticEngine.isMuted = next
    }

    /**
     * Hidden 7-tap Modo Deus trigger (Doc 4 Sprint 1): never clutters the clinical UI!
     */
    fun onOrganismTitleTapped() {
        val now = System.currentTimeMillis()
        if (now - lastGodTapMs > 1800L) {
            godModeTapCount = 1
        } else {
            godModeTapCount++
        }
        lastGodTapMs = now
        if (godModeTapCount >= 7) {
            godModeTapCount = 0
            _godModeVisible.value = !_godModeVisible.value
            hapticEngine.play(TuriConstants.HAPTIC_PET_TICK, 0.5f)
        }
    }

    fun dismissGodMode() {
        _godModeVisible.value = false
    }

    // Strict Markov Blanket UI dispatchers (all enter SensoryRingBuffer!)
    fun onTerrarioTouchStill(nx: Float, ny: Float) {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_TOUCH_STILL, nx, ny)
    }

    fun onTerrarioTouchPet(nx: Float, ny: Float) {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_TOUCH_PET, nx, ny)
    }

    fun onTerrarioTouchJab(nx: Float, ny: Float) {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_TOUCH_JAB, nx, ny)
    }

    fun onDropFood(nx: Float = 0.50f, ny: Float = 0.30f) {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_DROP_FOOD, nx, ny)
    }

    fun onImpulseToy(entityId: Int, vx: Float, vy: Float) {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_IMPULSE_TOY, entityId.toFloat(), vx, vy)
    }

    fun onToggleSurface() {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_TOGGLE_SURFACE)
    }

    fun onToggleSleep() {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_REQUEST_SLEEP)
    }

    fun onSetPresenceMode(mode: Int) {
        sensoryRingBuffer.enqueuePrimitive(TuriConstants.EVENT_PRESENCE_PULSE, mode.toFloat())
    }

    fun onEmitAuditoryCue(text: String) {
        if (text.isNotBlank()) {
            sensoryRingBuffer.enqueue(TuriConstants.EVENT_AUDITORY_CUE, text = text)
        }
    }

    fun onResolveHookChoice(hook: ActiveHookEntity, actionCode: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            narrativeEngine.resolveHookChoice(hook, actionCode, sensoryRingBuffer)
        }
    }

    /**
     * Sprint 5: Archives a deceased lineage (STAGE_MEMORIAL) and hatches Generation N+1
     * while strictly preserving Taxonomy Discoveries across generations!
     */
    fun onHatchNewLineageAfterMemorial() {
        viewModelScope.launch(Dispatchers.Default) {
            val memorial = FieldGospelRenderer.buildMemorialArchive(world)
            val nextGen = world.lineageGeneration + 1
            repository.archiveLineageAndPrepareNewGeneration(memorial)
            SistemaEmbriologico.hatch(world, seed = System.currentTimeMillis(), generation = nextGen)
            narrativeEngine.bootstrapIfNeeded()
            val sha = repository.saveLifecycleSnapshot(world)
            _lastSavedEpochMs.value = System.currentTimeMillis()
            _lastSavedSha256.value = sha
            val domains = FieldGospelRenderer.classifyPhenotypicDomains(world).joinToString(" · ") { it.label }
            repository.recordEpisodic(
                title = "NOVA LINHAGEM // GEN $nextGen (${world.genomeId})",
                detail = "Eclodido preservando o mapa taxonômico das linhagens anteriores. Novo genoma CRC-32: ${genomeCrcHex()}.",
                phenotypicTag = domains,
                ageMinutes = 0.0,
                discomfort = world.driveDiscomfortD,
                isTrauma = false
            )
            narrativeEngine.runStorySifterAndSelectProtocol(world, forceSurface = true)
            refreshLexicalSnapshot()
            _renderTick.value = world.totalTicks
        }
    }

    fun genomeCrcHex(): String = BinaryGenomeCodec.formatCrcHex(BinaryGenomeCodec.encode(world))

    fun currentRenderFrame(): RenderFrame = world.readRenderSnapshot()

    fun flushSnapshotNow() {
        viewModelScope.launch(Dispatchers.IO) {
            if (_bootState.value == TuriBootState.Running || _bootState.value is TuriBootState.CatchUpSummary) {
                narrativeEngine.drainAndProcess(world, chronicleEventBuffer)
                val sha = repository.saveLifecycleSnapshot(world)
                ramJournal.clear()
                _journalCount.value = 0
                _lastSavedEpochMs.value = System.currentTimeMillis()
                _lastSavedSha256.value = sha
            }
        }
    }

    private fun refreshLexicalSnapshot() {
        val list = mutableListOf<LearnedCueEntry>()
        for (i in 0 until 8) {
            val w = world.learnedCueWords[i]
            if (w.isNotEmpty()) {
                list.add(LearnedCueEntry(w, world.learnedCueLtwStrength[i]))
            }
        }
        _lexicalEntries.value = list
        lastLexicalVersion = world.lexicalVersion
    }

    private fun startSimulationLoops() {
        if (simJob != null) return
        if (_sensorsEnabled.value) sensors.start()

        // Main ECS fixed-timestep loop (adapts to ADPF targetSimHz: 15 Hz / 10 Hz / 5 Hz)
        simJob = viewModelScope.launch(Dispatchers.Default) {
            var tickCounter = 0L
            while (isActive) {
                val targetHz = world.targetSimHz.coerceIn(5, 15)
                val stepMs = 1000L / targetHz
                val dt = 1f / targetHz
                val stepStart = System.nanoTime()

                world.totalTicks++
                world.lastTickEpochMs = System.currentTimeMillis()

                // 1. Markov Blanket Sensory Transduction
                ProcessadorTransducaoMarkov.process(world, sensoryRingBuffer, chronicleEventBuffer, ramJournal, dt)

                // 2. Biochemistry, Homeostasis, Rolling Baselines & Pain Circuit-Breaker
                ProcessadorBioquimicaHomeostase.process(world, chronicleEventBuffer, dt)

                // 3. 2D Playground Physics & 4 Archetypes
                ProcessadorFisicaParque.process(world, chronicleEventBuffer, dt)

                // 4. Procedural Morphology Kinematics (2-block core, 6-seg spine, 4 filaments, 6-layer eyes)
                ProcessadorMorfologiaCinematica.process(world, dt)

                // 5. 900-Neuron 10-Lobe Brain & Dual-Weight STW/LTW Plasticity + Turing Sleep Step
                ProcessadorCerebroPlasticidade.process(world, chronicleEventBuffer, dt)

                // 6. Decoupled 3 Hz Active Inference G(pi) & 30s Oudeyer LP(t)
                val cogDivider = (targetHz / 3).coerceAtLeast(1)
                if (tickCounter % cogDivider == 0L) {
                    ProcessadorInferenciaCuriosidade.process(world, chronicleEventBuffer, dt * cogDivider)
                }

                // 7. Lock-Free AtomicReference Primitive Snapshot Publish (Zero Allocation!)
                world.publishRenderSnapshot()
                _renderTick.value = world.totalTicks
                _journalCount.value = ramJournal.totalRecorded

                // Auto-suspend accelerometer during sleep (Doc 4 Section 3B)
                sensors.setOrganismSleeping(world.isSleeping || world.isEstivating)

                // Poll one-shot Audio & Haptic primitive triggers
                val frame = world.readRenderSnapshot()
                if (frame.audioEventSeq != lastAudioSeqProcessed) {
                    lastAudioSeqProcessed = frame.audioEventSeq
                    bioacousticEngine.trigger(
                        code = frame.audioEventCode,
                        paramA = frame.audioEventParamA,
                        paramB = frame.audioEventParamB,
                        lifecycleStage = frame.lifecycleStage,
                        cortisol = frame.cortisol
                    )
                }
                if (frame.hapticEventSeq != lastHapticSeqProcessed) {
                    lastHapticSeqProcessed = frame.hapticEventSeq
                    hapticEngine.play(frame.hapticEventCode, frame.hapticEventIntensity)
                }
                if (world.lexicalVersion != lastLexicalVersion) {
                    refreshLexicalSnapshot()
                }

                tickCounter++
                val elapsedMs = (System.nanoTime() - stepStart) / 1_000_000L
                val sleepMs = (stepMs - elapsedMs).coerceAtLeast(8L)
                delay(sleepMs)
            }
        }

        // Asynchronous 6-Layer Narrative Chronicle drainer (runs gently every 1.8s off the physics thread)
        chronicleJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(1800L)
                if (chronicleEventBuffer.pendingCount() > 0) {
                    narrativeEngine.drainAndProcess(world, chronicleEventBuffer)
                }
            }
        }
    }

    override fun onCleared() {
        sensors.stop()
        simJob?.cancel()
        chronicleJob?.cancel()
        bioacousticEngine.stopAndRelease()
        super.onCleared()
    }
}
