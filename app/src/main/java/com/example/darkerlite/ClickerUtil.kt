package com.example.darkerlite

import android.app.Activity
import android.widget.Toast

object ClickerUtil {
    /** Shows / hides the floating panel. Returns false if the accessibility service is not on yet. */
    fun setPanel(a: Activity, on: Boolean): Boolean {
        if (on && ClickerService.instance == null) {
            Toast.makeText(a, R.string.cl_need_service, Toast.LENGTH_LONG).show()
            Nav.accessibility(a)
            return false
        }
        Prefs.putBool(a, Prefs.CL_PANEL, on)
        return true
    }
}
