package com.guardianfilter.app.ui

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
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
import com.guardianfilter.app.security.SecurityStatus
import com.guardianfilter.app.util.LauncherHelper
import com.guardianfilter.app.vpn.FilterVpnService
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ParentPanelActivity : AppCompatActivity() {
    private var ignoreSwitchCallbacks = false
    private val timerHandler = Handler(Looper.getMainLooper())
    private var ringPulse: ObjectAnimator? = null
    private val timerTick = object : Runnable {
        override fun run() {
            updatePowerUi()
            timerHandler.postDelayed(this, 1000L)
        }
    }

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
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parent_panel)
        AdultDomainList.ensureLoaded(this)
        ProtectionController.resumeIfNeeded(this)
        ensureProtectionTimerBaseline()

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        findViewById<MaterialButton>(R.id.btnBlockedApps).setOnClickListener {
            startActivity(Intent(this, BlockedAppsActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnSiteList).setOnClickListener {
            startActivity(Intent(this, SiteListActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnWebFilter).setOnClickListener {
            startActivity(Intent(this, WebFilterActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnDeviceAdmin).setOnClickListener {
            startActivity(Intent(this, DeviceAdminGuideActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnAllowRestricted).setOnClickListener {
            openAppInfoForRestrictedSettings()
        }
        findViewById<MaterialButton>(R.id.btnEnableAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<MaterialButton>(R.id.btnSetupAccessibility).setOnClickListener {
            if (!SecurityStatus.isAccessibilityEnabled(this)) {
                AlertDialog.Builder(this)
                    .setTitle(R.string.step_open_accessibility)
                    .setMessage(R.string.samsung_accessibility_hint)
                    .setPositiveButton(R.string.open_now) { _, _ ->
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                    .setNeutralButton(R.string.allow_restricted_settings) { _, _ ->
                        openAppInfoForRestrictedSettings()
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            } else {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        findViewById<MaterialButton>(R.id.btnBlockYoutubeApp).setOnClickListener {
            blockYoutubeApp()
        }
        findViewById<MaterialButton>(R.id.btnStartVpn).setOnClickListener { ensureVpn() }
        findViewById<MaterialButton>(R.id.btnShowLauncher).setOnClickListener {
            LauncherHelper.showLauncherIcon(this)
            Toast.makeText(this, R.string.launcher_shown, Toast.LENGTH_SHORT).show()
            refreshSecurity()
        }
        findViewById<MaterialButton>(R.id.btnHideLauncher).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.hide_launcher)
                .setMessage(R.string.hide_launcher_warning)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    LauncherHelper.hideLauncherIcon(this)
                    Toast.makeText(this, R.string.launcher_hidden, Toast.LENGTH_SHORT).show()
                    refreshSecurity()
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
        findViewById<View>(R.id.btnPower).setOnClickListener { onPowerTapped() }
        findViewById<MaterialButton>(R.id.btnPause).setOnClickListener {
            confirmPinThen { showPauseDialog() }
        }
        findViewById<MaterialButton>(R.id.btnChangePin).setOnClickListener { showChangePinDialog() }
        findViewById<MaterialButton>(R.id.btnBlockLog).setOnClickListener { showBlockLog() }

        val prefs = GuardianApp.instance.prefs
        val ytSwitch = findViewById<MaterialSwitch>(R.id.switchYoutubeAdult)
        ytSwitch.isChecked = prefs.youtubeAdultFilter
        ytSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            prefs.youtubeAdultFilter = checked
            Toast.makeText(
                this,
                if (checked) R.string.youtube_adult_switch else R.string.youtube_adult_off,
                Toast.LENGTH_SHORT
            ).show()
        }

        val dnsSwitch = findViewById<MaterialSwitch>(R.id.switchDnsVpn)
        dnsSwitch.isChecked = prefs.useDnsVpn
        findViewById<MaterialButton>(R.id.btnStartVpn).visibility =
            if (prefs.useDnsVpn) View.VISIBLE else View.GONE
        dnsSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            // Revert immediately; apply only after PIN succeeds.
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
                    Toast.makeText(this, R.string.dns_vpn_on_toast, Toast.LENGTH_LONG).show()
                } else {
                    FilterVpnService.stop(this)
                    Toast.makeText(this, R.string.dns_vpn_off_toast, Toast.LENGTH_SHORT).show()
                }
                refreshStatus()
            }
        }

        val webSwitch = findViewById<MaterialSwitch>(R.id.switchWebFilter)
        val appSwitch = findViewById<MaterialSwitch>(R.id.switchAppBlock)
        syncSwitches()

        webSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            val p = GuardianApp.instance.prefs
            if (!checked) {
                ignoreSwitchCallbacks = true
                webSwitch.isChecked = true
                ignoreSwitchCallbacks = false
                confirmPinThen {
                    p.webFilterEnabled = false
                    FilterVpnService.stop(this)
                    ProtectionController.refreshTile(this)
                    syncSwitches()
                    refreshStatus()
                }
                return@setOnCheckedChangeListener
            }
            p.clearPause()
            p.webFilterEnabled = true
            ProtectionController.applyNetworkFilter(this)
            ProtectionController.refreshTile(this)
            refreshStatus()
        }

        appSwitch.setOnCheckedChangeListener { _, checked ->
            if (ignoreSwitchCallbacks) return@setOnCheckedChangeListener
            val p = GuardianApp.instance.prefs
            if (!checked) {
                ignoreSwitchCallbacks = true
                appSwitch.isChecked = true
                ignoreSwitchCallbacks = false
                confirmPinThen {
                    p.appBlockEnabled = false
                    GuardianDeviceAdminReceiver.applyPackageSuspensions(
                        this, p.getBlockedPackages(), false
                    )
                    ProtectionController.refreshTile(this)
                    syncSwitches()
                    refreshStatus()
                }
                return@setOnCheckedChangeListener
            }
            p.clearPause()
            p.appBlockEnabled = true
            GuardianDeviceAdminReceiver.applyPackageSuspensions(
                this, p.getBlockedPackages(), true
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
        findViewById<MaterialSwitch>(R.id.switchDnsVpn).isChecked = prefs.useDnsVpn
        findViewById<MaterialSwitch>(R.id.switchYoutubeAdult).isChecked = prefs.youtubeAdultFilter
        findViewById<MaterialButton>(R.id.btnStartVpn).visibility =
            if (prefs.useDnsVpn) View.VISIBLE else View.GONE
        ignoreSwitchCallbacks = false
        updateSetupSteps()
    }

    private fun updateSetupSteps() {
        val accessOn = SecurityStatus.isAccessibilityEnabled(this)
        val steps = findViewById<TextView>(R.id.setupStepsText)
        findViewById<MaterialButton>(R.id.btnAllowRestricted).visibility =
            if (accessOn) View.GONE else View.VISIBLE
        if (accessOn) {
            steps.visibility = View.GONE
        } else {
            steps.visibility = View.VISIBLE
            steps.setText(R.string.setup_steps_body)
        }
    }

    private fun blockYoutubeApp() {
        val prefs = GuardianApp.instance.prefs
        val yt = "com.google.android.youtube"
        val installed = try {
            packageManager.getApplicationInfo(yt, 0)
            true
        } catch (_: Exception) {
            false
        }
        if (!installed) {
            Toast.makeText(this, R.string.youtube_missing_toast, Toast.LENGTH_LONG).show()
            return
        }
        val set = prefs.getBlockedPackages().toMutableSet()
        set.add(yt)
        prefs.setBlockedPackages(set)
        prefs.appBlockEnabled = true
        GuardianDeviceAdminReceiver.applyPackageSuspensions(this, set, true)
        syncSwitches()
        refreshStatus()
        Toast.makeText(this, R.string.youtube_blocked_toast, Toast.LENGTH_LONG).show()
    }

    override fun onResume() {
        super.onResume()
        ProtectionController.resumeIfNeeded(this)
        ensureProtectionTimerBaseline()
        syncSwitches()
        refreshStatus()
        timerHandler.removeCallbacks(timerTick)
        timerHandler.post(timerTick)
    }

    override fun onPause() {
        timerHandler.removeCallbacks(timerTick)
        stopRingPulse()
        super.onPause()
    }

    private fun onPowerTapped() {
        if (ProtectionController.isProtectionOn(this)) {
            confirmPinThen {
                ProtectionController.turnOff(this)
                syncSwitches()
                refreshStatus()
                Toast.makeText(this, R.string.protection_off_toast, Toast.LENGTH_LONG).show()
            }
            return
        }
        ProtectionController.turnOn(this)
        syncSwitches()
        refreshStatus()
        Toast.makeText(this, R.string.protection_on_toast, Toast.LENGTH_SHORT).show()
        if (!SecurityStatus.isAccessibilityEnabled(this)) {
            AlertDialog.Builder(this)
                .setTitle(R.string.enable_accessibility)
                .setMessage(R.string.accessibility_required_msg)
                .setPositiveButton(R.string.allow_restricted_settings) { _, _ ->
                    openAppInfoForRestrictedSettings()
                }
                .setNeutralButton(R.string.step_open_accessibility) { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun ensureProtectionTimerBaseline() {
        val prefs = GuardianApp.instance.prefs
        if (ProtectionController.isProtectionOn(this) && prefs.protectionOnSince <= 0L) {
            prefs.protectionOnSince = System.currentTimeMillis()
        }
    }

    private fun updatePowerUi() {
        val prefs = GuardianApp.instance.prefs
        val paused = prefs.isTemporarilyPaused()
        val on = ProtectionController.isProtectionOn(this)
        val status = findViewById<TextView>(R.id.powerStatus)
        val timer = findViewById<TextView>(R.id.powerTimer)
        val button = findViewById<View>(R.id.btnPower)
        val ringOuter = findViewById<View>(R.id.powerRingOuter)
        val ringMid = findViewById<View>(R.id.powerRingMid)

        when {
            paused -> {
                status.setText(R.string.power_paused)
                button.setBackgroundResource(R.drawable.bg_power_button_off)
                ringOuter.alpha = 0.35f
                ringMid.alpha = 0.25f
                stopRingPulse()
                val leftMs = (prefs.pauseUntil - System.currentTimeMillis()).coerceAtLeast(0L)
                timer.text = formatDuration(leftMs)
            }
            on -> {
                status.setText(R.string.power_connected)
                button.setBackgroundResource(R.drawable.bg_power_button_on)
                ringOuter.alpha = 1f
                ringMid.alpha = 1f
                startRingPulse(ringOuter)
                val since = prefs.protectionOnSince
                val elapsed = if (since > 0L) System.currentTimeMillis() - since else 0L
                timer.text = formatDuration(elapsed.coerceAtLeast(0L))
            }
            else -> {
                status.setText(R.string.power_disconnected)
                button.setBackgroundResource(R.drawable.bg_power_button_off)
                ringOuter.alpha = 0.45f
                ringMid.alpha = 0.3f
                stopRingPulse()
                timer.setText(R.string.power_timer_zero)
            }
        }
    }

    private fun formatDuration(ms: Long): String {
        val totalSec = TimeUnit.MILLISECONDS.toSeconds(ms)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    private fun startRingPulse(ring: View) {
        if (ringPulse?.isRunning == true) return
        ringPulse = ObjectAnimator.ofPropertyValuesHolder(
            ring,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f, 1f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.55f, 1f, 0.55f)
        ).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun stopRingPulse() {
        ringPulse?.cancel()
        ringPulse = null
        findViewById<View>(R.id.powerRingOuter).apply {
            scaleX = 1f
            scaleY = 1f
        }
    }

    private fun openAppInfoForRestrictedSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        )
        Toast.makeText(this, R.string.allow_restricted_toast, Toast.LENGTH_LONG).show()
    }

    private fun ensureVpn() {
        if (!GuardianApp.instance.prefs.useDnsVpn) {
            Toast.makeText(this, R.string.dns_vpn_disabled_hint, Toast.LENGTH_LONG).show()
            return
        }
        val prepare = FilterVpnService.prepareIntent(this)
        if (prepare != null) vpnPermission.launch(prepare)
        else {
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
                if (GuardianApp.instance.prefs.verifyPin(pin)) action()
                else Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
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
                Toast.makeText(this, getString(R.string.pause_toast, minutes[which]), Toast.LENGTH_LONG).show()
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

    private fun refreshSecurity() {
        val report = SecurityStatus.evaluate(this)
        findViewById<TextView>(R.id.securityScore).text =
            getString(R.string.security_score, report.score, report.maxScore)
        findViewById<TextView>(R.id.securityDetails).text = buildString {
            appendLine(mark(report.protectionOn, getString(R.string.sec_protection)))
            appendLine(mark(report.accessibilityOn, getString(R.string.sec_accessibility)))
            appendLine(mark(report.deviceAdminOn, getString(R.string.sec_admin)))
            appendLine(
                mark(
                    report.blacklistMode,
                    getString(R.string.sec_blacklist_mode)
                )
            )
            appendLine(mark(report.launcherHidden, getString(R.string.sec_hidden_icon)))
            appendLine(mark(report.blockedAppCount > 0, getString(R.string.sec_apps_selected, report.blockedAppCount)))
        }
    }

    private fun mark(ok: Boolean, label: String): String =
        (if (ok) "✓ " else "○ ") + label

    private fun refreshStatus() {
        refreshSecurity()
        updatePowerUi()
        val prefs = GuardianApp.instance.prefs
        val admin = GuardianDeviceAdminReceiver.isAdmin(this)
        val owner = GuardianDeviceAdminReceiver.isDeviceOwner(this)
        findViewById<TextView>(R.id.statusText).text = buildString {
            if (prefs.isTemporarilyPaused()) {
                val leftMin =
                    ((prefs.pauseUntil - System.currentTimeMillis()) / 60000L).coerceAtLeast(0)
                appendLine(getString(R.string.status_paused, leftMin))
            }
            appendLine(
                getString(
                    R.string.status_mode,
                    if (prefs.useDnsVpn) getString(R.string.mode_dns_vpn)
                    else getString(R.string.mode_blacklist)
                )
            )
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
