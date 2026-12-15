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
    private val postponeInitialDelayMillis: Long = ReminderConfig.POSTPONE_INITIAL_DELAY_MILLIS,
    private val postponeWindowMillis: Long = ReminderConfig.POSTPONE_WINDOW_MILLIS,
) {
    init {
        require(postponeInitialDelayMillis >= 0)
        require(postponeWindowMillis >= 0)
    }

    private var updatedAt: Long? = null
    private var idleSince: Long? = null
    private val accumulatedMillis = LongArray(ReminderLevel.entries.size)
    private val advanceWarned = BooleanArray(ReminderLevel.entries.size)
    private var idleAccumulatedMillis = accumulatedMillis.copyOf()
    private var countdownPaused = false
    private var reminderElapsedMillis = 0L
    private var postponeUsed = false
    private var postponedUntil: Long? = null

    var screenState = ScreenState.ON_AND_LOCKED
        private set
    var idleAppActive = false
        private set
    var activeLevel: ReminderLevel? = null
        private set
    var countdownRemainingMillis: Long? = null
        private set

    val showing: Boolean get() = countdownRemainingMillis != null
    val postponeVisible: Boolean
        get() = showing && !postponeUsed && postponeWindowMillis > 0 &&
            reminderElapsedMillis < postponeInitialDelayMillis + postponeWindowMillis
    val canPostpone: Boolean
        get() = postponeVisible && !idle && !countdownPaused &&
            reminderElapsedMillis >= postponeInitialDelayMillis
    private val idle: Boolean
        get() = screenState != ScreenState.ON_AND_UNLOCKED ||
            idleAppActive
    
    /** A postponed reminder retains its place; otherwise largest level wins ties. */
    val nextLevel: ReminderLevel
        get() = if (postponedUntil != null) checkNotNull(activeLevel)
            else ReminderLevel.entries.reversed().minBy { intervalRemainingMillis(it) }
    val intervalRemainingMillis: Long
        get() = postponedUntil?.let { (it - (updatedAt ?: it)).coerceAtLeast(0) }
            ?: intervalRemainingMillis(nextLevel)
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
            !idle && !showing && postponedUntil == null &&
                intervalRemainingMillis in 1..advanceWarningMillis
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
        idleAppActive: Boolean = this.idleAppActive,
    ) {
        val elapsed = updatedAt?.let { now - it } ?: 0L
        require(elapsed >= 0)
        val remaining = countdownRemainingMillis
        if (remaining != null) {
            // Only a display failure pauses time, never lock/off/idle apps.
            if (!this.countdownPaused || idle) {
                countdownRemainingMillis =
                    (remaining - elapsed).coerceAtLeast(0)
                reminderElapsedMillis += elapsed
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
        // A pending reminder receives the same proportional idle recovery as
        // every other counter. Only full recovery cancels its elapsed deadline.
        if (postponedUntil != null && accumulatedMillis[checkNotNull(activeLevel).ordinal] == 0L) {
            clearReminder()
        }
        val nextIdle = screenState != ScreenState.ON_AND_UNLOCKED ||
            idleAppActive
        if (!nextIdle || showing) {
            idleSince = null
        } else if (idleSince == null) {
            idleSince = now
            idleAccumulatedMillis = accumulatedMillis.copyOf()
        }
        updatedAt = now
        this.screenState = screenState
        this.idleAppActive = idleAppActive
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
        if (postponedUntil == null) postponeUsed = false
        postponedUntil = null
        activeLevel = level
        countdownRemainingMillis = schedule[level].durationMillis
        reminderElapsedMillis = 0L
        idleSince = null
    }

    fun postpone(now: Long): Boolean {
        update(now, screenState, countdownPaused = countdownPaused)
        if (!canPostpone) return false
        val level = checkNotNull(activeLevel)
        postponeUsed = true
        // Five percent of the original tier interval, not its recovered counter.
        postponedUntil = now + schedule[level].intervalMillis / 20
        countdownRemainingMillis = null
        return true
    }

    fun dismiss(now: Long): Boolean {
        update(now, screenState)
        if (idle || postponeVisible || countdownRemainingMillis != 0L) return false
        val completed = checkNotNull(activeLevel)
        for (level in ReminderLevel.entries) {
            if (level <= completed) {
                accumulatedMillis[level.ordinal] = 0L
                advanceWarned[level.ordinal] = false
            }
        }
        clearReminder()
        return true
    }

    private fun clearReminder() {
        activeLevel = null
        countdownRemainingMillis = null
        postponedUntil = null
        postponeUsed = false
        reminderElapsedMillis = 0L
    }

    /** 
      It returns how many milliseconds the service should wait before
      checking the session again.

      A lit lock screen must keep checking for a missed unlock. 
    */
    fun nextUpdateDelayMillis(): Long? = when (screenState) {
        ScreenState.OFF -> null
        ScreenState.ON_AND_LOCKED -> ReminderConfig.LOCK_CHECK_MILLIS
        ScreenState.ON_AND_UNLOCKED -> if (idleAppActive) {
            ReminderConfig.APP_USAGE_POLL_MILLIS
        } else if (showing && (countdownSeconds > 0 || postponeVisible)) {
            ReminderConfig.COUNTDOWN_CHECK_MILLIS
        } else if (showing) {
            ReminderConfig.APP_USAGE_POLL_MILLIS
        } else {
            val remaining = intervalRemainingMillis
            if (postponedUntil != null) {
                remaining.coerceAtLeast(1)
            } else if (remaining > advanceWarningMillis) {
                remaining - advanceWarningMillis
            } else remaining.coerceAtLeast(1)
        }
    }

    private fun seconds(millis: Long): Long =
        millis / 1_000L + if (millis % 1_000L == 0L) 0L else 1L

}
