package com.guardianfilter.app.admin

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.guardianfilter.app.R

class GuardianDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, R.string.device_admin_enabled, Toast.LENGTH_LONG).show()
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Toast.makeText(context, R.string.device_admin_disabled, Toast.LENGTH_LONG).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return context.getString(R.string.device_admin_disable_warning)
    }

    companion object {
        fun component(context: Context): ComponentName =
            ComponentName(context, GuardianDeviceAdminReceiver::class.java)

        fun manager(context: Context): DevicePolicyManager =
            context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        fun isAdmin(context: Context): Boolean =
            manager(context).isAdminActive(component(context))

        fun isDeviceOwner(context: Context): Boolean =
            manager(context).isDeviceOwnerApp(context.packageName)

        /**
         * Suspend blocked packages when Device Owner is available.
         * Falls back to Accessibility overlay otherwise.
         */
        fun applyPackageSuspensions(context: Context, blocked: Set<String>, enable: Boolean) {
            if (!isDeviceOwner(context)) return
            val dpm = manager(context)
            val admin = component(context)
            try {
                val installed = context.packageManager.getInstalledApplications(0)
                    .map { it.packageName }
                    .toSet()
                val targets = blocked.filter { it in installed && it != context.packageName }
                if (targets.isNotEmpty()) {
                    dpm.setPackagesSuspended(admin, targets.toTypedArray(), enable)
                }
            } catch (_: SecurityException) {
                // Not device owner with suspension rights
            }
        }

        fun requestAdminIntent(context: Context): Intent {
            return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    context.getString(R.string.device_admin_explanation)
                )
            }
        }
    }
}
