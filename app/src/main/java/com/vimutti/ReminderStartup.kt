package com.vimutti

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Boot/package replacement are permitted background-start exemptions. */
class ReminderStartup : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        if (ReminderService.enabled(context) && ReminderAccess.read(context).ready) {
            ReminderService.start(context)
        }
    }
}
