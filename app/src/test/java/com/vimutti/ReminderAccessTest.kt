package com.vimutti

import org.junit.Assert.*
import org.junit.Test

class ReminderAccessTest {
    @Test fun `neither special access is optional`() {
        assertFalse(ReminderAccess(false, false).ready)
        assertFalse(ReminderAccess(true, false).ready)
        assertFalse(ReminderAccess(false, true).ready)
        assertTrue(ReminderAccess(true, true).ready)
    }
}
