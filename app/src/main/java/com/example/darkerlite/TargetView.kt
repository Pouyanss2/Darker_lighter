package com.example.darkerlite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

/**
 * A numbered point the user drags to where the clicker should act.
 * kind: 0 tap, 1 swipe start, 2 swipe end, 3 scroll (arrow shows the content direction).
 */
class TargetView(context: Context) : View(context) {

    var number: Int = 1
        set(v) {
            field = v
            invalidate()
        }
    var kind: Int = 0
        set(v) {
            field = v
            invalidate()
        }
    var dir: Int = 1
        set(v) {
            field = v
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private var pulse = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arrow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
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

    private fun drawArrow(canvas: Canvas, cx: Float, cy: Float, size: Float, direction: Int) {
        path.reset()
        when (direction) {
            0 -> { path.moveTo(cx, cy - size); path.lineTo(cx - size, cy + size * 0.6f); path.lineTo(cx + size, cy + size * 0.6f) }
            1 -> { path.moveTo(cx, cy + size); path.lineTo(cx - size, cy - size * 0.6f); path.lineTo(cx + size, cy - size * 0.6f) }
            2 -> { path.moveTo(cx - size, cy); path.lineTo(cx + size * 0.6f, cy - size); path.lineTo(cx + size * 0.6f, cy + size) }
            else -> { path.moveTo(cx + size, cy); path.lineTo(cx - size * 0.6f, cy - size); path.lineTo(cx - size * 0.6f, cy + size) }
        }
        path.close()
        canvas.drawPath(path, arrow)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.86f
        val th = Themes.current

        val body = if (kind == 2) Themes.withAlpha(th.accent, 120) else Themes.withAlpha(th.accent2, (150 + 90 * pulse).toInt())
        fill.color = body
        canvas.drawCircle(cx, cy, r * (1f + 0.12f * pulse) * (if (kind == 2) 0.8f else 1f), fill)
        ring.color = 0xFFFFFFFF.toInt()
        ring.strokeWidth = (if (kind == 2) 1.6f else 2.2f) * d
        canvas.drawCircle(cx, cy, r * (if (kind == 2) 0.8f else 1f), ring)

        arrow.color = 0xFFFFFFFF.toInt()
        when (kind) {
            3 -> {
                drawArrow(canvas, cx, cy - r * 0.38f, 5f * d, dir)
                text.textSize = 13f * d
                canvas.drawText(number.toString(), cx, cy + 10f * d, text)
            }
            2 -> {
                text.textSize = 12f * d
                canvas.drawText(number.toString(), cx, cy + 4.4f * d, text)
            }
            else -> {
                text.textSize = 15f * d
                canvas.drawText(number.toString(), cx, cy + 5.2f * d, text)
            }
        }
    }
}
