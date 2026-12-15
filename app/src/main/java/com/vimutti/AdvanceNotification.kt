package com.vimutti

import android.content.Context

internal fun advanceNotificationTitle(
    context: Context,
    level: ReminderLevel,
    leadTimeMillis: Long = ReminderConfig.ADVANCE_WARNING_MILLIS,
): String {
    val name = context.getString(when (level) {
        ReminderLevel.MINI -> R.string.reminder_level_mini
        ReminderLevel.LONG -> R.string.reminder_level_long
        ReminderLevel.REST -> R.string.reminder_level_rest
    })
    return context.getString(
        R.string.advance_notification_title, name, advanceNotificationDuration(context, leadTimeMillis / 1_000),
    )
}

internal fun advanceNotificationText(context: Context, seconds: Long): String =
    context.getString(R.string.advance_notification_text, advanceNotificationDuration(context, seconds))

private fun advanceNotificationDuration(context: Context, seconds: Long): String {
    val (plural, amount) = when {
        seconds % 3_600 == 0L -> R.plurals.schedule_hours to seconds / 3_600
        seconds % 60 == 0L -> R.plurals.schedule_minutes to seconds / 60
        else -> R.plurals.schedule_seconds to seconds
    }
    return context.resources.getQuantityString(plural, amount.toInt(), amount)
}
