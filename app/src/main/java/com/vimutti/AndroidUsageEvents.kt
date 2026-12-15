package com.vimutti

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/** Stream metadata without collecting or saving app history. */
internal class AndroidUsageEvents(context: Context) {
    private val usage = context.getSystemService(UsageStatsManager::class.java)

    fun read(begin: Long, end: Long): Sequence<UsageActivityEvent> = sequence {
        val events = checkNotNull(usage.queryEvents(begin, end))
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val kind = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> IdleAppTracker.Event.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> IdleAppTracker.Event.PAUSED
                UsageEvents.Event.ACTIVITY_STOPPED -> IdleAppTracker.Event.STOPPED
                else -> continue
            }
            yield(UsageActivityEvent(
                kind, event.packageName, event.className,
            ))
        }
    }
}
