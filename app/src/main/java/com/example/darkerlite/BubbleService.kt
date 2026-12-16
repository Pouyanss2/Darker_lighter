package com.example.darkerlite

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.ConnectivityManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs

/** Draggable floating button that disconnects the VPN with one tap, above every app. */
class BubbleService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        const val ACTION_STOP = "com.example.darkerlite.BUBBLE_STOP"
        private const val CHANNEL = "bubble"

        fun start(c: Context) =
            ContextCompat.startForegroundService(c, Intent(c, BubbleService::class.java))

        fun stop(c: Context) {
            c.stopService(Intent(c, BubbleService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private lateinit var lp: WindowManager.LayoutParams
    private var bubble: BubbleView? = null
    private var attached = false
    private var vpnActive = false
    private var cb: ConnectivityManager.NetworkCallback? = null
    private val handler = Handler(Looper.getMainLooper())
    private val dens get() = resources.displayMetrics.density

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        goForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        createBubble()
        vpnActive = VpnMonitor.isActive(this)
        bubble?.active = vpnActive
        cb = VpnMonitor.register(this) { a ->
            vpnActive = a
            bubble?.active = a
            syncVisibility()
        }
        syncVisibility()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
        Prefs.putBool(this, Prefs.BUBBLE_ON, true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        VpnMonitor.unregister(this, cb)
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this)
        if (attached) {
            try { wm.removeView(bubble) } catch (_: Exception) {}
            attached = false
        }
        Prefs.putBool(this, Prefs.BUBBLE_ON, false)
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        when (key) {
            Prefs.ONLY_ACTIVE -> syncVisibility()
            Prefs.B_SIZE, Prefs.B_ALPHA -> applyStyle()
        }
    }

    private fun sizePx() = (Prefs.getInt(this, Prefs.B_SIZE, 56) * dens).toInt()

    private fun createBubble() {
        val size = sizePx()
        val dm = resources.displayMetrics
        lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = Prefs.getInt(this, Prefs.B_X, dm.widthPixels - size - (6 * dens).toInt())
        lp.y = Prefs.getInt(this, Prefs.B_Y, (dm.heightPixels * 0.35f).toInt())

        val v = BubbleView(this)
        v.alpha = Prefs.getInt(this, Prefs.B_ALPHA, 90) / 100f
        v.setOnTouchListener(touchListener)
        bubble = v
    }

    private fun applyStyle() {
        val size = sizePx()
        lp.width = size
        lp.height = size
        bubble?.alpha = Prefs.getInt(this, Prefs.B_ALPHA, 90) / 100f
        if (attached) {
            try { wm.updateViewLayout(bubble, lp) } catch (_: Exception) {}
        }
    }

    private fun syncVisibility() {
        val show = !Prefs.getBool(this, Prefs.ONLY_ACTIVE, false) || vpnActive
        val v = bubble ?: return
        if (show && !attached) {
            try { wm.addView(v, lp); attached = true } catch (_: Exception) {}
        } else if (!show && attached) {
            try { wm.removeView(v) } catch (_: Exception) {}
            attached = false
        }
    }

    private fun saveSpot() {
        Prefs.putInt(this, Prefs.B_X, lp.x)
        Prefs.putInt(this, Prefs.B_Y, lp.y)
    }

    private fun snap() {
        val dm = resources.displayMetrics
        val margin = (4 * dens).toInt()
        val target = if (lp.x + lp.width / 2 < dm.widthPixels / 2) margin else dm.widthPixels - lp.width - margin
        lp.y = lp.y.coerceIn(0, dm.heightPixels - lp.height)
        ValueAnimator.ofInt(lp.x, target).apply {
            duration = 200
            addUpdateListener {
                lp.x = it.animatedValue as Int
                if (attached) {
                    try { wm.updateViewLayout(bubble, lp) } catch (_: Exception) {}
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    saveSpot()
                }
            })
            start()
        }
    }

    private fun onTap() {
        if (vpnActive) {
            bubble?.flash()
            Killer.kill(this)
        } else {
            Toast.makeText(this, R.string.tb_toast_no_vpn, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openApp() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    private val touchListener = object : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        private var longFired = false
        private val slop = ViewConfiguration.get(this@BubbleService).scaledTouchSlop
        private val longRun = Runnable {
            if (!moved) {
                longFired = true
                openApp()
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
                    handler.postDelayed(longRun, 550)
                    v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(100).start()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) {
                        moved = true
                        handler.removeCallbacks(longRun)
                    }
                    if (moved) {
                        lp.x = (startX + dx).toInt()
                        lp.y = (startY + dy).toInt()
                        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longRun)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (moved) {
                        snap()
                    } else if (!longFired && e.action == MotionEvent.ACTION_UP) {
                        onTap()
                    }
                    return true
                }
            }
            return false
        }
    }

    // ---------------- notification ----------------

    private fun buildNotification(): Notification {
        val killPi = PendingIntent.getActivity(
            this, 10, Intent(this, KillActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val hidePi = PendingIntent.getService(
            this, 11, Intent(this, BubbleService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 12, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_shield)
            .setContentTitle(getString(R.string.tb_notif_bubble_title))
            .setContentText(getString(R.string.tb_notif_bubble_text))
            .setContentIntent(openPi)
            .addAction(0, getString(R.string.tb_notif_disconnect), killPi)
            .addAction(0, getString(R.string.tb_notif_hide), hidePi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.tb_notif_bubble_title), NotificationManager.IMPORTANCE_LOW)
        )
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(2, n)
        }
    }
}
