package com.guardianfilter.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.TileService
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.guardianfilter.app.security.GuardWatchService
import com.guardianfilter.app.tile.GuardianTileService
import com.guardianfilter.app.vpn.FilterVpnService

/**
 * Single place to turn parental protection on/off and refresh the Quick Settings tile.
 *
 * Default mode is blacklist-only (no Guardian VPN), so a third-party VPN can stay
 * connected: blocked apps (e.g. Instagram) stay blocked; allowed apps (e.g. Telegram)
 * keep working through that VPN.
 */
object ProtectionController {
    @Volatile
    var pendingTileAction: String? = null

    const val ACTION_TURN_OFF = "turn_off"
    const val ACTION_OPEN_PANEL = "open_panel"

    fun isProtectionOn(context: Context = GuardianApp.instance): Boolean {
        val prefs = GuardianApp.instance.prefs
        if (prefs.isTemporarilyPaused()) return false
        return prefs.webFilterEnabled || prefs.appBlockEnabled
    }

    fun turnOn(context: Context) {
        val prefs = GuardianApp.instance.prefs
        prefs.clearPause()
        if (prefs.protectionOnSince <= 0L) {
            prefs.protectionOnSince = System.currentTimeMillis()
        }
        prefs.setProtectionFlags(web = true, apps = true)
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            true
        )
        cancelResumeAlarm(context)
        GuardWatchService.start(context)
        applyNetworkFilter(context)
        refreshTile(context)
    }

    fun turnOff(context: Context) {
        val prefs = GuardianApp.instance.prefs
        prefs.clearPause()
        prefs.protectionOnSince = 0L
        prefs.setProtectionFlags(web = false, apps = false)
        FilterVpnService.stop(context)
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            false
        )
        GuardWatchService.stop(context)
        cancelResumeAlarm(context)
        refreshTile(context)
    }

    fun pauseForMinutes(context: Context, minutes: Int) {
        val prefs = GuardianApp.instance.prefs
        val until = System.currentTimeMillis() + minutes * 60_000L
        prefs.pauseUntil = until
        prefs.protectionOnSince = 0L
        prefs.setProtectionFlags(web = false, apps = false)
        FilterVpnService.stop(context)
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            false
        )
        scheduleResume(context, minutes)
        refreshTile(context)
    }

    fun resumeIfNeeded(context: Context) {
        val prefs = GuardianApp.instance.prefs
        if (prefs.pauseUntil > 0L && System.currentTimeMillis() >= prefs.pauseUntil) {
            prefs.clearPause()
            turnOn(context)
        } else if (isProtectionOn(context)) {
            GuardWatchService.start(context)
            applyNetworkFilter(context)
        }
    }

    /**
     * Starts optional DNS VPN only when the parent explicitly enables it.
     * Blacklist mode leaves the system VPN slot free for v2rayNG / sing-box / etc.
     */
    fun applyNetworkFilter(context: Context) {
        val prefs = GuardianApp.instance.prefs
        if (!prefs.webFilterEnabled || prefs.isTemporarilyPaused() || !prefs.useDnsVpn) {
            FilterVpnService.stop(context)
            return
        }
        try {
            if (FilterVpnService.prepareIntent(context) == null) {
                FilterVpnService.start(context)
            } else {
                context.startActivity(
                    Intent(context, com.guardianfilter.app.ui.VpnConsentActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun scheduleResume(context: Context, minutes: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = resumePendingIntent(context)
        val trigger = SystemClock.elapsedRealtime() + minutes * 60_000L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
        } else {
            am.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
        }
    }

    private fun cancelResumeAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(resumePendingIntent(context))
    }

    private fun resumePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ResumeProtectionReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun refreshTile(context: Context) {
        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, GuardianTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }
}
