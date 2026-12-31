package com.example.darkerlite

import android.content.Intent
import android.view.View
import com.example.darkerlite.databinding.ActivityMainBinding

/** The short Auto clicker card on the Toolbox page; the full editor is ClickerActivity. */
class ClickerController(
    private val a: MainActivity,
    private val b: ActivityMainBinding
) {
    fun setup() {
        b.btnClickerEnable.setOnClickListener { Nav.accessibility(a) }
        b.btnClickerInfo.setOnClickListener { Nav.appInfo(a) }
        b.btnClickerOpen.setOnClickListener { a.startActivity(Intent(a, ClickerActivity::class.java)) }
        b.rowClickerPanel.setOnClickListener { b.switchClickerPanel.toggle() }
        b.switchClickerPanel.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            if (!ClickerUtil.setPanel(a, on)) {
                a.updating = true
                b.switchClickerPanel.isChecked = false
                a.updating = false
            }
        }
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
        b.tvClTargets.text = a.getString(R.string.cl_steps_count, Steps.load(a).size)
    }
}
