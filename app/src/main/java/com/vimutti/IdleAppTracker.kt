package com.vimutti

/** Activity lifecycle metadata only; no screen content or retained history. */
internal class IdleAppTracker(private val idlePackages: Set<String>) {
    enum class Event { RESUMED, PAUSED, STOPPED }

    private data class Activity(val app: String, val name: String?)
    private var foreground: Activity? = null
    private var paused = false
    private var systemUiActive = false

    val idleAppActive: Boolean
        get() = foreground?.app in idlePackages && (!paused || systemUiActive)

    fun onEvent(event: Event, app: String?, name: String?) {
        if (app.isNullOrBlank()) return
        // Usage events describe activities, not overlay/IME windows. A real
        // keyboard settings activity or our own activity is a normal switch.
        if (app == "com.android.systemui") {
            systemUiActive = event == Event.RESUMED
            return
        }
        val activity = Activity(app, name)
        when (event) {
            Event.RESUMED -> {
                foreground = activity
                paused = false
                systemUiActive = false
            }
            Event.PAUSED -> if (foreground == activity) paused = true
            Event.STOPPED -> if (foreground == activity) foreground = null
        }
    }

    fun reset() {
        foreground = null
        paused = false
        systemUiActive = false
    }
}
