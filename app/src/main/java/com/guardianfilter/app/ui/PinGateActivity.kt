package com.guardianfilter.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class PinGateActivity : AppCompatActivity() {
    private fun resolveMode(): String {
        intent.getStringExtra(EXTRA_MODE)?.let { return it }
        return when (ProtectionController.pendingTileAction) {
            ProtectionController.ACTION_TURN_OFF -> MODE_TURN_OFF
            else -> MODE_OPEN_PANEL
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = GuardianApp.instance.prefs
        if (!prefs.setupComplete || !prefs.isPinSet()) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }

        val mode = resolveMode()
        setContentView(R.layout.activity_pin_gate)

        val subtitle = findViewById<TextView>(R.id.pinGateSubtitle)
        val unlockBtn = findViewById<MaterialButton>(R.id.btnUnlock)
        val openSettingsBtn = findViewById<MaterialButton>(R.id.btnOpenSettings)

        when (mode) {
            MODE_TURN_OFF -> {
                subtitle.setText(R.string.pin_gate_turn_off_subtitle)
                unlockBtn.setText(R.string.turn_off_protection)
                openSettingsBtn.visibility = View.VISIBLE
            }
            else -> {
                subtitle.setText(R.string.pin_gate_subtitle)
                unlockBtn.setText(R.string.unlock)
                openSettingsBtn.visibility = View.GONE
            }
        }

        val pinInput = findViewById<TextInputEditText>(R.id.pinInput)
        unlockBtn.setOnClickListener {
            val pin = pinInput.text?.toString().orEmpty()
            if (!prefs.verifyPin(pin)) {
                Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
                pinInput.text = null
                return@setOnClickListener
            }
            ProtectionController.pendingTileAction = null
            when (mode) {
                MODE_TURN_OFF -> {
                    ProtectionController.turnOff(this)
                    Toast.makeText(this, R.string.protection_off_toast, Toast.LENGTH_LONG).show()
                    finish()
                }
                else -> {
                    startActivity(Intent(this, ParentPanelActivity::class.java))
                    finish()
                }
            }
        }

        openSettingsBtn.setOnClickListener {
            val pin = pinInput.text?.toString().orEmpty()
            if (!prefs.verifyPin(pin)) {
                Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
                pinInput.text = null
                return@setOnClickListener
            }
            ProtectionController.pendingTileAction = null
            startActivity(Intent(this, ParentPanelActivity::class.java))
            finish()
        }

        findViewById<MaterialButton>(R.id.btnForgot).setOnClickListener {
            showRecovery()
        }
    }

    private fun showRecovery() {
        val view = layoutInflater.inflate(R.layout.dialog_recover_pin, null)
        val recoveryInput = view.findViewById<TextInputEditText>(R.id.recoveryInput)
        val newPinInput = view.findViewById<TextInputEditText>(R.id.newPinInput)
        AlertDialog.Builder(this)
            .setTitle(R.string.recover_pin_title)
            .setView(view)
            .setPositiveButton(R.string.reset_pin) { _, _ ->
                val code = recoveryInput.text?.toString().orEmpty()
                val newPin = newPinInput.text?.toString().orEmpty()
                val prefs = GuardianApp.instance.prefs
                if (newPin.length !in 4..8 || !newPin.all { it.isDigit() }) {
                    Toast.makeText(this, R.string.pin_invalid, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (prefs.resetPinWithRecovery(code, newPin)) {
                    Toast.makeText(this, R.string.pin_reset_ok, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, R.string.recovery_wrong, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val MODE_OPEN_PANEL = "open_panel"
        const val MODE_TURN_OFF = "turn_off"
    }
}
