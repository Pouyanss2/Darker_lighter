package com.example.darkerlite

import android.content.ClipData
import android.content.ClipboardManager
import android.content.SharedPreferences
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.darkerlite.databinding.ActivityClickerBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Full settings and step editor for the auto clicker. */
class ClickerActivity : AppCompatActivity() {

    private lateinit var b: ActivityClickerBinding
    private lateinit var adapter: StepsAdapter
    private var steps: MutableList<Step> = ArrayList()
    private var updating = false

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (::b.isInitialized && !updating) {
            if (key == Prefs.CL_STEPS) {
                steps = Steps.load(this)
                adapter.submit(steps)
            }
            refresh()
        }
    }

    private fun panels(): List<Pair<Int, View>> = listOf(
        R.id.chipClSteps to b.panelClSteps,
        R.id.chipClSpeed to b.panelClSpeed,
        R.id.chipClStop to b.panelClStop,
        R.id.chipClPanel to b.panelClPanel,
        R.id.chipClSafety to b.panelClSafety,
        R.id.chipClProfiles to b.panelClProfiles,
        R.id.chipClFeedback to b.panelClFeedback
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityClickerBinding.inflate(layoutInflater)
        setContentView(b.root)

        ViewCompat.setOnApplyWindowInsetsListener(b.clRoot) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        steps = Steps.load(this)
        adapter = StepsAdapter(
            onToggle = { pos, on ->
                if (pos in steps.indices) {
                    steps[pos].enabled = on
                    saveSteps()
                }
            },
            onMenu = { pos, anchor -> showMenu(pos, anchor) }
        )
        b.listSteps.layoutManager = LinearLayoutManager(this)
        b.listSteps.adapter = adapter
        b.listSteps.isNestedScrollingEnabled = false
        adapter.submit(steps)

        setupCategories()
        setupSteps()
        setupSpeed()
        setupStop()
        setupPanel()
        setupSafety()
        setupProfiles()
        setupFeedback()

        PressEffect.attachAll(b.root)
        refresh()
    }

    override fun onStart() {
        super.onStart()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onStop() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        steps = Steps.load(this)
        adapter.submit(steps)
        refresh()
    }

    // ---------------- helpers ----------------

    private fun snap(v: Int, min: Int, step: Int, max: Int): Int =
        (((v - min) / step) * step + min).coerceIn(min, max)

    private fun setS(s: Slider, v: Int) {
        val f = v.toFloat()
        if (s.value != f) s.value = f
    }

    private fun saveSteps() {
        updating = true
        Steps.save(this, steps)
        updating = false
        adapter.submit(steps)
        refresh()
    }

    private fun bindSwitchRow(row: View, sw: MaterialSwitch, key: String) {
        row.setOnClickListener { sw.toggle() }
        sw.setOnCheckedChangeListener { _, on ->
            if (!updating) Prefs.putBool(this, key, on)
        }
    }

    private fun bindSlider(s: Slider, key: String) {
        s.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(this, key, v.toInt())
        }
    }

    // ---------------- categories ----------------

    private fun setupCategories() {
        b.groupClCat.check(R.id.chipClSteps)
        showCategory(R.id.chipClSteps)
        b.groupClCat.setOnCheckedStateChangeListener { _, ids ->
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            showCategory(id)
        }
    }

    private fun showCategory(id: Int) {
        for ((chipId, panel) in panels()) {
            if (chipId == id) {
                if (panel.visibility != View.VISIBLE) {
                    panel.alpha = 0f
                    panel.visibility = View.VISIBLE
                    panel.animate().alpha(1f).setDuration(240).start()
                }
            } else {
                panel.visibility = View.GONE
            }
        }
        b.clScroll.post { b.clScroll.scrollTo(0, 0) }
    }

    // ---------------- steps ----------------

    private fun setupSteps() {
        b.btnClEnable.setOnClickListener { Nav.accessibility(this) }
        b.btnClInfo.setOnClickListener { Nav.appInfo(this) }
        b.rowClPanel.setOnClickListener { b.switchClPanel.toggle() }
        b.switchClPanel.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            if (!ClickerUtil.setPanel(this, on)) {
                updating = true
                b.switchClPanel.isChecked = false
                updating = false
            }
        }
        b.btnAddStep.setOnClickListener { chooseType() }
        b.btnClearSteps.setOnClickListener {
            val svc = ClickerService.instance
            if (svc != null) {
                svc.clearSteps()
            } else {
                steps.clear()
                saveSteps()
            }
        }
    }

    private fun chooseType() {
        if (steps.size >= ClickerService.MAX_STEPS) {
            Toast.makeText(this, R.string.cl_max_points, Toast.LENGTH_SHORT).show()
            return
        }
        val names = arrayOf(
            getString(R.string.cl_t_tap), getString(R.string.cl_t_hold), getString(R.string.cl_t_double),
            getString(R.string.cl_t_swipe), getString(R.string.cl_t_scroll_up), getString(R.string.cl_t_scroll_down),
            getString(R.string.cl_t_scroll_left), getString(R.string.cl_t_scroll_right), getString(R.string.cl_t_wait)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cl_add_title)
            .setItems(names) { _, which -> addStep(which) }
            .show()
    }

    private fun addStep(which: Int) {
        val dm = resources.displayMetrics
        val n = steps.size
        val gap = (56 * dm.density).toInt()
        val cx = dm.widthPixels / 2 + ((n % 5) - 2) * gap
        val cy = dm.heightPixels / 2 + (n / 5) * gap
        val s: Step = when (which) {
            0 -> Step(Step.TAP, cx, cy)
            1 -> Step(Step.HOLD, cx, cy, hold = 600)
            2 -> Step(Step.DOUBLE, cx, cy)
            3 -> Step(
                Step.SWIPE, dm.widthPixels / 2, (dm.heightPixels * 0.62f).toInt(),
                dm.widthPixels / 2, (dm.heightPixels * 0.32f).toInt()
            )
            4, 5, 6, 7 -> Step(Step.SCROLL, cx, cy, dir = which - 4)
            else -> Step(Step.WAIT, wait = 1000)
        }
        steps.add(s)
        saveSteps()
    }

    private fun showMenu(pos: Int, anchor: View) {
        if (pos !in steps.indices) return
        val pm = PopupMenu(this, anchor)
        pm.menu.add(0, 1, 0, R.string.cl_m_edit)
        pm.menu.add(0, 2, 1, R.string.cl_m_up)
        pm.menu.add(0, 3, 2, R.string.cl_m_down)
        pm.menu.add(0, 4, 3, R.string.cl_m_dup)
        if (steps[pos].type == Step.SCROLL) pm.menu.add(0, 6, 4, R.string.cl_m_rotate)
        pm.menu.add(0, 5, 5, R.string.cl_m_del)
        pm.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> editStep(pos)
                2 -> moveStep(pos, -1)
                3 -> moveStep(pos, 1)
                4 -> dupStep(pos)
                5 -> removeStep(pos)
                6 -> rotateStep(pos)
            }
            true
        }
        pm.show()
    }

    private fun moveStep(pos: Int, delta: Int) {
        val to = pos + delta
        if (to !in steps.indices) return
        val s = steps.removeAt(pos)
        steps.add(to, s)
        saveSteps()
    }

    private fun dupStep(pos: Int) {
        if (steps.size >= ClickerService.MAX_STEPS) {
            Toast.makeText(this, R.string.cl_max_points, Toast.LENGTH_SHORT).show()
            return
        }
        val c = steps[pos].copy()
        val off = (24 * resources.displayMetrics.density).toInt()
        c.x += off
        c.y += off
        c.x2 += off
        c.y2 += off
        steps.add(pos + 1, c)
        saveSteps()
    }

    private fun removeStep(pos: Int) {
        steps.removeAt(pos)
        saveSteps()
    }

    private fun rotateStep(pos: Int) {
        steps[pos].dir = (steps[pos].dir + 1) % 4
        saveSteps()
    }

    private fun editStep(pos: Int) {
        val s = steps[pos]
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(pad, pad / 2, pad, 0)

        fun field(hintRes: Int, value: String): EditText {
            val e = EditText(this)
            e.hint = getString(hintRes)
            e.inputType = InputType.TYPE_CLASS_NUMBER
            e.setText(value)
            box.addView(e)
            return e
        }

        val isWait = s.type == Step.WAIT
        val eWait = field(
            if (isWait) R.string.cl_edit_wait_dur else R.string.cl_edit_wait,
            if (s.wait >= 0) s.wait.toString() else ""
        )
        val eRep = if (isWait) null else field(R.string.cl_edit_repeat, s.repeat.toString())
        val needsHold = s.type == Step.HOLD || s.type == Step.SWIPE || s.type == Step.SCROLL
        val eHold = if (needsHold) field(R.string.cl_edit_hold, if (s.hold > 0) s.hold.toString() else "") else null

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cl_edit_title)
            .setView(box)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val w = eWait.text.toString().trim().toIntOrNull()
                s.wait = if (w == null) (if (isWait) 1000 else -1) else w.coerceIn(0, 600000)
                if (eRep != null) s.repeat = (eRep.text.toString().trim().toIntOrNull() ?: 1).coerceIn(1, 9999)
                if (eHold != null) s.hold = (eHold.text.toString().trim().toIntOrNull() ?: 0).coerceIn(0, 60000)
                saveSteps()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---------------- speed / stop / panel / safety / feedback ----------------

    private fun setupSpeed() {
        b.sliderClSpeed.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(this, Prefs.CL_INTERVAL, Speed.posToMs(v.toInt()))
        }
        b.chipSpCalm.setOnClickListener { Prefs.putInt(this, Prefs.CL_INTERVAL, 1000) }
        b.chipSpNormal.setOnClickListener { Prefs.putInt(this, Prefs.CL_INTERVAL, 300) }
        b.chipSpFast.setOnClickListener { Prefs.putInt(this, Prefs.CL_INTERVAL, 100) }
        b.chipSpMax.setOnClickListener { Prefs.putInt(this, Prefs.CL_INTERVAL, 40) }
        bindSlider(b.sliderClHold, Prefs.CL_HOLD)
        bindSlider(b.sliderClSwipe, Prefs.CL_SWIPE_MS)
        bindSlider(b.sliderClScroll, Prefs.CL_SCROLL_DIST)
        bindSlider(b.sliderClCountdown, Prefs.CL_COUNTDOWN)
        bindSwitchRow(b.rowClRamp, b.switchClRamp, Prefs.CL_RAMP)

        b.groupClNat.setOnCheckedStateChangeListener { _, ids ->
            if (updating) return@setOnCheckedStateChangeListener
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val lvl = when (id) {
                R.id.chipNat0 -> 0
                R.id.chipNat1 -> 1
                R.id.chipNat2 -> 2
                else -> 3
            }
            Prefs.putInt(this, Prefs.CL_NATURAL, lvl)
        }
    }

    private fun setupStop() {
        bindSlider(b.sliderClRepeat, Prefs.CL_REPEAT)
        bindSwitchRow(b.rowClScreenOff, b.switchClScreenOff, Prefs.CL_STOP_SCREENOFF)
        bindSwitchRow(b.rowClAppChange, b.switchClAppChange, Prefs.CL_STOP_APPCHANGE)
    }

    private fun setupPanel() {
        bindSwitchRow(b.rowClCollapse, b.switchClCollapse, Prefs.CL_COLLAPSE)
        bindSwitchRow(b.rowClStartCollapsed, b.switchClStartCollapsed, Prefs.CL_START_COLLAPSED)
        bindSwitchRow(b.rowClHideMarkers, b.switchClHideMarkers, Prefs.CL_HIDE_MARKERS)
        bindSlider(b.sliderClPanelAlpha, Prefs.CL_PANEL_ALPHA)
    }

    private fun setupSafety() {
        bindSwitchRow(b.rowClShake, b.switchClShake, Prefs.CL_SHAKE)
        bindSlider(b.sliderClMaxMin, Prefs.CL_MAXMIN)
    }

    private fun setupFeedback() {
        bindSwitchRow(b.rowClVibe, b.switchClVibe, Prefs.CL_VIBE)
        bindSwitchRow(b.rowClSound, b.switchClSound, Prefs.SOUND)
    }

    // ---------------- profiles ----------------

    private fun profileJson(name: String): JSONObject {
        val arr = JSONArray()
        for (s in steps) arr.put(s.toJson())
        return JSONObject()
            .put("name", name.replace('\n', ' ').trim())
            .put("interval", Prefs.getInt(this, Prefs.CL_INTERVAL, 300))
            .put("hold", Prefs.getInt(this, Prefs.CL_HOLD, 50))
            .put("swipe", Prefs.getInt(this, Prefs.CL_SWIPE_MS, 300))
            .put("scroll", Prefs.getInt(this, Prefs.CL_SCROLL_DIST, 260))
            .put("natural", Prefs.getInt(this, Prefs.CL_NATURAL, 2))
            .put("ramp", Prefs.getBool(this, Prefs.CL_RAMP, false))
            .put("countdown", Prefs.getInt(this, Prefs.CL_COUNTDOWN, 3))
            .put("repeat", Prefs.getInt(this, Prefs.CL_REPEAT, 0))
            .put("steps", arr)
    }

    private fun applyProfile(o: JSONObject) {
        Prefs.putInt(this, Prefs.CL_INTERVAL, o.optInt("interval", 300))
        Prefs.putInt(this, Prefs.CL_HOLD, o.optInt("hold", 50))
        Prefs.putInt(this, Prefs.CL_SWIPE_MS, o.optInt("swipe", 300))
        Prefs.putInt(this, Prefs.CL_SCROLL_DIST, o.optInt("scroll", 260))
        Prefs.putInt(this, Prefs.CL_NATURAL, o.optInt("natural", 2))
        Prefs.putBool(this, Prefs.CL_RAMP, o.optBoolean("ramp", false))
        Prefs.putInt(this, Prefs.CL_COUNTDOWN, o.optInt("countdown", 3))
        Prefs.putInt(this, Prefs.CL_REPEAT, o.optInt("repeat", 0))
        val arr = o.optJSONArray("steps")
        val list = ArrayList<Step>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                try { list.add(Step.fromJson(arr.getJSONObject(i))) } catch (_: Exception) {}
            }
        }
        steps = list
        saveSteps()
    }

    private fun storedProfiles(): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        for (raw in Prefs.getSet(this, Prefs.CL_PROFILES).sorted()) {
            try { out.add(JSONObject(raw)) } catch (_: Exception) {}
        }
        return out
    }

    private fun putProfile(o: JSONObject) {
        val name = o.optString("name")
        val set = HashSet<String>()
        for (p in storedProfiles()) if (p.optString("name") != name) set.add(p.toString())
        set.add(o.toString())
        Prefs.putSet(this, Prefs.CL_PROFILES, set)
    }

    private fun setupProfiles() {
        b.btnClSave.setOnClickListener {
            val et = EditText(this)
            et.hint = getString(R.string.cl_profile_name)
            et.setSingleLine(true)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cl_prof_save)
                .setView(et)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val name = et.text.toString().trim()
                    if (name.isNotEmpty()) {
                        putProfile(profileJson(name))
                        Toast.makeText(this, R.string.cl_profile_saved, Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        b.btnClLoad.setOnClickListener {
            val list = storedProfiles()
            if (list.isEmpty()) {
                Toast.makeText(this, R.string.cl_prof_none, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val names = list.map { it.optString("name") }.toTypedArray()
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cl_prof_load)
                .setItems(names) { _, which ->
                    applyProfile(list[which])
                    Toast.makeText(this, R.string.cl_profile_loaded, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        b.btnClDelete.setOnClickListener {
            val list = storedProfiles()
            if (list.isEmpty()) {
                Toast.makeText(this, R.string.cl_prof_none, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val names = list.map { it.optString("name") }.toTypedArray()
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cl_prof_delete)
                .setItems(names) { _, which ->
                    val set = HashSet<String>()
                    for ((i, p) in list.withIndex()) if (i != which) set.add(p.toString())
                    Prefs.putSet(this, Prefs.CL_PROFILES, set)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        b.btnClExport.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("profile", profileJson("export").toString()))
            Toast.makeText(this, R.string.cl_prof_copied, Toast.LENGTH_SHORT).show()
        }
        b.btnClImport.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.text?.toString()
            try {
                val o = JSONObject(text ?: "")
                if (!o.has("steps")) throw IllegalArgumentException()
                if (o.optString("name").isBlank()) o.put("name", "import")
                putProfile(o)
                applyProfile(o)
                Toast.makeText(this, R.string.cl_prof_imported, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, R.string.cl_prof_bad, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------------- refresh ----------------

    private fun refresh() {
        updating = true
        val on = ClickerService.instance != null
        val running = Prefs.getBool(this, Prefs.CL_RUNNING, false)
        b.tvClStatus.setText(
            when {
                on && running -> R.string.cl_status_running
                on -> R.string.cl_status_on
                else -> R.string.cl_status_off
            }
        )
        b.btnClEnable.visibility = if (on) View.GONE else View.VISIBLE
        b.switchClPanel.isChecked = on && Prefs.getBool(this, Prefs.CL_PANEL, false)
        b.tvClEmpty.visibility = if (steps.isEmpty()) View.VISIBLE else View.GONE

        val interval = Prefs.getInt(this, Prefs.CL_INTERVAL, 300).coerceIn(40, 3000)
        setS(b.sliderClSpeed, Speed.msToPos(interval))
        b.tvClSpeed.text = getString(
            R.string.cl_speed_label, String.format(Locale.US, "%.1f", 1000f / interval), interval
        )
        val hold = snap(Prefs.getInt(this, Prefs.CL_HOLD, 50), 20, 10, 300)
        val swipe = snap(Prefs.getInt(this, Prefs.CL_SWIPE_MS, 300), 100, 50, 1500)
        val scroll = snap(Prefs.getInt(this, Prefs.CL_SCROLL_DIST, 260), 100, 10, 600)
        val countdown = Prefs.getInt(this, Prefs.CL_COUNTDOWN, 3).coerceIn(0, 10)
        setS(b.sliderClHold, hold)
        setS(b.sliderClSwipe, swipe)
        setS(b.sliderClScroll, scroll)
        setS(b.sliderClCountdown, countdown)
        b.tvClHold.text = getString(R.string.cl_hold, hold)
        b.tvClSwipe.text = getString(R.string.cl_swipe, swipe)
        b.tvClScroll.text = getString(R.string.cl_scroll, scroll)
        b.tvClCountdown.text = if (countdown == 0) getString(R.string.cl_countdown_zero) else getString(R.string.cl_countdown, countdown)
        b.switchClRamp.isChecked = Prefs.getBool(this, Prefs.CL_RAMP, false)

        val nat = Prefs.getInt(this, Prefs.CL_NATURAL, 2).coerceIn(0, 3)
        val natChip = when (nat) { 0 -> R.id.chipNat0; 1 -> R.id.chipNat1; 2 -> R.id.chipNat2; else -> R.id.chipNat3 }
        if (b.groupClNat.checkedChipId != natChip) b.groupClNat.check(natChip)

        val repeat = Prefs.getInt(this, Prefs.CL_REPEAT, 0).coerceIn(0, 500)
        setS(b.sliderClRepeat, repeat)
        b.tvClRepeat.text = if (repeat == 0) getString(R.string.cl_repeat_inf) else getString(R.string.cl_repeat, repeat)
        b.switchClScreenOff.isChecked = Prefs.getBool(this, Prefs.CL_STOP_SCREENOFF, true)
        b.switchClAppChange.isChecked = Prefs.getBool(this, Prefs.CL_STOP_APPCHANGE, false)

        b.switchClCollapse.isChecked = Prefs.getBool(this, Prefs.CL_COLLAPSE, true)
        b.switchClStartCollapsed.isChecked = Prefs.getBool(this, Prefs.CL_START_COLLAPSED, true)
        b.switchClHideMarkers.isChecked = Prefs.getBool(this, Prefs.CL_HIDE_MARKERS, true)
        val pa = Prefs.getInt(this, Prefs.CL_PANEL_ALPHA, 90).coerceIn(30, 100)
        setS(b.sliderClPanelAlpha, pa)
        b.tvClPanelAlpha.text = getString(R.string.alpha_label, pa)

        b.switchClShake.isChecked = Prefs.getBool(this, Prefs.CL_SHAKE, true)
        val maxMin = snap(Prefs.getInt(this, Prefs.CL_MAXMIN, 60), 0, 5, 240)
        setS(b.sliderClMaxMin, maxMin)
        b.tvClMaxMin.text = if (maxMin == 0) getString(R.string.cl_maxmin_off) else getString(R.string.cl_maxmin, maxMin)

        b.switchClVibe.isChecked = Prefs.getBool(this, Prefs.CL_VIBE, true)
        b.switchClSound.isChecked = Prefs.getBool(this, Prefs.SOUND, true)
        updating = false
    }
}
