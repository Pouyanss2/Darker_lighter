package com.example.darkerlite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

/** A numbered tap point the user drags to where the clicker should tap. */
class TargetView(context: Context) : View(context) {

    var number: Int = 1
        set(v) {
            field = v
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private var pulse = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    fun pulse() {
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 300
            addUpdateListener {
                pulse = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.86f
        val th = Themes.current
        fill.color = Themes.withAlpha(th.accent2, (150 + 90 * pulse).toInt())
        canvas.drawCircle(cx, cy, r * (1f + 0.12f * pulse), fill)
        ring.color = 0xFFFFFFFF.toInt()
        ring.strokeWidth = 2.2f * d
        canvas.drawCircle(cx, cy, r, ring)
        ring.color = Themes.withAlpha(th.accent, 120)
        ring.strokeWidth = 1.2f * d
        canvas.drawCircle(cx, cy, r * 0.62f, ring)
        text.textSize = 15f * d
        canvas.drawText(number.toString(), cx, cy + 5.2f * d, text)
    }
}
