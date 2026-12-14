package com.example.darkerlite

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/** Real system-wide dark mode (color inversion) and Extra Dim.
 *  Writing needs WRITE_SECURE_SETTINGS (granted once through ADB).
 *  Reading hidden keys is blocked on Android 12+, so state is also kept in app prefs. */
object SystemSettings {
    private const val INVERSION = "accessibility_display_inversion_enabled"
    private const val EXTRA_ON = "reduce_bright_colors_activated"
    private const val EXTRA_LEVEL = "reduce_bright_colors_level"
    private const val PREF_INVERSION = "inversion_state"
    private const val PREF_EXTRA = "extra_state"

    fun adbCommand(c: Context) =
        "adb shell pm grant ${c.packageName} android.permission.WRITE_SECURE_SETTINGS"

    fun canWrite(c: Context) =
        c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun isInversion(c: Context): Boolean = try {
        Settings.Secure.getInt(c.contentResolver, INVERSION, 0) == 1
    } catch (e: Exception) {
        Prefs.getBool(c, PREF_INVERSION, false)
    }

    fun isExtraDim(c: Context): Boolean = try {
        Settings.Secure.getInt(c.contentResolver, EXTRA_ON, 0) == 1
    } catch (e: Exception) {
        Prefs.getBool(c, PREF_EXTRA, false)
    }

    fun setInversion(c: Context, on: Boolean): Boolean = try {
        val ok = Settings.Secure.putInt(c.contentResolver, INVERSION, if (on) 1 else 0)
        if (ok) Prefs.putBool(c, PREF_INVERSION, on)
        ok
    } catch (e: Exception) { false }

    fun setExtraDim(c: Context, on: Boolean, level: Int): Boolean = try {
        Settings.Secure.putInt(c.contentResolver, EXTRA_LEVEL, level.coerceIn(0, 100))
        val ok = Settings.Secure.putInt(c.contentResolver, EXTRA_ON, if (on) 1 else 0)
        if (ok) Prefs.putBool(c, PREF_EXTRA, on)
        ok
    } catch (e: Exception) { false }
}
