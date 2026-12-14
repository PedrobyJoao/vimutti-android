package com.vimutti

import com.vimutti.MapAppTracker.Event.*
import org.junit.Assert.*
import org.junit.Test

class MapAppTrackerTest {
    private val tracker = MapAppTracker(setOf("test.maps"))

    @Test fun `foreground map browsing is idle without navigation events`() {
        assertFalse(tracker.mapAppActive)
        tracker.onEvent(RESUMED, "test.maps", "Map")
        assertTrue(tracker.mapAppActive)
        tracker.onEvent(RESUMED, "test.maps.other", "Other")
        assertFalse(tracker.mapAppActive)
    }

    @Test fun `background map pause cannot replace a different foreground app`() {
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.onEvent(RESUMED, "test.browser", "Browser")
        tracker.onEvent(PAUSED, "test.maps", "Map")
        assertFalse(tracker.mapAppActive)
    }

    @Test fun `paused foreground map no longer exempts background navigation`() {
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.onEvent(PAUSED, "test.maps", "Map")
        assertFalse(tracker.mapAppActive)
    }

    @Test fun `activity transitions and delayed pauses do not clear the new map activity`() {
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.onEvent(RESUMED, "test.maps", "Search")
        tracker.onEvent(PAUSED, "test.maps", "Map")
        tracker.onEvent(STOPPED, "test.maps", "Map")
        assertTrue(tracker.mapAppActive)
        tracker.onEvent(PAUSED, "test.maps", "Search")
        assertFalse(tracker.mapAppActive)
    }

    @Test fun `system UI preserves underlying map until it stops or another app resumes`() {
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.onEvent(PAUSED, "test.maps", "Map")
        tracker.onEvent(RESUMED, "com.android.systemui", "Panel")
        assertTrue(tracker.mapAppActive)
        tracker.onEvent(STOPPED, "test.maps", "Map")
        assertFalse(tracker.mapAppActive)
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.onEvent(RESUMED, "com.android.systemui", "Panel")
        tracker.onEvent(RESUMED, "com.vimutti", "MainActivity")
        assertFalse(tracker.mapAppActive)
    }

    @Test fun `keyboard settings are a real activity switch unlike keyboard windows`() {
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.onEvent(RESUMED, "test.keyboard", "Settings")
        assertFalse(tracker.mapAppActive)
    }

    @Test fun `reset and recreation cannot inherit a stale map exemption`() {
        tracker.onEvent(RESUMED, "test.maps", "Map")
        tracker.reset()
        assertFalse(tracker.mapAppActive)
        assertFalse(MapAppTracker(setOf("test.maps")).mapAppActive)
    }
}
