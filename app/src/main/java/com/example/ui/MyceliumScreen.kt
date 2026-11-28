package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
import com.example.ecs.TuriWorldSoA
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.MetabolicCrtOverlay
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.OxytocinOrganic
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.RotOlive
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import com.example.ui.theme.metabolicGlitchShader
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Selene's Visceral Synaptic Laboratory ("Cérebro-Micélio"):
 * Renders the 900-neuron 10-lobe FloatArray topology as an organic procedural Voronoi mycelium web
 * where short-term STW sparks branch and visibly heal/fuse into thick LTW trunks during sleep.
 */
@Composable
fun MyceliumScreen(
    world: TuriWorldSoA,
    frame: RenderFrame,
    timeSec: Float,
    modifier: Modifier = Modifier
) {
    var selectedLobe by remember { mutableIntStateOf(TuriConstants.LOBE_DECISION_WTA) }
    val canvasCd = stringResource(R.string.cd_mycelium_canvas)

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
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CÉREBRO-MICÉLIO // 900 NEURÓNIOS SoA",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimaryRaw
                )
                Text(
                    text = if (frame.isSleeping) {
                        "CICATRIZAÇÃO ATIVA: STW → LTW (${frame.sleepCyclesCompleted} ciclos)"
                    } else {
                        "PLASTICIDADE HEBBIANA CONTÍNUA // Δ(STW-LTW) ${"%.3f".format(frame.stwLtwDivergence)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (frame.isSleeping) CyanBio else TextMutedRaw
                )
            }
            Text(
                text = "2400 SIN",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoSynapse
            )
        }

        // Procedural Voronoi / Mycelium Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .background(SubstrateDark)
                .border(1.dp, if (frame.isCatatonic) NeonFailure else BorderRaw)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = canvasCd }
                    .testTag("mycelium_canvas")
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val nx = offset.x / size.width.coerceAtLeast(1)
                            val ny = offset.y / size.height.coerceAtLeast(1)
                            var nearestLobe = selectedLobe
                            var bestD = 999f
                            for (m in 0 until world.myceliumCount) {
                                val d = hypot(world.myceliumX[m] - nx, world.myceliumY[m] - ny)
                                if (d < bestD) {
                                    bestD = d
                                    nearestLobe = world.myceliumLobe[m]
                                }
                            }
                            selectedLobe = nearestLobe
                        }
                    }
            ) {
                val count = world.myceliumCount
                val w = size.width
                val h = size.height

                // 1. Soft Voronoi cell luminescence per ganglion
                for (i in 0 until count) {
                    val gx = world.myceliumX[i] * w
                    val gy = world.myceliumY[i] * h
                    val lobe = world.myceliumLobe[i]
                    val isSelected = lobe == selectedLobe
                    val ltw = frame.myceliumLtwDensity[i]
                    val cellColor = when {
                        frame.isCatatonic -> RotOlive
                        isSelected -> AmberAtp
                        lobe == TuriConstants.LOBE_EMOTIONAL -> OxytocinOrganic
                        lobe == TuriConstants.LOBE_DECISION_WTA -> CyanBio
                        else -> IndigoSynapse
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                cellColor.copy(alpha = (0.10f + ltw * 0.22f) * (if (isSelected) 1.5f else 1f)),
                                Color.Transparent
                            ),
                            center = Offset(gx, gy),
                            radius = (w * 0.14f) * (0.7f + ltw * 0.6f)
                        ),
                        radius = (w * 0.14f) * (0.7f + ltw * 0.6f),
                        center = Offset(gx, gy)
                    )
                }

                // 2. Organic Mycelium Connections (LTW thick scarred trunks + STW jittering electric filaments)
                for (i in 0 until count) {
                    val ax = world.myceliumX[i] * w
                    val ay = world.myceliumY[i] * h
                    for (j in i + 1 until count) {
                        val bx = world.myceliumX[j] * w
                        val by = world.myceliumY[j] * h
                        val dist = hypot(bx - ax, by - ay)
                        if (dist < w * 0.26f) {
                            val ltwStrength = (frame.myceliumLtwDensity[i] + frame.myceliumLtwDensity[j]) * 0.5f
                            val stwEnergy = (frame.myceliumStwEnergy[i] + frame.myceliumStwEnergy[j]) * 0.5f

                            // Midpoint organic warp
                            val mx = (ax + bx) * 0.5f + sin(timeSec * 1.4f + i * 1.7f) * 6f
                            val my = (ay + by) * 0.5f + cos(timeSec * 1.2f + j * 1.3f) * 6f

                            // Thick LTW fibrous root trunk
                            val trunkColor = if (frame.isCatatonic) RotOlive else CyanBio
                            val trunkWidth = 1.2f + ltwStrength * 3.8f
                            drawLine(
                                color = trunkColor.copy(alpha = (0.18f + ltwStrength * 0.52f).coerceIn(0f, 0.8f)),
                                start = Offset(ax, ay),
                                end = Offset(mx, my),
                                strokeWidth = trunkWidth
                            )
                            drawLine(
                                color = trunkColor.copy(alpha = (0.18f + ltwStrength * 0.52f).coerceIn(0f, 0.8f)),
                                start = Offset(mx, my),
                                end = Offset(bx, by),
                                strokeWidth = trunkWidth
                            )

                            // Spurious electric STW filament overlaid
                            if (stwEnergy > 0.26f) {
                                val sparkJitter = sin(timeSec * 12f + i * j) * 4.5f
                                drawLine(
                                    color = IndigoSynapse.copy(alpha = (stwEnergy * 0.7f).coerceIn(0.1f, 0.85f)),
                                    start = Offset(ax, ay),
                                    end = Offset(mx + sparkJitter, my - sparkJitter),
                                    strokeWidth = 1.3f
                                )
                                drawLine(
                                    color = AmberAtp.copy(alpha = (stwEnergy * 0.55f).coerceIn(0.1f, 0.7f)),
                                    start = Offset(mx + sparkJitter, my - sparkJitter),
                                    end = Offset(bx, by),
                                    strokeWidth = 1.1f
                                )
                            }

                            // During Sleep: visible glowing healing pulses traveling STW -> LTW!
                            if (frame.isSleeping && (i + j) % 2 == 0) {
                                val phase = ((timeSec * 0.9f + (i * 0.17f)) % 1f)
                                val px = ax + (bx - ax) * phase
                                val py = ay + (by - ay) * phase
                                drawCircle(
                                    color = CyanBio.copy(alpha = 0.92f),
                                    radius = 3.2f,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }

                // 3. Voronoi Ganglion Nuclei
                for (i in 0 until count) {
                    val gx = world.myceliumX[i] * w
                    val gy = world.myceliumY[i] * h
                    val lobe = world.myceliumLobe[i]
                    val isSelected = lobe == selectedLobe
                    val energy = frame.myceliumStwEnergy[i]
                    val r = (3.5f + frame.myceliumLtwDensity[i] * 5f) * (if (isSelected) 1.35f else 1f)
                    drawCircle(
                        color = if (isSelected) AmberAtp else CyanBio,
                        radius = r,
                        center = Offset(gx, gy)
                    )
                    if (isSelected) {
                        drawCircle(
                            color = AmberAtp.copy(alpha = 0.65f),
                            radius = r + 5f + sin(timeSec * 6f) * 2f,
                            center = Offset(gx, gy),
                            style = Stroke(width = 1.5f)
                        )
                    } else if (energy > 0.65f) {
                        drawCircle(
                            color = IndigoSynapse.copy(alpha = 0.55f),
                            radius = r + 3.5f,
                            center = Offset(gx, gy),
                            style = Stroke(width = 1f)
                        )
                    }
                }
            }

            // Selected Lobe Overlay Badge
            val lobeAct = frame.lobeMeanActivity[selectedLobe.coerceIn(0, TuriConstants.LOBE_COUNT - 1)]
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(AbyssBlack.copy(alpha = 0.85f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "LÓBULO #${selectedLobe + 1}: ${TuriConstants.LOBE_NAMES[selectedLobe]} (${TuriConstants.LOBE_SIZES[selectedLobe]}n)",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberAtp
                )
                Text(
                    text = "ATIV ${(lobeAct * 100).toInt()}%  |  LTW ${"%.2f".format(frame.meanLtwMagnitude)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanBio
                )
            }

            MetabolicCrtOverlay(
                timeSec = timeSec,
                distress = frame.driveDiscomfortD,
                cortisol = frame.cortisol,
                isCatatonic = frame.isCatatonic
            )
        }

        // Active Inference G(pi) & Oudeyer Learning Progress LP(t) Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "INFERÊNCIA ATIVA G(π) & OUDEYER LP(t)",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanBio
                )
                Text(
                    text = "E_t=${"%.2f".format(frame.currentPredictionError)} | LP=${"%.3f".format(frame.learningProgressLP)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = IndigoSynapse
                )
            }

            for (p in 0 until TuriConstants.POLICY_COUNT) {
                val isWinner = p == frame.activePolicy
                val gVal = frame.policyExpectedFreeEnergy[p]
                val prag = frame.policyPragmaticCost[p]
                val epist = frame.policyEpistemicValue[p]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isWinner) CyanBio.copy(alpha = 0.14f) else AbyssBlack.copy(alpha = 0.45f))
                        .border(1.dp, if (isWinner) CyanBio else BorderRaw.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (if (isWinner) "▶ " else "  ") + TuriConstants.POLICY_NAMES[p],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isWinner) CyanBio else TextPrimaryRaw
                    )
                    Text(
                        text = "PRAG ${"%.2f".format(prag)} | EPIS ${"%.2f".format(epist)} | G=${"%.2f".format(gVal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isWinner) AmberAtp else TextMutedRaw
                    )
                }
            }
        }

        // 16-Neuron Drive Lobe Oscilloscope Grid (13 Active Drives + 3 Reserve)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "LÓBULO DE PULSÕES (16 NEURÓNIOS)",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberAtp
                )
                Text(
                    text = "R_homeo ${if (frame.homeostaticReward >= 0) "+" else ""}${"%.2f".format(frame.homeostaticReward)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (frame.homeostaticReward >= 0) OxytocinOrganic else NeonFailure
                )
            }

            // 4 rows x 4 cells
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (col in 0 until 4) {
                        val idx = row * 4 + col
                        val v = frame.driveNeurons[idx].coerceIn(0f, 1f)
                        val isAlert = (idx == 0 || idx == 1 || idx == 4 || idx == 6 || idx == 8) && v > 0.55f
                        val cellColor = when {
                            idx >= TuriConstants.ACTIVE_DRIVE_COUNT -> BorderRaw
                            isAlert -> NeonFailure
                            v > 0.55f -> CyanBio
                            else -> IndigoSynapse
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(cellColor.copy(alpha = 0.08f + v * 0.22f))
                                .border(1.dp, cellColor.copy(alpha = 0.55f))
                                .padding(horizontal = 5.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = TuriConstants.DRIVE_NAMES[idx].take(7),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMutedRaw,
                                maxLines = 1
                            )
                            Text(
                                text = "${(v * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (idx >= TuriConstants.ACTIVE_DRIVE_COUNT) TextMutedRaw else cellColor
                            )
                        }
                    }
                }
            }
        }
    }
}
