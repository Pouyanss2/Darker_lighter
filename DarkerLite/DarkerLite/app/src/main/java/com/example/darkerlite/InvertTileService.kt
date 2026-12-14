package com.example.darkerlite

/** True dark mode (color inversion). Needs the one-time ADB permission. */
class InvertTileService : BaseTile() {
    override fun isOn() = SystemSettings.isInversion(this)

    override fun toggle(): Boolean? {
        if (!SystemSettings.canWrite(this)) return null
        val n = !SystemSettings.isInversion(this)
        SystemSettings.setInversion(this, n)
        return n
    }
}
