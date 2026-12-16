package com.vimutti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReminderMessagesTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun `new install defaults to Normal and mode persists across repository instances`() {
        val messages = ReminderMessages(context)
        assertEquals(ReminderMessageMode.NORMAL, messages.mode)
        messages.mode = ReminderMessageMode.MINDFULNESS
        assertEquals(ReminderMessageMode.MINDFULNESS, ReminderMessages(context).mode)
        messages.mode = ReminderMessageMode.NORMAL
        assertEquals(ReminderMessageMode.NORMAL, ReminderMessages(context).mode)
    }

    @Test fun `switching modes excludes and restores a general reminder`() {
        val generalMessage = context.resources.getStringArray(R.array.general_messages).first()
        val messages = ReminderMessages(context)

        messages.mode = ReminderMessageMode.NORMAL
        assertTrue(generalMessage in messages.pool())

        messages.mode = ReminderMessageMode.MINDFULNESS
        assertFalse(generalMessage in messages.pool())

        messages.mode = ReminderMessageMode.NORMAL
        assertTrue(generalMessage in messages.pool())
    }
}
