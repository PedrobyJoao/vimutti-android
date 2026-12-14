package com.vimutti

import com.vimutti.MapAppTracker.Event.*
import org.junit.Assert.*
import org.junit.Test

class ForegroundUsageTest {
    private val queries = mutableListOf<Pair<Long, Long>>()
    private var events = emptyList<UsageActivityEvent>()
    private val usage = ForegroundUsage({ begin, end ->
        queries.add(begin to end)
        events.asSequence()
    }, setOf("test.maps"))

    @Test fun `first check is bounded then polls query only new events`() {
        events = listOf(UsageActivityEvent(RESUMED, "test.maps", "Map"))
        usage.check(100_000_000)
        assertEquals(listOf(13_600_000L to 100_000_000L), queries)
        assertTrue(usage.mapAppActive)
        events = emptyList()
        usage.check(100_005_000)
        assertEquals(100_000_000L to 100_005_000L, queries.last())
        assertTrue(usage.mapAppActive)
        events = listOf(UsageActivityEvent(RESUMED, "test.browser", "Browser"))
        usage.check(100_010_000)
        assertFalse(usage.mapAppActive)
    }

    @Test fun `screen off gap queries intervening transitions rather than reusing stale map state`() {
        events = listOf(UsageActivityEvent(RESUMED, "test.maps", "Map"))
        usage.check(1_000_000)
        events = listOf(UsageActivityEvent(PAUSED, "test.maps", "Map"))
        usage.check(86_000_000)
        assertEquals(1_000_000L to 86_000_000L, queries.last())
        assertFalse(usage.mapAppActive)
    }

    @Test fun `clock rollback resets the cursor and stale state`() {
        events = listOf(UsageActivityEvent(RESUMED, "test.maps", "Map"))
        usage.check(1_000_000)
        events = emptyList()
        usage.check(100_000)
        assertEquals(0L to 100_000L, queries.last())
        assertFalse(usage.mapAppActive)
    }

    @Test fun `query failure is surfaced rather than accepted as a successful check`() {
        val failing = ForegroundUsage({ _, _ -> throw SecurityException("revoked") })
        assertThrows(SecurityException::class.java) { failing.check(1_000_000) }
    }

    @Test fun `foreground detection preserves idle recovery and the same active reminder`() {
        val session = ReminderSession(ReminderSchedule(
            ReminderTiming(60_000, 10_000),
            ReminderTiming(180_000, 30_000),
            ReminderTiming(720_000, 60_000),
        ))
        fun update(now: Long, app: String) {
            events = listOf(UsageActivityEvent(RESUMED, app, "Activity"))
            usage.check(1_000_000 + now)
            session.update(now, ScreenState.ON_AND_UNLOCKED, mapAppActive = usage.mapAppActive)
        }
        update(0, "test.browser")
        update(30_000, "test.maps")
        update(60_000, "test.browser")
        assertEquals(45_000L, session.intervalRemainingMillis)
        update(105_000, "test.browser")
        session.show(105_000)
        update(108_000, "test.maps")
        assertFalse(session.dismiss(108_000))
        update(120_000, "test.browser")
        assertEquals(ReminderLevel.MINI, session.activeLevel)
        assertEquals(0L, session.countdownSeconds)
        assertTrue(session.dismiss(120_000))
    }
}
