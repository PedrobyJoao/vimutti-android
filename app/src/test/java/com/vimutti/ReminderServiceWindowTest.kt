package com.vimutti

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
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

    @Test fun `main screen trigger is debug only and opens the next reminder with its normal controls`() {
        controller.startCommand(0, 1)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            val button = activity.get().findViewById<Button>(R.id.debug_trigger_reminder)
            if (!BuildConfig.DEBUG) {
                assertNull(button)
                return
            }
            val trigger = checkNotNull(button)
            assertTrue(trigger.isShown)
            assertTrue(trigger.isEnabled)
            assertEquals("Trigger reminder now", trigger.text.toString())
            assertNull(overlay())
            val next = ReminderService.status.nextLevel
            assertTrue(trigger.performClick())
            deliverServiceStart()
            mainLooper.idle()

            val window = checkNotNull(overlay())
            assertTrue(window.isAttachedToWindow)
            assertTrue(window.messageView.text.toString() in ReminderMessages(app).pool())
            val params = window.layoutParams as WindowManager.LayoutParams
            assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, params.type)
            assertEquals(WindowManager.LayoutParams.MATCH_PARENT, params.width)
            assertEquals(WindowManager.LayoutParams.MATCH_PARENT, params.height)
            assertEquals(next, ReminderService.status.activeLevel)
            assertEquals("Postpone (3s)", window.postponeButton.text.toString())
            assertEquals("Dismiss (20s)", window.dismissButton.text.toString())
            assertFalse(window.dismissButton.isEnabled)
            advance(20_000)
            advanceUntil("countdown enables Dismiss", 1_000) { window.dismissButton.isEnabled }
            window.dismissButton.performClick()
            assertNull(overlay())
            assertEquals(580L, ReminderService.status.remainingSeconds)
        } finally {
            activity.pause().stop().destroy()
        }
    }

    @Test fun `release ignores even an explicit trigger action sent to the service`() {
        assumeFalse(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        ReminderService.triggerNow(app)
        assertNull(shadowOf(app).nextStartedService)
        val intent = Intent(app, ReminderService::class.java)
            .setAction("com.vimutti.action.DEBUG_TRIGGER_REMINDER")
        service.onStartCommand(intent, 0, 2)

        assertNull(overlay())
        assertEquals(600L, ReminderService.status.remainingSeconds)
    }

    @Test fun `trigger leaves an existing reminder and its countdown intact`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        advance(600_000)
        val window = checkNotNull(overlay())
        advance(4_000)

        triggerNow()

        assertSame(window, overlay())
        assertEquals("Dismiss (16s)", window.dismissButton.text.toString())
    }

    @Test fun `trigger leaves a postponed reminder at its original deadline`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        advance(600_000)
        val window = checkNotNull(overlay())
        advance(3_000)
        assertTrue(window.postponeButton.isEnabled)
        window.postponeButton.performClick()
        advance(5_000)

        triggerNow()

        assertEquals(25L, ReminderService.status.remainingSeconds)
        advance(24_999)
        assertNull(overlay())
        advance(1)
        val restored = checkNotNull(overlay())
        assertEquals(window.messageView.text, restored.messageView.text)
        assertEquals(View.GONE, restored.postponeButton.visibility)
        assertEquals("Dismiss (20s)", restored.dismissButton.text.toString())
    }

    @Test fun `preview postpones once and dismisses without advancing or resetting any scheduled tier`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        val miniDeadline = SystemClock.elapsedRealtime() + 600_000
        triggerNow()
        val original = checkNotNull(overlay())
        advance(3_000)
        assertTrue(original.postponeButton.isEnabled)
        original.postponeButton.performClick()
        assertFalse(original.isAttachedToWindow)
        advance(5_000)
        triggerNow() // A repeat trigger cannot reopen or extend a postponed preview.
        advance(24_999)
        assertNull(overlay())
        advance(1)
        val restored = checkNotNull(overlay())
        assertEquals(original.messageView.text, restored.messageView.text)
        assertEquals(View.GONE, restored.postponeButton.visibility)
        assertEquals("Dismiss (20s)", restored.dismissButton.text.toString())
        advance(20_000)
        restored.dismissButton.performClick()
        assertNull(overlay())
        advanceTo(miniDeadline - 545_000)
        assertEquals(545L, ReminderService.status.remainingSeconds)

        // Long is due after 1,800 seconds of active use, not after the preview
        // plus two Minis. Time in the preview is active use; two real 20s breaks are not.
        advanceTo(miniDeadline - 1_000)
        assertNull(overlay())
        advanceTo(miniDeadline)
        repeat(2) {
            assertEquals(ReminderLevel.MINI, ReminderService.status.activeLevel)
            val mini = checkNotNull(overlay())
            assertEquals(View.VISIBLE, mini.postponeButton.visibility)
            advance(20_000)
            mini.dismissButton.performClick()
            if (it == 0) advance(600_000)
        }
        advance(599_000)
        assertNull(overlay())
        triggerNow()
        val longPreview = checkNotNull(overlay())
        assertEquals(ReminderLevel.LONG, ReminderService.status.activeLevel)
        assertEquals("Dismiss (5m0s)", longPreview.dismissButton.text.toString())
        advance(1_000)
        assertNotSame(longPreview, overlay())
        assertEquals(ReminderLevel.LONG, ReminderService.status.activeLevel)
        assertEquals("Dismiss (5m0s)", checkNotNull(overlay()).dismissButton.text.toString())
    }

    @Test fun `real warning stays active during a preview and real due reminder replaces the window`() {
        assumeTrue(BuildConfig.DEBUG)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        val startedAt = SystemClock.elapsedRealtime()
        advance(539_000)
        triggerNow()
        val preview = checkNotNull(overlay())
        assertNull(advanceNotification())
        advanceTo(startedAt + 540_000)
        val warning = checkNotNull(advanceNotification())
        advanceTo(startedAt + 599_000)
        assertSame(warning, advanceNotification())
        assertSame(preview, overlay())
        advanceTo(startedAt + 600_000)
        val real = checkNotNull(overlay())
        assertNotSame(preview, real)
        assertFalse(preview.isAttachedToWindow)
        assertNull(advanceNotification())
        assertEquals("Dismiss (20s)", real.dismissButton.text.toString())
    }

    @Test fun `real reminder discards a postponed preview before the preview can return`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        val startedAt = SystemClock.elapsedRealtime()
        advance(575_000)
        triggerNow()
        val preview = checkNotNull(overlay())
        advance(3_000)
        preview.postponeButton.performClick() // Preview would return at 608s.
        advanceTo(startedAt + 599_000)
        assertNull(overlay())
        advanceTo(startedAt + 600_000)
        val real = checkNotNull(overlay())
        assertEquals("Dismiss (20s)", real.dismissButton.text.toString())
        assertEquals(View.VISIBLE, real.postponeButton.visibility)
        advance(20_000)
        real.dismissButton.performClick()
        assertNull(overlay())
        assertFalse(ReminderService.status.showing)
        assertEquals(600L, ReminderService.status.remainingSeconds)
    }

    @Test fun `a brief Maps visit changes real warning and reminder deadlines identically with or without preview`() {
        assumeTrue(BuildConfig.DEBUG)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        fun run(withPreview: Boolean): Pair<Long, Long> {
            resumeActivity("test.browser")
            advance(1)
            controller.startCommand(0, 1)
            val start = SystemClock.elapsedRealtime()
            advanceTo(start + 1_000)
            if (withPreview) triggerNow()
            advanceTo(start + 4_200)
            if (withPreview) {
                val original = checkNotNull(overlay())
                assertTrue(original.postponeButton.isEnabled)
                original.postponeButton.performClick()
            }
            assertNull(overlay())

            // Only the scheduled 5s poll should detect Maps. Moving the poll by
            // even a second would miss the visit and bring the real reminder forward.
            advanceTo(start + 4_500)
            resumeActivity("com.google.android.apps.maps")
            advanceTo(start + 5_000)
            assertTrue(ReminderService.status.idleAppActive)
            advanceTo(start + 5_500)
            resumeActivity("test.browser")
            advanceTo(start + 10_000)
            assertFalse(ReminderService.status.idleAppActive)

            advanceTo(start + 55_000)
            if (withPreview) {
                val restored = checkNotNull(overlay())
                assertEquals(View.GONE, restored.postponeButton.visibility)
                assertTrue(restored.dismissButton.isEnabled)
                restored.dismissButton.performClick()
            }
            assertNull(overlay())
            advanceTo(start + 549_999)
            assertNull(advanceNotification())
            advance(1)
            assertNotNull(advanceNotification())
            val warningAt = SystemClock.elapsedRealtime() - start
            advanceTo(start + 609_999)
            assertNull(overlay())
            advance(1)
            assertEquals(ReminderLevel.MINI, ReminderService.status.activeLevel)
            assertNotNull(overlay())
            return warningAt to (SystemClock.elapsedRealtime() - start)
        }

        val baseline = run(withPreview = false)
        controller.destroy()
        controller = Robolectric.buildService(ReminderService::class.java).create()
        assertEquals(baseline, run(withPreview = true))
    }

    @Test fun `off-cycle preview hides at the real Maps poll and resumes at the next active poll`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        val start = SystemClock.elapsedRealtime()
        advanceTo(start + 1_000)
        triggerNow()
        val original = checkNotNull(overlay())
        advanceTo(start + 2_000)
        resumeActivity("com.google.android.apps.maps")

        advanceTo(start + 4_999)
        assertSame(original, overlay())
        advance(1)
        assertTrue(ReminderService.status.idleAppActive)
        assertNull(overlay())
        assertFalse(original.isAttachedToWindow)

        advanceTo(start + 6_000)
        resumeActivity("test.browser")
        advanceTo(start + 9_999)
        assertNull(overlay())
        advance(1)
        val restored = checkNotNull(overlay())
        assertFalse(ReminderService.status.idleAppActive)
        assertEquals(original.messageView.text, restored.messageView.text)
        // About nine seconds elapsed since the original attachment, including time hidden in Maps.
        assertTrue(ReminderService.status.countdownSeconds in 11L..12L)
    }

    @Test fun `postponed preview does not return after full idle recovery`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        triggerNow()
        advance(3_000)
        checkNotNull(overlay()).postponeButton.performClick()
        assertNull(overlay())

        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        power.turnScreenOn(false)
        mainLooper.idle()
        advance(600_000)
        power.turnScreenOn(true)
        mainLooper.idle()

        assertNull(overlay())
        assertEquals(600L, ReminderService.status.remainingSeconds)
        assertTrue(ReminderService.status.canTriggerNow)
    }

    @Test fun `trigger does not queue a reminder while locked or while an idle app is active`() {
        assumeTrue(BuildConfig.DEBUG)
        controller.startCommand(0, 1)
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
        keyguard.setKeyguardLocked(true)
        triggerNow()
        assertNull(overlay())

        keyguard.setKeyguardLocked(false)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        mainLooper.idle()
        assertNull(overlay())

        resumeActivity("com.google.android.apps.maps")
        advanceUntil("the regular poll detects maps", 5_500) { ReminderService.status.idleAppActive }
        triggerNow()
        assertNull(overlay())
        resumeActivity("test.browser")
        advanceUntil("leaving maps resumes active use", 5_500) { !ReminderService.status.idleAppActive }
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
        assertTrue(window.messageView.text.toString() in ReminderMessages(app).pool())
        assertTrue(window.isAttachedToWindow)
        assertNull(advanceNotification())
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

    @Test fun `advance notification is separate from service notification and clears when reminder starts`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        val leadTime = ReminderConfig.ADVANCE_WARNING_MILLIS
        advance(ReminderConfig.SCHEDULE.mini.intervalMillis - leadTime - 1)
        assertNull(advanceNotification())
        advance(1)
        val warning = checkNotNull(advanceNotification())
        assertTrue(
            checkNotNull(warning.extras.getString(Notification.EXTRA_TITLE))
                .contains(app.getString(R.string.reminder_level_mini)),
        )
        val manager = app.getSystemService(NotificationManager::class.java)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, manager.getNotificationChannel(warning.channelId).importance)
        assertTrue(warning.flags and Notification.FLAG_ONGOING_EVENT == 0)
        assertNotNull(warning.contentIntent)
        advance(5_000)
        assertSame(warning, advanceNotification())
        advance(leadTime - 5_000)
        assertNotNull(overlay())
        assertNull(advanceNotification())
        assertNotNull(shadowOf(service).lastForegroundNotification)
    }

    @Test fun `advance notification text includes the supplied duration`() {
        assertEquals(
            app.getString(R.string.advance_notification_text, "30 seconds"),
            advanceNotificationText(app, 30),
        )
    }

    @Test fun `advance notification title describes configured lead times and break types`() {
        val cases = listOf(
            Triple(ReminderLevel.MINI, 1_000L, "1 second"),
            Triple(ReminderLevel.LONG, 30_000L, "30 seconds"),
            Triple(ReminderLevel.MINI, 60_000L, "1 minute"),
            Triple(ReminderLevel.REST, 120_000L, "2 minutes"),
            Triple(ReminderLevel.REST, 3_600_000L, "1 hour"),
        )
        val labels = mapOf(
            ReminderLevel.MINI to R.string.reminder_level_mini,
            ReminderLevel.LONG to R.string.reminder_level_long,
            ReminderLevel.REST to R.string.reminder_level_rest,
        )
        for ((level, leadTime, duration) in cases) {
            assertEquals(
                app.getString(R.string.advance_notification_title, app.getString(labels.getValue(level)), duration),
                advanceNotificationTitle(app, level, leadTime),
            )
        }
    }

    @Test fun `dismissing warning does not cause polling to post it again`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        advance(540_000)
        assertNotNull(advanceNotification())
        app.getSystemService(NotificationManager::class.java).cancel(2)
        advance(10_000)
        assertNull(advanceNotification())
    }

    @Test fun `idle clears stale warning and active use after recovery warns again`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        advance(540_000)
        assertNotNull(advanceNotification())
        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        power.turnScreenOn(false)
        mainLooper.idle()
        assertNull(advanceNotification())
        advance(60_000)
        assertNull(advanceNotification())
        power.turnScreenOn(true)
        mainLooper.idle()
        // 60s idle cancels 60 of the 540s used; 120s now remain.
        assertEquals(120L, ReminderService.status.remainingSeconds)
        advance(59_999)
        assertNull(advanceNotification())
        advance(1)
        assertNotNull(advanceNotification())
        controller.destroy()
        assertNull(advanceNotification())
        controller = Robolectric.buildService(ReminderService::class.java).create()
        controller.startCommand(0, 2)
        assertNull(advanceNotification())
    }

    @Test fun `maps suppress advance warnings while reminder timing recovers`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        advance(530_000)
        resumeActivity("com.google.android.apps.maps")
        advanceUntil("maps is detected before the warning threshold", 5_500) {
            ReminderService.status.idleAppActive
        }
        assertTrue(ReminderService.status.idleAppActive)
        assertNull(advanceNotification())
        advance(60_000)
        assertNull(advanceNotification())
        assertNull(overlay())
        resumeActivity("test.browser")
        advanceUntil("leaving maps resumes active use", 5_500) {
            !ReminderService.status.idleAppActive
        }
        assertFalse(ReminderService.status.idleAppActive)
        assertNull(advanceNotification())
        advanceUntil("recovered timer reaches warning threshold", 75_000) { advanceNotification() != null }
    }

    @Test fun `notification denial skips warning without interrupting reminder timing`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        advance(540_000)
        assertNull(advanceNotification())
        assertTrue(ReminderService.status.connected)
        assertEquals(60L, ReminderService.status.remainingSeconds)
        advance(60_000)
        assertNotNull(overlay())
        assertNull(ReminderService.status.error)
    }

    @Test fun `revoking notification permission clears warning without stopping reminders`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.startCommand(0, 1)
        advance(540_000)
        assertNotNull(advanceNotification())
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        advance(5_000)
        assertNull(advanceNotification())
        assertTrue(ReminderService.status.connected)
        advance(55_000)
        assertNotNull(overlay())
    }

    @Test fun `banking removes the active window then restores its message with continued countdown`() {
        showReminder()
        val original = checkNotNull(overlay())
        val message = original.messageView.text.toString()

        resumeActivity("com.nu.production")
        advanceUntil("bank foreground hides the reminder", 5_500) {
            ReminderService.status.idleAppActive && overlay() == null
        }
        assertTrue(ReminderService.status.idleAppActive)
        assertTrue(ReminderService.status.showing)
        assertFalse(original.isAttachedToWindow)
        assertNull(overlay())

        advance(5_000)
        resumeActivity("test.browser")
        advanceUntil("leaving banking restores the reminder", 5_500) { overlay() != null }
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
            "Dismiss (${remaining}s)",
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

    @Test fun `fresh reminder displays both countdowns and enables each action independently`() {
        showReminder()
        val window = checkNotNull(overlay())
        assertEquals(View.VISIBLE, window.postponeButton.visibility)
        assertEquals(View.VISIBLE, window.dismissButton.visibility)
        assertFalse(window.postponeButton.isEnabled)
        assertFalse(window.dismissButton.isEnabled)
        assertEquals("Postpone (3s)", window.postponeButton.text.toString())
        assertEquals("Dismiss (20s)", window.dismissButton.text.toString())
        assertEquals("Postpone (3 seconds)", window.postponeButton.contentDescription?.toString())
        assertEquals("Dismiss (20 seconds)", window.dismissButton.contentDescription?.toString())
        advance(2_000)
        assertFalse(window.postponeButton.isEnabled)
        assertEquals("Postpone (1s)", window.postponeButton.text.toString())
        assertEquals("Postpone (1 second)", window.postponeButton.contentDescription?.toString())
        assertEquals("Dismiss (18s)", window.dismissButton.text.toString())
        advanceUntil("Postpone enables after the initial delay", 1_200) {
            window.postponeButton.isEnabled
        }
        assertEquals("Postpone", window.postponeButton.text.toString())
        assertNull(window.postponeButton.contentDescription)
        assertFalse(window.dismissButton.isEnabled)
        advance(9_000)
        assertEquals(View.VISIBLE, window.postponeButton.visibility)
        advanceUntil("Postpone hides at the end of its window", 1_200) {
            window.postponeButton.visibility == View.GONE
        }
        assertEquals(View.GONE, window.postponeButton.visibility)
        assertEquals(View.VISIBLE, window.dismissButton.visibility)
        assertFalse(window.dismissButton.isEnabled)
        assertEquals(7L, ReminderService.status.countdownSeconds)
        window.postponeButton.performClick()
        assertSame(window, overlay())
        advanceUntil("Dismiss reaches the last second of its original countdown", 6_200) {
            window.dismissButton.text.toString() == "Dismiss (1s)"
        }
        assertEquals("Dismiss (1 second)", window.dismissButton.contentDescription?.toString())
        advanceUntil("the original countdown finishes without restarting", 1_200) {
            window.dismissButton.isEnabled
        }
        assertTrue(window.dismissButton.isEnabled)
        assertEquals("Dismiss", window.dismissButton.text.toString())
        assertNull(window.dismissButton.contentDescription)
    }

    @Test @Config(qualifiers = "es")
    fun `fresh countdowns use Spanish action labels`() {
        showReminder()
        val window = checkNotNull(overlay())
        assertEquals("Posponer (3s)", window.postponeButton.text.toString())
        assertEquals("Cerrar (20s)", window.dismissButton.text.toString())
        assertEquals("Posponer (3 segundos)", window.postponeButton.contentDescription?.toString())
        assertEquals("Cerrar (20 segundos)", window.dismissButton.contentDescription?.toString())
    }

    @Test @Config(qualifiers = "pt-rBR")
    fun `fresh countdowns use Brazilian Portuguese action labels`() {
        showReminder()
        val window = checkNotNull(overlay())
        assertEquals("Adiar (3s)", window.postponeButton.text.toString())
        assertEquals("Dispensar (20s)", window.dismissButton.text.toString())
        assertEquals("Adiar (3 segundos)", window.postponeButton.contentDescription?.toString())
        assertEquals("Dispensar (20 segundos)", window.dismissButton.contentDescription?.toString())
    }

    @Test fun `postpone immediately hides window and returns same message with full countdown only once`() {
        showReminder()
        val original = checkNotNull(overlay())
        val message = original.messageView.text.toString()
        advance(3_000)
        original.postponeButton.performClick()
        assertFalse(original.isAttachedToWindow)
        assertNull(overlay())
        assertFalse(ReminderService.status.showing)
        assertEquals(ReminderLevel.MINI, ReminderService.status.nextLevel)
        assertEquals(30L, ReminderService.status.remainingSeconds)
        assertNull(advanceNotification())
        original.postponeButton.performClick() // Detached duplicate must not extend the delay.
        advance(29_999)
        assertNull(overlay())
        advance(1)
        val restored = checkNotNull(overlay())
        assertEquals(message, restored.messageView.text.toString())
        assertEquals(ReminderLevel.MINI, ReminderService.status.activeLevel)
        assertEquals(20L, ReminderService.status.countdownSeconds)
        assertEquals(View.GONE, restored.postponeButton.visibility)
        assertEquals(View.VISIBLE, restored.dismissButton.visibility)
        assertFalse(restored.dismissButton.isEnabled)
        advance(20_000)
        restored.dismissButton.performClick()
        assertNull(overlay())
        advance(600_000)
        val next = checkNotNull(overlay())
        assertEquals(View.VISIBLE, next.postponeButton.visibility)
        assertFalse(next.postponeButton.isEnabled)

        advanceUntil("replacement allows postponing", 3_200) { next.postponeButton.isEnabled }
        original.postponeButton.performClick()
        assertSame(next, overlay())

        advanceUntil("replacement allows dismissing", 17_200) { next.dismissButton.isEnabled }
        restored.dismissButton.performClick()
        assertSame(next, overlay())
        next.dismissButton.performClick()
        assertNull(overlay())
    }

    @Test
    @Config(shadows = [FailingWindowManager::class])
    fun `failed creation of returning postponed window preserves identity and full countdown until retry`() {
        showReminder()
        val original = checkNotNull(overlay())
        val message = original.messageView.text.toString()
        advance(3_000)
        original.postponeButton.performClick()
        val windows = Shadow.extract<FailingWindowManager>(
            service.getSystemService(WindowManager::class.java),
        )
        windows.failReminderWindows = true

        advance(30_000)
        assertNull(overlay())
        assertEquals(app.getString(R.string.overlay_failed), ReminderService.status.error)
        assertFalse(ReminderService.status.showing)
        advance(10_000)
        assertNull(overlay())
        assertTrue("window creation was retried while unavailable", windows.failedAdds >= 2)

        windows.failReminderWindows = false
        advanceUntil("returning reminder displays after a successful retry", 5_500) { overlay() != null }
        val restored = checkNotNull(overlay())
        assertEquals(message, restored.messageView.text.toString())
        assertEquals(ReminderLevel.MINI, ReminderService.status.activeLevel)
        assertNull(ReminderService.status.error)
        assertEquals(20L, ReminderService.status.countdownSeconds)
        assertEquals(View.GONE, restored.postponeButton.visibility)
        assertFalse(restored.postponeButton.isEnabled)
        assertEquals(View.VISIBLE, restored.dismissButton.visibility)
        assertFalse(restored.dismissButton.isEnabled)

        advance(19_200) // Include a rendering tick within the final second.
        assertFalse(restored.dismissButton.isEnabled)
        assertEquals(1L, ReminderService.status.countdownSeconds)
        advanceUntil("the full restarted countdown finishes", 1_000) { restored.dismissButton.isEnabled }
    }

    @Test fun `recreating unused postpone window preserves original enable and expiry times`() {
        showReminder()
        val appearedAt = SystemClock.elapsedRealtime()
        val original = checkNotNull(overlay())
        val message = original.messageView.text.toString()
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
        advance(1_000)
        keyguard.setKeyguardLocked(true)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        mainLooper.idle()
        assertFalse(original.isAttachedToWindow)
        assertNull(overlay())

        advance(1_000)
        keyguard.setKeyguardLocked(false)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        mainLooper.idle()
        val restored = checkNotNull(overlay())
        assertNotSame(original, restored)
        assertEquals(message, restored.messageView.text.toString())
        assertEquals(View.VISIBLE, restored.postponeButton.visibility)
        assertFalse(restored.postponeButton.isEnabled)
        assertEquals(View.VISIBLE, restored.dismissButton.visibility)
        assertEquals("Postpone (1s)", restored.postponeButton.text.toString())
        assertEquals("Dismiss (18s)", restored.dismissButton.text.toString())
        assertEquals(18L, ReminderService.status.countdownSeconds)

        // Three seconds from the original appearance, not the recreation.
        advanceUntil("Postpone enables on its original schedule", 1_200) {
            restored.postponeButton.isEnabled
        }
        advance(appearedAt + 12_000 - SystemClock.elapsedRealtime())
        assertEquals(View.VISIBLE, restored.postponeButton.visibility)
        assertTrue(restored.postponeButton.isEnabled)
        // Allow one rendering tick after the original thirteen-second expiry.
        advance(1_200)
        assertEquals(View.GONE, restored.postponeButton.visibility)
        assertEquals(View.VISIBLE, restored.dismissButton.visibility)
        assertFalse(restored.dismissButton.isEnabled)
        assertEquals(7L, ReminderService.status.countdownSeconds)
    }

    @Test fun `postponed reminder waits through screen off and lock then returns without another postpone`() {
        showReminder()
        val message = checkNotNull(overlay()).messageView.text.toString()
        advance(3_000)
        checkNotNull(overlay()).postponeButton.performClick()
        val queries = CountingUsageStats.queries
        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
        power.turnScreenOn(false)
        mainLooper.idle()
        advance(30_000)
        assertNull(overlay())
        assertEquals(queries, CountingUsageStats.queries)
        keyguard.setKeyguardLocked(true)
        power.turnScreenOn(true)
        mainLooper.idle()
        advance(5_000)
        assertNull(overlay())
        assertEquals(queries, CountingUsageStats.queries)
        keyguard.setKeyguardLocked(false)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        mainLooper.idle()
        val restored = checkNotNull(overlay())
        assertEquals(message, restored.messageView.text.toString())
        assertEquals(20L, ReminderService.status.countdownSeconds)
        assertEquals(View.GONE, restored.postponeButton.visibility)
        // Recreate the returned window once more; the used state belongs to the reminder.
        power.turnScreenOn(false)
        mainLooper.idle()
        advance(1_000)
        power.turnScreenOn(true)
        mainLooper.idle()
        assertEquals(View.GONE, checkNotNull(overlay()).postponeButton.visibility)
        assertEquals(19L, ReminderService.status.countdownSeconds)
    }

    @Test fun `postponed reminder stays hidden in maps after elapsed deadline then returns in full`() {
        showReminder()
        advance(3_000)
        val message = checkNotNull(overlay()).messageView.text.toString()
        checkNotNull(overlay()).postponeButton.performClick()
        resumeActivity("com.google.android.apps.maps")
        advanceUntil("maps is detected", 5_500) { ReminderService.status.idleAppActive }
        advance(30_000)
        assertNull(overlay())
        resumeActivity("test.browser")
        advanceUntil("postponed reminder returns after maps", 5_500) { overlay() != null }
        val restored = checkNotNull(overlay())
        assertEquals(message, restored.messageView.text.toString())
        assertEquals(20L, ReminderService.status.countdownSeconds)
        assertEquals(View.GONE, restored.postponeButton.visibility)
    }

    @Test fun `long screen off recovery cancels postponed reminder instead of restoring it`() {
        showReminder()
        advance(3_000)
        checkNotNull(overlay()).postponeButton.performClick()
        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        power.turnScreenOn(false)
        mainLooper.idle()
        advance(600_000)
        power.turnScreenOn(true)
        mainLooper.idle()
        assertNull(overlay())
        assertFalse(ReminderService.status.showing)
        assertEquals(600L, ReminderService.status.remainingSeconds)
        advance(600_000)
        assertEquals(View.VISIBLE, checkNotNull(overlay()).postponeButton.visibility)
    }

    @Test fun `settings change applies at next reminder without resetting timer or changing active message`() {
        controller.startCommand(0, 1)
        advance(300_000)
        val remaining = ReminderService.status.remainingSeconds
        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        settings.get().findViewById<View>(R.id.message_mode_mindfulness).performClick()
        assertEquals(remaining, ReminderService.status.remainingSeconds)
        advance(299_000)
        assertNull(overlay())
        advance(1_000)
        val window = checkNotNull(overlay())
        val text = window.messageView.text.toString()
        assertTrue(text in app.resources.getStringArray(R.array.breathing_messages))

        settings.get().findViewById<View>(R.id.message_mode_normal).performClick()
        advance(1_000)
        assertSame(window, overlay())
        assertEquals(text, window.messageView.text.toString())
        assertEquals(19L, ReminderService.status.countdownSeconds)
        // Hiding and restoring the active reminder must also retain its text.
        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        power.turnScreenOn(false)
        mainLooper.idle()
        power.turnScreenOn(true)
        mainLooper.idle()
        assertEquals(text, checkNotNull(overlay()).messageView.text.toString())
        settings.pause().stop().destroy()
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

    private fun triggerNow() {
        ReminderService.triggerNow(app)
        deliverServiceStart()
    }

    private fun deliverServiceStart() {
        val intent = checkNotNull(shadowOf(app).nextStartedService)
        service.onStartCommand(intent, 0, 2)
    }

    private fun advance(millis: Long) = mainLooper.idleFor(Duration.ofMillis(millis))

    private fun advanceTo(timestamp: Long) = advance(timestamp - SystemClock.elapsedRealtime())

    private fun advanceNotification(): Notification? =
        shadowOf(app.getSystemService(NotificationManager::class.java)).getNotification(2)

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
                .setTimeStamp(SystemClock.elapsedRealtime())
                .build(),
        )
    }

    private fun overlay(): ReminderOverlay? = Shadow.extract<ShadowWindowManagerImpl>(
        service.getSystemService(WindowManager::class.java),
    ).views.filterIsInstance<ReminderOverlay>().singleOrNull()

    @Implements(className = "android.view.WindowManagerImpl", isInAndroidSdk = false)
    class FailingWindowManager : ShadowWindowManagerImpl() {
        var failReminderWindows = false
        var failedAdds = 0
            private set

        @Implementation
        override fun addView(view: View, layoutParams: ViewGroup.LayoutParams) {
            if (view is ReminderOverlay && failReminderWindows) {
                failedAdds++
                throw WindowManager.BadTokenException("Simulated overlay creation failure")
            }
            super.addView(view, layoutParams)
        }
    }

    /** Host wall time does not advance with Robolectric's looper. Use the
     * simulated clock for event publication and exclusive query boundaries. */
    @Implements(UsageStatsManager::class)
    class CountingUsageStats : ShadowUsageStatsManager() {
        companion object {
            var queries = 0
        }

        private var queriedUntil = 0L

        @Implementation
        override fun queryEvents(beginTime: Long, endTime: Long): UsageEvents {
            queries++
            val now = SystemClock.elapsedRealtime()
            val events = super.queryEvents(queriedUntil, now)
            queriedUntil = now
            return events
        }
    }
}
