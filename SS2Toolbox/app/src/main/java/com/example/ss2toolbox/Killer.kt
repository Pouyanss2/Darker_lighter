package com.example.ss2toolbox

import android.content.Context
import android.content.Intent

object Killer {
    /** Disconnects whatever VPN is running by taking over the single VPN slot. */
    fun kill(ctx: Context) {
        if (Prefs.getBool(ctx, Prefs.CONSENTED, false)) {
            try {
                ctx.startService(Intent(ctx, KillVpnService::class.java))
                return
            } catch (_: Exception) {
            }
        }
        try {
            ctx.startActivity(Intent(ctx, KillActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
}
