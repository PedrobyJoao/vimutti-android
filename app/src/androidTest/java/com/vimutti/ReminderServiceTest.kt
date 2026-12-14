package com.vimutti

import android.app.AppOpsManager
import android.content.Intent
import android.os.SystemClock
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun bothAccessesAreRequiredAndRevocationStopsTheForegroundService() {
        val originalOverlay = mode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW)
        val originalUsage = mode(AppOpsManager.OPSTR_GET_USAGE_STATS)
        val wasEnabled = ReminderService.enabled(context)
        ReminderService.setEnabled(context, false)
        context.stopService(Intent(context, ReminderService::class.java))
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        try {
            for (revoked in listOf("SYSTEM_ALERT_WINDOW", "GET_USAGE_STATS")) {
                appOp("SYSTEM_ALERT_WINDOW", "allow")
                appOp("GET_USAGE_STATS", "allow")
                appOp(revoked, "ignore")
                assertFalse(ReminderAccess.read(context).ready)
                assertFalse(ReminderService.start(context))

                appOp(revoked, "allow")
                assertTrue(ReminderAccess.read(context).ready)
                instrumentation.runOnMainSync {
                    ReminderService.setEnabled(context, true)
                    assertTrue(ReminderService.start(activity))
                }
                await { ReminderService.status.connected }
                assertFalse(ReminderService.status.showing)

                appOp(revoked, "ignore")
                await { !ReminderService.status.connected }
                assertNotNull(ReminderService.status.error)
                context.stopService(Intent(context, ReminderService::class.java))
                instrumentation.waitForIdleSync()
            }
        } finally {
            ReminderService.setEnabled(context, false)
            context.stopService(Intent(context, ReminderService::class.java))
            instrumentation.runOnMainSync { activity.finish() }
            appOp("SYSTEM_ALERT_WINDOW", modeName(originalOverlay))
            appOp("GET_USAGE_STATS", modeName(originalUsage))
            ReminderService.setEnabled(context, wasEnabled)
        }
    }

    private fun mode(op: String): Int {
        val ops = context.getSystemService(AppOpsManager::class.java)
        return ops.checkOpNoThrow(op, context.applicationInfo.uid, context.packageName)
    }

    private fun modeName(mode: Int): String = when (mode) {
        AppOpsManager.MODE_ALLOWED -> "allow"
        AppOpsManager.MODE_IGNORED -> "ignore"
        AppOpsManager.MODE_ERRORED -> "deny"
        AppOpsManager.MODE_FOREGROUND -> "foreground"
        else -> "default"
    }

    private fun appOp(op: String, mode: String) {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(
            "cmd appops set ${context.packageName} $op $mode",
        )
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            var satisfied = false
            instrumentation.runOnMainSync { satisfied = condition() }
            if (satisfied) return
            SystemClock.sleep(50)
        }
        fail("Service state did not change within 10 seconds")
    }
}
