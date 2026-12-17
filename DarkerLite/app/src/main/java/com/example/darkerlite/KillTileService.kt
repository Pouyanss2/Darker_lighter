package com.example.darkerlite

import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Control Center / Quick Settings button: tap to disconnect the VPN instantly. */
class KillTileService : TileService() {

    private var cb: ConnectivityManager.NetworkCallback? = null

    override fun onStartListening() {
        refresh(VpnMonitor.isActive(this))
        cb = VpnMonitor.register(this) { refresh(it) }
    }

    override fun onStopListening() {
        VpnMonitor.unregister(this, cb)
        cb = null
    }

    override fun onClick() {
        if (VpnMonitor.isActive(this)) {
            launch(Intent(this, KillActivity::class.java))
        } else {
            val fav = Prefs.getString(this, Prefs.FAV)
            val i = fav?.let { packageManager.getLaunchIntentForPackage(it) }
                ?: Intent(this, MainActivity::class.java)
            launch(i)
        }
    }

    private fun launch(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(i)
            }
        } catch (_: Exception) {
        }
    }

    private fun refresh(active: Boolean) {
        val t = qsTile ?: return
        t.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) {
            t.subtitle = getString(if (active) R.string.tb_tile_on else R.string.tb_tile_off)
        }
        t.updateTile()
    }
}
