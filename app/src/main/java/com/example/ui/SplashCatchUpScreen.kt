package com.example.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.MetabolicCrtOverlay
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import kotlin.math.sin

@Composable
fun SplashCatchUpScreen(
    bootState: TuriBootState,
    timeSec: Float,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasTrauma = bootState is TuriBootState.CatchUpSummary && bootState.report.scarsTriggered > 0
    val accent = if (hasTrauma) NeonFailure else CyanBio

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBlack)
    ) {
        // Oscilloscope carrier waveform background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height * 0.24f
            val step = 10f
            var x = 0f
            var prev = Offset(0f, midY)
            while (x < size.width) {
                val amp = if (hasTrauma) 38f else 22f
                val y = midY + sin(x * 0.025f + timeSec * 5f) * amp +
                    sin(x * 0.07f - timeSec * 9f) * (amp * 0.35f)
                val curr = Offset(x, y)
                drawLine(
                    color = accent.copy(alpha = 0.28f),
                    start = prev,
                    end = curr,
                    strokeWidth = 2f
                )
                prev = curr
                x += step
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "SYS // NEUROBLAST-SOA",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoSynapse
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (bootState) {
                    is TuriBootState.Hatching -> stringResource(R.string.splash_hatching)
                    else -> stringResource(R.string.splash_title)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimaryRaw
            )
            Spacer(modifier = Modifier.height(20.dp))

            when (bootState) {
                is TuriBootState.Hatching -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = CyanBio,
                        trackColor = PanelConcrete
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Pré-alocando FloatArray(900) neurónios, 2400 sinapses STW/LTW e malha Voronoi em RAM...",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextMutedRaw
                    )
                }

                is TuriBootState.CatchingUp -> {
                    val progress = if (bootState.epochsTotal > 0) {
                        bootState.epochsDone.toFloat() / bootState.epochsTotal.toFloat()
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = AmberAtp,
                        trackColor = PanelConcrete
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "ÉPOCAS DE EULER (1 min/passo): ${bootState.epochsDone} / ${bootState.epochsTotal}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberAtp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Integrando decaimento de ATP, sono circadiano, solidão e relaxamento STW → LTW sem explosão numérica.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMutedRaw
                    )
                }

                is TuriBootState.CatchUpSummary -> {
                    val r = bootState.report
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelConcrete)
                            .border(1.dp, if (hasTrauma) NeonFailure else BorderRaw)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ORGANISMO: ${bootState.genomeId} // AUSÊNCIA INTEGRADA",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent
                        )
                        CatchUpMetricRow("TEMPO AUSENTE", "${r.elapsedMinutes} min (${r.epochsSimulated} épocas)")
                        CatchUpMetricRow("SONO CONSOLIDADO", "${r.sleepCyclesOccurred} ciclos")
                        CatchUpMetricRow("DERIVA DE ATP", "${if (r.atpDelta >= 0) "+" else ""}${"%.1f".format(r.atpDelta * 100)}%")
                        CatchUpMetricRow("DERIVA SOLIDÃO", "${if (r.lonelinessDelta >= 0) "+" else ""}${"%.1f".format(r.lonelinessDelta * 100)}%")
                        CatchUpMetricRow(
                            "CICATRIZES θ_breaker",
                            if (r.scarsTriggered > 0) "${r.scarsTriggered} PERMANENTE(S)" else "0"
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = onContinue,
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = AbyssBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("enter_markov_button")
                    ) {
                        Text(
                            text = stringResource(R.string.splash_enter),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                is TuriBootState.Running -> Unit
            }
        }

        MetabolicCrtOverlay(
            timeSec = timeSec,
            distress = if (hasTrauma) 0.78f else 0.18f,
            cortisol = if (hasTrauma) 0.72f else 0.12f,
            isCatatonic = hasTrauma
        )
    }
}

@Composable
private fun CatchUpMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMutedRaw
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimaryRaw
        )
    }
}
