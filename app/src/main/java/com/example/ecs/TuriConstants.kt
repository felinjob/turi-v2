package com.example.ecs

object TuriConstants {
    // Brain topology inspired by Creatures (~900 neurons across 10 specialized lobes)
    const val NEURON_COUNT = 900
    const val LOBE_COUNT = 10
    const val DRIVE_NEURON_COUNT = 16
    const val ACTIVE_DRIVE_COUNT = 13
    const val INSTINCT_COUNT = 19
    const val SYNAPSE_COUNT = 2400

    // Lobes (10 lobes summing to 900 neurons)
    const val LOBE_PERCEPTION = 0      // 120 neurons: sensory transduced features
    const val LOBE_DRIVES = 1          // 16 neurons (padded in lobe map to 60): homeostatic drives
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

    // Sensory Event Types (Markov Blanket Ring Buffer)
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

    // Presence / Shared Attention Contexts (Non-gamified real presence)
    const val PRESENCE_NONE = 0
    const val PRESENCE_CODING = 1
    const val PRESENCE_MUSIC = 2
    const val PRESENCE_STUDY = 3
    const val PRESENCE_NIGHT_WATCH = 4

    val PRESENCE_LABELS = arrayOf(
        "SILÊNCIO",
        "CODANDO",
        "MÚSICA",
        "ESTUDO",
        "MADRUGADA"
    )

    // Fixed Timestep Frequencies
    const val PHYSICS_HZ = 15
    const val PHYSICS_DT = 1f / PHYSICS_HZ
    const val COGNITIVE_DIVIDER = 5 // 15 Hz / 5 = 3 Hz Active Inference & LP(t)

    // Surface friction modes
    const val FRICTION_MOSS = 0.24f
    const val FRICTION_ICE = 0.04f

    // Pre-verbal syllabic pool (Stage 1 Sensory-Motor Babbling)
    val BABBLE_CALM = arrayOf("mu..u", "ta-ri", "o-lo", "bii..", "na-na", "lu-u")
    val BABBLE_CURIOUS = arrayOf("ka-ta?", "bo-la?", "ti-ti!", "pi-ru?", "ra-ka!")
    val BABBLE_HUNGRY = arrayOf("nha..", "ma..m", "uu-gh", "ko-ko..")
    val BABBLE_DISTRESS = arrayOf("krr..z", "ss-t..", "...n", "gh..x")
    val BABBLE_SLEEP = arrayOf("z..zz", "m..mm", "s..tw", "l..tw")
}
