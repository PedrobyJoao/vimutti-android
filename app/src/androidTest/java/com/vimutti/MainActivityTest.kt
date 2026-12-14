package com.vimutti

import android.content.Intent
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @Test fun howCanBeExpandedAndCollapsed() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(
            Intent(instrumentation.targetContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        try {
            instrumentation.runOnMainSync {
                val content = activity.findViewById<View>(R.id.how_content)
                val toggle = activity.findViewById<View>(R.id.how_toggle)
                assertEquals(View.GONE, content.visibility)
                toggle.performClick()
                assertEquals(View.VISIBLE, content.visibility)
                toggle.performClick()
                assertEquals(View.GONE, content.visibility)
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }
}
