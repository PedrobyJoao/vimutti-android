package com.vimutti

import android.content.Intent
import android.widget.Button
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @Test fun introductionShowsAllThreeReminderSchedules() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(
            Intent(instrumentation.targetContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        try {
            instrumentation.runOnMainSync {
                val introduction = activity.findViewById<TextView>(
                    R.id.introduction,
                ).text.toString()
                assertTrue(introduction.contains(
                    "Mini: after 10 min of screen time, dismiss after 20 sec.",
                ))
                assertTrue(introduction.contains(
                    "Long: after 30 min of screen time, dismiss after 5 min.",
                ))
                assertTrue(introduction.contains(
                    "Rest: after 2 hr of screen time, dismiss after 30 min.",
                ))
                val access = ReminderAccess.read(activity)
                val expected = when {
                    !access.overlay -> R.string.grant_overlay
                    !access.usage -> R.string.grant_usage
                    else -> R.string.start_reminders
                }
                assertTrue(activity.findViewById<Button>(R.id.enable_reminders)
                    .text == activity.getString(expected))
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }
}
