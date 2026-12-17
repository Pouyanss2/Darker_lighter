package com.example.darkerlite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Big glowing button. When switched ON a glass bubble forms around it and the button
 * dives inside, with a ripple and a burst of sparks. OFF pops the bubble.
 */
class PowerOrbView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var isOn: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateState(value)
            }
        }

    /** 0 = power symbol, 1 = shield with power symbol */
    var icon: Int = 0
        set(v) {
            field = v
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private var level = 0f
    private var spin = 0f
    private var rippleT = 1f
    private var burstT = 1f

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bubbleFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubbleRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val spark = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val rot = Matrix()

    private var themeIdx = -1
    private var glowShader: RadialGradient? = null
    private var sweep: SweepGradient? = null
    private var bubbleShader: RadialGradient? = null

    private var spinAnim: ValueAnimator? = null
    private var levelAnim: ValueAnimator? = null
    private var rippleAnim: ValueAnimator? = null
    private var burstAnim: ValueAnimator? = null
    private val burstAngles = FloatArray(14) { it * (360f / 14f) + (it % 3) * 7f }

    init {
        isClickable = true
        isFocusable = true
    }

    private fun animateState(on: Boolean) {
        levelAnim?.cancel()
        levelAnim = ValueAnimator.ofFloat(level, if (on) 1f else 0f).apply {
            duration = if (on) 700 else 420
            interpolator = if (on) OvershootInterpolator(1.6f) else AccelerateDecelerateInterpolator()
            addUpdateListener {
                level = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        rippleAnim?.cancel()
        rippleAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 800
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                rippleT = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        burstAnim?.cancel()
        burstAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 950
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener {
                burstT = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun startSpin() {
        if (spinAnim?.isRunning == true) return
        spinAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 5200
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                spin = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopSpin() {
        spinAnim?.cancel()
        spinAnim = null
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) startSpin() else stopSpin()
    }

    override fun onDetachedFromWindow() {
        stopSpin()
        levelAnim?.cancel()
        rippleAnim?.cancel()
        burstAnim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        themeIdx = -1
        val cx = w / 2f
        val cy = h / 2f
        val ringR = min(w, h) / 2f * 0.78f
        bubbleShader = RadialGradient(
            cx - ringR * 0.35f, cy - ringR * 0.40f, ringR * 1.5f,
            intArrayOf(0x40FFFFFF, 0x10FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun ensureThemeShaders() {
        if (themeIdx == Themes.index || width == 0) return
        themeIdx = Themes.index
        val th = Themes.current
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        glowShader = RadialGradient(
            cx, cy, r,
            intArrayOf(th.accent, Themes.withAlpha(th.accent, 0)),
            floatArrayOf(0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        sweep = SweepGradient(
            cx, cy,
            intArrayOf(Themes.withAlpha(th.accent, 0), th.accent),
            floatArrayOf(0.25f, 1f)
        )
    }

    override fun onDraw(canvas: Canvas) {
        ensureThemeShaders()
        val th = Themes.current
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        val lv = level.coerceIn(0f, 1f)
        val ringR = r * 0.78f
        val discR = r * 0.58f * (1f - 0.17f * level)
        val pulse = 0.5f + 0.5f * sin(spin * 12.566f)

        // soft glow
        glowShader?.let {
            glowPaint.shader = it
            glowPaint.alpha = ((0.05f + 0.32f * lv * (0.65f + 0.35f * pulse)) * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, r, glowPaint)
        }

        // glass bubble
        if (lv > 0.01f) {
            bubbleShader?.let {
                bubbleFill.shader = it
                bubbleFill.alpha = (lv * 255f).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, cy, ringR, bubbleFill)
            }
            bubbleRim.color = 0xFFFFFFFF.toInt()
            bubbleRim.alpha = (lv * 110f).toInt().coerceIn(0, 255)
            bubbleRim.strokeWidth = 1.6f * d
            canvas.drawCircle(cx, cy, ringR, bubbleRim)
            rect.set(cx - ringR * 0.84f, cy - ringR * 0.84f, cx + ringR * 0.84f, cy + ringR * 0.84f)
            bubbleRim.alpha = (lv * 200f).toInt().coerceIn(0, 255)
            bubbleRim.strokeWidth = 3.2f * d
            bubbleRim.strokeCap = Paint.Cap.ROUND
            canvas.drawArc(rect, 205f, 46f, false, bubbleRim)
        }

        // base ring + comet
        ringPaint.shader = null
        ringPaint.color = 0x33FFFFFF
        ringPaint.strokeWidth = 2.2f * d
        if (lv < 0.99f) canvas.drawCircle(cx, cy, ringR, ringPaint)
        if (lv > 0.01f) {
            sweep?.let {
                rot.setRotate(spin * 360f, cx, cy)
                it.setLocalMatrix(rot)
                ringPaint.shader = it
                ringPaint.alpha = (lv * 255f).toInt().coerceIn(0, 255)
                ringPaint.strokeWidth = 4f * d
                canvas.drawCircle(cx, cy, ringR, ringPaint)
                ringPaint.shader = null
            }
        }

        // ripple
        if (rippleT < 1f) {
            val rr = discR + (r * 1.22f - discR) * rippleT
            ringPaint.shader = null
            ringPaint.color = th.accent
            ringPaint.alpha = ((1f - rippleT) * 170f).toInt().coerceIn(0, 255)
            ringPaint.strokeWidth = (3.2f * (1f - rippleT) + 0.6f) * d
            canvas.drawCircle(cx, cy, rr, ringPaint)
        }

        // disc
        val lit = Themes.lerp(0xFFFFFFFF.toInt(), th.accent, 0.28f)
        val top = Themes.lerp(0xFF30343C.toInt(), lit, lv)
        val bottom = Themes.lerp(0xFF1A1D22.toInt(), Themes.lerp(0xFFC5CBD6.toInt(), th.accent, 0.3f), lv)
        discPaint.shader = LinearGradient(cx, cy - discR, cx, cy + discR, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, discR, discPaint)
        edgePaint.color = 0x33FFFFFF
        edgePaint.strokeWidth = 1.5f * d
        canvas.drawCircle(cx, cy, discR, edgePaint)

        // icon
        iconPaint.color = Themes.lerp(0xFFEDEFF3.toInt(), 0xFF16181C.toInt(), lv)
        iconPaint.strokeWidth = discR * 0.11f
        if (icon == 1) {
            iconPaint.strokeWidth = discR * 0.085f
            Glyph.shieldPower(canvas, cx, cy + discR * 0.02f, discR * 0.52f, iconPaint)
        } else {
            val ri = discR * 0.42f
            rect.set(cx - ri, cy - ri, cx + ri, cy + ri)
            canvas.drawArc(rect, -50f, 280f, false, iconPaint)
            canvas.drawLine(cx, cy - ri * 1.05f, cx, cy - ri * 0.10f, iconPaint)
        }

        // spark burst
        if (burstT < 1f) {
            for (a in burstAngles) {
                val rad = Math.toRadians(a.toDouble())
                val dist = ringR + (r * 1.18f - ringR) * burstT
                spark.color = Themes.lerp(0xFFFFFFFF.toInt(), th.accent, 0.5f)
                spark.alpha = ((1f - burstT) * 230f).toInt().coerceIn(0, 255)
                canvas.drawCircle(
                    cx + dist * cos(rad).toFloat(), cy + dist * sin(rad).toFloat(),
                    (3.2f * (1f - burstT) + 0.6f) * d, spark
                )
            }
        }
    }

    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        val s = if (pressed) 0.94f else 1f
        animate().scaleX(s).scaleY(s).setDuration(if (pressed) 120 else 280)
            .setInterpolator(if (pressed) DecelerateInterpolator() else OvershootInterpolator(2.2f)).start()
    }

    override fun performClick(): Boolean {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        return super.performClick()
    }
}
