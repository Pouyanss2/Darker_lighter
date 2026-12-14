package com.example.darkerlite

import android.Manifest
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.CompoundButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.darkerlite.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var updating = false
    private var pendingOverlay = false

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (::b.isInitialized) refresh()
    }

    private fun timerMap(): Map<Int, Int> = mapOf(
        R.id.chipT0 to 0, R.id.chipT15 to 15, R.id.chipT30 to 30,
        R.id.chipT60 to 60, R.id.chipT120 to 120
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        ViewCompat.setOnApplyWindowInsetsListener(b.mainRoot) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, 0)
            insets
        }

        val tab = savedInstanceState?.getInt("tab", R.id.nav_home) ?: R.id.nav_home
        b.nav.selectedItemId = tab
        showPage(tab)
        b.nav.setOnItemSelectedListener { item -> showPage(item.itemId); true }

        setupHome()
        setupAdjust()
        setupSettings()

        if (!Settings.canDrawOverlays(this) && !Prefs.getBool(this, "asked", false)) {
            Prefs.putBool(this, "asked", true)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_perm_title)
                .setMessage(R.string.dialog_perm_msg)
                .setPositiveButton(R.string.dialog_go) { _, _ -> Nav.overlay(this) }
                .setNegativeButton(R.string.dialog_later, null)
                .show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", b.nav.selectedItemId)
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
        reconcileOverlay()
        if (pendingOverlay && Settings.canDrawOverlays(this)) {
            pendingOverlay = false
            setOverlay(true)
        }
        refresh()
    }

    // ---------------- Pages ----------------

    private fun showPage(id: Int) {
        val pages = listOf(
            b.pageHome to R.id.nav_home,
            b.pageAdjust to R.id.nav_adjust,
            b.pageSettings to R.id.nav_settings
        )
        for ((v, pid) in pages) {
            if (pid == id) {
                if (v.visibility != View.VISIBLE) {
                    v.alpha = 0f
                    v.visibility = View.VISIBLE
                    v.animate().alpha(1f).setDuration(220).start()
                }
            } else {
                v.visibility = View.GONE
            }
        }
    }

    private fun setupHome() {
        b.btnPower.setOnClickListener {
            if (isOverlayOn() || SystemSettings.isInversion(this) || SystemSettings.isExtraDim(this)) {
                turnAllOff()
            } else {
                turnOnBest()
            }
            refresh()
        }

        b.btnDimToggle.setOnClickListener { toggleDimBar() }
        b.btnMinus.setOnClickListener { changeDim(-5) }
        b.btnPlus.setOnClickListener { changeDim(5) }

        b.sliderDim.addOnChangeListener { _, v, fromUser ->
            if (!fromUser) return@addOnChangeListener
            Prefs.putInt(this, Prefs.DIM, v.toInt())
            updateLabels()
            if (v > 0 && !isOverlayOn() && Settings.canDrawOverlays(this)) setOverlay(true)
        }
        b.sliderDim.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {}
            override fun onStopTrackingTouch(slider: Slider) {
                if (slider.value > 0 && !Settings.canDrawOverlays(this@MainActivity)) setOverlay(true)
            }
        })

        b.chipNight.setOnClickListener { applyPreset(60, 35, false) }
        b.chipReading.setOnClickListener { applyPreset(25, 45, false) }
        b.chipCinema.setOnClickListener { applyPreset(75, 0, false) }
        b.chipDay.setOnClickListener { applyPreset(10, 0, false) }
        b.chipSleep.setOnClickListener { applyPreset(80, 40, true) }

        b.cardOverlay.setOnClickListener { b.switchOverlay.toggle() }
        b.cardInvert.setOnClickListener { b.switchInvert.toggle() }
        b.cardExtra.setOnClickListener { b.switchExtra.toggle() }

        b.switchOverlay.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            setOverlay(on)
            refresh()
        }
        b.switchInvert.setOnCheckedChangeListener { btn, on ->
            if (updating) return@setOnCheckedChangeListener
            if (!SystemSettings.canWrite(this)) { needAdb(btn); return@setOnCheckedChangeListener }
            SystemSettings.setInversion(this, on)
            refresh()
        }
        b.switchExtra.setOnCheckedChangeListener { btn, on ->
            if (updating) return@setOnCheckedChangeListener
            if (!SystemSettings.canWrite(this)) { needAdb(btn); return@setOnCheckedChangeListener }
            SystemSettings.setExtraDim(this, on, b.sliderExtra.value.toInt())
            refresh()
        }
    }

    private fun setupAdjust() {
        b.sliderWarm.addOnChangeListener { _, v, fromUser ->
            if (!fromUser) return@addOnChangeListener
            Prefs.putInt(this, Prefs.WARM, v.toInt())
            updateLabels()
        }
        b.sliderExtra.addOnChangeListener { _, v, fromUser ->
            if (!fromUser) return@addOnChangeListener
            Prefs.putInt(this, Prefs.EXTRA, v.toInt())
            updateLabels()
            if (b.switchExtra.isChecked && SystemSettings.canWrite(this)) {
                SystemSettings.setExtraDim(this, true, v.toInt())
            }
        }

        b.cardRed.setOnClickListener { b.switchRed.toggle() }
        b.switchRed.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.RED, on)
        }

        b.groupTimer.setOnCheckedStateChangeListener { _, ids ->
            if (updating) return@setOnCheckedStateChangeListener
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            Prefs.putInt(this, Prefs.TIMER, timerMap()[id] ?: 0)
        }

        b.btnReset.setOnClickListener {
            Prefs.putInt(this, Prefs.DIM, 30)
            Prefs.putInt(this, Prefs.WARM, 0)
            Prefs.putInt(this, Prefs.EXTRA, 50)
            Prefs.putBool(this, Prefs.RED, false)
            Prefs.putInt(this, Prefs.TIMER, 0)
            if (SystemSettings.canWrite(this) && SystemSettings.isExtraDim(this)) {
                SystemSettings.setExtraDim(this, true, 50)
            }
            refresh()
        }
    }

    private fun setupSettings() {
        b.toggleLang.check(if (currentLang() == "fa") R.id.btnLangFa else R.id.btnLangEn)
        b.toggleLang.addOnButtonCheckedListener { _, id, checked ->
            if (checked) setLang(if (id == R.id.btnLangFa) "fa" else "en")
        }

        b.rowDust.setOnClickListener { b.switchDust.toggle() }
        b.switchDust.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.DUST, on)
            refresh()
        }
        b.rowBoot.setOnClickListener { b.switchBoot.toggle() }
        b.switchBoot.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.BOOT, on)
        }

        b.tvAdb.text = SystemSettings.adbCommand(this)
        b.btnOverlayPerm.setOnClickListener { pendingOverlay = false; Nav.overlay(this) }
        b.btnCopy.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("adb", SystemSettings.adbCommand(this)))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }
        b.btnMiuiPerms.setOnClickListener { Nav.miuiPermissions(this) }
        b.btnAutostart.setOnClickListener { Nav.autostart(this) }
        b.btnBattery.setOnClickListener { Nav.battery(this) }
    }

    // ---------------- Logic ----------------

    private fun isOverlayOn() =
        Prefs.getBool(this, Prefs.OVERLAY_ON, false) && Settings.canDrawOverlays(this)

    /** Returns false if the permission is missing (and opens its page directly). */
    private fun setOverlay(on: Boolean): Boolean {
        if (on) {
            if (!Settings.canDrawOverlays(this)) {
                pendingOverlay = true
                Toast.makeText(this, R.string.need_overlay, Toast.LENGTH_LONG).show()
                Nav.overlay(this)
                refresh()
                return false
            }
            askNotificationPermission()
            Prefs.putBool(this, Prefs.OVERLAY_ON, true)
            OverlayService.start(this)
        } else {
            Prefs.putBool(this, Prefs.OVERLAY_ON, false)
            OverlayService.stop(this)
        }
        return true
    }

    private fun toggleDimBar() {
        if (isOverlayOn()) {
            setOverlay(false)
        } else {
            if (Prefs.getInt(this, Prefs.DIM, 30) == 0) Prefs.putInt(this, Prefs.DIM, 30)
            setOverlay(true)
        }
        refresh()
    }

    private fun changeDim(delta: Int) {
        val v = (Prefs.getInt(this, Prefs.DIM, 30) + delta).coerceIn(0, 90)
        Prefs.putInt(this, Prefs.DIM, v)
        if (v > 0 && !isOverlayOn() && Settings.canDrawOverlays(this)) setOverlay(true)
        refresh()
    }

    private fun turnOnBest() {
        if (SystemSettings.canWrite(this)) SystemSettings.setInversion(this, true) else setOverlay(true)
    }

    private fun turnAllOff() {
        setOverlay(false)
        if (SystemSettings.canWrite(this)) {
            SystemSettings.setInversion(this, false)
            SystemSettings.setExtraDim(this, false, b.sliderExtra.value.toInt())
        }
    }

    private fun applyPreset(dim: Int, warm: Int, red: Boolean) {
        Prefs.putInt(this, Prefs.DIM, dim)
        Prefs.putInt(this, Prefs.WARM, warm)
        Prefs.putBool(this, Prefs.RED, red)
        if (!isOverlayOn()) setOverlay(true)
        refresh()
    }

    private fun needAdb(btn: CompoundButton) {
        updating = true; btn.isChecked = false; updating = false
        Toast.makeText(this, R.string.need_adb, Toast.LENGTH_LONG).show()
        b.nav.selectedItemId = R.id.nav_settings
        showPage(R.id.nav_settings)
        b.pageSettings.post { b.pageSettings.smoothScrollTo(0, b.cardPerm.top) }
    }

    @Suppress("DEPRECATION")
    private fun reconcileOverlay() {
        try {
            val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
            val running = am.getRunningServices(100)
                .any { it.service.className == OverlayService::class.java.name }
            if (!running && Prefs.getBool(this, Prefs.OVERLAY_ON, false)) {
                Prefs.putBool(this, Prefs.OVERLAY_ON, false)
            }
        } catch (_: Exception) {
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun currentLang(): String {
        val l = AppCompatDelegate.getApplicationLocales()
        return if (!l.isEmpty) (l.get(0)?.language ?: "en") else resources.configuration.locales[0].language
    }

    private fun setLang(lang: String) {
        if (currentLang() == lang) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
    }

    // ---------------- UI refresh ----------------

    private fun setSlider(s: Slider, v: Int) {
        val f = v.toFloat()
        if (s.value != f) s.value = f
    }

    private fun refresh() {
        updating = true
        val ov = isOverlayOn()
        val inv = SystemSettings.isInversion(this)
        val ex = SystemSettings.isExtraDim(this)

        b.switchOverlay.isChecked = ov
        b.switchInvert.isChecked = inv
        b.switchExtra.isChecked = ex
        b.switchRed.isChecked = Prefs.getBool(this, Prefs.RED, false)
        b.switchDust.isChecked = Prefs.getBool(this, Prefs.DUST, true)
        b.switchBoot.isChecked = Prefs.getBool(this, Prefs.BOOT, false)
        b.dust.visibility = if (Prefs.getBool(this, Prefs.DUST, true)) View.VISIBLE else View.GONE

        setSlider(b.sliderDim, Prefs.getInt(this, Prefs.DIM, 30).coerceIn(0, 90))
        setSlider(b.sliderWarm, Prefs.getInt(this, Prefs.WARM, 0).coerceIn(0, 100))
        setSlider(b.sliderExtra, Prefs.getInt(this, Prefs.EXTRA, 50).coerceIn(0, 100))

        val t = Prefs.getInt(this, Prefs.TIMER, 0)
        val chipId = timerMap().entries.firstOrNull { it.value == t }?.key ?: R.id.chipT0
        if (b.groupTimer.checkedChipId != chipId) b.groupTimer.check(chipId)

        val any = ov || inv || ex
        val parts = mutableListOf<String>()
        if (ov) parts += getString(R.string.feat_overlay)
        if (inv) parts += getString(R.string.feat_invert)
        if (ex) parts += getString(R.string.feat_extra)
        b.tvStatus.setText(if (any) R.string.status_on else R.string.status_off)
        b.tvStatusSub.text = if (parts.isEmpty()) getString(R.string.status_none) else parts.joinToString(" \u00B7 ")
        b.btnPower.setText(if (any) R.string.btn_turn_off else R.string.btn_turn_on)
        b.btnDimToggle.setText(if (ov) R.string.dim_toggle_off else R.string.dim_toggle_on)

        b.tvPermOverlay.setText(
            if (Settings.canDrawOverlays(this)) R.string.perm_overlay_ok else R.string.perm_overlay_missing
        )
        b.tvPermSecure.setText(
            if (SystemSettings.canWrite(this)) R.string.perm_secure_ok else R.string.perm_secure_missing
        )
        b.btnOverlayPerm.isEnabled = !Settings.canDrawOverlays(this)

        updateLabels()
        updating = false
    }

    private fun updateLabels() {
        b.tvDim.text = getString(R.string.percent, b.sliderDim.value.toInt())
        b.tvWarm.text = getString(R.string.warm_label, b.sliderWarm.value.toInt())
        b.tvExtra.text = getString(R.string.extra_label, b.sliderExtra.value.toInt())
    }
}
