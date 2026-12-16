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
import android.graphics.PixelFormat
import android.graphics.Point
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
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Car mode for passengers: shows moving dots on the screen edges that follow the car's real
 * acceleration, which helps some people with motion sickness. Needs only the overlay permission.
 */
class CarModeService : Service(), SensorEventListener, SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        const val ACTION_STOP = "com.example.darkerlite.CAR_STOP"
        const val ACTION_DEMO = "com.example.darkerlite.CAR_DEMO"
        private const val CHANNEL = "car"

        fun start(c: Context) =
            ContextCompat.startForegroundService(c, Intent(c, CarModeService::class.java))

        fun demo(c: Context) =
            ContextCompat.startForegroundService(
                c, Intent(c, CarModeService::class.java).setAction(ACTION_DEMO)
            )

        fun stop(c: Context) {
            c.stopService(Intent(c, CarModeService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private var view: CarCuesView? = null
    private var sm: SensorManager? = null
    private val g = FloatArray(3)
    private var haveG = false
    private var aF = 0f
    private var aR = 0f
    private var ready = false
    private var demo = false
    private var demoT = 0f
    private val handler = Handler(Looper.getMainLooper())

    private val demoTick = object : Runnable {
        override fun run() {
            demoT += 0.016f
            view?.setAccel(3.2f * sin(demoT * 0.9f), 2.6f * sin(demoT * 0.6f + 1f))
            if (demoT > 12f) endDemo() else handler.postDelayed(this, 16)
        }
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
        applyStyle()
        registerSensors()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
        ready = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ready) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_STOP -> {
                Prefs.putBool(this, Prefs.CAR_ON, false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_DEMO -> startDemo()
            else -> {
                if (!Prefs.getBool(this, Prefs.CAR_ON, false)) Sfx.play(this, Sfx.CAR)
                Prefs.putBool(this, Prefs.CAR_ON, true)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(demoTick)
        try { sm?.unregisterListener(this) } catch (_: Exception) {}
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this)
        view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        view = null
        if (ready && !demo && Prefs.getBool(this, Prefs.CAR_ON, false).not()) Sfx.play(this, Sfx.OFF)
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (key != null && key.startsWith("car_")) applyStyle()
    }

    // ---------------- demo ----------------

    private fun startDemo() {
        demo = true
        demoT = 0f
        try { sm?.unregisterListener(this) } catch (_: Exception) {}
        handler.removeCallbacks(demoTick)
        handler.post(demoTick)
    }

    private fun endDemo() {
        demo = false
        handler.removeCallbacks(demoTick)
        if (Prefs.getBool(this, Prefs.CAR_ON, false)) {
            registerSensors()
        } else {
            stopSelf()
        }
    }

    // ---------------- overlay ----------------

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
        val v = CarCuesView(this)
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
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            lp.fitInsetsTypes = 0
        }
        wm.addView(v, lp)
        view = v
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val v = view ?: return
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        val (w, h) = screenSize()
        lp.width = w
        lp.height = h
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    private fun applyStyle() {
        view?.setStyle(
            Prefs.getInt(this, Prefs.CAR_COLOR, 0xFFFFFFFF.toInt()),
            Prefs.getInt(this, Prefs.CAR_COUNT, 32),
            Prefs.getInt(this, Prefs.CAR_SIZE, 6),
            Prefs.getInt(this, Prefs.CAR_ALPHA, 55),
            Prefs.getInt(this, Prefs.CAR_SENS, 5),
            Prefs.getBool(this, Prefs.CAR_RING, false),
            Prefs.getBool(this, Prefs.CAR_INVERT, false)
        )
    }

    // ---------------- sensors ----------------

    private fun registerSensors() {
        try {
            val m = sm ?: (getSystemService(SENSOR_SERVICE) as SensorManager).also { sm = it }
            m.unregisterListener(this)
            haveG = false
            val lin = m.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            val gr = m.getDefaultSensor(Sensor.TYPE_GRAVITY)
            if (lin != null && gr != null) {
                m.registerListener(this, gr, SensorManager.SENSOR_DELAY_GAME)
                m.registerListener(this, lin, SensorManager.SENSOR_DELAY_GAME)
            } else {
                val acc = m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (acc != null) m.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
            }
        } catch (_: Exception) {
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (demo) return
        when (e.sensor.type) {
            Sensor.TYPE_GRAVITY -> {
                g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2]
                haveG = true
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                if (haveG) compute(e.values[0], e.values[1], e.values[2])
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (!haveG) {
                    g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2]
                    haveG = true
                } else {
                    val k = 0.98f
                    g[0] = g[0] * k + e.values[0] * (1f - k)
                    g[1] = g[1] * k + e.values[1] * (1f - k)
                    g[2] = g[2] * k + e.values[2] * (1f - k)
                }
                compute(e.values[0] - g[0], e.values[1] - g[1], e.values[2] - g[2])
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    /** Turns device-frame acceleration into car-frame (forward / right), assuming the user faces forward. */
    private fun compute(lx: Float, ly: Float, lz: Float) {
        val gn = sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2])
        if (gn < 1f) return
        val ux = g[0] / gn
        val uy = g[1] / gn
        val uz = g[2] / gn

        // forward = the direction "into the screen", flattened to the horizontal plane
        var fx = uz * ux
        var fy = uz * uy
        var fz = -1f + uz * uz
        var fn = sqrt(fx * fx + fy * fy + fz * fz)
        if (fn < 0.2f) {
            // phone lying flat: use the top edge of the phone instead
            fx = -uy * ux
            fy = 1f - uy * uy
            fz = -uy * uz
            fn = sqrt(fx * fx + fy * fy + fz * fz)
            if (fn < 0.05f) return
        }
        fx /= fn; fy /= fn; fz /= fn

        // right = forward x up
        val rx = fy * uz - fz * uy
        val ry = fz * ux - fx * uz
        val rz = fx * uy - fy * ux

        val fwd = lx * fx + ly * fy + lz * fz
        val right = lx * rx + ly * ry + lz * rz

        // gentle low-pass (about 0.6 Hz) so road bumps and vibration are ignored
        aF = aF * 0.93f + fwd * 0.07f
        aR = aR * 0.93f + right * 0.07f
        view?.setAccel(aF, aR)
    }

    // ---------------- notification ----------------

    private fun buildNotification(): Notification {
        val stopPi = PendingIntent.getService(
            this, 30, Intent(this, CarModeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 31, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.car_notif_title))
            .setContentText(getString(R.string.car_notif_text))
            .setContentIntent(openPi)
            .addAction(0, getString(R.string.car_notif_stop), stopPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.car_notif_title), NotificationManager.IMPORTANCE_LOW)
        )
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(5, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(5, n)
        }
    }
}
