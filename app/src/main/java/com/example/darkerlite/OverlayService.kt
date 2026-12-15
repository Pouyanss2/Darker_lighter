package com.example.darkerlite

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Point
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max

class OverlayService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        const val ACTION_STOP = "com.example.darkerlite.STOP"
        const val ACTION_UP = "com.example.darkerlite.UP"
        const val ACTION_DOWN = "com.example.darkerlite.DOWN"
        private const val CHANNEL = "dim"

        fun start(c: Context) =
            ContextCompat.startForegroundService(c, Intent(c, OverlayService::class.java))

        fun stop(c: Context) {
            c.stopService(Intent(c, OverlayService::class.java))
        }
    }

    private var overlay: View? = null
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val timerStop = Runnable { stopSelf() }

    // light sensor (smart brightness)
    private var sensorManager: SensorManager? = null
    private var autoFactor = 1f
    private var smoothedLux = -1f
    private val lightListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val lux = event.values[0]
            smoothedLux = if (smoothedLux < 0f) lux else smoothedLux * 0.8f + lux * 0.2f
            val l = ln(max(smoothedLux, 1f))
            val hi = ln(200f)
            val lo = ln(5f)
            val f = ((hi - l) / (hi - lo)).coerceIn(0.15f, 1f)
            if (abs(f - autoFactor) > 0.02f) {
                autoFactor = f
                updateColor()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        goForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        addOverlay()
        scheduleTimer()
        applyAutoMode()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
        Prefs.putBool(this, Prefs.OVERLAY_ON, true)
        DarkWidget.updateAll(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UP -> bump(5)
            ACTION_DOWN -> bump(-5)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(timerStop)
        try { sensorManager?.unregisterListener(lightListener) } catch (_: Exception) {}
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this)
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null
        Prefs.putBool(this, Prefs.OVERLAY_ON, false)
        DarkWidget.updateAll(this)
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        when (key) {
            Prefs.DIM -> {
                updateColor()
                updateNotification()
                DarkWidget.updateAll(this)
            }
            Prefs.WARM, Prefs.RED -> updateColor()
            Prefs.TIMER -> scheduleTimer()
            Prefs.AUTO -> applyAutoMode()
        }
    }

    private fun bump(delta: Int) {
        val v = (Prefs.getInt(this, Prefs.DIM, 30) + delta).coerceIn(0, 100)
        Prefs.putInt(this, Prefs.DIM, v)
    }

    private fun applyAutoMode() {
        try {
            val sm = sensorManager ?: (getSystemService(SENSOR_SERVICE) as SensorManager).also { sensorManager = it }
            sm.unregisterListener(lightListener)
            autoFactor = 1f
            smoothedLux = -1f
            if (Prefs.getBool(this, Prefs.AUTO, false)) {
                val s = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
                if (s != null) sm.registerListener(lightListener, s, SensorManager.SENSOR_DELAY_NORMAL)
            }
        } catch (_: Exception) {
        }
        updateColor()
    }

    private fun scheduleTimer() {
        handler.removeCallbacks(timerStop)
        val minutes = Prefs.getInt(this, Prefs.TIMER, 0)
        if (minutes > 0) handler.postDelayed(timerStop, minutes * 60_000L)
    }

    @Suppress("DEPRECATION")
    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.maximumWindowMetrics.bounds
            Pair(bounds.width(), bounds.height())
        } else {
            val p = Point()
            wm.defaultDisplay.getRealSize(p)
            Pair(p.x, p.y)
        }
    }

    private fun addOverlay() {
        val v = View(this)
        val (w, h) = screenSize()
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = 0
        lp.y = 0
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            lp.fitInsetsTypes = 0
        }
        wm.addView(v, lp)
        overlay = v
        updateColor()
    }

    private fun resizeOverlay() {
        val v = overlay ?: return
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        val (w, h) = screenSize()
        lp.width = w
        lp.height = h
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        resizeOverlay()
    }

    private fun updateColor() {
        val base = Prefs.getInt(this, Prefs.DIM, 30).coerceIn(0, 100)
        val dim = (base * autoFactor).toInt().coerceIn(0, 100)
        val warm = Prefs.getInt(this, Prefs.WARM, 0).coerceIn(0, 100)
        val red = Prefs.getBool(this, Prefs.RED, false)
        val dimColor = Color.argb(dim * 255 / 100, 0, 0, 0)
        val tintColor = if (red) {
            Color.argb((110 + warm).coerceAtMost(255), 255, 20, 0)
        } else {
            Color.argb(warm * 127 / 100, 255, 140, 30)
        }
        overlay?.background = LayerDrawable(arrayOf(ColorDrawable(tintColor), ColorDrawable(dimColor)))
    }

    // ---------------- notification with controls ----------------

    private fun svc(action: String, code: Int): PendingIntent =
        PendingIntent.getService(
            this, code,
            Intent(this, OverlayService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun buildNotification(): Notification {
        val dim = Prefs.getInt(this, Prefs.DIM, 30)
        val openPi = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text, dim))
            .setContentIntent(openPi)
            .addAction(0, getString(R.string.notif_down), svc(ACTION_DOWN, 2))
            .addAction(0, getString(R.string.notif_up), svc(ACTION_UP, 3))
            .addAction(0, getString(R.string.notif_stop), svc(ACTION_STOP, 0))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification() {
        try {
            getSystemService(NotificationManager::class.java).notify(1, buildNotification())
        } catch (_: Exception) {
        }
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_title), NotificationManager.IMPORTANCE_LOW)
        )
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }
}
