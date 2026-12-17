package com.example.darkerlite

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Soft dots around the screen edges that move with the car's braking, speeding up and turns. */
class CarCuesView(context: Context) : View(context) {

    private class Dot(val bx: Float, val by: Float, val depth: Float, val phase: Float)

    private val dots = ArrayList<Dot>()
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private var color = 0xFFFFFFFF.toInt()
    private var count = 32
    private var sizeDp = 6f
    private var alphaF = 0.55f
    private var sens = 5
    private var ring = false
    private var invert = false
    private var builtCount = -1

    private var targetX = 0f
    private var targetY = 0f
    private var dx = 0f
    private var dy = 0f
    private var last = 0L
    private var clock = 0f

    fun setStyle(color: Int, count: Int, sizeDp: Int, alphaPct: Int, sens: Int, ring: Boolean, invert: Boolean) {
        this.color = color
        this.count = count.coerceIn(4, 80)
        this.sizeDp = sizeDp.toFloat()
        this.alphaF = alphaPct / 100f
        this.sens = sens.coerceIn(1, 10)
        this.ring = ring
        this.invert = invert
        if (this.count != builtCount) rebuild()
        invalidate()
    }

    /** fwd / right are smoothed car accelerations in m/s². */
    fun setAccel(fwd: Float, right: Float) {
        var nx = -tanh(right / 2.5f)
        var ny = tanh(fwd / 2.5f)
        if (invert) {
            nx = -nx
            ny = -ny
        }
        targetX = nx
        targetY = ny
    }

    private fun rebuild() {
        dots.clear()
        val rnd = Random(7)
        repeat(count) {
            val side = rnd.nextFloat()
            val bx: Float
            val by: Float
            if (side < 0.7f) {
                bx = if (rnd.nextBoolean()) 0.01f + rnd.nextFloat() * 0.12f else 0.87f + rnd.nextFloat() * 0.12f
                by = 0.05f + rnd.nextFloat() * 0.90f
            } else {
                bx = 0.05f + rnd.nextFloat() * 0.90f
                by = if (rnd.nextBoolean()) 0.015f + rnd.nextFloat() * 0.055f else 0.93f + rnd.nextFloat() * 0.055f
            }
            dots.add(Dot(bx, by, 0.6f + rnd.nextFloat() * 0.8f, rnd.nextFloat() * 6.28f))
        }
        builtCount = count
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        last = 0L
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 16L else minOf(now - last, 50L)
        last = now
        val sec = dt / 1000f
        clock += sec
        val k = min(1f, sec * 5f)
        dx += (targetX - dx) * k
        dy += (targetY - dy) * k

        val w = width.toFloat()
        val h = height.toFloat()
        val maxDisp = 64f * d * (sens / 5f)

        for (dot in dots) {
            val x = dot.bx * w + dx * maxDisp * dot.depth + sin(clock * 0.9f + dot.phase) * 1.6f * d
            val y = dot.by * h + dy * maxDisp * dot.depth + cos(clock * 0.8f + dot.phase) * 1.6f * d
            paint.color = color
            paint.alpha = (alphaF * 255f * (0.6f + 0.4f * dot.depth / 1.4f)).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, y, sizeDp * d * (0.7f + 0.3f * dot.depth), paint)
        }
        if (ring) {
            ringPaint.color = color
            ringPaint.alpha = (alphaF * 255f * 0.5f).toInt().coerceIn(0, 255)
            ringPaint.strokeWidth = 2f * d
            canvas.drawCircle(w / 2f + dx * maxDisp * 0.4f, h / 2f + dy * maxDisp * 0.4f, 30f * d, ringPaint)
        }
        postInvalidateOnAnimation()
    }
}
