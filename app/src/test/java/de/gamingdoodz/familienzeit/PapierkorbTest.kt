package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Papierkorb
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.papierkorb.wannText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class PapierkorbTest {
    private val jetzt = Instant.parse("2026-12-13T12:00:00Z")
    private fun geloescht(vorTagen: Double) = Termin(
        id = "t$vorTagen",
        titel = "Turnen",
        beginn = LocalDate.of(2026, 12, 15),
        geloeschtAm = jetzt.minus(Duration.ofMinutes((vorTagen * 24 * 60).toLong())),
    )

    @Test fun frist() {
        assertEquals(30, Papierkorb.restTage(geloescht(0.0), jetzt))
        assertEquals("Noch 30 Tage", Papierkorb.restText(geloescht(0.0), jetzt))
        assertEquals(23, Papierkorb.restTage(geloescht(7.0), jetzt))
        assertEquals("Noch 2 Tage", Papierkorb.restText(geloescht(28.0), jetzt))
        assertEquals("Noch heute", Papierkorb.restText(geloescht(29.5), jetzt))
        assertFalse(Papierkorb.abgelaufen(geloescht(29.9), jetzt))
        assertTrue(Papierkorb.abgelaufen(geloescht(30.0), jetzt))
        assertTrue(Papierkorb.abgelaufen(geloescht(45.0), jetzt))
        assertFalse(Papierkorb.abgelaufen(geloescht(0.0).copy(geloeschtAm = null), jetzt))
        assertEquals(0.5f, Papierkorb.verbraucht(geloescht(15.0), jetzt), 0.01f)
    }

    @Test fun gruppen() {
        val heute = LocalDate.of(2026, 12, 13)
        val g = Papierkorb.gruppen(listOf(geloescht(10.0), geloescht(0.1), geloescht(1.0), geloescht(3.0)), heute, ZoneOffset.UTC)
        assertEquals(listOf("Heute gelöscht", "Gestern gelöscht", "Diese Woche gelöscht", "Früher gelöscht"), g.map { it.first })
        assertTrue(g.all { it.second.size == 1 })
    }

    @Test fun wann() {
        val heute = LocalDate.of(2026, 12, 13)
        val t = Termin("a", "Turnen", LocalDate.of(2026, 12, 15), von = LocalTime.of(15, 0), bis = LocalTime.of(16, 0))
        assertEquals("Di. 15. Dez. · 15:00 – 16:00", wannText(t, heute))
        assertEquals("Wöchentlich ab Di. 15. Dez. · 15:00 – 16:00", wannText(t.copy(wiederholung = Wiederholung.WOECHENTLICH), heute))
        assertEquals("Fr. 2. Jan. 2027 · ganztägig", wannText(Termin("b", "Kita zu", LocalDate.of(2027, 1, 2)), heute))
    }
}
