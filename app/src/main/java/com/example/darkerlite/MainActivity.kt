package com.example.darkerlite

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.CompoundButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.darkerlite.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var updating = false

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        b.tvAdb.text = SystemSettings.adbCommand(this)
        b.btnLang.setOnClickListener { toggleLanguage() }
        b.btnOverlayPerm.setOnClickListener { openOverlaySettings() }
        b.btnCopy.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("adb", SystemSettings.adbCommand(this)))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }

        // ---- Overlay dimmer ----
        b.switchOverlay.setOnCheckedChangeListener { btn, on ->
            if (updating) return@setOnCheckedChangeListener
            if (on) {
                if (!Settings.canDrawOverlays(this)) {
                    setChecked(btn, false)
                    Toast.makeText(this, R.string.need_overlay, Toast.LENGTH_LONG).show()
                    openOverlaySettings()
                    return@setOnCheckedChangeListener
                }
                askNotificationPermission()
                OverlayService.start(this)
            } else {
                OverlayService.stop(this)
            }
        }
        b.sliderDim.addOnChangeListener { _, v, fromUser ->
            if (fromUser) { Prefs.putInt(this, Prefs.DIM, v.toInt()); updateLabels() }
        }
        b.sliderWarm.addOnChangeListener { _, v, fromUser ->
            if (fromUser) { Prefs.putInt(this, Prefs.WARM, v.toInt()); updateLabels() }
        }

        // ---- True system dark mode ----
        b.switchInvert.setOnCheckedChangeListener { btn, on ->
            if (updating) return@setOnCheckedChangeListener
            if (!SystemSettings.canWrite(this)) { needAdb(btn); return@setOnCheckedChangeListener }
            SystemSettings.setInversion(this, on)
        }
        b.switchExtra.setOnCheckedChangeListener { btn, on ->
            if (updating) return@setOnCheckedChangeListener
            if (!SystemSettings.canWrite(this)) { needAdb(btn); return@setOnCheckedChangeListener }
            SystemSettings.setExtraDim(this, on, b.sliderExtra.value.toInt())
        }
        b.sliderExtra.addOnChangeListener { _, v, fromUser ->
            if (!fromUser) return@addOnChangeListener
            Prefs.putInt(this, Prefs.EXTRA, v.toInt())
            updateLabels()
            if (b.switchExtra.isChecked && SystemSettings.canWrite(this)) {
                SystemSettings.setExtraDim(this, true, v.toInt())
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        updating = true
        val canDraw = Settings.canDrawOverlays(this)
        val canWrite = SystemSettings.canWrite(this)

        b.switchOverlay.isChecked = canDraw && Prefs.getBool(this, Prefs.OVERLAY_ON, false)
        b.switchInvert.isChecked = SystemSettings.isInversion(this)
        b.switchExtra.isChecked = SystemSettings.isExtraDim(this)
        b.sliderDim.value = Prefs.getInt(this, Prefs.DIM, 30).coerceIn(0, 90).toFloat()
        b.sliderWarm.value = Prefs.getInt(this, Prefs.WARM, 0).coerceIn(0, 100).toFloat()
        b.sliderExtra.value = Prefs.getInt(this, Prefs.EXTRA, 50).coerceIn(0, 100).toFloat()

        b.tvPermOverlay.setText(if (canDraw) R.string.perm_overlay_ok else R.string.perm_overlay_missing)
        b.tvPermSecure.setText(if (canWrite) R.string.perm_secure_ok else R.string.perm_secure_missing)
        b.btnOverlayPerm.isEnabled = !canDraw
        updateLabels()
        updating = false
    }

    private fun updateLabels() {
        b.tvDim.text = getString(R.string.dim_label, b.sliderDim.value.toInt())
        b.tvWarm.text = getString(R.string.warm_label, b.sliderWarm.value.toInt())
        b.tvExtra.text = getString(R.string.extra_label, b.sliderExtra.value.toInt())
    }

    private fun setChecked(btn: CompoundButton, v: Boolean) {
        updating = true; btn.isChecked = v; updating = false
    }

    private fun needAdb(btn: CompoundButton) {
        setChecked(btn, false)
        Toast.makeText(this, R.string.need_adb, Toast.LENGTH_LONG).show()
        b.root.post { b.root.smoothScrollTo(0, b.cardAdb.top) }
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun toggleLanguage() {
        val cur = resources.configuration.locales[0].language
        val next = if (cur == "fa") "en" else "fa"
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(next))
    }
}
