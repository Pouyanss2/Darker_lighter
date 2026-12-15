package com.example.darkerlite

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Soft dust floating upward (mostly white, a few pale blue / amber / lilac) over a faint top glow. */
class DustView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Particle(
        val x: Float, var y: Float, val r: Float,
        val vx: Float, val vy: Float, val a: Float,
        var phase: Float, val sway: Float, val color: Int
    ) {
        var px: Float = x
    }

    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(),
        0xFFCFE3FF.toInt(), 0xFFFFE2C7.toInt(), 0xFFE3D4FF.toInt(), 0xFFCFFFE9.toInt()
    )
    private val particles = ArrayList<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint()
    private var glow: RadialGradient? = null
    private var blob1: RadialGradient? = null
    private var blob2: RadialGradient? = null
    private var blobR = 0f
    private val d = resources.displayMetrics.density
    private var last = 0L

    private fun make(w: Int, h: Int, anywhere: Boolean): Particle {
        val big = Random.nextFloat() < 0.12f
        val r = (if (big) Random.nextFloat() * 4f + 3f else Random.nextFloat() * 1.8f + 0.7f) * d
        val a = if (big) Random.nextFloat() * 0.06f + 0.04f else Random.nextFloat() * 0.4f + 0.15f
        val speed = (Random.nextFloat() * 14f + 6f) * d * (if (big) 0.6f else 1f)
        return Particle(
            x = Random.nextFloat() * w,
            y = if (anywhere) Random.nextFloat() * h else h + r,
            r = r,
            vx = (Random.nextFloat() - 0.5f) * 8f * d,
            vy = -speed,
            a = a,
            phase = Random.nextFloat() * 6.28f,
            sway = (Random.nextFloat() * 8f + 2f) * d,
            color = palette[Random.nextInt(palette.size)]
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        particles.clear()
        if (w > 0 && h > 0) {
            repeat(64) { particles.add(make(w, h, true)) }
            blobR = min(w, h) * 0.95f
            blob1 = RadialGradient(0f, 0f, blobR, 0x24FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
            blob2 = RadialGradient(0f, 0f, blobR, 0x1EA9B8FF, 0x00A9B8FF, Shader.TileMode.CLAMP)
            glow = RadialGradient(
                w * 0.5f, 0f, h * 0.6f,
                0x26FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
            )
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        last = 0L
    }

    override fun onDraw(canvas: Canvas) {
        glow?.let {
            glowPaint.shader = it
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)
        }

        val t = SystemClock.uptimeMillis() / 1000f
        blob1?.let {
            glowPaint.shader = it
            canvas.save()
            canvas.translate(width * (0.25f + 0.20f * sin(t * 0.13f)), height * (0.30f + 0.12f * cos(t * 0.11f)))
            canvas.drawCircle(0f, 0f, blobR, glowPaint)
            canvas.restore()
        }
        blob2?.let {
            glowPaint.shader = it
            canvas.save()
            canvas.translate(width * (0.75f + 0.18f * cos(t * 0.09f)), height * (0.68f + 0.15f * sin(t * 0.12f)))
            canvas.drawCircle(0f, 0f, blobR, glowPaint)
            canvas.restore()
        }

        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 16L else minOf(now - last, 50L)
        last = now
        val sec = dt / 1000f
        val w = width
        val h = height

        for (i in particles.indices) {
            val p = particles[i]
            p.px += p.vx * sec
            p.y += p.vy * sec
            p.phase += sec * 0.8f
            if (p.y < -p.r * 2f || p.px < -20f * d || p.px > w + 20f * d) {
                particles[i] = make(w, h, false)
                continue
            }
            val tw = 0.65f + 0.35f * sin(p.phase)
            paint.color = p.color
            paint.alpha = (p.a * tw * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(p.px + sin(p.phase) * p.sway, p.y, p.r, paint)
        }
        postInvalidateOnAnimation()
    }
}
