package com.guardianfilter.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ResumeProtectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ProtectionController.resumeIfNeeded(context.applicationContext)
    }
}
