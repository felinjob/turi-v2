package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.IndigoSynapse
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.OrganismSdfBrushHolder
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.ScarSilver
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Primary Viewport — "O Espelho" (Option C: Aquário Xenoclínico):
 * - Uncluttered letterbox aquarium framing with zero glitch or CRT scanlines.
 * - 4-Layer Amphibious Bioluminescent Organism (2-block core + 6-segment spine + 4 second-order filaments
 *   + local AGSL SDF smooth-union brush on API 33+ when thermalHeadroom < 1.0 + 6-layer LOVOT expressive eyes
 *   + Adult Gray-Scott Turing dorsal pattern + irreversible dorsal scars).
 * - 4 Playground Archetypes (Elastic Sphere, Suspended Harmonic Pendulum-Bell, Photosensitive Lever + Light Beam, Micro-Seasons).
 * - Direct touch kinematics (still hold = warmth, smooth drag over body = pet/oxytocin, abrupt tap on body = adrenaline recoil).
 * - Hidden 7-tap Modo Deus diagnostic overlay & serene Memorial Archive mode when lifecycleStage == STAGE_MEMORIAL.
 */
@Composable
fun TerrarioScreen(
    frame: RenderFrame,
    genomeId: String,
    genomeCrcHex: String,
    lastSavedSha256: String,
    ringBufferDebugPtrs: Int,
    audioMuted: Boolean,
    godModeVisible: Boolean,
    timeSec: Float,
    onTitleTapped: () -> Unit,
    onDismissGodMode: () -> Unit,
    onToggleAudioMuted: () -> Unit,
    onTouchStill: (Float, Float) -> Unit,
    onTouchPet: (Float, Float) -> Unit,
    onTouchJab: (Float, Float) -> Unit,
    onDropFood: (Float, Float) -> Unit,
    onImpulseToy: (Int, Float, Float) -> Unit,
    onToggleSurface: () -> Unit,
    onToggleSleep: () -> Unit,
    onToggleVigil: () -> Unit,
    onEmitAuditoryCue: (String) -> Unit,
    onHatchNewLineage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var voiceDrawerOpen by remember { mutableStateOf(false) }
    var cueInput by remember { mutableStateOf("") }
    val sdfBrushHolder = remember { OrganismSdfBrushHolder() }

    val iecDotColor = when (frame.iecAlertLevel) {
        TuriConstants.IEC_RED -> NeonFailure
        TuriConstants.IEC_AMBER -> AmberAtp
        else -> CyanBio
    }
    val isVigilActive = frame.presenceMode != TuriConstants.PRESENCE_NONE || frame.musicActive

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBlack)
    ) {
        // 1. Minimal Uncluttered Clinical Top Bar (Option C)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SubstrateDark)
                .border(1.dp, BorderHairline)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clickable(onClick = onTitleTapped)
                    .padding(vertical = 4.dp)
                    .testTag("organism_header_title")
            ) {
                // Single IEC 60601-1-8 status dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(iecDotColor)
                )
                Column {
                    Text(
                        text = genomeId,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimaryRaw
                    )
                    val stageLabel = TuriConstants.STAGE_LABELS.getOrElse(frame.lifecycleStage) { "NEONATO" }
                    val stateSuffix = when {
                        frame.lifecycleStage == TuriConstants.STAGE_MEMORIAL -> "MEMORIAL SELADO"
                        frame.isCatatonic -> "CATATONIA"
                        frame.isEstivating -> "ESTIVAÇÃO ADPF"
                        frame.isSleeping -> "SONO STW→LTW"
                        frame.musicActive -> "MÚSICA PASSIVA"
                        else -> TuriConstants.SEASON_LABELS.getOrElse(frame.microSeasonPhase) { "EQUILÍBRIO" }
                    }
                    Text(
                        text = "$stageLabel · $stateSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (frame.iecAlertLevel == TuriConstants.IEC_NOMINAL) TextMutedRaw else iecDotColor
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Silent Vigil Toggle
                IconButton(
                    onClick = onToggleVigil,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("vigil_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SelfImprovement,
                        contentDescription = stringResource(R.string.cd_toggle_vigil),
                        tint = if (isVigilActive) CyanBio else TextMutedRaw
                    )
                }
                // Bioacoustic Audio Mute Toggle
                IconButton(
                    onClick = onToggleAudioMuted,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("audio_mute_button")
                ) {
                    Icon(
                        imageVector = if (audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_toggle_audio),
                        tint = if (audioMuted) TextMutedRaw else TextPrimaryRaw
                    )
                }
            }
        }

        // 2. Main Aquarium Viewport (or Memorial Archive when lifecycleStage == STAGE_MEMORIAL)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(AbyssBlack)
        ) {
            if (frame.lifecycleStage == TuriConstants.STAGE_MEMORIAL) {
                MemorialArchiveOverlay(
                    genomeId = genomeId,
                    frame = frame,
                    genomeCrcHex = genomeCrcHex,
                    onHatchNewLineage = onHatchNewLineage
                )
            } else {
                // Interactive Aquarium Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("terrario_canvas")
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { tap ->
                                    val nx = (tap.x / size.width).coerceIn(0.05f, 0.95f)
                                    val ny = (tap.y / size.height).coerceIn(0.08f, 0.92f)
                                    val distTuri = hypot(nx - frame.posX[0], ny - frame.posY[0])
                                    val distBall = hypot(nx - frame.posX[1], ny - frame.posY[1])
                                    val distLever = hypot(nx - frame.posX[2], ny - frame.posY[2])
                                    val distBell = hypot(nx - frame.posX[3], ny - frame.posY[3])
                                    when {
                                        distBall < 0.11f -> onImpulseToy(TuriConstants.ENTITY_BALL, (nx - frame.posX[1]) * -4.2f, -0.35f)
                                        distLever < 0.11f -> onImpulseToy(TuriConstants.ENTITY_LEVER, 0f, 0f)
                                        distBell < 0.11f -> onImpulseToy(TuriConstants.ENTITY_BELL, 0f, 0f)
                                        distTuri < 0.11f -> onTouchJab(nx, ny) // abrupt poke -> adrenaline recoil
                                        else -> onTouchStill(nx, ny)
                                    }
                                },
                                onLongPress = { pos ->
                                    val nx = (pos.x / size.width).coerceIn(0.05f, 0.95f)
                                    val ny = (pos.y / size.height).coerceIn(0.08f, 0.92f)
                                    onTouchStill(nx, ny)
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            var lastPetEmitX = -1f
                            var lastPetEmitY = -1f
                            detectDragGestures(
                                onDragEnd = {
                                    lastPetEmitX = -1f
                                    lastPetEmitY = -1f
                                }
                            ) { change, _ ->
                                val nx = (change.position.x / size.width).coerceIn(0.05f, 0.95f)
                                val ny = (change.position.y / size.height).coerceIn(0.08f, 0.92f)
                                val moved = hypot(nx - lastPetEmitX, ny - lastPetEmitY)
                                if (moved > 0.045f) {
                                    lastPetEmitX = nx
                                    lastPetEmitY = ny
                                    val distTuri = hypot(nx - frame.posX[0], ny - frame.posY[0])
                                    if (distTuri < 0.22f) {
                                        onTouchPet(nx, ny)
                                    } else {
                                        onTouchStill(nx, ny)
                                    }
                                }
                            }
                        }
                ) {
                    drawAquariumEnvironment(frame, timeSec)
                    drawPlaygroundArchetypes(frame, timeSec)
                    drawAmphibiousOrganism(frame, sdfBrushHolder, timeSec)
                }

                // Minimal diegetic pre-verbal syllable whisper (no HUD clutter)
                if (!frame.isEstivating && frame.babbleTimerSec > 2.2f) {
                    val babble = TuriConstants.resolveBabbleText(frame.babbleCategory, frame.babbleVariant)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                            .background(SubstrateDark.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                            .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = babble,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (frame.isCatatonic) NeonFailure else CyanBio
                        )
                    }
                }

                // Minimal bottom-left clinical micro-telemetry pill (tabular mono, quiet)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .background(SubstrateDark.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val atpColor = if (frame.atp < 0.25f) NeonFailure else if (frame.atp < 0.42f) AmberAtp else TextPrimaryRaw
                    Text(
                        text = "ATP ${(frame.atp * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = atpColor
                    )
                    Text(
                        text = "D(H) ${"%.2f".format(frame.driveDiscomfortD)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedRaw
                    )
                    Text(
                        text = "LP ${"%+.2f".format(frame.learningProgressLP)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (frame.learningProgressLP > 0.04f) CyanBio else TextMutedRaw
                    )
                }

                // Hidden 7-Tap Modo Deus Monochrome Diagnostic Overlay
                if (godModeVisible) {
                    ModoDeusOverlay(
                        frame = frame,
                        genomeCrcHex = genomeCrcHex,
                        lastSavedSha256 = lastSavedSha256,
                        ringBufferDebugPtrs = ringBufferDebugPtrs,
                        onDismiss = onDismissGodMode,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }
            }
        }

        // 3. Optional Collapsible Pre-Verbal Auditory Cue Drawer
        if (voiceDrawerOpen && frame.lifecycleStage != TuriConstants.STAGE_MEMORIAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark)
                    .border(1.dp, BorderHairline)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cueInput,
                    onValueChange = { cueInput = it.take(18) },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Palavra no habitat (ex: bola, luz, sino)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMutedRaw
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimaryRaw),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanBio,
                        unfocusedBorderColor = BorderRaw,
                        cursorColor = CyanBio
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auditory_cue_input")
                )
                Button(
                    onClick = {
                        if (cueInput.isNotBlank()) {
                            onEmitAuditoryCue(cueInput)
                            cueInput = ""
                            voiceDrawerOpen = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanBio, contentColor = AbyssBlack),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("send_auditory_cue_button")
                ) {
                    Text("EMITIR", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // 4. Clean Compact Action Strip (strictly 4 tactile laboratory controls, >=48dp targets)
        if (frame.lifecycleStage != TuriConstants.STAGE_MEMORIAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubstrateDark)
                    .border(1.dp, BorderHairline)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClinicalActionPill(
                    label = "NUTRIR",
                    icon = Icons.Filled.Restaurant,
                    active = false,
                    accent = AmberAtp,
                    testTag = "action_drop_food",
                    onClick = { onDropFood(0.50f, 0.28f) },
                    modifier = Modifier.weight(1f)
                )
                ClinicalActionPill(
                    label = if (frame.isIceSurface) "GELO" else "MUSGO",
                    icon = Icons.Filled.Grain,
                    active = frame.isIceSurface,
                    accent = CyanBio,
                    testTag = "action_toggle_surface",
                    onClick = onToggleSurface,
                    modifier = Modifier.weight(1f)
                )
                ClinicalActionPill(
                    label = if (frame.isSleeping) "ACORDAR" else "SONO",
                    icon = if (frame.isSleeping) Icons.Filled.WbSunny else Icons.Filled.Nightlight,
                    active = frame.isSleeping,
                    accent = IndigoSynapse,
                    testTag = "action_toggle_sleep",
                    onClick = onToggleSleep,
                    modifier = Modifier.weight(1f)
                )
                ClinicalActionPill(
                    label = "VOZ",
                    icon = Icons.Filled.GraphicEq,
                    active = voiceDrawerOpen,
                    accent = CyanBio,
                    testTag = "action_toggle_voice",
                    onClick = { voiceDrawerOpen = !voiceDrawerOpen },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ClinicalActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (active) accent else TextPrimaryRaw
    Row(
        modifier = modifier
            .height(48.dp)
            .background(if (active) accent.copy(alpha = 0.14f) else PanelConcrete, RoundedCornerShape(4.dp))
            .border(1.dp, if (active) accent else BorderHairline, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun ModoDeusOverlay(
    frame: RenderFrame,
    genomeCrcHex: String,
    lastSavedSha256: String,
    ringBufferDebugPtrs: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headPtr = (ringBufferDebugPtrs ushr 16) and 0xFFFF
    val tailPtr = ringBufferDebugPtrs and 0xFFFF
    Column(
        modifier = modifier
            .width(230.dp)
            .background(AbyssBlack.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
            .border(1.dp, TextMutedRaw, RoundedCornerShape(4.dp))
            .padding(10.dp)
            .testTag("modo_deus_overlay"),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MODO DEUS // RAW", style = MaterialTheme.typography.labelSmall, color = TextPrimaryRaw)
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar diagnóstico", tint = TextMutedRaw, modifier = Modifier.size(16.dp))
            }
        }
        Text("TICK: ${frame.tick} | SIM: ${frame.targetSimHz}Hz | FPS: ${frame.targetFps}", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
        Text("ADPF HEADROOM: ${"%.2f".format(frame.thermalHeadroom)}", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
        Text("RING PTR: H=$headPtr T=$tailPtr", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
        Text("INTEGRITY: ${(frame.structuralIntegrity * 100).toInt()}% | SCAR: 0x${frame.scarMask.toString(16)}", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
        Text("CRC32: $genomeCrcHex", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
        Text("SHA256: ${lastSavedSha256.take(10)}...", style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
        Text("CLOCK TAMPER: ${frame.tamperDetectedCount}", style = MaterialTheme.typography.labelSmall, color = if (frame.tamperDetectedCount > 0) AmberAtp else TextMutedRaw)
    }
}

@Composable
private fun MemorialArchiveOverlay(
    genomeId: String,
    frame: RenderFrame,
    genomeCrcHex: String,
    onHatchNewLineage: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.DarkMode,
            contentDescription = "Arquivo Memorial",
            tint = ScarSilver,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "ARQUIVO MEMORIAL // $genomeId",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryRaw
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Ciclo vital encerrado aos ${"%.1f".format(frame.ageMinutes / 1440.0)} dias. " +
                "${frame.sleepCyclesCompleted} ciclos de sono consolidados · ${frame.scarCount} cicatriz(es) preservadas.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMutedRaw
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "GENOMA BINÁRIO CRC-32: $genomeCrcHex",
            style = MaterialTheme.typography.labelSmall,
            color = ScarSilver
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onHatchNewLineage,
            colors = ButtonDefaults.buttonColors(containerColor = CyanBio, contentColor = AbyssBlack),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .height(50.dp)
                .testTag("hatch_new_lineage_button")
        ) {
            Text("ECLODIR NOVA LINHAGEM (PRESERVAR TAXONOMIA)", style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ============================================================================
// Procedural Aquarium & 4-Layer Amphibious Organism Renderer (Zero Allocation)
// ============================================================================

private fun DrawScope.drawAquariumEnvironment(frame: RenderFrame, timeSec: Float) {
    val w = size.width
    val h = size.height

    // Deep abyssal clinical vignette
    val bgCenter = if (frame.isIceSurface) Color(0xFF0B1420) else Color(0xFF090F17)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(bgCenter, AbyssBlack),
            center = Offset(w * 0.5f, h * 0.48f),
            radius = maxOf(w, h) * 0.72f
        )
    )

    // Subtle calibration hairlines (1px laboratory grid margins)
    val gridColor = BorderHairline.copy(alpha = 0.45f)
    val marginX = w * 0.04f
    val marginY = h * 0.06f
    drawLine(gridColor, Offset(marginX, marginY), Offset(w - marginX, marginY), 1f)
    drawLine(gridColor, Offset(marginX, h - marginY), Offset(w - marginX, h - marginY), 1f)

    // Shared Attention / Music spotlight halo
    if (frame.spotlightIntensity > 0.25f) {
        val haloColor = if (frame.musicActive) IndigoSynapse else CyanBio
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(haloColor.copy(alpha = 0.14f * frame.spotlightIntensity), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = min(w, h) * 0.45f
            ),
            radius = min(w, h) * 0.45f,
            center = Offset(w * 0.5f, h * 0.48f)
        )
    }

    // Archetype 3: Warm Light Beam cast by Photosensitive Lever
    if (frame.lightBeamActive) {
        val leverPos = Offset(frame.posX[TuriConstants.ENTITY_LEVER] * w, frame.posY[TuriConstants.ENTITY_LEVER] * h)
        val beamTarget = Offset(frame.lightBeamX * w, frame.lightBeamY * h)
        val conePath = Path().apply {
            moveTo(leverPos.x, leverPos.y)
            lineTo(beamTarget.x - 52f, beamTarget.y - 42f)
            lineTo(beamTarget.x + 52f, beamTarget.y + 42f)
            close()
        }
        drawPath(
            path = conePath,
            brush = Brush.linearGradient(
                colors = listOf(AmberAtp.copy(alpha = 0.26f), AmberAtp.copy(alpha = 0.04f)),
                start = leverPos,
                end = beamTarget
            )
        )
        drawCircle(
            color = AmberAtp.copy(alpha = 0.18f),
            radius = min(w, h) * 0.11f,
            center = beamTarget
        )
    }

    // Micro-Season visual hint (Condensation fine droplets on glass edge)
    if (frame.microSeasonPhase == TuriConstants.SEASON_CONDENSATION) {
        for (i in 0 until 10) {
            val dx = ((i * 97 + 19) % 100) / 100f * w
            val dy = (((i * 53 + (timeSec * 4f).toInt()) % 100) / 100f) * h
            drawCircle(
                color = CyanBio.copy(alpha = 0.14f),
                radius = 2.2f,
                center = Offset(dx, dy)
            )
        }
    }

    // Touch warmth ripple
    if (frame.touchWarmthRipple > 0.02f) {
        val rCenter = Offset(frame.touchRippleX * w, frame.touchRippleY * h)
        val rRadius = (1f - frame.touchWarmthRipple) * min(w, h) * 0.18f + 12f
        drawCircle(
            color = CyanBio.copy(alpha = frame.touchWarmthRipple * 0.45f),
            radius = rRadius,
            center = rCenter,
            style = Stroke(width = 1.6f)
        )
    }
}

private fun DrawScope.drawPlaygroundArchetypes(frame: RenderFrame, timeSec: Float) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)

    // Archetype 1: Elastic Sphere
    if (frame.entityActive[TuriConstants.ENTITY_BALL]) {
        val cx = frame.posX[TuriConstants.ENTITY_BALL] * w
        val cy = frame.posY[TuriConstants.ENTITY_BALL] * h
        val r = frame.radius[TuriConstants.ENTITY_BALL] * minDim
        val pulse = frame.entityPulse[TuriConstants.ENTITY_BALL]
        drawCircle(
            color = CyanBio.copy(alpha = 0.16f + pulse * 0.25f),
            radius = r * (1.25f + pulse * 0.2f),
            center = Offset(cx, cy)
        )
        drawCircle(
            color = PanelConcrete,
            radius = r,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = CyanBio.copy(alpha = 0.85f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.2f)
        )
    }

    // Archetype 3: Photosensitive Lever
    if (frame.entityActive[TuriConstants.ENTITY_LEVER]) {
        val cx = frame.posX[TuriConstants.ENTITY_LEVER] * w
        val cy = frame.posY[TuriConstants.ENTITY_LEVER] * h
        val r = frame.radius[TuriConstants.ENTITY_LEVER] * minDim
        val activeColor = if (frame.lightBeamActive) AmberAtp else TextMutedRaw
        drawCircle(color = PanelConcrete, radius = r * 0.85f, center = Offset(cx, cy))
        drawCircle(color = activeColor, radius = r * 0.85f, center = Offset(cx, cy), style = Stroke(2f))
        val armAngle = if (frame.leverState > 0.5f) -0.6f else 0.6f
        val tip = Offset(cx + cos(armAngle) * r * 1.25f, cy + sin(armAngle) * r * 1.25f)
        drawLine(activeColor, Offset(cx, cy), tip, strokeWidth = 4f, cap = StrokeCap.Round)
        drawCircle(activeColor, radius = 5.5f, center = tip)
    }

    // Archetype 2: Suspended Harmonic Pendulum-Bell
    if (frame.entityActive[TuriConstants.ENTITY_BELL]) {
        val anchor = Offset(0.80f * w, 0.06f * h)
        val cx = frame.posX[TuriConstants.ENTITY_BELL] * w
        val cy = frame.posY[TuriConstants.ENTITY_BELL] * h
        val r = frame.radius[TuriConstants.ENTITY_BELL] * minDim * 0.82f
        val res = frame.bellResonance
        drawLine(BorderRaw, anchor, Offset(cx, cy), strokeWidth = 1.8f)
        if (res > 0.05f) {
            drawCircle(
                color = IndigoSynapse.copy(alpha = res * 0.45f),
                radius = r * (1.2f + (1f - res) * 1.4f),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6f)
            )
        }
        drawCircle(color = PanelConcrete, radius = r, center = Offset(cx, cy))
        drawCircle(
            color = if (res > 0.1f) IndigoSynapse else TextMutedRaw,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.2f)
        )
    }

    // Nutrient Pellets
    for (slot in TuriConstants.FIRST_FOOD_SLOT until TuriConstants.MAX_ENTITIES) {
        if (!frame.entityActive[slot]) continue
        val cx = frame.posX[slot] * w
        val cy = frame.posY[slot] * h
        val r = frame.radius[slot] * minDim * 0.65f
        val glow = 0.7f + sin(timeSec * 3f + slot) * 0.15f
        drawCircle(color = AmberAtp.copy(alpha = 0.22f * glow), radius = r * 1.9f, center = Offset(cx, cy))
        drawCircle(color = AmberAtp, radius = r, center = Offset(cx, cy))
    }
}

private fun DrawScope.drawAmphibiousOrganism(
    frame: RenderFrame,
    sdfBrushHolder: OrganismSdfBrushHolder,
    timeSec: Float
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)

    val stageScale = when (frame.lifecycleStage) {
        TuriConstants.STAGE_NEONATE -> 0.80f
        TuriConstants.STAGE_JUVENILE -> 0.92f
        TuriConstants.STAGE_ADULT -> 1.00f
        else -> 0.96f
    }

    val breath = sin(frame.breathPhase) * 0.045f
    val headCenter = Offset(frame.headX * w, frame.headY * h)
    val torsoCenter = Offset(frame.torsoX * w, frame.torsoY * h)
    val headR = minDim * 0.072f * stageScale * (1f + breath * 0.6f)
    val torsoR = minDim * 0.088f * stageScale * (1f + breath)

    // Clinical bioluminescent hue strictly modulated by biological state (Option C + IEC discipline)
    val bodyCoreColor = when {
        frame.isCatatonic -> Color(0xFF473642)
        frame.isEstivating -> Color(0xFF3E4A56)
        frame.cortisol > 0.62f -> Color(0xFF8C3A45)
        frame.isSleeping -> Color(0xFF28557A)
        else -> Color(0xFF1F7D96)
    }
    val rimColor = when {
        frame.isCatatonic -> NeonFailure.copy(alpha = 0.72f)
        frame.atp < 0.25f -> AmberAtp.copy(alpha = 0.82f)
        frame.musicActive -> IndigoSynapse.copy(alpha = 0.88f)
        else -> CyanBio.copy(alpha = 0.88f)
    }

    // 1. 4 Sensory Filaments (2nd-order spring curves drawn behind head/torso)
    for (f in 0 until TuriConstants.FILAMENT_COUNT) {
        val anchor = if (f < 2) headCenter else torsoCenter
        val tip = Offset(frame.filamentTipsX[f] * w, frame.filamentTipsY[f] * h)
        val mid = Offset((anchor.x + tip.x) * 0.5f, (anchor.y + tip.y) * 0.5f - 8f)
        val path = Path().apply {
            moveTo(anchor.x, anchor.y)
            quadraticTo(mid.x, mid.y, tip.x, tip.y)
        }
        drawPath(
            path = path,
            color = rimColor.copy(alpha = 0.55f),
            style = Stroke(width = if (f < 2) 3.2f else 2.5f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = rimColor.copy(alpha = 0.85f),
            radius = if (f < 2) 4.2f else 3.2f,
            center = tip
        )
    }

    // 2. 6-Segment Articulated Spine Tail
    var prevPt = torsoCenter
    for (i in 0 until TuriConstants.SPINE_SEGMENTS) {
        val segPt = Offset(frame.spineX[i] * w, frame.spineY[i] * h)
        val frac = 1f - (i.toFloat() / TuriConstants.SPINE_SEGMENTS)
        val segR = torsoR * (0.58f * frac + 0.14f)
        drawLine(
            color = bodyCoreColor.copy(alpha = 0.75f),
            start = prevPt,
            end = segPt,
            strokeWidth = segR * 1.55f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = bodyCoreColor.copy(alpha = 0.85f),
            radius = segR,
            center = segPt
        )
        drawCircle(
            color = rimColor.copy(alpha = 0.35f * frac),
            radius = segR,
            center = segPt,
            style = Stroke(width = 1.4f)
        )
        prevPt = segPt
    }

    // 3. 2-Block + Spine Smooth-Union Core (Local AGSL SDF Brush on API 33+ when thermalHeadroom < 1.0, else Canvas translucent)
    val turingMaturity = ((frame.sleepCyclesCompleted / 4f) + frame.lifecycleStage * 0.25f).coerceIn(0f, 1f)
    val sdfBrush = if (frame.thermalHeadroom < 1.00f) {
        sdfBrushHolder.updateAndGetBrush(
            headX = headCenter.x,
            headY = headCenter.y,
            torsoX = torsoCenter.x,
            torsoY = torsoCenter.y,
            tail1X = frame.spineX[1] * w,
            tail1Y = frame.spineY[1] * h,
            tail2X = frame.spineX[3] * w,
            tail2Y = frame.spineY[3] * h,
            tail3X = frame.spineX[5] * w,
            tail3Y = frame.spineY[5] * h,
            headR = headR,
            torsoR = torsoR,
            tailR = torsoR * 0.44f,
            glow = if (frame.isSleeping) 0.45f else 0.85f,
            turingPhase = turingMaturity,
            turingSeed = (frame.turingSeed and 0xFFFFL).toFloat() * 0.001f,
            baseR = bodyCoreColor.red,
            baseG = bodyCoreColor.green,
            baseB = bodyCoreColor.blue,
            coreR = rimColor.red,
            coreG = rimColor.green,
            coreB = rimColor.blue
        )
    } else {
        null
    }

    // Soft local subsurface glow
    val bodyMid = Offset((headCenter.x + torsoCenter.x) * 0.5f, (headCenter.y + torsoCenter.y) * 0.5f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(rimColor.copy(alpha = 0.18f), Color.Transparent),
            center = bodyMid,
            radius = torsoR * 2.2f
        ),
        radius = torsoR * 2.2f,
        center = bodyMid
    )

    if (sdfBrush != null) {
        // Compute tight local bounding box around head, torso, and spine (never full-screen!)
        var minX = min(headCenter.x, torsoCenter.x)
        var maxX = maxOf(headCenter.x, torsoCenter.x)
        var minY = min(headCenter.y, torsoCenter.y)
        var maxY = maxOf(headCenter.y, torsoCenter.y)
        for (i in 0 until TuriConstants.SPINE_SEGMENTS) {
            val sx = frame.spineX[i] * w
            val sy = frame.spineY[i] * h
            if (sx < minX) minX = sx
            if (sx > maxX) maxX = sx
            if (sy < minY) minY = sy
            if (sy > maxY) maxY = sy
        }
        val pad = torsoR * 1.9f
        val left = (minX - pad).coerceAtLeast(0f)
        val top = (minY - pad).coerceAtLeast(0f)
        val right = (maxX + pad).coerceAtMost(w)
        val bottom = (maxY + pad).coerceAtMost(h)
        drawRect(
            brush = sdfBrush,
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f))
        )
    } else {
        // High-polish layered amphibious fallback (API 24..32 or ADPF headroom >= 1.00)
        drawLine(
            color = bodyCoreColor,
            start = torsoCenter,
            end = headCenter,
            strokeWidth = (headR + torsoR) * 0.88f,
            cap = StrokeCap.Round
        )
        drawCircle(color = bodyCoreColor, radius = torsoR, center = torsoCenter)
        drawCircle(color = bodyCoreColor, radius = headR, center = headCenter)
        drawCircle(color = rimColor.copy(alpha = 0.55f), radius = torsoR, center = torsoCenter, style = Stroke(2f))
        drawCircle(color = rimColor.copy(alpha = 0.65f), radius = headR, center = headCenter, style = Stroke(2f))
    }

    // Adult/Juvenile Dorsal Gray-Scott Turing Pattern (emerges across real sleep cycles!)
    if (frame.sleepCyclesCompleted > 0 || frame.lifecycleStage >= TuriConstants.STAGE_JUVENILE) {
        val maturity = ((frame.sleepCyclesCompleted / 4f) + frame.lifecycleStage * 0.25f).coerceIn(0.25f, 1f)
        for (gy in 0 until TuriConstants.TURING_GRID_DIM) {
            for (gx in 0 until TuriConstants.TURING_GRID_DIM) {
                val v = frame.turingPatternGrid[gy * TuriConstants.TURING_GRID_DIM + gx]
                if (v > 0.16f) {
                    val ox = ((gx - 3.5f) / 4.2f) * torsoR * 0.72f
                    val oy = ((gy - 3.5f) / 4.2f) * torsoR * 0.72f
                    drawCircle(
                        color = CyanBio.copy(alpha = (v * 0.42f * maturity).coerceIn(0f, 0.45f)),
                        radius = torsoR * 0.11f,
                        center = Offset(torsoCenter.x + ox, torsoCenter.y + oy)
                    )
                }
            }
        }
    }

    // Permanent Irreversible Dorsal Scars (silvery striations from theta_breaker!)
    if (frame.scarMask != 0) {
        val scarStripes = Integer.bitCount(frame.scarMask).coerceIn(1, 5)
        for (s in 0 until scarStripes) {
            val offset = (s - (scarStripes - 1) * 0.5f) * (torsoR * 0.26f)
            drawLine(
                color = ScarSilver.copy(alpha = 0.85f),
                start = Offset(torsoCenter.x - torsoR * 0.42f, torsoCenter.y + offset - 4f),
                end = Offset(torsoCenter.x + torsoR * 0.36f, torsoCenter.y + offset + 5f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }
    }

    // 4. 6-Layer Expressive LOVOT Eyes on Head Block
    val angle = frame.headAngle + frame.headMicroTilt
    val fwdX = cos(angle)
    val fwdY = sin(angle)
    val rightX = -sin(angle)
    val rightY = cos(angle)

    val eyeForward = headR * 0.36f
    val eyeSpread = headR * 0.36f
    val eyeR = headR * (if (frame.lifecycleStage == TuriConstants.STAGE_NEONATE) 0.30f else 0.25f)

    val gazeDx = frame.gazeTargetX * w - headCenter.x
    val gazeDy = frame.gazeTargetY * h - headCenter.y
    val gazeLen = hypot(gazeDx, gazeDy).coerceAtLeast(1f)
    val lookX = (gazeDx / gazeLen) * eyeR * 0.24f
    val lookY = (gazeDy / gazeLen) * eyeR * 0.24f

    for (side in -1..1 step 2) {
        val ec = Offset(
            headCenter.x + fwdX * eyeForward + rightX * (side * eyeSpread),
            headCenter.y + fwdY * eyeForward + rightY * (side * eyeSpread)
        )
        if (frame.eyelidOpenness < 0.18f) {
            // Closed eyelid arc (sleeping / blinking / catatonia)
            drawLine(
                color = TextPrimaryRaw.copy(alpha = 0.72f),
                start = Offset(ec.x - rightX * eyeR * 0.85f, ec.y - rightY * eyeR * 0.85f),
                end = Offset(ec.x + rightX * eyeR * 0.85f, ec.y + rightY * eyeR * 0.85f),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        } else {
            // Layer 1: Soft sclera rim
            drawCircle(color = Color(0xFF0A141E), radius = eyeR * 1.12f, center = ec)
            // Layer 2: Translucent sclera
            drawCircle(color = Color(0xFFD6E8F2), radius = eyeR, center = ec)
            // Layer 3: Deep bioluminescent iris
            val irisCenter = Offset(ec.x + lookX, ec.y + lookY)
            drawCircle(
                color = if (frame.cortisol > 0.62f) Color(0xFF7D2E3A) else Color(0xFF0E4B63),
                radius = eyeR * 0.76f,
                center = irisCenter
            )
            // Layer 4: Dynamic pupil scaled by Adrenaline + Prediction Error
            drawCircle(
                color = AbyssBlack,
                radius = eyeR * (0.28f + frame.pupilDilation * 0.36f),
                center = irisCenter
            )
            // Layer 5: Dual specular catchlights (gives immediate biological aliveness)
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = eyeR * 0.20f,
                center = Offset(irisCenter.x - eyeR * 0.22f, irisCenter.y - eyeR * 0.24f)
            )
            drawCircle(
                color = CyanBio.copy(alpha = 0.65f),
                radius = eyeR * 0.10f,
                center = Offset(irisCenter.x + eyeR * 0.18f, irisCenter.y + eyeR * 0.20f)
            )
            // Layer 6: Upper eyelid veil when drowsy/blinking
            val veil = (1f - frame.eyelidOpenness).coerceIn(0f, 1f)
            if (veil > 0.05f) {
                drawLine(
                    color = bodyCoreColor,
                    start = Offset(ec.x - eyeR, ec.y - eyeR * (1f - veil)),
                    end = Offset(ec.x + eyeR, ec.y - eyeR * (1f - veil)),
                    strokeWidth = eyeR * veil * 1.6f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
