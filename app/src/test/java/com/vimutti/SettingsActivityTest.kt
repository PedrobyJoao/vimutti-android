package com.vimutti

import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPopupMenu

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 33, 36])
class SettingsActivityTest {
    @Test fun `overflow menu waits for Settings selection and Back returns without starting service`() {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup()
        main.get().findViewById<View>(R.id.more_options).performClick()
        val menu = ShadowPopupMenu.getLatestPopupMenu()
        assertTrue(shadowOf(menu).isShowing)
        assertNull(shadowOf(main.get()).nextStartedActivity)
        menu.menu.performIdentifierAction(R.id.open_settings, 0)
        assertEquals(SettingsActivity::class.java.name,
            shadowOf(main.get()).nextStartedActivity.component?.className)
        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        settings.get().findViewById<View>(R.id.settings_back).performClick()
        assertTrue(settings.get().isFinishing)
        assertNull(shadowOf(settings.get()).nextStartedService)
        settings.pause().stop().destroy()
        main.pause().stop().destroy()
    }

    @Test fun `radio choices save immediately stay exclusive and survive recreation and reopening`() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val context = RuntimeEnvironment.getApplication()
        assertEquals(R.id.message_mode_normal,
            controller.get().findViewById<RadioGroup>(R.id.message_mode).checkedRadioButtonId)
        controller.get().findViewById<RadioButton>(R.id.message_mode_mindfulness).performClick()
        assertEquals(ReminderMessageMode.MINDFULNESS, ReminderMessages(context).mode)
        assertFalse(controller.get().findViewById<RadioButton>(R.id.message_mode_normal).isChecked)
        controller.recreate()
        assertTrue(controller.get().findViewById<RadioButton>(R.id.message_mode_mindfulness).isChecked)
        controller.pause().stop().destroy()
        val reopened = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        assertTrue(reopened.get().findViewById<RadioButton>(R.id.message_mode_mindfulness).isChecked)
        reopened.get().findViewById<RadioButton>(R.id.message_mode_normal).performClick()
        assertEquals(ReminderMessageMode.NORMAL, ReminderMessages(context).mode)
        assertFalse(reopened.get().findViewById<RadioButton>(R.id.message_mode_mindfulness).isChecked)
        assertNull(shadowOf(reopened.get()).nextStartedService)
        reopened.pause().stop().destroy()
    }
}
