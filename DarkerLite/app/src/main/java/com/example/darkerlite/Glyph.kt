package com.example.darkerlite

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Shield with a power symbol inside. Paint must be STROKE style. */
object Glyph {
    private val path = Path()
    private val rect = RectF()

    fun shieldPower(canvas: Canvas, cx: Float, cy: Float, s: Float, paint: Paint) {
        val w = s * 0.86f
        val h = s
        path.reset()
        path.moveTo(cx, cy - h)
        path.lineTo(cx + w, cy - h * 0.55f)
        path.lineTo(cx + w, cy + h * 0.10f)
        path.quadTo(cx + w, cy + h * 0.78f, cx, cy + h)
        path.quadTo(cx - w, cy + h * 0.78f, cx - w, cy + h * 0.10f)
        path.lineTo(cx - w, cy - h * 0.55f)
        path.close()
        canvas.drawPath(path, paint)

        val ri = s * 0.34f
        val oy = cy + h * 0.02f
        rect.set(cx - ri, oy - ri, cx + ri, oy + ri)
        canvas.drawArc(rect, -50f, 280f, false, paint)
        canvas.drawLine(cx, oy - ri * 1.05f, cx, oy - ri * 0.10f, paint)
    }
}
