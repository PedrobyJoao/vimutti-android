package com.vimutti

import com.vimutti.ReminderLevel.*
import com.vimutti.ScreenState.*
import org.junit.Assert.*
import org.junit.Test

class ReminderAdvanceWarningTest {
    @Test fun `disabled earlier Rest neither warns nor changes the next warning deadline`() {
        val session = ReminderSession(ReminderSchedule(
            mini = ReminderTiming(120_000, 20_000),
            long = ReminderTiming(240_000, 30_000),
            rest = ReminderTiming(60_000, 60_000, enabled = false),
        ))
        session.update(0, ON_AND_UNLOCKED)
        assertNull(session.takeAdvanceWarning())
        assertEquals(60_000L, session.nextUpdateDelayMillis())
        session.update(60_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        assertEquals(60_000L, session.nextUpdateDelayMillis())
        session.update(120_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.dueLevel)
    }

    @Test fun `alternate lead time schedules and triggers warning at configured threshold`() {
        val session = ReminderSession(ReminderSchedule(
            mini = ReminderTiming(120_000, 10_000),
            long = ReminderTiming(240_000, 20_000),
            rest = ReminderTiming(480_000, 30_000),
        ), advanceWarningMillis = 30_000L)
        session.update(0, ON_AND_UNLOCKED)
        assertEquals(90_000L, session.nextUpdateDelayMillis())
        session.update(89_999, ON_AND_UNLOCKED)
        assertNull(session.takeAdvanceWarning())
        session.update(90_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        assertEquals(30_000L, session.nextUpdateDelayMillis())
    }

    private val session = ReminderSession(ReminderSchedule(
        mini = ReminderTiming(120_000, 10_000),
        long = ReminderTiming(240_000, 20_000),
        rest = ReminderTiming(480_000, 30_000),
    ), advanceWarningMillis = 60_000L, postponeWindowMillis = 0)

    @Test fun `warning is scheduled at one minute of active use and consumed only once`() {
        session.update(0, ON_AND_UNLOCKED)
        assertEquals(60_000L, session.nextUpdateDelayMillis())
        session.update(59_999, ON_AND_UNLOCKED)
        assertNull(session.takeAdvanceWarning())
        session.update(60_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.advanceWarningLevel)
        assertEquals(MINI, session.takeAdvanceWarning())
        assertNull(session.takeAdvanceWarning())
        session.update(90_000, ON_AND_UNLOCKED)
        assertNull(session.takeAdvanceWarning())
        assertEquals(30_000L, session.nextUpdateDelayMillis())
        session.update(120_000, ON_AND_UNLOCKED)
        assertNull(session.advanceWarningLevel)
        assertEquals(MINI, session.dueLevel)
    }

    @Test fun `each actual reminder has a warning with normal tier precedence`() {
        session.update(0, ON_AND_UNLOCKED)
        var now = 0L
        val expected = listOf(MINI, LONG, MINI, REST)
        for (level in expected) {
            now += 60_000
            session.update(now, ON_AND_UNLOCKED)
            assertEquals(level, session.takeAdvanceWarning())
            assertNull(session.takeAdvanceWarning())
            now += 60_000
            session.update(now, ON_AND_UNLOCKED)
            assertEquals(level, session.dueLevel)
            session.show(now)
            assertNull(session.advanceWarningLevel)
            now += when (level) { MINI -> 10_000; LONG -> 20_000; REST -> 30_000 }
            assertTrue(session.dismiss(now))
        }
    }

    @Test fun `idle cannot trigger a warning and recovery re-arms the active use threshold`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(60_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        session.update(60_000, OFF)
        assertNull(session.advanceWarningLevel)
        assertNull(session.nextUpdateDelayMillis())
        session.update(120_000, ON_AND_UNLOCKED)
        // 60s idle cancels all 60s used: a full 120s remains.
        assertEquals(120_000L, session.intervalRemainingMillis)
        assertNull(session.takeAdvanceWarning())
        session.update(180_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
    }

    @Test fun `brief suppression without recovery beyond a minute does not duplicate warning`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(90_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        session.update(90_000, ON_AND_LOCKED)
        assertNull(session.advanceWarningLevel)
        session.update(91_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertNull(session.takeAdvanceWarning())
        session.update(92_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(MINI, session.advanceWarningLevel)
        assertNull(session.takeAdvanceWarning())
    }

    @Test fun `warning rearms only after idle recovers beyond the exact threshold`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(90_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        session.update(90_000, OFF)
        session.update(120_000, ON_AND_UNLOCKED)
        assertEquals(60_000L, session.intervalRemainingMillis)
        assertNull(session.takeAdvanceWarning())
        session.update(120_000, OFF)
        session.update(120_001, ON_AND_UNLOCKED)
        assertEquals(60_001L, session.intervalRemainingMillis)
        assertNull(session.takeAdvanceWarning())
        session.update(120_002, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
    }

    @Test fun `threshold reached entering maps is deferred until active use resumes`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(65_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertNull(session.takeAdvanceWarning())
        session.update(66_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(MINI, session.takeAdvanceWarning())
    }

    @Test fun `delayed callback warns within the final minute but not after reminder is due`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(100_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        session.update(240_000, ON_AND_UNLOCKED)
        assertNull(session.takeAdvanceWarning())
        assertEquals(LONG, session.dueLevel)
    }
}
