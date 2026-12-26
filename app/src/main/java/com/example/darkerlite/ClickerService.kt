package com.example.darkerlite

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random

/**
 * Auto clicker. The user places numbered points on screen with a floating panel and presses
 * play; the service then taps those points in order using accessibility gestures.
 */
class ClickerService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        @Volatile
        var instance: ClickerService? = null
        const val MAX_POINTS = 20
    }

    private class Marker(val view: TargetView, val lp: WindowManager.LayoutParams)

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val markers = ArrayList<Marker>()
    private var panel: LinearLayout? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var playIcon: ClickerIconView? = null
    private var tvCount: TextView? = null

    private var running = false
    private var idx = 0
    private var cycle = 0
    private var taps = 0
    private var pts: List<PointF> = emptyList()
    private val dens: Float get() = resources.displayMetrics.density

    private val step = Runnable { doStep() }

    // ---------------- lifecycle ----------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
        Prefs.putBool(this, Prefs.CL_RUNNING, false)
        if (Prefs.getBool(this, Prefs.CL_PANEL, false)) showPanel()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        stopRun()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        if (!::wm.isInitialized) {
            instance = null
            return
        }
        stopRun()
        hidePanel()
        try { Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this) } catch (_: Exception) {}
        instance = null
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (key == Prefs.CL_PANEL) {
            if (Prefs.getBool(this, Prefs.CL_PANEL, false)) showPanel() else hidePanel()
        }
    }

    // ---------------- window helpers ----------------

    private fun baseParams(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            lp.fitInsetsTypes = 0
        }
        return lp
    }

    private fun update(v: View, lp: WindowManager.LayoutParams) {
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    // ---------------- panel ----------------

    private fun circleButton(kind: Int, bg: Int, tint: Int, onClick: () -> Unit): Pair<FrameLayout, ClickerIconView> {
        val d = dens
        val size = (46 * d).toInt()
        val fl = FrameLayout(this)
        fl.layoutParams = LinearLayout.LayoutParams(size, size).apply { topMargin = (7 * d).toInt() }
        fl.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bg)
            setStroke((1 * d).toInt(), 0x33FFFFFF)
        }
        val icon = ClickerIconView(this, kind)
        icon.tint = tint
        fl.addView(icon, FrameLayout.LayoutParams((22 * d).toInt(), (22 * d).toInt(), Gravity.CENTER))
        fl.setOnClickListener { onClick() }
        PressEffect.attach(fl)
        return Pair(fl, icon)
    }

    private fun showPanel() {
        if (panel != null || !::wm.isInitialized) return
        val d = dens
        val dm = resources.displayMetrics

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER_HORIZONTAL
        root.setPadding((8 * d).toInt(), (2 * d).toInt(), (8 * d).toInt(), (12 * d).toInt())
        root.background = GradientDrawable().apply {
            setColor(0xF0181A1F.toInt())
            cornerRadius = 30 * d
            setStroke((1 * d).toInt(), 0x44FFFFFF)
        }

        val handleBox = FrameLayout(this)
        handleBox.layoutParams = LinearLayout.LayoutParams((56 * d).toInt(), (22 * d).toInt())
        val bar = View(this)
        bar.background = GradientDrawable().apply {
            setColor(0x77FFFFFF)
            cornerRadius = 3 * d
        }
        handleBox.addView(bar, FrameLayout.LayoutParams((34 * d).toInt(), (5 * d).toInt(), Gravity.CENTER))
        root.addView(handleBox)

        val play = circleButton(ClickerIconView.PLAY, 0xFFEDEFF3.toInt(), 0xFF16181C.toInt()) {
            if (running) stopRun() else startRun()
        }
        val plus = circleButton(ClickerIconView.PLUS, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) { addPoint() }
        val minus = circleButton(ClickerIconView.MINUS, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) { removePoint() }
        val close = circleButton(ClickerIconView.CLOSE, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) {
            Prefs.putBool(this, Prefs.CL_PANEL, false)
        }
        root.addView(play.first)
        root.addView(plus.first)
        root.addView(minus.first)
        root.addView(close.first)
        playIcon = play.second

        val count = TextView(this)
        count.setTextColor(0xFFB8BEC9.toInt())
        count.textSize = 11f
        count.gravity = Gravity.CENTER
        count.text = "0"
        count.setPadding(0, (6 * d).toInt(), 0, 0)
        root.addView(count)
        tvCount = count

        val lp = baseParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, true)
        lp.x = Prefs.getInt(this, Prefs.CL_PX, dm.widthPixels - (80 * d).toInt())
        lp.y = Prefs.getInt(this, Prefs.CL_PY, (dm.heightPixels * 0.3f).toInt())

        handleBox.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f
            var downY = 0f
            var startX = 0
            var startY = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = e.rawX
                        downY = e.rawY
                        startX = lp.x
                        startY = lp.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = (startX + e.rawX - downX).toInt()
                        lp.y = (startY + e.rawY - downY).toInt()
                        update(root, lp)
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        Prefs.putInt(this@ClickerService, Prefs.CL_PX, lp.x)
                        Prefs.putInt(this@ClickerService, Prefs.CL_PY, lp.y)
                        return true
                    }
                }
                return false
            }
        })

        try {
            wm.addView(root, lp)
        } catch (_: Exception) {
            return
        }
        panel = root
        panelLp = lp
        loadMarkers()
    }

    private fun hidePanel() {
        stopRun()
        for (m in markers) {
            try { wm.removeView(m.view) } catch (_: Exception) {}
        }
        markers.clear()
        panel?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        panel = null
        panelLp = null
        playIcon = null
        tvCount = null
    }

    // ---------------- points ----------------

    private fun markerTouch(m: Marker) = object : View.OnTouchListener {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = m.lp.x
                    startY = m.lp.y
                    v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(100).start()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    m.lp.x = (startX + e.rawX - downX).toInt()
                    m.lp.y = (startY + e.rawY - downY).toInt()
                    update(v, m.lp)
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                    saveTargets()
                    return true
                }
            }
            return false
        }
    }

    private fun addMarker(cx: Int, cy: Int, number: Int) {
        val size = (52 * dens).toInt()
        val v = TargetView(this)
        v.number = number
        val lp = baseParams(size, size, true)
        lp.x = cx - size / 2
        lp.y = cy - size / 2
        try {
            wm.addView(v, lp)
        } catch (_: Exception) {
            return
        }
        val m = Marker(v, lp)
        v.setOnTouchListener(markerTouch(m))
        markers.add(m)
    }

    private fun loadMarkers() {
        val raw = Prefs.getString(this, Prefs.CL_TARGETS) ?: ""
        var n = 0
        for (part in raw.split(';')) {
            val xy = part.split(',')
            if (xy.size != 2) continue
            val x = xy[0].toIntOrNull() ?: continue
            val y = xy[1].toIntOrNull() ?: continue
            n++
            addMarker(x, y, n)
            if (n >= MAX_POINTS) break
        }
    }

    private fun saveTargets() {
        val half = (26 * dens).toInt()
        val s = markers.joinToString(";") { "${it.lp.x + half},${it.lp.y + half}" }
        Prefs.putString(this, Prefs.CL_TARGETS, s)
    }

    private fun addPoint() {
        if (running) return
        if (markers.size >= MAX_POINTS) {
            Toast.makeText(this, R.string.cl_max_points, Toast.LENGTH_SHORT).show()
            return
        }
        val dm = resources.displayMetrics
        val n = markers.size
        val step = (58 * dens).toInt()
        addMarker(dm.widthPixels / 2 + ((n % 5) - 2) * step, dm.heightPixels / 2 + (n / 5) * step, n + 1)
        saveTargets()
    }

    private fun removePoint() {
        if (running || markers.isEmpty()) return
        val m = markers.removeAt(markers.size - 1)
        try { wm.removeView(m.view) } catch (_: Exception) {}
        saveTargets()
    }

    fun clearTargets() {
        stopRun()
        for (m in markers) {
            try { wm.removeView(m.view) } catch (_: Exception) {}
        }
        markers.clear()
        Prefs.putString(this, Prefs.CL_TARGETS, "")
    }

    fun reloadTargets() {
        if (panel == null) return
        stopRun()
        for (m in markers) {
            try { wm.removeView(m.view) } catch (_: Exception) {}
        }
        markers.clear()
        loadMarkers()
    }

    // ---------------- running ----------------

    private fun setMarkersTouchable(touchable: Boolean) {
        for (m in markers) {
            m.lp.flags = if (touchable) {
                m.lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                m.lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            update(m.view, m.lp)
            m.view.alpha = if (touchable) 1f else 0.6f
        }
    }

    private fun computePoints(): List<PointF> {
        val out = ArrayList<PointF>()
        val loc = IntArray(2)
        for (m in markers) {
            m.view.getLocationOnScreen(loc)
            out.add(PointF(loc[0] + m.view.width / 2f, loc[1] + m.view.height / 2f))
        }
        return out
    }

    private fun startRun() {
        if (running) return
        if (markers.isEmpty()) {
            Toast.makeText(this, R.string.cl_panel_empty, Toast.LENGTH_SHORT).show()
            return
        }
        pts = computePoints()
        idx = 0
        cycle = 0
        taps = 0
        tvCount?.text = "0"
        running = true
        Prefs.putBool(this, Prefs.CL_RUNNING, true)
        playIcon?.kind = ClickerIconView.PAUSE
        setMarkersTouchable(false)
        Sfx.play(this, Sfx.ON)
        handler.removeCallbacks(step)
        handler.postDelayed(step, 250)
    }

    private fun stopRun() {
        handler.removeCallbacks(step)
        if (!running) return
        running = false
        Prefs.putBool(this, Prefs.CL_RUNNING, false)
        playIcon?.kind = ClickerIconView.PLAY
        setMarkersTouchable(true)
        Sfx.play(this, Sfx.OFF)
    }

    private fun doStep() {
        if (!running || pts.isEmpty()) return
        val p = pts[idx.coerceIn(0, pts.size - 1)]
        val hold = Prefs.getInt(this, Prefs.CL_HOLD, 60).coerceIn(10, 3000).toLong()
        val path = Path()
        path.moveTo(p.x, p.y)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, hold))
            .build()
        if (idx < markers.size) markers[idx].view.pulse()
        val ok = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                afterTap()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                afterTap()
            }
        }, null)
        if (!ok) afterTap()
    }

    private fun afterTap() {
        if (!running) return
        taps++
        tvCount?.text = taps.toString()
        idx++
        if (idx >= pts.size) {
            idx = 0
            cycle++
            val rep = Prefs.getInt(this, Prefs.CL_REPEAT, 0)
            if (rep > 0 && cycle >= rep) {
                stopRun()
                return
            }
        }
        val base = Prefs.getInt(this, Prefs.CL_INTERVAL, 500).coerceIn(10, 60000)
        val jitter = Prefs.getInt(this, Prefs.CL_JITTER, 10).coerceIn(0, 90)
        val factor = 1f + (Random.nextFloat() * 2f - 1f) * jitter / 100f
        val delay = (base * factor).toLong().coerceAtLeast(10L)
        handler.postDelayed(step, delay)
    }
}
