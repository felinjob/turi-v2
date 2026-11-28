package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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

/**
 * "Cobertor de Markov" — Personal Baselines & Real Hardware Sensory Instrument (Doc 2 & Doc 4 Sprint 3):
 * - 7-day Cold-Start Calibration banner during neonatal baseline acquisition.
 * - Personal Baseline Bands (p25-p75 shaded range, p50 median tick, live value marker)
 *   alongside absolute genome thresholds (H* and theta_breaker).
 * - 1-pixel Teenage-Engineering sensor grid: Light, High-Pass Accel (auto-suspended in sleep),
 *   Battery, Passive Music (12s/8s hysteresis, zero mic permission), ADPF Thermal Headroom tiers.
 * - Silent Vigil presence selector & flash-safe lifecycle snapshot indicator.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkovPresenceScreen(
    frame: RenderFrame,
    sensorsEnabled: Boolean,
    hasLightSensor: Boolean,
    hasAccelSensor: Boolean,
    journalCount: Int,
    lastSavedEpochMs: Long,
    onToggleSensors: (Boolean) -> Unit,
    onSelectPresenceMode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("markov_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Column {
                Text("COBERTOR DE MARKOV // TELEMETRIA", style = MaterialTheme.typography.titleMedium, color = TextPrimaryRaw)
                Text(
                    text = "Fronteira sensorial estrita · Faixas pessoais p25–p75 · Sensores reais",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedRaw
                )
            }
        }

        // 7-Day Cold-Start Calibration Banner (Doc 2 & Doc 4)
        if (frame.isColdStartCalibration) {
            item {
                val daysElapsed = (frame.ageMinutes / 1440.0).coerceIn(0.0, 7.0)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelConcrete, RoundedCornerShape(4.dp))
                        .border(1.dp, CyanBio.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "CALIBRAÇÃO BASAL (DIA ${"%.1f".format(daysElapsed)} / 7.0)",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanBio
                    )
                    Text(
                        text = "Nos primeiros 7 dias, os intervalos p25–p75 adaptam-se ao ritmo real do organismo. Limites absolutos do genoma (H* e θ_breaker) permanecem ativos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedRaw
                    )
                }
            }
        }

        // Personal Baseline Bands (p25 - p50 - p75 + H* / theta_breaker)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("FAIXAS PESSOAIS (p25–p75) & LIMIARES", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                    Text("θ=${"%.2f".format(frame.thetaBreaker)}", style = MaterialTheme.typography.labelSmall, color = NeonFailure)
                }

                val liveValues = floatArrayOf(
                    frame.atp,
                    frame.cortisol,
                    frame.oxytocin,
                    ((frame.learningProgressLP + 0.4f) / 1.25f).coerceIn(0f, 1f),
                    frame.loneliness
                )
                val absoluteMarkers = floatArrayOf(
                    frame.setpointsHStar[0], // ATP H*
                    frame.thetaBreaker,      // Cortisol breaker threshold
                    frame.setpointsHStar[4], // Oxytocin H*
                    -1f,
                    0.92f                    // Offline abandonment threshold
                )

                for (b in 0 until TuriConstants.BASELINE_BIOMARKER_COUNT) {
                    val live = liveValues[b]
                    val p25 = frame.baselineP25[b]
                    val p50 = frame.baselineP50[b]
                    val p75 = frame.baselineP75[b]
                    val absRef = absoluteMarkers[b]

                    val statusColor = when (b) {
                        0 -> if (live < 0.12f) NeonFailure else if (live < 0.28f) AmberAtp else CyanBio
                        1 -> if (live > frame.thetaBreaker) NeonFailure else if (live > 0.58f) AmberAtp else CyanBio
                        4 -> if (live > 0.85f) NeonFailure else if (live > 0.65f) AmberAtp else CyanBio
                        else -> CyanBio
                    }

                    PersonalBaselineBandRow(
                        name = TuriConstants.BIOMARKER_NAMES[b],
                        liveValue = live,
                        displayText = if (b == 3) "${"%+.2f".format(frame.learningProgressLP)}" else "${(live * 100).toInt()}%",
                        p25 = p25,
                        p50 = p50,
                        p75 = p75,
                        absMarker = absRef,
                        absMarkerIsDanger = (b == 1 || b == 4),
                        accent = statusColor
                    )
                }
            }
        }

        // 1-Pixel Teenage-Engineering Hardware Sensor Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderRaw, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("SENSORES REAIS DO APARELHO", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                        Text("Zero microfone · Zero localização · Zero notificação", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
                    }
                    Switch(
                        checked = sensorsEnabled,
                        onCheckedChange = onToggleSensors,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AbyssBlack,
                            checkedTrackColor = CyanBio
                        ),
                        modifier = Modifier.testTag("sensors_toggle_switch")
                    )
                }

                // 2x2 + 1 ADPF 1px sensor cells
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SensorGridCell(
                        title = "LUMINOSIDADE",
                        value = if (hasLightSensor) "${frame.ambientLux.toInt()} lx" else "INDISP.",
                        detail = if (frame.ambientLux < 20f) "Melatonina +" else "Vigília solar",
                        accent = if (frame.ambientLux < 20f) IndigoSynapse else TextPrimaryRaw,
                        modifier = Modifier.weight(1f)
                    )
                    SensorGridCell(
                        title = "ACELERÔMETRO 1.5Hz",
                        value = when {
                            frame.isSleeping || frame.isEstivating -> "SUSPENSO"
                            !hasAccelSensor -> "INDISP."
                            else -> "${"%.1f".format(frame.accelHighPassMagnitude)} m/s²"
                        },
                        detail = if (frame.isSleeping) "Pausa em sono" else if (frame.accelHighPassMagnitude > 7.5f) "Choque!" else "Normal",
                        accent = if (frame.accelHighPassMagnitude > 7.5f) NeonFailure else TextPrimaryRaw,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SensorGridCell(
                        title = "ENERGIA / NINHO",
                        value = "${frame.batteryPercent.toInt()}%",
                        detail = if (frame.isCharging) "Carregando (calor+)" else "Bateria livre",
                        accent = if (frame.batteryPercent < 20f) AmberAtp else TextPrimaryRaw,
                        modifier = Modifier.weight(1f)
                    )
                    SensorGridCell(
                        title = "MÚSICA PASSIVA",
                        value = if (frame.musicActive) "ATIVA" else "SILÊNCIO",
                        detail = if (frame.musicActive) "${frame.musicSessionSec.toInt()}s · 12s/8s" else "AudioManager",
                        accent = if (frame.musicActive) IndigoSynapse else TextMutedRaw,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Full-width ADPF Thermal Headroom Bar
                val thermalAccent = when {
                    frame.thermalHeadroom >= 1.00f -> NeonFailure
                    frame.thermalHeadroom >= 0.95f -> AmberAtp
                    frame.thermalHeadroom >= 0.85f -> AmberAtp
                    else -> CyanBio
                }
                val thermalTierLabel = when {
                    frame.thermalHeadroom >= 1.00f -> "ESTIVAÇÃO (30fps · 5Hz · Shader OFF)"
                    frame.thermalHeadroom >= 0.95f -> "LETARGIA (30fps · 10Hz)"
                    frame.thermalHeadroom >= 0.85f -> "ATENUAÇÃO (45fps · 15Hz)"
                    else -> "NOMINAL (60fps · 15Hz)"
                }
                SensorGridCell(
                    title = "ADPF THERMAL HEADROOM (POLL 10s)",
                    value = "${"%.2f".format(frame.thermalHeadroom)}",
                    detail = thermalTierLabel,
                    accent = thermalAccent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Silent Vigil / Shared Attention Context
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
                    Text("ATENÇÃO COMPARTILHADA", style = MaterialTheme.typography.labelMedium, color = TextPrimaryRaw)
                    Text("${(frame.sustainedPresenceSec / 60f).toInt()} min acum.", style = MaterialTheme.typography.labelSmall, color = CyanBio)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TuriConstants.PRESENCE_LABELS.forEachIndexed { idx, label ->
                        val selected = frame.presenceMode == idx
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) AbyssBlack else TextPrimaryRaw,
                            modifier = Modifier
                                .background(if (selected) CyanBio else PanelConcrete, RoundedCornerShape(4.dp))
                                .border(1.dp, if (selected) CyanBio else BorderHairline, RoundedCornerShape(4.dp))
                                .clickable { onSelectPresenceMode(idx) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("presence_mode_$idx")
                        )
                    }
                }
            }
        }

        // Flash NAND Protection Readout
        item {
            val savedAgoSec = if (lastSavedEpochMs > 0L) ((System.currentTimeMillis() - lastSavedEpochMs) / 1000L).coerceAtLeast(0L) else 0L
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelConcrete, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("PROTEÇÃO FLASH NAND (ROOM)", style = MaterialTheme.typography.labelSmall, color = TextPrimaryRaw)
                    Text("Gravação atômica apenas em onPause/onStop/BatteryLow", style = MaterialTheme.typography.bodySmall, color = TextMutedRaw)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("RAM: $journalCount ev", style = MaterialTheme.typography.labelSmall, color = CyanBio)
                    Text("Save: ${savedAgoSec}s", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
                }
            }
        }
    }
}

@Composable
private fun PersonalBaselineBandRow(
    name: String,
    liveValue: Float,
    displayText: String,
    p25: Float,
    p50: Float,
    p75: Float,
    absMarker: Float,
    absMarkerIsDanger: Boolean,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(name, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
            Text(
                text = "p50:${(p50 * 100).toInt()}%  |  $displayText",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val w = size.width
            val h = size.height
            // Track background
            drawRect(color = PanelConcrete, topLeft = Offset.Zero, size = Size(w, h))
            // Personal p25..p75 shaded IQR band
            val bandStart = p25.coerceIn(0f, 1f) * w
            val bandEnd = p75.coerceIn(p25, 1f) * w
            drawRect(
                color = BorderRaw.copy(alpha = 0.7f),
                topLeft = Offset(bandStart, 1f),
                size = Size((bandEnd - bandStart).coerceAtLeast(3f), h - 2f)
            )
            // Personal p50 median hairline
            val medX = p50.coerceIn(0f, 1f) * w
            drawLine(TextPrimaryRaw.copy(alpha = 0.55f), Offset(medX, 0f), Offset(medX, h), strokeWidth = 1.5f)
            // Absolute genome threshold marker (H* or theta_breaker)
            if (absMarker in 0f..1f) {
                val absX = absMarker * w
                drawLine(
                    color = if (absMarkerIsDanger) NeonFailure else AmberAtp,
                    start = Offset(absX, 0f),
                    end = Offset(absX, h),
                    strokeWidth = 2f
                )
            }
            // Live reading indicator
            val liveX = liveValue.coerceIn(0f, 1f) * w
            drawCircle(color = accent, radius = 4.5f, center = Offset(liveX, h * 0.5f))
        }
    }
}

@Composable
private fun SensorGridCell(
    title: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PanelConcrete, RoundedCornerShape(4.dp))
            .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, maxLines = 1)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = TextMutedRaw, maxLines = 1)
    }
}
