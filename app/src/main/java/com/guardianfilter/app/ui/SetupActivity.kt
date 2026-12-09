package com.guardianfilter.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.util.LauncherHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class SetupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = GuardianApp.instance.prefs
        if (prefs.setupComplete) {
            startActivity(Intent(this, PinGateActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_setup)

        val pinInput = findViewById<TextInputEditText>(R.id.pinInput)
        val pinConfirm = findViewById<TextInputEditText>(R.id.pinConfirm)
        val continueBtn = findViewById<MaterialButton>(R.id.btnContinue)

        continueBtn.setOnClickListener {
            val pin = pinInput.text?.toString().orEmpty()
            val confirm = pinConfirm.text?.toString().orEmpty()
            if (pin.length !in 4..8 || !pin.all { it.isDigit() }) {
                Toast.makeText(this, R.string.pin_invalid, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (pin != confirm) {
                Toast.makeText(this, R.string.pin_mismatch, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val recovery = prefs.setPin(pin)
            prefs.setupComplete = true
            showRecoveryDialog(recovery)
        }
    }

    private fun showRecoveryDialog(recovery: String) {
        val view = layoutInflater.inflate(R.layout.dialog_recovery_code, null)
        view.findViewById<TextView>(R.id.recoveryCode).text = recovery
        AlertDialog.Builder(this)
            .setTitle(R.string.recovery_title)
            .setView(view)
            .setCancelable(false)
            .setPositiveButton(R.string.recovery_saved) { _, _ ->
                LauncherHelper.hideLauncherIcon(this)
                Toast.makeText(this, R.string.setup_complete_toast, Toast.LENGTH_LONG).show()
                startActivity(Intent(this, ParentPanelActivity::class.java))
                finish()
            }
            .show()
    }
}
