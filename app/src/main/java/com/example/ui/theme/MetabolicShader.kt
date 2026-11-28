package com.example.ui.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.sin

/**
 * AGSL RuntimeShader (Android 13+ / API 33+):
 * Physically degrades the interface alongside Turi's metabolism:
 * - High ATP / Homeostasis -> crisp bioluminescent signal
 * - High Cortisol / Hunger / Catatonia -> RGB chromatic aberration, CRT horizontal tear,
 *   retro ordered dithering, and progressive visual rot (desaturation).
 */
private const val METABOLIC_AGSL_SRC = """
    uniform shader composable;
    uniform float2 uResolution;
    uniform float uTime;
    uniform float uDistress;
    uniform float uCortisol;
    uniform float uCatatonia;

    float hash12(float2 p) {
        float3 p3 = fract(float3(p.xyx) * 0.1031);
        p3 += dot(p3, p3.yzx + 33.33);
        return fract((p3.x + p3.y) * p3.z);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord;
        float crisis = clamp(uDistress * 0.65 + uCortisol * 0.55 + uCatatonia * 0.8, 0.0, 1.0);
        float activeGlitch = smoothstep(0.32, 0.92, crisis);

        // Horizontal CRT line jitter during acute cortisol / hunger crisis
        float band = floor(fragCoord.y / 14.0);
        float tearNoise = hash12(float2(band, floor(uTime * 11.0)));
        float jitterX = (tearNoise > 0.92 - activeGlitch * 0.20)
            ? (tearNoise - 0.5) * 18.0 * activeGlitch
            : 0.0;

        float2 sampleCoord = float2(clamp(uv.x + jitterX, 0.0, uResolution.x), uv.y);

        // Chromatic aberration (RGB channel split) proportional to stress
        float shift = (1.5 + 8.5 * activeGlitch) * activeGlitch;
        half4 rCol = composable.eval(float2(clamp(sampleCoord.x + shift, 0.0, uResolution.x), sampleCoord.y));
        half4 gCol = composable.eval(sampleCoord);
        half4 bCol = composable.eval(float2(clamp(sampleCoord.x - shift, 0.0, uResolution.x), sampleCoord.y));
        half3 col = half3(rCol.r, gCol.g, bCol.b);

        // Visual rot: progressive desaturation toward sick olive-gray in loneliness/catatonia
        float luma = dot(float3(col), float3(0.299, 0.587, 0.114));
        float rotAmount = clamp((activeGlitch * 0.55) + (uCatatonia * 0.45), 0.0, 0.85);
        float3 rotTone = float3(luma * 0.92, luma * 0.96, luma * 0.86);
        col = half3(mix(float3(col), rotTone, rotAmount));

        // Subtle CRT scanlines + retro dithering grain
        float scan = sin(fragCoord.y * 1.6) * 0.035 * (0.25 + activeGlitch);
        float grain = (hash12(fragCoord * 0.5 + float2(uTime * 23.0, 0.0)) - 0.5) * (0.04 + activeGlitch * 0.14);
        col = clamp(col + half3(grain - scan), half3(0.0), half3(1.0));

        return half4(col, gCol.a);
    }
"""

fun Modifier.metabolicGlitchShader(
    timeSec: Float,
    distress: Float,
    cortisol: Float,
    isCatatonic: Boolean
): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(METABOLIC_AGSL_SRC) }
        this.graphicsLayer {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            shader.setFloatUniform("uResolution", w, h)
            shader.setFloatUniform("uTime", timeSec)
            shader.setFloatUniform("uDistress", distress.coerceIn(0f, 1f))
            shader.setFloatUniform("uCortisol", cortisol.coerceIn(0f, 1f))
            shader.setFloatUniform("uCatatonia", if (isCatatonic) 1f else 0f)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        }
    } else {
        this
    }
}

/**
 * Deterministic Canvas scanline, retro dithering, and crisis-rot overlay.
 * Enhances AGSL on API 33+ and guarantees visceral feedback on API 24-32.
 */
@Composable
fun MetabolicCrtOverlay(
    timeSec: Float,
    distress: Float,
    cortisol: Float,
    isCatatonic: Boolean,
    modifier: Modifier = Modifier
) {
    val crisis = ((distress * 0.65f) + (cortisol * 0.55f) + (if (isCatatonic) 0.65f else 0f))
        .coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Subtle CRT scanlines across habitat
        val lineStep = if (crisis > 0.45f) 6f else 9f
        val scanAlpha = 0.04f + crisis * 0.09f
        var y = 0f
        while (y < h) {
            drawLine(
                color = Color.Black.copy(alpha = scanAlpha),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.2f
            )
            y += lineStep
        }

        // Crisis horizontal neon glitch bars & chromatic tear lines
        if (crisis > 0.36f) {
            val glitchCount = (2 + (crisis * 7f).toInt())
            for (i in 0 until glitchCount) {
                val seed = sin(timeSec * 14f + i * 19.7f)
                if (seed > 0.45f) {
                    val gy = ((sin(timeSec * 3.1f + i * 7.3f) * 0.5f + 0.5f) * h)
                    val barH = 2f + crisis * 5f
                    drawRect(
                        color = NeonFailure.copy(alpha = 0.08f + crisis * 0.14f),
                        topLeft = Offset(0f, gy),
                        size = Size(w, barH)
                    )
                    drawRect(
                        color = CyanBio.copy(alpha = 0.06f + crisis * 0.10f),
                        topLeft = Offset(4f * crisis, gy + 1.5f),
                        size = Size(w * 0.85f, barH * 0.6f)
                    )
                }
            }
        }

        // Catatonic / severe rot olive vignette
        if (isCatatonic || crisis > 0.62f) {
            val rotAlpha = if (isCatatonic) 0.24f else (crisis - 0.62f) * 0.45f
            drawRect(
                color = RotOlive.copy(alpha = rotAlpha.coerceIn(0f, 0.30f)),
                topLeft = Offset.Zero,
                size = size
            )
        }
    }
}
