package com.example.darkerlite

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Themed animated background: gradient, drifting glow blobs, and dust / stars / waves. */
class DustView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Particle(
        val x: Float, var y: Float, val r: Float,
        val vx: Float, val vy: Float, val a: Float,
        var phase: Float, val sway: Float, val ci: Int
    ) {
        var px: Float = x
    }

    private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float)

    private val particles = ArrayList<Particle>()
    private val stars = ArrayList<Star>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint()
    private val glowPaint = Paint()
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wavePath = Path()
    private val d = resources.displayMetrics.density
    private var last = 0L
    private var clock = 0f

    private var shaderIdx = -1
    private var grad: LinearGradient? = null
    private var topGlow: RadialGradient? = null
    private var blob1: RadialGradient? = null
    private var blob2: RadialGradient? = null
    private var blobR = 0f

    // shooting star
    private var shootT = -1f
    private var shootNext = 4f
    private var shx = 0f
    private var shy = 0f

    private fun makeParticle(w: Int, h: Int, anywhere: Boolean): Particle {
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
            ci = Random.nextInt(1000)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        particles.clear()
        stars.clear()
        shaderIdx = -1
        if (w > 0 && h > 0) {
            repeat(64) { particles.add(makeParticle(w, h, true)) }
            repeat(80) {
                stars.add(
                    Star(
                        Random.nextFloat() * w, Random.nextFloat() * h * 0.85f,
                        (0.6f + Random.nextFloat() * 1.5f) * d,
                        Random.nextFloat() * 6.28f, 0.6f + Random.nextFloat() * 1.6f
                    )
                )
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        last = 0L
    }

    private fun ensureShaders() {
        if (shaderIdx == Themes.index || width == 0 || height == 0) return
        shaderIdx = Themes.index
        val t = Themes.current
        val w = width.toFloat()
        val h = height.toFloat()
        grad = LinearGradient(0f, 0f, 0f, h, t.top, t.bottom, Shader.TileMode.CLAMP)
        topGlow = RadialGradient(
            w * 0.5f, 0f, h * 0.6f,
            Themes.withAlpha(t.accent, 0x26), Themes.withAlpha(t.accent, 0), Shader.TileMode.CLAMP
        )
        blobR = min(w, h) * 0.95f
        blob1 = RadialGradient(0f, 0f, blobR, t.blob1, Themes.withAlpha(t.blob1, 0), Shader.TileMode.CLAMP)
        blob2 = RadialGradient(0f, 0f, blobR, t.blob2, Themes.withAlpha(t.blob2, 0), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        ensureShaders()
        val w = width
        val h = height
        if (w == 0 || h == 0) {
            postInvalidateOnAnimation()
            return
        }
        val th = Themes.current

        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 16L else minOf(now - last, 50L)
        last = now
        val sec = dt / 1000f
        clock += sec

        fillPaint.shader = grad
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fillPaint)
        glowPaint.shader = topGlow
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)

        blob1?.let {
            glowPaint.shader = it
            canvas.save()
            canvas.translate(w * (0.25f + 0.20f * sin(clock * 0.13f)), h * (0.30f + 0.12f * cos(clock * 0.11f)))
            canvas.drawCircle(0f, 0f, blobR, glowPaint)
            canvas.restore()
        }
        blob2?.let {
            glowPaint.shader = it
            canvas.save()
            canvas.translate(w * (0.75f + 0.18f * cos(clock * 0.09f)), h * (0.68f + 0.15f * sin(clock * 0.12f)))
            canvas.drawCircle(0f, 0f, blobR, glowPaint)
            canvas.restore()
        }

        when (Themes.pattern) {
            0 -> drawDust(canvas, th, sec, w, h)
            1 -> drawStars(canvas, th, sec, w, h)
            2 -> drawWaves(canvas, th, w, h)
        }
        postInvalidateOnAnimation()
    }

    private fun drawDust(canvas: Canvas, th: ThemeDef, sec: Float, w: Int, h: Int) {
        for (i in particles.indices) {
            val p = particles[i]
            p.px += p.vx * sec
            p.y += p.vy * sec
            p.phase += sec * 0.8f
            if (p.y < -p.r * 2f || p.px < -20f * d || p.px > w + 20f * d) {
                particles[i] = makeParticle(w, h, false)
                continue
            }
            val tw = 0.65f + 0.35f * sin(p.phase)
            paint.color = th.dust[p.ci % th.dust.size]
            paint.alpha = (p.a * tw * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(p.px + sin(p.phase) * p.sway, p.y, p.r, paint)
        }
    }

    private fun drawStars(canvas: Canvas, th: ThemeDef, sec: Float, w: Int, h: Int) {
        for (s in stars) {
            val tw = 0.5f + 0.5f * sin(clock * s.speed + s.phase)
            paint.color = th.dust[(s.phase * 10f).toInt().coerceAtLeast(0) % th.dust.size]
            paint.alpha = (40 + 190 * tw).toInt().coerceIn(0, 255)
            canvas.drawCircle(s.x, s.y, s.r * (0.8f + 0.5f * tw), paint)
        }
        // an occasional shooting star
        if (shootT < 0f && clock > shootNext) {
            shootT = 0f
            shx = w * (0.35f + Random.nextFloat() * 0.6f)
            shy = h * (0.04f + Random.nextFloat() * 0.25f)
        }
        if (shootT >= 0f) {
            shootT += sec
            val speed = 900f * d
            for (i in 0..11) {
                val t = shootT - i * 0.018f
                if (t < 0f) continue
                val x = shx - t * speed * 0.88f
                val y = shy + t * speed * 0.48f
                paint.color = 0xFFFFFFFF.toInt()
                paint.alpha = ((1f - i / 12f) * (1f - shootT / 0.8f).coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
                canvas.drawCircle(x, y, 2.4f * d * (1f - i / 14f), paint)
            }
            if (shootT > 0.8f) {
                shootT = -1f
                shootNext = clock + 5f + Random.nextFloat() * 6f
            }
        }
    }

    private fun drawWaves(canvas: Canvas, th: ThemeDef, w: Int, h: Int) {
        val alphas = intArrayOf(0x1A, 0x22, 0x2C)
        for (k in 0..2) {
            val baseY = h * (0.80f + 0.055f * k)
            val amp = (12f + 7f * k) * d
            val wl = w * (1.0f - 0.18f * k)
            val dir = if (k % 2 == 0) 1f else -1f
            val ph = clock * (0.45f + 0.22f * k) * dir
            wavePath.reset()
            wavePath.moveTo(0f, h.toFloat())
            var x = 0f
            while (x <= w + 24f) {
                val y = baseY + amp * sin((2.0 * PI * x / wl).toFloat() + ph)
                if (x == 0f) wavePath.lineTo(0f, y) else wavePath.lineTo(x, y)
                x += 24f
            }
            wavePath.lineTo(w.toFloat(), h.toFloat())
            wavePath.close()
            wavePaint.color = Themes.withAlpha(th.accent, alphas[k])
            canvas.drawPath(wavePath, wavePaint)
        }
    }
}
