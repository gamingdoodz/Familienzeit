package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.Ruhezeit
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class EinstellungenTest {
    @After
    fun zuruecksetzen() {
        Woche.start = DayOfWeek.MONDAY
        Entwurf.vorschlagUhrzeit = listOf(Entwurf.ERINNERUNG_UHRZEIT)
        Entwurf.vorschlagGanztags = listOf(Entwurf.ERINNERUNG_GANZTAGS)
    }

    @Test
    fun wocheBeginntMontagOderSonntag() {
        val mittwoch = LocalDate.of(2026, 12, 16)
        assertEquals(LocalDate.of(2026, 12, 14), Woche.beginn(mittwoch))
        Woche.start = DayOfWeek.SUNDAY
        assertEquals(LocalDate.of(2026, 12, 13), Woche.beginn(mittwoch))
        assertEquals(LocalDate.of(2026, 12, 20), Woche.beginn(LocalDate.of(2026, 12, 20)))
        assertEquals(DayOfWeek.SATURDAY, Woche.ende)
        assertEquals(listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), Woche.tage().take(2))
        // Woche So 13.12. – Sa 19.12. ist KW 51 (wie der Montag darin)
        assertEquals(51, Zeitraum.kw(Woche.beginn(mittwoch)))
        Woche.start = DayOfWeek.MONDAY
        assertEquals(51, Zeitraum.kw(Woche.beginn(mittwoch)))
    }

    @Test
    fun ruhezeitUeberMitternacht() {
        assertTrue(Ruhezeit.aktiv(22 * 60, 7 * 60, LocalTime.of(23, 30)))
        assertTrue(Ruhezeit.aktiv(22 * 60, 7 * 60, LocalTime.of(3, 0)))
        assertFalse(Ruhezeit.aktiv(22 * 60, 7 * 60, LocalTime.of(7, 0)))
        assertFalse(Ruhezeit.aktiv(22 * 60, 7 * 60, LocalTime.of(12, 0)))
        assertTrue(Ruhezeit.aktiv(13 * 60, 15 * 60, LocalTime.of(14, 0)))
        assertFalse(Ruhezeit.aktiv(13 * 60, 15 * 60, LocalTime.of(15, 0)))
        assertFalse(Ruhezeit.aktiv(8 * 60, 8 * 60, LocalTime.of(8, 0)))
    }

    @Test
    fun standardErinnerung() {
        val jetzt = LocalDateTime.of(2026, 12, 16, 9, 0)
        Entwurf.vorschlagUhrzeit = listOf(30)
        Entwurf.vorschlagGanztags = listOf(1440)
        val neu = Entwurf.neu(jetzt.toLocalDate(), jetzt)
        assertEquals(listOf(30), neu.erinnerungen)
        val ganz = Entwurf.ganztaegig(neu, true)
        assertEquals(listOf(1440), ganz.erinnerungen)
        assertEquals(listOf(30), Entwurf.ganztaegig(ganz, false).erinnerungen)
        Entwurf.vorschlagUhrzeit = emptyList()
        assertEquals(emptyList<Int>(), Entwurf.neu(jetzt.toLocalDate(), jetzt).erinnerungen)
    }
}
