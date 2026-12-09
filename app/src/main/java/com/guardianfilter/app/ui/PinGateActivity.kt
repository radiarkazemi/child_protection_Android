package com.guardianfilter.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class PinGateActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = GuardianApp.instance.prefs
        if (!prefs.setupComplete || !prefs.isPinSet()) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_pin_gate)

        val pinInput = findViewById<TextInputEditText>(R.id.pinInput)
        findViewById<MaterialButton>(R.id.btnUnlock).setOnClickListener {
            val pin = pinInput.text?.toString().orEmpty()
            if (prefs.verifyPin(pin)) {
                startActivity(Intent(this, ParentPanelActivity::class.java))
                finish()
            } else {
                Toast.makeText(this, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
                pinInput.text = null
            }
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
}
