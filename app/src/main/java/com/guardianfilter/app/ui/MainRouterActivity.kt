package com.guardianfilter.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.GuardianApp

/**
 * Stable app-drawer entry. Always stays enabled.
 * Hiding the icon disables only the launcher alias, never this activity.
 */
class MainRouterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = GuardianApp.instance.prefs
        val next = if (prefs.setupComplete && prefs.isPinSet()) {
            Intent(this, PinGateActivity::class.java)
        } else {
            Intent(this, SetupActivity::class.java)
        }
        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(next)
        finish()
    }
}
