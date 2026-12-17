package com.example.darkerlite

import android.provider.Settings

/** Turns the dimming bar (overlay) on/off from Control Center. */
class DimTileService : BaseTile() {
    override fun isOn() = Prefs.getBool(this, Prefs.OVERLAY_ON, false)

    override fun subtitle(): String = Prefs.getInt(this, Prefs.DIM, 30).toString() + "%"

    override fun toggle(): Boolean? {
        if (!Settings.canDrawOverlays(this)) return null
        val on = Prefs.getBool(this, Prefs.OVERLAY_ON, false)
        if (on) {
            Prefs.putBool(this, Prefs.OVERLAY_ON, false)
            OverlayService.stop(this)
            return false
        }
        if (Prefs.getInt(this, Prefs.DIM, 30) == 0) Prefs.putInt(this, Prefs.DIM, 30)
        Prefs.putBool(this, Prefs.OVERLAY_ON, true)
        OverlayService.start(this)
        return true
    }
}
