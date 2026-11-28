package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ecs.RenderFrame
import com.example.ecs.TuriConstants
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
import com.example.ui.theme.SodiumSpotlight
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TextPrimaryRaw
import com.example.ui.theme.metabolicGlitchShader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun TerrarioScreen(
    frame: RenderFrame,
    genomeId: String,
    timeSec: Float,
    onTouchWorld: (Float, Float) -> Unit,
    onDropFood: (Float, Float) -> Unit,
    onImpulseToy: (Int, Float, Float) -> Unit,
    onToggleSurface: () -> Unit,
    onToggleSleep: () -> Unit,
    onEmitAuditoryCue: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var foodDropArmed by remember { mutableStateOf(false) }
    var cueInput by remember { mutableStateOf("") }
    val canvasCd = stringResource(R.string.cd_turi_canvas)

    val crisis = ((frame.driveDiscomfortD * 0.6f) + (frame.cortisol * 0.55f) +
        (if (frame.isCatatonic) 0.7f else 0f)).coerceIn(0f, 1f)
    val jitterOffset = if (crisis > 0.45f) sin(timeSec * 37f) * (crisis * 3.5f) else 0f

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
    ) {
        // Top Raw Telemetry Strip (glitch-reactive to cortisol & hunger)
        TerrarioHudHeader(
            frame = frame,
            genomeId = genomeId,
            crisis = crisis,
            jitterX = jitterOffset
        )

        // Full-bleed 2D Physics & Generative Organism Habitat ("O Espelho")
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .border(
                    width = 1.dp,
                    color = when {
                        frame.isCatatonic -> NeonFailure
                        crisis > 0.52f -> NeonFailure.copy(alpha = 0.75f)
                        frame.spotlightIntensity > 0.45f -> SodiumSpotlight.copy(alpha = 0.65f)
                        else -> BorderRaw
                    }
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = canvasCd }
                    .testTag("terrario_canvas")
                    .pointerInput(foodDropArmed) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                            val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                            if (foodDropArmed) {
                                onDropFood(nx, ny)
                                foodDropArmed = false
                            } else {
                                // Check if user tapped Ball, Lever, or Bell directly
                                val hitToy = findHitToy(frame, nx, ny)
                                if (hitToy != -1) {
                                    val pushX = (frame.posX[hitToy] - nx) * 3.2f + 0.25f
                                    val pushY = (frame.posY[hitToy] - ny) * 3.2f - 0.18f
                                    onImpulseToy(hitToy, pushX, pushY)
                                } else {
                                    onTouchWorld(nx, ny)
                                }
                            }
                        }
                    }
            ) {
                drawHabitatFloor(frame, timeSec, crisis)
                drawSharedAttentionSpotlight(frame, timeSec)
                drawPlaygroundEntities(frame, timeSec)
                drawImperfectTuriOrganism(frame, timeSec, crisis)
                drawTouchAndAcousticWaves(frame)
            }

            // Floating Pre-Verbal Babble & Active Policy Readout inside Habitat
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stateLabel = when {
                    frame.isCatatonic -> "CATATONIA // θ_breaker"
                    frame.isSleeping -> "SONO // STW→LTW"
                    else -> TuriConstants.POLICY_NAMES[frame.activePolicy.coerceIn(0, TuriConstants.POLICY_COUNT - 1)]
                }
                val stateColor = when {
                    frame.isCatatonic -> NeonFailure
                    frame.isSleeping -> IndigoSynapse
                    else -> CyanBio
                }
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = stateColor,
                    modifier = Modifier
                        .background(AbyssBlack.copy(alpha = 0.82f))
                        .border(1.dp, stateColor.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                if (frame.presenceMode != TuriConstants.PRESENCE_NONE) {
                    Text(
                        text = "HOLOFOTE: ${TuriConstants.PRESENCE_LABELS[frame.presenceMode]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SodiumSpotlight,
                        modifier = Modifier
                            .background(AbyssBlack.copy(alpha = 0.82f))
                            .border(1.dp, SodiumSpotlight.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Pre-Verbal Vocalization Bubble (Bottom-left of habitat)
            if (frame.currentBabble.isNotEmpty()) {
                Text(
                    text = "» ${frame.currentBabble}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (crisis > 0.55f) NeonFailure else CyanBio,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .background(AbyssBlack.copy(alpha = 0.84f))
                        .border(1.dp, BorderRaw)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            // Surface Friction Indicator (Bottom-right of habitat)
            Text(
                text = if (frame.isIceSurface) "SOLO: GELO μ=0.04" else "SOLO: MUSGO μ=0.24",
                style = MaterialTheme.typography.labelSmall,
                color = if (frame.isIceSurface) CyanBio else TextMutedRaw,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .background(AbyssBlack.copy(alpha = 0.80f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )

            // CRT / Dither / Glitch Overlay
            MetabolicCrtOverlay(
                timeSec = timeSec,
                distress = frame.driveDiscomfortD,
                cortisol = frame.cortisol,
                isCatatonic = frame.isCatatonic
            )
        }

        // Physical Controls Strip (Zero gamified Skinner buttons!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HabitatActionChip(
                label = if (foodDropArmed) "TOQUE CHÃO" else "PELOTA",
                icon = Icons.Filled.Grain,
                active = foodDropArmed,
                accent = AmberAtp,
                cd = stringResource(R.string.cd_feed_action),
                testTag = "action_feed_button",
                onClick = { foodDropArmed = !foodDropArmed },
                modifier = Modifier.weight(1f)
            )
            HabitatActionChip(
                label = "IMPULSO",
                icon = Icons.Filled.SportsBaseball,
                active = false,
                accent = IndigoSynapse,
                cd = stringResource(R.string.cd_toy_action),
                testTag = "action_toy_button",
                onClick = {
                    val angle = (timeSec * 3.7f)
                    onImpulseToy(TuriConstants.ENTITY_BALL, cos(angle) * 0.52f, sin(angle) * 0.52f)
                },
                modifier = Modifier.weight(1f)
            )
            HabitatActionChip(
                label = if (frame.isIceSurface) "GELO" else "MUSGO",
                icon = if (frame.isIceSurface) Icons.Filled.AcUnit else Icons.Filled.Terrain,
                active = frame.isIceSurface,
                accent = CyanBio,
                cd = stringResource(R.string.cd_surface_action),
                testTag = "action_surface_button",
                onClick = onToggleSurface,
                modifier = Modifier.weight(1f)
            )
            HabitatActionChip(
                label = if (frame.isSleeping) "ACORDAR" else "SONO",
                icon = if (frame.isSleeping) Icons.Filled.WbSunny else Icons.Filled.Bedtime,
                active = frame.isSleeping,
                accent = IndigoSynapse,
                cd = stringResource(R.string.cd_sleep_action),
                testTag = "action_sleep_button",
                onClick = onToggleSleep,
                modifier = Modifier.weight(1f)
            )
        }

        // Organic Auditory Cue Input (Enters strictly as acoustic wave in Markov Blanket)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 8.dp, top = 2.dp)
                .background(SubstrateDark)
                .border(1.dp, BorderRaw)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "AR //",
                style = MaterialTheme.typography.labelSmall,
                color = TextMutedRaw
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (cueInput.isEmpty()) {
                    Text(
                        text = "Emitir som/palavra no terrário (coocorrência orgânica)...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMutedRaw.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = cueInput,
                    onValueChange = { cueInput = it.take(18) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = TextPrimaryRaw),
                    cursorBrush = SolidColor(CyanBio),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (cueInput.isNotBlank()) {
                                onEmitAuditoryCue(cueInput)
                                cueInput = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .testTag("auditory_cue_input")
                )
            }
            IconButton(
                onClick = {
                    if (cueInput.isNotBlank()) {
                        onEmitAuditoryCue(cueInput)
                        cueInput = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("send_auditory_cue_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.cd_send_signal),
                    tint = if (cueInput.isNotBlank()) CyanBio else TextMutedRaw
                )
            }
        }
    }
}

@Composable
private fun TerrarioHudHeader(
    frame: RenderFrame,
    genomeId: String,
    crisis: Float,
    jitterX: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SubstrateDark)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$genomeId  //  ${"%.1f".format(frame.ageMinutes)}m",
                style = MaterialTheme.typography.titleMedium,
                color = if (crisis > 0.55f) NeonFailure else TextPrimaryRaw
            )
            Text(
                text = "LP(t) ${if (frame.learningProgressLP >= 0) "+" else ""}${"%.3f".format(frame.learningProgressLP)}",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoSynapse
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RawBiochemMiniBar("ATP", frame.atp, if (frame.atp < 0.28f) NeonFailure else AmberAtp, Modifier.weight(1f))
            RawBiochemMiniBar("D(Ht)", frame.driveDiscomfortD, if (frame.driveDiscomfortD > 0.52f) NeonFailure else CyanBio, Modifier.weight(1f))
            RawBiochemMiniBar("CORT", frame.cortisol, if (frame.cortisol > 0.55f) NeonFailure else RotOlive, Modifier.weight(1f))
            RawBiochemMiniBar("OXIT", frame.oxytocin, OxytocinOrganic, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RawBiochemMiniBar(
    label: String,
    value: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMutedRaw)
            Text(text = "${(clamped * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = color)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(PanelConcrete)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(4.dp)
                    .background(color)
            )
        }
    }
}

@Composable
private fun HabitatActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    cd: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .background(if (active) accent.copy(alpha = 0.22f) else PanelConcrete)
            .border(1.dp, if (active) accent else BorderRaw)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = cd,
            tint = if (active) accent else TextPrimaryRaw,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else TextPrimaryRaw,
            maxLines = 1
        )
    }
}

private fun findHitToy(frame: RenderFrame, nx: Float, ny: Float): Int {
    for (id in 1..TuriConstants.ENTITY_BELL) {
        if (!frame.entityActive[id]) continue
        val d = hypot(frame.posX[id] - nx, frame.posY[id] - ny)
        if (d < frame.radius[id] + 0.07f) return id
    }
    return -1
}

private fun DrawScope.drawHabitatFloor(frame: RenderFrame, timeSec: Float, crisis: Float) {
    // Raw dark substrate background
    val bgTop = if (frame.isIceSurface) Color(0xFF0A131C) else Color(0xFF080B0F)
    val bgBot = if (frame.isIceSurface) Color(0xFF0F1D29) else Color(0xFF0D1114)
    drawRect(
        brush = Brush.verticalGradient(listOf(bgTop, bgBot)),
        size = size
    )

    // Raw concrete / ice fracture grid
    val gridColor = if (frame.isIceSurface) CyanBio.copy(alpha = 0.11f) else BorderRaw.copy(alpha = 0.30f)
    val step = size.width / 8f
    var x = step
    while (x < size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }

    // Dithering moss / crack specks on floor
    val speckColor = if (crisis > 0.55f) RotOlive.copy(alpha = 0.25f) else BorderRaw.copy(alpha = 0.45f)
    for (i in 0 until 28) {
        val sx = ((sin(i * 12.9898f) * 43758.5453f) % 1f).let { if (it < 0f) it + 1f else it } * size.width
        val sy = ((sin(i * 78.233f) * 19341.123f) % 1f).let { if (it < 0f) it + 1f else it } * size.height
        val sSize = if (i % 3 == 0) 3.5f else 2f
        drawRect(speckColor, Offset(sx, sy), Size(sSize, sSize))
    }
}

private fun DrawScope.drawSharedAttentionSpotlight(frame: RenderFrame, timeSec: Float) {
    if (frame.spotlightIntensity <= 0.12f) return
    val flicker = 0.94f + 0.06f * sin(timeSec * 17f)
    val alpha = (frame.spotlightIntensity * 0.28f * flicker).coerceIn(0f, 0.34f)
    val center = Offset(size.width * 0.50f, size.height * 0.46f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                SodiumSpotlight.copy(alpha = alpha),
                SodiumSpotlight.copy(alpha = alpha * 0.35f),
                Color.Transparent
            ),
            center = center,
            radius = size.minDimension * 0.62f
        ),
        radius = size.minDimension * 0.62f,
        center = center
    )
}

private fun DrawScope.drawPlaygroundEntities(frame: RenderFrame, timeSec: Float) {
    val minDim = size.minDimension
    for (i in 1 until TuriConstants.MAX_ENTITIES) {
        if (!frame.entityActive[i]) continue
        val cx = frame.posX[i] * size.width
        val cy = frame.posY[i] * size.height
        val r = frame.radius[i] * minDim
        val pulse = frame.entityPulse[i]

        when (frame.entityAffordance[i]) {
            TuriConstants.AFFORDANCE_EDIBLE -> {
                // Warm ATP/Glucose metabolic pellet cluster
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(AmberAtp.copy(alpha = 0.5f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 2.2f
                    ),
                    radius = r * 2.2f,
                    center = Offset(cx, cy)
                )
                drawCircle(AmberAtp, radius = r, center = Offset(cx, cy))
                drawCircle(AbyssBlack, radius = r * 0.32f, center = Offset(cx - r * 0.22f, cy - r * 0.15f))
            }

            TuriConstants.AFFORDANCE_BOUNCY_TOY -> {
                // Electric indigo ball
                drawCircle(
                    color = IndigoSynapse.copy(alpha = 0.28f + pulse * 0.35f),
                    radius = r * (1.45f + pulse * 0.4f),
                    center = Offset(cx, cy)
                )
                drawCircle(IndigoSynapse, radius = r, center = Offset(cx, cy))
                drawCircle(
                    color = CyanBio,
                    radius = r * 0.65f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
            }

            TuriConstants.AFFORDANCE_MECHANICAL_LEVER -> {
                val leverColor = if (frame.leverState > 0.5f) AmberAtp else TextMutedRaw
                drawRect(
                    color = PanelConcrete,
                    topLeft = Offset(cx - r, cy - r * 0.6f),
                    size = Size(r * 2f, r * 1.2f)
                )
                drawRect(
                    color = leverColor,
                    topLeft = Offset(cx - r, cy - r * 0.6f),
                    size = Size(r * 2f, r * 1.2f),
                    style = Stroke(width = 2f)
                )
                val armAngle = if (frame.leverState > 0.5f) -0.65f else -2.45f
                val tipX = cx + cos(armAngle) * r * 1.45f
                val tipY = cy + sin(armAngle) * r * 1.45f
                drawLine(leverColor, Offset(cx, cy), Offset(tipX, tipY), strokeWidth = 5f)
                drawCircle(leverColor, radius = 6f, center = Offset(tipX, tipY))
            }

            TuriConstants.AFFORDANCE_RESONANT_BELL -> {
                val bellCol = if (frame.bellResonance > 0.1f) CyanBio else TextMutedRaw
                if (frame.bellResonance > 0.05f) {
                    val ringR = r * (1.5f + (1f - frame.bellResonance) * 4.5f)
                    drawCircle(
                        color = CyanBio.copy(alpha = frame.bellResonance * 0.65f),
                        radius = ringR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f)
                    )
                }
                drawCircle(PanelConcrete, radius = r, center = Offset(cx, cy))
                drawCircle(bellCol, radius = r, center = Offset(cx, cy), style = Stroke(width = 3f))
                val clapperX = cx + sin(timeSec * 28f) * r * 0.3f * frame.bellResonance
                drawCircle(SodiumSpotlight, radius = r * 0.28f, center = Offset(clapperX, cy + r * 0.15f))
            }
        }
    }
}

private fun DrawScope.drawImperfectTuriOrganism(frame: RenderFrame, timeSec: Float, crisis: Float) {
    val cx = frame.posX[0] * size.width
    val cy = frame.posY[0] * size.height
    val baseR = frame.radius[0] * size.minDimension * (if (frame.isCatatonic) 0.78f else 1.0f)

    // Biological breathing speed coupled to ATP, sleep, and adrenaline
    val breathFreq = when {
        frame.isCatatonic -> 0.8f
        frame.isSleeping -> 1.1f
        else -> 2.4f + frame.adrenaline * 4.5f
    }
    val breathScale = 1f + sin(timeSec * breathFreq) * (if (frame.isSleeping) 0.07f else 0.05f)

    // Color decays into olive-rot under loneliness / catatonia / severe distress
    val coreColor = when {
        frame.isCatatonic -> RotOlive
        crisis > 0.58f -> NeonFailure.copy(alpha = 0.82f)
        frame.isSleeping -> IndigoSynapse
        frame.oxytocin > 0.68f -> OxytocinOrganic
        else -> CyanBio
    }

    // Outer irregular bioluminescent aura
    val auraAlpha = if (frame.isCatatonic) 0.14f else 0.28f + frame.oxytocin * 0.18f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(coreColor.copy(alpha = auraAlpha), Color.Transparent),
            center = Offset(cx, cy),
            radius = baseR * 2.5f
        ),
        radius = baseR * 2.5f,
        center = Offset(cx, cy)
    )

    // Organic imperfect tendrils (6 asymmetric sensory cilia)
    val tendrilCount = 6
    for (t in 0 until tendrilCount) {
        val baseAngle = (t * (2.0 * PI / tendrilCount)).toFloat() + sin(timeSec * 0.9f + t) * 0.25f
        val len = baseR * (if (frame.isCatatonic) 1.15f else 1.55f + 0.22f * sin(timeSec * 3.1f + t * 2.1f))
        val tipX = cx + cos(baseAngle) * len
        val tipY = cy + sin(baseAngle) * len
        drawLine(
            color = coreColor.copy(alpha = 0.65f),
            start = Offset(cx + cos(baseAngle) * baseR * 0.7f, cy + sin(baseAngle) * baseR * 0.7f),
            end = Offset(tipX, tipY),
            strokeWidth = 2.5f
        )
        drawCircle(coreColor, radius = 3.2f, center = Offset(tipX, tipY))
    }

    // Imperfect multi-harmonic polar membrane (biology is chaotic, never a sterile circle!)
    val path = Path()
    val segments = 32
    val jitterAmp = 0.05f + crisis * 0.12f
    for (s in 0..segments) {
        val theta = (s.toFloat() / segments) * (2.0 * PI).toFloat()
        val harmonic =
            sin(theta * 3f + timeSec * 2.2f) * 0.06f +
                cos(theta * 5f - timeSec * 3.5f) * jitterAmp +
                sin(theta * 7f + timeSec * 8.0f) * (crisis * 0.06f)
        val r = baseR * breathScale * (1f + harmonic)
        val px = cx + cos(theta) * r
        val py = cy + sin(theta) * r
        if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()

    drawPath(path, color = SubstrateDark.copy(alpha = 0.92f))
    drawPath(path, color = coreColor, style = Stroke(width = 3.2f))

    // Chromatic ghost ring when stressed (RGB glitch echo on body!)
    if (crisis > 0.40f) {
        val shift = crisis * 6f
        drawCircle(
            color = NeonFailure.copy(alpha = 0.35f),
            radius = baseR * 0.96f,
            center = Offset(cx + shift, cy),
            style = Stroke(width = 1.5f)
        )
        drawCircle(
            color = CyanBio.copy(alpha = 0.30f),
            radius = baseR * 0.96f,
            center = Offset(cx - shift, cy),
            style = Stroke(width = 1.5f)
        )
    }

    // Retro dithering stipple matrix inside membrane
    val dotStep = (baseR * 0.34f).coerceAtLeast(6f)
    var dx = -baseR * 0.65f
    while (dx <= baseR * 0.65f) {
        var dy = -baseR * 0.65f
        while (dy <= baseR * 0.65f) {
            if (dx * dx + dy * dy < (baseR * 0.72f) * (baseR * 0.72f)) {
                drawRect(
                    color = coreColor.copy(alpha = 0.20f),
                    topLeft = Offset(cx + dx, cy + dy),
                    size = Size(2.5f, 2.5f)
                )
            }
            dy += dotStep
        }
        dx += dotStep
    }

    // Asymmetric Eyes tracking Attention Target Entity (with micro-saccades!)
    var lookX = 0f
    var lookY = 0f
    val target = frame.attentionTargetEntity
    if (target in 1 until TuriConstants.MAX_ENTITIES && frame.entityActive[target]) {
        val tdx = (frame.posX[target] - frame.posX[0])
        val tdy = (frame.posY[target] - frame.posY[0])
        val dist = hypot(tdx, tdy) + 0.001f
        lookX = (tdx / dist) * baseR * 0.16f
        lookY = (tdy / dist) * baseR * 0.16f
    }

    val leftEye = Offset(cx - baseR * 0.28f + lookX, cy - baseR * 0.10f + lookY)
    val rightEye = Offset(cx + baseR * 0.28f + lookX, cy - baseR * 0.06f + lookY)

    if (frame.isSleeping || frame.isCatatonic) {
        // Closed heavy eyelids
        drawLine(coreColor, Offset(leftEye.x - 8f, leftEye.y), Offset(leftEye.x + 8f, leftEye.y + 2f), strokeWidth = 3f)
        drawLine(coreColor, Offset(rightEye.x - 8f, rightEye.y + 2f), Offset(rightEye.x + 8f, rightEye.y), strokeWidth = 3f)
    } else {
        drawCircle(AmberAtp, radius = baseR * 0.16f, center = leftEye)
        drawCircle(AbyssBlack, radius = baseR * 0.07f, center = leftEye + Offset(lookX * 0.3f, lookY * 0.3f))
        drawCircle(CyanBio, radius = baseR * 0.13f, center = rightEye)
        drawCircle(AbyssBlack, radius = baseR * 0.06f, center = rightEye + Offset(lookX * 0.3f, lookY * 0.3f))
    }
}

private fun DrawScope.drawTouchAndAcousticWaves(frame: RenderFrame) {
    if (frame.touchWarmthRipple > 0.04f) {
        val rx = frame.touchRippleX * size.width
        val ry = frame.touchRippleY * size.height
        val rad = (1f - frame.touchWarmthRipple) * size.minDimension * 0.32f + 12f
        drawCircle(
            color = SodiumSpotlight.copy(alpha = frame.touchWarmthRipple * 0.75f),
            radius = rad,
            center = Offset(rx, ry),
            style = Stroke(width = 2.5f)
        )
    }
    if (frame.auditoryCueResonance > 0.04f) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.16f
        val rad = (1f - frame.auditoryCueResonance) * size.minDimension * 0.55f + 20f
        drawCircle(
            color = IndigoSynapse.copy(alpha = frame.auditoryCueResonance * 0.65f),
            radius = rad,
            center = Offset(cx, cy),
            style = Stroke(width = 2f)
        )
    }
}
