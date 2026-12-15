package com.example.darkerlite

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.darkerlite.databinding.ActivitySetupBinding
import com.google.android.material.button.MaterialButton

/** Explains and helps with WRITE_SECURE_SETTINGS (only ADB or root can grant it). */
class SetupActivity : AppCompatActivity() {

    private lateinit var b: ActivitySetupBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySetupBinding.inflate(layoutInflater)
        setContentView(b.root)

        ViewCompat.setOnApplyWindowInsetsListener(b.setupRoot) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        b.btnRoot.setOnClickListener { grantWithRoot() }
        b.btnAbout.setOnClickListener { Nav.aboutPhone(this) }
        b.btnDevOptions.setOnClickListener { Nav.devOptions(this) }
        b.btnGetTermux.setOnClickListener { Nav.openUrl(this, "https://f-droid.org/packages/com.termux/") }
        b.btnBack.setOnClickListener { finish() }

        val pkg = packageName
        addCommands(
            b.listTermux,
            listOf(
                "pkg update -y && pkg install -y android-tools",
                "adb pair localhost:PORT CODE",
                "adb connect localhost:PORT",
                "adb shell pm grant $pkg android.permission.WRITE_SECURE_SETTINGS"
            )
        )
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun grantWithRoot() {
        b.btnRoot.isEnabled = false
        Thread {
            val ok = try {
                val p = Runtime.getRuntime().exec(
                    arrayOf("su", "-c", "pm grant $packageName android.permission.WRITE_SECURE_SETTINGS")
                )
                p.waitFor() == 0
            } catch (e: Throwable) {
                false
            }
            runOnUiThread {
                Toast.makeText(this, if (ok) R.string.root_ok else R.string.root_fail, Toast.LENGTH_LONG).show()
                b.btnRoot.isEnabled = true
                refresh()
            }
        }.start()
    }

    private fun refresh() {
        val ok = SystemSettings.canWrite(this)
        b.tvSetupStatus.setText(if (ok) R.string.setup_done_title else R.string.setup_todo_title)
        b.tvSetupSub.setText(if (ok) R.string.setup_done_sub else R.string.setup_todo_sub)
        b.cardSetupStatus.setCardBackgroundColor(if (ok) 0xD9143B27.toInt() else 0xD9212429.toInt())
        b.cardSetupStatus.strokeColor = if (ok) 0xFF3FB67A.toInt() else 0x26FFFFFF
    }

    private fun addCommands(container: ViewGroup, cmds: List<String>) {
        container.removeAllViews()
        for (cmd in cmds) {
            val row = LayoutInflater.from(this).inflate(R.layout.item_command, container, false)
            row.findViewById<TextView>(R.id.tvCmd).text = cmd
            row.findViewById<MaterialButton>(R.id.btnCopyCmd).setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("cmd", cmd))
                Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
            }
            container.addView(row)
        }
    }
}
