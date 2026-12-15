package com.example.ss2toolbox

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.min

/** The floating quick-off button. Glows when a VPN is connected. */
class BubbleView(context: Context) : View(context) {

    var active: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private var flash = 0f
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun flash() {
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 750
            addUpdateListener {
                flash = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun lerp(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.argb(
            ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b))
        )
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        val discR = r * 0.80f

        val glowA = if (active) 0.55f else 0.14f
        glowPaint.shader = RadialGradient(
            cx, cy, r, intArrayOf(0xFFFFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP
        )
        glowPaint.alpha = ((glowA + 0.35f * flash) * 255f).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, r, glowPaint)

        val top = lerp(0xFF3A3E45.toInt(), 0xFFFFFFFF.toInt(), flash)
        val bottom = lerp(0xFF16181B.toInt(), 0xFFD7DCE5.toInt(), flash)
        discPaint.shader = LinearGradient(cx, cy - discR, cx, cy + discR, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, discR, discPaint)

        edgePaint.strokeWidth = (if (active) 2.2f else 1.2f) * d
        edgePaint.color = if (active) 0xCCFFFFFF.toInt() else 0x40FFFFFF
        canvas.drawCircle(cx, cy, discR, edgePaint)

        iconPaint.strokeWidth = discR * 0.085f
        iconPaint.color = lerp(if (active) 0xFFFFFFFF.toInt() else 0xFF9AA1AD.toInt(), 0xFF16181C.toInt(), flash)
        Glyph.shieldPower(canvas, cx, cy + discR * 0.02f, discR * 0.50f, iconPaint)
    }
}
