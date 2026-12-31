package com.example.darkerlite

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.min

/** Small hand-drawn icons for the auto clicker panel. */
class ClickerIconView(context: Context, kind: Int) : View(context) {

    companion object {
        const val PLAY = 0
        const val PAUSE = 1
        const val PLUS = 2
        const val MINUS = 3
        const val CLOSE = 4
        const val GEAR = 5
        const val CHEVRON = 6
    }

    var kind: Int = kind
        set(v) {
            field = v
            invalidate()
        }

    var tint: Int = 0xFFFFFFFF.toInt()
        set(v) {
            field = v
            invalidate()
        }

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        stroke.color = tint
        fill.color = tint
        stroke.strokeWidth = r * 0.22f
        when (kind) {
            PLAY -> {
                path.reset()
                path.moveTo(cx - r * 0.28f, cy - r * 0.50f)
                path.lineTo(cx - r * 0.28f, cy + r * 0.50f)
                path.lineTo(cx + r * 0.52f, cy)
                path.close()
                canvas.drawPath(path, fill)
            }
            PAUSE -> {
                rect.set(cx - r * 0.45f, cy - r * 0.46f, cx - r * 0.12f, cy + r * 0.46f)
                canvas.drawRoundRect(rect, r * 0.1f, r * 0.1f, fill)
                rect.set(cx + r * 0.12f, cy - r * 0.46f, cx + r * 0.45f, cy + r * 0.46f)
                canvas.drawRoundRect(rect, r * 0.1f, r * 0.1f, fill)
            }
            PLUS -> {
                canvas.drawLine(cx - r * 0.5f, cy, cx + r * 0.5f, cy, stroke)
                canvas.drawLine(cx, cy - r * 0.5f, cx, cy + r * 0.5f, stroke)
            }
            MINUS -> canvas.drawLine(cx - r * 0.5f, cy, cx + r * 0.5f, cy, stroke)
            GEAR -> {
                canvas.drawCircle(cx, cy, r * 0.28f, stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = Math.cos(a).toFloat()
                    val sn = Math.sin(a).toFloat()
                    canvas.drawLine(cx + c * r * 0.5f, cy + sn * r * 0.5f, cx + c * r * 0.72f, cy + sn * r * 0.72f, stroke)
                }
            }
            CHEVRON -> {
                canvas.drawLine(cx - r * 0.4f, cy - r * 0.2f, cx, cy + r * 0.25f, stroke)
                canvas.drawLine(cx, cy + r * 0.25f, cx + r * 0.4f, cy - r * 0.2f, stroke)
            }
            CLOSE -> {
                canvas.drawLine(cx - r * 0.42f, cy - r * 0.42f, cx + r * 0.42f, cy + r * 0.42f, stroke)
                canvas.drawLine(cx + r * 0.42f, cy - r * 0.42f, cx - r * 0.42f, cy + r * 0.42f, stroke)
            }
        }
    }
}
