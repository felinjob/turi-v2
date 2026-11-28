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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw

/**
 * Clinical Xenobiological Splash & Euler Catch-Up Screen (Doc 2 & Doc 4 Sprint 2):
 * - Zero glitch, zero CRT scanlines.
 * - Citizen Sleeper-inspired Segmented Ring Euler Clock.
 * - Displays EXACTLY 3 factual Field Gospel lines on wake-up.
 */
@Composable
fun SplashCatchUpScreen(
    bootState: TuriBootState,
    timeSec: Float,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .background(SubstrateDark, RoundedCornerShape(4.dp))
                .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "TURI // INTEGRAÇÃO METABÓLICA",
                style = MaterialTheme.typography.labelMedium,
                color = CyanBio
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when (bootState) {
                    is TuriBootState.Loading -> "Lendo genoma e memória sináptica"
                    is TuriBootState.CatchingUp -> "Sincronizando épocas offline"
                    is TuriBootState.CatchUpSummary -> "Relatório de Despertar"
                    TuriBootState.Running -> "Pronto"
                },
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimaryRaw
            )

            Spacer(Modifier.height(24.dp))

            val progress = when (bootState) {
                is TuriBootState.Loading -> ((timeSec * 0.45f) % 1f)
                is TuriBootState.CatchingUp -> (bootState.done.toFloat() / bootState.total.coerceAtLeast(1)).coerceIn(0f, 1f)
                is TuriBootState.CatchUpSummary -> 1f
                TuriBootState.Running -> 1f
            }
            val accentColor = when {
                bootState is TuriBootState.CatchUpSummary && bootState.report.scarsTriggered > 0 -> NeonFailure
                bootState is TuriBootState.CatchUpSummary && bootState.report.clockTamperDetected -> AmberAtp
                else -> CyanBio
            }

            // Citizen Sleeper Segmented Ring Euler Clock (12 segments)
            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val segments = 12
                    val gapDeg = 6f
                    val sweepDeg = (360f / segments) - gapDeg
                    val strokePx = 7.dp.toPx()
                    val pad = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val filledCount = (progress * segments).toInt().coerceIn(0, segments)

                    for (s in 0 until segments) {
                        val startDeg = -90f + s * (360f / segments) + gapDeg * 0.5f
                        val isFilled = s < filledCount
                        drawArc(
                            color = if (isFilled) accentColor else BorderHairline,
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val centerMetric = when (bootState) {
                        is TuriBootState.Loading -> "INIT"
                        is TuriBootState.CatchingUp -> "${(progress * 100).toInt()}%"
                        is TuriBootState.CatchUpSummary -> "${bootState.report.epochsSimulated}"
                        TuriBootState.Running -> "100%"
                    }
                    Text(
                        text = centerMetric,
                        style = MaterialTheme.typography.titleLarge,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (bootState is TuriBootState.CatchUpSummary) "ÉPOCAS" else "EULER",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedRaw
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            when (bootState) {
                is TuriBootState.Loading -> {
                    Text(
                        text = "Verificando checksum SHA-256 e integridade do genoma binário.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedRaw
                    )
                }

                is TuriBootState.CatchingUp -> {
                    Text(
                        text = "Processando época ${bootState.done} de ${bootState.total} (passo fixo de 1 min)...",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMutedRaw
                    )
                }

                is TuriBootState.CatchUpSummary -> {
                    // Exactly 3 factual Field Gospel lines (Doc 4 Sprint 2 contract)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelConcrete, RoundedCornerShape(4.dp))
                            .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        bootState.threeFactualLines.take(3).forEachIndexed { idx, line ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "0${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor
                                )
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimaryRaw
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = AbyssBlack
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("enter_terrario_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_enter_mirror),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                TuriBootState.Running -> Unit
            }
        }
    }
}
