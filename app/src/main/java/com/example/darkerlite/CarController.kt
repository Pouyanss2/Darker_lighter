package com.example.darkerlite

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import com.example.darkerlite.databinding.ActivityMainBinding

/** Car-mode page and the Car settings category. */
class CarController(
    private val a: MainActivity,
    private val b: ActivityMainBinding
) {
    private val d = a.resources.displayMetrics.density
    private var pendingCar = false
    private val swatches = ArrayList<View>()
    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFF7FE9FF.toInt(), 0xFF8CFFC1.toInt(), 0xFFFFC95E.toInt(),
        0xFFFF8FC8.toInt(), 0xFFB79BFF.toInt(), 0xFFFF6B6B.toInt()
    )

    fun setup() {
        b.orbCar.setOnClickListener { setCar(!Prefs.getBool(a, Prefs.CAR_ON, false)) }
        b.btnCarPreview.setOnClickListener { preview() }
        buildSwatches()

        b.sliderCarHue.addOnChangeListener { _, v, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val hue = v.toInt()
            Prefs.putInt(a, Prefs.CAR_HUE, hue)
            Prefs.putInt(a, Prefs.CAR_COLOR, Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.55f, 1f)))
        }
        b.sliderCarSens.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CAR_SENS, v.toInt())
        }
        b.sliderCarCount.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CAR_COUNT, v.toInt())
        }
        b.sliderCarSize.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CAR_SIZE, v.toInt())
        }
        b.sliderCarAlpha.addOnChangeListener { _, v, fromUser ->
            if (fromUser) Prefs.putInt(a, Prefs.CAR_ALPHA, v.toInt())
        }
        b.rowCarRing.setOnClickListener { b.switchCarRing.toggle() }
        b.switchCarRing.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            Prefs.putBool(a, Prefs.CAR_RING, on)
        }
        b.rowCarInvert.setOnClickListener { b.switchCarInvert.toggle() }
        b.switchCarInvert.setOnCheckedChangeListener { _, on ->
            if (a.updating) return@setOnCheckedChangeListener
            Prefs.putBool(a, Prefs.CAR_INVERT, on)
        }
    }

    fun onResume() {
        if (Prefs.getBool(a, Prefs.CAR_ON, false) && !a.isRunning(CarModeService::class.java)) {
            Prefs.putBool(a, Prefs.CAR_ON, false)
        }
        if (pendingCar && Settings.canDrawOverlays(a)) {
            pendingCar = false
            setCar(true)
        }
    }

    private fun setCar(on: Boolean) {
        if (on) {
            if (!Settings.canDrawOverlays(a)) {
                pendingCar = true
                Toast.makeText(a, R.string.need_overlay, Toast.LENGTH_LONG).show()
                Nav.overlay(a)
                return
            }
            a.askNotificationPermission()
            Prefs.putBool(a, Prefs.CAR_ON, true)
            CarModeService.start(a)
        } else {
            Prefs.putBool(a, Prefs.CAR_ON, false)
            CarModeService.stop(a)
        }
    }

    private fun preview() {
        if (!Settings.canDrawOverlays(a)) {
            Toast.makeText(a, R.string.need_overlay, Toast.LENGTH_LONG).show()
            Nav.overlay(a)
            return
        }
        a.askNotificationPermission()
        CarModeService.demo(a)
        Toast.makeText(a, R.string.car_preview_toast, Toast.LENGTH_SHORT).show()
    }

    private fun swatchDrawable(c: Int, selected: Boolean): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(c)
            setStroke(((if (selected) 3.5f else 1f) * d).toInt(), if (selected) 0xFFFFFFFF.toInt() else 0x55FFFFFF)
        }

    private fun buildSwatches() {
        b.carSwatches.removeAllViews()
        swatches.clear()
        val size = (42 * d).toInt()
        for (c in palette) {
            val v = View(a)
            v.layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = (10 * d).toInt()
            }
            v.background = swatchDrawable(c, false)
            v.setOnClickListener { Prefs.putInt(a, Prefs.CAR_COLOR, c) }
            PressEffect.attach(v)
            b.carSwatches.addView(v)
            swatches.add(v)
        }
    }

    fun refresh() {
        val on = Prefs.getBool(a, Prefs.CAR_ON, false) && Settings.canDrawOverlays(a)
        b.orbCar.isOn = on
        b.tvCarStatus.setText(if (on) R.string.car_status_on else R.string.car_status_off)
        b.tvCarSub.setText(if (on) R.string.car_sub_on else R.string.car_sub_off)

        val color = Prefs.getInt(a, Prefs.CAR_COLOR, 0xFFFFFFFF.toInt())
        for (i in swatches.indices) swatches[i].background = swatchDrawable(palette[i], palette[i] == color)

        fun setS(s: com.google.android.material.slider.Slider, v: Int) {
            val f = v.toFloat()
            if (s.value != f) s.value = f
        }
        val hue = Prefs.getInt(a, Prefs.CAR_HUE, 200).coerceIn(0, 360)
        val sens = Prefs.getInt(a, Prefs.CAR_SENS, 5).coerceIn(1, 10)
        val count = Prefs.getInt(a, Prefs.CAR_COUNT, 32).coerceIn(8, 60)
        val size = Prefs.getInt(a, Prefs.CAR_SIZE, 6).coerceIn(3, 14)
        val alpha = Prefs.getInt(a, Prefs.CAR_ALPHA, 55).coerceIn(20, 90)
        setS(b.sliderCarHue, hue)
        setS(b.sliderCarSens, sens)
        setS(b.sliderCarCount, count)
        setS(b.sliderCarSize, size)
        setS(b.sliderCarAlpha, alpha)
        b.tvCarHue.text = a.getString(R.string.car_hue_label, hue)
        b.tvCarSens.text = a.getString(R.string.car_sens_label, sens)
        b.tvCarCount.text = a.getString(R.string.car_count_label, count)
        b.tvCarSize.text = a.getString(R.string.car_size_label, size)
        b.tvCarAlpha.text = a.getString(R.string.alpha_label, alpha)
        b.switchCarRing.isChecked = Prefs.getBool(a, Prefs.CAR_RING, false)
        b.switchCarInvert.isChecked = Prefs.getBool(a, Prefs.CAR_INVERT, false)
    }
}
