package com.example.darkerlite

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!Prefs.getBool(context, Prefs.BOOT, false)) return
        try {
            val canDraw = Settings.canDrawOverlays(context)
            if (canDraw && Prefs.getBool(context, Prefs.OVERLAY_ON, false)) OverlayService.start(context)
            if (canDraw && Prefs.getBool(context, Prefs.BUBBLE_ON, false)) BubbleService.start(context)
            if (Prefs.getBool(context, Prefs.GUARD_ON, false) && Nav.hasUsageAccess(context)) GuardService.start(context)
        } catch (_: Exception) {
        }
    }
}
