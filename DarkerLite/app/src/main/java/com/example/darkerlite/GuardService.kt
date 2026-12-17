package com.example.darkerlite

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Watches the foreground app; if it is on the guard list and a VPN is running, disconnects it. */
class GuardService : Service() {

    companion object {
        const val ACTION_STOP = "com.example.darkerlite.GUARD_STOP"
        private const val CHANNEL = "guard"
        private const val CHANNEL_ALERT = "guard_alert"

        fun start(c: Context) =
            ContextCompat.startForegroundService(c, Intent(c, GuardService::class.java))

        fun stop(c: Context) {
            c.stopService(Intent(c, GuardService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var current: String? = null
    private var lastKill = 0L

    private val tick = object : Runnable {
        override fun run() {
            try { check() } catch (_: Exception) {}
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        goForeground()
        Prefs.putBool(this, Prefs.GUARD_ON, true)
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.putBool(this, Prefs.GUARD_ON, false)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun check() {
        val guarded = Prefs.getSet(this, Prefs.GUARDED)
        if (guarded.isEmpty()) return
        val fg = foreground()
        if (fg != null) current = fg
        val cur = current ?: return
        val now = SystemClock.elapsedRealtime()
        if (cur != packageName && cur in guarded && now - lastKill > 5000 && VpnMonitor.isActive(this)) {
            lastKill = now
            Killer.kill(this)
            notifyKilled(cur)
        }
    }

    @Suppress("DEPRECATION")
    private fun foreground(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(end - 15000, end)
        val e = UsageEvents.Event()
        var last: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) last = e.packageName
        }
        return last
    }

    private fun label(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun notifyKilled(pkg: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERT, getString(R.string.tb_guard_title), NotificationManager.IMPORTANCE_DEFAULT)
            )
            val fav = Prefs.getString(this, Prefs.FAV)
            val launch = fav?.let { packageManager.getLaunchIntentForPackage(it) }
                ?: Intent(this, MainActivity::class.java)
            val pi = PendingIntent.getActivity(this, 20, launch, PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(this, CHANNEL_ALERT)
                .setSmallIcon(R.drawable.ic_tile_shield)
                .setContentTitle(getString(R.string.tb_notif_killed, label(pkg)))
                .setContentText(getString(R.string.tb_notif_killed_sub))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(3, n)
        } catch (_: Exception) {
        }
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.tb_notif_guard_title), NotificationManager.IMPORTANCE_LOW)
        )
        val stopPi = PendingIntent.getService(
            this, 21, Intent(this, GuardService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 22, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val count = Prefs.getSet(this, Prefs.GUARDED).size
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_shield)
            .setContentTitle(getString(R.string.tb_notif_guard_title))
            .setContentText(getString(R.string.tb_notif_guard_text, count))
            .setContentIntent(openPi)
            .addAction(0, getString(R.string.tb_notif_stop), stopPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(4, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(4, n)
        }
    }
}
