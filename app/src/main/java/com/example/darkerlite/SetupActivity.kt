package com.example.darkerlite

import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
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
import rikka.shizuku.Shizuku

/** Grants WRITE_SECURE_SETTINGS without a computer: one tap via Shizuku, or manual steps. */
class SetupActivity : AppCompatActivity() {

    private lateinit var b: ActivitySetupBinding

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { refresh() }
    }

    companion object {
        private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    }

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

        try { Shizuku.addRequestPermissionResultListener(permListener) } catch (_: Throwable) {}

        b.btnShizuku.setOnClickListener { onShizukuClick() }
        b.btnAbout.setOnClickListener { Nav.aboutPhone(this) }
        b.btnDevOptions.setOnClickListener { Nav.devOptions(this) }
        b.btnGetShizuku.setOnClickListener { Nav.openUrl(this, "https://shizuku.rikka.app/download/") }
        b.btnGetAshell.setOnClickListener { Nav.openUrl(this, "https://github.com/DP-Hridayan/aShellYou") }
        b.btnGetTermux.setOnClickListener { Nav.openUrl(this, "https://f-droid.org/packages/com.termux/") }
        b.btnBack.setOnClickListener { finish() }

        val pkg = packageName
        addCommands(
            b.listShizuku,
            listOf("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
        )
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

    override fun onDestroy() {
        try { Shizuku.removeRequestPermissionResultListener(permListener) } catch (_: Throwable) {}
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    // ---------------- Shizuku ----------------

    @Suppress("DEPRECATION")
    private fun installed(): Boolean = try {
        packageManager.getPackageInfo(SHIZUKU_PKG, 0)
        true
    } catch (e: Exception) {
        false
    }

    private fun running(): Boolean = try { Shizuku.pingBinder() } catch (e: Throwable) { false }

    private fun hasShizukuPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) {
        false
    }

    /** 0 not installed, 1 not running, 2 needs permission, 3 ready, 4 done */
    private fun state(): Int = when {
        SystemSettings.canWrite(this) -> 4
        running() -> if (hasShizukuPermission()) 3 else 2
        installed() -> 1
        else -> 0
    }

    private fun onShizukuClick() {
        when (state()) {
            0 -> Nav.openUrl(this, "https://shizuku.rikka.app/download/")
            1 -> {
                val i = packageManager.getLaunchIntentForPackage(SHIZUKU_PKG)
                if (i != null) {
                    try { startActivity(i) } catch (_: Exception) {}
                }
            }
            2 -> try { Shizuku.requestPermission(100) } catch (_: Throwable) {}
            3 -> grantNow()
        }
    }

    private fun grantNow() {
        b.btnShizuku.isEnabled = false
        Thread {
            val ok = try {
                val m = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                m.isAccessible = true
                val p = m.invoke(
                    null,
                    arrayOf("pm", "grant", packageName, "android.permission.WRITE_SECURE_SETTINGS"),
                    null,
                    null
                ) as Process
                p.waitFor() == 0
            } catch (e: Throwable) {
                false
            }
            runOnUiThread {
                Toast.makeText(this, if (ok) R.string.sz_ok else R.string.sz_fail, Toast.LENGTH_LONG).show()
                refresh()
            }
        }.start()
    }

    private fun refresh() {
        val st = state()
        val stateRes = intArrayOf(
            R.string.sz_state_0, R.string.sz_state_1, R.string.sz_state_2, R.string.sz_state_3, R.string.sz_state_4
        )
        val btnRes = intArrayOf(
            R.string.sz_btn_0, R.string.sz_btn_1, R.string.sz_btn_2, R.string.sz_btn_3, R.string.sz_btn_4
        )
        b.tvShizukuState.setText(stateRes[st])
        b.btnShizuku.setText(btnRes[st])
        b.btnShizuku.isEnabled = st != 4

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
