package com.example.darkerlite

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/** Real system-wide dark mode (color inversion) and Extra Dim.
 *  Needs WRITE_SECURE_SETTINGS, granted once through ADB. */
object SystemSettings {
    private const val INVERSION = "accessibility_display_inversion_enabled"
    private const val EXTRA_ON = "reduce_bright_colors_activated"
    private const val EXTRA_LEVEL = "reduce_bright_colors_level"

    fun adbCommand(c: Context) =
        "adb shell pm grant ${c.packageName} android.permission.WRITE_SECURE_SETTINGS"

    fun canWrite(c: Context) =
        c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun isInversion(c: Context) =
        Settings.Secure.getInt(c.contentResolver, INVERSION, 0) == 1

    fun isExtraDim(c: Context) =
        Settings.Secure.getInt(c.contentResolver, EXTRA_ON, 0) == 1

    fun setInversion(c: Context, on: Boolean): Boolean = try {
        Settings.Secure.putInt(c.contentResolver, INVERSION, if (on) 1 else 0)
    } catch (e: Exception) { false }

    fun setExtraDim(c: Context, on: Boolean, level: Int): Boolean = try {
        Settings.Secure.putInt(c.contentResolver, EXTRA_LEVEL, level.coerceIn(0, 100))
        Settings.Secure.putInt(c.contentResolver, EXTRA_ON, if (on) 1 else 0)
    } catch (e: Exception) { false }
}
