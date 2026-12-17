package com.example.darkerlite

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    // Darker
    const val DIM = "dim"
    const val WARM = "warm"
    const val OVERLAY_ON = "overlay_on"
    const val RED = "red"
    const val TIMER = "timer"
    const val BOOT = "boot"
    // look & feel
    const val THEME = "theme"
    const val PATTERN = "pattern"
    const val SOUND = "sound"
    // toolbox
    const val CONSENTED = "consented"
    const val KILLS = "kills"
    const val FAV = "fav_vpn"
    const val BUBBLE_ON = "bubble_on"
    const val ONLY_ACTIVE = "only_active"
    const val B_SIZE = "b_size"
    const val B_ALPHA = "b_alpha"
    const val B_X = "b_x"
    const val B_Y = "b_y"
    const val GUARD_ON = "guard_on"
    const val GUARDED = "guarded"
    // car mode
    const val CAR_ON = "car_on"
    const val CAR_COLOR = "car_color"
    const val CAR_HUE = "car_hue"
    const val CAR_COUNT = "car_count"
    const val CAR_SIZE = "car_size"
    const val CAR_ALPHA = "car_alpha"
    const val CAR_SENS = "car_sens"
    const val CAR_RING = "car_ring"
    const val CAR_INVERT = "car_invert"

    fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("darker_lite", Context.MODE_PRIVATE)

    fun getInt(c: Context, k: String, def: Int) = sp(c).getInt(k, def)
    fun putInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun getBool(c: Context, k: String, def: Boolean) = sp(c).getBoolean(k, def)
    fun putBool(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean(k, v).apply()
    fun getString(c: Context, k: String): String? = sp(c).getString(k, null)
    fun putString(c: Context, k: String, v: String?) = sp(c).edit().putString(k, v).apply()
    fun getSet(c: Context, k: String): Set<String> = HashSet(sp(c).getStringSet(k, emptySet()) ?: emptySet())
    fun putSet(c: Context, k: String, v: Set<String>) = sp(c).edit().putStringSet(k, HashSet(v)).apply()
}
