package com.vimutti

import com.vimutti.ReminderLevel.*
import com.vimutti.ScreenState.*
import org.junit.Assert.*
import org.junit.Test

class ReminderPostponeTest {
    private val schedule = ReminderSchedule(
        mini = ReminderTiming(600_000, 20_000),
        long = ReminderTiming(1_800_000, 300_000),
        rest = ReminderTiming(7_200_000, 1_800_000),
    )
    private val session = ReminderSession(schedule)
    private val shownAt = 600_000L
    private val postponedAt = 603_000L
    private val returnsAt = 633_000L

    private fun show(timer: ReminderSession = session, at: Long = shownAt) {
        timer.update(0, ON_AND_UNLOCKED)
        timer.show(at)
    }

    private fun postpone() {
        show()
        assertTrue(session.postpone(postponedAt))
    }

    @Test fun `postpone is disabled until exactly three seconds after display`() {
        show()
        assertTrue(session.postponeVisible)
        assertFalse(session.canPostpone)
        assertFalse(session.postpone(shownAt + 2_999))
        assertTrue(session.showing)
        assertTrue(session.postpone(postponedAt))
        assertFalse(session.showing)
        assertFalse(session.postponeVisible)
        assertNull(session.countdownRemainingMillis)
    }

    @Test fun `postpone is available just before thirteen seconds but not at the boundary`() {
        show()
        assertTrue(session.postpone(shownAt + 12_999))
        val other = ReminderSession(schedule)
        show(other)
        assertFalse(other.postpone(shownAt + 13_000))
        assertFalse(other.postponeVisible)
        assertEquals(7_000L, other.countdownRemainingMillis)
        assertFalse(other.dismiss(shownAt + 19_999))
        assertTrue(other.dismiss(shownAt + 20_000))
    }

    @Test fun `dismiss can finish while postpone is still counting down`() {
        val timer = ReminderSession(schedule.copy(mini = ReminderTiming(600_000, 1_000)))
        show(timer)
        assertFalse(timer.dismiss(shownAt + 999))
        timer.update(shownAt + 1_000, ON_AND_UNLOCKED)
        assertTrue(timer.postponeVisible)
        assertFalse(timer.canPostpone)
        assertTrue(timer.canDismiss)
        assertTrue(timer.dismiss(shownAt + 1_000))
    }

    @Test fun `both actions are available when their ready periods overlap`() {
        val timer = ReminderSession(schedule.copy(mini = ReminderTiming(600_000, 5_000)))
        show(timer)
        timer.update(shownAt + 4_999, ON_AND_UNLOCKED)
        assertTrue(timer.canPostpone)
        assertFalse(timer.canDismiss)
        timer.update(shownAt + 5_000, ON_AND_UNLOCKED)
        assertTrue(timer.canPostpone)
        assertTrue(timer.canDismiss)
        assertTrue(timer.dismiss(shownAt + 5_000))
    }

    @Test fun `action countdowns round up independently and preserve elapsed time on display failure`() {
        val timer = ReminderSession(schedule.copy(mini = ReminderTiming(600_000, 5_500)))
        show(timer)
        assertEquals(3L, timer.postponeCountdownSeconds)
        assertEquals(6L, timer.countdownSeconds)
        timer.update(shownAt + 2_999, ON_AND_UNLOCKED, countdownPaused = true)
        assertFalse(timer.dismiss(shownAt + 10_000))
        assertEquals(1L, timer.postponeCountdownSeconds)
        assertEquals(3L, timer.countdownSeconds)
        timer.update(shownAt + 10_000, ON_AND_UNLOCKED)
        timer.update(shownAt + 10_001, ON_AND_UNLOCKED)
        assertEquals(0L, timer.postponeCountdownSeconds)
        assertEquals(3L, timer.countdownSeconds)
    }

    @Test fun `custom initial delay and clickable window control session guards`() {
        val timer = ReminderSession(schedule, postponeInitialDelayMillis = 500, postponeWindowMillis = 1_000)
        show(timer)
        assertFalse(timer.postpone(shownAt + 499))
        timer.update(shownAt + 500, ON_AND_UNLOCKED)
        assertTrue(timer.canPostpone)
        timer.update(shownAt + 1_499, ON_AND_UNLOCKED)
        assertTrue(timer.canPostpone)
        assertFalse(timer.postpone(shownAt + 1_500))
        assertFalse(timer.postponeVisible)
    }

    @Test fun `missing reminder and duplicate attempts cannot postpone`() {
        session.update(0, ON_AND_UNLOCKED)
        assertFalse(session.postpone(1))
        session.show(shownAt)
        assertTrue(session.postpone(postponedAt))
        assertFalse(session.postpone(postponedAt + 1))
        assertFalse(session.dismiss(postponedAt + 1))
        assertEquals(29_999L, session.intervalRemainingMillis)
    }

    @Test fun `postpone cannot be clicked off locked or in maps`() {
        for (state in listOf(OFF, ON_AND_LOCKED, ON_AND_UNLOCKED)) {
            val timer = ReminderSession(schedule)
            show(timer)
            timer.update(postponedAt, state, idleAppActive = state == ON_AND_UNLOCKED)
            assertFalse(timer.canPostpone)
            assertFalse(timer.postpone(postponedAt))
            assertTrue(timer.showing)
        }
    }

    @Test fun `failed display pauses button window without making postpone clickable`() {
        show()
        session.update(shownAt + 1_000, ON_AND_UNLOCKED, countdownPaused = true)
        assertFalse(session.postpone(shownAt + 30_000))
        assertEquals(19_000L, session.countdownRemainingMillis)
        session.update(shownAt + 30_000, ON_AND_UNLOCKED)
        assertFalse(session.postpone(shownAt + 31_999))
        assertTrue(session.postpone(shownAt + 32_000))
    }

    @Test fun `delay is five percent of each original tier interval`() {
        val cases = listOf(Triple(MINI, 600_000L, 30_000L),
            Triple(LONG, 1_800_000L, 90_000L), Triple(REST, 7_200_000L, 360_000L))
        for ((level, at, delay) in cases) {
            val timer = ReminderSession(schedule)
            show(timer, at)
            assertEquals(level, timer.activeLevel)
            assertTrue(timer.postpone(at + 3_000))
            assertEquals(level, timer.nextLevel)
            assertEquals(delay, timer.intervalRemainingMillis)
            assertEquals(delay, timer.nextUpdateDelayMillis())
            timer.update(at + 3_000 + delay - 1, ON_AND_UNLOCKED)
            assertFalse(timer.isDue)
            timer.update(at + 3_000 + delay, ON_AND_UNLOCKED)
            assertEquals(level, timer.dueLevel)
        }
    }

    @Test fun `returned reminder restarts full countdown and cannot postpone again`() {
        postpone()
        session.update(returnsAt - 1, ON_AND_UNLOCKED)
        assertFalse(session.isDue)
        session.show(returnsAt)
        assertEquals(MINI, session.activeLevel)
        assertEquals(20_000L, session.countdownRemainingMillis)
        assertFalse(session.postponeVisible)
        assertFalse(session.postpone(returnsAt + 3_000))
        assertFalse(session.dismiss(returnsAt + 19_999))
        assertTrue(session.dismiss(returnsAt + 20_000))
        session.show(returnsAt + 20_000 + 600_000)
        assertEquals(MINI, session.activeLevel)
        assertTrue(session.postponeVisible)
        assertTrue(session.postpone(returnsAt + 20_000 + 603_000))
    }

    @Test fun `elapsed delay expires across off lock and maps without showing while idle`() {
        postpone()
        session.update(postponedAt, OFF)
        assertNull(session.nextUpdateDelayMillis())
        session.update(postponedAt + 10_000, ON_AND_LOCKED)
        assertFalse(session.isDue)
        session.update(postponedAt + 20_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(returnsAt, ON_AND_UNLOCKED)
        assertEquals(0L, session.intervalRemainingMillis)
        assertFalse(session.isDue)
        assertFalse(session.showing)
        // The whole 30s is one idle period: 600s used recovers 30s.
        assertEquals(30_000L, session.intervalRemainingMillis(MINI))
        session.update(returnsAt, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(MINI, session.dueLevel)
        session.show(returnsAt)
        assertEquals(20_000L, session.countdownRemainingMillis)
        assertFalse(session.postponeVisible)
    }

    @Test fun `short idle does not cancel or extend a still running elapsed delay`() {
        postpone()
        session.update(postponedAt, OFF)
        session.update(postponedAt + 10_000, ON_AND_UNLOCKED)
        assertEquals(20_000L, session.intervalRemainingMillis)
        assertEquals(10_000L, session.intervalRemainingMillis(MINI))
        assertFalse(session.isDue)
        session.update(returnsAt, ON_AND_UNLOCKED)
        assertEquals(MINI, session.dueLevel)
    }

    @Test fun `full idle recovery cancels pending reminder without clearing larger tiers`() {
        show(at = 1_790_000)
        val at = 1_793_000L
        assertTrue(session.postpone(at))
        session.update(at, OFF)
        session.update(at + 599_999, ON_AND_LOCKED)
        assertEquals(MINI, session.activeLevel)
        assertEquals(599_999L, session.intervalRemainingMillis(MINI))
        session.update(at + 600_000, ON_AND_UNLOCKED)
        assertNull(session.activeLevel)
        assertFalse(session.showing)
        assertFalse(session.isDue)
        assertEquals(600_000L, session.intervalRemainingMillis(MINI))
        assertEquals(610_000L, session.intervalRemainingMillis(LONG))
        assertEquals(6_010_000L, session.intervalRemainingMillis(REST))
        session.show(at + 1_200_000)
        assertTrue(session.postpone(at + 1_203_000))
    }

    @Test fun `fully recovering a smaller tier does not cancel postponed Long`() {
        show(at = 1_800_000)
        assertTrue(session.postpone(1_803_000))
        session.update(1_803_000, OFF)
        session.update(2_403_000, ON_AND_UNLOCKED)
        assertEquals(600_000L, session.intervalRemainingMillis(MINI))
        assertEquals(600_000L, session.intervalRemainingMillis(LONG))
        assertEquals(LONG, session.dueLevel)
        session.show(2_403_000)
        assertEquals(300_000L, session.countdownRemainingMillis)
        assertFalse(session.postponeVisible)
    }

    @Test fun `Long postponement cancels only when its own tier fully recovers`() {
        show(at = 1_800_000)
        assertTrue(session.postpone(1_803_000))
        session.update(1_803_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(3_602_999, ON_AND_UNLOCKED)
        assertEquals(LONG, session.activeLevel)
        session.update(3_603_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertNull(session.activeLevel)
        assertFalse(session.isDue)
        assertEquals(600_000L, session.intervalRemainingMillis(MINI))
        assertEquals(1_800_000L, session.intervalRemainingMillis(LONG))
        assertEquals(7_200_000L, session.intervalRemainingMillis(REST))
    }

    @Test fun `Rest postponement survives until its last millisecond of usage recovers`() {
        show(at = 7_200_000)
        assertTrue(session.postpone(7_203_000))
        session.update(7_203_000, OFF)
        session.update(14_402_999, ON_AND_LOCKED)
        assertEquals(REST, session.activeLevel)
        assertEquals(7_199_999L, session.intervalRemainingMillis(REST))
        session.update(14_403_000, ON_AND_UNLOCKED)
        assertNull(session.activeLevel)
        assertEquals(600_000L, session.intervalRemainingMillis(MINI))
        assertEquals(1_800_000L, session.intervalRemainingMillis(LONG))
        assertEquals(7_200_000L, session.intervalRemainingMillis(REST))
        assertFalse(session.isDue)
    }

    @Test fun `pending reminder retains identity while other counters advance then normal priority resumes`() {
        show(at = 1_790_000)
        assertEquals(MINI, session.activeLevel)
        assertTrue(session.postpone(1_793_000))
        session.show(1_823_000)
        assertEquals(MINI, session.activeLevel)
        assertEquals(0L, session.intervalRemainingMillis(LONG))
        assertEquals(5_380_000L, session.intervalRemainingMillis(REST))
        assertTrue(session.dismiss(1_843_000))
        assertEquals(600_000L, session.intervalRemainingMillis(MINI))
        assertEquals(LONG, session.dueLevel)
        session.show(1_843_000)
        assertTrue(session.postponeVisible)
        assertTrue(session.dismiss(2_143_000))
        assertEquals(600_000L, session.intervalRemainingMillis(MINI))
        assertEquals(1_800_000L, session.intervalRemainingMillis(LONG))
        assertEquals(5_380_000L, session.intervalRemainingMillis(REST))
    }

    @Test fun `used postpone survives countdown pause and repeated hidden window recreation`() {
        postpone()
        session.show(returnsAt)
        session.update(returnsAt + 1_000, ON_AND_UNLOCKED, countdownPaused = true)
        session.update(returnsAt + 11_000, ON_AND_UNLOCKED)
        assertEquals(19_000L, session.countdownRemainingMillis)
        session.show(returnsAt + 11_000)
        session.update(returnsAt + 12_000, OFF)
        session.update(returnsAt + 13_000, ON_AND_LOCKED)
        session.update(returnsAt + 14_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(returnsAt + 15_000, ON_AND_UNLOCKED, idleAppActive = false)
        session.show(returnsAt + 15_000)
        assertFalse(session.postponeVisible)
        assertFalse(session.postpone(returnsAt + 15_000))
        assertEquals(15_000L, session.countdownRemainingMillis)
    }

    @Test fun `pending reminder does not issue duplicate active use warnings`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(540_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.takeAdvanceWarning())
        session.show(shownAt)
        assertTrue(session.postpone(postponedAt))
        assertNull(session.takeAdvanceWarning())
        session.update(returnsAt, ON_AND_UNLOCKED)
        assertNull(session.takeAdvanceWarning())
    }
}
