package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.EpisodicMemoryEntity
import com.example.data.SynapticScarEntity
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.RotOlive
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import com.example.ui.theme.metabolicGlitchShader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Genome, Irreversible Scars & Living Epitaph Screen (Fausto Ethics):
 * - No rollback button, no checkpoint restore, no illusory "Data Earth" salvation backup.
 * - Shows the 4 immutable chromosomal parameters, all 19 primitive instincts with permanent scar shifts,
 *   and the append-only episodic chronicle of this mortal software organism.
 */
@Composable
fun GenomeChronicleScreen(
    world: TuriWorldSoA,
    frame: RenderFrame,
    chronicle: List<EpisodicMemoryEntity>,
    scars: List<SynapticScarEntity>,
    timeSec: Float,
    modifier: Modifier = Modifier
) {
    val dateFmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .metabolicGlitchShader(
                timeSec = timeSec,
                distress = frame.driveDiscomfortD,
                cortisol = frame.cortisol,
                isCatatonic = frame.isCatatonic
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mortality & Identity Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, if (frame.scarCount > 0) NeonFailure else BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "GENOMA // ${world.genomeId}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanBio
                )
                Text(
                    text = "IRREVERSÍVEL",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonFailure
                )
            }
            Text(
                text = "Sem rollback e sem backup ilusório. Cada hora ausente, cada choque e cada cicatriz sináptica moldam definitivamente este corpo finito.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMutedRaw
            )
            Text(
                text = "IDADE: ${"%.1f".format(frame.ageMinutes)} min  |  SONOS: ${frame.sleepCyclesCompleted}  |  CICATRIZES: ${frame.scarCount}",
                style = MaterialTheme.typography.labelSmall,
                color = AmberAtp
            )
        }

        // 4 Chromosomal Domains
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "4 DOMÍNIOS CROMOSSÓMICOS IMUTÁVEIS",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoSynapse
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChromosomeCell(
                    symbol = "α_consol",
                    value = "%.4f".format(world.alphaConsol),
                    desc = "STW→LTW",
                    modifier = Modifier.weight(1f)
                )
                ChromosomeCell(
                    symbol = "λ_chem",
                    value = "%.2f".format(world.lambdaChem),
                    desc = "Receptores",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChromosomeCell(
                    symbol = "β_curiosity",
                    value = "%.2f".format(world.betaCuriosity),
                    desc = "Epistémico",
                    modifier = Modifier.weight(1f)
                )
                ChromosomeCell(
                    symbol = "θ_breaker",
                    value = "%.2f".format(world.thetaBreaker),
                    desc = "Fusível LTW",
                    isDanger = frame.isCatatonic || frame.scarCount > 0,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Permanent Scars from Synaptic Hardware Fuse (theta_breaker)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, if (scars.isNotEmpty()) NeonFailure else BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CICATRIZES SINÁPTICAS PERMANENTES (${scars.size})",
                style = MaterialTheme.typography.labelLarge,
                color = if (scars.isNotEmpty()) NeonFailure else TextMutedRaw
            )
            if (scars.isEmpty()) {
                Text(
                    text = "Nenhuma catatonia registrada até agora. O fusível θ_breaker ainda não precisou sacrificar instintos para salvar a rede LTW.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMutedRaw
                )
            } else {
                scars.forEach { scar ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SubstrateDark)
                            .border(1.dp, NeonFailure.copy(alpha = 0.5f))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = scar.instinctName,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonFailure
                            )
                            Text(
                                text = "${if (scar.permanentShift >= 0) "+" else ""}${"%.2f".format(scar.permanentShift)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonFailure
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${dateFmt.format(Date(scar.timestampEpochMs))} — ${scar.cause}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMutedRaw
                        )
                    }
                }
            }
        }

        // 19 Primitive Instincts
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "19 INSTINTOS PRIMITIVOS (COM DERIVA DE CICATRIZ)",
                style = MaterialTheme.typography.labelLarge,
                color = CyanBio
            )
            for (i in 0 until TuriConstants.INSTINCT_COUNT) {
                val w = frame.instinctWeights[i].coerceIn(0f, 1f)
                val shift = frame.instinctScarShifts[i]
                val fired = frame.instinctLastFired[i] > 0.1f
                val hasScar = abs(shift) > 0.005f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (fired) CyanBio.copy(alpha = 0.12f) else SubstrateDark)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${(i + 1).toString().padStart(2, '0')} ${TuriConstants.INSTINCT_NAMES[i]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            hasScar -> NeonFailure
                            fired -> CyanBio
                            else -> TextPrimaryRaw
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (hasScar) {
                            "${(w * 100).toInt()}% (${if (shift >= 0) "+" else ""}${(shift * 100).toInt()})"
                        } else {
                            "${(w * 100).toInt()}%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasScar) NeonFailure else TextMutedRaw
                    )
                }
            }
        }

        // Append-Only Episodic Chronicle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CRÔNICA EPISÓDICA APPEND-ONLY (${chronicle.size})",
                style = MaterialTheme.typography.labelLarge,
                color = AmberAtp
            )
            if (chronicle.isEmpty()) {
                Text(
                    text = "Aguardando primeiros marcos existenciais consolidados...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMutedRaw
                )
            } else {
                chronicle.take(25).forEach { mem ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SubstrateDark)
                            .border(
                                1.dp,
                                if (mem.isTrauma) NeonFailure.copy(alpha = 0.65f) else BorderRaw.copy(alpha = 0.6f)
                            )
                            .padding(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = mem.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mem.isTrauma) NeonFailure else CyanBio
                            )
                            Text(
                                text = dateFmt.format(Date(mem.timestampEpochMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = RotOlive
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = mem.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimaryRaw
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromosomeCell(
    symbol: String,
    value: String,
    desc: String,
    isDanger: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SubstrateDark)
            .border(1.dp, if (isDanger) NeonFailure else BorderRaw)
            .padding(10.dp)
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.labelSmall,
            color = if (isDanger) NeonFailure else TextMutedRaw
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = if (isDanger) NeonFailure else TextPrimaryRaw
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.labelSmall,
            color = CyanBio
        )
    }
}
