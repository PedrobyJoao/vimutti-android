package com.vimutti

import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.ScrollView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GeneralMessageOverlayTest {
    @Test fun `all general messages remain readable in supported languages on small screens with large fonts`() {
        val app = RuntimeEnvironment.getApplication()
        for (language in listOf("en", "pt-BR", "es")) {
            val config = Configuration(app.resources.configuration).apply {
                fontScale = 2f
                setLocale(Locale.forLanguageTag(language))
            }
            val context = ContextThemeWrapper(app.createConfigurationContext(config), R.style.Theme_Vimutti)
            val density = context.resources.displayMetrics.density
            for ((width, height) in listOf(320 to 640, 640 to 320)) {
                for (message in context.resources.getStringArray(R.array.general_messages)) {
                    val overlay = ReminderOverlay(context, message)
                    overlay.measure(
                        View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY),
                    )
                    overlay.layout(0, 0, overlay.measuredWidth, overlay.measuredHeight)
                    val text = overlay.messageView
                    val scroll = text.parent.parent as ScrollView
                    val minimum = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                        ReminderConfig.MESSAGE_MIN_TEXT_SP, context.resources.displayMetrics)
                    assertTrue(text.textSize >= minimum)
                    assertTrue(scroll.height > 0)
                    assertTrue(scroll.bottom < overlay.dismissButton.top)
                    assertEquals(message.length, text.layout.getLineEnd(text.lineCount - 1))
                    for (line in 0 until text.lineCount) assertEquals(0, text.layout.getEllipsisCount(line))
                    if (text.height > scroll.height) {
                        scroll.scrollTo(0, Int.MAX_VALUE)
                        assertTrue(scroll.scrollY > 0)
                    }
                }
            }
        }
    }
}
