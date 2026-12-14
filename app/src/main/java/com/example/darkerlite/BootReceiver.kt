package com.example.darkerlite

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED &&
            Prefs.getBool(context, Prefs.BOOT, false) &&
            Settings.canDrawOverlays(context)
        ) {
            try {
                OverlayService.start(context)
            } catch (_: Exception) {
            }
        }
    }
}
