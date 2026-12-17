package com.example.darkerlite

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Shared logic for all Control Center / Quick Settings tiles. */
abstract class BaseTile : TileService() {

    protected abstract fun isOn(): Boolean

    /** Returns the new state, or null if the action could not run (the app is opened instead). */
    protected abstract fun toggle(): Boolean?

    protected open fun subtitle(): String? = null

    override fun onStartListening() = refresh(null)

    override fun onClick() {
        val result = try { toggle() } catch (e: Exception) { null }
        if (result == null) openApp()
        refresh(result)
    }

    protected fun refresh(forced: Boolean?) {
        val t = qsTile ?: return
        val on = forced ?: isOn()
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = subtitle()
        t.updateTile()
    }

    private fun openApp() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
}
