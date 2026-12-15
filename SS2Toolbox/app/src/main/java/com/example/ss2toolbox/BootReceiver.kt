package com.example.ss2toolbox

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!Prefs.getBool(context, Prefs.BOOT, false)) return
        try {
            if (Prefs.getBool(context, Prefs.BUBBLE_ON, false) && Settings.canDrawOverlays(context)) {
                BubbleService.start(context)
            }
            if (Prefs.getBool(context, Prefs.GUARD_ON, false) && Nav.hasUsageAccess(context)) {
                GuardService.start(context)
            }
        } catch (_: Exception) {
        }
    }
}
