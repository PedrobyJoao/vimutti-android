package com.vimutti

import com.vimutti.IdleAppTracker.Event.*
import org.junit.Assert.*
import org.junit.Test

class ForegroundUsageTest {
    private val queries = mutableListOf<Pair<Long, Long>>()
    private var events = emptyList<UsageActivityEvent>()
    private val usage = ForegroundUsage({ begin, end ->
        queries.add(begin to end)
        events.asSequence()
    }, setOf("test.maps"))

    @Test fun `default packages treat every configured app category as idle`() {
        val configured = ForegroundUsage({ _, _ -> events.asSequence() })
        val apps = listOf(
            "com.google.android.apps.maps", // Maps
            "com.nu.production", // Finance
            "com.ubercab", // Transport
            "com.google.android.dialer", // Utilities
            "us.zoom.videomeetings", // Work
            "com.x8bit.bitwarden", // Authentication
            "com.c6bank.app", // Brazilian banking
            "br.com.cittabus", // Brazilian transit
            "com.adobe.scan.android", // Document utilities
            "com.totvs.hr.mobile", // Brazilian workplace services
            "br.com.valid.vidaas", // Brazilian certificate authentication
            "br.gov.meugovbr", // gov.br
            "br.gov.serpro.cnhe", // Carteira Digital de Trânsito / CNH
            "br.gov.dataprev.meuinss", // Meu INSS
            "br.gov.dataprev.carteiradigital", // Carteira de Trabalho Digital
            "br.gov.caixa.fgts.trabalhador", // FGTS
            "br.gov.datasus.cnsdigital", // Meu SUS Digital
            "br.jus.tse.eleitoral.etitulo", // e-Título
            "id.gov.pt", // Portuguese government identity
        )
        for ((index, app) in apps.withIndex()) {
            val now = 1_000_000L + index * 10_000L
            events = listOf(UsageActivityEvent(RESUMED, app, "Activity"))
            configured.check(now)
            assertTrue(app, configured.idleAppActive)
            events = listOf(UsageActivityEvent(PAUSED, app, "Activity"))
            configured.check(now + 5_000)
            assertFalse("Background $app must not exempt other apps", configured.idleAppActive)
        }
    }

    @Test fun `supported music apps count as idle only while foreground`() {
        val configured = ForegroundUsage({ _, _ -> events.asSequence() })
        val apps = listOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.apple.android.music",
            "com.amazon.mp3",
            "deezer.android.app",
            "com.aspiro.tidal",
            "com.soundcloud.android",
            "com.pandora.android",
            "com.sec.android.app.music",
            "com.maxmpz.audioplayer",
            "in.krosbits.musicolet",
            "com.musescore.playerlite",
            "com.studiosol.cifraclub",
            "com.ultimateguitar.tabs",
            "com.ultimateguitar.ugpro",
            "com.songsterr",
            "net.chordify.chordify",
            "com.musicnotes.xamarin.android.smv",
            "com.zubersoft.mobilesheetspro",
            "com.zubersoft.mobilesheetsfree",
            "com.arobasmusic.guitarpro",
        )
        for ((index, app) in apps.withIndex()) {
            val now = 1_000_000L + index * 10_000L
            events = listOf(UsageActivityEvent(RESUMED, app, "MusicActivity"))
            configured.check(now)
            assertTrue(app, configured.idleAppActive)

            events = listOf(
                UsageActivityEvent(PAUSED, app, "MusicActivity"),
                UsageActivityEvent(RESUMED, "com.android.chrome", "Browser"),
            )
            configured.check(now + 5_000)
            assertFalse("Background $app must not exempt the browser", configured.idleAppActive)
        }
    }

    @Test fun `default exemptions require exact packages not names prefixes or system branding`() {
        val configured = ForegroundUsage({ _, _ -> events.asSequence() })
        for (app in listOf(
            "com.ubercab.other", "com.Slack.other", "com.slack", "com.google.android.dialer.other",
            "com.android.chrome", "com.android.vending", "test.authenticator",
            "br.gov.meugovbr.other", "br.gov.unlisted",
            "com.spotify.music.other", "com.google.android.youtube", "test.music",
        )) {
            events = listOf(UsageActivityEvent(RESUMED, app, "Calculator"))
            configured.check(1_000_000)
            assertFalse(app, configured.idleAppActive)
        }
    }

    @Test fun `first check is bounded then polls query only new events`() {
        events = listOf(UsageActivityEvent(RESUMED, "test.maps", "Map"))
        usage.check(100_000_000)
        assertEquals(listOf(13_600_000L to 100_000_000L), queries)
        assertTrue(usage.idleAppActive)
        events = emptyList()
        usage.check(100_005_000)
        assertEquals(100_000_000L to 100_005_000L, queries.last())
        assertTrue(usage.idleAppActive)
        events = listOf(UsageActivityEvent(RESUMED, "test.browser", "Browser"))
        usage.check(100_010_000)
        assertFalse(usage.idleAppActive)
    }

    @Test fun `screen off gap queries intervening transitions rather than reusing stale map state`() {
        events = listOf(UsageActivityEvent(RESUMED, "test.maps", "Map"))
        usage.check(1_000_000)
        events = listOf(UsageActivityEvent(PAUSED, "test.maps", "Map"))
        usage.check(86_000_000)
        assertEquals(1_000_000L to 86_000_000L, queries.last())
        assertFalse(usage.idleAppActive)
    }

    @Test fun `clock rollback resets the cursor and stale state`() {
        events = listOf(UsageActivityEvent(RESUMED, "test.maps", "Map"))
        usage.check(1_000_000)
        events = emptyList()
        usage.check(100_000)
        assertEquals(0L to 100_000L, queries.last())
        assertFalse(usage.idleAppActive)
    }

    @Test fun `query failure is surfaced rather than accepted as a successful check`() {
        val failing = ForegroundUsage({ _, _ -> throw SecurityException("revoked") })
        assertThrows(SecurityException::class.java) { failing.check(1_000_000) }
    }

    @Test fun `foreground detection preserves idle recovery and the same active reminder`() {
        val session = ReminderSession(ReminderSchedule(
            ReminderTiming(60_000, 10_000),
            ReminderTiming(180_000, 30_000),
            ReminderTiming(720_000, 60_000),
        ))
        fun update(now: Long, app: String) {
            events = listOf(UsageActivityEvent(RESUMED, app, "Activity"))
            usage.check(1_000_000 + now)
            session.update(now, ScreenState.ON_AND_UNLOCKED, idleAppActive = usage.idleAppActive)
        }
        update(0, "test.browser")
        update(30_000, "test.maps")
        update(60_000, "test.browser")
        assertEquals(60_000L, session.intervalRemainingMillis)
        update(120_000, "test.browser")
        session.show(120_000)
        update(123_000, "test.maps")
        assertFalse(session.dismiss(123_000))
        update(135_000, "test.browser")
        assertEquals(ReminderLevel.MINI, session.activeLevel)
        assertEquals(0L, session.countdownSeconds)
        assertTrue(session.dismiss(135_000))
    }
}
