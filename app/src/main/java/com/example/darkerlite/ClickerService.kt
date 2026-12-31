package com.example.darkerlite

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Auto clicker. Steps (tap, hold, double tap, swipe, scroll, wait) are placed on screen as
 * numbered points with a small floating panel, then replayed with accessibility gestures.
 */
class ClickerService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener,
    SensorEventListener {

    companion object {
        @Volatile
        var instance: ClickerService? = null
        const val MAX_STEPS = 20
    }

    private class Marker(
        val view: TargetView,
        val lp: WindowManager.LayoutParams,
        val stepIndex: Int,
        val isEnd: Boolean
    )

    private class RunStep(val step: Step, val a: PointF?, val b: PointF?, val stepIndex: Int)

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val dens: Float get() = resources.displayMetrics.density

    private var steps: MutableList<Step> = ArrayList()
    private var lastSavedJson: String? = null
    private val markers = ArrayList<Marker>()

    private var root: FrameLayout? = null
    private var rootLp: WindowManager.LayoutParams? = null
    private var dot: ClickerDotView? = null
    private var toolbar: LinearLayout? = null
    private var playIcon: ClickerIconView? = null
    private var counter: TextView? = null
    private var chooser: View? = null
    private var expanded = false

    private var running = false
    private var counting = false
    private var countdownLeft = 0
    private var runList: List<RunStep> = emptyList()
    private var ri = 0
    private var rep = 0
    private var round = 0
    private var taps = 0
    private var startAt = 0L
    private var lastPkg: String? = null
    private var startPkg: String? = null
    private var lastShake = 0L
    private var screenReceiver: BroadcastReceiver? = null
    private var sm: SensorManager? = null

    private val stepRun = Runnable { doStep() }
    private val collapseRun = Runnable { collapse() }
    private val chooserRun = Runnable { hideChooser() }
    private val countdownRun = object : Runnable {
        override fun run() {
            if (!counting) return
            countdownLeft--
            if (countdownLeft <= 0) {
                counting = false
                beginRun()
            } else {
                dot?.label = countdownLeft.toString()
                handler.postDelayed(this, 1000)
            }
        }
    }

    private fun pi(k: String, d: Int) = Prefs.getInt(this, k, d)
    private fun pb(k: String, d: Boolean) = Prefs.getBool(this, k, d)

    // ---------------- lifecycle ----------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
        Prefs.putBool(this, Prefs.CL_RUNNING, false)
        if (pb(Prefs.CL_PANEL, false)) showPanel()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" ||
            pkg.contains("inputmethod") || pkg.contains("keyboard")
        ) return
        lastPkg = pkg
        if (running && pb(Prefs.CL_STOP_APPCHANGE, false) && startPkg != null && pkg != startPkg) stopRun()
    }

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
        hidePanel()
        try { Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this) } catch (_: Exception) {}
        instance = null
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        when (key) {
            Prefs.CL_PANEL -> if (pb(Prefs.CL_PANEL, false)) showPanel() else hidePanel()
            Prefs.CL_STEPS -> {
                val raw = Prefs.getString(this, Prefs.CL_STEPS)
                if (raw != lastSavedJson && !running && !counting) reloadSteps()
            }
            Prefs.CL_PANEL_ALPHA -> applyPanelAlpha()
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

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    // ---------------- steps ----------------

    private fun loadSteps() {
        steps = Steps.load(this)
        lastSavedJson = Prefs.getString(this, Prefs.CL_STEPS)
    }

    private fun reloadSteps() {
        loadSteps()
        rebuildMarkers()
    }

    private fun saveSteps() {
        val js = Steps.toJsonString(steps)
        lastSavedJson = js
        Prefs.putString(this, Prefs.CL_STEPS, js)
    }

    fun clearSteps() {
        stopRun()
        steps.clear()
        saveSteps()
        rebuildMarkers()
    }

    private fun addStep(type: Int, dir: Int) {
        if (running || counting) return
        if (steps.size >= MAX_STEPS) {
            toast(R.string.cl_max_points)
            return
        }
        val dm = resources.displayMetrics
        val n = steps.size
        val gap = (56 * dens).toInt()
        val cx = dm.widthPixels / 2 + ((n % 5) - 2) * gap
        val cy = dm.heightPixels / 2 + (n / 5) * gap
        val s = Step(type)
        when (type) {
            Step.SWIPE -> {
                s.x = dm.widthPixels / 2
                s.y = (dm.heightPixels * 0.62f).toInt()
                s.x2 = dm.widthPixels / 2
                s.y2 = (dm.heightPixels * 0.32f).toInt()
            }
            Step.WAIT -> s.wait = 1000
            Step.HOLD -> {
                s.x = cx
                s.y = cy
                s.hold = 600
            }
            else -> {
                s.x = cx
                s.y = cy
            }
        }
        if (type == Step.SCROLL) s.dir = dir
        steps.add(s)
        saveSteps()
        rebuildMarkers()
    }

    private fun removeLastStep() {
        if (running || counting || steps.isEmpty()) return
        steps.removeAt(steps.size - 1)
        saveSteps()
        rebuildMarkers()
    }

    // ---------------- markers ----------------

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
                    val half = (26 * dens).toInt()
                    if (m.stepIndex in steps.indices) {
                        val s = steps[m.stepIndex]
                        if (m.isEnd) {
                            s.x2 = m.lp.x + half
                            s.y2 = m.lp.y + half
                        } else {
                            s.x = m.lp.x + half
                            s.y = m.lp.y + half
                        }
                        saveSteps()
                    }
                    return true
                }
            }
            return false
        }
    }

    private fun addMarker(stepIndex: Int, isEnd: Boolean, cx: Int, cy: Int, kind: Int, s: Step) {
        val size = (52 * dens).toInt()
        val v = TargetView(this)
        v.number = stepIndex + 1
        v.kind = kind
        v.dir = s.dir
        v.alpha = if (s.enabled) 1f else 0.35f
        val lp = baseParams(size, size, true)
        lp.x = cx - size / 2
        lp.y = cy - size / 2
        try {
            wm.addView(v, lp)
        } catch (_: Exception) {
            return
        }
        val m = Marker(v, lp, stepIndex, isEnd)
        v.setOnTouchListener(markerTouch(m))
        markers.add(m)
    }

    private fun clearMarkerWindows() {
        for (m in markers) {
            try { wm.removeView(m.view) } catch (_: Exception) {}
        }
        markers.clear()
    }

    private fun rebuildMarkers() {
        clearMarkerWindows()
        if (root == null) return
        for ((i, s) in steps.withIndex()) {
            when (s.type) {
                Step.WAIT -> {}
                Step.SWIPE -> {
                    addMarker(i, false, s.x, s.y, 1, s)
                    addMarker(i, true, s.x2, s.y2, 2, s)
                }
                Step.SCROLL -> addMarker(i, false, s.x, s.y, 3, s)
                else -> addMarker(i, false, s.x, s.y, 0, s)
            }
        }
    }

    private fun setMarkersTouchable(touchable: Boolean) {
        for (m in markers) {
            m.lp.flags = if (touchable) {
                m.lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                m.lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            update(m.view, m.lp)
        }
    }

    private fun setMarkersLook(runningNow: Boolean) {
        for (m in markers) {
            val enabled = m.stepIndex !in steps.indices || steps[m.stepIndex].enabled
            m.view.visibility = if (runningNow && pb(Prefs.CL_HIDE_MARKERS, true)) View.INVISIBLE else View.VISIBLE
            m.view.alpha = when {
                !enabled -> 0.35f
                runningNow -> 0.5f
                else -> 1f
            }
        }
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
        fl.setOnClickListener {
            onClick()
            scheduleCollapse()
        }
        PressEffect.attach(fl)
        return Pair(fl, icon)
    }

    private fun buildToolbar(lpRef: () -> WindowManager.LayoutParams?): LinearLayout {
        val d = dens
        val tb = LinearLayout(this)
        tb.orientation = LinearLayout.VERTICAL
        tb.gravity = Gravity.CENTER_HORIZONTAL
        tb.setPadding((8 * d).toInt(), (2 * d).toInt(), (8 * d).toInt(), (12 * d).toInt())
        tb.background = GradientDrawable().apply {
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
        tb.addView(handleBox)

        val play = circleButton(ClickerIconView.PLAY, 0xFFEDEFF3.toInt(), 0xFF16181C.toInt()) { startRun() }
        val add = circleButton(ClickerIconView.PLUS, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) { showChooser() }
        val minus = circleButton(ClickerIconView.MINUS, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) { removeLastStep() }
        val gear = circleButton(ClickerIconView.GEAR, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) { openSettings() }
        val chev = circleButton(ClickerIconView.CHEVRON, 0xFF2A2D33.toInt(), 0xFFFFFFFF.toInt()) { collapse() }
        tb.addView(play.first)
        tb.addView(add.first)
        tb.addView(minus.first)
        tb.addView(gear.first)
        tb.addView(chev.first)
        playIcon = play.second

        val count = TextView(this)
        count.setTextColor(0xFFB8BEC9.toInt())
        count.textSize = 11f
        count.gravity = Gravity.CENTER
        count.text = "0"
        count.setPadding(0, (6 * d).toInt(), 0, 0)
        tb.addView(count)
        counter = count

        handleBox.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f
            var downY = 0f
            var startX = 0
            var startY = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                val lp = lpRef() ?: return false
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        handler.removeCallbacks(collapseRun)
                        downX = e.rawX
                        downY = e.rawY
                        startX = lp.x
                        startY = lp.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = (startX + e.rawX - downX).toInt()
                        lp.y = (startY + e.rawY - downY).toInt()
                        root?.let { update(it, lp) }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        savePanelPos()
                        scheduleCollapse()
                        return true
                    }
                }
                return false
            }
        })
        return tb
    }

    private fun savePanelPos() {
        val lp = rootLp ?: return
        Prefs.putInt(this, Prefs.CL_PX, lp.x)
        Prefs.putInt(this, Prefs.CL_PY, lp.y)
    }

    private fun showPanel() {
        if (root != null || !::wm.isInitialized) return
        val d = dens
        val dm = resources.displayMetrics
        loadSteps()

        val rootView = FrameLayout(this)
        val dotSize = (42 * d).toInt()
        val dotView = ClickerDotView(this)
        rootView.addView(dotView, FrameLayout.LayoutParams(dotSize, dotSize))
        val tb = buildToolbar { rootLp }
        tb.visibility = View.GONE
        rootView.addView(
            tb,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val lp = baseParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        lp.x = Prefs.getInt(this, Prefs.CL_PX, dm.widthPixels - dotSize - (4 * d).toInt())
        lp.y = Prefs.getInt(this, Prefs.CL_PY, (dm.heightPixels * 0.3f).toInt())

        dotView.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f
            var downY = 0f
            var startX = 0
            var startY = 0
            var moved = false
            var longFired = false
            val slop = ViewConfiguration.get(this@ClickerService).scaledTouchSlop
            val longRun = Runnable {
                if (!moved) {
                    longFired = true
                    handler.post { Prefs.putBool(this@ClickerService, Prefs.CL_PANEL, false) }
                }
            }

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = e.rawX
                        downY = e.rawY
                        startX = lp.x
                        startY = lp.y
                        moved = false
                        longFired = false
                        handler.postDelayed(longRun, 700)
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downX
                        val dy = e.rawY - downY
                        if (!moved && hypot(dx, dy) > slop) {
                            moved = true
                            handler.removeCallbacks(longRun)
                        }
                        if (moved) {
                            lp.x = (startX + dx).toInt()
                            lp.y = (startY + dy).toInt()
                            update(rootView, lp)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(longRun)
                        if (moved) {
                            snapDot()
                        } else if (!longFired && e.action == MotionEvent.ACTION_UP) {
                            if (running || counting) stopRun() else expand()
                        }
                        return true
                    }
                }
                return false
            }
        })

        try {
            wm.addView(rootView, lp)
        } catch (_: Exception) {
            return
        }
        root = rootView
        rootLp = lp
        dot = dotView
        toolbar = tb
        expanded = false
        applyPanelAlpha()
        rebuildMarkers()
        snapDot()
        if (!pb(Prefs.CL_START_COLLAPSED, true)) expand()
    }

    private fun hidePanel() {
        stopRun()
        handler.removeCallbacks(collapseRun)
        hideChooser()
        clearMarkerWindows()
        root?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        root = null
        rootLp = null
        dot = null
        toolbar = null
        playIcon = null
        counter = null
        expanded = false
    }

    private fun applyPanelAlpha() {
        val a = pi(Prefs.CL_PANEL_ALPHA, 90).coerceIn(30, 100) / 100f
        root?.alpha = if (running || counting) a * 0.6f else a
    }

    private fun snapDot() {
        val lp = rootLp ?: return
        val dm = resources.displayMetrics
        val w = (42 * dens).toInt()
        val margin = (3 * dens).toInt()
        lp.x = if (lp.x + w / 2 < dm.widthPixels / 2) margin else dm.widthPixels - w - margin
        lp.y = lp.y.coerceIn(0, dm.heightPixels - w)
        root?.let { update(it, lp) }
        savePanelPos()
    }

    private fun expand() {
        if (expanded || running || counting) return
        val lp = rootLp ?: return
        expanded = true
        dot?.visibility = View.GONE
        toolbar?.visibility = View.VISIBLE
        val dm = resources.displayMetrics
        val w = (62 * dens).toInt()
        if (lp.x + w > dm.widthPixels) lp.x = dm.widthPixels - w - (4 * dens).toInt()
        root?.let { update(it, lp) }
        scheduleCollapse()
    }

    private fun collapse() {
        if (!expanded) return
        expanded = false
        handler.removeCallbacks(collapseRun)
        hideChooser()
        toolbar?.visibility = View.GONE
        dot?.visibility = View.VISIBLE
        snapDot()
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(collapseRun)
        if (expanded && pb(Prefs.CL_COLLAPSE, true) && chooser == null) {
            handler.postDelayed(collapseRun, 5000)
        }
    }

    private fun openSettings() {
        try {
            startActivity(Intent(this, ClickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    // ---------------- type chooser ----------------

    private fun showChooser() {
        if (chooser != null || !::wm.isInitialized) return
        handler.removeCallbacks(collapseRun)
        val d = dens
        val dm = resources.displayMetrics
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
        box.background = GradientDrawable().apply {
            setColor(0xF2181A1F.toInt())
            cornerRadius = 22 * d
            setStroke((1 * d).toInt(), 0x44FFFFFF)
        }
        val items = listOf(
            Triple(getString(R.string.cl_t_tap), Step.TAP, 1),
            Triple(getString(R.string.cl_t_hold), Step.HOLD, 1),
            Triple(getString(R.string.cl_t_double), Step.DOUBLE, 1),
            Triple(getString(R.string.cl_t_swipe), Step.SWIPE, 1),
            Triple("↑", Step.SCROLL, 0),
            Triple("↓", Step.SCROLL, 1),
            Triple("←", Step.SCROLL, 2),
            Triple("→", Step.SCROLL, 3),
            Triple(getString(R.string.cl_t_wait), Step.WAIT, 1)
        )
        var rowView: LinearLayout? = null
        for ((i, item) in items.withIndex()) {
            if (i % 3 == 0) {
                rowView = LinearLayout(this)
                rowView.orientation = LinearLayout.HORIZONTAL
                box.addView(rowView)
            }
            val chip = TextView(this)
            chip.text = item.first
            chip.setTextColor(0xFFFFFFFF.toInt())
            chip.textSize = 14f
            chip.gravity = Gravity.CENTER
            chip.background = GradientDrawable().apply {
                setColor(0xFF2A2D33.toInt())
                cornerRadius = 16 * d
            }
            val clp = LinearLayout.LayoutParams((78 * d).toInt(), (44 * d).toInt())
            clp.setMargins((3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt())
            chip.layoutParams = clp
            val type = item.second
            val dir = item.third
            chip.setOnClickListener {
                addStep(type, dir)
                hideChooser()
            }
            PressEffect.attach(chip)
            rowView?.addView(chip)
        }

        val lp = baseParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        lp.x = (dm.widthPixels / 2 - 125 * d).toInt()
        lp.y = (rootLp?.y ?: (dm.heightPixels / 3)).coerceIn(0, dm.heightPixels - (200 * d).toInt())
        box.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) hideChooser()
            false
        }
        try {
            wm.addView(box, lp)
        } catch (_: Exception) {
            return
        }
        chooser = box
        handler.removeCallbacks(chooserRun)
        handler.postDelayed(chooserRun, 8000)
    }

    private fun hideChooser() {
        handler.removeCallbacks(chooserRun)
        chooser?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        chooser = null
        scheduleCollapse()
    }

    // ---------------- running ----------------

    private fun vibe() {
        if (!pb(Prefs.CL_VIBE, true)) return
        try {
            val v = getSystemService(Vibrator::class.java)
            v.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    private fun buildRunList(): List<RunStep> {
        val out = ArrayList<RunStep>()
        val loc = IntArray(2)
        fun center(m: Marker): PointF {
            m.view.getLocationOnScreen(loc)
            return PointF(loc[0] + m.view.width / 2f, loc[1] + m.view.height / 2f)
        }
        for ((i, s) in steps.withIndex()) {
            if (!s.enabled) continue
            when (s.type) {
                Step.WAIT -> out.add(RunStep(s, null, null, i))
                Step.SWIPE -> {
                    val a = markers.firstOrNull { it.stepIndex == i && !it.isEnd }
                    val b = markers.firstOrNull { it.stepIndex == i && it.isEnd }
                    if (a != null && b != null) out.add(RunStep(s, center(a), center(b), i))
                }
                else -> {
                    val a = markers.firstOrNull { it.stepIndex == i && !it.isEnd }
                    if (a != null) out.add(RunStep(s, center(a), null, i))
                }
            }
        }
        return out
    }

    private fun startRun() {
        if (running || counting) return
        if (steps.none { it.enabled }) {
            toast(R.string.cl_panel_empty)
            return
        }
        hideChooser()
        collapse()
        val n = pi(Prefs.CL_COUNTDOWN, 3).coerceIn(0, 10)
        if (n > 0) {
            counting = true
            countdownLeft = n
            dot?.state = 2
            dot?.label = n.toString()
            handler.removeCallbacks(countdownRun)
            handler.postDelayed(countdownRun, 1000)
        } else {
            beginRun()
        }
    }

    private fun beginRun() {
        val list = buildRunList()
        if (list.isEmpty()) {
            dot?.state = 0
            toast(R.string.cl_panel_empty)
            return
        }
        runList = list
        ri = 0
        rep = 0
        round = 0
        taps = 0
        counter?.text = "0"
        startAt = SystemClock.elapsedRealtime()
        startPkg = lastPkg
        running = true
        Prefs.putBool(this, Prefs.CL_RUNNING, true)
        dot?.state = 1
        dot?.progress = 0f
        playIcon?.kind = ClickerIconView.PAUSE
        setMarkersTouchable(false)
        setMarkersLook(true)
        applyPanelAlpha()
        registerGuards()
        vibe()
        Sfx.play(this, Sfx.ON)
        handler.removeCallbacks(stepRun)
        handler.postDelayed(stepRun, 200)
    }

    private fun stopRun() {
        if (!running && !counting) return
        val wasRunning = running
        counting = false
        running = false
        handler.removeCallbacks(stepRun)
        handler.removeCallbacks(countdownRun)
        unregisterGuards()
        Prefs.putBool(this, Prefs.CL_RUNNING, false)
        dot?.state = 0
        dot?.progress = 0f
        playIcon?.kind = ClickerIconView.PLAY
        setMarkersTouchable(true)
        setMarkersLook(false)
        applyPanelAlpha()
        if (wasRunning) {
            vibe()
            Sfx.play(this, Sfx.OFF)
        }
    }

    private fun registerGuards() {
        if (pb(Prefs.CL_SHAKE, true)) {
            try {
                val m = sm ?: (getSystemService(SENSOR_SERVICE) as SensorManager).also { sm = it }
                val acc = m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (acc != null) m.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
            } catch (_: Exception) {
            }
        }
        if (pb(Prefs.CL_STOP_SCREENOFF, true)) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    stopRun()
                }
            }
            try {
                if (Build.VERSION.SDK_INT >= 33) {
                    registerReceiver(r, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
                } else {
                    registerReceiver(r, IntentFilter(Intent.ACTION_SCREEN_OFF))
                }
                screenReceiver = r
            } catch (_: Exception) {
            }
        }
    }

    private fun unregisterGuards() {
        try { sm?.unregisterListener(this) } catch (_: Exception) {}
        screenReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        screenReceiver = null
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (!running) return
        val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
        if (g > 24f) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastShake in 120..700) stopRun()
            lastShake = now
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // ---------------- step execution ----------------

    private fun natural() = pi(Prefs.CL_NATURAL, 2).coerceIn(0, 3)

    private fun jitterPoint(p: PointF, lvl: Int): PointF {
        val j = Natural.posJitterDp(lvl) * dens
        if (j <= 0f) return p
        val dm = resources.displayMetrics
        val x = (p.x + (Random.nextFloat() * 2f - 1f) * j).coerceIn(1f, dm.widthPixels - 1f)
        val y = (p.y + (Random.nextFloat() * 2f - 1f) * j).coerceIn(1f, dm.heightPixels - 1f)
        return PointF(x, y)
    }

    private fun jitterMs(ms: Int, lvl: Int): Long {
        val j = Natural.holdJitter(lvl)
        val f = 1f + (Random.nextFloat() * 2f - 1f) * j
        return (ms * f).toLong().coerceAtLeast(10L)
    }

    private fun gesture(path: Path, dur: Long, done: () -> Unit) {
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, dur.coerceAtLeast(1L)))
            .build()
        val ok = dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                done()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                done()
            }
        }, null)
        if (!ok) done()
    }

    private fun swipePath(a: PointF, b: PointF, lvl: Int): Path {
        val path = Path()
        path.moveTo(a.x, a.y)
        val len = hypot(b.x - a.x, b.y - a.y)
        val curve = Natural.curve(lvl)
        if (curve > 0f && len > 1f) {
            val mx = (a.x + b.x) / 2f
            val my = (a.y + b.y) / 2f
            val off = len * curve * (Random.nextFloat() * 2f - 1f)
            path.quadTo(mx + (-(b.y - a.y) / len) * off, my + ((b.x - a.x) / len) * off, b.x, b.y)
        } else {
            path.lineTo(b.x, b.y)
        }
        return path
    }

    private fun doStep() {
        if (!running) return
        if (runList.isEmpty()) {
            stopRun()
            return
        }
        val rs = runList[ri.coerceIn(0, runList.size - 1)]
        val lvl = natural()
        val s = rs.step
        markers.firstOrNull { it.stepIndex == rs.stepIndex && !it.isEnd }?.view?.pulse()
        when (s.type) {
            Step.WAIT -> afterStep(rs)
            Step.TAP, Step.HOLD -> {
                val a = jitterPoint(rs.a ?: PointF(0f, 0f), lvl)
                val path = Path()
                path.moveTo(a.x, a.y)
                val base = if (s.type == Step.HOLD) (if (s.hold > 0) s.hold else 600) else pi(Prefs.CL_HOLD, 50)
                gesture(path, jitterMs(base, lvl)) { afterStep(rs) }
            }
            Step.DOUBLE -> {
                val a = jitterPoint(rs.a ?: PointF(0f, 0f), lvl)
                val p1 = Path()
                p1.moveTo(a.x, a.y)
                gesture(p1, jitterMs(40, lvl)) {
                    handler.postDelayed({
                        if (running) {
                            val p2 = Path()
                            p2.moveTo(a.x, a.y)
                            gesture(p2, jitterMs(40, lvl)) { afterStep(rs) }
                        }
                    }, (60 + Random.nextInt(50)).toLong())
                }
            }
            Step.SWIPE, Step.SCROLL -> {
                val from: PointF
                val to: PointF
                if (s.type == Step.SWIPE) {
                    from = jitterPoint(rs.a ?: PointF(0f, 0f), lvl)
                    to = jitterPoint(rs.b ?: PointF(0f, 0f), lvl)
                } else {
                    val anchor = jitterPoint(rs.a ?: PointF(0f, 0f), lvl)
                    val dist = pi(Prefs.CL_SCROLL_DIST, 260) * dens
                    val dm = resources.displayMetrics
                    // content moves in direction dir, so the finger moves the opposite way
                    var tx = anchor.x
                    var ty = anchor.y
                    when (s.dir) {
                        0 -> ty += dist
                        1 -> ty -= dist
                        2 -> tx += dist
                        else -> tx -= dist
                    }
                    from = anchor
                    to = PointF(tx.coerceIn(1f, dm.widthPixels - 1f), ty.coerceIn(1f, dm.heightPixels - 1f))
                }
                val dur = jitterMs(if (s.hold > 0) s.hold else pi(Prefs.CL_SWIPE_MS, 300), lvl)
                gesture(swipePath(from, to, lvl), dur) { afterStep(rs) }
            }
            else -> afterStep(rs)
        }
    }

    private fun afterStep(rs: RunStep) {
        if (!running) return
        if (rs.step.type != Step.WAIT) {
            taps++
            counter?.text = taps.toString()
        }
        rep++
        if (rep >= rs.step.repeat.coerceAtLeast(1)) {
            rep = 0
            ri++
            if (ri >= runList.size) {
                ri = 0
                round++
                val maxRounds = pi(Prefs.CL_REPEAT, 0)
                if (maxRounds > 0 && round >= maxRounds) {
                    stopRun()
                    return
                }
            }
        }
        dot?.progress = ri.toFloat() / runList.size.coerceAtLeast(1)

        val maxMin = pi(Prefs.CL_MAXMIN, 60)
        if (maxMin > 0 && SystemClock.elapsedRealtime() - startAt > maxMin * 60_000L) {
            stopRun()
            return
        }
        handler.postDelayed(stepRun, nextDelay(rs))
    }

    private fun nextDelay(rs: RunStep): Long {
        val lvl = natural()
        val global = pi(Prefs.CL_INTERVAL, 300).coerceIn(10, 60000)
        var base = if (rs.step.wait >= 0) rs.step.wait else global
        if (rs.step.type == Step.WAIT && rs.step.wait < 0) base = 1000
        var mult = 1f
        if (pb(Prefs.CL_RAMP, false)) mult = 1f + 2f * max(0f, 1f - taps / 30f)
        mult *= 1f + (Random.nextFloat() * 2f - 1f) * Natural.timingJitter(lvl)
        var d = (base * mult).toLong()
        if (Random.nextFloat() < Natural.pauseChance(lvl)) d += 150L + Random.nextInt(450)
        return d.coerceAtLeast(10L)
    }
}
