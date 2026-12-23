package com.vimutti

import android.content.res.Configuration
import android.graphics.Rect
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
                    overlay.renderActions(
                        postponeSeconds = 65, canPostpone = false,
                        dismissSeconds = 1800, canDismiss = false,
                    )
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
                    assertEquals(View.VISIBLE, overlay.postponeButton.visibility)
                    assertEquals(View.VISIBLE, overlay.dismissButton.visibility)
                    val messageBounds = boundsInOverlay(overlay, scroll)
                    val postponeBounds = boundsInOverlay(overlay, overlay.postponeButton)
                    val dismissBounds = boundsInOverlay(overlay, overlay.dismissButton)
                    assertTrue(messageBounds.bottom < postponeBounds.top)
                    assertTrue(postponeBounds.bottom < dismissBounds.top)
                    assertTrue(dismissBounds.bottom <= overlay.height)
                    for (button in listOf(overlay.postponeButton, overlay.dismissButton)) {
                        assertTrue(button.layout.height <= button.height - button.paddingTop - button.paddingBottom)
                        assertEquals(button.text.length, button.layout.getLineEnd(button.lineCount - 1))
                        for (line in 0 until button.lineCount) assertEquals(0, button.layout.getEllipsisCount(line))
                    }
                    assertEquals(message.length, text.layout.getLineEnd(text.lineCount - 1))
                    for (line in 0 until text.lineCount) assertEquals(0, text.layout.getEllipsisCount(line))
                    if (text.height > scroll.height) {
                        scroll.scrollTo(0, scroll.getChildAt(0).height)
                        assertTrue(scroll.scrollY > 0)
                        assertFalse(scroll.canScrollVertically(1))
                    }
                }
            }
        }
    }

    private fun boundsInOverlay(overlay: ReminderOverlay, view: View): Rect = Rect().apply {
        view.getDrawingRect(this)
        overlay.offsetDescendantRectToMyCoords(view, this)
    }
}
