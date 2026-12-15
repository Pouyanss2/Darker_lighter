package com.example.ss2toolbox

import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.LinearGradient
import android.graphics.Shader
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ss2toolbox.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.Locale
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var adapter: AppsAdapter
    private var updating = false
    private var pendingBubble = false
    private var pendingGuard = false
    private var vpnActive = false
    private var vpnCb: ConnectivityManager.NetworkCallback? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastT = 0L
    private var appsLoaded = false

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val consentLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode == RESULT_OK) Prefs.putBool(this, Prefs.CONSENTED, true)
            refresh()
        }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (::b.isInitialized) refresh()
    }

    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 1000)
        }
    }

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

        b.tvTitle.post {
            val w = b.tvTitle.width.toFloat().coerceAtLeast(1f)
            b.tvTitle.paint.shader = LinearGradient(
                0f, 0f, w, 0f,
                intArrayOf(0xFFFFFFFF.toInt(), 0xFF8E96A3.toInt()),
                null, Shader.TileMode.CLAMP
            )
            b.tvTitle.invalidate()
        }

        val tab = savedInstanceState?.getInt("tab", R.id.nav_home) ?: R.id.nav_home
        b.nav.selectedItemId = tab
        showPage(tab)
        if (savedInstanceState == null) staggerIn(pageFor(tab))
        b.nav.setOnItemSelectedListener { item -> showPage(item.itemId); true }

        setupHome()
        setupGuard()
        setupSettings()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", b.nav.selectedItemId)
    }

    override fun onStart() {
        super.onStart()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(prefListener)
        vpnActive = VpnMonitor.isActive(this)
        vpnCb = VpnMonitor.register(this) { a ->
            vpnActive = a
            renderStatus()
        }
    }

    override fun onStop() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        VpnMonitor.unregister(this, vpnCb)
        vpnCb = null
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        reconcile()
        if (pendingBubble && Settings.canDrawOverlays(this)) {
            pendingBubble = false
            setBubble(true)
        }
        if (pendingGuard && Nav.hasUsageAccess(this)) {
            pendingGuard = false
            setGuard(true)
        }
        lastT = 0L
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        refresh()
        if (!appsLoaded) loadApps()
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    // ---------------- pages ----------------

    private fun pageFor(id: Int): View = when (id) {
        R.id.nav_guard -> b.pageGuard
        R.id.nav_settings -> b.pageSettings
        else -> b.pageHome
    }

    private fun showPage(id: Int) {
        val target = pageFor(id)
        for (v in listOf(b.pageHome, b.pageGuard, b.pageSettings)) {
            if (v === target) {
                if (v.visibility != View.VISIBLE) {
                    v.visibility = View.VISIBLE
                    staggerIn(v)
                }
            } else {
                v.visibility = View.GONE
            }
        }
    }

    private fun staggerIn(page: View) {
        val content: ViewGroup = if (page is ScrollView) {
            page.getChildAt(0) as? ViewGroup ?: return
        } else {
            page as? ViewGroup ?: return
        }
        val shift = 18f * resources.displayMetrics.density
        for (i in 0 until content.childCount) {
            val c = content.getChildAt(i)
            c.alpha = 0f
            c.translationY = shift
            c.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(i * 45L)
                .setDuration(340)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    // ---------------- home ----------------

    private fun setupHome() {
        b.btnOrb.setOnClickListener {
            if (vpnActive) Killer.kill(this) else openVpnApp()
        }
        b.btnDisconnect.setOnClickListener { Killer.kill(this) }
        b.btnOpenVpn.setOnClickListener { openVpnApp() }
        b.cardConsent.setOnClickListener { requestConsent() }
        b.btnChangeFav.setOnClickListener { chooseVpnApp() }

        b.btnPing.setOnClickListener { runPing() }
        b.btnIp.setOnClickListener { runIp() }
    }

    private fun requestConsent() {
        val i = VpnService.prepare(this)
        if (i != null) {
            consentLauncher.launch(i)
        } else {
            Prefs.putBool(this, Prefs.CONSENTED, true)
            refresh()
        }
    }

    private fun favPackage(): String? = Prefs.getString(this, Prefs.FAV)

    @Suppress("DEPRECATION")
    private fun favLabel(): String? {
        val p = favPackage() ?: return null
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString()
        } catch (e: Exception) {
            null
        }
    }

    private fun openVpnApp() {
        val p = favPackage()
        val i = p?.let { packageManager.getLaunchIntentForPackage(it) }
        if (i != null) {
            try { startActivity(i) } catch (_: Exception) { chooseVpnApp() }
        } else {
            chooseVpnApp()
        }
    }

    @Suppress("DEPRECATION")
    private fun chooseVpnApp() {
        val found = packageManager.queryIntentServices(Intent("android.net.VpnService"), 0)
            .filter { it.serviceInfo.packageName != packageName }
            .distinctBy { it.serviceInfo.packageName }
        if (found.isEmpty()) {
            Toast.makeText(this, R.string.fav_none_found, Toast.LENGTH_LONG).show()
            return
        }
        val names = found.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.fav_pick_title)
            .setItems(names) { _, which ->
                Prefs.putString(this, Prefs.FAV, found[which].serviceInfo.packageName)
            }
            .show()
    }

    private fun fmtSpeed(bps: Float): String = when {
        bps >= 1_048_576f -> String.format(Locale.US, "%.1f MB/s", bps / 1_048_576f)
        bps >= 1024f -> String.format(Locale.US, "%.0f KB/s", bps / 1024f)
        else -> String.format(Locale.US, "%.0f B/s", bps)
    }

    private fun fmtDur(totalSec: Long): String {
        val s = max(totalSec, 0L)
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (lastT != 0L && rx != -1L && tx != -1L) {
            val dt = (now - lastT) / 1000f
            if (dt > 0.2f) {
                var down = (rx - lastRx) / dt
                var up = (tx - lastTx) / dt
                // with a VPN, traffic is counted on both the tunnel and the real interface
                if (vpnActive) {
                    down /= 2f
                    up /= 2f
                }
                down = max(down, 0f)
                up = max(up, 0f)
                b.tvDown.text = fmtSpeed(down)
                b.tvUp.text = fmtSpeed(up)
                b.spark.push(down)
            }
        }
        lastRx = rx
        lastTx = tx
        lastT = now
        if (vpnActive) renderStatus()
    }

    private fun runPing() {
        b.tvPing.setText(R.string.ping_idle)
        Thread {
            val t0 = System.nanoTime()
            val ms: Long = try {
                Socket().use { it.connect(InetSocketAddress("1.1.1.1", 443), 3000) }
                (System.nanoTime() - t0) / 1_000_000
            } catch (e: Exception) {
                -1L
            }
            runOnUiThread {
                b.tvPing.text = if (ms >= 0) getString(R.string.ping_result, ms.toInt()) else getString(R.string.ping_fail)
            }
        }.start()
    }

    private fun runIp() {
        b.tvIp.setText(R.string.ip_idle)
        Thread {
            val ip: String? = try {
                val c = URL("https://api.ipify.org").openConnection() as HttpURLConnection
                c.connectTimeout = 5000
                c.readTimeout = 5000
                c.inputStream.bufferedReader().use { it.readLine()?.trim() }
            } catch (e: Exception) {
                null
            }
            runOnUiThread { b.tvIp.text = ip ?: getString(R.string.ip_fail) }
        }.start()
    }

    private fun renderStatus() {
        if (!::b.isInitialized) return
        b.btnOrb.isOn = vpnActive
        b.tvStatus.setText(if (vpnActive) R.string.status_on else R.string.status_off)
        if (vpnActive) {
            val since = VpnMonitor.since
            val sec = if (since > 0) (SystemClock.elapsedRealtime() - since) / 1000 else 0L
            b.tvStatusSub.text = getString(R.string.sub_on, fmtDur(sec))
        } else {
            b.tvStatusSub.setText(if (favPackage() != null) R.string.sub_off_fav else R.string.sub_off)
        }
        b.btnDisconnect.isEnabled = vpnActive
        b.btnDisconnect.alpha = if (vpnActive) 1f else 0.4f
    }

    // ---------------- guard ----------------

    private fun setupGuard() {
        adapter = AppsAdapter { item, on ->
            val set = HashSet(Prefs.getSet(this, Prefs.GUARDED))
            if (on) set.add(item.pkg) else set.remove(item.pkg)
            Prefs.putSet(this, Prefs.GUARDED, set)
        }
        b.listApps.layoutManager = LinearLayoutManager(this)
        b.listApps.adapter = adapter

        b.rowGuard.setOnClickListener { b.switchGuard.toggle() }
        b.switchGuard.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            setGuard(on)
        }
        b.btnUsagePerm.setOnClickListener { Nav.usageAccess(this) }
    }

    private fun loadApps() {
        appsLoaded = true
        b.tvAppsLoading.visibility = View.VISIBLE
        Thread {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val res = pm.queryIntentActivities(intent, 0)
            val guarded = Prefs.getSet(this, Prefs.GUARDED)
            val items = res
                .filter { it.activityInfo.packageName != packageName }
                .distinctBy { it.activityInfo.packageName }
                .map {
                    AppItem(
                        it.activityInfo.packageName,
                        it.loadLabel(pm).toString(),
                        it.loadIcon(pm),
                        it.activityInfo.packageName in guarded
                    )
                }
                .sortedWith(compareByDescending<AppItem> { it.enabled }.thenBy { it.label.lowercase() })
            runOnUiThread {
                adapter.submit(items)
                b.tvAppsLoading.visibility = View.GONE
            }
        }.start()
    }

    private fun setGuard(on: Boolean) {
        if (on) {
            if (!Nav.hasUsageAccess(this)) {
                pendingGuard = true
                Toast.makeText(this, R.string.need_usage, Toast.LENGTH_LONG).show()
                Nav.usageAccess(this)
                refresh()
                return
            }
            askNotificationPermission()
            Prefs.putBool(this, Prefs.GUARD_ON, true)
            GuardService.start(this)
        } else {
            Prefs.putBool(this, Prefs.GUARD_ON, false)
            GuardService.stop(this)
        }
        refresh()
    }

    // ---------------- settings ----------------

    private fun setupSettings() {
        b.toggleLang.check(if (currentLang() == "fa") R.id.btnLangFa else R.id.btnLangEn)
        b.toggleLang.addOnButtonCheckedListener { _, id, checked ->
            if (checked) setLang(if (id == R.id.btnLangFa) "fa" else "en")
        }

        b.rowBubble.setOnClickListener { b.switchBubble.toggle() }
        b.switchBubble.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            setBubble(on)
        }
        b.rowOnlyActive.setOnClickListener { b.switchOnlyActive.toggle() }
        b.switchOnlyActive.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.ONLY_ACTIVE, on)
        }
        b.sliderSize.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(this, Prefs.B_SIZE, v.toInt())
        }
        b.sliderAlpha.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(this, Prefs.B_ALPHA, v.toInt())
        }

        b.btnVpnPerm.setOnClickListener { requestConsent() }
        b.btnOverlayPerm.setOnClickListener { pendingBubble = false; Nav.overlay(this) }

        b.rowDust.setOnClickListener { b.switchDust.toggle() }
        b.switchDust.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.DUST, on)
        }
        b.rowBoot.setOnClickListener { b.switchBoot.toggle() }
        b.switchBoot.setOnCheckedChangeListener { _, on ->
            if (updating) return@setOnCheckedChangeListener
            Prefs.putBool(this, Prefs.BOOT, on)
        }

        b.btnMiuiPerms.setOnClickListener { Nav.miuiPermissions(this) }
        b.btnAutostart.setOnClickListener { Nav.autostart(this) }
        b.btnBattery.setOnClickListener { Nav.battery(this) }
    }

    private fun setBubble(on: Boolean) {
        if (on) {
            if (!Settings.canDrawOverlays(this)) {
                pendingBubble = true
                Toast.makeText(this, R.string.need_overlay, Toast.LENGTH_LONG).show()
                Nav.overlay(this)
                refresh()
                return
            }
            askNotificationPermission()
            Prefs.putBool(this, Prefs.BUBBLE_ON, true)
            BubbleService.start(this)
        } else {
            Prefs.putBool(this, Prefs.BUBBLE_ON, false)
            BubbleService.stop(this)
        }
        refresh()
    }

    private fun currentLang(): String {
        val l = AppCompatDelegate.getApplicationLocales()
        return if (!l.isEmpty) (l.get(0)?.language ?: "en") else resources.configuration.locales[0].language
    }

    private fun setLang(lang: String) {
        if (currentLang() == lang) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Suppress("DEPRECATION")
    private fun isRunning(cls: Class<*>): Boolean = try {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        am.getRunningServices(100).any { it.service.className == cls.name }
    } catch (e: Exception) {
        true
    }

    private fun reconcile() {
        if (Prefs.getBool(this, Prefs.BUBBLE_ON, false) && !isRunning(BubbleService::class.java)) {
            Prefs.putBool(this, Prefs.BUBBLE_ON, false)
        }
        if (Prefs.getBool(this, Prefs.GUARD_ON, false) && !isRunning(GuardService::class.java)) {
            Prefs.putBool(this, Prefs.GUARD_ON, false)
        }
    }

    // ---------------- refresh ----------------

    private fun setSlider(s: Slider, v: Int) {
        val f = v.toFloat()
        if (s.value != f) s.value = f
    }

    private fun refresh() {
        updating = true
        val consented = Prefs.getBool(this, Prefs.CONSENTED, false)
        val canDraw = Settings.canDrawOverlays(this)
        val usage = Nav.hasUsageAccess(this)

        b.cardConsent.visibility = if (consented) View.GONE else View.VISIBLE
        b.dust.visibility = if (Prefs.getBool(this, Prefs.DUST, true)) View.VISIBLE else View.GONE

        val kills = Prefs.getInt(this, Prefs.KILLS, 0)
        b.tvKills.text = kills.toString()
        b.tvSaved.text = getString(R.string.saved_fmt, kills * 20 / 60)

        b.tvFavName.text = favLabel() ?: getString(R.string.fav_none)

        b.switchGuard.isChecked = Prefs.getBool(this, Prefs.GUARD_ON, false) && usage
        b.tvUsagePerm.setText(if (usage) R.string.perm_usage_ok else R.string.perm_usage_missing)
        b.btnUsagePerm.isEnabled = !usage

        b.switchBubble.isChecked = Prefs.getBool(this, Prefs.BUBBLE_ON, false) && canDraw
        b.switchOnlyActive.isChecked = Prefs.getBool(this, Prefs.ONLY_ACTIVE, false)
        setSlider(b.sliderSize, Prefs.getInt(this, Prefs.B_SIZE, 56).coerceIn(40, 80))
        setSlider(b.sliderAlpha, Prefs.getInt(this, Prefs.B_ALPHA, 90).coerceIn(30, 100))
        b.tvSize.text = getString(R.string.size_label, b.sliderSize.value.toInt())
        b.tvAlpha.text = getString(R.string.alpha_label, b.sliderAlpha.value.toInt())

        b.tvPermVpn.setText(if (consented) R.string.perm_vpn_ok else R.string.perm_vpn_missing)
        b.btnVpnPerm.isEnabled = !consented
        b.tvPermOverlay.setText(if (canDraw) R.string.perm_overlay_ok else R.string.perm_overlay_missing)
        b.btnOverlayPerm.isEnabled = !canDraw

        b.switchDust.isChecked = Prefs.getBool(this, Prefs.DUST, true)
        b.switchBoot.isChecked = Prefs.getBool(this, Prefs.BOOT, false)

        renderStatus()
        updating = false
    }
}
