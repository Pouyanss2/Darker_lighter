package com.example.darkerlite

/** Control Center button: show / hide the auto clicker panel. */
class ClickerTileService : BaseTile() {
    override fun isOn() = ClickerService.instance != null && Prefs.getBool(this, Prefs.CL_PANEL, false)

    override fun toggle(): Boolean? {
        if (ClickerService.instance == null) return null
        val n = !Prefs.getBool(this, Prefs.CL_PANEL, false)
        Prefs.putBool(this, Prefs.CL_PANEL, n)
        return n
    }
}
