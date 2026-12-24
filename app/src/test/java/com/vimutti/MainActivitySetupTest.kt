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
import android.graphics.Rect
import android.net.Uri
import android.os.Build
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
import kotlin.math.roundToInt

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

    private fun Activity.setupInstructions() = findViewById<View>(R.id.setup_instructions).textViewsInOrder()

    private fun Activity.assertSetupActions(hasSecondaryAction: Boolean) {
        val primary = findViewById<View>(R.id.setup_primary)
        val secondary = findViewById<View>(R.id.setup_link)
        assertTrue(primary.isShown && primary.isEnabled && primary.isClickable)
        assertEquals(hasSecondaryAction, secondary.isShown)
        if (hasSecondaryAction) assertTrue(secondary.isEnabled && secondary.isClickable)
    }

    private fun Activity.openSettingsFromCard(action: String): Intent {
        click(R.id.setup_primary)
        val intent = checkNotNull(shadowOf(this).nextStartedActivity)
        assertEquals(action, intent.action)
        return intent
    }

    private fun refreshUi() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
    }

    private fun runningActivity(): ActivityController<MainActivity> {
        access(overlay = true, usage = true)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        connectReminders()
        return activity
    }

    private fun connectReminders() {
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        service = Robolectric.buildService(ReminderService::class.java).create().startCommand(0, 1)
        refreshUi()
        assertTrue(ReminderService.status.connected)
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

    @Test fun `required grants start reminders before offering notifications`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.assertSetupActions(hasSecondaryAction = true)
        val setupIntro = activity.findViewById<View>(R.id.setup_intro)
        assertTrue(setupIntro.isShown)
        assertNull(shadowOf(activity).lastRequestedPermission)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertNull(shadowOf(app).nextStartedService)

        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        controller.pause()
        access(overlay = false, usage = true)
        controller.resume()
        activity.assertSetupActions(hasSecondaryAction = false)
        assertTrue(setupIntro.isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertFalse(ReminderService.enabled(app))
        assertNull(shadowOf(app).nextStartedService)

        activity.openSettingsFromCard(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        controller.pause()
        access(overlay = true, usage = true)
        controller.resume()
        assertTrue(ReminderService.enabled(app))
        assertEquals(ReminderService::class.java.name,
            shadowOf(app).nextStartedService.component?.className)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertNull(shadowOf(activity).lastRequestedPermission)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        assertFalse(setupIntro.isShown)
        assertTrue(activity.findViewById<View>(R.id.permissions_toggle).isShown)
        assertTrue(activity.findViewById<View>(R.id.reminder_status).isShown)
        connectReminders()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertFalse(setupIntro.isShown)
        assertTrue(activity.findViewById<View>(R.id.next_reminder_card).isShown)
        assertFalse(activity.findViewById<View>(R.id.stop_instruction).isShown)
        assertFalse(activity.findViewById<View>(R.id.permissions_toggle).isShown)
        activity.click(R.id.setup_link)
        assertTrue(activity.findViewById<View>(R.id.stop_instruction).isShown)
        assertTrue(activity.findViewById<View>(R.id.permissions_toggle).isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `an existing overlay grant skips overlay and usage is still required`() {
        access(overlay = true, usage = false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.assertSetupActions(hasSecondaryAction = true)
        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        assertNull(shadowOf(app).nextStartedService)
        controller.pause()
        access(overlay = true, usage = true)
        controller.resume()
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        assertNotNull(shadowOf(app).nextStartedService)
        controller.pause().stop().destroy()
    }

    @Config(sdk = [33, 34, 35, 36])
    @Test fun `an ungranted Usage Access visit stays on the initial card until help is tapped`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.assertSetupActions(hasSecondaryAction = true)
        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        activity.click(R.id.setup_link)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.assertSetupActions(hasSecondaryAction = true)
        activity.openSettingsFromCard(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        controller.pause().stop().destroy()
    }

    @Test fun `an App Info visit and cold launch keep help until Continue is tapped without opening Settings`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.click(R.id.setup_link)
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertEquals("package:${app.packageName}",
            activity.openSettingsFromCard(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).data.toString())
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()

        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        val current = relaunched.get()
        assertNull(shadowOf(current).nextStartedActivity)
        current.assertSetupActions(hasSecondaryAction = true)
        current.openSettingsFromCard(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        current.click(R.id.setup_link)
        assertNull(shadowOf(current).nextStartedActivity)
        current.assertSetupActions(hasSecondaryAction = true)
        current.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        relaunched.pause().stop().destroy()
    }

    @Test fun `retry survives cold launch and ungranted visits until the user taps help`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.get().apply {
            click(R.id.setup_link)
            click(R.id.setup_link)
        }
        controller.pause().stop().destroy()

        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = relaunched.get()
        repeat(2) {
            activity.assertSetupActions(hasSecondaryAction = true)
            assertNull(shadowOf(activity).nextStartedActivity)
            activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            relaunched.pause().resume()
        }
        activity.click(R.id.setup_link)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.assertSetupActions(hasSecondaryAction = true)
        activity.openSettingsFromCard(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        relaunched.pause().stop().destroy()
    }

    @Test fun `a grant while on help advances to overlay and clears saved help`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.click(R.id.setup_link)
        access(overlay = false, usage = true)
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = false)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.openSettingsFromCard(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        controller.pause().stop().destroy()

        access(overlay = false, usage = false)
        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        relaunched.get().assertSetupActions(hasSecondaryAction = true)
        relaunched.get().openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        relaunched.pause().stop().destroy()
    }

    @Test fun `actual grants override saved retry at launch and start reminders`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.get().apply {
            click(R.id.setup_link)
            click(R.id.setup_link)
        }
        controller.pause().stop().destroy()

        access(overlay = true, usage = true)
        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertFalse(relaunched.get().findViewById<View>(R.id.setup_card).isShown)
        assertNotNull(shadowOf(app).nextStartedService)
        assertNull(shadowOf(relaunched.get()).nextStartedActivity)
        assertNull(shadowOf(relaunched.get()).lastRequestedPermission)
        relaunched.pause().stop().destroy()
    }

    @Test fun `prototype automatic navigation is ignored on update`() {
        app.getSharedPreferences("MainActivity", Activity.MODE_PRIVATE).edit()
            .putString("permission_setup_context", "USAGE_HELP").commit()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        controller.pause().stop().destroy()
    }

    @Config(sdk = [32])
    @Test fun `Android without restricted settings keeps usage on an unsuccessful visit`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = false)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.openSettingsFromCard(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        controller.pause().stop().destroy()
    }

    @Test fun `ungranted overlay visit stays on the overlay card without a help link`() {
        access(overlay = false, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.openSettingsFromCard(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = false)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.openSettingsFromCard(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        controller.pause().stop().destroy()
    }

    @Test fun `overlay setup prefers the package-specific Settings intent when both intents can launch`() {
        registerOverlaySettings(includePackageSpecific = true)
        access(overlay = false, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val intent = activity.openSettingsFromCard(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        assertEquals(Uri.parse("package:${app.packageName}"), intent.data)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Test fun `overlay setup opens the unscoped list when package-specific Settings cannot launch`() {
        registerOverlaySettings(includePackageSpecific = false)
        access(overlay = false, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val intent = activity.openSettingsFromCard(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        assertNull(intent.data)
        assertFalse(activity.findViewById<View>(R.id.setup_recovery).isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    private fun registerOverlaySettings(includePackageSpecific: Boolean) {
        val settings = ComponentName("com.android.settings", "OverlaySettings")
        val manager = shadowOf(app.packageManager)
        manager.addActivityIfNotPresent(settings).exported = true
        manager.addIntentFilterForActivity(settings, IntentFilter(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
        })
        if (includePackageSpecific) {
            manager.addIntentFilterForActivity(settings, IntentFilter(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("package")
            })
        }
        shadowOf(app).checkActivities(true)
    }

    @Config(sdk = [35, 36])
    @Test fun `failed usage intents keep manual directions and help on return and cold launch`() {
        shadowOf(app).checkActivities(true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.click(R.id.setup_primary)
        assertNull(shadowOf(activity).nextStartedActivity)
        // The user's visit through the Settings app isn't an intent launched by Vimutti.
        controller.pause().resume()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertTrue(activity.findViewById<View>(R.id.setup_recovery).isShown)
        controller.pause().stop().destroy()
        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        val current = relaunched.get()
        current.assertSetupActions(hasSecondaryAction = true)
        val recovery = current.findViewById<View>(R.id.setup_recovery)
        assertTrue(recovery.isShown)
        current.click(R.id.setup_link)
        assertFalse(recovery.isShown)
        assertNull(shadowOf(current).nextStartedActivity)
        relaunched.pause().stop().destroy()
    }

    @Test fun `missing overlay settings show manual directions without leaving the overlay card`() {
        shadowOf(app).checkActivities(true)
        access(overlay = false, usage = true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val recovery = activity.findViewById<View>(R.id.setup_recovery)
        activity.assertSetupActions(hasSecondaryAction = false)
        assertFalse(recovery.isShown)
        activity.click(R.id.setup_primary)
        assertTrue(recovery.isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Test fun `unavailable App Info keeps help with manual directions until Continue is tapped`() {
        shadowOf(app).checkActivities(true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.click(R.id.setup_link)
        activity.click(R.id.setup_primary)
        controller.pause().resume() // A manual Settings visit does not change the step.
        activity.assertSetupActions(hasSecondaryAction = true)
        assertNull(shadowOf(activity).nextStartedActivity)
        // Lose instance state while the user follows the manual directions in Settings.
        controller.pause().stop().destroy()
        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        val current = relaunched.get()
        current.assertSetupActions(hasSecondaryAction = true)
        val recovery = current.findViewById<View>(R.id.setup_recovery)
        assertTrue(recovery.isShown)
        current.click(R.id.setup_link)
        assertFalse(recovery.isShown)
        assertNull(shadowOf(current).nextStartedActivity)
        relaunched.pause().stop().destroy()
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

    @Test fun `allow notifications is the only action that requests permission and dismissal does not repeat`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = runningActivity()
        val activity = controller.get()
        activity.assertSetupActions(hasSecondaryAction = true)
        assertNull(shadowOf(activity).lastRequestedPermission)
        activity.click(R.id.setup_primary)
        assertArrayEquals(arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            shadowOf(activity).lastRequestedPermission.requestedPermissions)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        controller.recreate()
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        assertFalse(controller.get().findViewById<View>(R.id.setup_card).isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `accepting notifications is reflected in manual permission management`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = runningActivity()
        val activity = controller.get()
        activity.click(R.id.setup_primary)
        assertNotNull(shadowOf(activity).lastRequestedPermission)
        controller.pause()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
        controller.resume()
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        activity.click(R.id.permissions_toggle)
        assertEquals("Notifications (optional but recommended) · Allowed ↗",
            activity.findViewById<TextView>(R.id.manage_notifications).text.toString())
        controller.pause().stop().destroy()
    }

    @Test fun `not now finishes setup without requesting notifications and persists on relaunch`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = runningActivity()
        val activity = controller.get()
        activity.assertSetupActions(hasSecondaryAction = true)
        activity.click(R.id.setup_link)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        assertNull(shadowOf(activity).lastRequestedPermission)
        controller.pause().stop().destroy()

        val relaunched = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertFalse(relaunched.get().findViewById<View>(R.id.setup_card).isShown)
        assertTrue(relaunched.get().findViewById<View>(R.id.permissions_toggle).isShown)
        assertNull(shadowOf(relaunched.get()).lastRequestedPermission)
        relaunched.pause().stop().destroy()
    }

    @Test fun `already asked installs keep the manual notifications row without a new prompt`() {
        denyAfterPreviousPrompt()
        val controller = runningActivity()
        val activity = controller.get()
        assertNull(shadowOf(activity).lastRequestedPermission)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        activity.click(R.id.permissions_toggle)
        assertTrue(activity.findViewById<View>(R.id.manage_notifications).isShown)
        activity.click(R.id.manage_notifications)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        controller.pause().stop().destroy()
    }

    @Test fun `an existing notification grant skips the offer even after revocation`() {
        val controller = runningActivity()
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        assertFalse(controller.get().findViewById<View>(R.id.setup_card).isShown)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        controller.recreate()
        assertNull(shadowOf(controller.get()).lastRequestedPermission)
        assertFalse(controller.get().findViewById<View>(R.id.setup_card).isShown)
        controller.pause().stop().destroy()
    }

    private fun denyAfterPreviousPrompt() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.getSharedPreferences("MainActivity", Activity.MODE_PRIVATE).edit()
            .putBoolean("notifications_asked", true).commit()
    }

    @Config(sdk = [26, 32])
    @Test fun `older Android uses notification settings without asking for runtime permission`() {
        access(overlay = true, usage = true)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNull(shadowOf(activity).lastRequestedPermission)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        activity.click(R.id.permissions_toggle)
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

    private fun View.textViewsInOrder(): Sequence<TextView> = sequence {
        if (this@textViewsInOrder is TextView) yield(this@textViewsInOrder)
        if (this@textViewsInOrder is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).textViewsInOrder())
        }
    }

    @Test fun `setup shows the intro and data usage link above the card instead of a permissions section`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val page = activity.findViewById<View>(R.id.main_scroll)
        val setupIds = listOf(R.id.setup_permissions_intro, R.id.security_details, R.id.setup_title)
        assertEquals(setupIds, page.textViewsInOrder().filter { it.isShown }.map { it.id }
            .filter { it in setupIds }.toList())
        assertFalse(activity.findViewById<View>(R.id.permissions_section).isShown)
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
        assertTrue(sourceLink.isShown)
        sourceLink.performClick()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://github.com/PedrobyJoao/vimutti-android", intent.data.toString())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
        controller.pause().stop().destroy()
    }

    @Test fun `expanded Manage permissions shows its data usage link and opens the privacy dialog`() {
        val controller = runningActivity()
        val activity = controller.get()
        val link = activity.findViewById<TextView>(R.id.manage_security_details)
        assertFalse(link.isShown)
        assertFalse(activity.findViewById<View>(R.id.security_details).isShown)

        activity.click(R.id.permissions_toggle)
        assertTrue(link.isShown)
        link.performClick()
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(dialog.isShowing)
        assertTrue(dialog.findViewById<View>(R.id.source_link).isShown)
        dialog.dismiss()

        activity.click(R.id.permissions_toggle)
        assertFalse(link.isShown)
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
        assertTrue(status.isShown)
        assertTrue(activity.findViewById<View>(R.id.permissions_toggle).isShown)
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
        assertTrue(status.isShown)
        assertTrue(activity.findViewById<View>(R.id.permissions_toggle).isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `startup failure with notifications missing shows the error and management instead of success`() {
        access(overlay = true, usage = true)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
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
        assertFalse(activity.findViewById<View>(R.id.setup_intro).isShown)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        assertFalse(activity.findViewById<View>(R.id.stop_instruction).isShown)
        assertNull(shadowOf(activity).lastRequestedPermission)
        assertTrue(activity.findViewById<View>(R.id.permissions_toggle).isShown)
        activity.click(R.id.permissions_toggle)
        assertTrue(activity.findViewById<View>(R.id.manage_notifications).isShown)

        access(overlay = true, usage = false)
        refreshUi()
        assertFalse(status.isShown)
        controller.pause().stop().destroy()
    }

    @Test fun `usage revocation shows only usage guidance without opening settings`() {
        checkRevokedDashboard(overlay = true, usage = false)
    }

    @Test fun `overlay revocation shows only overlay guidance without opening settings`() {
        checkRevokedDashboard(overlay = false, usage = true)
    }

    private fun checkRevokedDashboard(overlay: Boolean, usage: Boolean) {
        val controller = runningActivity()
        val activity = controller.get()
        access(overlay, usage)
        refreshUi()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.next_reminder_card).visibility)
        assertFalse(activity.findViewById<View>(R.id.permissions_section).isShown)
        activity.assertSetupActions(hasSecondaryAction = !usage)
        assertTrue(activity.findViewById<View>(R.id.security_details).isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        activity.openSettingsFromCard(if (usage) Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            else Settings.ACTION_USAGE_ACCESS_SETTINGS)
        controller.pause().stop().destroy()
    }

    @Test fun `reminders connect with notifications denied and the manual row remains usable`() {
        denyAfterPreviousPrompt()
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        val controller = runningActivity()
        val activity = controller.get()
        assertTrue(activity.findViewById<View>(R.id.next_reminder_card).isShown)
        assertFalse(activity.findViewById<View>(R.id.setup_intro).isShown)
        assertFalse(activity.findViewById<View>(R.id.setup_card).isShown)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.permissions_content).visibility)
        activity.click(R.id.permissions_toggle)
        assertTrue(activity.findViewById<View>(R.id.manage_usage).isShown)
        assertTrue(activity.findViewById<View>(R.id.manage_overlay).isShown)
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

    @Config(sdk = [32, 33, 36], qualifiers = "xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `numbered steps have a 3dp gap without changing wrapped lines or paragraph spacing`() {
        RuntimeEnvironment.setFontScale(2f)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val instructions = activity.findViewById<ViewGroup>(R.id.setup_instructions)
        val baselineView = activity.layoutInflater.inflate(R.layout.setup_instruction, instructions, false) as TextView
        val gap = (3 * activity.resources.displayMetrics.density).roundToInt()

        fun checkSpacing(rawText: Int) {
            measurePage(activity, 320, 480)
            val raw = activity.getText(rawText)
            val blocks = activity.setupInstructions().toList()
            val boundaries = listOf("\n2. ", "\n3. ", "\n4. ").map { raw.indexOf(it) }.filter { it >= 0 }
            assertEquals(boundaries.size + 1, blocks.size)
            var start = 0
            var wrapped = false
            for ((i, end) in (boundaries + raw.length).withIndex()) {
                val block = blocks[i]
                baselineView.text = raw.subSequence(start, end)
                baselineView.measure(View.MeasureSpec.makeMeasureSpec(instructions.width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                val baseline = baselineView.layout
                val displayed = block.layout
                assertEquals(baseline.lineCount, displayed.lineCount)
                assertEquals(baseline.height, displayed.height)
                for (line in 0 until baseline.lineCount) {
                    assertEquals(baseline.getLineEnd(line), displayed.getLineEnd(line))
                    assertEquals(baseline.getLineBaseline(line), displayed.getLineBaseline(line))
                }
                if (i > 0) {
                    assertEquals(baselineView.lineSpacingExtra.roundToInt() + gap, block.top - blocks[i - 1].bottom)
                }
                wrapped = wrapped || baseline.lineCount > baseline.text.lines().size
                start = end + 1
            }
            assertTrue("The layout should exercise wrapped lines", wrapped)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            checkSpacing(R.string.setup_usage_instructions)
            activity.click(R.id.setup_link)
            checkSpacing(R.string.setup_restricted_usage)
            activity.click(R.id.setup_link)
            checkSpacing(R.string.setup_usage_retry_instructions)
        } else {
            checkSpacing(R.string.setup_usage_instructions_legacy)
        }
        access(overlay = false, usage = true)
        controller.pause().resume()
        checkSpacing(R.string.setup_overlay_instructions)
        controller.pause().stop().destroy()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `guided instructions and actions fit a narrow screen at large font size`() {
        checkGuidedLayout()
    }

    @Config(sdk = [35, 36], qualifiers = "pt-rBR")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `Brazilian Portuguese guided setup fits a narrow screen at large font size`() {
        checkGuidedLayout()
    }

    @Config(sdk = [35, 36], qualifiers = "es")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `Spanish guided setup fits a narrow screen at large font size`() {
        checkGuidedLayout()
    }

    private fun checkGuidedLayout() {
        RuntimeEnvironment.setFontScale(2f)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        measurePage(activity, 320, 480)
        val page = activity.findViewById<ScrollView>(R.id.main_scroll)
        val card = activity.findViewById<View>(R.id.setup_card)
        val instructions = activity.setupInstructions().toList()
        val primary = activity.findViewById<Button>(R.id.setup_primary)
        val help = activity.findViewById<TextView>(R.id.setup_link)
        activity.assertSetupActions(hasSecondaryAction = true)
        val intro = activity.findViewById<TextView>(R.id.setup_permissions_intro)
        val dataLink = activity.findViewById<TextView>(R.id.security_details)
        val heading = activity.findViewById<TextView>(R.id.setup_title)
        assertTrue(instructions.any { it.layout.lineCount > 1 })
        assertEquals(card.width - card.paddingLeft - card.paddingRight, primary.width)
        for (text in instructions + listOf(intro, dataLink, heading, primary, help)) {
            assertTrue(text.height >= text.layout.height + text.compoundPaddingTop + text.compoundPaddingBottom)
            for (line in 0 until text.layout.lineCount) {
                assertEquals(0, text.layout.getEllipsisCount(line))
            }
        }
        assertTrue(help.requestRectangleOnScreen(Rect(0, 0, help.width, help.height), true))
        assertTrue(card.top + help.bottom <= page.scrollY + page.height)
        controller.pause().stop().destroy()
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
