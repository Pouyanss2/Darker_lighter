package com.example.darkerlite

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class DarkTileService : TileService() {

    override fun onStartListening() = refresh(null)

    override fun onClick() {
        var newState: Boolean? = null
        if (SystemSettings.canWrite(this)) {
            newState = !SystemSettings.isInversion(this)
            SystemSettings.setInversion(this, newState)
        } else if (Settings.canDrawOverlays(this)) {
            val on = Prefs.getBool(this, Prefs.OVERLAY_ON, false)
            if (on) OverlayService.stop(this) else OverlayService.start(this)
            newState = !on
        } else {
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    startActivityAndCollapse(
                        PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(i)
                }
            } catch (_: Exception) {}
        }
        refresh(newState)
    }

    private fun refresh(forced: Boolean?) {
        val t = qsTile ?: return
        val on = forced ?: (SystemSettings.isInversion(this) || Prefs.getBool(this, Prefs.OVERLAY_ON, false))
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }
}
