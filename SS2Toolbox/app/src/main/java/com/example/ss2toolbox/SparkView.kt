package com.example.ss2toolbox

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

/** Smooth live area chart of the last 60 samples. */
class SparkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val n = 60
    private val data = FloatArray(n)
    private val xs = FloatArray(n)
    private val ys = FloatArray(n)
    private var maxV = 1f
    private val d = resources.displayMetrics.density

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * d
        color = Color.WHITE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x1AFFFFFF
        strokeWidth = 1f * d
    }
    private val path = Path()
    private val fpath = Path()

    fun push(v: Float) {
        System.arraycopy(data, 1, data, 0, n - 1)
        data[n - 1] = v
        var m = 1f
        for (x in data) m = max(m, x)
        maxV = max(m, maxV * 0.96f)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fill.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        for (i in 1..3) canvas.drawLine(0f, h * i / 4f, w, h * i / 4f, grid)

        for (i in 0 until n) {
            xs[i] = i * (w / (n - 1))
            ys[i] = h - (data[i] / maxV) * (h * 0.88f) - 2f * d
        }
        path.reset()
        path.moveTo(xs[0], ys[0])
        for (i in 1 until n) {
            val mx = (xs[i - 1] + xs[i]) / 2f
            val my = (ys[i - 1] + ys[i]) / 2f
            path.quadTo(xs[i - 1], ys[i - 1], mx, my)
        }
        path.lineTo(xs[n - 1], ys[n - 1])

        fpath.reset()
        fpath.addPath(path)
        fpath.lineTo(w, h)
        fpath.lineTo(0f, h)
        fpath.close()
        canvas.drawPath(fpath, fill)
        canvas.drawPath(path, line)
    }
}
