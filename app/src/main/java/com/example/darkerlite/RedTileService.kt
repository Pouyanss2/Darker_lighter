package com.example.darkerlite

import android.provider.Settings

/** Red night mode (tints the dimming bar red). */
class RedTileService : BaseTile() {
    override fun isOn() = Prefs.getBool(this, Prefs.RED, false)

    override fun toggle(): Boolean? {
        val n = !Prefs.getBool(this, Prefs.RED, false)
        Prefs.putBool(this, Prefs.RED, n)
        if (n && Settings.canDrawOverlays(this) && !Prefs.getBool(this, Prefs.OVERLAY_ON, false)) {
            if (Prefs.getInt(this, Prefs.DIM, 30) == 0) Prefs.putInt(this, Prefs.DIM, 30)
            Prefs.putBool(this, Prefs.OVERLAY_ON, true)
            OverlayService.start(this)
        }
        return n
    }
}
