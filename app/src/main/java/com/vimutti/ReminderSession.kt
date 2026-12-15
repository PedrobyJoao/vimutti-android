package com.vimutti

enum class ScreenState {
    OFF,
    ON_AND_LOCKED, // Screen On and phone Locked
    ON_AND_UNLOCKED, // Screen On and phone Unlocked
}

/** In-memory timing; callers supply monotonic milliseconds. */
class ReminderSession(
    private val schedule: ReminderSchedule = ReminderConfig.SCHEDULE,
    private val advanceWarningMillis: Long = ReminderConfig.ADVANCE_WARNING_MILLIS,
) {
    private var updatedAt: Long? = null
    private var idleSince: Long? = null
    private val accumulatedMillis = LongArray(ReminderLevel.entries.size)
    private val advanceWarned = BooleanArray(ReminderLevel.entries.size)
    private var idleAccumulatedMillis = accumulatedMillis.copyOf()
    private var countdownPaused = false

    var screenState = ScreenState.ON_AND_LOCKED
        private set
    var mapAppActive = false
        private set
    var activeLevel: ReminderLevel? = null
        private set
    var countdownRemainingMillis: Long? = null
        private set

    val showing: Boolean get() = countdownRemainingMillis != null
    private val idle: Boolean
        get() = screenState != ScreenState.ON_AND_UNLOCKED ||
            mapAppActive
    
    /** Earliest counter, with the largest level winning ties. */
    val nextLevel: ReminderLevel
        get() = ReminderLevel.entries.reversed().minBy {
            intervalRemainingMillis(it)
        }
    val intervalRemainingMillis: Long
        get() = intervalRemainingMillis(nextLevel)
    val dueLevel: ReminderLevel?
        get() = if (!idle && !showing && intervalRemainingMillis == 0L) {
            nextLevel
        } else null
    val isDue: Boolean
        get() = dueLevel != null
    val remainingSeconds: Long
        get() = seconds(intervalRemainingMillis)
    val countdownSeconds: Long
        get() = seconds(countdownRemainingMillis ?: 0L)

    /** Only the next reminder is advertised; ties use normal tier precedence. */
    val advanceWarningLevel: ReminderLevel?
        get() = nextLevel.takeIf {
            !idle && !showing && intervalRemainingMillis in 1..advanceWarningMillis
        }

    /** Consume once per approach to a reminder, even if notifications are blocked. */
    fun takeAdvanceWarning(): ReminderLevel? {
        val level = advanceWarningLevel ?: return null
        if (advanceWarned[level.ordinal]) return null
        advanceWarned[level.ordinal] = true
        return level
    }

    fun intervalRemainingMillis(level: ReminderLevel): Long =
        schedule[level].intervalMillis - accumulatedMillis[level.ordinal]

    /** Account for the old state before screen/app transitions. */
    fun update(
        now: Long,
        screenState: ScreenState,
        countdownPaused: Boolean = false,
        mapAppActive: Boolean = this.mapAppActive,
    ) {
        val elapsed = updatedAt?.let { now - it } ?: 0L
        require(elapsed >= 0)
        val remaining = countdownRemainingMillis
        if (remaining != null) {
            // Only a display failure pauses time, never lock/off/maps.
            if (!this.countdownPaused || idle) {
                countdownRemainingMillis =
                    (remaining - elapsed).coerceAtLeast(0)
            }
        } else if (!idle) {
            for (level in ReminderLevel.entries) {
                val index = level.ordinal
                accumulatedMillis[index] = (accumulatedMillis[index] +
                    elapsed).coerceAtMost(schedule[level].intervalMillis)
            }
        } else {
            idleSince?.let { start ->
                val idleMillis = now - start
                for (level in ReminderLevel.entries) {
                    val interval = schedule[level].intervalMillis
                    val original = idleAccumulatedMillis[level.ordinal]
                    // One snapshot for the entire idle period; each
                    // tier recovers proportionally to its own interval.
                    val recovered = if (idleMillis >= interval) {
                        original
                    } else {
                        (original.toDouble() * idleMillis / interval).toLong()
                    }
                    accumulatedMillis[level.ordinal] = original - recovered
                }
            }
        }
        val nextIdle = screenState != ScreenState.ON_AND_UNLOCKED ||
            mapAppActive
        if (!nextIdle || showing) {
            idleSince = null
        } else if (idleSince == null) {
            idleSince = now
            idleAccumulatedMillis = accumulatedMillis.copyOf()
        }
        updatedAt = now
        this.screenState = screenState
        this.mapAppActive = mapAppActive
        this.countdownPaused = countdownPaused && !nextIdle
        for (level in ReminderLevel.entries) {
            if (intervalRemainingMillis(level) > advanceWarningMillis) {
                advanceWarned[level.ordinal] = false
            }
        }
    }

    /** Call only after the window has been added successfully. */
    fun show(now: Long) {
        update(now, screenState)
        if (showing) return
        val level = checkNotNull(dueLevel)
        activeLevel = level
        countdownRemainingMillis = schedule[level].durationMillis
        idleSince = null
    }

    fun dismiss(now: Long): Boolean {
        update(now, screenState)
        if (idle || countdownRemainingMillis != 0L) return false
        val completed = checkNotNull(activeLevel)
        for (level in ReminderLevel.entries) {
            if (level <= completed) {
                accumulatedMillis[level.ordinal] = 0L
                advanceWarned[level.ordinal] = false
            }
        }
        activeLevel = null
        countdownRemainingMillis = null
        return true
    }

    /** 
      It returns how many milliseconds the service should wait before
      checking the session again.

      A lit lock screen must keep checking for a missed unlock. 
    */
    fun nextUpdateDelayMillis(): Long? = when (screenState) {
        ScreenState.OFF -> null
        ScreenState.ON_AND_LOCKED -> ReminderConfig.LOCK_CHECK_MILLIS
        ScreenState.ON_AND_UNLOCKED -> if (mapAppActive) {
            ReminderConfig.APP_USAGE_POLL_MILLIS
        } else if (showing && countdownSeconds > 0) {
            ReminderConfig.COUNTDOWN_CHECK_MILLIS
        } else if (showing) {
            ReminderConfig.APP_USAGE_POLL_MILLIS
        } else {
            val remaining = intervalRemainingMillis
            if (remaining > advanceWarningMillis) {
                remaining - advanceWarningMillis
            } else remaining.coerceAtLeast(1)
        }
    }

    private fun seconds(millis: Long): Long =
        millis / 1_000L + if (millis % 1_000L == 0L) 0L else 1L

}
