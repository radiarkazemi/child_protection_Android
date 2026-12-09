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
import com.guardianfilter.app.data.AdultDomainList
import com.guardianfilter.app.security.SecurityStatus
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.util.Locale
import java.util.concurrent.TimeUnit

class ParentPanelActivity : AppCompatActivity() {
    private val timerHandler = Handler(Looper.getMainLooper())
    private var ringPulse: ObjectAnimator? = null
    private val timerTick = object : Runnable {
        override fun run() {
            updatePowerUi()
            timerHandler.postDelayed(this, 1000L)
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

        findViewById<View>(R.id.btnMore).setOnClickListener {
            startActivity(Intent(this, ParentMoreActivity::class.java))
        }
        findViewById<View>(R.id.btnPower).setOnClickListener { onPowerTapped() }
        findViewById<View>(R.id.rowSites).setOnClickListener {
            startActivity(Intent(this, SiteListActivity::class.java))
        }
        findViewById<View>(R.id.rowApps).setOnClickListener {
            startActivity(Intent(this, BlockedAppsActivity::class.java))
        }
        findViewById<View>(R.id.rowPause).setOnClickListener {
            confirmPinThen { showPauseDialog() }
        }
        findViewById<MaterialButton>(R.id.btnAllowRestricted).setOnClickListener {
            showSamsungRestrictedHelp()
        }
        findViewById<MaterialButton>(R.id.btnSetupAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<TextView>(R.id.domainCountBadge).text =
            getString(R.string.domains_badge, AdultDomainList.domains(this).size)
    }

    override fun onResume() {
        super.onResume()
        ProtectionController.resumeIfNeeded(this)
        ensureProtectionTimerBaseline()
        updateSetupBanner()
        updatePowerUi()
        findViewById<TextView>(R.id.domainCountBadge).text =
            getString(R.string.domains_badge, AdultDomainList.domains(this).size)
        timerHandler.removeCallbacks(timerTick)
        timerHandler.post(timerTick)
    }

    override fun onPause() {
        timerHandler.removeCallbacks(timerTick)
        stopRingPulse()
        super.onPause()
    }

    private fun updateSetupBanner() {
        val accessOn = SecurityStatus.isAccessibilityEnabled(this)
        findViewById<View>(R.id.setupBanner).visibility =
            if (accessOn) View.GONE else View.VISIBLE
    }

    private fun onPowerTapped() {
        if (ProtectionController.isProtectionOn(this)) {
            confirmPinThen {
                ProtectionController.turnOff(this)
                updatePowerUi()
                Toast.makeText(this, R.string.protection_off_toast, Toast.LENGTH_SHORT).show()
            }
            return
        }
        ProtectionController.turnOn(this)
        updatePowerUi()
        Toast.makeText(this, R.string.protection_on_toast, Toast.LENGTH_SHORT).show()
        if (!SecurityStatus.isAccessibilityEnabled(this)) {
            updateSetupBanner()
            showSamsungRestrictedHelp()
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
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.05f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.05f, 1f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.5f, 1f, 0.5f)
        ).apply {
            duration = 2400L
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
    }

    private fun showSamsungRestrictedHelp() {
        val adb =
            "adb shell appops set com.guardianfilter.app ACCESS_RESTRICTED_SETTINGS allow"
        AlertDialog.Builder(this)
            .setTitle(R.string.samsung_no_dots_title)
            .setMessage(R.string.samsung_no_dots_body)
            .setPositiveButton(R.string.accessibility_short) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNeutralButton(R.string.copy_adb_restricted) { _, _ ->
                val cm =
                    getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("adb", adb))
                Toast.makeText(this, R.string.adb_restricted_copied, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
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
                updatePowerUi()
                Toast.makeText(this, getString(R.string.pause_toast_short, minutes[which]), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
