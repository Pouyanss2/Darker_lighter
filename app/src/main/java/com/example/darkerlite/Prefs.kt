package com.example.darkerlite

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val DIM = "dim"
    const val WARM = "warm"
    const val EXTRA = "extra"
    const val OVERLAY_ON = "overlay_on"
    const val RED = "red"
    const val TIMER = "timer"
    const val BOOT = "boot"
    const val DUST = "dust"
    const val AUTO = "auto"

    fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("darker_lite", Context.MODE_PRIVATE)

    fun getInt(c: Context, k: String, def: Int) = sp(c).getInt(k, def)
    fun putInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun getBool(c: Context, k: String, def: Boolean) = sp(c).getBoolean(k, def)
    fun putBool(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean(k, v).apply()
}
