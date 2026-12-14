package com.vimutti

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.view.WindowManager
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.LooperMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowUsageStatsManager
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.time.Duration

/** Real service, usage adapter, session and views; Android system boundaries are simulated. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36], shadows = [ReminderServiceWindowTest.CountingUsageStats::class])
@LooperMode(LooperMode.Mode.PAUSED)
class ReminderServiceWindowTest {
    private lateinit var app: Application
    private lateinit var controller: ServiceController<ReminderService>
    private val mainLooper get() = shadowOf(Looper.getMainLooper())
    private val service get() = controller.get()

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        CountingUsageStats.queries = 0
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName,
            AppOpsManager.MODE_ALLOWED,
        )
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        mainLooper.idle()
        ReminderService.setEnabled(app, true)
        controller = Robolectric.buildService(ReminderService::class.java).create()
    }

    @After fun tearDown() {
        controller.destroy()
        ReminderService.setEnabled(app, false)
        assertNull(overlay())
    }

    @Test fun `denied notifications still starts foreground service and displays dismissible overlay`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
        )

        showReminder()

        assertTrue(ReminderService.status.connected)
        val notification = checkNotNull(shadowOf(service).lastForegroundNotification)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        val window = checkNotNull(overlay())
        assertTrue(window.isAttachedToWindow)
        val params = window.layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, params.type)
        assertEquals(WindowManager.LayoutParams.MATCH_PARENT, params.width)
        assertEquals(WindowManager.LayoutParams.MATCH_PARENT, params.height)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertFalse(window.dismissButton.isEnabled)

        advance(20_000)
        advanceUntil("countdown renders Dismiss", 1_000) { window.dismissButton.isEnabled }
        assertTrue(window.dismissButton.isEnabled)
        window.dismissButton.performClick()
        assertFalse(window.isAttachedToWindow)
        assertNull(overlay())
        assertFalse(ReminderService.status.showing)
    }

    @Test fun `maps removes the active window then restores its message with continued countdown`() {
        showReminder()
        val original = checkNotNull(overlay())
        val message = original.messageView.text.toString()

        resumeActivity("com.google.android.apps.maps")
        advanceUntil("map foreground hides the reminder", 5_500) {
            ReminderService.status.mapAppActive && overlay() == null
        }
        assertTrue(ReminderService.status.mapAppActive)
        assertTrue(ReminderService.status.showing)
        assertFalse(original.isAttachedToWindow)
        assertNull(overlay())

        advance(5_000)
        resumeActivity("test.browser")
        advanceUntil("leaving maps restores the reminder", 5_500) { overlay() != null }
        val restored = checkNotNull(overlay())
        assertNotSame(original, restored)
        assertTrue(restored.isAttachedToWindow)
        assertEquals(message, restored.messageView.text.toString())
        assertEquals(ReminderLevel.MINI, ReminderService.status.activeLevel)
        // Two polls plus five seconds hidden consume about 15 of the original
        // 20 seconds. Allow rounding/render cadence, not a restarted/paused timer.
        val remaining = ReminderService.status.countdownSeconds
        assertTrue("remaining: $remaining", remaining in 4L..6L)
        assertEquals(
            app.resources.getQuantityString(
                R.plurals.reminder_dismiss_countdown, remaining.toInt(), remaining,
            ),
            restored.dismissButton.text.toString(),
        )
        assertFalse(restored.dismissButton.isEnabled)
        advanceUntil("restored countdown finishes", 6_500) { restored.dismissButton.isEnabled }
        assertTrue(restored.dismissButton.isEnabled)
    }

    @Test fun `off and locked suppress usage queries and hide the window until unlock`() {
        showReminder()
        val original = checkNotNull(overlay())
        val message = original.messageView.text.toString()
        val queriesBeforeIdle = CountingUsageStats.queries
        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))

        power.turnScreenOn(false)
        mainLooper.idle()
        assertEquals(ScreenState.OFF, ReminderService.status.screenState)
        assertFalse(original.isAttachedToWindow)
        assertNull(overlay())
        advance(10_000)
        assertEquals(queriesBeforeIdle, CountingUsageStats.queries)

        keyguard.setKeyguardLocked(true)
        power.turnScreenOn(true)
        mainLooper.idle()
        assertEquals(ScreenState.ON_AND_LOCKED, ReminderService.status.screenState)
        advance(10_000) // Includes lit-lock rechecks, not just the screen-off cancellation.
        assertEquals(queriesBeforeIdle, CountingUsageStats.queries)
        assertNull(overlay())

        keyguard.setKeyguardLocked(false)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        mainLooper.idle()
        assertTrue(CountingUsageStats.queries > queriesBeforeIdle)
        assertEquals(ScreenState.ON_AND_UNLOCKED, ReminderService.status.screenState)
        val restored = checkNotNull(overlay())
        assertTrue(restored.isAttachedToWindow)
        assertEquals(message, restored.messageView.text.toString())
        // Preserve the existing rule: hidden countdowns continue, but need explicit dismissal.
        assertEquals(0L, ReminderService.status.countdownSeconds)
        assertTrue(restored.dismissButton.isEnabled)
        assertTrue(ReminderService.status.showing)
    }

    private fun showReminder() {
        assertTrue(ReminderService.start(app))
        controller.startCommand(0, 1)
        advance(600_000)
        advanceUntil("reminder becomes due", 1_000) { overlay() != null }
        assertNull(ReminderService.status.error)
        assertEquals(20L, ReminderService.status.countdownSeconds)
        assertNotNull(overlay())
    }

    private fun advance(millis: Long) = mainLooper.idleFor(Duration.ofMillis(millis))

    private fun advanceUntil(message: String, timeoutMillis: Long, condition: () -> Boolean) {
        var waited = 0L
        while (!condition() && waited < timeoutMillis) {
            advance(50)
            waited += 50
        }
        assertTrue("$message: ${ReminderService.status}", condition())
    }

    private fun resumeActivity(app: String) {
        shadowOf(service.getSystemService(UsageStatsManager::class.java)).addEvent(
            ShadowUsageStatsManager.EventBuilder.buildEvent()
                .setEventType(UsageEvents.Event.ACTIVITY_RESUMED)
                .setPackage(app)
                .setClass("Activity")
                .setTimeStamp(System.currentTimeMillis())
                .build(),
        )
    }

    private fun overlay(): ReminderOverlay? = Shadow.extract<ShadowWindowManagerImpl>(
        service.getSystemService(WindowManager::class.java),
    ).views.filterIsInstance<ReminderOverlay>().singleOrNull()

    /** Count calls at the Android boundary while preserving realistic event query results. */
    @Implements(UsageStatsManager::class)
    class CountingUsageStats : ShadowUsageStatsManager() {
        companion object {
            var queries = 0
        }

        @Implementation
        override fun queryEvents(beginTime: Long, endTime: Long): UsageEvents {
            queries++
            return super.queryEvents(beginTime, endTime)
        }
    }
}
