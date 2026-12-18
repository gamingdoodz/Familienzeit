package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Die Kalenderwoche steht in jeder Kalenderansicht oben, einheitlich als „KW n“. */
class KalenderwocheTest {
    private val heute = LocalDate.of(2026, 12, 18) // Freitag, KW 51

    @After fun zuruecksetzen() { Woche.start = DayOfWeek.MONDAY }

    @Test fun wocheZeigtImmerDieKw() {
        assertEquals("KW 51 · Diese Woche", Zeitraum.kopf(Ansicht.WOCHE, heute, 0).first)
        assertEquals("KW 52 · Nächste Woche", Zeitraum.kopf(Ansicht.WOCHE, heute, 1).first)
        assertEquals("KW 50 · Letzte Woche", Zeitraum.kopf(Ansicht.WOCHE, heute, -1).first)
        assertEquals("KW 1", Zeitraum.kopf(Ansicht.WOCHE, heute, 3).first)
        assertEquals("KW 51", Zeitraum.kopf(Ansicht.PLANER, heute, 0).first)
    }

    @Test fun tagZeigtDieKw() {
        assertTrue(Zeitraum.kopf(Ansicht.TAG, heute, 0).first.endsWith("· KW 51"))
        assertTrue(Zeitraum.kopf(Ansicht.TAG, heute, 10).first.endsWith("· KW 53"))
    }

    @Test fun jahreswechselNachIso() {
        // 31.12.2026 (Donnerstag) gehört zur KW 53, der 4.1.2027 zur KW 1
        assertEquals("KW 53", Zeitraum.kwText(LocalDate.of(2026, 12, 31)))
        assertEquals("KW 53", Zeitraum.kwText(LocalDate.of(2027, 1, 3)))
        assertEquals("KW 1", Zeitraum.kwText(LocalDate.of(2027, 1, 4)))
    }

    @Test fun wochenstartSonntagZaehltDenMontagDanach() {
        Woche.start = DayOfWeek.SUNDAY
        // Sonntag, 20.12., beginnt die Woche mit Montag 21.12. = KW 52
        assertEquals("KW 52", Zeitraum.kwText(LocalDate.of(2026, 12, 20)))
        assertEquals("KW 51", Zeitraum.kwText(LocalDate.of(2026, 12, 19)))
    }
}
