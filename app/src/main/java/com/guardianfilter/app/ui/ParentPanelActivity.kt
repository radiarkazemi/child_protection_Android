package com.guardianfilter.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.R
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.guardianfilter.app.util.LauncherHelper
import com.guardianfilter.app.vpn.FilterVpnService
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

class ParentPanelActivity : AppCompatActivity() {
    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            FilterVpnService.start(this)
            refreshStatus()
        } else {
            Toast.makeText(this, R.string.vpn_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parent_panel)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        findViewById<MaterialButton>(R.id.btnBlockedApps).setOnClickListener {
            startActivity(Intent(this, BlockedAppsActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnWebFilter).setOnClickListener {
            startActivity(Intent(this, WebFilterActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnDeviceAdmin).setOnClickListener {
            startActivity(Intent(this, DeviceAdminGuideActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnEnableAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<MaterialButton>(R.id.btnStartVpn).setOnClickListener {
            ensureVpn()
        }
        findViewById<MaterialButton>(R.id.btnShowLauncher).setOnClickListener {
            LauncherHelper.showLauncherIcon(this)
            Toast.makeText(this, R.string.launcher_shown, Toast.LENGTH_SHORT).show()
        }
        findViewById<MaterialButton>(R.id.btnHideLauncher).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.hide_launcher)
                .setMessage(R.string.hide_launcher_warning)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    LauncherHelper.hideLauncherIcon(this)
                    Toast.makeText(this, R.string.launcher_hidden, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        findViewById<MaterialButton>(R.id.btnUninstallHelp).setOnClickListener {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/radiarkazemi/child_protection_Android/blob/master/docs/PARENT_RECOVERY_AND_UNINSTALL.md")
                )
            )
        }

        val webSwitch = findViewById<MaterialSwitch>(R.id.switchWebFilter)
        val appSwitch = findViewById<MaterialSwitch>(R.id.switchAppBlock)
        val prefs = GuardianApp.instance.prefs
        webSwitch.isChecked = prefs.webFilterEnabled
        appSwitch.isChecked = prefs.appBlockEnabled

        webSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.webFilterEnabled = checked
            if (checked) ensureVpn() else FilterVpnService.stop(this)
            ProtectionController.refreshTile(this)
            refreshStatus()
        }
        appSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.appBlockEnabled = checked
            GuardianDeviceAdminReceiver.applyPackageSuspensions(
                this,
                prefs.getBlockedPackages(),
                checked
            )
            ProtectionController.refreshTile(this)
            refreshStatus()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun ensureVpn() {
        val prepare = FilterVpnService.prepareIntent(this)
        if (prepare != null) {
            vpnPermission.launch(prepare)
        } else {
            FilterVpnService.start(this)
            refreshStatus()
        }
    }

    private fun refreshStatus() {
        val prefs = GuardianApp.instance.prefs
        val admin = GuardianDeviceAdminReceiver.isAdmin(this)
        val owner = GuardianDeviceAdminReceiver.isDeviceOwner(this)
        val status = findViewById<TextView>(R.id.statusText)
        status.text = buildString {
            appendLine(getString(R.string.status_web, onOff(prefs.webFilterEnabled)))
            appendLine(getString(R.string.status_apps, onOff(prefs.appBlockEnabled)))
            appendLine(getString(R.string.status_blocked_count, prefs.getBlockedPackages().size))
            appendLine(getString(R.string.status_web_blocks, prefs.blockCount("web")))
            appendLine(getString(R.string.status_app_blocks, prefs.blockCount("app")))
            appendLine(
                getString(
                    R.string.status_admin,
                    when {
                        owner -> getString(R.string.role_device_owner)
                        admin -> getString(R.string.role_device_admin)
                        else -> getString(R.string.role_none)
                    }
                )
            )
        }
    }

    private fun onOff(v: Boolean) =
        if (v) getString(R.string.on) else getString(R.string.off)

    private fun confirmSensitive(action: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(R.string.confirm_title)
            .setMessage(R.string.confirm_sensitive)
            .setPositiveButton(android.R.string.ok) { _, _ -> action() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
