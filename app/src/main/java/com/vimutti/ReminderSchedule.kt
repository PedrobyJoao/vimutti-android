package com.vimutti

/** Order defines reminder precedence and which counters dismissal resets. */
enum class ReminderLevel { MINI, LONG, REST }

data class ReminderTiming(
    val intervalMillis: Long,
    val durationMillis: Long,
    val enabled: Boolean = true,
) {
    init {
        require(intervalMillis > 0)
        require(durationMillis > 0)
    }
}

/** Immutable values, injected into each process-local session. */
data class ReminderSchedule(
    val mini: ReminderTiming,
    val long: ReminderTiming,
    val rest: ReminderTiming,
) {
    val enabledLevels: List<ReminderLevel> = ReminderLevel.entries.filter { get(it).enabled }

    init {
        require(enabledLevels.isNotEmpty()) { "At least one reminder level must be enabled" }
    }

    operator fun get(level: ReminderLevel): ReminderTiming = when (level) {
        ReminderLevel.MINI -> mini
        ReminderLevel.LONG -> long
        ReminderLevel.REST -> rest
    }
}
