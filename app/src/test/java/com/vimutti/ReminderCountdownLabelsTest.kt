package com.vimutti

import android.view.ContextThemeWrapper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en")
class ReminderCountdownLabelsTest {
    @Test fun `both actions keep seconds through 60 then switch to unpadded minutes and seconds`() {
        val overlay = createOverlay()
        assertCountdowns(overlay, 65, "Postpone", "Dismiss", "1m5s", "1 minute and 5 seconds")
        assertCountdowns(overlay, 61, "Postpone", "Dismiss", "1m1s", "1 minute and 1 second")
        assertCountdowns(overlay, 60, "Postpone", "Dismiss", "60s", "60 seconds")
    }

    @Test fun `exact minutes display zero seconds and speak the whole minutes`() {
        assertCountdowns(createOverlay(), 120, "Postpone", "Dismiss", "2m0s", "2 minutes")
    }

    @Test @Config(qualifiers = "es")
    fun `Spanish countdowns speak localized singular and plural units`() {
        val overlay = createOverlay()
        assertCountdowns(overlay, 61, "Posponer", "Cerrar", "1m1s", "1 minuto y 1 segundo")
        assertCountdowns(overlay, 125, "Posponer", "Cerrar", "2m5s", "2 minutos y 5 segundos")
    }

    @Test @Config(qualifiers = "pt-rBR")
    fun `Brazilian Portuguese countdowns speak localized singular and plural units`() {
        val overlay = createOverlay()
        assertCountdowns(overlay, 61, "Adiar", "Dispensar", "1m1s", "1 minuto e 1 segundo")
        assertCountdowns(overlay, 125, "Adiar", "Dispensar", "2m5s", "2 minutos e 5 segundos")
    }

    private fun createOverlay() = ReminderOverlay(
        ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_Vimutti), "Reminder",
    )

    private fun assertCountdowns(
        overlay: ReminderOverlay, seconds: Long, postpone: String, dismiss: String,
        displayedTime: String, spokenTime: String,
    ) {
        overlay.renderActions(postponeSeconds = seconds, canPostpone = false, dismissSeconds = seconds, canDismiss = false)
        assertEquals("$postpone ($displayedTime)", overlay.postponeButton.text.toString())
        assertEquals("$dismiss ($displayedTime)", overlay.dismissButton.text.toString())
        assertEquals("$postpone ($spokenTime)", overlay.postponeButton.contentDescription.toString())
        assertEquals("$dismiss ($spokenTime)", overlay.dismissButton.contentDescription.toString())
    }
}
