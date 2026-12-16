package com.vimutti

object ReminderConfig {
    private const val SECOND = 1_000L
    private const val MINUTE = 60 * SECOND
    private const val HOUR = 60 * MINUTE

    // Reminder timing
    const val ADVANCE_WARNING_MILLIS = MINUTE
    const val POSTPONE_INITIAL_DELAY_MILLIS = 3 * SECOND
    const val POSTPONE_WINDOW_MILLIS = 10 * SECOND

    // How often each reminder appears and how long it lasts.
    val SCHEDULE = ReminderSchedule(
        mini = ReminderTiming(intervalMillis = 10 * MINUTE, durationMillis = 20 * SECOND),
        long = ReminderTiming(intervalMillis = 30 * MINUTE, durationMillis = 5 * MINUTE),
        rest = ReminderTiming(intervalMillis = 2 * HOUR, durationMillis = 30 * MINUTE, enabled = false),
    )

    // Appearance
    const val MESSAGE_MIN_TEXT_SP = 16f
    const val MESSAGE_MAX_TEXT_SP = 26f
    const val DISMISS_TEXT_SP = 13f

    // Internal implementation
    // Foreground-app checks run only while the screen is on and unlocked.
    const val APP_USAGE_POLL_MILLIS = 5 * SECOND
    const val LOCK_CHECK_MILLIS = 5 * SECOND
    // Bootstrap once after recreation, including an app opened hours ago.
    // Subsequent queries start at the previous cursor, never rescan this day.
    const val USAGE_LOOKBACK_MILLIS = 24 * HOUR
    const val COUNTDOWN_CHECK_MILLIS = 200L
    const val UI_REFRESH_MILLIS = 500L
    const val OVERLAY_RETRY_MILLIS = 5 * SECOND
}
