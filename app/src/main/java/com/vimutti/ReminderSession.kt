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
    private val accumulatedMillis = LongArray(ReminderLevel.entries.size)
    private val advanceWarned = BooleanArray(ReminderLevel.entries.size)
    internal var presentation: ReminderPresentation? = null
        private set

    var screenState = ScreenState.ON_AND_LOCKED
        private set
    var idleAppActive = false
        private set
    val activeLevel: ReminderLevel? get() = presentation?.level
    val countdownRemainingMillis: Long? get() = presentation?.countdownRemainingMillis

    val showing: Boolean get() = countdownRemainingMillis != null
    internal val idle: Boolean
        get() = screenState != ScreenState.ON_AND_UNLOCKED ||
            idleAppActive

    /** A postponed reminder retains its place; otherwise largest level wins ties. */
    val nextLevel: ReminderLevel
        get() = if (presentation?.postponedRemainingMillis != null) checkNotNull(activeLevel)
            else schedule.enabledLevels.reversed().minBy { intervalRemainingMillis(it) }
    val intervalRemainingMillis: Long
        get() = presentation?.postponedRemainingMillis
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
        get() = presentation?.countdownSeconds ?: 0L
    val postponeVisible: Boolean get() = presentation?.postponeVisible == true
    val canPostpone: Boolean get() = presentation?.canPostpone == true
    val canDismiss: Boolean get() = presentation?.canDismiss == true
    val postponeCountdownSeconds: Long
        get() = presentation?.postponeCountdownSeconds ?: seconds(postponeInitialDelayMillis)

    /** Only the next reminder is advertised; ties use normal tier precedence. */
    val advanceWarningLevel: ReminderLevel?
        get() = nextLevel.takeIf {
            !idle && presentation == null &&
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
        if (!showing) {
            for (level in schedule.enabledLevels) {
                val index = level.ordinal
                accumulatedMillis[index] = if (idle) {
                    // Idle cancels usage one-to-one, without saving excess credit.
                    (accumulatedMillis[index] - elapsed).coerceAtLeast(0)
                } else {
                    (accumulatedMillis[index] + elapsed).coerceAtMost(schedule[level].intervalMillis)
                }
            }
        }
        // A pending reminder receives the same one-to-one idle recovery as
        // every other counter. Only full recovery cancels its elapsed deadline.
        if (presentation?.postponedRemainingMillis != null && accumulatedMillis[checkNotNull(activeLevel).ordinal] == 0L) {
            presentation = null
        }
        updatedAt = now
        this.screenState = screenState
        this.idleAppActive = idleAppActive
        presentation?.update(now, idle, countdownPaused)
        for (level in schedule.enabledLevels) {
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
        val panel = presentation ?: ReminderPresentation(
            level, schedule[level], postponeInitialDelayMillis, postponeWindowMillis,
        ).also { presentation = it }
        panel.show(now)
    }

    fun postpone(now: Long): Boolean {
        update(now, screenState, countdownPaused = presentation?.countdownPaused == true)
        return presentation?.postpone(now) == true
    }

    fun dismiss(now: Long): Boolean {
        update(now, screenState, countdownPaused = presentation?.countdownPaused == true)
        if (!canDismiss) return false
        val completed = checkNotNull(activeLevel)
        for (level in schedule.enabledLevels) {
            if (level <= completed) {
                accumulatedMillis[level.ordinal] = 0L
                advanceWarned[level.ordinal] = false
            }
        }
        presentation = null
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
        ScreenState.ON_AND_UNLOCKED -> if (idleAppActive) {
            ReminderConfig.APP_USAGE_POLL_MILLIS
        } else {
            val remaining = intervalRemainingMillis
            presentation?.nextUpdateDelayMillis() ?: if (remaining > advanceWarningMillis) {
                remaining - advanceWarningMillis
            } else remaining.coerceAtLeast(1)
        }
    }

}
