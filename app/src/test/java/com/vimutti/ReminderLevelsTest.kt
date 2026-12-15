package com.vimutti

import com.vimutti.ReminderLevel.LONG
import com.vimutti.ReminderLevel.MINI
import com.vimutti.ReminderLevel.REST
import com.vimutti.ScreenState.OFF
import com.vimutti.ScreenState.ON_AND_LOCKED
import com.vimutti.ScreenState.ON_AND_UNLOCKED
import org.junit.Assert.*
import org.junit.Test

class ReminderLevelsTest {
    private val schedule = ReminderSchedule(
        mini = ReminderTiming(60_000, 10_000),
        long = ReminderTiming(180_000, 30_000),
        rest = ReminderTiming(720_000, 60_000),
    )
    private val session = ReminderSession(schedule, postponeWindowMillis = 0)

    @Test fun `next reminder chooses the longest level when intervals tie exactly`() {
        val tied = ReminderSession(ReminderSchedule(
            mini = ReminderTiming(60_000, 10_000),
            long = ReminderTiming(60_000, 30_000),
            rest = ReminderTiming(60_000, 60_000),
        ))
        assertEquals(REST, tied.nextLevel)
        assertEquals(60L, tied.remainingSeconds)
    }

    @Test fun `defaults enable Mini and Long and retain disabled Rest timing`() {
        val defaults = ReminderConfig.SCHEDULE
        assertEquals(ReminderTiming(600_000, 20_000), defaults.mini)
        assertEquals(ReminderTiming(1_800_000, 300_000), defaults.long)
        assertEquals(ReminderTiming(7_200_000, 1_800_000, enabled = false), defaults.rest)
        assertEquals(listOf(MINI, LONG), defaults.enabledLevels)
        val fresh = ReminderSession()
        assertEquals(600_000L, fresh.intervalRemainingMillis(MINI))
        assertEquals(1_800_000L, fresh.intervalRemainingMillis(LONG))
        assertEquals(7_200_000L, fresh.intervalRemainingMillis(REST))
    }

    @Test fun `disabled Rest never replaces Long even after its retained interval`() {
        val timer = ReminderSession()
        timer.update(0, ON_AND_UNLOCKED)
        timer.update(7_200_000, ON_AND_UNLOCKED)
        assertEquals(LONG, timer.dueLevel)
        timer.show(7_200_000)
        assertEquals(300_000L, timer.countdownRemainingMillis)
        assertTrue(timer.dismiss(7_500_000))
        assertEquals(MINI, timer.nextLevel)
        assertEquals(600_000L, timer.intervalRemainingMillis)
    }

    @Test fun `Rest can be re-enabled without changing its timing`() {
        val defaults = ReminderConfig.SCHEDULE
        val timer = ReminderSession(defaults.copy(rest = defaults.rest.copy(enabled = true)))
        timer.update(0, ON_AND_UNLOCKED)
        timer.update(7_200_000, ON_AND_UNLOCKED)
        assertEquals(REST, timer.dueLevel)
        timer.show(7_200_000)
        assertEquals(1_800_000L, timer.countdownRemainingMillis)
        assertTrue(timer.dismiss(9_000_000))
        assertEquals(MINI, timer.nextLevel)
    }

    @Test fun `any single enabled level can be scheduled without disabled levels winning ties`() {
        for (enabled in ReminderLevel.entries) {
            val timer = ReminderSession(ReminderSchedule(
                mini = ReminderTiming(60_000, 20_000, enabled = enabled == MINI),
                long = ReminderTiming(60_000, 30_000, enabled = enabled == LONG),
                rest = ReminderTiming(60_000, 60_000, enabled = enabled == REST),
            ))
            assertEquals(enabled, timer.nextLevel)
            timer.update(0, ON_AND_UNLOCKED)
            timer.update(60_000, ON_AND_UNLOCKED)
            assertEquals(enabled, timer.dueLevel)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `schedule requires at least one enabled level`() {
        ReminderSchedule(
            mini = schedule.mini.copy(enabled = false),
            long = schedule.long.copy(enabled = false),
            rest = schedule.rest.copy(enabled = false),
        )
    }

    @Test fun `unlocked time advances all counters without input events`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(30_000, ON_AND_UNLOCKED)
        assertRemaining(30_000, 150_000, 690_000)
        assertEquals(MINI, session.nextLevel)
        assertNull(session.dueLevel)
    }

    @Test fun `Mini freezes all counters even while hidden and waiting for dismissal`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(165_000, ON_AND_UNLOCKED)
        session.show(165_000)
        assertEquals(MINI, session.activeLevel)
        session.update(168_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(169_000, ON_AND_LOCKED)
        session.update(170_000, OFF)
        session.update(900_000, OFF)
        assertEquals(0L, session.countdownRemainingMillis)
        assertRemaining(0, 15_000, 555_000)
        assertFalse(session.dismiss(900_000))

        session.update(901_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(MINI, session.activeLevel)
        assertRemaining(0, 15_000, 555_000)
        assertTrue(session.dismiss(901_000))
        assertRemaining(60_000, 15_000, 555_000)
        assertEquals(LONG, session.nextLevel)
        assertEquals(15L, session.remainingSeconds)
        session.update(916_000, ON_AND_UNLOCKED)
        assertEquals(LONG, session.dueLevel)
        assertRemaining(45_000, 0, 540_000)
    }

    @Test fun `Long takes precedence over Mini and resets only those two counters`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(180_000, ON_AND_UNLOCKED)
        assertEquals(LONG, session.dueLevel)
        session.show(180_000)
        assertEquals(LONG, session.activeLevel)
        assertEquals(30_000L, session.countdownRemainingMillis)
        assertFalse(session.dismiss(209_999))
        assertTrue(session.dismiss(210_000))
        assertRemaining(60_000, 180_000, 540_000)
        assertFalse(session.isDue)
    }

    @Test fun `Rest takes precedence over both smaller levels and resets all counters`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(720_000, ON_AND_UNLOCKED)
        assertEquals(REST, session.dueLevel)
        session.show(720_000)
        assertEquals(REST, session.activeLevel)
        assertEquals(60_000L, session.countdownRemainingMillis)
        assertTrue(session.dismiss(780_000))
        assertRemaining(60_000, 180_000, 720_000)
        assertEquals(MINI, session.nextLevel)
        assertNull(session.activeLevel)
    }

    @Test fun `repeated smaller reminders preserve progress toward Long and Rest`() {
        session.update(0, ON_AND_UNLOCKED)
        var now = 0L
        val expected = listOf(
            MINI, MINI, LONG, MINI, MINI, LONG,
            MINI, MINI, LONG, MINI, MINI, REST,
        )
        for (level in expected) {
            now += 60_000
            session.update(now, ON_AND_UNLOCKED)
            assertEquals(level, session.dueLevel)
            session.show(now)
            now += schedule[level].durationMillis
            assertTrue(session.dismiss(now))
        }
        assertRemaining(60_000, 180_000, 720_000)
    }

    @Test fun `idle subtracts equal time from every tier across polling and transitions`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(54_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(60_000, ON_AND_LOCKED, idleAppActive = false)
        session.update(63_000, OFF)
        session.update(66_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(72_000, ON_AND_UNLOCKED, idleAppActive = false)
        // All three counters retain 36s after 54s use and 18s idle.
        assertRemaining(24_000, 144_000, 684_000)

        val unpolled = ReminderSession(schedule)
        unpolled.update(0, ON_AND_UNLOCKED)
        unpolled.update(54_000, OFF)
        unpolled.update(72_000, ON_AND_UNLOCKED)
        for (level in ReminderLevel.entries) {
            assertEquals(
                session.intervalRemainingMillis(level),
                unpolled.intervalRemainingMillis(level),
            )
        }
    }

    @Test fun `full idle recovery of Mini does not erase larger tier usage`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(240_000, ON_AND_LOCKED)
        assertRemaining(0, 0, 480_000)
        session.update(300_000, OFF)
        assertRemaining(60_000, 60_000, 540_000)
        session.update(420_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertRemaining(60_000, 180_000, 660_000)
        session.update(900_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertRemaining(60_000, 180_000, 720_000)
        assertFalse(session.isDue)
        // Excess idle is not stored for any tier.
        session.update(901_000, ON_AND_UNLOCKED)
        assertRemaining(59_000, 179_000, 719_000)
    }

    @Test fun `failed display does not start countdown or prevent a larger level becoming due`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(60_000, ON_AND_UNLOCKED)
        assertEquals(MINI, session.dueLevel)
        // No show() until a window is successfully added.
        session.update(180_000, ON_AND_UNLOCKED)
        assertNull(session.activeLevel)
        assertNull(session.countdownRemainingMillis)
        assertEquals(LONG, session.dueLevel)
        session.show(180_000)
        assertEquals(LONG, session.activeLevel)
        assertEquals(30_000L, session.countdownRemainingMillis)
    }

    @Test fun `a display failure pause ends when the reminder becomes normally hidden`() {
        for (hidden in listOf(OFF, ON_AND_LOCKED, ON_AND_UNLOCKED)) {
            val timer = ReminderSession(schedule)
            timer.update(0, ON_AND_UNLOCKED)
            timer.update(60_000, ON_AND_UNLOCKED)
            timer.show(60_000)
            timer.update(63_000, ON_AND_UNLOCKED, countdownPaused = true)
            timer.update(90_000, hidden, idleAppActive = hidden == ON_AND_UNLOCKED)
            assertEquals(7_000L, timer.countdownRemainingMillis)
            timer.update(93_000, hidden)
            assertEquals(4_000L, timer.countdownRemainingMillis)
            assertEquals(120_000L, timer.intervalRemainingMillis(LONG))
            timer.update(100_000, ON_AND_UNLOCKED, idleAppActive = false)
            assertTrue(timer.dismiss(100_000))
            assertEquals(120_000L, timer.intervalRemainingMillis(LONG))
        }
    }

    @Test fun `fresh session has no counters or active reminder from an older session`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(180_000, ON_AND_UNLOCKED)
        session.show(180_000)
        val fresh = ReminderSession(schedule)
        fresh.update(999_000, ON_AND_UNLOCKED)
        assertEquals(60_000L, fresh.intervalRemainingMillis(MINI))
        assertEquals(180_000L, fresh.intervalRemainingMillis(LONG))
        assertEquals(720_000L, fresh.intervalRemainingMillis(REST))
        assertNull(fresh.activeLevel)
        assertNull(fresh.countdownRemainingMillis)
        assertFalse(fresh.isDue)
    }

    private fun assertRemaining(mini: Long, long: Long, rest: Long) {
        assertEquals(mini, session.intervalRemainingMillis(MINI))
        assertEquals(long, session.intervalRemainingMillis(LONG))
        assertEquals(rest, session.intervalRemainingMillis(REST))
    }
}
