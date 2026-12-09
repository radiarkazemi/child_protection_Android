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
import com.guardianfilter.app.data.AdultDomainList
import com.guardianfilter.app.util.LauncherHelper
import com.guardianfilter.app.vpn.FilterVpnService
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import java.text.DateFormat
import java.util.Date

class ParentPanelActivity : AppCompatActivity() {
    private var ignoreSwitchCallbacks = false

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
        AdultDomainList.ensureLoaded(this)
        ProtectionController.resumeIfNeeded(this)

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
        findViewById<MaterialButton>(R.id.btnStartVpn).setOnClickListener { ensureVpn() }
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
        findViewById<MaterialButton>(R.id.btnTurnOff).setOnClickListener {
            confirmPinThen {
                ProtectionController.turnOff(this)
                syncSwitches()
                refreshStatus()
                Toast.makeText(this, R.string.protection_off_toast, Toast.LENGTH_LONG).show()
            }
        }
        findViewById<MaterialButton>(R.id.btnTurnOn).setOnClickListener {
            ProtectionController.turnOn(this)
            syncSwitches()
            refreshStatus()
            Toast.makeText(this, R.string.protection_on_toast, Toast.LENGTH_SHORT).show()
        }
        findViewById<MaterialButton>(R.id.btnPause).setOnClickListener {
            confirmPinThen { showPauseDialog() }
        }
        findViewById<MaterialButton>(R.id.btnChangePin).setOnClickListener { showChangePinDialog() }
        findViewById<MaterialButton>(R.id.btnBlockLog).setOnClickListener { showBlockLog() }

        val webSwitch = findViewById<MaterialSwitch>(R.id.switchWebFilter)
        val appSwitch = findViewById<MaterialSwitch>(R.id.switchAppBlock)
        syncSwitches()

        webSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            val prefs = GuardianApp.instance.prefs
            if (!checked) {
                // Require PIN to disable
                ignoreSwitchCallbacks = true
                webSwitch.isChecked = true
                ignoreSwitchCallbacks = false
                confirmPinThen {
                    prefs.webFilterEnabled = false
                    FilterVpnService.stop(this)
                    ProtectionController.refreshTile(this)
                    syncSwitches()
                    refreshStatus()
                }
                return@setOnCheckedChangeListener
            }
            prefs.clearPause()
            prefs.webFilterEnabled = true
            ensureVpn()
            ProtectionController.refreshTile(this)
            refreshStatus()
        }

        appSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            val prefs = GuardianApp.instance.prefs
            if (!checked) {
                ignoreSwitchCallbacks = true
                appSwitch.isChecked = true
                ignoreSwitchCallbacks = false
                confirmPinThen {
                    prefs.appBlockEnabled = false
                    GuardianDeviceAdminReceiver.applyPackageSuspensions(
                        this,
                        prefs.getBlockedPackages(),
                        false
                    )
                    ProtectionController.refreshTile(this)
                    syncSwitches()
                    refreshStatus()
                }
                return@setOnCheckedChangeListener
            }
            prefs.clearPause()
            prefs.appBlockEnabled = true
            GuardianDeviceAdminReceiver.applyPackageSuspensions(
                this,
                prefs.getBlockedPackages(),
                true
            )
            ProtectionController.refreshTile(this)
            refreshStatus()
        }
    }

    private fun syncSwitches() {
        val prefs = GuardianApp.instance.prefs
        ignoreSwitchCallbacks = true
        findViewById<MaterialSwitch>(R.id.switchWebFilter).isChecked =
            prefs.webFilterEnabled && !prefs.isTemporarilyPaused()
        findViewById<MaterialSwitch>(R.id.switchAppBlock).isChecked =
            prefs.appBlockEnabled && !prefs.isTemporarilyPaused()
        ignoreSwitchCallbacks = false
    }

    override fun onResume() {
        super.onResume()
        ProtectionController.resumeIfNeeded(this)
        syncSwitches()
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

    private fun confirmPinThen(action: () -> Unit) {
        val view = layoutInflater.inflate(R.layout.dialog_pin_confirm, null)
        val pinInput = view.findViewById<TextInputEditText>(R.id.pinConfirmInput)
        AlertDialog.Builder(this)
            .setTitle(R.string.confirm_with_pin)
            .setView(view)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val pin = pinInput.text?.toString().orEmpty()
                if (GuardianApp.instance.prefs.verifyPin(pin)) {
                    action()
                } else {
                    Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showPauseDialog() {
        val options = arrayOf(
            getString(R.string.pause_15),
            getString(R.string.pause_30),
            getString(R.string.pause_60),
            getString(R.string.pause_120)
        )
        val minutes = intArrayOf(15, 30, 60, 120)
        AlertDialog.Builder(this)
            .setTitle(R.string.pause_title)
            .setItems(options) { _, which ->
                ProtectionController.pauseForMinutes(this, minutes[which])
                syncSwitches()
                refreshStatus()
                Toast.makeText(
                    this,
                    getString(R.string.pause_toast, minutes[which]),
                    Toast.LENGTH_LONG
                ).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showChangePinDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_change_pin, null)
        val current = view.findViewById<TextInputEditText>(R.id.currentPinInput)
        val newPin = view.findViewById<TextInputEditText>(R.id.newPinChangeInput)
        AlertDialog.Builder(this)
            .setTitle(R.string.change_pin_title)
            .setView(view)
            .setPositiveButton(R.string.save) { _, _ ->
                val prefs = GuardianApp.instance.prefs
                if (!prefs.verifyPin(current.text?.toString().orEmpty())) {
                    Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val np = newPin.text?.toString().orEmpty()
                if (np.length !in 4..8 || !np.all { it.isDigit() }) {
                    Toast.makeText(this, R.string.pin_invalid, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                prefs.changePin(np)
                Toast.makeText(this, R.string.pin_changed, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showBlockLog() {
        val prefs = GuardianApp.instance.prefs
        val lines = prefs.getBlockLog()
        val text = if (lines.isEmpty()) {
            getString(R.string.block_log_empty)
        } else {
            lines.take(30).joinToString("\n") { line ->
                val parts = line.split('|')
                if (parts.size >= 3) {
                    val whenStr = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(parts[0].toLongOrNull() ?: 0L))
                    "$whenStr · ${parts[1]} · ${parts[2]}"
                } else line
            }
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.block_log_title)
            .setMessage(text)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.clear_log) { _, _ -> prefs.clearBlockLog() }
            .show()
    }

    private fun refreshStatus() {
        val prefs = GuardianApp.instance.prefs
        val admin = GuardianDeviceAdminReceiver.isAdmin(this)
        val owner = GuardianDeviceAdminReceiver.isDeviceOwner(this)
        val status = findViewById<TextView>(R.id.statusText)
        status.text = buildString {
            if (prefs.isTemporarilyPaused()) {
                val leftMin =
                    ((prefs.pauseUntil - System.currentTimeMillis()) / 60000L).coerceAtLeast(0)
                appendLine(getString(R.string.status_paused, leftMin))
            }
            appendLine(
                getString(
                    R.string.status_master,
                    onOff(ProtectionController.isProtectionOn(this@ParentPanelActivity))
                )
            )
            appendLine(
                getString(
                    R.string.status_web,
                    onOff(prefs.webFilterEnabled && !prefs.isTemporarilyPaused())
                )
            )
            appendLine(
                getString(
                    R.string.status_apps,
                    onOff(prefs.appBlockEnabled && !prefs.isTemporarilyPaused())
                )
            )
            appendLine(getString(R.string.status_blocked_count, prefs.getBlockedPackages().size))
            appendLine(
                getString(
                    R.string.status_domains,
                    AdultDomainList.domains(this@ParentPanelActivity).size
                )
            )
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
}
