package com.example.darkerlite

import android.content.Intent
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * Only one VPN can exist at a time. Opening our own empty VPN for a moment makes the system
 * drop the other one; closing ours right after leaves the device with no VPN at all.
 */
class KillVpnService : VpnService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val wasActive = VpnMonitor.isActive(this)
        try {
            val pfd = Builder()
                .setSession("SS2 Toolbox")
                .addAddress("10.255.255.2", 32)
                .establish()
            if (pfd == null) {
                Prefs.putBool(this, Prefs.CONSENTED, false)
                try {
                    startActivity(Intent(this, KillActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
                stopSelf()
            } else {
                Prefs.putBool(this, Prefs.CONSENTED, true)
                if (wasActive) {
                    Prefs.putInt(this, Prefs.KILLS, Prefs.getInt(this, Prefs.KILLS, 0) + 1)
                    buzz()
                    Sfx.play(this, Sfx.DONE)
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    try { pfd.close() } catch (_: Exception) {}
                    stopSelf()
                }, 400)
            }
        } catch (e: Exception) {
            Prefs.putBool(this, Prefs.CONSENTED, false)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun buzz() {
        try {
            val v = getSystemService(Vibrator::class.java)
            v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }
}
