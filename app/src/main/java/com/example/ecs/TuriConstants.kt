package com.example.ecs

object TuriConstants {
    // Brain topology inspired by Creatures (~900 neurons across 10 specialized lobes)
    const val NEURON_COUNT = 900
    const val LOBE_COUNT = 10
    const val DRIVE_NEURON_COUNT = 16
    const val ACTIVE_DRIVE_COUNT = 13
    const val INSTINCT_COUNT = 19
    const val SYNAPSE_COUNT = 2400
    const val TOP_CONNECTOME_TRACTS = 25
    const val SPARKLINE_SAMPLES = 32
    const val SPINE_SEGMENTS = 6
    const val FILAMENT_COUNT = 4
    const val TURING_GRID_DIM = 8
    const val TURING_GRID_SIZE = TURING_GRID_DIM * TURING_GRID_DIM // 64
    const val BASELINE_BIOMARKER_COUNT = 5 // ATP, Cortisol, Oxytocin, LP(t), Loneliness

    // Lifecycle Stages (Doc 4 Section 2A)
    const val STAGE_NEONATE = 0
    const val STAGE_JUVENILE = 1
    const val STAGE_ADULT = 2
    const val STAGE_SENESCENT = 3
    const val STAGE_MEMORIAL = 4

    val STAGE_LABELS = arrayOf(
        "NEONATO",
        "JUVENIL",
        "ADULTO",
        "SENESCENTE",
        "MEMORIAL"
    )

    // IEC 60601-1-8 Clinical Alert Hierarchy
    const val IEC_NOMINAL = 0
    const val IEC_AMBER = 1
    const val IEC_RED = 2

    val IEC_LABELS = arrayOf(
        "NOMINAL",
        "ATENÇÃO",
        "CRÍTICO"
    )

    // Lobes (10 lobes summing to 900 neurons)
    const val LOBE_PERCEPTION = 0      // 120 neurons: sensory transduced features
    const val LOBE_DRIVES = 1          // 60 neurons (16 active): homeostatic drives
    const val LOBE_CONCEPTS = 2        // 180 neurons: sparse 1..3 perception combinations
    const val LOBE_ATTENTION = 3       // 60 neurons: object & caregiver focus
    const val LOBE_DECISION_WTA = 4    // 80 neurons: Winner-Takes-All action selection
    const val LOBE_WORLD_MODEL = 5     // 120 neurons: forward predictive model M
    const val LOBE_META_CURIOSITY = 6  // 80 neurons: Oudeyer meta-model MM & LP(t)
    const val LOBE_EMOTIONAL = 7       // 60 neurons: oxytocin / cortisol / fear modulation
    const val LOBE_MOTOR = 8           // 80 neurons: locomotion & manipulation
    const val LOBE_PREVERBAL = 9       // 60 neurons: vocal babbling & lexical co-occurrence

    val LOBE_NAMES = arrayOf(
        "PERCEPÇÃO",
        "PULSÕES",
        "CONCEITOS",
        "ATENÇÃO",
        "DECISÃO WTA",
        "MODELO MUNDO",
        "META-LP(t)",
        "EMOCIONAL",
        "MOTOR",
        "PRÉ-VERBAL"
    )

    val LOBE_SHORT_NAMES = arrayOf(
        "PERC",
        "PULS",
        "CONC",
        "ATEN",
        "WTA",
        "MUND",
        "LP(t)",
        "EMOC",
        "MOTR",
        "VOCL"
    )

    val LOBE_SIZES = intArrayOf(120, 60, 180, 60, 80, 120, 80, 60, 80, 60)

    val DRIVE_NAMES = arrayOf(
        "FOME_ATP",
        "DOR",
        "CALOR",
        "FRIO",
        "MEDO",
        "FADIGA",
        "SOLIDÃO",
        "CURIOSIDADE",
        "EXCESSO",
        "AGITAÇÃO",
        "APEGO",
        "VIGÍLIA",
        "CALMA",
        "RESERVA_1",
        "RESERVA_2",
        "RESERVA_3"
    )

    val INSTINCT_NAMES = arrayOf(
        "BUSCAR_GLICOSE_FOME",
        "AVERSÃO_EXCESSO",
        "RECUO_IMPACTO",
        "EXPLORAR_NOVIDADE",
        "ATRAÇÃO_CALOR_TOQUE",
        "CONSOLIDAÇÃO_SONO",
        "VIGILÂNCIA_AGITAÇÃO",
        "CHAMADO_SOLIDÃO",
        "PERSEGUIR_BOLA",
        "ACIONAR_ALAVANCA",
        "ESCUTAR_SINO",
        "TESTAR_ATRITO",
        "ALINHAMENTO_PRESENÇA",
        "BALBUCIO_EXPLORATÓRIO",
        "ECO_AUDITIVO",
        "POUPAR_ATP_CRÍTICO",
        "CONGELAR_SOB_MEDO",
        "RETORNAR_AO_NINHO",
        "DESPERTAR_LUZ"
    )

    // Physics & Playground SoA entities
    const val MAX_ENTITIES = 12
    const val ENTITY_TURI = 0
    const val ENTITY_BALL = 1
    const val ENTITY_LEVER = 2
    const val ENTITY_BELL = 3
    const val FIRST_FOOD_SLOT = 4 // Slots 4..11 are food pellets (pooled, zero allocation)

    // Affordance types
    const val AFFORDANCE_NONE = 0
    const val AFFORDANCE_SELF = 1
    const val AFFORDANCE_EDIBLE = 2
    const val AFFORDANCE_BOUNCY_TOY = 3
    const val AFFORDANCE_MECHANICAL_LEVER = 4
    const val AFFORDANCE_RESONANT_BELL = 5

    // Action Policies (Active Inference & WTA Decision)
    const val POLICY_COUNT = 6
    const val POLICY_FORAGE_EAT = 0
    const val POLICY_PLAY_BALL = 1
    const val POLICY_PULL_LEVER = 2
    const val POLICY_RING_BELL = 3
    const val POLICY_SEEK_PRESENCE = 4
    const val POLICY_REST_SLEEP = 5

    val POLICY_NAMES = arrayOf(
        "FORRAGEAR_ATP",
        "EXPLORAR_BOLA",
        "TESTAR_ALAVANCA",
        "TOCAR_SINO",
        "BUSCAR_PRESENÇA",
        "CONSOLIDAR_SONO"
    )

    // Sensory Event Types (Strict Markov Blanket Ring Buffer)
    const val EVENT_NONE = 0
    const val EVENT_TOUCH_WARMTH = 1
    const val EVENT_DROP_FOOD = 2
    const val EVENT_IMPULSE_TOY = 3
    const val EVENT_AUDITORY_CUE = 4
    const val EVENT_SENSOR_LIGHT = 5
    const val EVENT_SENSOR_ACCEL = 6
    const val EVENT_SENSOR_BATTERY = 7
    const val EVENT_PRESENCE_PULSE = 8
    const val EVENT_TOGGLE_SURFACE = 9
    const val EVENT_REQUEST_SLEEP = 10
    const val EVENT_TOUCH_JAB = 11
    const val EVENT_TOUCH_STILL = 12
    const val EVENT_TOUCH_PET = 13
    const val EVENT_SENSOR_MUSIC = 14
    const val EVENT_SENSOR_THERMAL = 15
    const val EVENT_QBN_INTERVENTION = 16

    // QBN Intervention Subcodes (routed strictly via EVENT_QBN_INTERVENTION)
    const val QBN_ACTION_QUIET_VIGIL = 1
    const val QBN_ACTION_OFFER_NUTRIENT = 2
    const val QBN_ACTION_COOLING_SHADE = 3
    const val QBN_ACTION_TOGGLE_SUBSTRATE = 4
    const val QBN_ACTION_HARMONIC_CHIME = 5
    const val QBN_ACTION_REST_PROTOCOL = 6

    // Presence / Shared Attention Contexts (Non-gamified real presence)
    const val PRESENCE_NONE = 0
    const val PRESENCE_CODING = 1
    const val PRESENCE_MUSIC = 2
    const val PRESENCE_STUDY = 3
    const val PRESENCE_NIGHT_WATCH = 4

    val PRESENCE_LABELS = arrayOf(
        "SILÊNCIO",
        "VIGÍLIA",
        "MÚSICA",
        "ESTUDO",
        "NOTURNO"
    )

    // Micro-Seasons (Non-punitive environmental drift modulated by genetic temperament)
    const val SEASON_CALM = 0
    const val SEASON_CONDENSATION = 1
    const val SEASON_WARM_DRIFT = 2
    const val SEASON_STILLNESS = 3

    val SEASON_LABELS = arrayOf(
        "EQUILÍBRIO",
        "CONDENSAÇÃO",
        "DERIVA TÉRMICA",
        "QUIETUDE"
    )

    // Quantized Chronicle Event Codes (emitted into zero-alloc ChronicleEventBuffer)
    const val CHRON_NONE = 0
    const val CHRON_ATP_LOW_BREACH = 1
    const val CHRON_CORTISOL_SPIKE = 2
    const val CHRON_LP_LEAP = 3
    const val CHRON_LEVER_LIGHT_CAUSALITY = 4
    const val CHRON_SLEEP_CONSOLIDATED = 5
    const val CHRON_MUSIC_RITUAL = 6
    const val CHRON_THERMAL_ESTIVATION = 7
    const val CHRON_BREAKER_SCAR = 8
    const val CHRON_CATATONIA_RECOVERED = 9
    const val CHRON_LEXICAL_COOCCURRENCE = 10
    const val CHRON_OVERFEED_AVERSION = 11
    const val CHRON_STAGE_TRANSITION = 12
    const val CHRON_MEMORIAL_TRANSITION = 13
    const val CHRON_REUNION_CATCHUP = 14
    const val CHRON_BELL_RESONANCE = 15

    // Narrative Tag Bitmasks (zero-allocation tags on ChronicleEventBuffer)
    const val TAG_METABOLIC = 1 shl 0
    const val TAG_CURIOSITY = 1 shl 1
    const val TAG_PRESENCE = 1 shl 2
    const val TAG_TRAUMA = 1 shl 3
    const val TAG_THERMAL = 1 shl 4
    const val TAG_ACOUSTIC = 1 shl 5
    const val TAG_PLASTICITY = 1 shl 6
    const val TAG_CAUSALITY = 1 shl 7

    // Haptic Grammar Event Codes (Doc 2 / Doc 4: 5 surgical patterns)
    const val HAPTIC_NONE = 0
    const val HAPTIC_PET_TICK = 1        // Low Tick smooth pet cadence
    const val HAPTIC_COLLISION_THUD = 2  // Thud 0.5 / 0.7 / 1.0
    const val HAPTIC_VIGIL_BREATH = 3    // Gentle breath pulse
    const val HAPTIC_REUNION_WAKE = 4    // Slow Rise + Quick Fall
    const val HAPTIC_BREAKER_DOUBLE = 5  // Solemn double pulse (~120ms gap)

    // Bioacoustic DSP Trigger Codes
    const val AUDIO_NONE = 0
    const val AUDIO_VOCAL_BABBLE = 1
    const val AUDIO_BALL_THUD = 2
    const val AUDIO_BELL_CHIME = 3
    const val AUDIO_LEVER_CLICK = 4
    const val AUDIO_PELLET_DROP = 5
    const val AUDIO_BREAKER_SIGH = 6

    // Fixed Timestep Frequencies
    const val PHYSICS_HZ = 15
    const val PHYSICS_DT = 1f / PHYSICS_HZ
    const val COGNITIVE_DIVIDER = 5 // 15 Hz / 5 = 3 Hz Active Inference & LP(t)

    // Surface friction modes
    const val FRICTION_MOSS = 0.24f
    const val FRICTION_ICE = 0.04f

    // Babble category codes (mapped without allocating Strings in RenderFrame)
    const val BABBLE_CAT_CALM = 0
    const val BABBLE_CAT_CURIOUS = 1
    const val BABBLE_CAT_HUNGRY = 2
    const val BABBLE_CAT_DISTRESS = 3
    const val BABBLE_CAT_SLEEP = 4
    const val BABBLE_CAT_CATATONIA = 5

    val BABBLE_CALM = arrayOf("mu..u", "ta-ri", "o-lo", "bii..", "na-na", "lu-u")
    val BABBLE_CURIOUS = arrayOf("ka-ta?", "bo-la?", "ti-ti!", "pi-ru?", "ra-ka!")
    val BABBLE_HUNGRY = arrayOf("nha..", "ma..m", "uu-gh", "ko-ko..")
    val BABBLE_DISTRESS = arrayOf("krr..z", "ss-t..", "...n", "gh..x")
    val BABBLE_SLEEP = arrayOf("z..zz", "m..mm", "s..tw", "l..tw")

    fun resolveBabbleText(category: Int, variant: Int): String {
        val idx = (variant and 0x7FFFFFFF)
        return when (category) {
            BABBLE_CAT_CATATONIA -> "...[0x00]..."
            BABBLE_CAT_SLEEP -> BABBLE_SLEEP[idx % BABBLE_SLEEP.size]
            BABBLE_CAT_DISTRESS -> BABBLE_DISTRESS[idx % BABBLE_DISTRESS.size]
            BABBLE_CAT_HUNGRY -> BABBLE_HUNGRY[idx % BABBLE_HUNGRY.size]
            BABBLE_CAT_CURIOUS -> BABBLE_CURIOUS[idx % BABBLE_CURIOUS.size]
            else -> BABBLE_CALM[idx % BABBLE_CALM.size]
        }
    }

    // Biomarker Names for Personal Baseline Bands (p25-p50-p75)
    val BIOMARKER_NAMES = arrayOf(
        "ATP",
        "CORTISOL",
        "OCITOCINA",
        "LP(t)",
        "SOLIDÃO"
    )

    // 4 Discovery Constellations (Outer Wilds Rumor Mode)
    const val CONSTELLATION_METABOLISM = "METABOLISMO"
    const val CONSTELLATION_CURIOSITY = "CURIOSIDADE"
    const val CONSTELLATION_PRESENCE = "PRESENÇA"
    const val CONSTELLATION_PLASTICITY = "PLASTICIDADE"
}
