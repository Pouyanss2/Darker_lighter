package com.example.darkerlite

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Opens the exact system page for each permission; falls back to the app info page. */
object Nav {
    private fun tryStart(c: Context, vararg intents: Intent): Boolean {
        for (i in intents) {
            try {
                if (c !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(i)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    private fun appDetails(c: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))

    fun overlay(c: Context) = tryStart(
        c,
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}")),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
        appDetails(c)
    )

    fun miuiPermissions(c: Context) = tryStart(
        c,
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", c.packageName),
        Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", c.packageName),
        appDetails(c)
    )

    fun autostart(c: Context) = tryStart(
        c,
        Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        ),
        appDetails(c)
    )

    fun battery(c: Context) = tryStart(
        c,
        Intent().setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            .putExtra("package_name", c.packageName)
            .putExtra("package_label", c.getString(R.string.app_name)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATIONS_SETTINGS),
        appDetails(c)
    )
}
