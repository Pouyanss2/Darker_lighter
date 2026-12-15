package com.example.ss2toolbox

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/** Invisible trampoline: asks for VPN consent when needed, then disconnects and closes. */
class KillActivity : AppCompatActivity() {

    private val consent =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode == RESULT_OK) {
                Prefs.putBool(this, Prefs.CONSENTED, true)
                doKill()
            } else {
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = VpnService.prepare(this)
        if (i != null) {
            consent.launch(i)
        } else {
            Prefs.putBool(this, Prefs.CONSENTED, true)
            doKill()
        }
    }

    private fun doKill() {
        try {
            startService(Intent(this, KillVpnService::class.java))
        } catch (_: Exception) {
        }
        finish()
    }
}
