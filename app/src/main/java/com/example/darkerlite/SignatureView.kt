package com.example.darkerlite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * The SS2 logo: written on stroke by stroke with a glowing pen tip, a moving shine,
 * twinkling sparkles and a themed glow.
 */
class SignatureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val d = resources.displayMetrics.density
    private val letters = ArrayList<Path>()
    private val measures = ArrayList<PathMeasure>()
    private val lengths = ArrayList<Float>()
    private val seg = Path()
    private val m = Matrix()
    private val pos = FloatArray(2)
    private val starPath = Path()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7A8190.toInt()
        textSize = 10f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val label = context.getString(R.string.signature_label)
    private var intro = 0f
    private var phase = 0f
    private var introAnim: ValueAnimator? = null
    private var shineAnim: ValueAnimator? = null
    private var shaderIdx = -1
    private var shader: LinearGradient? = null

    // x, y, size, phase offset  (logo coordinates)
    private val sparkles = floatArrayOf(
        184f, 8f, 7f, 0f,
        2f, 76f, 5f, 0.33f,
        100f, 0f, 5.5f, 0.66f,
        150f, 84f, 4f, 0.5f
    )

    init {
        if ((label.firstOrNull()?.code ?: 0) < 0x600) textPaint.letterSpacing = 0.35f
        letters.add(sShape(0f))
        letters.add(sShape(66f))
        letters.add(twoShape(132f))
        for (p in letters) {
            val pm = PathMeasure(p, false)
            measures.add(pm)
            lengths.add(pm.length)
        }
    }

    private fun sShape(ox: Float): Path = Path().apply {
        moveTo(ox + 50f, 22f)
        cubicTo(ox + 46f, 10f, ox + 12f, 8f, ox + 12f, 28f)
        cubicTo(ox + 12f, 46f, ox + 50f, 40f, ox + 50f, 60f)
        cubicTo(ox + 50f, 78f, ox + 14f, 78f, ox + 8f, 64f)
    }

    private fun twoShape(ox: Float): Path = Path().apply {
        moveTo(ox + 10f, 26f)
        cubicTo(ox + 10f, 4f, ox + 52f, 4f, ox + 52f, 28f)
        cubicTo(ox + 52f, 46f, ox + 10f, 62f, ox + 8f, 78f)
        lineTo(ox + 54f, 78f)
    }

    private fun start() {
        introAnim?.cancel()
        shineAnim?.cancel()
        intro = 0f
        introAnim = ValueAnimator.ofFloat(0f, 1.5f).apply {
            duration = 2400
            interpolator = DecelerateInterpolator(1.2f)
            addUpdateListener {
                intro = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        shineAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3400
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stop() {
        introAnim?.cancel()
        shineAnim?.cancel()
        introAnim = null
        shineAnim = null
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) start() else stop()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun ensureShader() {
        if (shaderIdx == Themes.index) return
        shaderIdx = Themes.index
        val t = Themes.current
        val lo = Themes.lerp(t.accent2, 0xFFFFFFFF.toInt(), 0.55f)
        val mid = Themes.lerp(t.accent, 0xFFFFFFFF.toInt(), 0.35f)
        shader = LinearGradient(
            0f, 0f, 190f, 0f,
            intArrayOf(lo, mid, 0xFFFFFFFF.toInt(), mid, lo),
            floatArrayOf(0f, 0.4f, 0.5f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun drawSparkle(canvas: Canvas, x: Float, y: Float, s: Float) {
        starPath.reset()
        starPath.moveTo(x, y - s)
        starPath.quadTo(x, y, x + s, y)
        starPath.quadTo(x, y, x, y + s)
        starPath.quadTo(x, y, x - s, y)
        starPath.quadTo(x, y, x, y - s)
        starPath.close()
        canvas.drawPath(starPath, sparkPaint)
    }

    override fun onDraw(canvas: Canvas) {
        ensureShader()
        val th = Themes.current
        val w = width.toFloat()
        val h = height.toFloat()

        canvas.drawText(label, w / 2f, 14f * d, textPaint)

        val logoTop = 28f * d
        val logoH = h - logoTop - 24f * d
        val scale = min(logoH / 88f, (w * 0.62f) / 196f)
        val logoW = 190f * scale
        val left = (w - logoW) / 2f

        canvas.save()
        canvas.translate(left, logoTop)
        canvas.scale(scale, scale)

        m.setTranslate(-200f + 600f * phase, 0f)
        shader?.setLocalMatrix(m)
        strokePaint.shader = shader

        val widths = floatArrayOf(26f, 17f, 7.5f)
        val alphas = intArrayOf(30, 60, 255)
        for (pass in widths.indices) {
            strokePaint.strokeWidth = widths[pass]
            strokePaint.alpha = alphas[pass]
            for (i in letters.indices) {
                val p = ((intro - i * 0.3f) / 0.9f).coerceIn(0f, 1f)
                if (p <= 0f) continue
                seg.reset()
                measures[i].getSegment(0f, lengths[i] * p, seg, true)
                canvas.drawPath(seg, strokePaint)
            }
        }

        // glowing pen tip while a letter is still being written
        for (i in letters.indices) {
            val p = ((intro - i * 0.3f) / 0.9f).coerceIn(0f, 1f)
            if (p > 0f && p < 1f) {
                measures[i].getPosTan(lengths[i] * p, pos, null)
                tipPaint.color = Themes.withAlpha(th.accent, 90)
                canvas.drawCircle(pos[0], pos[1], 11f, tipPaint)
                tipPaint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(pos[0], pos[1], 4.2f, tipPaint)
            }
        }

        // twinkling sparkles once written
        if (intro > 1.4f) {
            var i = 0
            while (i < sparkles.size) {
                val tw = 0.5f + 0.5f * sin(2.0 * PI * (phase * 2f + sparkles[i + 3])).toFloat()
                sparkPaint.color = Themes.lerp(0xFFFFFFFF.toInt(), th.accent, 0.4f)
                sparkPaint.alpha = (60 + 195 * tw).toInt().coerceIn(0, 255)
                drawSparkle(canvas, sparkles[i], sparkles[i + 1], sparkles[i + 2] * (0.6f + 0.6f * tw))
                i += 4
            }
        }
        canvas.restore()

        // fading lines with a diamond
        val y = h - 9f * d
        val half = w * 0.5f
        val gap = 14f * d
        val lineLen = w * 0.30f
        val c1 = Themes.withAlpha(th.accent, 0x00)
        val c2 = Themes.withAlpha(th.accent, 0x88)
        linePaint.shader = LinearGradient(half - gap - lineLen, y, half - gap, y, c1, c2, Shader.TileMode.CLAMP)
        linePaint.strokeWidth = 1.2f * d
        canvas.drawLine(half - gap - lineLen, y, half - gap, y, linePaint)
        linePaint.shader = LinearGradient(half + gap, y, half + gap + lineLen, y, c2, c1, Shader.TileMode.CLAMP)
        canvas.drawLine(half + gap, y, half + gap + lineLen, y, linePaint)

        canvas.save()
        canvas.rotate(45f, half, y)
        val s = 3.2f * d
        dotPaint.color = Themes.lerp(0xFFFFFFFF.toInt(), th.accent, 0.35f)
        canvas.drawRect(half - s, y - s, half + s, y + s, dotPaint)
        canvas.restore()
    }
}
