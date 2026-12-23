package com.vimutti

import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReminderMessagesTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun `supported translations supply localized breathing and general reminders`() {
        fun localized(language: String) = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(language))
            },
        )
        val english = localized("en")
        for (language in listOf("pt-BR", "es")) {
            val translated = localized(language)
            for (array in listOf(R.array.breathing_messages, R.array.general_messages)) {
                val original = english.resources.getStringArray(array)
                val messages = translated.resources.getStringArray(array)
                assertTrue("No $language reminders for $array", messages.isNotEmpty())
                assertFalse("Missing $language translations for $array", original.contentEquals(messages))
            }
        }
    }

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
