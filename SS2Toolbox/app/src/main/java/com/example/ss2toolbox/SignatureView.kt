package com.example.ss2toolbox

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
import kotlin.math.min

/** Hand-drawn "SS2" logo: written on stroke by stroke, glowing, with a moving shine. */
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

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7A8190.toInt()
        textSize = 10f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC4CAD4.toInt() }

    private val label = context.getString(R.string.signature_label)
    private var intro = 0f
    private var phase = 0f
    private var introAnim: ValueAnimator? = null
    private var shineAnim: ValueAnimator? = null

    private val shader = LinearGradient(
        0f, 0f, 190f, 0f,
        intArrayOf(0xFFAEB5C2.toInt(), 0xFFD5DAE3.toInt(), 0xFFFFFFFF.toInt(), 0xFFD5DAE3.toInt(), 0xFFAEB5C2.toInt()),
        floatArrayOf(0f, 0.4f, 0.5f, 0.6f, 1f),
        Shader.TileMode.CLAMP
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
            duration = 2200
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

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        // label
        canvas.drawText(label, w / 2f, 14f * d, textPaint)

        // logo box
        val logoTop = 26f * d
        val logoH = h - logoTop - 22f * d
        val scale = min(logoH / 84f, (w * 0.62f) / 190f)
        val logoW = 190f * scale
        val left = (w - logoW) / 2f

        canvas.save()
        canvas.translate(left, logoTop)
        canvas.scale(scale, scale)

        m.setTranslate(-200f + 600f * phase, 0f)
        shader.setLocalMatrix(m)
        strokePaint.shader = shader

        // glow passes (wide + faint first), then the crisp stroke
        val widths = floatArrayOf(24f, 16f, 7f)
        val alphas = intArrayOf(26, 52, 255)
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
        canvas.restore()

        // decoration: fading lines with a small diamond
        val y = h - 9f * d
        val half = w * 0.5f
        val gap = 14f * d
        val lineLen = w * 0.30f
        linePaint.shader = LinearGradient(
            half - gap - lineLen, y, half - gap, y,
            0x00FFFFFF, 0x66FFFFFF, Shader.TileMode.CLAMP
        )
        linePaint.strokeWidth = 1.2f * d
        canvas.drawLine(half - gap - lineLen, y, half - gap, y, linePaint)
        linePaint.shader = LinearGradient(
            half + gap, y, half + gap + lineLen, y,
            0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawLine(half + gap, y, half + gap + lineLen, y, linePaint)

        canvas.save()
        canvas.rotate(45f, half, y)
        val s = 3.2f * d
        canvas.drawRect(half - s, y - s, half + s, y + s, dotPaint)
        canvas.restore()
    }
}
