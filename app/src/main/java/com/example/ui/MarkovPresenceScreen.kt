package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.OxytocinOrganic
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.SodiumSpotlight
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import com.example.ui.theme.metabolicGlitchShader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Markov Blanket & Organic Shared Attention Screen:
 * Exposes live zero-permission Android hardware transducers (Ambient Light, High-Pass Accel, Battery)
 * and non-gamified Shared Presence sessions (real elapsed time = R_social).
 */
@Composable
fun MarkovPresenceScreen(
    frame: RenderFrame,
    timeSec: Float,
    sensorsEnabled: Boolean,
    hasLightSensor: Boolean,
    hasAccelSensor: Boolean,
    journalCount: Int,
    lastSavedEpochMs: Long,
    onToggleSensors: (Boolean) -> Unit,
    onSelectPresenceMode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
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
        Text(
            text = "COBERTOR DE MARKOV // TRANSDUTORES & PRESENÇA",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimaryRaw
        )
        Text(
            text = "Nenhum sensor ou toque edita o cérebro diretamente. Todo sinal cruza a fila circular zero-allocation como estímulo sensorial puro.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMutedRaw
        )

        // Shared Attention Spotlight Selector (Non-Gamified Presence)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(
                    width = 1.dp,
                    color = if (frame.presenceMode != TuriConstants.PRESENCE_NONE) SodiumSpotlight else BorderRaw
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ATENÇÃO COMPARTILHADA (R_social)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SodiumSpotlight
                )
                Text(
                    text = "${(frame.sustainedPresenceSec / 60f).toInt()}m ${(frame.sustainedPresenceSec % 60f).toInt()}s",
                    style = MaterialTheme.typography.labelLarge,
                    color = OxytocinOrganic
                )
            }
            Text(
                text = "Sem botões de elogio ou minigames. A recompensa social do Turi nasce exclusivamente do seu tempo contínuo de vigília e foco.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMutedRaw
            )

            // 5 Presence Modes in 2 clean rows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (mode in 0..2) {
                    PresenceModeButton(
                        label = TuriConstants.PRESENCE_LABELS[mode],
                        selected = frame.presenceMode == mode,
                        onClick = { onSelectPresenceMode(mode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("presence_mode_$mode")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (mode in 3..4) {
                    PresenceModeButton(
                        label = TuriConstants.PRESENCE_LABELS[mode],
                        selected = frame.presenceMode == mode,
                        onClick = { onSelectPresenceMode(mode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("presence_mode_$mode")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HOLOFOTE NO TERRÁRIO: ${(frame.spotlightIntensity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SodiumSpotlight
                )
                Text(
                    text = "R_social: +${"%.3f".format(frame.socialReward)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OxytocinOrganic
                )
            }
        }

        // Real Android Hardware Sensors Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SENSORES FÍSICOS DO APARELHO",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanBio
                    )
                    Text(
                        text = if (sensorsEnabled) "Escuta ativa (zero permissões invasivas)" else "Sensores pausados",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedRaw
                    )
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

            SensorSignalRow(
                title = "LUZ AMBIENTE (TYPE_LIGHT)",
                status = if (hasLightSensor) "${"%.0f".format(frame.ambientLux)} lux" else "INDISPONÍVEL",
                impact = if (frame.ambientLux < 20f) "Melatonina ↑ (Penumbra)" else "Vigília circadiana",
                level = (frame.ambientLux / 500f).coerceIn(0f, 1f),
                color = SodiumSpotlight
            )
            SensorSignalRow(
                title = "ACELERÓMETRO PASSA-ALTA",
                status = if (hasAccelSensor) "${"%.2f".format(frame.accelHighPassMagnitude)} m/s²" else "INDISPONÍVEL",
                impact = if (frame.accelHighPassMagnitude > 7.5f) "CHOQUE! Adrenalina/Dor ↑" else "Movimento suave / estável",
                level = (frame.accelHighPassMagnitude / 12f).coerceIn(0f, 1f),
                color = if (frame.accelHighPassMagnitude > 7.5f) NeonFailure else IndigoSynapse
            )
            SensorSignalRow(
                title = "BATERIA & NINHO TÉRMICO",
                status = "${frame.batteryPercent.toInt()}% ${if (frame.isCharging) "[CARREGANDO]" else ""}",
                impact = if (frame.isCharging) "Calor estável no ninho" else "Energia autónoma",
                level = (frame.batteryPercent / 100f).coerceIn(0f, 1f),
                color = if (frame.batteryPercent < 20f) NeonFailure else AmberAtp
            )
        }

        // Organic Auditory Co-occurrence Traces (Pre-Epic 5 LTW seeds)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelConcrete)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "COOCORRÊNCIA AUDITIVA ORGÂNICA (PRÉ-ÉPICO 5)",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoSynapse
            )
            var hasAnyCue = false
            for (i in 0 until 8) {
                val word = frame.learnedCueWords[i]
                if (word.isNotEmpty()) {
                    hasAnyCue = true
                    val strength = frame.learnedCueLtwStrength[i]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SubstrateDark)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "\"$word\"", style = MaterialTheme.typography.labelLarge, color = CyanBio)
                        Text(
                            text = "TRAÇO LTW ${(strength * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (strength > 0.5f) OxytocinOrganic else TextMutedRaw
                        )
                    }
                }
            }
            if (!hasAnyCue) {
                Text(
                    text = "Nenhum som emitido ainda. Fale ou escreva palavras no campo AR // do Terrário enquanto o Turi explora objetos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMutedRaw
                )
            }
        }

        // Flash-Safe Room Persistence & RAM Journal Telemetry
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SubstrateDark)
                .border(1.dp, BorderRaw)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "MEMÓRIA NAND // PERSISTÊNCIA LIFECYCLE-ONLY",
                style = MaterialTheme.typography.labelLarge,
                color = AmberAtp
            )
            val savedText = if (lastSavedEpochMs > 0L) {
                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(lastSavedEpochMs))
            } else {
                "—"
            }
            Text(
                text = "Journal em RAM: $journalCount deltas  |  Último Snapshot Room: $savedText",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimaryRaw
            )
            Text(
                text = "Gravação atômica SHA-256 ocorre apenas em onPause, onStop ou bateria crítica.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMutedRaw
            )
        }
    }
}

@Composable
private fun PresenceModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .background(if (selected) SodiumSpotlight.copy(alpha = 0.22f) else SubstrateDark)
            .border(1.dp, if (selected) SodiumSpotlight else BorderRaw)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) SodiumSpotlight else TextPrimaryRaw,
            maxLines = 1
        )
    }
}

@Composable
private fun SensorSignalRow(
    title: String,
    status: String,
    impact: String,
    level: Float,
    color: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SubstrateDark)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
            Text(text = status, style = MaterialTheme.typography.labelLarge, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(PanelConcrete)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(level.coerceIn(0f, 1f))
                    .height(3.dp)
                    .background(color)
            )
        }
        Text(text = impact, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
    }
}
