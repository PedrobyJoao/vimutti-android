package com.vimutti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderMinutesTest {
    @Test fun `due and sub minute reminders use the short label rather than zero minutes`() {
        assertNull(reminderMinutes(0))
        assertNull(reminderMinutes(1))
        assertNull(reminderMinutes(59))
    }

    @Test fun `whole minutes remain exact and partial minutes round up`() {
        assertEquals(1L, reminderMinutes(60))
        assertEquals(2L, reminderMinutes(61))
        assertEquals(7L, reminderMinutes(420))
        assertEquals(8L, reminderMinutes(421))
    }
}
