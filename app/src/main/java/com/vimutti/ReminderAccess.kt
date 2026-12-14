package com.vimutti

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import android.provider.Settings

internal data class ReminderAccess(val overlay: Boolean, val usage: Boolean) {
    val ready: Boolean get() = overlay && usage

    companion object {
        fun read(context: Context): ReminderAccess {
            val ops = context.getSystemService(AppOpsManager::class.java)
            val mode = ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
            )
            return ReminderAccess(
                Settings.canDrawOverlays(context), mode == AppOpsManager.MODE_ALLOWED,
            )
        }
    }
}
