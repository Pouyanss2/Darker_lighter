package com.example.darkerlite

import android.provider.Settings

/** Control Center button for car mode. */
class CarTileService : BaseTile() {
    override fun isOn() = Prefs.getBool(this, Prefs.CAR_ON, false)

    override fun toggle(): Boolean? {
        if (!Settings.canDrawOverlays(this)) return null
        val on = Prefs.getBool(this, Prefs.CAR_ON, false)
        if (on) {
            Prefs.putBool(this, Prefs.CAR_ON, false)
            CarModeService.stop(this)
            return false
        }
        Prefs.putBool(this, Prefs.CAR_ON, true)
        CarModeService.start(this)
        return true
    }
}
