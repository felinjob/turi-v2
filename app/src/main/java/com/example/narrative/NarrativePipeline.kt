package com.example.narrative

import com.example.data.ActiveHookEntity
import com.example.data.CausalEdgeEntity
import com.example.data.ChronicleEventEntity
import com.example.data.MemorialArchiveEntity
import com.example.data.NarrativeClockEntity
import com.example.data.TaxonomyDiscoveryEntity
import com.example.data.TuriRepository
import com.example.ecs.BinaryGenomeCodec
import com.example.ecs.CatchUpReport
import com.example.ecs.ChronicleEventBuffer
import com.example.ecs.SensoryRingBuffer
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import kotlin.math.abs

/**
 * 6-Layer Emergent Narrative Pipeline (Doc 3 & Doc 4):
 * - Strictly honors the Markov Blanket: NEVER mutates STW/LTW or H_t directly!
 *   All QBN protocol decisions route exclusively via SensoryRingBuffer.
 * - Operates asynchronously off the 15 Hz simulation loop by draining ChronicleEventBuffer.
 */

enum class PhenotypicDomain(val label: String) {
    ACOUSTIC("Acústico"),
    THERMAL("Térmico"),
    KINETIC("Cinético"),
    NOCTURNAL("Noturno"),
    SCARRED("Cicatrizado")
}

data class QbnChoice(
    val label: String,
    val actionCode: Int
)

data class StoryletSpec(
    val id: String,
    val bucket: Char, // 'A' = Homeostatic/Survival, 'B' = Curiosity/Presence/Plasticity
    val minStage: Int,
    val maxStage: Int,
    val requiredOxyBand: Int, // -1 = any, 0 = low (<0.4), 1 = mid (0.4..0.7), 2 = high (>0.7)
    val requiredCuriosityBand: Int, // -1 = any, 0 = low, 1 = high
    val requiresScar: Boolean?, // null = any, true = scarred, false = unscarred
    val stageSpecificity: Int,
    val title: String,
    val clinicalPrompt: String,
    val choiceA: QbnChoice,
    val choiceB: QbnChoice,
    val choiceC: QbnChoice,
    val linkedTaxonomyNodeId: String
)

data class ClockSpec(
    val clockId: String,
    val title: String,
    val category: String,
    val segmentsTotal: Int, // strictly 4..8
    val expectedCyclesMin: Int, // strictly >= 3
    val expectedCyclesMax: Int, // strictly <= 21
    val description: String
)

data class TaxonomyNodeSpec(
    val nodeId: String,
    val constellation: String,
    val title: String,
    val linkedNodeIds: List<String>,
    val rumorText: String,
    val observedText: String,
    val understoodText: String,
    val triggerEventCodes: Set<Int>
)

data class NarrativeSpaceAuditResult(
    val allStoryletsReachable: Boolean,
    val allTaxonomyNodesReachable: Boolean,
    val minEligibleStoryletsInAnyState: Int,
    val allClocksWithinPacingBounds: Boolean,
    val unreachableStoryletIds: List<String>,
    val unreachableTaxonomyIds: List<String>
)

/**
 * Deterministic Caves-of-Qud-inspired Field Gospel Renderer v1.0.
 * Zero LLM calls, zero sensationalism, pure clinical/poetic observation parameterized by 1..3 phenotypic domains.
 */
object FieldGospelRenderer {

    fun classifyPhenotypicDomains(world: TuriWorldSoA): List<PhenotypicDomain> {
        val domains = mutableListOf<PhenotypicDomain>()
        if (world.scarCount > 0) domains.add(PhenotypicDomain.SCARRED)
        if (world.musicSessionSec > 30f || world.bellResonance > 0.2f || world.lastAuditoryCue.isNotEmpty()) {
            domains.add(PhenotypicDomain.ACOUSTIC)
        }
        if (world.thermalHeadroom >= 0.85f || world.isEstivating || world.warmth > 0.62f) {
            domains.add(PhenotypicDomain.THERMAL)
        }
        if (world.ambientLux < 30f || world.sleepCyclesCompleted >= 2) {
            domains.add(PhenotypicDomain.NOCTURNAL)
        }
        if (domains.isEmpty() || world.betaCuriosity >= 0.55f) {
            domains.add(PhenotypicDomain.KINETIC)
        }
        return domains.distinct().take(3)
    }

    /**
     * Produces EXACTLY 3 factual lines for SplashCatchUpScreen (Doc 4 Sprint 2 contract).
     */
    fun renderCatchUpThreeLines(report: CatchUpReport, world: TuriWorldSoA): List<String> {
        if (report.clockTamperDetected) {
            return listOf(
                "Relógio do sistema retrocedeu em relação à última referência monotônica.",
                "Integração offline mantida em dt = 0; nenhum estado biológico foi revertido.",
                "Sinalização técnica registrada no painel diagnóstico sem penalidade ao organismo."
            )
        }
        val hours = report.elapsedMinutes / 60
        val mins = report.elapsedMinutes % 60
        val line1 = if (hours > 0) {
            "Ausência de ${hours}h ${mins}min integrada em ${report.epochsSimulated} épocas estáveis (${report.sleepCyclesOccurred} ciclos de sono)."
        } else {
            "Intervalo de ${mins}min integrado em ${report.epochsSimulated} épocas; ATP atual em ${(world.atp * 100).toInt()}%."
        }

        val line2 = when {
            report.scarsTriggered > 0 ->
                "Fuso θ_breaker acionado ${report.scarsTriggered}x sob isolamento; LTW protegida com cicatriz dorsal permanente."
            report.stwConsolidatedAmount > 0.05f ->
                "Consolidação noturna transferiu traços STW→LTW (${"%.2f".format(report.stwConsolidatedAmount)} u.s.) sem divergência."
            else ->
                "Homeostase preservada durante a vigília silenciosa; conforto basal D(H) em ${"%.2f".format(world.driveDiscomfortD)}."
        }

        val domains = classifyPhenotypicDomains(world).joinToString(" · ") { it.label }
        val line3 = when {
            world.lifecycleStage == TuriConstants.STAGE_MEMORIAL ->
                "Integridade estrutural encerrou o ciclo vital de ${world.genomeId}; arquivo memorial selado."
            world.isCatatonic ->
                "Organismo em catatonia protetiva [$domains]; requer glicose >45% e presença calma."
            else ->
                "Despertar em estágio ${TuriConstants.STAGE_LABELS[world.lifecycleStage]} [$domains]; ocitocina de reencontro +14%."
        }
        return listOf(line1, line2, line3)
    }

    fun renderFieldGospel(
        eventCode: Int,
        world: TuriWorldSoA,
        auxInt: Int,
        auxFloat: Float
    ): Pair<String, String> {
        val domainStr = classifyPhenotypicDomains(world).first().label
        return when (eventCode) {
            TuriConstants.CHRON_BREAKER_SCAR -> {
                val instName = TuriConstants.INSTINCT_NAMES.getOrElse(auxInt) { "VIGILÂNCIA" }
                "CICATRIZ #${world.scarCount} // FUSO θ_breaker" to
                    "No domínio $domainStr, o cortisol sustentado acionou a catatonia protetiva. LTW sobreviveu; o instinto $instName deslocou-se em ${"%+.2f".format(auxFloat)}."
            }
            TuriConstants.CHRON_CATATONIA_RECOVERED ->
                "RETORNO DA CATATONIA" to
                    "Após vigília estável com glicose suficiente, o organismo [$domainStr] reabriu os filamentos sensoriais mantendo suas cicatrizes dorsais."
            TuriConstants.CHRON_LEVER_LIGHT_CAUSALITY ->
                "EPIFANIA CAUSAL // FEIXE DE LUZ" to
                    "A alavanca fotossensível projetou luz quente sobre o quadrante oposto; o modelo preditivo [$domainStr] registrou LP(t) = ${"%+.2f".format(auxFloat)}."
            TuriConstants.CHRON_SLEEP_CONSOLIDATED ->
                "CONSOLIDAÇÃO ONÍRICA #$auxInt" to
                    "Durante o ciclo de sono #$auxInt, traços efêmeros STW decaíram para o conectoma LTW e o padrão dorsal de Turing avançou."
            TuriConstants.CHRON_MUSIC_RITUAL ->
                "RESSONÂNCIA MUSICAL PASSIVA" to
                    "A cadência de áudio ambiente sustentada por ${auxFloat.toInt()}s modulou a atenção compartilhada sem microfone, reduzindo solidão no perfil $domainStr."
            TuriConstants.CHRON_THERMAL_ESTIVATION ->
                "ESTIVAÇÃO TÉRMICA REAL (ADPF)" to
                    "O aquecimento real do silício reduziu o metabolismo para ${auxInt} Hz; o organismo encolheu-se em repouso conservativo."
            TuriConstants.CHRON_LEXICAL_COOCCURRENCE ->
                "TRAÇO PRÉ-VERBAL CONSOLIDADO" to
                    "O estímulo auditivo '${world.lastAuditoryCue}' co-ocorreu com o foco de atenção, reforçando peso associativo no lobo pré-verbal."
            TuriConstants.CHRON_LP_LEAP ->
                "SALTO DE PROGRESSO EPISTÊMICO" to
                    "O erro preditivo caiu abruptamente na política ${TuriConstants.POLICY_NAMES.getOrElse(auxInt) { "EXPLORAÇÃO" }}, elevando dopamina tônica no domínio $domainStr."
            TuriConstants.CHRON_ATP_LOW_BREACH ->
                "LIMIAR METABÓLICO DE ATP" to
                    "A reserva celular caiu para ${(auxFloat * 100).toInt()}%; o planejador WTA suprimiu curiosidade para priorizar sobrevivência pragmática."
            TuriConstants.CHRON_OVERFEED_AVERSION ->
                "AVERSÃO POR EXCESSO GLICÊMICO" to
                    "A glicose excedeu H* (${(auxFloat * 100).toInt()}%), gerando desconforto real e reforçando saciedade sem recompensa artificial."
            TuriConstants.CHRON_STAGE_TRANSITION -> {
                val stageName = TuriConstants.STAGE_LABELS.getOrElse(auxInt) { "ADULTO" }
                "TRANSIÇÃO ONTOGÊNICA // $stageName" to
                    "Aos ${"%.1f".format(auxFloat)} dias de idade biológica, a morfologia e o trato vocal escalaram para o estágio $stageName."
            }
            TuriConstants.CHRON_MEMORIAL_TRANSITION ->
                "ENCERRAMENTO DE LINHAGEM // ${world.genomeId}" to
                    "A integridade estrutural concluiu seu arco finito. O conectoma final foi congelado no Arquivo Memorial."
            TuriConstants.CHRON_BELL_RESONANCE ->
                "HARMONIA DO PÊNDULO-SINO" to
                    "A oscilação amortecida do pêndulo ecoou no tanque [$domainStr], estabilizando a atenção auditiva."
            else ->
                "REGISTRO DE CAMPO // $domainStr" to
                    "Variação basal observada no envelope homeostático com D(H) = ${"%.2f".format(world.driveDiscomfortD)}."
        }
    }

    fun buildMemorialArchive(world: TuriWorldSoA): MemorialArchiveEntity {
        val domains = classifyPhenotypicDomains(world).joinToString(" / ") { it.label }
        val bin = BinaryGenomeCodec.encode(world)
        val crcHex = BinaryGenomeCodec.formatCrcHex(bin)
        val ageDays = (world.totalAgeMinutes / 1440.0).toFloat()
        val epitaph = "${world.genomeId} (Gen ${world.lineageGeneration}) viveu ${"%.1f".format(ageDays)} dias " +
            "no perfil $domains, consolidou ${world.sleepCyclesCompleted} ciclos de sono e carregou ${world.scarCount} cicatriz(es) sinápticas."
        return MemorialArchiveEntity(
            genomeId = world.genomeId,
            lineageGeneration = world.lineageGeneration,
            hatchedAtEpochMs = world.hatchedAtEpochMs,
            archivedAtEpochMs = System.currentTimeMillis(),
            totalAgeDays = ageDays,
            sleepCyclesCompleted = world.sleepCyclesCompleted,
            scarCount = world.scarCount,
            genomeCrcHex = crcHex,
            dominantDomain = domains,
            epitaphSummary = epitaph
        )
    }
}

/**
 * Canonical Narrative Catalogs:
 * - 16 QBN Field Protocols (covering 100% of state combinations with >= 3 eligible options everywhere)
 * - 5 Citizen Sleeper Diegetic Clocks (4..8 segments, 3..21 cycle pacing bounds)
 * - 16 Outer Wilds Rumor Mode Taxonomy Nodes across 4 Constellations
 */
object NarrativeCatalog {

    val CLOCKS: List<ClockSpec> = listOf(
        ClockSpec(
            clockId = "clock_circadian_rhythm",
            title = "Ritmo Circadiano",
            category = "METABOLISMO",
            segmentsTotal = 6,
            expectedCyclesMin = 3,
            expectedCyclesMax = 12,
            description = "Consolidação de sono STW→LTW e maturação do padrão dorsal de Turing."
        ),
        ClockSpec(
            clockId = "clock_causal_epiphany",
            title = "Cadeia Causal do Parque",
            category = "CURIOSIDADE",
            segmentsTotal = 4,
            expectedCyclesMin = 3,
            expectedCyclesMax = 14,
            description = "Correlação entre alavanca fotossensível, feixe de luz e queda de erro preditivo."
        ),
        ClockSpec(
            clockId = "clock_shared_vigil",
            title = "Vigília & Ressonância",
            category = "PRESENÇA",
            segmentsTotal = 6,
            expectedCyclesMin = 4,
            expectedCyclesMax = 18,
            description = "Vínculo orgânico construído por silêncio compartilhado e música ambiente passiva."
        ),
        ClockSpec(
            clockId = "clock_proto_lexicon",
            title = "Eco Pré-Verbal",
            category = "PLASTICIDADE",
            segmentsTotal = 5,
            expectedCyclesMin = 4,
            expectedCyclesMax = 16,
            description = "Co-ocorrência lexical entre palavras no habitat e o foco de atenção."
        ),
        ClockSpec(
            clockId = "clock_scar_remediation",
            title = "Cicatrização Sináptica",
            category = "PLASTICIDADE",
            segmentsTotal = 8,
            expectedCyclesMin = 5,
            expectedCyclesMax = 21,
            description = "Reequilíbrio de vigília após acionamento irreversível do fuso θ_breaker."
        )
    )

    val TAXONOMY_NODES: List<TaxonomyNodeSpec> = listOf(
        // Constellation 1: METABOLISMO (4 nodes)
        TaxonomyNodeSpec(
            nodeId = "tax_met_atp_curve",
            constellation = TuriConstants.CONSTELLATION_METABOLISM,
            title = "Curva ATP-Glicose",
            linkedNodeIds = listOf("tax_met_overfeed", "tax_met_estivation"),
            rumorText = "Sinal basal sugere conversão lenta de nutrientes no substrato.",
            observedText = "Cada pellet libera glicose gradualmente por ~120s antes de elevar ATP.",
            understoodText = "Confirmado: jejum prolongado (<12% ATP) corrói integridade; alimentação espaçada estabiliza D(H).",
            triggerEventCodes = setOf(TuriConstants.CHRON_ATP_LOW_BREACH, TuriConstants.CHRON_REUNION_CATCHUP)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_met_overfeed",
            constellation = TuriConstants.CONSTELLATION_METABOLISM,
            title = "Aversão Glicêmica",
            linkedNodeIds = listOf("tax_met_atp_curve", "tax_met_senescence"),
            rumorText = "Excesso de nutrientes parece gerar desconforto em vez de bônus.",
            observedText = "Glicose acima de H* dispara dor visceral leve e reduz busca por comida.",
            understoodText = "Confirmado: o organismo não possui barra de pontos; saciedade homeostática é auto-limitante.",
            triggerEventCodes = setOf(TuriConstants.CHRON_OVERFEED_AVERSION)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_met_estivation",
            constellation = TuriConstants.CONSTELLATION_METABOLISM,
            title = "Estivação Térmica (ADPF)",
            linkedNodeIds = listOf("tax_met_atp_curve", "tax_pre_thermal_anchor"),
            rumorText = "Alterações térmicas do aparelho podem induzir letargia defensiva.",
            observedText = "Quando o silício aquece (headroom ≥0.95), a frequência metabólica recua.",
            understoodText = "Confirmado: acima de headroom 1.00, Turi entra em estivação real a 5 Hz para preservar o corpo.",
            triggerEventCodes = setOf(TuriConstants.CHRON_THERMAL_ESTIVATION)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_met_senescence",
            constellation = TuriConstants.CONSTELLATION_METABOLISM,
            title = "Arco Ontogênico Finito",
            linkedNodeIds = listOf("tax_met_overfeed", "tax_pla_turing_skin"),
            rumorText = "A integridade estrutural sugere envelhecimento real entre 90 e 140 dias.",
            observedText = "Transições Neonato→Juvenil→Adulto alteram proporções e frequência vocal.",
            understoodText = "Confirmado: a finitude é irreversível; linhagens concluídas tornam-se Arquivos Memoriais.",
            triggerEventCodes = setOf(TuriConstants.CHRON_STAGE_TRANSITION, TuriConstants.CHRON_MEMORIAL_TRANSITION)
        ),

        // Constellation 2: CURIOSIDADE (4 nodes)
        TaxonomyNodeSpec(
            nodeId = "tax_cur_goldilocks",
            constellation = TuriConstants.CONSTELLATION_CURIOSITY,
            title = "Zona Cachinhos Dourados",
            linkedNodeIds = listOf("tax_cur_two_step", "tax_cur_bell_harmonics"),
            rumorText = "Objetos fáceis demais ou caóticos demais parecem perder apelo.",
            observedText = "O meta-modelo de Oudeyer maximiza LP(t) em erros preditivos intermediários.",
            understoodText = "Confirmado: alternar atrito (Musgo/Gelo) renova o gradiente epistêmico sem recompensas artificiais.",
            triggerEventCodes = setOf(TuriConstants.CHRON_LP_LEAP)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_cur_two_step",
            constellation = TuriConstants.CONSTELLATION_CURIOSITY,
            title = "Causalidade em Dois Passos",
            linkedNodeIds = listOf("tax_cur_goldilocks", "tax_cur_pragmatic_override"),
            rumorText = "A alavanca à esquerda parece alterar condições no quadrante oposto.",
            observedText = "Acionar a alavanca projeta um feixe quente capaz de atrair e revelar nutrientes.",
            understoodText = "Confirmado: Turi acopla ação distal (alavanca) a efeito espacial (feixe) no Modelo de Mundo.",
            triggerEventCodes = setOf(TuriConstants.CHRON_LEVER_LIGHT_CAUSALITY)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_cur_bell_harmonics",
            constellation = TuriConstants.CONSTELLATION_CURIOSITY,
            title = "Ressonância do Pêndulo",
            linkedNodeIds = listOf("tax_cur_goldilocks", "tax_pre_music_ritual"),
            rumorText = "O pêndulo suspenso responde a impulsos com oscilação amortecida.",
            observedText = "Cada toque gera harmônicos modais e leve elevação de dopamina tônica.",
            understoodText = "Confirmado: estímulos acústicos previsíveis ancoram a atenção auditiva do lobo pré-verbal.",
            triggerEventCodes = setOf(TuriConstants.CHRON_BELL_RESONANCE)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_cur_pragmatic_override",
            constellation = TuriConstants.CONSTELLATION_CURIOSITY,
            title = "Supressão Pragmática",
            linkedNodeIds = listOf("tax_cur_two_step", "tax_met_atp_curve"),
            rumorText = "A curiosidade parece desaparecer abruptamente em fome severa.",
            observedText = "Abaixo de 25% ATP, o planejador WTA redireciona ≥90% do peso para forrageio.",
            understoodText = "Confirmado: Inferência Ativa G(π) subordina exploração epistêmica à sobrevivência metabólica.",
            triggerEventCodes = setOf(TuriConstants.CHRON_ATP_LOW_BREACH, TuriConstants.CHRON_LP_LEAP)
        ),

        // Constellation 3: PRESENÇA (4 nodes)
        TaxonomyNodeSpec(
            nodeId = "tax_pre_music_ritual",
            constellation = TuriConstants.CONSTELLATION_PRESENCE,
            title = "Ritual Musical Passivo",
            linkedNodeIds = listOf("tax_pre_silent_vigil", "tax_cur_bell_harmonics"),
            rumorText = "Áudio contínuo no dispositivo parece acalmar o tanque sem usar microfone.",
            observedText = "Após 12s de música ativa, Turi entra em modo de escuta compartilhada.",
            understoodText = "Confirmado: histerese passiva (12s ON / 8s OFF) sustenta ocitocina com privacidade total.",
            triggerEventCodes = setOf(TuriConstants.CHRON_MUSIC_RITUAL)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_pre_silent_vigil",
            constellation = TuriConstants.CONSTELLATION_PRESENCE,
            title = "Vigília Silenciosa",
            linkedNodeIds = listOf("tax_pre_music_ritual", "tax_pre_reunion_wave"),
            rumorText = "Permanecer ao lado do tanque sem tocar botões parece reduzir a solidão.",
            observedText = "Presença contínua e dedo imóvel no vidro geram resposta parasimpática gradual.",
            understoodText = "Confirmado: vínculo real nasce de tempo compartilhado, não de cliques frenéticos.",
            triggerEventCodes = setOf(TuriConstants.CHRON_REUNION_CATCHUP, TuriConstants.CHRON_MUSIC_RITUAL)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_pre_reunion_wave",
            constellation = TuriConstants.CONSTELLATION_PRESENCE,
            title = "Onda de Reencontro",
            linkedNodeIds = listOf("tax_pre_silent_vigil", "tax_pla_breaker_fuse"),
            rumorText = "Longas ausências alteram a química antes mesmo de o vidro se acender.",
            observedText = "A integração de Euler simula solidão e sono offline; o retorno libera pico de ocitocina.",
            understoodText = "Confirmado: ausências >72h com solidão >92% podem disparar o fuso θ_breaker irreversivelmente.",
            triggerEventCodes = setOf(TuriConstants.CHRON_REUNION_CATCHUP)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_pre_thermal_anchor",
            constellation = TuriConstants.CONSTELLATION_PRESENCE,
            title = "Cobertor de Markov Real",
            linkedNodeIds = listOf("tax_met_estivation", "tax_pre_silent_vigil"),
            rumorText = "Luz ambiente, aceleração e bateria filtram-se para dentro do organismo.",
            observedText = "Escuridão eleva melatonina; agitação brusca (>7.5 m/s²) dispara adrenalina real.",
            understoodText = "Confirmado: sensores entram exclusivamente pela fila circular, preservando autonomia interna.",
            triggerEventCodes = setOf(TuriConstants.CHRON_CORTISOL_SPIKE, TuriConstants.CHRON_THERMAL_ESTIVATION)
        ),

        // Constellation 4: PLASTICIDADE (4 nodes)
        TaxonomyNodeSpec(
            nodeId = "tax_pla_sleep_consol",
            constellation = TuriConstants.CONSTELLATION_PLASTICITY,
            title = "Consolidação STW→LTW",
            linkedNodeIds = listOf("tax_pla_turing_skin", "tax_pla_proto_lexicon"),
            rumorText = "Durante o sono, os feixes finos do conectoma parecem engrossar lentamente.",
            observedText = "Traços de curto prazo (STW) relaxam em direção aos pesos estruturais (LTW).",
            understoodText = "Confirmado: sem ciclos de sono, aprendizados recentes permanecem voláteis e se dissipam.",
            triggerEventCodes = setOf(TuriConstants.CHRON_SLEEP_CONSOLIDATED)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_pla_turing_skin",
            constellation = TuriConstants.CONSTELLATION_PLASTICITY,
            title = "Morfogênese de Turing",
            linkedNodeIds = listOf("tax_pla_sleep_consol", "tax_met_senescence"),
            rumorText = "A epiderme dorsal adulta desenvolve manchas únicas ao longo dos ciclos de sono.",
            observedText = "Equações de reação-difusão Gray-Scott avançam exclusivamente em sono profundo.",
            understoodText = "Confirmado: a taxa genética alpha_consol e beta_curiosity esculpe a assinatura visual única.",
            triggerEventCodes = setOf(TuriConstants.CHRON_SLEEP_CONSOLIDATED, TuriConstants.CHRON_STAGE_TRANSITION)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_pla_breaker_fuse",
            constellation = TuriConstants.CONSTELLATION_PLASTICITY,
            title = "Fuso Sináptico θ_breaker",
            linkedNodeIds = listOf("tax_pre_reunion_wave", "tax_pla_sleep_consol"),
            rumorText = "Estresse extremo parece congelar o organismo em postura fetal.",
            observedText = "Cortisol > θ_breaker por 15s contínuos congela escritas LTW e grava estria prateada.",
            understoodText = "Confirmado: a catatonia protege o cérebro de colapso, mas desloca instintos permanentemente.",
            triggerEventCodes = setOf(TuriConstants.CHRON_BREAKER_SCAR, TuriConstants.CHRON_CATATONIA_RECOVERED)
        ),
        TaxonomyNodeSpec(
            nodeId = "tax_pla_proto_lexicon",
            constellation = TuriConstants.CONSTELLATION_PLASTICITY,
            title = "Co-ocorrência Pré-Verbal",
            linkedNodeIds = listOf("tax_pla_sleep_consol", "tax_cur_bell_harmonics"),
            rumorText = "Sons emitidos perto de um objeto em foco parecem deixar eco no lobo vocal.",
            observedText = "Palavras repetidas na presença do alvo fortalecem peso sináptico sem treino Skinner.",
            understoodText = "Confirmado: o balbucio ressoa organicamente com o vocabulário ancorado em atenção compartilhada.",
            triggerEventCodes = setOf(TuriConstants.CHRON_LEXICAL_COOCCURRENCE)
        )
    )

    // 16 QBN Field Protocols: designed with universal baseline coverage + specialized phenotypic variants
    // so EVERY valid (stage, oxytocinBand, curiosityBand, hasScar) tuple has >= 3 eligible protocols!
    val STORYLETS: List<StoryletSpec> = listOf(
        // 4 Broad Anchor Protocols (eligible across all living stages 0..3 -> guarantees >= 3 eligible everywhere!)
        StoryletSpec(
            id = "qbn_baseline_substratum",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 4,
            title = "Calibração de Substrato",
            clinicalPrompt = "A locomoção no tanque estabilizou-se no atrito atual. Alterar o piso eleva o erro preditivo e o custo energético; manter conserva ATP.",
            choiceA = QbnChoice("Alternar Musgo/Gelo", TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE),
            choiceB = QbnChoice("Manter Vigília Calma", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceC = QbnChoice("Pulsar Pêndulo-Sino", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            linkedTaxonomyNodeId = "tax_cur_goldilocks"
        ),
        StoryletSpec(
            id = "qbn_baseline_metabolic_cadence",
            bucket = 'A',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 4,
            title = "Cadência Nutricional",
            clinicalPrompt = "A curva glicêmica responde ao ritmo de oferta. Um pellet agora nutre por 120s, mas pode induzir aversão se H* já estiver saturado.",
            choiceA = QbnChoice("Depositar Nutriente", TuriConstants.QBN_ACTION_OFFER_NUTRIENT),
            choiceB = QbnChoice("Induzir Sombra & Repouso", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            choiceC = QbnChoice("Observar em Silêncio", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            linkedTaxonomyNodeId = "tax_met_atp_curve"
        ),
        StoryletSpec(
            id = "qbn_baseline_acoustic_probe",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 4,
            title = "Sonda Acústica do Tanque",
            clinicalPrompt = "O lobo pré-verbal monitora oscilações do ambiente. Uma ressonância suave estimula atenção, enquanto a sombra favorece consolidação.",
            choiceA = QbnChoice("Ressoar Pêndulo", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            choiceB = QbnChoice("Reduzir Luminosidade", TuriConstants.QBN_ACTION_COOLING_SHADE),
            choiceC = QbnChoice("Abrir Vigília", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            linkedTaxonomyNodeId = "tax_cur_bell_harmonics"
        ),
        StoryletSpec(
            id = "qbn_baseline_thermal_shade",
            bucket = 'A',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 4,
            title = "Envelope Térmico do Vidro",
            clinicalPrompt = "Pequenas derivas térmicas deslocam a zona de conforto. Sombrear reduz cortisol, mas diminui o ritmo motor exploratório.",
            choiceA = QbnChoice("Aplicar Sombra Fria", TuriConstants.QBN_ACTION_COOLING_SHADE),
            choiceB = QbnChoice("Alternar Substrato", TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE),
            choiceC = QbnChoice("Protocolo de Sono", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            linkedTaxonomyNodeId = "tax_met_estivation"
        ),

        // 4 Stage-Specific Developmental Protocols
        StoryletSpec(
            id = "qbn_neonate_first_orientation",
            bucket = 'B',
            minStage = 0, maxStage = 0,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 14,
            title = "Orientação Neonatal",
            clinicalPrompt = "Os filamentos sensoriais neonatais calibram a primeira banda p25–p75. Estímulos lentos consolidam confiança sem sobrecarregar adrenalina.",
            choiceA = QbnChoice("Vigília de Acolhimento", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceB = QbnChoice("Toque no Pêndulo", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            choiceC = QbnChoice("Oferecer Nutriente", TuriConstants.QBN_ACTION_OFFER_NUTRIENT),
            linkedTaxonomyNodeId = "tax_pre_silent_vigil"
        ),
        StoryletSpec(
            id = "qbn_juvenile_causal_play",
            bucket = 'B',
            minStage = 1, maxStage = 1,
            requiredOxyBand = -1, requiredCuriosityBand = 1, requiresScar = null,
            stageSpecificity = 14,
            title = "Exploração Juvenil do Parque",
            clinicalPrompt = "No estágio juvenil, o ganho de LP(t) atinge o pico quando a física do ambiente muda de forma compreensível.",
            choiceA = QbnChoice("Alternar Atrito do Piso", TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE),
            choiceB = QbnChoice("Ressoar Sino Harmônico", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            choiceC = QbnChoice("Conduzir ao Sono", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            linkedTaxonomyNodeId = "tax_cur_two_step"
        ),
        StoryletSpec(
            id = "qbn_adult_turing_consolidation",
            bucket = 'B',
            minStage = 2, maxStage = 2,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 14,
            title = "Maturação Dorsal Adulta",
            clinicalPrompt = "O conectoma adulto equilibra traços LTW densos. Um ciclo de sono consolida o padrão de Turing; a vigília aprofunda o léxico.",
            choiceA = QbnChoice("Iniciar Ciclo de Sono", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            choiceB = QbnChoice("Manter Vigília Ativa", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceC = QbnChoice("Estimular Pêndulo", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            linkedTaxonomyNodeId = "tax_pla_turing_skin"
        ),
        StoryletSpec(
            id = "qbn_senescent_conservation",
            bucket = 'A',
            minStage = 3, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 16,
            title = "Conservação Senescente",
            clinicalPrompt = "Com a integridade estrutural em declínio natural, esforços motores custam mais ATP. Priorizar calma preserva os últimos ciclos.",
            choiceA = QbnChoice("Sombra & Quietude", TuriConstants.QBN_ACTION_COOLING_SHADE),
            choiceB = QbnChoice("Nutriente Suave", TuriConstants.QBN_ACTION_OFFER_NUTRIENT),
            choiceC = QbnChoice("Vigília Silenciosa", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            linkedTaxonomyNodeId = "tax_met_senescence"
        ),

        // 4 Affective & Social Band Protocols
        StoryletSpec(
            id = "qbn_low_oxytocin_isolation",
            bucket = 'A',
            minStage = 0, maxStage = 3,
            requiredOxyBand = 0, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 10,
            title = "Deriva de Isolamento",
            clinicalPrompt = "A ocitocina basal recuou enquanto a solidão pressiona o cortisol. Presença sem pressa restaura o Cobertor de Markov.",
            choiceA = QbnChoice("Iniciar Vigília Calma", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceB = QbnChoice("Sombra Acolhedora", TuriConstants.QBN_ACTION_COOLING_SHADE),
            choiceC = QbnChoice("Toque Suave no Sino", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            linkedTaxonomyNodeId = "tax_pre_reunion_wave"
        ),
        StoryletSpec(
            id = "qbn_mid_oxytocin_coherence",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = 1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 8,
            title = "Coerência de Presença",
            clinicalPrompt = "O vínculo mantém-se estável na faixa intermediária. É um momento favorável para testar novos atritos ou consolidar memórias.",
            choiceA = QbnChoice("Testar Substrato Gelo", TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE),
            choiceB = QbnChoice("Consolidar em Sono", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            choiceC = QbnChoice("Permanecer em Vigília", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            linkedTaxonomyNodeId = "tax_pre_music_ritual"
        ),
        StoryletSpec(
            id = "qbn_high_oxytocin_resonance",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = 2, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 10,
            title = "Alta Ressonância Compartilhada",
            clinicalPrompt = "Ocitocina elevada amplia a plasticidade pré-verbal. O estímulo acústico agora ancora associações com menor erro.",
            choiceA = QbnChoice("Ressoar Pêndulo-Sino", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            choiceB = QbnChoice("Vigília Prolongada", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceC = QbnChoice("Consolidar STW→LTW", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            linkedTaxonomyNodeId = "tax_pla_proto_lexicon"
        ),
        StoryletSpec(
            id = "qbn_low_curiosity_stagnation",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = 0, requiresScar = null,
            stageSpecificity = 9,
            title = "Platô Preditivo",
            clinicalPrompt = "O erro preditivo estabilizou-se perto de zero e o ganho LP(t) caiu. Introduzir variação controlada desperta o meta-modelo.",
            choiceA = QbnChoice("Mudar Atrito do Tanque", TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE),
            choiceB = QbnChoice("Acionar Sino", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            choiceC = QbnChoice("Poupar ATP em Repouso", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            linkedTaxonomyNodeId = "tax_cur_pragmatic_override"
        ),

        // 4 Scar, Trauma Repair, Plasticity & Overfeed Protocols
        StoryletSpec(
            id = "qbn_scarred_vigilance_protocol",
            bucket = 'A',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = true,
            stageSpecificity = 15,
            title = "Protocolo de Cicatriz Dorsal",
            clinicalPrompt = "As estrias do fuso θ_breaker mantêm o reflexo de guarda elevado. Movimentos lentos e baixa luminosidade reduzem o cortisol residual.",
            choiceA = QbnChoice("Sombra & Baixo Estímulo", TuriConstants.QBN_ACTION_COOLING_SHADE),
            choiceB = QbnChoice("Vigília Imóvel", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceC = QbnChoice("Oferta Calma de Glicose", TuriConstants.QBN_ACTION_OFFER_NUTRIENT),
            linkedTaxonomyNodeId = "tax_pla_breaker_fuse"
        ),
        StoryletSpec(
            id = "qbn_unscarred_deep_sleep",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = false,
            stageSpecificity = 8,
            title = "Janela de Consolidação Limpa",
            clinicalPrompt = "Sem bloqueio catatônico ativo, o conectoma pode transferir livremente pesos STW recentes para a arquitetura LTW.",
            choiceA = QbnChoice("Induzir Sono Profundo", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            choiceB = QbnChoice("Sonda Sonora", TuriConstants.QBN_ACTION_HARMONIC_CHIME),
            choiceC = QbnChoice("Vigília Atenta", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            linkedTaxonomyNodeId = "tax_pla_sleep_consol"
        ),
        StoryletSpec(
            id = "qbn_high_curiosity_burst",
            bucket = 'B',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = 1, requiresScar = null,
            stageSpecificity = 10,
            title = "Pico de Curiosidade Epistêmica",
            clinicalPrompt = "LP(t) positivo indica aprendizado ativo no parque. Sustentar energia metabólica evita que a fome interrompa a descoberta.",
            choiceA = QbnChoice("Fornecer Nutriente", TuriConstants.QBN_ACTION_OFFER_NUTRIENT),
            choiceB = QbnChoice("Alternar Substrato", TuriConstants.QBN_ACTION_TOGGLE_SUBSTRATE),
            choiceC = QbnChoice("Observar sem Intervir", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            linkedTaxonomyNodeId = "tax_cur_two_step"
        ),
        StoryletSpec(
            id = "qbn_markov_environmental_drift",
            bucket = 'A',
            minStage = 0, maxStage = 3,
            requiredOxyBand = -1, requiredCuriosityBand = -1, requiresScar = null,
            stageSpecificity = 7,
            title = "Deriva do Cobertor de Markov",
            clinicalPrompt = "Sensores externos (luz, carga, acústica) modulam o humor basal. Ajustar a sombra protege o equilíbrio hormonal sem forçar o organismo.",
            choiceA = QbnChoice("Ajustar Sombra", TuriConstants.QBN_ACTION_COOLING_SHADE),
            choiceB = QbnChoice("Vigília Compartilhada", TuriConstants.QBN_ACTION_QUIET_VIGIL),
            choiceC = QbnChoice("Protocolo de Descanso", TuriConstants.QBN_ACTION_REST_PROTOCOL),
            linkedTaxonomyNodeId = "tax_pre_thermal_anchor"
        )
    )
}

/**
 * Orchestrates Layers 1–5 asynchronously against Room while strictly honoring the Markov Blanket.
 */
class NarrativeEngine(private val repository: TuriRepository) {

    private var surfacedThisSessionCount = 0
    private var lastBucketServed: Char = 'B'
    private val recentEventWindow = ArrayDeque<Pair<Long, Int>>() // (eventId, eventCode)

    suspend fun bootstrapIfNeeded() {
        val existingTax = repository.getAllTaxonomyDiscoveries()
        if (existingTax.isEmpty()) {
            val now = System.currentTimeMillis()
            for (spec in NarrativeCatalog.TAXONOMY_NODES) {
                // Start 4 root nodes (1 per constellation) as "rumor" so the Outer Wilds map immediately invites investigation
                val initialStage = when (spec.nodeId) {
                    "tax_met_atp_curve",
                    "tax_cur_goldilocks",
                    "tax_pre_silent_vigil",
                    "tax_pla_sleep_consol" -> "rumor"
                    else -> "unknown"
                }
                repository.upsertTaxonomyDiscovery(
                    TaxonomyDiscoveryEntity(
                        nodeId = spec.nodeId,
                        constellation = spec.constellation,
                        title = spec.title,
                        stage = initialStage,
                        clinicalHypothesis = if (initialStage == "rumor") spec.rumorText else "Sem evidência clínica registrada.",
                        evidenceCount = 0,
                        linkedNodeIds = spec.linkedNodeIds.joinToString(","),
                        updatedAtMs = now
                    )
                )
            }
        }

        val existingClocks = repository.getAllClocks()
        if (existingClocks.isEmpty()) {
            val now = System.currentTimeMillis()
            for (spec in NarrativeCatalog.CLOCKS) {
                repository.upsertClock(
                    NarrativeClockEntity(
                        clockId = spec.clockId,
                        title = spec.title,
                        category = spec.category,
                        segmentsFilled = 0,
                        segmentsTotal = spec.segmentsTotal,
                        state = "active",
                        description = spec.description,
                        lastUpdatedMs = now
                    )
                )
            }
        }
    }

    /**
     * Drains quantized boundary events from ChronicleEventBuffer (off the 15 Hz thread!),
     * writes causal edges, runs the 6 Felt/Winnow Story Sifter patterns, updates Diegetic Clocks &
     * Taxonomy Discoveries, and surfaces at most 1 new Field Protocol per brief session.
     */
    suspend fun drainAndProcess(
        world: TuriWorldSoA,
        chronicleBuffer: ChronicleEventBuffer
    ) {
        val batch = mutableListOf<ChronicleEventEntity>()
        chronicleBuffer.drainInto { tick, epochMs, eventCode, intensity, auxInt, auxFloat, tagMask ->
            batch.add(
                ChronicleEventEntity(
                    lineageId = world.lineageId,
                    tick = tick,
                    timestampEpochMs = epochMs,
                    eventCode = eventCode,
                    intensity = intensity,
                    auxInt = auxInt,
                    auxFloat = auxFloat,
                    tagMask = tagMask
                )
            )
        }
        if (batch.isEmpty()) return

        for (ev in batch) {
            val insertedId = repository.insertChronicleEvent(ev)
            inferCausalEdges(insertedId, ev)
            recentEventWindow.addLast(insertedId to ev.eventCode)
            while (recentEventWindow.size > 24) recentEventWindow.removeFirst()

            // Advance Diegetic Clocks & Outer Wilds Taxonomy Map
            advanceClocksForEvent(ev)
            advanceTaxonomyForEvent(ev)

            // Record irreversible scar if breaker fired
            if (ev.eventCode == TuriConstants.CHRON_BREAKER_SCAR) {
                val instIdx = ev.auxInt.coerceIn(0, TuriConstants.INSTINCT_COUNT - 1)
                repository.recordScar(
                    instinctIndex = instIdx,
                    instinctName = TuriConstants.INSTINCT_NAMES[instIdx],
                    shift = ev.auxFloat,
                    cause = "Cortisol sustentado acima de θ_breaker (${"%.2f".format(world.thetaBreaker)})"
                )
            }

            // Render Field Gospel (respecting session pacing cap unless IEC critical/scar)
            val isUrgent = ev.eventCode == TuriConstants.CHRON_BREAKER_SCAR ||
                ev.eventCode == TuriConstants.CHRON_MEMORIAL_TRANSITION ||
                ev.eventCode == TuriConstants.CHRON_STAGE_TRANSITION ||
                ev.eventCode == TuriConstants.CHRON_THERMAL_ESTIVATION
            if (isUrgent || surfacedThisSessionCount < 2) {
                val (title, detail) = FieldGospelRenderer.renderFieldGospel(ev.eventCode, world, ev.auxInt, ev.auxFloat)
                val domains = FieldGospelRenderer.classifyPhenotypicDomains(world).joinToString(" · ") { it.label }
                repository.recordEpisodic(
                    title = title,
                    detail = detail,
                    phenotypicTag = domains,
                    ageMinutes = world.totalAgeMinutes,
                    discomfort = world.driveDiscomfortD,
                    isTrauma = ev.eventCode == TuriConstants.CHRON_BREAKER_SCAR
                )
            }
        }

        // Layer 2 & 3 & 4: Sift 6 nuclear patterns & evaluate QBN protocol with Ecological Pacing cap (max 1/session)
        runStorySifterAndSelectProtocol(world)
    }

    private suspend fun inferCausalEdges(targetId: Long, ev: ChronicleEventEntity) {
        val prev = recentEventWindow.lastOrNull() ?: return
        val (srcId, srcCode) = prev
        val relation: String? = when {
            srcCode == TuriConstants.CHRON_ATP_LOW_BREACH && ev.eventCode == TuriConstants.CHRON_CORTISOL_SPIKE -> "escalated"
            srcCode == TuriConstants.CHRON_CORTISOL_SPIKE && ev.eventCode == TuriConstants.CHRON_BREAKER_SCAR -> "triggered"
            srcCode == TuriConstants.CHRON_LEVER_LIGHT_CAUSALITY && ev.eventCode == TuriConstants.CHRON_LP_LEAP -> "enabled"
            srcCode == TuriConstants.CHRON_MUSIC_RITUAL && ev.eventCode == TuriConstants.CHRON_SLEEP_CONSOLIDATED -> "mitigated"
            srcCode == TuriConstants.CHRON_BREAKER_SCAR && ev.eventCode == TuriConstants.CHRON_CATATONIA_RECOVERED -> "mitigated"
            srcCode == TuriConstants.CHRON_LEXICAL_COOCCURRENCE && ev.eventCode == TuriConstants.CHRON_SLEEP_CONSOLIDATED -> "enabled"
            srcCode == TuriConstants.CHRON_THERMAL_ESTIVATION && ev.eventCode == TuriConstants.CHRON_SLEEP_CONSOLIDATED -> "triggered"
            else -> null
        }
        if (relation != null) {
            repository.insertCausalEdge(
                CausalEdgeEntity(
                    sourceEventId = srcId,
                    targetEventId = targetId,
                    relation = relation,
                    confidence = 0.85f,
                    timestampEpochMs = ev.timestampEpochMs
                )
            )
        }
    }

    private suspend fun advanceClocksForEvent(ev: ChronicleEventEntity) {
        val targetClockId = when (ev.eventCode) {
            TuriConstants.CHRON_SLEEP_CONSOLIDATED -> "clock_circadian_rhythm"
            TuriConstants.CHRON_LEVER_LIGHT_CAUSALITY,
            TuriConstants.CHRON_LP_LEAP,
            TuriConstants.CHRON_BELL_RESONANCE -> "clock_causal_epiphany"
            TuriConstants.CHRON_MUSIC_RITUAL,
            TuriConstants.CHRON_REUNION_CATCHUP -> "clock_shared_vigil"
            TuriConstants.CHRON_LEXICAL_COOCCURRENCE -> "clock_proto_lexicon"
            TuriConstants.CHRON_BREAKER_SCAR,
            TuriConstants.CHRON_CATATONIA_RECOVERED -> "clock_scar_remediation"
            else -> return
        }
        val clocks = repository.getAllClocks()
        val current = clocks.find { it.clockId == targetClockId } ?: return
        if (current.state == "completed") return
        val nextFilled = (current.segmentsFilled + 1).coerceAtMost(current.segmentsTotal)
        val nextState = if (nextFilled >= current.segmentsTotal) "completed" else "active"
        repository.upsertClock(
            current.copy(
                segmentsFilled = nextFilled,
                state = nextState,
                lastUpdatedMs = System.currentTimeMillis()
            )
        )
    }

    private suspend fun advanceTaxonomyForEvent(ev: ChronicleEventEntity) {
        val existing = repository.getAllTaxonomyDiscoveries().associateBy { it.nodeId }.toMutableMap()
        val now = System.currentTimeMillis()
        for (spec in NarrativeCatalog.TAXONOMY_NODES) {
            if (ev.eventCode !in spec.triggerEventCodes) continue
            val current = existing[spec.nodeId] ?: continue
            val newEvidence = current.evidenceCount + 1
            val nextStage = when {
                newEvidence >= 3 -> "understood"
                newEvidence >= 1 -> "observed"
                else -> current.stage
            }
            val nextText = when (nextStage) {
                "understood" -> spec.understoodText
                "observed" -> spec.observedText
                else -> spec.rumorText
            }
            val updated = current.copy(
                stage = nextStage,
                evidenceCount = newEvidence,
                clinicalHypothesis = nextText,
                updatedAtMs = now
            )
            repository.upsertTaxonomyDiscovery(updated)
            existing[spec.nodeId] = updated

            // Outer Wilds Rumor Mode: observing a node turns its unknown neighbors into "rumor"
            if (nextStage == "observed" || nextStage == "understood") {
                for (neighborId in spec.linkedNodeIds) {
                    val neighbor = existing[neighborId]
                    val neighborSpec = NarrativeCatalog.TAXONOMY_NODES.find { it.nodeId == neighborId }
                    if (neighbor != null && neighbor.stage == "unknown" && neighborSpec != null) {
                        val rumorized = neighbor.copy(
                            stage = "rumor",
                            clinicalHypothesis = neighborSpec.rumorText,
                            updatedAtMs = now
                        )
                        repository.upsertTaxonomyDiscovery(rumorized)
                        existing[neighborId] = rumorized
                    }
                }
            }
        }
    }

    /**
     * Layer 2 (Declarative Story Sifter — 6 nuclear patterns) + Layer 3 (QBN Salience) + Layer 4 (Pacing Director).
     */
    suspend fun runStorySifterAndSelectProtocol(world: TuriWorldSoA, forceSurface: Boolean = false) {
        if (world.lifecycleStage == TuriConstants.STAGE_MEMORIAL) return
        val existingHooks = repository.getAllHooks()
        val hasSurfacedActive = existingHooks.any { it.state == "surfaced" }
        if (hasSurfacedActive && !forceSurface) return

        // Ecological Pacing Cap: max 1 newly surfaced QBN protocol per short session (unless IEC RED)
        val urgentOverride = world.iecAlertLevel == TuriConstants.IEC_RED
        if (!forceSurface && !urgentOverride && surfacedThisSessionCount >= 1) return

        // Layer 2: Detect active nuclear sifter pattern from recent events
        val recentCodes = recentEventWindow.map { it.second }.toSet()
        val detectedPattern = when {
            TuriConstants.CHRON_BREAKER_SCAR in recentCodes -> "PAT_POST_CATATONIA"
            TuriConstants.CHRON_THERMAL_ESTIVATION in recentCodes -> "PAT_REAL_HEAT_ESTIVATION"
            TuriConstants.CHRON_LEVER_LIGHT_CAUSALITY in recentCodes -> "PAT_TWO_STEP_CAUSALITY"
            TuriConstants.CHRON_MUSIC_RITUAL in recentCodes -> "PAT_SHARED_RESONANCE"
            TuriConstants.CHRON_LEXICAL_COOCCURRENCE in recentCodes -> "PAT_FIRST_SYMBOL"
            TuriConstants.CHRON_OVERFEED_AVERSION in recentCodes -> "PAT_REWARD_HACKING"
            else -> "PAT_ECOLOGICAL_DRIFT"
        }

        val oxyBand = when {
            world.oxytocin < 0.40f -> 0
            world.oxytocin <= 0.70f -> 1
            else -> 2
        }
        val curBand = if (world.learningProgressLP >= 0.05f || world.betaCuriosity >= 0.55f) 1 else 0
        val hasScar = world.scarCount > 0
        val desiredBucket = if (urgentOverride) 'A' else if (lastBucketServed == 'A') 'B' else 'A'

        val hookHistory = existingHooks.associateBy { it.storyletId }
        val scored = NarrativeCatalog.STORYLETS.mapNotNull { spec ->
            if (!isStoryletEligible(spec, world.lifecycleStage, oxyBand, curBand, hasScar)) return@mapNotNull null
            val conditionsMet = countConditionsMet(spec)
            val timesShown = hookHistory[spec.id]?.timesShown ?: 0
            val bucketBonus = if (spec.bucket == desiredBucket) 4 else 0
            // Exact Doc 4 salience formula + deterministic tick-hash tie-breaker
            val baseScore = (conditionsMet * 10) + spec.stageSpecificity - (timesShown * 25) + bucketBonus
            val tieBreaker = (((world.totalTicks * 2654435761L) xor spec.id.hashCode().toLong()) and 0x7L).toInt()
            Triple(spec, baseScore, tieBreaker)
        }.sortedWith(compareByDescending<Triple<StoryletSpec, Int, Int>> { it.second }.thenByDescending { it.third })

        val winner = scored.firstOrNull() ?: return
        val spec = winner.first
        val prevCount = hookHistory[spec.id]?.timesShown ?: 0

        repository.upsertHook(
            ActiveHookEntity(
                hookId = "hook_${spec.id}",
                patternId = detectedPattern,
                storyletId = spec.id,
                state = "surfaced",
                salienceScore = winner.second,
                timesShown = prevCount + 1,
                lastShownEpochMs = System.currentTimeMillis(),
                title = spec.title,
                body = spec.clinicalPrompt,
                optionALabel = spec.choiceA.label,
                optionACode = spec.choiceA.actionCode,
                optionBLabel = spec.choiceB.label,
                optionBCode = spec.choiceB.actionCode,
                optionCLabel = spec.choiceC.label,
                optionCCode = spec.choiceC.actionCode
            )
        )
        lastBucketServed = spec.bucket
        surfacedThisSessionCount++
    }

    /**
     * Resolves a user's balanced QBN choice strictly by enqueuing an EVENT_QBN_INTERVENTION
     * into SensoryRingBuffer (NEVER mutating STW/LTW or H_t directly!).
     */
    suspend fun resolveHookChoice(
        hook: ActiveHookEntity,
        chosenActionCode: Int,
        sensoryRingBuffer: SensoryRingBuffer
    ) {
        sensoryRingBuffer.enqueuePrimitive(
            type = TuriConstants.EVENT_QBN_INTERVENTION,
            a = chosenActionCode.toFloat()
        )
        repository.upsertHook(hook.copy(state = "resolved", lastShownEpochMs = System.currentTimeMillis()))
    }

    companion object {
        fun isStoryletEligible(
            spec: StoryletSpec,
            stage: Int,
            oxytocinBand: Int,
            curiosityBand: Int,
            hasScar: Boolean
        ): Boolean {
            if (stage !in spec.minStage..spec.maxStage) return false
            if (spec.requiredOxyBand != -1 && spec.requiredOxyBand != oxytocinBand) return false
            if (spec.requiredCuriosityBand != -1 && spec.requiredCuriosityBand != curiosityBand) return false
            if (spec.requiresScar != null && spec.requiresScar != hasScar) return false
            return true
        }

        fun countConditionsMet(spec: StoryletSpec): Int {
            var c = 1 // stage match
            if (spec.requiredOxyBand != -1) c++
            if (spec.requiredCuriosityBand != -1) c++
            if (spec.requiresScar != null) c++
            return c
        }

        /**
         * Layer 6 — Formal Narrative Space Verification (Doc 3 & Doc 4 Sprint 5).
         * Exhaustively scans every valid (stage 0..3, oxytocinBand 0..2, curiosityBand 0..1, hasScar F/T)
         * to guarantee:
         *  1. 100% of Storylets are reachable in at least one state
         *  2. 100% of Taxonomy Nodes have valid triggering event codes
         *  3. >= 3 eligible Storylets in EVERY valid state combination
         *  4. All Diegetic Clocks obey segment bounds (4..8) and pacing bounds (3..21 cycles)
         */
        fun verifyNarrativeSpace(): NarrativeSpaceAuditResult {
            val reachedStorylets = mutableSetOf<String>()
            var minEligible = Int.MAX_VALUE

            for (stage in 0..3) {
                for (oxy in 0..2) {
                    for (cur in 0..1) {
                        for (scar in listOf(false, true)) {
                            val eligible = NarrativeCatalog.STORYLETS.filter {
                                isStoryletEligible(it, stage, oxy, cur, scar)
                            }
                            if (eligible.size < minEligible) minEligible = eligible.size
                            eligible.forEach { reachedStorylets.add(it.id) }
                        }
                    }
                }
            }

            val unreachableStorylets = NarrativeCatalog.STORYLETS
                .filter { it.id !in reachedStorylets }
                .map { it.id }

            val unreachableTaxonomy = NarrativeCatalog.TAXONOMY_NODES
                .filter { it.triggerEventCodes.isEmpty() }
                .map { it.nodeId }

            val clocksValid = NarrativeCatalog.CLOCKS.all { clock ->
                clock.segmentsTotal in 4..8 &&
                    clock.expectedCyclesMin >= 3 &&
                    clock.expectedCyclesMax <= 21 &&
                    clock.expectedCyclesMin <= clock.expectedCyclesMax
            }

            return NarrativeSpaceAuditResult(
                allStoryletsReachable = unreachableStorylets.isEmpty(),
                allTaxonomyNodesReachable = unreachableTaxonomy.isEmpty(),
                minEligibleStoryletsInAnyState = if (minEligible == Int.MAX_VALUE) 0 else minEligible,
                allClocksWithinPacingBounds = clocksValid,
                unreachableStoryletIds = unreachableStorylets,
                unreachableTaxonomyIds = unreachableTaxonomy
            )
        }
    }
}
