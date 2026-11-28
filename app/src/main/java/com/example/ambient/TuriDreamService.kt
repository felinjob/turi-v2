package com.example.ambient

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient Daydream Screensaver (Doc 2 & Doc 4 Sprint 5):
 * - Pure #000000 AMOLED background for overnight bedside docking.
 * - Minimal calm translucent outline silhouette of Turi breathing slowly.
 * - Periodic anti-burn-in pixel shift every 45 seconds so OLED subpixels never burn in.
 */
class TuriDreamService : DreamService() {

    private var dreamView: AmbientTuriView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        val view = AmbientTuriView(this)
        dreamView = view
        setContentView(view)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        dreamView?.startLoop()
    }

    override fun onDreamingStopped() {
        dreamView?.stopLoop()
        super.onDreamingStopped()
    }
}

private class AmbientTuriView(context: Context) : View(context) {

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var breathPhase = 0f
    private var shiftTick = 0
    private var offsetX = 0f
    private var offsetY = 0f

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.argb(140, 34, 211, 238) // Soft clinical cyan outline
    }

    private val filamentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.argb(90, 34, 211, 238)
    }

    private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(115, 125, 136, 150)
        textSize = 26f
        textAlign = Paint.Align.CENTER
    }

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            breathPhase = (breathPhase + 0.08f) % (2f * PI.toFloat())
            shiftTick++
            // Anti-burn-in pixel shift every ~45 seconds (at ~12.5 fps -> ~560 frames)
            if (shiftTick % 560 == 0) {
                val angle = (shiftTick / 560) * 1.618f
                offsetX = cos(angle) * 42f
                offsetY = sin(angle) * 56f
            }
            invalidate()
            handler.postDelayed(this, 80L) // Low-power ~12.5 fps ambient cadence
        }
    }

    fun startLoop() {
        if (running) return
        running = true
        handler.post(frameRunnable)
    }

    fun stopLoop() {
        running = false
        handler.removeCallbacks(frameRunnable)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK) // True #000000 AMOLED off-pixels
        val cx = width * 0.5f + offsetX
        val cy = height * 0.48f + offsetY
        val breath = sin(breathPhase) * 7f
        val baseR = (width.coerceAtMost(height) * 0.09f).coerceIn(36f, 96f)

        // 2-block spherical silhouette (outline only for OLED safety)
        canvas.drawCircle(cx, cy - baseR * 0.48f, baseR * 0.72f + breath * 0.35f, outlinePaint)
        canvas.drawCircle(cx, cy + baseR * 0.42f, baseR * 0.88f + breath * 0.45f, outlinePaint)

        // Calm resting eyelids (horizontal arcs)
        val eyeY = cy - baseR * 0.52f
        val eyeSpread = baseR * 0.30f
        canvas.drawLine(cx - eyeSpread - 10f, eyeY, cx - eyeSpread + 10f, eyeY, outlinePaint)
        canvas.drawLine(cx + eyeSpread - 10f, eyeY, cx + eyeSpread + 10f, eyeY, outlinePaint)

        // Gentle resting filaments
        val sway = sin(breathPhase * 0.7f) * 10f
        canvas.drawLine(cx - baseR * 0.7f, cy - baseR * 0.35f, cx - baseR * 1.45f, cy - baseR * 0.15f + sway, filamentPaint)
        canvas.drawLine(cx + baseR * 0.7f, cy - baseR * 0.35f, cx + baseR * 1.45f, cy - baseR * 0.15f - sway, filamentPaint)

        // Subtle spine segments
        for (s in 1..4) {
            val sy = cy + baseR * 1.15f + s * (baseR * 0.28f)
            val sx = cx + sin(breathPhase - s * 0.5f) * 8f
            canvas.drawCircle(sx, sy, (baseR * (0.34f - s * 0.06f)).coerceAtLeast(6f), filamentPaint)
        }

        canvas.drawText("TURI // VIGÍLIA AMBIENTE", cx, cy + baseR * 2.95f, captionPaint)
    }
}
