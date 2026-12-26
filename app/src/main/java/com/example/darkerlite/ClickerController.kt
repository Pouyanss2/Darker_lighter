package com.example.darkerlite

import android.view.View
import android.widget.EditText
import android.widget.Toast
import com.example.darkerlite.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider

/** The Auto clicker card on the Toolbox page. */
class ClickerController(
    private val a: MainActivity,
    private val b: ActivityMainBinding
) {

    private fun snap(v: Int, min: Int, step: Int, max: Int): Int =
        (((v - min) / step) * step + min).coerceIn(min, max)

    private fun setS(s: Slider, v: Int) {
        val f = v.toFloat()
        if (s.value != f) s.value = f
    }

    fun setup() {
        b.btnClickerEnable.setOnClickListener { Nav.accessibility(a) }
        b.btnClickerInfo.setOnClickListener { Nav.appInfo(a) }

        b.rowClickerPanel.setOnClickListener { b.switchClickerPanel.toggle() }
        b.switchClickerPanel.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            setPanel(on)
        }

        b.sliderClInterval.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CL_INTERVAL, v.toInt())
        }
        b.sliderClHold.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CL_HOLD, v.toInt())
        }
        b.sliderClRepeat.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CL_REPEAT, v.toInt())
        }
        b.sliderClJitter.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CL_JITTER, v.toInt())
        }

        b.btnClickerClear.setOnClickListener {
            val svc = ClickerService.instance
            if (svc != null) svc.clearTargets() else Prefs.putString(a, Prefs.CL_TARGETS, "")
        }
        b.btnClickerProfiles.setOnClickListener { showProfiles() }
    }

    private fun setPanel(on: Boolean) {
        if (on && ClickerService.instance == null) {
            Toast.makeText(a, R.string.cl_need_service, Toast.LENGTH_LONG).show()
            Nav.accessibility(a)
            a.updating = true
            b.switchClickerPanel.isChecked = false
            a.updating = false
            return
        }
        Prefs.putBool(a, Prefs.CL_PANEL, on)
    }

    fun refresh() {
        val on = ClickerService.instance != null
        val running = Prefs.getBool(a, Prefs.CL_RUNNING, false)
        b.tvClickerStatus.setText(
            when {
                on && running -> R.string.cl_status_running
                on -> R.string.cl_status_on
                else -> R.string.cl_status_off
            }
        )
        b.btnClickerEnable.visibility = if (on) View.GONE else View.VISIBLE
        b.switchClickerPanel.isChecked = on && Prefs.getBool(a, Prefs.CL_PANEL, false)

        val interval = snap(Prefs.getInt(a, Prefs.CL_INTERVAL, 500), 30, 10, 5000)
        val hold = snap(Prefs.getInt(a, Prefs.CL_HOLD, 60), 30, 10, 1500)
        val repeat = Prefs.getInt(a, Prefs.CL_REPEAT, 0).coerceIn(0, 500)
        val jitter = Prefs.getInt(a, Prefs.CL_JITTER, 10).coerceIn(0, 50)
        setS(b.sliderClInterval, interval)
        setS(b.sliderClHold, hold)
        setS(b.sliderClRepeat, repeat)
        setS(b.sliderClJitter, jitter)
        b.tvClInterval.text = a.getString(R.string.cl_interval, interval)
        b.tvClHold.text = a.getString(R.string.cl_hold, hold)
        b.tvClRepeat.text = if (repeat == 0) a.getString(R.string.cl_repeat_inf) else a.getString(R.string.cl_repeat, repeat)
        b.tvClJitter.text = a.getString(R.string.cl_jitter, jitter)

        val count = (Prefs.getString(a, Prefs.CL_TARGETS) ?: "").split(';').count { it.contains(',') }
        b.tvClTargets.text = a.getString(R.string.cl_targets, count)
    }

    // ---------------- profiles ----------------

    private fun currentEntry(name: String): String {
        val clean = name.replace('\t', ' ').replace('\n', ' ').trim()
        return listOf(
            clean,
            Prefs.getInt(a, Prefs.CL_INTERVAL, 500).toString(),
            Prefs.getInt(a, Prefs.CL_REPEAT, 0).toString(),
            Prefs.getInt(a, Prefs.CL_HOLD, 60).toString(),
            Prefs.getInt(a, Prefs.CL_JITTER, 10).toString(),
            Prefs.getString(a, Prefs.CL_TARGETS) ?: ""
        ).joinToString("\t")
    }

    private fun showProfiles() {
        val entries = Prefs.getSet(a, Prefs.CL_PROFILES).toList().sorted()
        val names = entries.map { it.substringBefore('\t') }
        val items: Array<String> = (names + a.getString(R.string.cl_profile_save)).toTypedArray()
        val builder = MaterialAlertDialogBuilder(a)
            .setTitle(R.string.cl_profiles)
            .setItems(items) { _, which ->
                if (which == names.size) askSave() else loadProfile(entries[which])
            }
            .setNegativeButton(android.R.string.cancel, null)
        if (entries.isNotEmpty()) {
            builder.setNeutralButton(R.string.cl_profile_delete) { _, _ -> pickDelete(entries) }
        }
        builder.show()
    }

    private fun askSave() {
        val et = EditText(a)
        et.hint = a.getString(R.string.cl_profile_name)
        et.setSingleLine(true)
        MaterialAlertDialogBuilder(a)
            .setTitle(R.string.cl_profile_save)
            .setView(et)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = et.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                val set = HashSet(Prefs.getSet(a, Prefs.CL_PROFILES))
                set.removeAll { it.substringBefore('\t') == name }
                set.add(currentEntry(name))
                Prefs.putSet(a, Prefs.CL_PROFILES, set)
                Toast.makeText(a, R.string.cl_profile_saved, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun loadProfile(entry: String) {
        val p = entry.split('\t')
        if (p.size < 6) return
        Prefs.putInt(a, Prefs.CL_INTERVAL, p[1].toIntOrNull() ?: 500)
        Prefs.putInt(a, Prefs.CL_REPEAT, p[2].toIntOrNull() ?: 0)
        Prefs.putInt(a, Prefs.CL_HOLD, p[3].toIntOrNull() ?: 60)
        Prefs.putInt(a, Prefs.CL_JITTER, p[4].toIntOrNull() ?: 10)
        Prefs.putString(a, Prefs.CL_TARGETS, p[5])
        ClickerService.instance?.reloadTargets()
        Toast.makeText(a, R.string.cl_profile_loaded, Toast.LENGTH_SHORT).show()
    }

    private fun pickDelete(entries: List<String>) {
        val names = entries.map { it.substringBefore('\t') }.toTypedArray()
        MaterialAlertDialogBuilder(a)
            .setTitle(R.string.cl_profile_delete)
            .setItems(names) { _, which ->
                val set = HashSet(Prefs.getSet(a, Prefs.CL_PROFILES))
                set.remove(entries[which])
                Prefs.putSet(a, Prefs.CL_PROFILES, set)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
