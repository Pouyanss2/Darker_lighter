package com.example.darkerlite

import android.content.Intent
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import com.example.darkerlite.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.Locale
import kotlin.math.max

/** Everything on the Toolbox page and in the Toolbox settings category. */
class ToolboxController(
    private val a: MainActivity,
    private val b: ActivityMainBinding,
    private val consentLauncher: ActivityResultLauncher<Intent>
) {
    private var vpnActive = false
    private var vpnCb: ConnectivityManager.NetworkCallback? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastT = 0L
    private var pendingBubble = false
    private var pendingGuard = false

    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 1000)
        }
    }

    fun setup() {
        b.orbVpn.icon = 1
        b.orbVpn.setOnClickListener { if (vpnActive) Killer.kill(a) else openVpnApp() }
        b.btnDisconnect.setOnClickListener { Killer.kill(a) }
        b.btnOpenVpn.setOnClickListener { openVpnApp() }
        b.cardConsent.setOnClickListener { requestConsent() }
        b.btnChangeFav.setOnClickListener { chooseVpnApp() }
        b.btnPing.setOnClickListener { runPing() }
        b.btnIp.setOnClickListener { runIp() }

        // guard
        b.rowGuard.setOnClickListener { b.switchGuard.toggle() }
        b.switchGuard.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            setGuard(on)
        }
        b.btnUsagePerm.setOnClickListener { Nav.usageAccess(a) }
        b.btnPickApps.setOnClickListener { pickApps() }

        // settings: floating button
        b.rowBubble.setOnClickListener { b.switchBubble.toggle() }
        b.switchBubble.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            setBubble(on)
        }
        b.rowOnlyActive.setOnClickListener { b.switchOnlyActive.toggle() }
        b.switchOnlyActive.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            Prefs.putBool(a, Prefs.ONLY_ACTIVE, on)
        }
        b.sliderSize.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.B_SIZE, v.toInt())
        }
        b.sliderAlpha.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.B_ALPHA, v.toInt())
        }
        b.btnVpnPerm.setOnClickListener { requestConsent() }
    }

    fun onStart() {
        vpnActive = VpnMonitor.isActive(a)
        vpnCb = VpnMonitor.register(a) { act ->
            vpnActive = act
            renderStatus()
        }
    }

    fun onStop() {
        VpnMonitor.unregister(a, vpnCb)
        vpnCb = null
    }

    fun onResume() {
        if (Prefs.getBool(a, Prefs.BUBBLE_ON, false) && !a.isRunning(BubbleService::class.java)) {
            Prefs.putBool(a, Prefs.BUBBLE_ON, false)
        }
        if (Prefs.getBool(a, Prefs.GUARD_ON, false) && !a.isRunning(GuardService::class.java)) {
            Prefs.putBool(a, Prefs.GUARD_ON, false)
        }
        if (pendingBubble && Settings.canDrawOverlays(a)) {
            pendingBubble = false
            setBubble(true)
        }
        if (pendingGuard && Nav.hasUsageAccess(a)) {
            pendingGuard = false
            setGuard(true)
        }
        lastT = 0L
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    fun onPause() {
        handler.removeCallbacks(ticker)
    }

    // ---------------- VPN actions ----------------

    private fun requestConsent() {
        val i = VpnService.prepare(a)
        if (i != null) {
            consentLauncher.launch(i)
        } else {
            Prefs.putBool(a, Prefs.CONSENTED, true)
        }
    }

    private fun favPackage(): String? = Prefs.getString(a, Prefs.FAV)

    @Suppress("DEPRECATION")
    private fun favLabel(): String? {
        val p = favPackage() ?: return null
        return try {
            a.packageManager.getApplicationLabel(a.packageManager.getApplicationInfo(p, 0)).toString()
        } catch (e: Exception) {
            null
        }
    }

    private fun openVpnApp() {
        val i = favPackage()?.let { a.packageManager.getLaunchIntentForPackage(it) }
        if (i != null) {
            try { a.startActivity(i) } catch (_: Exception) { chooseVpnApp() }
        } else {
            chooseVpnApp()
        }
    }

    @Suppress("DEPRECATION")
    private fun chooseVpnApp() {
        val found = a.packageManager.queryIntentServices(Intent("android.net.VpnService"), 0)
            .filter { it.serviceInfo.packageName != a.packageName }
            .distinctBy { it.serviceInfo.packageName }
        if (found.isEmpty()) {
            Toast.makeText(a, R.string.tb_fav_none_found, Toast.LENGTH_LONG).show()
            return
        }
        val names = found.map { it.loadLabel(a.packageManager).toString() }.toTypedArray()
        MaterialAlertDialogBuilder(a)
            .setTitle(R.string.tb_fav_pick_title)
            .setItems(names) { _, which ->
                Prefs.putString(a, Prefs.FAV, found[which].serviceInfo.packageName)
            }
            .show()
    }

    // ---------------- live stats ----------------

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
        b.tvPing.setText(R.string.tb_ping_idle)
        Thread {
            val t0 = System.nanoTime()
            val ms: Long = try {
                Socket().use { it.connect(InetSocketAddress("1.1.1.1", 443), 3000) }
                (System.nanoTime() - t0) / 1_000_000
            } catch (e: Exception) {
                -1L
            }
            a.runOnUiThread {
                b.tvPing.text = if (ms >= 0) a.getString(R.string.tb_ping_result, ms.toInt()) else a.getString(R.string.tb_ping_fail)
            }
        }.start()
    }

    private fun runIp() {
        b.tvIp.setText(R.string.tb_ip_idle)
        Thread {
            val ip: String? = try {
                val c = URL("https://api.ipify.org").openConnection() as HttpURLConnection
                c.connectTimeout = 5000
                c.readTimeout = 5000
                c.inputStream.bufferedReader().use { it.readLine()?.trim() }
            } catch (e: Exception) {
                null
            }
            a.runOnUiThread { b.tvIp.text = ip ?: a.getString(R.string.tb_ip_fail) }
        }.start()
    }

    private fun renderStatus() {
        b.orbVpn.isOn = vpnActive
        b.tvVpnStatus.setText(if (vpnActive) R.string.tb_status_on else R.string.tb_status_off)
        if (vpnActive) {
            val since = VpnMonitor.since
            val sec = if (since > 0) (SystemClock.elapsedRealtime() - since) / 1000 else 0L
            b.tvVpnSub.text = a.getString(R.string.tb_sub_on, fmtDur(sec))
        } else {
            b.tvVpnSub.setText(if (favPackage() != null) R.string.tb_sub_off_fav else R.string.tb_sub_off)
        }
        b.btnDisconnect.isEnabled = vpnActive
        b.btnDisconnect.alpha = if (vpnActive) 1f else 0.4f
    }

    // ---------------- guard ----------------

    private fun setGuard(on: Boolean) {
        if (on) {
            if (!Nav.hasUsageAccess(a)) {
                pendingGuard = true
                Toast.makeText(a, R.string.tb_need_usage, Toast.LENGTH_LONG).show()
                Nav.usageAccess(a)
                a.updating = true
                b.switchGuard.isChecked = false
                a.updating = false
                return
            }
            a.askNotificationPermission()
            Prefs.putBool(a, Prefs.GUARD_ON, true)
            GuardService.start(a)
        } else {
            Prefs.putBool(a, Prefs.GUARD_ON, false)
            GuardService.stop(a)
        }
    }

    private fun pickApps() {
        Thread {
            val pm = a.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val res = pm.queryIntentActivities(intent, 0)
            val apps = res
                .filter { it.activityInfo.packageName != a.packageName }
                .distinctBy { it.activityInfo.packageName }
                .map { Pair(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .sortedBy { it.second.lowercase() }
            val guarded = Prefs.getSet(a, Prefs.GUARDED)
            a.runOnUiThread {
                val labels = apps.map { it.second }.toTypedArray()
                val checked = BooleanArray(apps.size) { apps[it].first in guarded }
                MaterialAlertDialogBuilder(a)
                    .setTitle(R.string.tb_guard_pick)
                    .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        val set = HashSet<String>()
                        for (i in apps.indices) if (checked[i]) set.add(apps[i].first)
                        Prefs.putSet(a, Prefs.GUARDED, set)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }.start()
    }

    // ---------------- floating button ----------------

    private fun setBubble(on: Boolean) {
        if (on) {
            if (!Settings.canDrawOverlays(a)) {
                pendingBubble = true
                Toast.makeText(a, R.string.need_overlay, Toast.LENGTH_LONG).show()
                Nav.overlay(a)
                a.updating = true
                b.switchBubble.isChecked = false
                a.updating = false
                return
            }
            a.askNotificationPermission()
            Prefs.putBool(a, Prefs.BUBBLE_ON, true)
            BubbleService.start(a)
        } else {
            Prefs.putBool(a, Prefs.BUBBLE_ON, false)
            BubbleService.stop(a)
        }
    }

    fun refresh() {
        val consented = Prefs.getBool(a, Prefs.CONSENTED, false)
        val canDraw = Settings.canDrawOverlays(a)
        val usage = Nav.hasUsageAccess(a)

        b.cardConsent.visibility = if (consented) View.GONE else View.VISIBLE
        val kills = Prefs.getInt(a, Prefs.KILLS, 0)
        b.tvKills.text = kills.toString()
        b.tvSaved.text = a.getString(R.string.tb_saved_fmt, kills * 20 / 60)
        b.tvFavName.text = favLabel() ?: a.getString(R.string.tb_fav_none)

        b.switchGuard.isChecked = Prefs.getBool(a, Prefs.GUARD_ON, false) && usage
        b.tvUsagePerm.setText(if (usage) R.string.tb_perm_usage_ok else R.string.tb_perm_usage_missing)
        b.btnUsagePerm.isEnabled = !usage
        b.tvGuardCount.text = a.getString(R.string.tb_guard_count, Prefs.getSet(a, Prefs.GUARDED).size)

        b.switchBubble.isChecked = Prefs.getBool(a, Prefs.BUBBLE_ON, false) && canDraw
        b.switchOnlyActive.isChecked = Prefs.getBool(a, Prefs.ONLY_ACTIVE, false)
        val size = Prefs.getInt(a, Prefs.B_SIZE, 56).coerceIn(40, 80).toFloat()
        val alpha = Prefs.getInt(a, Prefs.B_ALPHA, 90).coerceIn(30, 100).toFloat()
        if (b.sliderSize.value != size) b.sliderSize.value = size
        if (b.sliderAlpha.value != alpha) b.sliderAlpha.value = alpha
        b.tvSize.text = a.getString(R.string.size_label, size.toInt())
        b.tvAlpha.text = a.getString(R.string.alpha_label, alpha.toInt())

        b.tvPermVpn.setText(if (consented) R.string.tb_perm_vpn_ok else R.string.tb_perm_vpn_missing)
        b.btnVpnPerm.isEnabled = !consented

        renderStatus()
    }
}
