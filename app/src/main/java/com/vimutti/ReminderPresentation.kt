package com.vimutti

/** Panel timing and actions, independent of accumulated usage and warnings. */
internal class ReminderPresentation(
    val level: ReminderLevel,
    private val timing: ReminderTiming,
    private val postponeInitialDelayMillis: Long = ReminderConfig.POSTPONE_INITIAL_DELAY_MILLIS,
    private val postponeWindowMillis: Long = ReminderConfig.POSTPONE_WINDOW_MILLIS,
) {
    private var updatedAt: Long? = null
    private var idle = false
    var countdownPaused = false
        private set
    private var elapsedMillis = 0L
    private var postponeUsed = false
    private var postponedUntil: Long? = null

    var countdownRemainingMillis: Long? = null
        private set
    val showing: Boolean get() = countdownRemainingMillis != null
    val postponedRemainingMillis: Long?
        get() = postponedUntil?.let { (it - checkNotNull(updatedAt)).coerceAtLeast(0) }
    val readyToShow: Boolean get() = !showing && (postponedRemainingMillis ?: 0L) == 0L
    val countdownSeconds: Long get() = seconds(countdownRemainingMillis ?: 0)
    val postponeCountdownSeconds: Long
        get() = seconds((postponeInitialDelayMillis - elapsedMillis).coerceAtLeast(0))
    val postponeVisible: Boolean
        get() = showing && !postponeUsed && postponeWindowMillis > 0 &&
            elapsedMillis < postponeInitialDelayMillis + postponeWindowMillis
    val canPostpone: Boolean
        get() = postponeVisible && !idle && !countdownPaused && elapsedMillis >= postponeInitialDelayMillis
    val canDismiss: Boolean
        get() = !idle && !countdownPaused && countdownRemainingMillis == 0L

    fun update(now: Long, idle: Boolean, countdownPaused: Boolean = false) {
        val elapsed = updatedAt?.let { now - it } ?: 0L
        countdownRemainingMillis?.let { remaining ->
            // Only a display failure pauses time, never lock/off/idle apps.
            if (!this.countdownPaused || this.idle) {
                countdownRemainingMillis = (remaining - elapsed).coerceAtLeast(0)
                elapsedMillis += elapsed
            }
        }
        updatedAt = now
        this.idle = idle
        this.countdownPaused = countdownPaused && !idle
    }

    /** Start a full countdown only after the window has been added. */
    fun show(now: Long) {
        update(now, idle)
        if (showing) return
        postponedUntil = null
        countdownRemainingMillis = timing.durationMillis
        elapsedMillis = 0L
    }

    fun postpone(now: Long): Boolean {
        update(now, idle, countdownPaused)
        if (!canPostpone) return false
        postponeUsed = true
        // Five percent of the original tier interval, not its recovered counter.
        postponedUntil = now + timing.intervalMillis / 20
        countdownRemainingMillis = null
        return true
    }

    fun nextUpdateDelayMillis(): Long = if (showing) {
        if (countdownSeconds > 0 || postponeVisible) ReminderConfig.COUNTDOWN_CHECK_MILLIS
        else ReminderConfig.APP_USAGE_POLL_MILLIS
    } else {
        postponedRemainingMillis?.coerceAtLeast(1) ?: 1L
    }
}

internal fun seconds(millis: Long): Long =
    millis / 1_000L + if (millis % 1_000L == 0L) 0L else 1L
