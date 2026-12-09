package com.guardianfilter.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.R
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.guardianfilter.app.util.LauncherHelper
import com.guardianfilter.app.vpn.FilterVpnService
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import java.text.DateFormat
import java.util.Date

class ParentMoreActivity : AppCompatActivity() {
    private var ignoreSwitchCallbacks = false

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            FilterVpnService.start(this)
        } else {
            Toast.makeText(this, R.string.vpn_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parent_more)

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = getString(R.string.more_settings)
            setNavigationOnClickListener { finish() }
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setTitleTextColor(0xFFFFFFFF.toInt())
            setNavigationIconTint(0xFFB8D4E8.toInt())
        }

        findViewById<MaterialButton>(R.id.btnWebFilter).setOnClickListener {
            startActivity(Intent(this, WebFilterActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnBlockLog).setOnClickListener { showBlockLog() }
        findViewById<MaterialButton>(R.id.btnChangePin).setOnClickListener { showChangePinDialog() }
        findViewById<MaterialButton>(R.id.btnDeviceAdmin).setOnClickListener {
            startActivity(Intent(this, DeviceAdminGuideActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnStartVpn).setOnClickListener { ensureVpn() }
        findViewById<MaterialButton>(R.id.btnShowLauncher).setOnClickListener {
            LauncherHelper.showLauncherIcon(this)
            Toast.makeText(this, R.string.launcher_shown, Toast.LENGTH_SHORT).show()
        }
        findViewById<MaterialButton>(R.id.btnHideLauncher).setOnClickListener {
            LauncherHelper.hideLauncherIcon(this)
            Toast.makeText(this, R.string.launcher_hidden, Toast.LENGTH_SHORT).show()
        }
        findViewById<MaterialButton>(R.id.btnUninstallHelp).setOnClickListener {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/radiarkazemi/child_protection_Android/blob/master/docs/PARENT_RECOVERY_AND_UNINSTALL.md")
                )
            )
        }

        val prefs = GuardianApp.instance.prefs
        val webSwitch = findViewById<MaterialSwitch>(R.id.switchWebFilter)
        val appSwitch = findViewById<MaterialSwitch>(R.id.switchAppBlock)
        val dnsSwitch = findViewById<MaterialSwitch>(R.id.switchDnsVpn)
        syncSwitches()

        webSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            if (!checked) {
                ignoreSwitchCallbacks = true
                webSwitch.isChecked = true
                ignoreSwitchCallbacks = false
                confirmPinThen {
                    prefs.webFilterEnabled = false
                    FilterVpnService.stop(this)
                    ProtectionController.refreshTile(this)
                    syncSwitches()
                }
                return@setOnCheckedChangeListener
            }
            prefs.clearPause()
            prefs.webFilterEnabled = true
            ProtectionController.applyNetworkFilter(this)
            ProtectionController.refreshTile(this)
        }

        appSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            if (!checked) {
                ignoreSwitchCallbacks = true
                appSwitch.isChecked = true
                ignoreSwitchCallbacks = false
                confirmPinThen {
                    prefs.appBlockEnabled = false
                    GuardianDeviceAdminReceiver.applyPackageSuspensions(
                        this, prefs.getBlockedPackages(), false
                    )
                    ProtectionController.refreshTile(this)
                    syncSwitches()
                }
                return@setOnCheckedChangeListener
            }
            prefs.clearPause()
            prefs.appBlockEnabled = true
            GuardianDeviceAdminReceiver.applyPackageSuspensions(
                this, prefs.getBlockedPackages(), true
            )
            ProtectionController.refreshTile(this)
        }

        dnsSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            ignoreSwitchCallbacks = true
            dnsSwitch.isChecked = !checked
            ignoreSwitchCallbacks = false
            confirmPinThen {
                prefs.useDnsVpn = checked
                ignoreSwitchCallbacks = true
                dnsSwitch.isChecked = checked
                ignoreSwitchCallbacks = false
                findViewById<MaterialButton>(R.id.btnStartVpn).visibility =
                    if (checked) View.VISIBLE else View.GONE
                if (checked) {
                    ProtectionController.applyNetworkFilter(this)
                    Toast.makeText(this, R.string.dns_vpn_on_toast, Toast.LENGTH_SHORT).show()
                } else {
                    FilterVpnService.stop(this)
                    Toast.makeText(this, R.string.dns_vpn_off_toast, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncSwitches()
    }

    private fun syncSwitches() {
        val prefs = GuardianApp.instance.prefs
        ignoreSwitchCallbacks = true
        findViewById<MaterialSwitch>(R.id.switchWebFilter).isChecked =
            prefs.webFilterEnabled && !prefs.isTemporarilyPaused()
        findViewById<MaterialSwitch>(R.id.switchAppBlock).isChecked =
            prefs.appBlockEnabled && !prefs.isTemporarilyPaused()
        findViewById<MaterialSwitch>(R.id.switchDnsVpn).isChecked = prefs.useDnsVpn
        findViewById<MaterialButton>(R.id.btnStartVpn).visibility =
            if (prefs.useDnsVpn) View.VISIBLE else View.GONE
        ignoreSwitchCallbacks = false
    }

    private fun ensureVpn() {
        if (!GuardianApp.instance.prefs.useDnsVpn) {
            Toast.makeText(this, R.string.dns_vpn_disabled_hint, Toast.LENGTH_SHORT).show()
            return
        }
        val prepare = FilterVpnService.prepareIntent(this)
        if (prepare != null) vpnPermission.launch(prepare)
        else FilterVpnService.start(this)
    }

    private fun confirmPinThen(action: () -> Unit) {
        val view = layoutInflater.inflate(R.layout.dialog_pin_confirm, null)
        val pinInput = view.findViewById<TextInputEditText>(R.id.pinConfirmInput)
        AlertDialog.Builder(this)
            .setTitle(R.string.confirm_with_pin)
            .setView(view)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val pin = pinInput.text?.toString().orEmpty()
                if (GuardianApp.instance.prefs.verifyPin(pin)) action()
                else Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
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
        val text = if (lines.isEmpty()) getString(R.string.block_log_empty)
        else lines.take(30).joinToString("\n") { line ->
            val parts = line.split('|')
            if (parts.size >= 3) {
                val whenStr = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(parts[0].toLongOrNull() ?: 0L))
                "$whenStr · ${parts[1]} · ${parts[2]}"
            } else line
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.block_log_title)
            .setMessage(text)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.clear_log) { _, _ -> prefs.clearBlockLog() }
            .show()
    }
}
