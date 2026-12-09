package com.guardianfilter.app.ui

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.R
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton

class DeviceAdminGuideActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_device_admin_guide)

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setNavigationOnClickListener { finish() }
            title = getString(R.string.device_admin_guide_title)
        }

        refresh()

        findViewById<MaterialButton>(R.id.btnActivateAdmin).setOnClickListener {
            startActivity(GuardianDeviceAdminReceiver.requestAdminIntent(this))
        }

        findViewById<MaterialButton>(R.id.btnOwnerHelp).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.device_owner_title)
                .setMessage(R.string.device_owner_message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }

        findViewById<MaterialButton>(R.id.btnCopyAdb).setOnClickListener {
            val cmd =
                "adb shell dpm set-device-owner com.guardianfilter.app/.admin.GuardianDeviceAdminReceiver"
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("adb", cmd))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val admin = GuardianDeviceAdminReceiver.isAdmin(this)
        val owner = GuardianDeviceAdminReceiver.isDeviceOwner(this)
        findViewById<TextView>(R.id.statusAdmin).text = getString(
            R.string.admin_status_line,
            when {
                owner -> getString(R.string.role_device_owner)
                admin -> getString(R.string.role_device_admin)
                else -> getString(R.string.role_none)
            }
        )
    }
}
