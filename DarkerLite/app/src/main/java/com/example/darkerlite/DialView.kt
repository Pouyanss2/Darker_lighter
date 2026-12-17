package com.example.darkerlite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Circular dimming dial: drag the glowing ring from 0 to 100. */
class DialView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onChange: ((Int, Boolean) -> Unit)? = null
    var onRelease: (() -> Unit)? = null

    var caption: String = ""
        set(v) {
            field = v
            invalidate()
        }

    var value: Int = 0
        set(v) {
            val nv = v.coerceIn(0, 100)
            if (nv == field) return
            field = nv
            if (dragging) {
                shown = nv.toFloat()
                invalidate()
            } else {
                animateShown(nv.toFloat())
            }
        }

    private var shown = 0f
    private var dragging = false
    private var boost = 0f
    private val d = resources.displayMetrics.density
    private val rect = RectF()
    private val rot = Matrix()
    private var sweepShader: SweepGradient? = null
    private var sweepIdx = -1
    private var anim: ValueAnimator? = null
    private var boostAnim: ValueAnimator? = null

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFF2A2D33.toInt()
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val thumb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9AA1AD.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun animateShown(target: Float) {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(shown, target).apply {
            duration = 420
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                shown = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun animateBoost(to: Float) {
        boostAnim?.cancel()
        boostAnim = ValueAnimator.ofFloat(boost, to).apply {
            duration = if (to > 0f) 180 else 380
            interpolator = if (to > 0f) DecelerateInterpolator() else OvershootInterpolator(2f)
            addUpdateListener {
                boost = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        sweepIdx = -1
    }

    private fun ensureShader() {
        if (sweepIdx == Themes.index || width == 0) return
        sweepIdx = Themes.index
        val th = Themes.current
        sweepShader = SweepGradient(
            width / 2f, height / 2f,
            intArrayOf(th.accent2, th.accent),
            floatArrayOf(0f, 0.75f)
        )
        rot.setRotate(135f, width / 2f, height / 2f)
        sweepShader?.setLocalMatrix(rot)
    }

    override fun onDraw(canvas: Canvas) {
        ensureShader()
        val th = Themes.current
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val stroke = 14f * d
        val r = min(w, h) / 2f - stroke - 6f * d
        rect.set(cx - r, cy - r, cx + r, cy + r)

        track.strokeWidth = stroke
        canvas.drawArc(rect, 135f, 270f, false, track)

        tick.strokeWidth = 1.7f * d
        val r1 = r - stroke - 6f * d
        val r2 = r1 - 7f * d
        for (i in 0..27) {
            val a = Math.toRadians(135.0 + 270.0 * i / 27.0)
            val frac = i / 27f * 100f
            tick.color = if (frac <= shown + 0.5f) Themes.withAlpha(th.accent, 0xCC) else 0x33FFFFFF
            canvas.drawLine(
                cx + r1 * cos(a).toFloat(), cy + r1 * sin(a).toFloat(),
                cx + r2 * cos(a).toFloat(), cy + r2 * sin(a).toFloat(), tick
            )
        }

        val sweep = 270f * shown / 100f
        if (sweep > 0.5f) {
            arc.shader = sweepShader
            arc.alpha = (55 + 40 * boost).toInt()
            arc.strokeWidth = stroke * (2.2f + 0.5f * boost)
            canvas.drawArc(rect, 135f, sweep, false, arc)
            arc.alpha = 255
            arc.strokeWidth = stroke
            canvas.drawArc(rect, 135f, sweep, false, arc)
        }

        val ang = Math.toRadians((135f + sweep).toDouble())
        val tx = cx + r * cos(ang).toFloat()
        val ty = cy + r * sin(ang).toFloat()
        thumb.color = Themes.withAlpha(th.accent, 0x33)
        canvas.drawCircle(tx, ty, (22f + 9f * boost) * d, thumb)
        thumb.color = Color.WHITE
        canvas.drawCircle(tx, ty, (12f + 2.5f * boost) * d, thumb)

        big.textSize = 52f * d
        small.textSize = 13f * d
        small.letterSpacing = 0.2f
        canvas.drawText("${shown.roundToInt()}%", cx, cy + 6f * d, big)
        canvas.drawText(caption, cx, cy + 32f * d, small)
    }

    private fun valueAt(x: Float, y: Float): Int {
        val dx = x - width / 2f
        val dy = y - height / 2f
        var ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (ang < 0f) ang += 360f
        var rel = ang - 135f
        if (rel < 0f) rel += 360f
        val nv = if (rel <= 270f) {
            (rel / 270f * 100f).roundToInt()
        } else {
            if (rel - 270f < 360f - rel) 100 else 0
        }
        return if (value > 80 && nv < 20) 100 else if (value < 20 && nv > 80) 0 else nv
    }

    private fun update(e: MotionEvent) {
        val nv = valueAt(e.x, e.y)
        if (nv != value) {
            if (nv / 5 != value / 5) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            value = nv
            onChange?.invoke(nv, true)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val dist = hypot(e.x - width / 2f, e.y - height / 2f)
                if (dist < min(width, height) / 2f * 0.45f) return false
                dragging = true
                animateBoost(1f)
                parent?.requestDisallowInterceptTouchEvent(true)
                update(e)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) update(e)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    animateBoost(0f)
                    parent?.requestDisallowInterceptTouchEvent(false)
                    onRelease?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(e)
    }
}
