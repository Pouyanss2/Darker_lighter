package com.example.darkerlite

import android.Manifest
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.darkerlite.databinding.ActivityMainBinding
import com.google.android.material.card.MaterialCardView
import com.google.android.material.slider.Slider

class MainActivity : AppCompatActivity() {

    lateinit var b: ActivityMainBinding
    var updating = false

    private var pendingOverlay = false
    private var currentPageId = -1
    private lateinit var tool: ToolboxController
    private lateinit var car: CarController
    private lateinit var clicker: ClickerController
    private val themeSwatches = ArrayList<View>()
    private val navOrder = listOf(R.id.nav_home, R.id.nav_adjust, R.id.nav_car, R.id.nav_tools, R.id.nav_settings)
    private val density get() = resources.displayMetrics.density

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val consentLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode == RESULT_OK) Prefs.putBool(this, Prefs.CONSENTED, true)
            if (::b.isInitialized) refresh()
        }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (::b.isInitialized) {
            refresh()
            DarkWidget.updateAll(this)
        }
    }

    private fun timerMap(): Map<Int, Int> = mapOf(
        R.id.chipT0 to 0, R.id.chipT15 to 15, R.id.chipT30 to 30,
        R.id.chipT60 to 60, R.id.chipT120 to 120
    )

    private fun patternMap(): Map<Int, Int> = mapOf(
        R.id.chipPDust to 0, R.id.chipPStars to 1, R.id.chipPWaves to 2, R.id.chipPNone to 3
    )

    private fun categoryPanels(): List<Pair<Int, View>> = listOf(
        R.id.chipCatGeneral to b.panelGeneral,
        R.id.chipCatDarker to b.panelDarker,
        R.id.chipCatCar to b.panelCar,
        R.id.chipCatToolbox to b.panelToolbox
    )

    private fun pages(): List<View> = listOf(b.pageHome, b.pageAdjust, b.pageCar, b.pageTools, b.pageSettings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        ViewCompat.setOnApplyWindowInsetsListener(b.mainRoot) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // the floating nav card handles its own spacing; drop the bar's built-in inset padding
        ViewCompat.setOnApplyWindowInsetsListener(b.nav) { _, insets -> insets }

        applyTitleGradient()
        b.dialDim.caption = getString(R.string.dim_caption)

        val tab = savedInstanceState?.getInt("tab", R.id.nav_home) ?: R.id.nav_home
        b.nav.selectedItemId = tab
        showPage(tab)
        if (savedInstanceState == null) staggerIn(pageFor(tab))
        b.nav.setOnItemSelectedListener { item -> showPage(item.itemId); true }

        tool = ToolboxController(this, b, consentLauncher)
        car = CarController(this, b)
        clicker = ClickerController(this, b)

        setupHome()
        setupAdjust()
        setupSettings()
        tool.setup()
        car.setup()
        clicker.setup()

        PressEffect.attachAll(b.root)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", b.nav.selectedItemId)
    }

    override fun onStart() {
        super.onStart()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(prefListener)
        tool.onStart()
    }

    override fun onStop() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        tool.onStop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (Prefs.getBool(this, Prefs.OVERLAY_ON, false) && !isRunning(OverlayService::class.java)) {
            Prefs.putBool(this, Prefs.OVERLAY_ON, false)
        }
        if (pendingOverlay && Settings.canDrawOverlays(this)) {
            pendingOverlay = false
            setOverlay(true)
        }
        tool.onResume()
        car.onResume()
        refresh()
    }

    override fun onPause() {
        tool.onPause()
        super.onPause()
    }

    // ---------------- title / theme ----------------

    private fun applyTitleGradient() {
        b.tvTitle.post {
            val w = b.tvTitle.width.toFloat().coerceAtLeast(1f)
            val th = Themes.current
            b.tvTitle.paint.shader = LinearGradient(
                0f, 0f, w, 0f,
                intArrayOf(0xFFFFFFFF.toInt(), Themes.lerp(th.accent2, 0xFFFFFFFF.toInt(), 0.35f)),
                null, Shader.TileMode.CLAMP
            )
            b.tvTitle.invalidate()
        }
    }

    private fun applyThemeVisuals() {
        applyTitleGradient()
        refreshThemeCards()
        b.dust.invalidate()
        b.dialDim.invalidate()
    }

    private fun buildThemeCards() {
        b.themeContainer.removeAllViews()
        themeSwatches.clear()
        val d = density
        for (i in Themes.list.indices) {
            val t = Themes.list[i]
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (4 * d).toInt()
                    marginEnd = (4 * d).toInt()
                }
            }
            val sw = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (76 * d).toInt())
            }
            val label = TextView(this).apply {
                setText(t.nameRes)
                textSize = 12f
                setTextColor(0xFFB8BEC9.toInt())
                gravity = Gravity.CENTER
                setPadding(0, (6 * d).toInt(), 0, 0)
            }
            sw.setOnClickListener {
                Themes.setTheme(this, i)
                applyThemeVisuals()
            }
            PressEffect.attach(sw)
            col.addView(sw)
            col.addView(label)
            b.themeContainer.addView(col)
            themeSwatches.add(sw)
        }
        refreshThemeCards()
    }

    private fun refreshThemeCards() {
        val d = density
        for (i in themeSwatches.indices) {
            val t = Themes.list[i]
            val selected = i == Themes.index
            themeSwatches[i].background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(t.top, t.accent2)
            ).apply {
                cornerRadius = 18 * d
                setStroke(((if (selected) 3.5f else 1f) * d).toInt(), if (selected) t.accent else 0x44FFFFFF)
            }
        }
    }

    // ---------------- pages ----------------

    private fun pageFor(id: Int): View = when (id) {
        R.id.nav_adjust -> b.pageAdjust
        R.id.nav_car -> b.pageCar
        R.id.nav_tools -> b.pageTools
        R.id.nav_settings -> b.pageSettings
        else -> b.pageHome
    }

    private fun showPage(id: Int) {
        val target = pageFor(id)
        val newIdx = navOrder.indexOf(id)
        val oldIdx = navOrder.indexOf(currentPageId)
        val dir = if (oldIdx < 0 || newIdx >= oldIdx) 1f else -1f
        val shift = 36f * density
        for (v in pages()) {
            if (v === target) {
                if (v.visibility != View.VISIBLE) {
                    v.alpha = 0f
                    v.translationX = dir * shift
                    v.visibility = View.VISIBLE
                    v.animate().alpha(1f).translationX(0f)
                        .setDuration(300).setInterpolator(DecelerateInterpolator(1.4f)).start()
                    staggerIn(v)
                }
            } else if (v.visibility == View.VISIBLE) {
                v.animate().alpha(0f).translationX(-dir * shift * 0.6f).setDuration(170)
                    .withEndAction {
                        if (v !== pageFor(currentPageId)) v.visibility = View.GONE
                        v.alpha = 1f
                        v.translationX = 0f
                    }.start()
            }
        }
        currentPageId = id
    }

    private fun staggerIn(page: View) {
        val content: ViewGroup = if (page is ScrollView) {
            page.getChildAt(0) as? ViewGroup ?: return
        } else {
            page as? ViewGroup ?: return
        }
        val shift = 18f * density
        for (i in 0 until content.childCount) {
            val c = content.getChildAt(i)
            c.alpha = 0f
            c.translationY = shift
            c.animate().alpha(1f).translationY(0f)
                .setStartDelay(i * 45L).setDuration(360)
                .setInterpolator(DecelerateInterpolator(1.3f)).start()
        }
    }

    // ---------------- home ----------------

    private fun setupHome() {
        b.btnPower.setOnClickListener {
            toggleDimBar()
        }
        b.btnDimToggle.setOnClickListener { toggleDimBar() }
        b.btnMinus.setOnClickListener { changeDim(-5) }
        b.btnPlus.setOnClickListener { changeDim(5) }

        b.dialDim.onChange = { v, _ ->
            Prefs.putInt(this, Prefs.DIM, v)
            if (v > 0 && !isOverlayOn() && Settings.canDrawOverlays(this)) setOverlay(true)
        }
        b.dialDim.onRelease = {
            if (b.dialDim.value > 0 && !Settings.canDrawOverlays(this)) setOverlay(true)
        }

        b.chipNight.setOnClickListener { applyPreset(60, 35, false) }
        b.chipReading.setOnClickListener { applyPreset(25, 45, false) }
        b.chipCinema.setOnClickListener { applyPreset(75, 0, false) }
        b.chipDay.setOnClickListener { applyPreset(10, 0, false) }
        b.chipSleep.setOnClickListener { applyPreset(80, 40, true) }
        b.chipBlack.setOnClickListener { applyPreset(100, 0, false) }

        b.cardOverlay.setOnClickListener { b.switchOverlay.toggle() }
        b.switchOverlay.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            setOverlay(on)
            refresh()
        }
    }

    private fun setupAdjust() {
        b.sliderWarm.addOnChangeListener { _, v, fromUser ->
            if (!fromUser) return@addOnChangeListener
            Prefs.putInt(this, Prefs.WARM, v.toInt())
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
            Prefs.putBool(this, Prefs.RED, false)
            Prefs.putInt(this, Prefs.TIMER, 0)
            refresh()
        }
    }

    // ---------------- settings ----------------

    private fun setupSettings() {
        b.groupCat.check(R.id.chipCatGeneral)
        showCategory(R.id.chipCatGeneral)
        b.groupCat.setOnCheckedStateChangeListener { _, ids ->
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            showCategory(id)
        }

        b.toggleLang.check(if (currentLang() == "fa") R.id.btnLangFa else R.id.btnLangEn)
        b.toggleLang.addOnButtonCheckedListener { _, id, checked ->
            if (checked) setLang(if (id == R.id.btnLangFa) "fa" else "en")
        }

        buildThemeCards()
        b.groupPattern.setOnCheckedStateChangeListener { _, ids ->
            if (updating) return@setOnCheckedStateChangeListener
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            Themes.setPattern(this, patternMap()[id] ?: 0)
        }

        b.rowSound.setOnClickListener { b.switchSound.toggle() }
        b.switchSound.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.SOUND, on)
            if (on) Sfx.play(this, Sfx.ON)
        }
        b.rowBoot.setOnClickListener { b.switchBoot.toggle() }
        b.switchBoot.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.BOOT, on)
        }

        b.btnOverlayPerm.setOnClickListener { pendingOverlay = false; Nav.overlay(this) }
        b.btnSysInvert.setOnClickListener { Nav.colorInversion(this) }
        b.btnSysExtra.setOnClickListener { Nav.extraDimSettings(this) }
        b.btnMiuiPerms.setOnClickListener { Nav.miuiPermissions(this) }
        b.btnAutostart.setOnClickListener { Nav.autostart(this) }
        b.btnBattery.setOnClickListener { Nav.battery(this) }
    }

    private fun showCategory(id: Int) {
        for ((chipId, panel) in categoryPanels()) {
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
    }

    private fun currentLang(): String {
        val l = AppCompatDelegate.getApplicationLocales()
        return if (!l.isEmpty) (l.get(0)?.language ?: "en") else resources.configuration.locales[0].language
    }

    private fun setLang(lang: String) {
        if (currentLang() == lang) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
    }

    // ---------------- dimming logic ----------------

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
            if (!Prefs.getBool(this, Prefs.OVERLAY_ON, false)) Sfx.play(this, Sfx.ON)
            Prefs.putBool(this, Prefs.OVERLAY_ON, true)
            OverlayService.start(this)
        } else {
            if (Prefs.getBool(this, Prefs.OVERLAY_ON, false)) Sfx.play(this, Sfx.OFF)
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
        val v = (Prefs.getInt(this, Prefs.DIM, 30) + delta).coerceIn(0, 100)
        Prefs.putInt(this, Prefs.DIM, v)
        if (v > 0 && !isOverlayOn() && Settings.canDrawOverlays(this)) setOverlay(true)
        refresh()
    }

    private fun applyPreset(dim: Int, warm: Int, red: Boolean) {
        Prefs.putInt(this, Prefs.DIM, dim)
        Prefs.putInt(this, Prefs.WARM, warm)
        Prefs.putBool(this, Prefs.RED, red)
        if (!isOverlayOn()) setOverlay(true)
        refresh()
    }

    fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Suppress("DEPRECATION")
    fun isRunning(cls: Class<*>): Boolean = try {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        am.getRunningServices(100).any { it.service.className == cls.name }
    } catch (e: Exception) {
        true
    }

    // ---------------- refresh ----------------

    private fun glowCard(card: MaterialCardView, on: Boolean) {
        val prev = card.tag as? Boolean
        if (prev == on) return
        card.tag = on
        val from = card.strokeColor
        val to = if (on) Themes.withAlpha(Themes.current.accent, 0xB3) else 0x22FFFFFF
        ValueAnimator.ofArgb(from, to).apply {
            duration = 320
            addUpdateListener { card.strokeColor = it.animatedValue as Int }
            start()
        }
    }

    private fun setSlider(s: Slider, v: Int) {
        val f = v.toFloat()
        if (s.value != f) s.value = f
    }

    private fun refresh() {
        updating = true
        val ov = isOverlayOn()
        val dim = Prefs.getInt(this, Prefs.DIM, 30).coerceIn(0, 100)
        val warm = Prefs.getInt(this, Prefs.WARM, 0).coerceIn(0, 100)

        b.dust.visibility = View.VISIBLE
        b.switchOverlay.isChecked = ov
        b.switchRed.isChecked = Prefs.getBool(this, Prefs.RED, false)
        glowCard(b.cardOverlay, ov)
        glowCard(b.cardRed, b.switchRed.isChecked)

        b.dialDim.value = dim
        setSlider(b.sliderWarm, warm)
        b.tvWarm.text = getString(R.string.warm_label, warm)

        val t = Prefs.getInt(this, Prefs.TIMER, 0)
        val chipId = timerMap().entries.firstOrNull { it.value == t }?.key ?: R.id.chipT0
        if (b.groupTimer.checkedChipId != chipId) b.groupTimer.check(chipId)

        b.btnPower.isOn = ov
        b.tvStatus.setText(if (ov) R.string.status_on else R.string.status_off)
        b.tvStatusSub.text = if (ov) getString(R.string.status_sub_on, dim, warm) else getString(R.string.status_sub_off)
        b.btnDimToggle.setText(if (ov) R.string.dim_toggle_off else R.string.dim_toggle_on)

        // settings: general
        val pat = patternMap().entries.firstOrNull { it.value == Themes.pattern }?.key ?: R.id.chipPDust
        if (b.groupPattern.checkedChipId != pat) b.groupPattern.check(pat)
        b.switchSound.isChecked = Prefs.getBool(this, Prefs.SOUND, true)
        b.switchBoot.isChecked = Prefs.getBool(this, Prefs.BOOT, false)

        // settings: darker
        val canDraw = Settings.canDrawOverlays(this)
        b.tvPermOverlay.setText(if (canDraw) R.string.perm_overlay_ok else R.string.perm_overlay_missing)
        b.btnOverlayPerm.isEnabled = !canDraw

        tool.refresh()
        car.refresh()
        clicker.refresh()
        updating = false
    }
}
