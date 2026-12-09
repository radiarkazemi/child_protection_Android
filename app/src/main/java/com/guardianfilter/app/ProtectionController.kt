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
import com.guardianfilter.app.tile.GuardianTileService
import com.guardianfilter.app.vpn.FilterVpnService

/**
 * Single place to turn parental protection on/off and refresh the Quick Settings tile.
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
        prefs.setProtectionFlags(web = true, apps = true)
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            true
        )
        cancelResumeAlarm(context)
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
        refreshTile(context)
    }

    fun turnOff(context: Context) {
        val prefs = GuardianApp.instance.prefs
        prefs.clearPause()
        prefs.setProtectionFlags(web = false, apps = false)
        FilterVpnService.stop(context)
        GuardianDeviceAdminReceiver.applyPackageSuspensions(
            context,
            prefs.getBlockedPackages(),
            false
        )
        cancelResumeAlarm(context)
        refreshTile(context)
    }

    /** Pause protection for a duration; auto-resume via alarm. */
    fun pauseForMinutes(context: Context, minutes: Int) {
        val prefs = GuardianApp.instance.prefs
        val until = System.currentTimeMillis() + minutes * 60_000L
        prefs.pauseUntil = until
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
