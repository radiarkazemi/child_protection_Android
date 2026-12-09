package com.guardianfilter.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.guardianfilter.app.tile.GuardianTileService
import com.guardianfilter.app.vpn.FilterVpnService

/**
 * Single place to turn parental protection on/off and refresh the Quick Settings tile.
 */
object ProtectionController {

    fun isProtectionOn(context: Context = GuardianApp.instance): Boolean {
        val prefs = GuardianApp.instance.prefs
        return prefs.webFilterEnabled || prefs.appBlockEnabled
    }

    fun turnOn(context: Context) {
        val prefs = GuardianApp.instance.prefs
        prefs.webFilterEnabled = true
        prefs.appBlockEnabled = true
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            true
        )
        try {
            if (FilterVpnService.prepareIntent(context) == null) {
                FilterVpnService.start(context)
            } else {
                // VPN consent still needed — open a lightweight prompt activity path via tile caller
                context.startActivity(
                    Intent(context, com.guardianfilter.app.ui.VpnConsentActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        } catch (_: Exception) {
        }
        refreshTile(context)
    }

    fun turnOff(context: Context) {
        val prefs = GuardianApp.instance.prefs
        prefs.webFilterEnabled = false
        prefs.appBlockEnabled = false
        FilterVpnService.stop(context)
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            false
        )
        refreshTile(context)
    }

    fun refreshTile(context: Context) {
        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, GuardianTileService::class.java)
            )
        } catch (_: Exception) {
        }
        // Nudge tile on older builds
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
    }
}
