package com.vimutti

import android.content.res.Configuration
import android.graphics.Rect
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.ScrollView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ReminderOverlayTest {
    private val instrumentation =
        InstrumentationRegistry.getInstrumentation()
    private val short = "I have arrived.\nI am home."
    private val long =
        "Breathing in, I know I’m alive and I dive into life.\n" +
        "Breathing out, I know I’m alive and death at the same time."

    @Test
    fun portraitCentersMessageIndependentlyOfFooter() = onMain {
        val overlay = create(short)
        layout(overlay, 400, 800)
        val rect = messageRect(overlay)
        assertEquals(overlay.width / 2f, rect.exactCenterX(), 1f)
        assertEquals(overlay.height / 2f, rect.exactCenterY(), 1f)
        val postpone = bounds(overlay, overlay.postponeButton)
        val dismiss = bounds(overlay, overlay.dismissButton)
        assertEquals(overlay.width / 2f, postpone.exactCenterX(), 1f)
        assertEquals(overlay.width / 2f, dismiss.exactCenterX(), 1f)
        assertTrue(rect.bottom < postpone.top)
        assertTrue(postpone.bottom < dismiss.top)
        assertTrue(dismiss.bottom < overlay.height)
    }

    @Test
    fun longerMessagesUseSmallerDmSansAndWrap() = onMain {
        val brief = create(short)
        val lengthy = create(long)
        layout(brief, 400, 800)
        layout(lengthy, 400, 800)
        assertTrue(brief.messageView.textSize >
            lengthy.messageView.textSize)
        assertTrue(lengthy.messageView.lineCount > 2)
        assertEquals(
            lengthy.resources.getFont(R.font.dm_sans),
            lengthy.messageView.typeface,
        )
        assertEquals(
            lengthy.messageView.typeface,
            lengthy.dismissButton.typeface,
        )
    }

    @Test
    fun insetsAndLandscapeKeepFooterClearOfMessage() = onMain {
        val overlay = create(long)
        overlay.setPadding(dp(overlay, 30), dp(overlay, 24),
            dp(overlay, 10), dp(overlay, 24))
        layout(overlay, 800, 360)
        val postpone = bounds(overlay, overlay.postponeButton)
        val dismiss = bounds(overlay, overlay.dismissButton)
        val scroll = overlay.messageView.parent.parent as ScrollView
        assertTrue(scroll.bottom < postpone.top)
        assertTrue(postpone.bottom < dismiss.top)
        assertTrue(dismiss.bottom <= overlay.height - overlay.paddingBottom)
        val center = (overlay.paddingLeft + overlay.width -
            overlay.paddingRight) / 2f
        assertEquals(center, messageRect(overlay).exactCenterX(), 1f)
    }

    @Test
    fun largeFontsRemainReadableAndLongMessagesCanScroll() = onMain {
        val overlay = create(long.repeat(8), fontScale = 2f)
        layout(overlay, 360, 640)
        val minimum = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            ReminderConfig.MESSAGE_MIN_TEXT_SP,
            overlay.resources.displayMetrics,
        )
        assertTrue(overlay.messageView.textSize >= minimum)
        val scroll = overlay.messageView.parent.parent as ScrollView
        assertTrue(overlay.messageView.height > scroll.height)
        scroll.scrollTo(0, scroll.getChildAt(0).height)
        assertTrue(scroll.scrollY > 0)
        assertFalse(scroll.canScrollVertically(1))
        assertTrue(scroll.bottom < bounds(overlay, overlay.postponeButton).top)
    }

    @Test
    fun largeCountdownLabelsAndMessageFitInASmallInsetWindow() = onMain {
        val overlay = create(long.repeat(8), fontScale = 2f, locale = Locale.forLanguageTag("pt-BR"))
        overlay.setPadding(dp(overlay, 24), dp(overlay, 20), dp(overlay, 16), dp(overlay, 24))
        overlay.renderActions(postponeSeconds = 65, canPostpone = false, dismissSeconds = 1800, canDismiss = false)
        layout(overlay, 216, 288)
        assertEquals("Adiar (1m5s)", overlay.postponeButton.text.toString())
        assertEquals("Dispensar (30m0s)", overlay.dismissButton.text.toString())
        val scroll = overlay.messageView.parent.parent as ScrollView
        val postpone = bounds(overlay, overlay.postponeButton)
        val dismiss = bounds(overlay, overlay.dismissButton)
        assertTrue(scroll.bottom <= postpone.top)
        assertTrue(postpone.bottom < dismiss.top)
        assertTrue(dismiss.bottom <= overlay.height - overlay.paddingBottom)
        for (button in listOf(overlay.postponeButton, overlay.dismissButton)) {
            assertTrue(button.layout.height <= button.height - button.paddingTop - button.paddingBottom)
            assertEquals(button.text.length, button.layout.getLineEnd(button.lineCount - 1))
            for (line in 0 until button.lineCount) assertEquals(0, button.layout.getEllipsisCount(line))
        }
        assertTrue(scroll.canScrollVertically(1))

        val originalMessageHeight = scroll.height
        overlay.renderActions(postponeSeconds = null, canPostpone = false, dismissSeconds = 1787, canDismiss = false)
        layout(overlay, 216, 288)
        assertTrue(scroll.height > originalMessageHeight)
        assertTrue(scroll.bottom <= bounds(overlay, overlay.dismissButton).top)
    }

    @Test
    fun bothActionsRemainReachableWhenTheWindowIsTooShortForTheStack() = onMain {
        val overlay = create(long, fontScale = 2f)
        layout(overlay, 300, 104)
        val actionScroll = overlay.dismissButton.parent.parent as ScrollView
        val messageScroll = overlay.messageView.parent.parent as ScrollView
        assertTrue(messageScroll.height > 0)
        assertTrue(messageScroll.bottom <= actionScroll.top)
        assertTrue(bounds(overlay, overlay.postponeButton).bottom <= actionScroll.bottom)
        assertTrue(actionScroll.canScrollVertically(1))
        actionScroll.scrollTo(0, actionScroll.getChildAt(0).height)
        assertTrue(bounds(overlay, overlay.dismissButton).top >= actionScroll.top)
        assertTrue(bounds(overlay, overlay.dismissButton).bottom <= actionScroll.bottom)
    }

    private fun create(
        message: String,
        fontScale: Float = 1f,
        locale: Locale = Locale.ENGLISH,
    ): ReminderOverlay {
        val target = instrumentation.targetContext
        val config = Configuration(target.resources.configuration)
        config.fontScale = fontScale
        config.setLocale(locale)
        val context = ContextThemeWrapper(
            target.createConfigurationContext(config),
            R.style.Theme_Vimutti,
        )
        return ReminderOverlay(context, message)
    }

    private fun layout(view: View, width: Int, height: Int) {
        val w = dp(view, width)
        val h = dp(view, height)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(
                w, View.MeasureSpec.EXACTLY,
            ),
            View.MeasureSpec.makeMeasureSpec(
                h, View.MeasureSpec.EXACTLY,
            ),
        )
        view.layout(0, 0, w, h)
    }

    private fun messageRect(overlay: ReminderOverlay): Rect = bounds(overlay, overlay.messageView)

    private fun bounds(overlay: ReminderOverlay, view: View): Rect {
        val rect = Rect()
        view.getDrawingRect(rect)
        overlay.offsetDescendantRectToMyCoords(view, rect)
        return rect
    }

    private fun dp(view: View, value: Int): Int =
        (value * view.resources.displayMetrics.density).toInt()

    private fun onMain(block: () -> Unit) =
        instrumentation.runOnMainSync(block)
}
