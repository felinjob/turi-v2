package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ActiveHookEntity
import com.example.data.EpisodicMemoryEntity
import com.example.data.MemorialArchiveEntity
import com.example.data.NarrativeClockEntity
import com.example.data.SynapticScarEntity
import com.example.data.TaxonomyDiscoveryEntity
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.ScarSilver
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw

/**
 * "Crônica" — Unified Emergent Narrative, Outer Wilds Rumor Map & Genome Archive (Doc 3 & Doc 4):
 * Organized into 3 crisp sub-views inside the 4th top-level destination:
 *   0: CADERNO      — Citizen Sleeper Diegetic Clocks, Active QBN Field Protocols, Append-Only Field Gospels
 *   1: DESCOBERTAS  — Outer Wilds Rumor Mode 4-Constellation Discovery Map (persists across lineages!)
 *   2: GENOMA       — 1px Chromosomal Spec Sheet, 19-Instinct Linear Displacement Chart, Memorial Archives
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenomeChronicleScreen(
    world: TuriWorldSoA,
    frame: RenderFrame,
    genomeCrcHex: String,
    chronicle: List<EpisodicMemoryEntity>,
    scars: List<SynapticScarEntity>,
    clocks: List<NarrativeClockEntity>,
    activeHooks: List<ActiveHookEntity>,
    taxonomyDiscoveries: List<TaxonomyDiscoveryEntity>,
    memorialArchives: List<MemorialArchiveEntity>,
    onResolveHookChoice: (ActiveHookEntity, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableIntStateOf(0) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("chronicle_screen")
    ) {
        // 3-Segment Clean Sub-Tab Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SubstrateDark, RoundedCornerShape(4.dp))
                .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("CADERNO", "DESCOBERTAS", "GENOMA").forEachIndexed { idx, title ->
                val selected = subTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(if (selected) CyanBio.copy(alpha = 0.16f) else Color.Transparent, RoundedCornerShape(3.dp))
                        .border(1.dp, if (selected) CyanBio else Color.Transparent, RoundedCornerShape(3.dp))
                        .clickable { subTab = idx }
                        .testTag("chronicle_subtab_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CyanBio else TextMutedRaw
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (subTab) {
            0 -> FieldNotebookView(
                clocks = clocks,
                activeHooks = activeHooks,
                chronicle = chronicle,
                onResolveHookChoice = onResolveHookChoice,
                modifier = Modifier.weight(1f)
            )
            1 -> TaxonomyDiscoveryMapView(
                discoveries = taxonomyDiscoveries,
                selectedNodeId = selectedNodeId,
                onSelectNode = { selectedNodeId = it },
                modifier = Modifier.weight(1f)
            )
            else -> GenomeSpecAndMemorialsView(
                world = world,
                frame = frame,
                genomeCrcHex = genomeCrcHex,
                scars = scars,
                memorialArchives = memorialArchives,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FieldNotebookView(
    clocks: List<NarrativeClockEntity>,
    activeHooks: List<ActiveHookEntity>,
    chronicle: List<EpisodicMemoryEntity>,
    onResolveHookChoice: (ActiveHookEntity, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val surfacedHooks = activeHooks.filter { it.state == "surfaced" }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Citizen Sleeper Diegetic Clocks
        if (clocks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("RELÓGIOS DIEGÉTICOS", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(clocks, key = { it.clockId }) { clock ->
                            DiegeticClockCard(clock = clock)
                        }
                    }
                }
            }
        }

        // 2. Active QBN Field Protocol (Balanced trade-off choices -> SensoryRingBuffer only!)
        if (surfacedHooks.isNotEmpty()) {
            item {
                Text("PROTOCOLO DE CAMPO ATIVO (QBN)", style = MaterialTheme.typography.labelMedium, color = CyanBio)
            }
            items(surfacedHooks, key = { it.hookId }) { hook ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SubstrateDark, RoundedCornerShape(4.dp))
                        .border(1.dp, CyanBio.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        .padding(14.dp)
                        .testTag("qbn_protocol_card"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(hook.title, style = MaterialTheme.typography.titleSmall, color = TextPrimaryRaw)
                        Text(hook.patternId, style = MaterialTheme.typography.labelSmall, color = CyanBio)
                    }
                    Text(hook.body, style = MaterialTheme.typography.bodySmall, color = TextMutedRaw)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QbnTradeoffButton(hook.optionALabel, "qbn_choice_a") {
                            onResolveHookChoice(hook, hook.optionACode)
                        }
                        QbnTradeoffButton(hook.optionBLabel, "qbn_choice_b") {
                            onResolveHookChoice(hook, hook.optionBCode)
                        }
                        QbnTradeoffButton(hook.optionCLabel, "qbn_choice_c") {
                            onResolveHookChoice(hook, hook.optionCCode)
                        }
                    }
                }
            }
        }

        // 3. Append-Only Field Gospels (Caves of Qud deterministic grammar)
        item {
            Text("CRÔNICA DE CAMPO (APPEND-ONLY)", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
        }
        if (chronicle.isEmpty()) {
            item {
                Text(
                    text = "Aguardando primeiras transições de limiar no tanque.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedRaw
                )
            }
        } else {
            items(chronicle, key = { it.id }) { entry ->
                val accent = if (entry.isTrauma) NeonFailure else CyanBio
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SubstrateDark, RoundedCornerShape(4.dp))
                        .border(1.dp, if (entry.isTrauma) NeonFailure.copy(alpha = 0.65f) else BorderHairline, RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entry.title, style = MaterialTheme.typography.labelMedium, color = accent)
                        Text(
                            text = "${"%.1f".format(entry.ageMinutes / 60.0)}h",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMutedRaw
                        )
                    }
                    if (entry.phenotypicTag.isNotEmpty()) {
                        Text(
                            text = "[${entry.phenotypicTag}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMutedRaw
                        )
                    }
                    Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = TextPrimaryRaw)
                }
            }
        }
    }
}

@Composable
private fun DiegeticClockCard(clock: NarrativeClockEntity) {
    val isDone = clock.state == "completed"
    val accent = if (isDone) CyanBio else AmberAtp
    Row(
        modifier = Modifier
            .width(196.dp)
            .background(SubstrateDark, RoundedCornerShape(4.dp))
            .border(1.dp, if (isDone) CyanBio.copy(alpha = 0.5f) else BorderHairline, RoundedCornerShape(4.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(44.dp)) {
            val total = clock.segmentsTotal.coerceIn(4, 8)
            val gap = 8f
            val sweep = (360f / total) - gap
            val stroke = 4.5.dp.toPx()
            val pad = stroke / 2f + 1.dp.toPx()
            val sz = Size(size.width - pad * 2f, size.height - pad * 2f)
            for (s in 0 until total) {
                drawArc(
                    color = if (s < clock.segmentsFilled) accent else BorderHairline,
                    startAngle = -90f + s * (360f / total) + gap * 0.5f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = sz,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(clock.title, style = MaterialTheme.typography.labelSmall, color = TextPrimaryRaw, maxLines = 1)
            Text(
                text = "${clock.segmentsFilled}/${clock.segmentsTotal} · ${clock.category}",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QbnTradeoffButton(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = PanelConcrete,
            contentColor = TextPrimaryRaw
        ),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
            .testTag(tag)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaxonomyDiscoveryMapView(
    discoveries: List<TaxonomyDiscoveryEntity>,
    selectedNodeId: String?,
    onSelectNode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val grouped = discoveries.groupBy { it.constellation }
    val understoodCount = discoveries.count { it.stage == "understood" }
    val observedCount = discoveries.count { it.stage == "observed" || it.stage == "understood" }
    val selectedNode = discoveries.find { it.nodeId == selectedNodeId } ?: discoveries.firstOrNull { it.stage != "unknown" }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("taxonomy_map_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("MAPA TAXONÔMICO (MODO RUMOR)", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                    Text("Conhecimento etológico preservado entre gerações.", style = MaterialTheme.typography.bodySmall, color = TextMutedRaw)
                }
                Text(
                    text = "$observedCount/${discoveries.size} ($understoodCount conf.)",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanBio
                )
            }
        }

        // Clinical Hypothesis Inspector Card
        if (selectedNode != null) {
            item {
                val stageColor = when (selectedNode.stage) {
                    "understood" -> CyanBio
                    "observed" -> IndigoSynapse
                    "rumor" -> AmberAtp
                    else -> TextMutedRaw
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelConcrete, RoundedCornerShape(4.dp))
                        .border(1.dp, stageColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(selectedNode.title, style = MaterialTheme.typography.titleSmall, color = TextPrimaryRaw)
                        Text(selectedNode.stage.uppercase(), style = MaterialTheme.typography.labelSmall, color = stageColor)
                    }
                    Text(
                        text = "${selectedNode.constellation} · Evidências: ${selectedNode.evidenceCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedRaw
                    )
                    Text(
                        text = selectedNode.clinicalHypothesis,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimaryRaw
                    )
                }
            }
        }

        // 4 Constellations Grid
        grouped.forEach { (constellation, nodes) ->
            item(key = constellation) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SubstrateDark, RoundedCornerShape(4.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(constellation, style = MaterialTheme.typography.labelMedium, color = CyanBio)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        nodes.forEach { node ->
                            val isSelected = selectedNode?.nodeId == node.nodeId
                            val (borderCol, labelText) = when (node.stage) {
                                "understood" -> CyanBio to "● ${node.title}"
                                "observed" -> IndigoSynapse to "◐ ${node.title}"
                                "rumor" -> AmberAtp to "? ${node.title}"
                                else -> BorderHairline to "· Desconhecido"
                            }
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (node.stage == "unknown") TextMutedRaw else TextPrimaryRaw,
                                modifier = Modifier
                                    .background(if (isSelected) borderCol.copy(alpha = 0.18f) else PanelConcrete, RoundedCornerShape(4.dp))
                                    .border(1.dp, if (isSelected) borderCol else borderCol.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                    .clickable { onSelectNode(node.nodeId) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                    .testTag("tax_node_${node.nodeId}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenomeSpecAndMemorialsView(
    world: TuriWorldSoA,
    frame: RenderFrame,
    genomeCrcHex: String,
    scars: List<SynapticScarEntity>,
    memorialArchives: List<MemorialArchiveEntity>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("genome_spec_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1px Chromosomal Spec Sheet
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${world.genomeId} // GEN ${world.lineageGeneration}", style = MaterialTheme.typography.titleSmall, color = CyanBio)
                    Text("CRC-32 $genomeCrcHex", style = MaterialTheme.typography.labelSmall, color = ScarSilver)
                }
                SpecRow("α_consol (STW→LTW)", "${"%.4f".format(world.alphaConsol)}")
                SpecRow("λ_chem (Sensibilidade)", "${"%.2f".format(world.lambdaChem)}")
                SpecRow("β_curiosity (Epistêmico)", "${"%.2f".format(world.betaCuriosity)}")
                SpecRow("θ_breaker (Fuso Sináptico)", "${"%.2f".format(world.thetaBreaker)}", NeonFailure)
                SpecRow("Horizonte Finito", "${world.lifespanDaysTarget.toInt()} dias (Integridade ${(frame.structuralIntegrity * 100).toInt()}%)")
                SpecRow("Ciclos de Sono · Cicatrizes", "${frame.sleepCyclesCompleted} ciclos · ${frame.scarCount} cicatriz(es)")
            }
        }

        // Linear Displacement Chart of 19 Instincts (Birth weight vs Permanent Scar Shift)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("19 INSTINTOS // DESLOCAMENTO POR CICATRIZ", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                    Text("INATO → ATUAL", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
                }
                for (i in 0 until TuriConstants.INSTINCT_COUNT) {
                    val currentW = frame.instinctWeights[i]
                    val shift = frame.instinctScarShifts[i]
                    val birthW = (currentW - shift).coerceIn(0f, 1f)
                    val isScarred = kotlin.math.abs(shift) > 0.005f

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = TuriConstants.INSTINCT_NAMES[i],
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isScarred) NeonFailure else TextMutedRaw
                            )
                            Text(
                                text = if (isScarred) "${"%.2f".format(currentW)} (${"%+.2f".format(shift)})" else "${"%.2f".format(currentW)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isScarred) NeonFailure else TextPrimaryRaw
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            drawRect(PanelConcrete, Offset.Zero, Size(w, h))
                            val bx = birthW * w
                            val cx = currentW * w
                            // Base weight bar
                            drawRect(
                                color = BorderRaw,
                                topLeft = Offset.Zero,
                                size = Size(minOf(bx, cx), h)
                            )
                            // Permanent scar displacement segment
                            if (isScarred) {
                                val startX = minOf(bx, cx)
                                val segW = kotlin.math.abs(cx - bx).coerceAtLeast(3f)
                                drawRect(
                                    color = NeonFailure,
                                    topLeft = Offset(startX, 0f),
                                    size = Size(segW, h)
                                )
                            }
                            // Birth tick mark
                            drawLine(CyanBio, Offset(bx, 0f), Offset(bx, h), strokeWidth = 1.6f)
                        }
                    }
                }
            }
        }

        // Permanent Synaptic Scars Log
        if (scars.isNotEmpty()) {
            item {
                Text("REGISTRO DE CICATRIZES IRREVERSÍVEIS", style = MaterialTheme.typography.labelMedium, color = NeonFailure)
            }
            items(scars, key = { it.id }) { scar ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelConcrete, RoundedCornerShape(4.dp))
                        .border(1.dp, NeonFailure.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${scar.instinctName} (${"%+.2f".format(scar.permanentShift)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonFailure
                    )
                    Text(scar.cause, style = MaterialTheme.typography.bodySmall, color = TextMutedRaw)
                }
            }
        }

        // Archived Lineage Memorials (Past Generations)
        if (memorialArchives.isNotEmpty()) {
            item {
                Text("ARQUIVOS MEMORIAIS (LINHAGENS ANTERIORES)", style = MaterialTheme.typography.labelMedium, color = ScarSilver)
            }
            items(memorialArchives, key = { it.id }) { mem ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SubstrateDark, RoundedCornerShape(4.dp))
                        .border(1.dp, ScarSilver.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${mem.genomeId} · GEN ${mem.lineageGeneration}", style = MaterialTheme.typography.labelMedium, color = ScarSilver)
                        Text("CRC ${mem.genomeCrcHex}", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
                    }
                    Text(mem.epitaphSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimaryRaw)
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String, valueColor: Color = TextPrimaryRaw) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextMutedRaw)
        Text(value, style = MaterialTheme.typography.labelSmall, color = valueColor)
    }
}
