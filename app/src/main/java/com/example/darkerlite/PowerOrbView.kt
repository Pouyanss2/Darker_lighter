package com.example.darkerlite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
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
import android.view.animation.LinearInterpolator
import kotlin.math.min
import kotlin.math.sin

/** Big glowing power button: breathing glow, comet ring while ON, press feedback. */
class PowerOrbView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var isOn: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateLevel(value)
            }
        }

    private val d = resources.displayMetrics.density
    private var level = 0f
    private var spin = 0f

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x33FFFFFF
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val rot = Matrix()
    private var glowShader: RadialGradient? = null
    private var sweep: SweepGradient? = null
    private var spinAnim: ValueAnimator? = null
    private var levelAnim: ValueAnimator? = null

    init {
        isClickable = true
        isFocusable = true
    }

    private fun animateLevel(on: Boolean) {
        levelAnim?.cancel()
        levelAnim = ValueAnimator.ofFloat(level, if (on) 1f else 0f).apply {
            duration = 450
            addUpdateListener {
                level = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun startSpin() {
        if (spinAnim?.isRunning == true) return
        spinAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 5000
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
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val cx = w / 2f
        val cy = h / 2f
        val r = min(w, h) / 2f
        glowShader = RadialGradient(
            cx, cy, r,
            intArrayOf(0xFFFFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        sweep = SweepGradient(
            cx, cy,
            intArrayOf(0x007CEAF0, 0xFF7CEAF0.toInt()),
            floatArrayOf(0.25f, 1f)
        )
    }

    private fun lerp(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.argb(
            ch(Color.alpha(a), Color.alpha(b)),
            ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)),
            ch(Color.blue(a), Color.blue(b))
        )
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        val discR = r * 0.60f
        val ringR = r * 0.76f
        val pulse = 0.5f + 0.5f * sin(spin * 12.566f)

        // soft glow
        glowShader?.let {
            glowPaint.shader = it
            glowPaint.alpha = ((0.06f + 0.30f * level * (0.65f + 0.35f * pulse)) * 255f)
                .toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, r, glowPaint)
        }

        // ring + comet
        ringPaint.shader = null
        ringPaint.color = 0x337CEAF0
        ringPaint.strokeWidth = 2.5f * d
        canvas.drawCircle(cx, cy, ringR, ringPaint)
        if (level > 0.01f) {
            sweep?.let {
                rot.setRotate(spin * 360f, cx, cy)
                it.setLocalMatrix(rot)
                ringPaint.shader = it
                ringPaint.alpha = (level * 255f).toInt().coerceIn(0, 255)
                ringPaint.strokeWidth = 4f * d
                canvas.drawCircle(cx, cy, ringR, ringPaint)
                ringPaint.shader = null
            }
        }

        // disc
        val top = lerp(0xFF1A3948.toInt(), 0xFFBDF8FF.toInt(), level)
        val bottom = lerp(0xFF0B202B.toInt(), 0xFF69DCEB.toInt(), level)
        discPaint.shader = LinearGradient(cx, cy - discR, cx, cy + discR, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, discR, discPaint)
        edgePaint.strokeWidth = 1.5f * d
        canvas.drawCircle(cx, cy, discR, edgePaint)

        // power icon
        val ri = discR * 0.42f
        iconPaint.color = lerp(0xFFBDF8FF.toInt(), 0xFF07131B.toInt(), level)
        iconPaint.strokeWidth = discR * 0.11f
        rect.set(cx - ri, cy - ri, cx + ri, cy + ri)
        canvas.drawArc(rect, -50f, 280f, false, iconPaint)
        canvas.drawLine(cx, cy - ri * 1.05f, cx, cy - ri * 0.10f, iconPaint)
    }

    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        val s = if (pressed) 0.94f else 1f
        animate().scaleX(s).scaleY(s).setDuration(130).start()
    }

    override fun performClick(): Boolean {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        return super.performClick()
    }
}
