package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * "O Córtex" — Scientific Neural Instrument (Doc 2 & Doc 4 Sprint 3):
 * - Circular 10-Lobe Connectome Chord Diagram with hierarchical bundled top 25 salient tracts
 *   (thin translucent STW arcs vs thicker solid LTW bundles + sleep consolidation pulses).
 * - Brushing-and-Linking: tapping a lobe isolates its tracts and prints exact synaptic metrics.
 * - 2 compact Tufte Sparklines: LP(t) (Oudeyer curiosity) & Pragmatic Survival Cost.
 * - Zero glitch, zero scanlines, pure clinical clarity.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyceliumScreen(
    frame: RenderFrame,
    lexicalEntries: List<LearnedCueEntry>,
    timeSec: Float,
    modifier: Modifier = Modifier
) {
    var selectedLobe by remember { mutableIntStateOf(-1) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("cortex_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Global Dual-Weight Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text("O CÓRTEX // CONECTOMA", style = MaterialTheme.typography.titleMedium, color = TextPrimaryRaw)
                    Text(
                        text = "900 neurônios · 10 lóbulos · Top 25 vias sinápticas",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedRaw
                    )
                }
                val stateColor = when {
                    frame.isCatatonic -> NeonFailure
                    frame.isSleeping -> IndigoSynapse
                    else -> CyanBio
                }
                Text(
                    text = when {
                        frame.isCatatonic -> "LTW TRAVADA"
                        frame.isSleeping -> "STW→LTW ATIVO"
                        else -> "Δ=${"%.3f".format(frame.stwLtwDivergence)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = stateColor
                )
            }
        }

        // Circular 10-Lobe Connectome Chord Diagram with Brushing-and-Linking
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedLobe >= 0) {
                            "FOCO: ${TuriConstants.LOBE_NAMES[selectedLobe]}"
                        } else {
                            "TOQUE UM LÓBULO PARA FILTRAR VIAS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedLobe >= 0) CyanBio else TextMutedRaw
                    )
                    if (selectedLobe >= 0) {
                        Text(
                            text = "LIMPAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberAtp,
                            modifier = Modifier
                                .clickable { selectedLobe = -1 }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("connectome_chord_canvas")
                            .pointerInput(Unit) {
                                detectTapGestures { tap ->
                                    val cx = size.width * 0.5f
                                    val cy = size.height * 0.5f
                                    val dx = tap.x - cx
                                    val dy = tap.y - cy
                                    val dist = hypot(dx, dy)
                                    val outerR = min(size.width, size.height) * 0.44f
                                    if (dist > outerR * 0.35f) {
                                        var deg = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                                        if (deg < 0f) deg += 360f
                                        val lobeIdx = ((deg / 36f).toInt()).coerceIn(0, TuriConstants.LOBE_COUNT - 1)
                                        selectedLobe = if (selectedLobe == lobeIdx) -1 else lobeIdx
                                    } else {
                                        selectedLobe = -1
                                    }
                                }
                            }
                    ) {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val radius = min(size.width, size.height) * 0.42f
                        val ringStroke = 10.dp.toPx()
                        val gapDeg = 5f
                        val sweepDeg = (360f / TuriConstants.LOBE_COUNT) - gapDeg

                        // Compute perimeter anchor for each of the 10 lobes
                        val anchorX = FloatArray(TuriConstants.LOBE_COUNT)
                        val anchorY = FloatArray(TuriConstants.LOBE_COUNT)
                        for (l in 0 until TuriConstants.LOBE_COUNT) {
                            val midDeg = -90f + l * 36f + 18f
                            val rad = (midDeg * PI / 180.0).toFloat()
                            anchorX[l] = cx + cos(rad) * (radius - ringStroke * 0.65f)
                            anchorY[l] = cy + sin(rad) * (radius - ringStroke * 0.65f)
                        }

                        // Draw Top 25 Hierarchically Bundled Tracts (quadratic Bezier pulled toward center)
                        val sleepPulse = if (frame.isSleeping) ((timeSec * 0.9f) % 1f) else -1f
                        for (t in 0 until TuriConstants.TOP_CONNECTOME_TRACTS) {
                            val pre = frame.topTractPreLobe[t]
                            val post = frame.topTractPostLobe[t]
                            if (pre == post) continue
                            val stw = frame.topTractStw[t].coerceIn(0f, 1f)
                            val ltw = frame.topTractLtw[t].coerceIn(0f, 1f)
                            val isHighlighted = selectedLobe == -1 || selectedLobe == pre || selectedLobe == post
                            val alphaScale = if (isHighlighted) 1.0f else 0.12f

                            val start = Offset(anchorX[pre], anchorY[pre])
                            val end = Offset(anchorX[post], anchorY[post])
                            // Bundle pull toward center for clean readability
                            val ctrl = Offset(
                                cx + ((start.x + end.x) * 0.5f - cx) * 0.22f,
                                cy + ((start.y + end.y) * 0.5f - cy) * 0.22f
                            )
                            val path = Path().apply {
                                moveTo(start.x, start.y)
                                quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
                            }

                            // Thick solid LTW structural bundle
                            drawPath(
                                path = path,
                                color = IndigoSynapse.copy(alpha = (0.28f + ltw * 0.55f) * alphaScale),
                                style = Stroke(width = 1.4f + ltw * 3.8f, cap = StrokeCap.Round)
                            )
                            // Thin translucent STW volatile excitation arc
                            drawPath(
                                path = path,
                                color = CyanBio.copy(alpha = (0.22f + stw * 0.62f) * alphaScale),
                                style = Stroke(width = 1.0f + stw * 1.4f, cap = StrokeCap.Round)
                            )

                            // Sleep consolidation pulse bead traveling from STW to LTW
                            if (sleepPulse >= 0f && isHighlighted && t < 10) {
                                val u = (sleepPulse + t * 0.1f) % 1f
                                val inv = 1f - u
                                val px = inv * inv * start.x + 2f * inv * u * ctrl.x + u * u * end.x
                                val py = inv * inv * start.y + 2f * inv * u * ctrl.y + u * u * end.y
                                drawCircle(
                                    color = CyanBio.copy(alpha = 0.85f),
                                    radius = 2.8f,
                                    center = Offset(px, py)
                                )
                            }
                        }

                        // Draw the 10 Lobe Perimeter Arcs
                        for (l in 0 until TuriConstants.LOBE_COUNT) {
                            val startDeg = -90f + l * 36f + gapDeg * 0.5f
                            val act = frame.lobeMeanActivity[l].coerceIn(0f, 1f)
                            val isSelected = selectedLobe == l
                            val dim = selectedLobe != -1 && !isSelected
                            val arcColor = when {
                                isSelected -> CyanBio
                                l == TuriConstants.LOBE_EMOTIONAL && frame.cortisol > 0.60f -> NeonFailure
                                l == TuriConstants.LOBE_DRIVES && frame.atp < 0.28f -> AmberAtp
                                else -> Color(0xFF33485E).copy(alpha = if (dim) 0.35f else 0.75f + act * 0.25f)
                            }
                            drawArc(
                                color = arcColor,
                                startAngle = startDeg,
                                sweepAngle = sweepDeg,
                                useCenter = false,
                                topLeft = Offset(cx - radius, cy - radius),
                                size = Size(radius * 2f, radius * 2f),
                                style = Stroke(width = if (isSelected) ringStroke * 1.35f else ringStroke, cap = StrokeCap.Butt)
                            )
                        }
                    }

                    // Center summary inside chord ring
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val centerVal = if (selectedLobe >= 0) {
                            "${(frame.lobeMeanActivity[selectedLobe] * 100).toInt()}%"
                        } else {
                            "STW ${"%.2f".format(frame.meanStwMagnitude)}"
                        }
                        val subVal = if (selectedLobe >= 0) {
                            "${TuriConstants.LOBE_SIZES[selectedLobe]} NEURÔNIOS"
                        } else {
                            "LTW ${"%.2f".format(frame.meanLtwMagnitude)}"
                        }
                        Text(centerVal, style = MaterialTheme.typography.titleMedium, color = TextPrimaryRaw)
                        Text(subVal, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Interactive Lobe Selector Chips (Brushing-and-Linking accessible touch targets)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (l in 0 until TuriConstants.LOBE_COUNT) {
                        val active = selectedLobe == l
                        val pct = (frame.lobeMeanActivity[l] * 100).toInt()
                        Row(
                            modifier = Modifier
                                .background(if (active) CyanBio.copy(alpha = 0.16f) else PanelConcrete, RoundedCornerShape(4.dp))
                                .border(1.dp, if (active) CyanBio else BorderHairline, RoundedCornerShape(4.dp))
                                .clickable { selectedLobe = if (active) -1 else l }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("lobe_chip_$l"),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = TuriConstants.LOBE_SHORT_NAMES[l],
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) CyanBio else TextPrimaryRaw
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMutedRaw
                            )
                        }
                    }
                }
            }
        }

        // 2 Compact Tufte Sparklines: LP(t) & Pragmatic Cost
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TufteSparklineCard(
                    title = "PROGRESSO LP(t)",
                    currentValue = "${"%+.2f".format(frame.learningProgressLP)}",
                    samples = frame.lpSparkline,
                    cursor = frame.sparklineCursor,
                    minVal = -0.35f,
                    maxVal = 0.55f,
                    accent = CyanBio,
                    modifier = Modifier.weight(1f)
                )
                val activeG = frame.policyPragmaticCost[frame.activePolicy.coerceIn(0, TuriConstants.POLICY_COUNT - 1)]
                TufteSparklineCard(
                    title = "CUSTO PRAGMÁTICO",
                    currentValue = "${"%.2f".format(activeG)}",
                    samples = frame.pragmaticSparkline,
                    cursor = frame.sparklineCursor,
                    minVal = 0f,
                    maxVal = 1.5f,
                    accent = AmberAtp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Winner-Takes-All Active Inference Table G(pi)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("INFERÊNCIA ATIVA G(π)", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                    Text(
                        text = if (frame.atp < 0.25f) "SOBREVIVÊNCIA ≥90%" else "EQUILÍBRIO β",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (frame.atp < 0.25f) NeonFailure else TextMutedRaw
                    )
                }
                for (p in 0 until TuriConstants.POLICY_COUNT) {
                    val isWinner = p == frame.activePolicy
                    val prag = frame.policyPragmaticCost[p]
                    val epis = frame.policyEpistemicValue[p]
                    val gVal = frame.policyExpectedFreeEnergy[p]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isWinner) CyanBio.copy(alpha = 0.10f) else Color.Transparent, RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (isWinner) "▶ " else "  ") + TuriConstants.POLICY_NAMES[p],
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isWinner) CyanBio else TextPrimaryRaw
                        )
                        Text(
                            text = "P:${"%.2f".format(prag)}  E:${"%.2f".format(epis)}  G:${"%.2f".format(gVal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isWinner) CyanBio else TextMutedRaw
                        )
                    }
                }
            }
        }

        // Organic Pre-Verbal Lexical Co-Occurrences
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("TRAÇOS PRÉ-VERBAIS (CO-OCORRÊNCIA)", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                if (lexicalEntries.isEmpty()) {
                    Text(
                        text = "Nenhuma palavra ancorada ainda. Emita pistas vocais em O Espelho perto de um brinquedo em foco.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedRaw
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        lexicalEntries.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .background(PanelConcrete, RoundedCornerShape(4.dp))
                                    .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(entry.word, style = MaterialTheme.typography.labelSmall, color = CyanBio)
                                Text("${(entry.strength * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TufteSparklineCard(
    title: String,
    currentValue: String,
    samples: FloatArray,
    cursor: Int,
    minVal: Float,
    maxVal: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SubstrateDark, RoundedCornerShape(4.dp))
            .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
            Text(currentValue, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val n = samples.size
            if (n < 2) return@Canvas
            val range = (maxVal - minVal).coerceAtLeast(0.01f)
            val path = Path()
            var lastPt = Offset.Zero
            for (i in 0 until n) {
                val idx = (cursor + i) % n
                val x = (i.toFloat() / (n - 1)) * size.width
                val norm = ((samples[idx] - minVal) / range).coerceIn(0f, 1f)
                val y = size.height - norm * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                lastPt = Offset(x, y)
            }
            // Subtle baseline midline
            drawLine(
                color = BorderHairline,
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1f
            )
            drawPath(path = path, color = accent, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
            drawCircle(color = accent, radius = 3f, center = lastPt)
        }
    }
}
