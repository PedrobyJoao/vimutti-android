package com.vimutti

object ReminderConfig {
    
    // User facing config
    const val ADVANCE_WARNING_MILLIS = 60_000L
    const val POSTPONE_INITIAL_DELAY_MILLIS = 3_000L
    const val POSTPONE_WINDOW_MILLIS = 10_000L

    val SCHEDULE = ReminderSchedule(
        mini = ReminderTiming(10 * 60_000L, 20_000L),
        long = ReminderTiming(30 * 60_000L, 5 * 60_000L),
        rest = ReminderTiming(2 * 60 * 60_000L, 30 * 60_000L, enabled = false),
    )

    // Foreground-app checks run only while the screen is on and unlocked.
    const val APP_USAGE_POLL_MILLIS = 5_000L

    const val MESSAGE_MIN_TEXT_SP = 16f
    const val MESSAGE_MAX_TEXT_SP = 26f
    const val DISMISS_TEXT_SP = 13f

    // CONSTANTS for internal implementation
    const val LOCK_CHECK_MILLIS = 5_000L
    // Bootstrap once after recreation, including an app opened hours ago.
    // Subsequent queries start at the previous cursor, never rescan this day.
    const val USAGE_LOOKBACK_MILLIS = 24 * 60 * 60_000L
    const val COUNTDOWN_CHECK_MILLIS = 200L
    const val UI_REFRESH_MILLIS = 500L
    const val OVERLAY_RETRY_MILLIS = 5_000L

}
