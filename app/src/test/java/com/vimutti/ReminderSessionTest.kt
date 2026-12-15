package com.vimutti

import com.vimutti.ScreenState.OFF
import com.vimutti.ScreenState.ON_AND_LOCKED
import com.vimutti.ScreenState.ON_AND_UNLOCKED
import org.junit.Assert.*
import org.junit.Test

class ReminderSessionTest {
    // Updates take millisecond timestamps, not durations to add.
    private fun newSession() = ReminderSession(
        ReminderSchedule(
            mini = ReminderTiming(60_000, 10_000),
            long = ReminderTiming(180_000, 30_000),
            rest = ReminderTiming(720_000, 60_000),
        ),
        postponeWindowMillis = 0, // Isolate the existing countdown rules.
    )
    private val session = newSession()

    private fun showReminder() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(60_000, ON_AND_UNLOCKED)
        session.show(60_000)
    }

    @Test fun `long idle resets interval without counting as use`() {
        session.update(0, OFF)
        session.update(100_000, ON_AND_UNLOCKED)
        assertEquals(60L, session.remainingSeconds)

        // user stays off for 380 seconds (which is greater than
        // configured interval)
        session.update(120_000, OFF)
        assertEquals(40L, session.remainingSeconds)
        session.update(500_000, OFF)

        // reseted
        session.update(600_000, ON_AND_UNLOCKED)
        assertEquals(60L, session.remainingSeconds)

        session.update(659_999, ON_AND_UNLOCKED)
        assertFalse(session.isDue)
        session.update(660_000, ON_AND_UNLOCKED)
        assertTrue(session.isDue)
    }

    @Test fun `idle recovery scales with the configured interval`() {
        for (interval in listOf(60_000L, 600_000L)) {
            val timer = ReminderSession(
                ReminderSchedule(
                    mini = ReminderTiming(interval, 10_000),
                    long = ReminderTiming(interval * 3, 30_000),
                    rest = ReminderTiming(interval * 12, 60_000),
                ),
            )
            // Use 90% of the interval, then rest for 10% of it.
            val used = interval * 9 / 10
            timer.update(0, ON_AND_UNLOCKED)
            timer.update(used, ON_AND_LOCKED)
            timer.update(used + interval / 10, ON_AND_UNLOCKED)
            // 90% used * 90% retained = 81% used, leaving 19%.
            assertEquals(
                interval * 19 / 100,
                timer.intervalRemainingMillis,
            )
        }
    }

    @Test fun `idle polling does not compound recovery`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(30_000, ON_AND_LOCKED)
        // 15s idle clears 25% of 30s used: 37.5s remain.
        session.update(45_000, OFF)
        assertEquals(37_500L, session.intervalRemainingMillis)
        
        // 30s total idle halves the original 30s used: 45s remain.
        // Switching between locked and off keeps one idle snapshot.
        session.update(60_000, ON_AND_LOCKED)
        assertEquals(45_000L, session.intervalRemainingMillis)
        session.update(60_000, ON_AND_UNLOCKED)
        assertEquals(45_000L, session.intervalRemainingMillis)

        // A new idle period starts from the newly accumulated usage.
        session.update(70_000, ON_AND_LOCKED)
        // 25s used, then 30s idle: 12.5s used and 47.5s remain.
        session.update(100_000, ON_AND_UNLOCKED)
        assertEquals(47_500L, session.intervalRemainingMillis)
    }

    @Test fun `idle clears usage at interval boundary and beyond`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(54_000, ON_AND_LOCKED)
        session.update(113_999, ON_AND_LOCKED)
        // The formula leaves 0.9ms used; recovery rounds down to ms.
        assertEquals(59_999L, session.intervalRemainingMillis)
        // A full 60s idle period clears usage; longer idle adds no credit.
        session.update(114_000, ON_AND_LOCKED)
        assertEquals(60_000L, session.intervalRemainingMillis)
        session.update(600_000, ON_AND_UNLOCKED)
        assertEquals(60_000L, session.intervalRemainingMillis)
        assertFalse(session.isDue)
    }

    @Test fun `due but unshown reminder also receives recovery`() {
        session.update(0, ON_AND_UNLOCKED)
        // The interval ends as the screen turns off, before show().
        session.update(60_000, OFF)
        assertFalse(session.isDue)
        assertNull(session.nextUpdateDelayMillis())
        // 30s idle clears half of the 60s used: 30s remain.
        session.update(90_000, ON_AND_UNLOCKED)
        assertEquals(30_000L, session.intervalRemainingMillis)
        assertFalse(session.isDue)
        session.update(120_000, ON_AND_UNLOCKED)
        assertTrue(session.isDue)
    }
    
    // --------------- Map-related timing rules ---------------

    @Test fun `map use recovers time then normal counting resumes`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(30_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertEquals(30_000L, session.intervalRemainingMillis)
        assertEquals(ON_AND_UNLOCKED, session.screenState)
        assertTrue(session.idleAppActive)

        // 30s in maps recovers half of the 30s previously used.
        session.update(60_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(45_000L, session.intervalRemainingMillis)
        session.update(104_999, ON_AND_UNLOCKED)
        assertFalse(session.isDue)
        session.update(105_000, ON_AND_UNLOCKED)
        assertTrue(session.isDue)
    }

    @Test fun `maps lock and screen off form one idle period`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(30_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(40_000, ON_AND_UNLOCKED)
        assertEquals(35_000L, session.intervalRemainingMillis)
        session.update(45_000, ON_AND_LOCKED, idleAppActive = false)
        session.update(50_000, OFF)
        session.update(60_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertEquals(45_000L, session.intervalRemainingMillis)
        // A full interval of uninterrupted idle clears all usage.
        session.update(90_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(60_000L, session.intervalRemainingMillis)
    }

    @Test fun `entering maps when due suppresses and recovers it`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(60_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertFalse(session.isDue)
        assertFalse(session.showing)
        // No busy loop when the interval is zero but maps is active.
        assertEquals(
            ReminderConfig.APP_USAGE_POLL_MILLIS,
            session.nextUpdateDelayMillis(),
        )
        session.update(90_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(30_000L, session.intervalRemainingMillis)
        assertFalse(session.isDue)
    }

    @Test fun `existing reminder counts down in maps and returns`() {
        showReminder()
        session.update(63_000, ON_AND_UNLOCKED, idleAppActive = true)
        assertEquals(7_000L, session.countdownRemainingMillis)
        session.update(65_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertEquals(5_000L, session.countdownRemainingMillis)
        assertTrue(session.showing)
        assertFalse(session.dismiss(65_000))
        assertTrue(session.dismiss(70_000))
    }

    @Test fun `finished reminder in maps still needs dismissal`() {
        showReminder()
        session.update(63_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(130_000, ON_AND_UNLOCKED)
        assertEquals(0L, session.countdownSeconds)
        assertEquals(0L, session.intervalRemainingMillis)
        assertTrue(session.showing)
        assertFalse(session.dismiss(130_000))
        session.update(140_000, ON_AND_UNLOCKED, idleAppActive = false)
        assertTrue(session.showing)
        assertTrue(session.dismiss(140_000))
        assertEquals(60_000L, session.intervalRemainingMillis)
    }

    @Test fun `maps lock and off all continue an active countdown`() {
        showReminder()
        session.update(63_000, ON_AND_UNLOCKED, idleAppActive = true)
        session.update(65_000, ON_AND_LOCKED)
        session.update(100_000, OFF)
        assertEquals(0L, session.countdownRemainingMillis)
        assertNull(session.nextUpdateDelayMillis())
        session.update(102_000, ON_AND_UNLOCKED)
        assertEquals(0L, session.countdownRemainingMillis)
        assertTrue(session.idleAppActive)
    }

    @Test fun `countdown pause does not count as idle`() {
        session.update(0, ON_AND_UNLOCKED)
        // A countdown-only pause must not forgive active phone use.
        session.update(60_000, ON_AND_UNLOCKED, countdownPaused = true)
        session.update(120_000, ON_AND_UNLOCKED)
        assertTrue(session.isDue)
        session.show(120_000)
        // After 3s displayed, freeze the remaining 7s.
        session.update(123_000, ON_AND_UNLOCKED, countdownPaused = true)
        assertEquals(7_000L, session.countdownRemainingMillis)
        // Resuming does not charge the paused time.
        session.update(180_000, ON_AND_UNLOCKED)
        assertEquals(7_000L, session.countdownRemainingMillis)
        session.update(181_000, ON_AND_UNLOCKED)
        assertEquals(6_000L, session.countdownRemainingMillis)
    }

    @Test fun `lit lock screen continues countdown without resetting`() {
        showReminder()
        session.update(63_250, ON_AND_LOCKED)
        assertEquals(6_750L, session.countdownRemainingMillis)

        session.update(66_250, ON_AND_LOCKED)
        assertEquals(3_750L, session.countdownRemainingMillis)
        session.update(68_250, ON_AND_UNLOCKED)
        session.show(68_250)
        session.update(69_999, ON_AND_UNLOCKED)
        assertEquals(1L, session.countdownSeconds)
        assertFalse(session.dismiss(69_999))
        assertTrue(session.dismiss(70_000))
    }

    @Test fun `screen off and lit lock screen both count down`() {
        showReminder()
        session.update(63_000, OFF)
        assertEquals(7_000L, session.countdownRemainingMillis)
        assertNull(session.nextUpdateDelayMillis())

        // 3s off consumes 3s; waking to the lock screen keeps counting.
        session.update(66_000, ON_AND_LOCKED)
        assertEquals(4_000L, session.countdownRemainingMillis)
        session.update(68_000, OFF)
        assertEquals(2_000L, session.countdownRemainingMillis)
        session.update(69_000, ON_AND_UNLOCKED)
        assertEquals(1_000L, session.countdownRemainingMillis)
    }

    @Test fun `countdown finished while off still needs dismissal`() {
        showReminder()
        session.update(63_000, OFF)
        assertNull(session.nextUpdateDelayMillis())

        // Stay off longer than the interval, without intermediate ticks.
        session.update(130_000, OFF)
        assertEquals(0L, session.countdownRemainingMillis)
        assertTrue(session.showing)
        assertFalse(session.dismiss(130_000))
        assertTrue(session.showing)

        // Waking to the lock screen still does not allow dismissal.
        session.update(140_000, ON_AND_LOCKED)
        assertFalse(session.dismiss(140_000))

        // Unlock enables dismissal, not an automatic new interval.
        session.update(150_000, ON_AND_UNLOCKED)
        assertTrue(session.showing)
        assertFalse(session.isDue)
        assertTrue(session.dismiss(150_000))
        assertFalse(session.showing)
        assertEquals(60_000L, session.intervalRemainingMillis)
    }

    @Test fun `hidden reminder schedules checks with screen on`() {
        showReminder()
        session.update(63_000, ON_AND_LOCKED)

        // Model the screen remaining on but locked.
        session.update(100_000, ON_AND_LOCKED)
        val delay = session.nextUpdateDelayMillis()
        assertEquals(ReminderConfig.LOCK_CHECK_MILLIS, delay)
        session.update(100_000 + delay!!, ON_AND_LOCKED)
        assertEquals(0L, session.countdownSeconds)

        // Model the caller reporting that the phone is unlocked.
        session.update(110_000, ON_AND_UNLOCKED)
        assertEquals(
            ReminderConfig.APP_USAGE_POLL_MILLIS,
            session.nextUpdateDelayMillis(),
        )
    }

    @Test fun `idle interval schedules checks while screen is on`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(60_000, ON_AND_LOCKED)
        // 40s idle clears 40s of a fully used 60s interval.
        session.update(100_000, ON_AND_LOCKED)
        assertEquals(40_000L, session.intervalRemainingMillis)
        assertFalse(session.isDue)
        assertEquals(
            ReminderConfig.LOCK_CHECK_MILLIS,
            session.nextUpdateDelayMillis(),
        )
        // Idle lasts through this timestamp: 41s have recovered.
        session.update(101_000, ON_AND_UNLOCKED)
        assertEquals(41_000L, session.intervalRemainingMillis)
        assertFalse(session.isDue)
        assertEquals(
            41_000L,
            session.nextUpdateDelayMillis(),
        )
    }

    @Test fun `normal interval waits until due instead of one second ticks`() {
        session.update(0, ON_AND_UNLOCKED)
        assertEquals(60_000L, session.nextUpdateDelayMillis())
        session.update(59_950, ON_AND_UNLOCKED)
        assertEquals(50L, session.nextUpdateDelayMillis())
    }

    @Test fun `visible countdown uses its own fast timer until dismissal is ready`() {
        showReminder()
        assertEquals(ReminderConfig.COUNTDOWN_CHECK_MILLIS, session.nextUpdateDelayMillis())
        session.update(70_000, ON_AND_UNLOCKED)
        assertEquals(ReminderConfig.APP_USAGE_POLL_MILLIS, session.nextUpdateDelayMillis())
    }

    @Test fun `dismiss checks time even between UI updates`() {
        showReminder()
        assertEquals(10L, session.countdownSeconds)
        assertFalse(session.dismiss(69_999))
        assertEquals(1L, session.countdownSeconds)
        assertTrue(session.showing)
        assertTrue(session.dismiss(70_000))
        assertFalse(session.showing)
    }

    @Test fun `zero countdown needs unlock and explicit dismissal`() {
        showReminder()
        // A finished timer still needs dismissal after unlocking.
        session.update(80_000, ON_AND_LOCKED)
        assertEquals(0L, session.countdownSeconds)
        assertTrue(session.showing)
        assertFalse(session.dismiss(90_000))
        session.update(100_000, ON_AND_UNLOCKED)
        assertTrue(session.showing)
        assertFalse(session.isDue)
        assertTrue(session.dismiss(100_000))
    }

    @Test fun `dismiss starts a full interval without catchup`() {
        showReminder()
        // Waiting far past zero must not shorten the next interval.
        assertTrue(session.dismiss(600_000))
        assertEquals(60L, session.remainingSeconds)
        assertFalse(session.dismiss(600_001))
        session.update(659_999, ON_AND_UNLOCKED)
        assertFalse(session.isDue)
        session.update(660_000, ON_AND_UNLOCKED)
        assertTrue(session.isDue)
    }

    @Test fun `countdown starts only when window is shown`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(60_000, ON_AND_UNLOCKED)
        // Being overdue does not start the 10s countdown.
        session.update(100_000, ON_AND_UNLOCKED)
        assertTrue(session.isDue)
        assertFalse(session.showing)
        session.show(100_000)
        session.update(100_001, ON_AND_UNLOCKED)
        assertEquals(10L, session.countdownSeconds)
        // Calling show() again must not restart the countdown.
        session.show(101_000)
        assertEquals(9L, session.countdownSeconds)
    }

    @Test fun `new sessions do not share timing state`() {
        session.update(0, ON_AND_UNLOCKED)
        session.update(30_000, ON_AND_UNLOCKED)
        val freshIntervalSession = newSession()
        freshIntervalSession.update(40_000, ON_AND_UNLOCKED)
        assertEquals(60L, freshIntervalSession.remainingSeconds)

        session.update(60_000, ON_AND_UNLOCKED)
        session.show(60_000)
        session.update(65_000, ON_AND_UNLOCKED)
        val freshReminderSession = newSession()
        freshReminderSession.update(70_000, ON_AND_UNLOCKED)
        assertFalse(freshReminderSession.showing)
        assertEquals(60L, freshReminderSession.remainingSeconds)
    }

    @Test fun `fresh session cannot dismiss or become due`() {
        assertEquals(ON_AND_LOCKED, session.screenState)
        assertFalse(session.isDue)
        assertFalse(session.showing)
        assertFalse(session.dismiss(100_000))
        assertEquals(60L, session.remainingSeconds)
        assertEquals(0L, session.countdownSeconds)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid interval is rejected`() {
        ReminderTiming(0, 10_000)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid countdown is rejected`() {
        ReminderTiming(60_000, 0)
    }
}
