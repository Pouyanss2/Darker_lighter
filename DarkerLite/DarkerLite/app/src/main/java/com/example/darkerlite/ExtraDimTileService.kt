package com.example.darkerlite

/** System Extra Dim. Needs the one-time ADB permission. */
class ExtraDimTileService : BaseTile() {
    override fun isOn() = SystemSettings.isExtraDim(this)

    override fun subtitle(): String = Prefs.getInt(this, Prefs.EXTRA, 50).toString() + "%"

    override fun toggle(): Boolean? {
        if (!SystemSettings.canWrite(this)) return null
        val n = !SystemSettings.isExtraDim(this)
        SystemSettings.setExtraDim(this, n, Prefs.getInt(this, Prefs.EXTRA, 50))
        return n
    }
}
