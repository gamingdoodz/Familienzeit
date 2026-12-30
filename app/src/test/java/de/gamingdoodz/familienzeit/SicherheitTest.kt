package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.konto.Tresor.Stand
import de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitsLage
import de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitsWeg
import de.gamingdoodz.familienzeit.ui.einstellungen.SpiegelZiel
import de.gamingdoodz.familienzeit.ui.einstellungen.sicherheitKurz
import de.gamingdoodz.familienzeit.ui.einstellungen.sicherheitsPunkte
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Abo-Link, Google, Bildschirm, keine Sperre: alles, was unter „Bei euch gerade“ warnen kann. */
internal val SICHERHEIT_ALLES_AN = SicherheitsLage(
    Stand.BEREIT, stufe = 2, sperreFehlt = true, spiegel = SpiegelZiel.GOOGLE,
    abos = listOf(Abo.Link("", "u", id = "a"), Abo.Link("", "u", id = "b", bis = Instant.now().plusSeconds(99_999))),
    bildschirme = listOf("Küche"), gaestelinks = 2,
)

class SicherheitTest {
    private val ruhig = SicherheitsLage(Stand.BEREIT, stufe = 2, abos = emptyList(), bildschirme = emptyList())

    @Test fun nichtsEingeschaltetWarntNicht() = assertFalse(sicherheitsPunkte(ruhig).any { it.achtung })

    @Test fun jedeWeitergabeWarntUndFuehrtHin() {
        val warnungen = sicherheitsPunkte(SICHERHEIT_ALLES_AN).filter { it.achtung }
        assertEquals(
            listOf(SicherheitsWeg.ANDERE_KALENDER, null, SicherheitsWeg.ANDERE_KALENDER, SicherheitsWeg.FAMILIE, SicherheitsWeg.SPERRE),
            warnungen.map { it.weg },
        )
        assertEquals("2 Abo-Links sind an", warnungen.first().titel)
        assertTrue(warnungen.first().text.contains("1 davon ohne Ende"))
    }

    @Test fun abgelaufenerLinkZaehltNicht() {
        val alt = Abo.Link("", "u", bis = Instant.now().minusSeconds(60))
        assertFalse(sicherheitsPunkte(ruhig.copy(abos = listOf(alt))).any { it.achtung })
    }

    @Test fun nichtGeprueftWirdNichtAlsSicherGezeigt() {
        val texte = sicherheitsPunkte(ruhig.copy(abos = null, bildschirme = null)).map { it.text }
        assertEquals(2, texte.count { it.startsWith("Zum Prüfen brauchst du Internet") })
    }

    @Test fun startseiteZeigtDenStand() {
        assertEquals("Eure Daten sind verschlüsselt", sicherheitKurz(Stand.BEREIT, 2, false, SpiegelZiel.AUS, false))
        assertEquals("Eure Daten sind noch nicht verschlüsselt", sicherheitKurz(Stand.OFFEN, 1, false, SpiegelZiel.AUS, null))
        assertEquals(
            "Eure Daten sind verschlüsselt\nAbo-Link an · Google Kalender an · Bildschirmsperre fehlt",
            sicherheitKurz(Stand.BEREIT, 2, true, SpiegelZiel.GOOGLE, true),
        )
    }
}
