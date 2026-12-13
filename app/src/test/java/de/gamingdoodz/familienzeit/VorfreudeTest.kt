package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorlage
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class VorfreudeTest {
    private val heute = LocalDate.of(2026, 12, 13)
    private val lena = Person("lena", "Lena", 3, geburtstag = LocalDate.of(2020, 12, 20))
    private val max = Person("max", "Max", 1, geburtstag = LocalDate.of(2017, 6, 1))

    private fun daten(vararg t: Termin) = Kalenderdaten(listOf(lena, max), t.toList())

    @Test fun schlafen() {
        assertEquals(0, Countdown.schlafen(heute, heute))
        assertEquals(1, Countdown.schlafen(heute, heute.plusDays(1)))
        assertEquals(12, Countdown.schlafen(heute, heute.plusDays(12)))
        assertEquals(0, Countdown.schlafen(heute, heute.minusDays(3)))
        assertEquals("Heute!", Countdown.schlafenText(0))
        assertEquals("Noch 1 × schlafen", Countdown.schlafenText(1))
        assertEquals("noch einmal schlafen", Countdown.schlafenSatz(1))
        assertEquals("noch 5 Mal schlafen", Countdown.schlafenSatz(5))
    }

    @Test fun nurMitCountdownUndSortiert() {
        val urlaub = Termin("u", "Urlaub", heute.plusDays(12), ende = heute.plusDays(18), countdown = true)
        val zahnarzt = Termin("z", "Zahnarzt", heute.plusDays(1), von = LocalTime.of(8, 0))
        val vorbei = Termin("v", "Fest", heute.minusDays(2), countdown = true)
        val liste = Countdown.kommende(daten(urlaub, zahnarzt, vorbei), heute, geburtstage = false)
        assertEquals(listOf("u"), liste.map { it.termin.id })
        assertEquals(12, liste[0].tage)
        assertEquals("Noch 12 Tage", Countdown.text(liste[0]))
    }

    @Test fun laufenderUrlaub() {
        val urlaub = Termin("u", "Urlaub", heute.minusDays(2), ende = heute.plusDays(3), countdown = true)
        val v = Countdown.kommende(daten(urlaub), heute, geburtstage = false).single()
        assertTrue(v.laeuft)
        assertEquals(0, v.tage)
        assertEquals("Läuft gerade", Countdown.text(v))
    }

    @Test fun serieNaechstesVorkommen() {
        // Jährlich am 1. Januar, angelegt vor Jahren
        val neujahr = Termin("n", "Neujahr", LocalDate.of(2020, 1, 1), wiederholung = Wiederholung.JAEHRLICH, countdown = true)
        val v = Countdown.naechstes(neujahr, heute)!!
        assertEquals(LocalDate.of(2027, 1, 1), v.beginn)
        // Serie schon vorbei
        val alt = neujahr.copy(wiederholenBis = LocalDate.of(2025, 1, 1))
        assertNull(Countdown.naechstes(alt, heute))
    }

    @Test fun geburtstageUndPerson() {
        val urlaub = Termin("u", "Urlaub", heute.plusDays(30), personen = listOf("max"), countdown = true)
        val alle = Termin("a", "Weihnachten", heute.plusDays(11), countdown = true)
        val fuerAlle = Countdown.kommende(daten(urlaub, alle), heute)
        // Lena hat in 7 Tagen Geburtstag (nah genug), Max erst im Juni (zu weit)
        assertEquals(listOf("geburtstag-lena-2026", "a", "u"), fuerAlle.map { it.termin.id })
        assertEquals(6, fuerAlle[0].termin.alter)
        // Nur Lena: Weihnachten (ohne Personen = alle) ja, Urlaub von Max nein
        val nurLena = Countdown.kommende(daten(urlaub, alle), heute, person = "lena")
        assertEquals(listOf("geburtstag-lena-2026", "a"), nurLena.map { it.termin.id })
        nurLena.forEach { assertTrue(it.fortschritt in 0f..1f) }
    }

    @Test fun bilder() {
        assertEquals("🏖️", Bildwahl.emoji("Urlaub Ostsee 🏖️"))
        assertEquals("Urlaub Ostsee", Bildwahl.ohneEmoji("Urlaub Ostsee 🏖️"))
        assertEquals("Geburtstag Oma", Bildwahl.ohneEmoji("Geburtstag 🎂 Oma"))
        assertEquals("👨‍👩‍👧", Bildwahl.emoji("👨‍👩‍👧 Familientag"))
        assertNull(Bildwahl.emoji("Turnen"))
        assertEquals("Turnen", Bildwahl.ohneEmoji("Turnen"))

        assertEquals("🏖️", Bildwahl.fuer(Termin("1", "Urlaub Ostsee 🏖️", heute)))
        assertEquals("🦷", Bildwahl.fuer(Termin("2", "Zahnarzt", heute)))
        // Eigene Vorlage mit Symbol gewinnt vor dem Stichwort
        val vorlage = Vorlage("v", "Turnen", "🦄")
        assertEquals("🦄", Bildwahl.fuer(Termin("3", "turnen", heute), listOf(vorlage)))
        assertEquals("🤸", Bildwahl.fuer(Termin("4", "Turnen", heute)))
        val geb = daten().geburtstageAm(LocalDate.of(2026, 12, 20)).single()
        assertEquals("🎂", Bildwahl.fuer(geb))
        assertEquals("Lena hat Geburtstag", Bildwahl.titel(geb, daten()))
    }
}
