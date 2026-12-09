package com.guardianfilter.app.security

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.R
import com.guardianfilter.app.ui.PinGateActivity

/**
 * Lightweight foreground watchdog while protection is on.
 * Keeps the process alive and warns if Accessibility was turned off.
 */
class GuardWatchService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val check = object : Runnable {
        override fun run() {
            if (!ProtectionController.isProtectionOn(this@GuardWatchService)) {
                stopSelf()
                return
            }
            if (!SecurityStatus.isAccessibilityEnabled(this@GuardWatchService)) {
                notifyAccessibilityMissing()
            }
            handler.postDelayed(this, 15_000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification(getString(R.string.watch_ok)))
        handler.removeCallbacks(check)
        handler.post(check)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(check)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notifyAccessibilityMissing() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(
            ALERT_ID,
            NotificationCompat.Builder(this, GuardianApp.CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(getString(R.string.watch_access_title))
                .setContentText(getString(R.string.watch_access_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openPin())
                .setAutoCancel(true)
                .build()
        )
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, GuardianApp.CHANNEL_FILTER)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openPin())
            .build()
    }

    private fun openPin(): PendingIntent =
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, PinGateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        private const val NOTIFICATION_ID = 71
        private const val ALERT_ID = 72

        fun start(context: android.content.Context) {
            val i = Intent(context, GuardWatchService::class.java)
            context.startForegroundService(i)
        }

        fun stop(context: android.content.Context) {
            context.stopService(Intent(context, GuardWatchService::class.java))
        }
    }
}
