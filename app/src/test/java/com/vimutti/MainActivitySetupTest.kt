package com.vimutti

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.Application
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Looper
import android.os.Process
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.android.controller.ActivityController
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowPopupMenu
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowToast
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class MainActivitySetupTest {
    private lateinit var app: Application
    private var service: ServiceController<ReminderService>? = null

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        ReminderService.setEnabled(app, false)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        access(overlay = false, usage = false)
    }

    @After fun tearDown() {
        service?.destroy()
    }

    private fun access(overlay: Boolean, usage: Boolean) {
        ShadowSettings.setCanDrawOverlays(overlay)
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName,
            if (usage) AppOpsManager.MODE_ALLOWED else AppOpsManager.MODE_IGNORED,
        )
    }

    private fun Activity.click(id: Int) = findViewById<View>(id).performClick()

    private fun refreshUi() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
    }

    private fun runningActivity(): ActivityController<MainActivity> {
        access(overlay = true, usage = true)
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        service = Robolectric.buildService(ReminderService::class.java).create().startCommand(0, 1)
        refreshUi()
        assertTrue(ReminderService.status.connected)
        return activity
    }

    @Test fun `displayed schedule includes Mini and Long but not disabled Rest`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val schedule = activity.findViewById<TextView>(R.id.reminder_levels).text.toString()
        assertTrue(schedule.contains(activity.getString(R.string.reminder_level_mini)))
        assertTrue(schedule.contains(activity.getString(R.string.reminder_level_long)))
        assertFalse(schedule.contains(activity.getString(R.string.reminder_level_rest)))
        assertEquals(2, schedule.lines().size)
        controller.pause().stop().destroy()
    }

    @Test fun `returning after allowing overlay updates setup without opening usage settings`() {
        checkSetupInOrder(overlayFirst = true)
    }

    @Test fun `usage access can be allowed first and reminders start without notifications`() {
        checkSetupInOrder(overlayFirst = false)
    }

    private fun checkSetupInOrder(overlayFirst: Boolean) {
        denyAfterPreviousPrompt()
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
        notifications.setNotificationsEnabled(false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val overlay = activity.findViewById<TextView>(R.id.manage_overlay)
        val usage = activity.findViewById<TextView>(R.id.manage_usage)
        val notificationRow = activity.findViewById<TextView>(R.id.manage_notifications)
        val instruction = activity.findViewById<TextView>(R.id.permission_instruction)
        val status = activity.findViewById<TextView>(R.id.reminder_status)
        assertTrue(overlay.isShown && usage.isShown && notificationRow.isShown)
        assertEquals("Display over other apps · Not allowed ↗", overlay.text.toString())
        assertEquals("Usage Access · Not allowed ↗", usage.text.toString())
        assertEquals("Notifications (optional but recommended) · Not allowed ↗", notificationRow.text.toString())
        assertTrue(instruction.isShown)
        assertFalse(status.isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertNull(shadowOf(app).nextStartedService)

        val first = if (overlayFirst) overlay else usage
        val second = if (overlayFirst) usage else overlay
        first.performClick()
        assertEquals(if (overlayFirst) Settings.ACTION_MANAGE_OVERLAY_PERMISSION else Settings.ACTION_USAGE_ACCESS_SETTINGS,
            shadowOf(activity).nextStartedActivity.action)
        controller.pause()
        access(overlay = overlayFirst, usage = !overlayFirst)
        // Allowing notifications does not replace the other required grant.
        notifications.setNotificationsEnabled(true)
        controller.resume()
        assertTrue(instruction.isShown)
        assertFalse(status.isShown)
        assertTrue(first.text.toString().endsWith(" · Allowed ↗"))
        assertTrue(second.text.toString().endsWith(" · Not allowed ↗"))
        assertTrue(notificationRow.text.toString().endsWith(" · Allowed ↗"))
        assertNull(shadowOf(activity).nextStartedActivity)
        assertFalse(ReminderService.enabled(app))
        assertNull(shadowOf(app).nextStartedService)

        second.performClick()
        assertEquals(if (overlayFirst) Settings.ACTION_USAGE_ACCESS_SETTINGS else Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            shadowOf(activity).nextStartedActivity.action)
        controller.pause()
        access(overlay = true, usage = true)
        notifications.setNotificationsEnabled(false)
        controller.resume()
        assertTrue(ReminderService.enabled(app))
        assertEquals(ReminderService::class.java.name,
            shadowOf(app).nextStartedService.component?.className)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertFalse(instruction.isShown)
        assertTrue(overlay.isShown && usage.isShown && notificationRow.isShown)
        assertEquals("Display over other apps · Allowed ↗", overlay.text.toString())
        assertEquals("Usage Access · Allowed ↗", usage.text.toString())
        assertTrue(notificationRow.text.toString().endsWith(" · Not allowed ↗"))
        controller.pause().stop().destroy()
    }

    @Test fun `returning without a grant does not reopen settings and the permission remains tappable`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.click(R.id.manage_overlay)
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            shadowOf(activity).nextStartedActivity.action)
        controller.pause().resume()
        assertNull(shadowOf(activity).nextStartedActivity)
        assertNull(shadowOf(app).nextStartedService)
        assertFalse(ReminderService.enabled(app))
        activity.click(R.id.manage_overlay)
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            shadowOf(activity).nextStartedActivity.action)
        controller.pause().stop().destroy()
    }

    @Test fun `opening with existing required grants starts reminders automatically`() {
        access(overlay = true, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertTrue(ReminderService.enabled(app))
        assertNotNull(shadowOf(app).nextStartedService)
        refreshUi()
        assertNull(shadowOf(app).nextStartedService)
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        controller.pause().stop().destroy()
    }

    @Test fun `first launch asks about notifications before any required grants and never repeats automatically`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNull(shadowOf(app).nextStartedService)
        assertArrayEquals(arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            shadowOf(activity).lastRequestedPermission.requestedPermissions)
        // No grant (including dismissing the system dialog), then recreate the activity.
        controller.recreate()
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        controller.pause().stop().destroy()
    }

    @Test fun `already asked installs keep the manual notifications row without a new prompt`() {
        denyAfterPreviousPrompt()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNull(shadowOf(activity).lastRequestedPermission)
        assertTrue(activity.findViewById<View>(R.id.manage_notifications).isShown)
        activity.click(R.id.manage_notifications)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        controller.pause().stop().destroy()
    }

    @Test fun `revoking notifications after a first open with permission does not trigger an automatic prompt`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        assertTrue(controller.get().findViewById<View>(R.id.manage_notifications).isShown)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.recreate()
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        controller.pause().stop().destroy()
    }

    private fun denyAfterPreviousPrompt() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.getSharedPreferences("MainActivity", Activity.MODE_PRIVATE).edit()
            .putBoolean("notifications_asked", true).commit()
    }

    @Config(sdk = [26, 32])
    @Test fun `older Android uses notification settings without asking for runtime permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNull(shadowOf(activity).lastRequestedPermission)
        activity.click(R.id.manage_notifications)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        controller.pause().stop().destroy()
    }
    @Test fun `revoked access never restarts reminders or opens settings on resume`() {
        access(overlay = true, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(shadowOf(app).nextStartedService)
        access(overlay = true, usage = false)
        controller.pause().resume()
        assertNull(shadowOf(app).nextStartedService)
        assertNull(shadowOf(controller.get()).nextStartedActivity)
        access(overlay = false, usage = true)
        controller.pause().resume()
        assertNull(shadowOf(app).nextStartedService)
        controller.pause().stop().destroy()
    }

    @Test fun `how stays expanded after recreation and can be collapsed`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertEquals(View.GONE, controller.get().findViewById<View>(R.id.how_content).visibility)
        controller.get().click(R.id.how_toggle)
        controller.recreate()
        assertEquals(View.VISIBLE, controller.get().findViewById<View>(R.id.how_content).visibility)
        controller.get().click(R.id.how_toggle)
        assertEquals(View.GONE, controller.get().findViewById<View>(R.id.how_content).visibility)
        controller.pause().stop().destroy()
    }

    private val permissionExplanations = listOf(
        R.string.overlay_access_summary, R.string.usage_access_summary, R.string.notification_access_summary,
    )

    private fun View.textViewsInOrder(): Sequence<TextView> = sequence {
        if (this@textViewsInOrder is TextView) yield(this@textViewsInOrder)
        if (this@textViewsInOrder is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).textViewsInOrder())
        }
    }

    @Test fun `setup keeps the screen content warning visible without the numbered explanations`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val page = activity.findViewById<View>(R.id.main_scroll)
        for (text in listOf(
            R.string.introduction, R.string.access_title,
            R.string.screen_content_notice, R.string.access_summary,
        )) {
            val expected = activity.getString(text)
            val matches = arrayListOf<View>()
            page.findViewsWithText(matches, expected, View.FIND_VIEWS_WITH_TEXT)
            assertTrue("Expected visible text: $expected", matches.filterIsInstance<TextView>()
                .any { it.isShown && it.text.toString() == expected })
        }
        val pageTexts = page.textViewsInOrder().map { it.text.toString() }.toSet()
        for (text in permissionExplanations.map(activity::getString)) {
            assertFalse("Unexpected text on main screen: $text", text in pageTexts)
        }
        assertTrue(activity.findViewById<View>(R.id.permission_instruction).isShown)
        assertTrue(activity.findViewById<View>(R.id.permission_management).isShown)
        assertFalse(activity.findViewById<View>(R.id.stop_instruction).isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `permissions data link opens source in browser and close dismisses popup`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.click(R.id.security_details)
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(dialog.isShowing)
        val sourceLink = dialog.findViewById<TextView>(R.id.source_link)
        val texts = dialog.window!!.decorView.textViewsInOrder().filter { it.isShown }.toList()
        assertTrue(sourceLink in texts)
        val permissionSection = (listOf(R.string.security_permissions_heading) + permissionExplanations)
            .map(activity::getString)
        assertEquals(permissionSection, texts.drop(texts.indexOf(sourceLink) + 1)
            .map { it.text.toString() }.filter { it in permissionSection })
        sourceLink.performClick()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://github.com/PedrobyJoao/vimutti-android", intent.data.toString())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
        controller.pause().stop().destroy()
    }

    @Test fun `dashboard waits for connected service and disappears on disconnect`() {
        access(overlay = true, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val card = activity.findViewById<ViewGroup>(R.id.next_reminder_card)
        val counter = activity.findViewById<TextView>(R.id.next_reminder_time)
        val stopInstruction = activity.findViewById<TextView>(R.id.stop_instruction)
        val status = activity.findViewById<TextView>(R.id.reminder_status)
        assertFalse(card.isShown)
        assertFalse(stopInstruction.isShown)
        assertFalse(status.isShown)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.permissions_content).visibility)
        service = Robolectric.buildService(ReminderService::class.java).create().startCommand(0, 1)
        refreshUi()
        assertTrue(card.isShown)
        assertTrue(stopInstruction.isShown)
        assertEquals(activity.getString(R.string.stop_instruction), stopInstruction.text.toString())
        assertTrue(card.indexOfChild(stopInstruction) > card.indexOfChild(counter))
        assertEquals(View.GONE, activity.findViewById<View>(R.id.permissions_content).visibility)
        service?.destroy()
        service = null
        refreshUi()
        assertFalse(card.isShown)
        assertFalse(stopInstruction.isShown)
        assertFalse(status.isShown)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.permissions_content).visibility)
        assertTrue(activity.findViewById<View>(R.id.manage_overlay).isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `reminder startup failure is visible only while required permissions are granted`() {
        access(overlay = true, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        // Destroying this service during teardown clears the simulated shared error.
        service = Robolectric.buildService(ReminderService::class.java).create()
        val failingContext = object : ContextWrapper(activity) {
            override fun startForegroundService(intent: Intent): ComponentName? {
                throw IllegalStateException("Foreground service could not start")
            }
        }
        assertFalse(ReminderService.start(failingContext))
        refreshUi()
        val status = activity.findViewById<TextView>(R.id.reminder_status)
        assertTrue(status.isShown)
        assertEquals(activity.getString(R.string.service_start_failed), status.text.toString())

        access(overlay = true, usage = false)
        refreshUi()
        assertFalse(status.isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `usage revocation returns full setup without opening settings`() {
        checkRevokedDashboard(overlay = true, usage = false)
    }

    @Test fun `overlay revocation returns full setup without opening settings`() {
        checkRevokedDashboard(overlay = false, usage = true)
    }

    private fun checkRevokedDashboard(overlay: Boolean, usage: Boolean) {
        val controller = runningActivity()
        val activity = controller.get()
        access(overlay, usage)
        refreshUi()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.next_reminder_card).visibility)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.permissions_content).visibility)
        assertTrue(activity.findViewById<View>(R.id.manage_overlay).isShown)
        assertTrue(activity.findViewById<View>(R.id.security_details).isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Test fun `reminders connect with notifications denied and the manual row remains usable`() {
        denyAfterPreviousPrompt()
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        val controller = runningActivity()
        val activity = controller.get()
        assertTrue(activity.findViewById<View>(R.id.next_reminder_card).isShown)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.permissions_content).visibility)
        activity.click(R.id.permissions_toggle)
        val notifications = activity.findViewById<TextView>(R.id.manage_notifications)
        assertTrue(notifications.isShown)
        assertTrue(notifications.text.toString().endsWith(" · Not allowed ↗"))
        notifications.performClick()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        controller.pause().stop().destroy()
    }

    @Test fun `permission disclosure survives refresh and recreation then can collapse`() {
        val controller = runningActivity()
        var activity = controller.get()
        val collapsedDescription = activity.findViewById<View>(R.id.permissions_toggle).contentDescription
        activity.click(R.id.permissions_toggle)
        refreshUi()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.permissions_content).visibility)
        assertNotEquals(collapsedDescription, activity.findViewById<View>(R.id.permissions_toggle).contentDescription)
        controller.recreate()
        activity = controller.get()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.permissions_content).visibility)
        activity.click(R.id.permissions_toggle)
        refreshUi()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.permissions_content).visibility)
        controller.pause().stop().destroy()
    }

    private fun measurePage(activity: Activity, widthDp: Int, heightDp: Int = 800) {
        val density = activity.resources.displayMetrics.density
        val page = activity.findViewById<View>(R.id.main_scroll)
        page.measure(
            View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((heightDp * density).toInt(), View.MeasureSpec.EXACTLY),
        )
        page.layout(0, 0, page.measuredWidth, page.measuredHeight)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `version sits at bottom of viewport when content is short`() {
        RuntimeEnvironment.setFontScale(1f)
        val controller = runningActivity()
        val activity = controller.get()
        measurePage(activity, 360)
        val page = activity.findViewById<ScrollView>(R.id.main_scroll)
        val content = page.getChildAt(0)
        val version = activity.findViewById<TextView>(R.id.app_version)
        val how = activity.findViewById<View>(R.id.how_section)
        assertEquals(page.height, content.height)
        assertEquals(page.height - content.paddingBottom, version.bottom)
        val textCenter = version.left + version.totalPaddingLeft +
            (version.layout.getLineLeft(0) + version.layout.getLineRight(0)) / 2f
        assertEquals(page.width / 2f, textCenter, 1f)
        assertTrue(version.top > how.bottom + 24 * activity.resources.displayMetrics.density)
        controller.pause().stop().destroy()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `version follows expanded content and scrolls into view on small screens and large fonts`() {
        for (fontScale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(fontScale)
            val controller = runningActivity()
            val activity = controller.get()
            activity.click(R.id.permissions_toggle)
            activity.click(R.id.how_toggle)
            measurePage(activity, 320, 480)
            val page = activity.findViewById<ScrollView>(R.id.main_scroll)
            val content = page.getChildAt(0)
            val version = activity.findViewById<View>(R.id.app_version)
            val how = activity.findViewById<View>(R.id.how_section)
            assertTrue(content.height > page.height)
            assertEquals((24 * activity.resources.displayMetrics.density).toInt(), version.top - how.bottom)
            assertEquals(content.height - content.paddingBottom, version.bottom)
            page.scrollTo(0, content.height)
            assertTrue(page.scrollY > 0)
            assertTrue(version.top >= page.scrollY)
            assertTrue(version.bottom <= page.scrollY + page.height)
            controller.pause().stop().destroy()
            service?.destroy()
            service = null
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `collapsed sections are compact full width rows that expand by touch and keyboard`() {
        RuntimeEnvironment.setFontScale(1f)
        val controller = runningActivity()
        val activity = controller.get()
        measurePage(activity, 360)
        val density = activity.resources.displayMetrics.density
        val sections = listOf(
            Triple(R.id.permissions_section, R.id.permissions_toggle, R.id.permissions_content),
            Triple(R.id.how_section, R.id.how_toggle, R.id.how_content),
        )
        for ((sectionId, toggleId, contentId) in sections) {
            val section = activity.findViewById<View>(sectionId)
            val header = activity.findViewById<Button>(toggleId)
            val collapsedHeight = section.height
            val heightDp = collapsedHeight / density
            println("Collapsed ${activity.resources.getResourceEntryName(sectionId)} at 360dp: $heightDp dp")
            assertTrue("Complete collapsed row must be 48–64dp, was $heightDp", heightDp in 48f..64f)
            assertEquals(section.width, header.width)
            assertTrue(header.isClickable)
            assertTrue(header.isFocusable)

            // The far-right end is part of the same touch target, including the chevron.
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(now, now, action, header.width - 2 * density, header.height / 2f, 0)
                assertTrue(header.dispatchTouchEvent(event))
                event.recycle()
            }
            shadowOf(Looper.getMainLooper()).idle()
            measurePage(activity, 360)
            assertEquals(View.VISIBLE, activity.findViewById<View>(contentId).visibility)
            assertTrue(section.height > collapsedHeight)

            // Direct view dispatch bypasses the window's keyboard transition out of touch mode.
            assertTrue(header.requestFocusFromTouch())
            header.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
            header.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            shadowOf(Looper.getMainLooper()).idle()
            measurePage(activity, 360)
            assertEquals(View.GONE, activity.findViewById<View>(contentId).visibility)
        }
        val permissions = activity.findViewById<View>(R.id.permissions_section)
        val how = activity.findViewById<View>(R.id.how_section)
        val gapDp = (how.top - permissions.bottom) / density
        assertTrue("Only a thin divider should separate collapsed rows", gapDp in 0f..2f)
        controller.pause().stop().destroy()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `disclosure rows grow for large font at a narrow phone width`() {
        RuntimeEnvironment.setFontScale(2f)
        val controller = runningActivity()
        val activity = controller.get()
        measurePage(activity, 320)
        val permissions = activity.findViewById<Button>(R.id.permissions_toggle)
        assertTrue("Large-font permission label must wrap", permissions.layout.lineCount > 1)
        for (toggleId in listOf(R.id.permissions_toggle, R.id.how_toggle)) {
            val header = activity.findViewById<Button>(toggleId)
            val heightDp = header.height / activity.resources.displayMetrics.density
            println("Large-font ${activity.resources.getResourceEntryName(toggleId)} at 320dp: $heightDp dp")
            assertTrue("Large-font rows must grow beyond the minimum touch height", heightDp > 48f)
            assertTrue(header.height >= header.layout.height + header.compoundPaddingTop + header.compoundPaddingBottom)
            for (line in 0 until header.layout.lineCount) {
                assertEquals(0, header.layout.getEllipsisCount(line))
            }
        }
        controller.pause().stop().destroy()
    }

    @Config(sdk = [26, 33, 36])
    @Test fun `overlay and notification management open app settings without entering setup sequence`() {
        val controller = runningActivity()
        val activity = controller.get()
        activity.click(R.id.permissions_toggle)
        activity.click(R.id.manage_overlay)
        val overlay = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, overlay.action)
        assertEquals("package:${app.packageName}", overlay.data.toString())
        activity.click(R.id.manage_notifications)
        val notifications = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, notifications.action)
        assertEquals(app.packageName, notifications.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        controller.pause().resume()
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    private fun registerUsageSettings(appSpecific: Boolean) {
        val settings = ComponentName("com.android.settings", "UsageAccessSettings")
        val manager = shadowOf(app.packageManager)
        manager.addActivityIfNotPresent(settings).exported = true
        manager.addIntentFilterForActivity(settings, IntentFilter(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            if (appSpecific) addDataScheme("package")
        })
        // Enforce Android intent matching instead of accepting every destination.
        shadowOf(app).checkActivities(true)
    }

    @Config(sdk = [26, 28])
    @Test fun `older Android opens the generic usage access list`() {
        registerUsageSettings(appSpecific = false)
        checkUsageManagementDestination(expectedData = null)
    }

    @Config(sdk = [29, 36])
    @Test fun `Android 10 and newer opens usage access for this app`() {
        registerUsageSettings(appSpecific = true)
        checkUsageManagementDestination(expectedData = "package:${app.packageName}")
    }

    @Config(sdk = [29, 36])
    @Test fun `unavailable app specific usage settings falls back to the generic list once`() {
        registerUsageSettings(appSpecific = false)
        val targeted = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${app.packageName}"))
        assertNull(app.packageManager.resolveActivity(targeted, PackageManager.MATCH_DEFAULT_ONLY))
        checkUsageManagementDestination(expectedData = null)
    }

    private fun checkUsageManagementDestination(expectedData: String?) {
        val controller = runningActivity()
        val activity = controller.get()
        activity.click(R.id.permissions_toggle)
        activity.click(R.id.manage_usage)
        val usage = checkNotNull(shadowOf(activity).nextStartedActivity)
        assertEquals(Settings.ACTION_USAGE_ACCESS_SETTINGS, usage.action)
        assertEquals(expectedData, usage.data?.toString())
        assertNull(shadowOf(activity).nextStartedActivity)
        assertEquals(0, ShadowToast.shownToastCount())
        controller.pause().resume()
        refreshUi()
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Config(sdk = [26, 28, 29, 36])
    @Test fun `missing usage settings shows one error without retrying on resume`() {
        shadowOf(app).checkActivities(true)
        val controller = runningActivity()
        val activity = controller.get()
        activity.click(R.id.permissions_toggle)
        activity.click(R.id.manage_usage)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertEquals(1, ShadowToast.shownToastCount())
        controller.pause().resume()
        refreshUi()
        assertNull(shadowOf(activity).nextStartedActivity)
        assertEquals(1, ShadowToast.shownToastCount())
        activity.click(R.id.manage_usage)
        assertEquals(2, ShadowToast.shownToastCount())
        controller.pause().stop().destroy()
    }

    @Test fun `menu privacy dialog stays usable with permissions collapsed and after revocation`() {
        val controller = runningActivity()
        val activity = controller.get()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.permissions_content).visibility)
        for (revoke in listOf(false, true)) {
            if (revoke) {
                access(overlay = true, usage = false)
                refreshUi()
            }
            activity.click(R.id.more_options)
            ShadowPopupMenu.getLatestPopupMenu().menu.performIdentifierAction(R.id.footer_data_usage, 0)
            val dialog = ShadowAlertDialog.getLatestAlertDialog()
            assertTrue(dialog.isShowing)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(dialog.isShowing)
        }
        controller.pause().stop().destroy()
    }

    @Test fun `menu source and report actions open their browser destinations and version remains visible`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        for ((id, url) in listOf(
            R.id.footer_source_link to "https://github.com/PedrobyJoao/vimutti-android",
            R.id.report_link to "https://github.com/PedrobyJoao/vimutti-android/issues",
        )) {
            activity.click(R.id.more_options)
            ShadowPopupMenu.getLatestPopupMenu().menu.performIdentifierAction(id, 0)
            val intent = checkNotNull(shadowOf(activity).nextStartedActivity)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals(url, intent.data.toString())
        }
        val version = activity.findViewById<TextView>(R.id.app_version)
        assertTrue(version.isShown)
        @Suppress("DEPRECATION")
        val versionName = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        assertEquals("Version $versionName", version.text.toString())
        controller.pause().stop().destroy()
    }

    @Test fun `menu browser actions explain when no browser is available`() {
        shadowOf(app).checkActivities(true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        for (id in listOf(R.id.footer_source_link, R.id.report_link)) {
            ShadowToast.reset()
            activity.click(R.id.more_options)
            ShadowPopupMenu.getLatestPopupMenu().menu.performIdentifierAction(id, 0)
            assertEquals(activity.getString(R.string.browser_unavailable), ShadowToast.getTextOfLatestToast())
            assertNull(shadowOf(activity).nextStartedActivity)
        }
        controller.pause().stop().destroy()
    }

    @Test fun `dashboard time follows service updates without ticking seconds`() {
        val controller = runningActivity()
        val time = controller.get().findViewById<android.widget.TextView>(R.id.next_reminder_time)
        val initialTime = time.text.toString()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(initialTime, time.text.toString())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertNotEquals(initialTime, time.text.toString())
        controller.pause().stop().destroy()
    }
}
