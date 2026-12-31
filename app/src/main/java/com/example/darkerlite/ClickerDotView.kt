package com.example.darkerlite

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

/** The small collapsed button of the auto clicker panel (play / pause / countdown + progress ring). */
class ClickerDotView(context: Context) : View(context) {

    /** 0 idle, 1 running, 2 counting down */
    var state: Int = 0
        set(v) {
            field = v
            invalidate()
        }

    var label: String? = null
        set(v) {
            field = v
            invalidate()
        }

    var progress: Float = 0f
        set(v) {
            field = v
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val th = Themes.current
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f - 2f * d

        disc.color = 0xE6181A1F.toInt()
        canvas.drawCircle(cx, cy, r, disc)
        ring.color = if (state == 0) 0x66FFFFFF else Themes.withAlpha(th.accent, 0xDD)
        ring.strokeWidth = 2f * d
        canvas.drawCircle(cx, cy, r, ring)

        if (state == 1 && progress > 0f) {
            ring.color = 0xFFFFFFFF.toInt()
            ring.strokeWidth = 3f * d
            rect.set(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(rect, -90f, 360f * progress.coerceIn(0f, 1f), false, ring)
        }

        icon.color = 0xFFFFFFFF.toInt()
        when (state) {
            0 -> {
                path.reset()
                path.moveTo(cx - r * 0.22f, cy - r * 0.38f)
                path.lineTo(cx - r * 0.22f, cy + r * 0.38f)
                path.lineTo(cx + r * 0.42f, cy)
                path.close()
                canvas.drawPath(path, icon)
            }
            1 -> {
                rect.set(cx - r * 0.34f, cy - r * 0.36f, cx - r * 0.08f, cy + r * 0.36f)
                canvas.drawRoundRect(rect, 2f * d, 2f * d, icon)
                rect.set(cx + r * 0.08f, cy - r * 0.36f, cx + r * 0.34f, cy + r * 0.36f)
                canvas.drawRoundRect(rect, 2f * d, 2f * d, icon)
            }
            else -> {
                text.textSize = r * 1.0f
                canvas.drawText(label ?: "", cx, cy + r * 0.34f, text)
            }
        }
    }
}
