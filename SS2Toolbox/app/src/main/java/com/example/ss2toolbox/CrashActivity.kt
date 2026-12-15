package com.example.ss2toolbox

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra("trace") ?: "No details"
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 4, pad, pad * 2)
        }
        val title = TextView(this).apply { text = "The app crashed / برنامه کرش کرد"; textSize = 20f }
        val tv = TextView(this).apply {
            text = trace; textSize = 11f; typeface = Typeface.MONOSPACE
            setTextIsSelectable(true); layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val sv = ScrollView(this).apply { addView(tv) }
        val copy = Button(this).apply {
            text = "Copy error / کپی خطا"
            setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("crash", trace))
            }
        }
        val close = Button(this).apply {
            text = "Close / بستن"
            setOnClickListener { finishAndRemoveTask() }
        }
        root.addView(title)
        root.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(copy)
        root.addView(close)
        setContentView(root)
    }
}
