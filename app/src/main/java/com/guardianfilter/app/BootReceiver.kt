package com.guardianfilter.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.guardianfilter.app.vpn.FilterVpnService
import com.guardianfilter.app.ProtectionController

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            return
        }
        val prefs = GuardianApp.instance.prefs
        if (!prefs.setupComplete) return
        ProtectionController.resumeIfNeeded(context)
        if (!prefs.webFilterEnabled || prefs.isTemporarilyPaused()) return
        // VPN still requires user consent dialog on some OEMs after reboot;
        // attempt restart — Parent Panel can re-authorize if needed.
        try {
            if (FilterVpnService.prepareIntent(context) == null) {
                FilterVpnService.start(context)
            }
        } catch (_: Exception) {
        }
    }
}
