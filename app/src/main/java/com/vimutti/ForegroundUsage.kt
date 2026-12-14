package com.vimutti

internal data class UsageActivityEvent(
    val kind: MapAppTracker.Event,
    val app: String?,
    val name: String?,
)

/** One bounded bootstrap, then only new events (including across screen-off). */
internal class ForegroundUsage(
    private val readEvents: (Long, Long) -> Sequence<UsageActivityEvent>,
    mapPackages: Set<String> = ReminderConfig.MAP_APP_PACKAGES,
) {
    private val tracker = MapAppTracker(mapPackages)
    private var queriedUntil: Long? = null
    val mapAppActive: Boolean get() = tracker.mapAppActive

    fun check(now: Long = System.currentTimeMillis()) {
        val previous = queriedUntil
        val begin = if (previous == null || previous > now) {
            tracker.reset()
            (now - ReminderConfig.USAGE_LOOKBACK_MILLIS).coerceAtLeast(0)
        } else previous
        // queryEvents has an exclusive end. Start at that boundary next time
        // so events at that timestamp cannot be skipped.
        readEvents(begin, now).forEach { event ->
            tracker.onEvent(event.kind, event.app, event.name)
        }
        queriedUntil = now
    }
}
