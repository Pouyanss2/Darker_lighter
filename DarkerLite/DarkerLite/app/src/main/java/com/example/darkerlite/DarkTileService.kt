package com.example.darkerlite

import android.provider.Settings

/** Quick "dark" tile: real invert if ADB permission exists, otherwise the overlay. */
class DarkTileService : BaseTile() {
    override fun isOn() = SystemSettings.isInversion(this) || Prefs.getBool(this, Prefs.OVERLAY_ON, false)

    override fun toggle(): Boolean? {
        if (SystemSettings.canWrite(this)) {
            val n = !SystemSettings.isInversion(this)
            SystemSettings.setInversion(this, n)
            return n
        }
        if (Settings.canDrawOverlays(this)) {
            val on = Prefs.getBool(this, Prefs.OVERLAY_ON, false)
            if (on) OverlayService.stop(this) else OverlayService.start(this)
            return !on
        }
        return null
    }
}
