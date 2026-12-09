package com.guardianfilter.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.guardianfilter.app.data.AdultDomainList
import com.guardianfilter.app.data.Prefs
import com.guardianfilter.app.util.LauncherHelper

class GuardianApp : Application() {
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
        createChannels()
        // Restore drawer access if an older build disabled the launcher activity.
        LauncherHelper.repair(this)
        AdultDomainList.ensureLoaded(this)
        ProtectionController.resumeIfNeeded(this)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FILTER,
                getString(R.string.channel_filter),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                getString(R.string.channel_alerts),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    companion object {
        const val CHANNEL_FILTER = "guardian_filter"
        const val CHANNEL_ALERTS = "guardian_alerts"

        lateinit var instance: GuardianApp
            private set
    }
}
