package com.guardianfilter.app.security

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.guardianfilter.app.block.AppGuardAccessibilityService

data class SecurityReport(
    val protectionOn: Boolean,
    val accessibilityOn: Boolean,
    val deviceAdminOn: Boolean,
    val blacklistMode: Boolean,
    val dnsVpnOn: Boolean,
    val launcherHidden: Boolean,
    val blockedAppCount: Int,
    val domainCount: Int
) {
    val score: Int
        get() {
            var s = 0
            if (protectionOn) s++
            if (accessibilityOn) s++
            if (deviceAdminOn) s++
            if (blacklistMode || dnsVpnOn) s++
            if (launcherHidden) s++
            if (blockedAppCount > 0) s++
            return s
        }

    val maxScore: Int = 6
}

object SecurityStatus {
    fun evaluate(context: Context): SecurityReport {
        val prefs = GuardianApp.instance.prefs
        return SecurityReport(
            protectionOn = ProtectionController.isProtectionOn(context),
            accessibilityOn = isAccessibilityEnabled(context),
            deviceAdminOn = GuardianDeviceAdminReceiver.isAdmin(context),
            blacklistMode = !prefs.useDnsVpn,
            dnsVpnOn = prefs.useDnsVpn,
            launcherHidden = prefs.launcherHidden,
            blockedAppCount = prefs.getBlockedPackages().size,
            domainCount = com.guardianfilter.app.data.AdultDomainList.domains(context).size +
                prefs.getCustomBlockedDomains().size
        )
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val expected = ComponentName(context, AppGuardAccessibilityService::class.java)
          .flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        if (enabled.split(':').any { it.equals(expected, ignoreCase = true) }) return true
        // Fallback via installed services list
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo?.serviceInfo?.packageName == context.packageName }
    }
}
