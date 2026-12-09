package com.guardianfilter.app.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ui.SetupActivity

object LauncherHelper {
    /**
     * After parent setup, hide the ordinary app-drawer shortcut.
     * Access remains via Quick Settings tile and Settings (Device Admin / Accessibility).
     */
    fun hideLauncherIcon(context: Context) {
        val pm = context.packageManager
        val component = ComponentName(context, SetupActivity::class.java)
        pm.setComponentEnabledSetting(
            component,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        GuardianApp.instance.prefs.launcherHidden = true
    }

    fun showLauncherIcon(context: Context) {
        val pm = context.packageManager
        val component = ComponentName(context, SetupActivity::class.java)
        pm.setComponentEnabledSetting(
            component,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        GuardianApp.instance.prefs.launcherHidden = false
    }
}
