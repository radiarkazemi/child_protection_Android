package com.guardianfilter.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.guardianfilter.app.vpn.FilterVpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            return
        }
        val prefs = GuardianApp.instance.prefs
        if (!prefs.setupComplete || !prefs.webFilterEnabled) return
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
