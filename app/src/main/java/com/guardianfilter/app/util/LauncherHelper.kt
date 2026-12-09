package com.guardianfilter.app.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.guardianfilter.app.GuardianApp

object LauncherHelper {
    private const val LAUNCHER_ALIAS = "com.guardianfilter.app.LauncherAlias"

    /**
     * Call on every app start. Keeps real activities enabled and migrates
     * older builds that disabled SetupActivity (which broke One UI opens).
     */
    fun repair(context: Context) {
        val pm = context.packageManager
        val prefs = GuardianApp.instance.prefs

        // Never disable the real activities — that makes Samsung open App Info instead.
        setEnabled(context, "com.guardianfilter.app.ui.MainRouterActivity", true)
        setEnabled(context, "com.guardianfilter.app.ui.SetupActivity", true)
        setEnabled(context, "com.guardianfilter.app.ui.PinGateActivity", true)

        if (!prefs.launcherMigrationDone) {
            // Restore drawer icon for anyone stuck after the old hide-on-setup bug.
            prefs.launcherHidden = false
            prefs.launcherMigrationDone = true
        }

        applyAliasVisibility(context, hidden = prefs.launcherHidden)
        // Touch pm so launchers refresh
        try {
            pm.getComponentEnabledSetting(ComponentName(context.packageName, LAUNCHER_ALIAS))
        } catch (_: Exception) {
        }
    }

    /**
     * Hide/show the app-drawer icon by toggling only the activity-alias.
     * Quick Settings tile continues to work either way.
     */
    fun hideLauncherIcon(context: Context) {
        GuardianApp.instance.prefs.launcherHidden = true
        applyAliasVisibility(context, hidden = true)
    }

    fun showLauncherIcon(context: Context) {
        GuardianApp.instance.prefs.launcherHidden = false
        applyAliasVisibility(context, hidden = false)
    }

    private fun applyAliasVisibility(context: Context, hidden: Boolean) {
        setEnabled(context, LAUNCHER_ALIAS, enabled = !hidden)
    }

    private fun setEnabled(context: Context, className: String, enabled: Boolean) {
        val pm = context.packageManager
        val component = ComponentName(context.packageName, className)
        pm.setComponentEnabledSetting(
            component,
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP
        )
    }
}
