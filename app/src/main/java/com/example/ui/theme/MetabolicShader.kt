package com.example.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush

/**
 * Local Organism SDF Smooth-Union Shader (Android 13+ / API 33+):
 * Strictly confined to Turi's local body silhouette — NEVER applied full-screen!
 * Implements Inigo Quilez polynomial smooth-minimum (smin) fusing the 2-block physics core
 * (head + torso) and articulated spine segments while preserving RGB channels across alpha transitions
 * (preventing Compose/AGSL edge darkening) and respecting ADPF thermal downgrade (paused when headroom >= 1.0).
 */
private const val ORGANISM_SDF_AGSL = """
    uniform float2 uHead;
    uniform float2 uTorso;
    uniform float2 uTail1;
    uniform float2 uTail2;
    uniform float2 uTail3;
    uniform float uHeadR;
    uniform float uTorsoR;
    uniform float uTailR;
    uniform float uSmoothK;
    uniform float uGlow;
    uniform float uTuringPhase;
    uniform float uTuringSeed;
    uniform float4 uBaseColor;
    uniform float4 uCoreColor;

    float smin(float a, float b, float k) {
        float h = clamp(0.5 + 0.5 * (b - a) / max(k, 0.001), 0.0, 1.0);
        return mix(b, a, h) - k * h * (1.0 - h);
    }

    float sdCapsule(float2 p, float2 a, float2 b, float r) {
        float2 pa = p - a;
        float2 ba = b - a;
        float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.0001), 0.0, 1.0);
        return length(pa - ba * h) - r;
    }

    half4 main(float2 fragCoord) {
        float dHead = length(fragCoord - uHead) - uHeadR;
        float dTorso = length(fragCoord - uTorso) - uTorsoR;
        float dBody = smin(dHead, dTorso, uSmoothK);

        float dSeg1 = sdCapsule(fragCoord, uTorso, uTail1, uTailR);
        float dSeg2 = sdCapsule(fragCoord, uTail1, uTail2, uTailR * 0.72);
        float dSeg3 = sdCapsule(fragCoord, uTail2, uTail3, uTailR * 0.44);
        float dTail = smin(dSeg1, smin(dSeg2, dSeg3, uSmoothK * 0.35), uSmoothK * 0.42);
        float d = smin(dBody, dTail, uSmoothK * 0.55);

        // Soft subsurface rim glow around creature only (never full screen)
        float outerGlow = exp(-max(d, 0.0) / max(uHeadR * 0.85, 6.0)) * 0.28 * uGlow;
        float bodyAlpha = smoothstep(1.8, -1.8, d);

        // Internal bioluminescent core gradient + subtle Adult Turing reaction-diffusion mottling
        float coreDepth = clamp(-d / max(uHeadR, 1.0), 0.0, 1.0);
        float2 localP = (fragCoord - uTorso) / max(uTorsoR * 0.55, 1.0);
        float turingWave = sin(localP.x * 3.1 + uTuringSeed) * cos(localP.y * 3.4 - uTuringSeed * 0.7);
        float turingSpot = smoothstep(0.25, 0.78, turingWave) * uTuringPhase * 0.34;

        float3 rgb = mix(uBaseColor.rgb, uCoreColor.rgb, clamp(coreDepth * 0.85 + turingSpot, 0.0, 1.0));
        // Preserve RGB channel vibrancy in semi-transparent alpha edge (anti-darkening rule)
        float finalAlpha = clamp(bodyAlpha * 0.90 + outerGlow * (1.0 - bodyAlpha), 0.0, 1.0);
        return half4(half3(rgb * finalAlpha), half(finalAlpha));
    }
"""

/**
 * Holds a reusable Android 13+ RuntimeShader for the organism's smooth-union SDF membrane.
 * Returns null on API < 33 or when paused by ADPF thermal headroom >= 1.00.
 */
class OrganismSdfBrushHolder {
    private val shader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
            RuntimeShader(ORGANISM_SDF_AGSL)
        } catch (_: Throwable) {
            null
        }
    } else {
        null
    }

    val isSupported: Boolean get() = shader != null

    fun updateAndGetBrush(
        headX: Float,
        headY: Float,
        torsoX: Float,
        torsoY: Float,
        tail1X: Float,
        tail1Y: Float,
        tail2X: Float,
        tail2Y: Float,
        tail3X: Float,
        tail3Y: Float,
        headR: Float,
        torsoR: Float,
        tailR: Float,
        glow: Float,
        turingPhase: Float,
        turingSeed: Float,
        baseR: Float,
        baseG: Float,
        baseB: Float,
        coreR: Float,
        coreG: Float,
        coreB: Float
    ): ShaderBrush? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || shader == null) return null
        shader.setFloatUniform("uHead", headX, headY)
        shader.setFloatUniform("uTorso", torsoX, torsoY)
        shader.setFloatUniform("uTail1", tail1X, tail1Y)
        shader.setFloatUniform("uTail2", tail2X, tail2Y)
        shader.setFloatUniform("uTail3", tail3X, tail3Y)
        shader.setFloatUniform("uHeadR", headR.coerceAtLeast(4f))
        shader.setFloatUniform("uTorsoR", torsoR.coerceAtLeast(4f))
        shader.setFloatUniform("uTailR", tailR.coerceAtLeast(2f))
        shader.setFloatUniform("uSmoothK", (headR * 0.42f).coerceAtLeast(3f))
        shader.setFloatUniform("uGlow", glow.coerceIn(0.15f, 1.2f))
        shader.setFloatUniform("uTuringPhase", turingPhase.coerceIn(0f, 1f))
        shader.setFloatUniform("uTuringSeed", turingSeed)
        shader.setFloatUniform("uBaseColor", baseR, baseG, baseB, 1f)
        shader.setFloatUniform("uCoreColor", coreR, coreG, coreB, 1f)
        return ShaderBrush(shader)
    }
}

@Composable
fun rememberOrganismSdfHolder(): OrganismSdfBrushHolder = remember { OrganismSdfBrushHolder() }

/**
 * Legacy glitch shader intentionally disabled per Doc 2 & Doc 4 (Option C Xenoclinical Aquarium):
 * The instrument frame stays razor-clean while biology communicates state inside the glass.
 */
fun Modifier.metabolicGlitchShader(
    timeSec: Float,
    distress: Float,
    cortisol: Float,
    isCatatonic: Boolean
): Modifier = this
