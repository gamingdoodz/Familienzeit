package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Flaeche
import de.gamingdoodz.familienzeit.daten.FotoVorschlag
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Planerfoto
import de.gamingdoodz.familienzeit.daten.Schriftleser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Familienplaner vom Foto: Regeln ohne Bild (das Lesen selbst prüft FotoErkennung auf dem Emulator). */
class PlanerfotoTest {
    private val heute = LocalDate.of(2026, 12, 28)
    private val monat = YearMonth.of(2027, 1)
    private val namen = listOf("Mama", "Papa", "Lena")
    private val planer = Planerfoto(object : Schriftleser {
        override fun finden(px: IntArray, breite: Int, hoehe: Int) = emptyList<Flaeche>()
        override fun lesen(px: IntArray, breite: Int, hoehe: Int) = "" to 0f
    }, heute)

    private fun funde(vararg texte: Triple<Int, Int, String>) =
        planer.funde(texte.map { (tag, spalte, text) -> planer.eintrag(text, tag, listOf(spalte)) }, monat, namen)

    @Test fun `Uhrzeit bis zum naechsten Tag ist ein Termin`() {
        val f = funde(Triple(1, 0, "ab 16:00"), Triple(2, 0, "-10:00"), Triple(2, 1, "-9:00")).first()
        assertEquals(monat.atDay(1), f.beginn)
        assertEquals(monat.atDay(2), f.ende)
        assertEquals(LocalTime.of(16, 0), f.von)
        assertEquals(LocalTime.of(10, 0), f.bis)
        assertEquals(listOf("Mama"), f.spalten)
        assertTrue(f.ohneTitel)
    }

    @Test fun `Zeitraum und Titel`() {
        val f = funde(Triple(7, 0, "9:30 -12:30"), Triple(8, 1, "15:30 Turnen"), Triple(9, 2, "Fußball 10 Uhr"))
        assertEquals(LocalTime.of(9, 30) to LocalTime.of(12, 30), f[0].von to f[0].bis)
        assertEquals("Turnen" to LocalTime.of(15, 30), f[1].titel to f[1].von)
        assertEquals("Fußball" to LocalTime.of(10, 0), f[2].titel to f[2].von)
    }

    @Test fun `Lesefehler in Uhrzeiten`() {
        assertEquals(LocalTime.of(12, 0), planer.eintrag("8:30 - 12∞", 1, listOf(0)).bis)
        assertEquals(LocalTime.of(15, 30), planer.eintrag("Turnen IS:30", 1, listOf(0)).von)
        assertEquals(LocalTime.of(14, 0), planer.eintrag("1400 Uhr Schwimmen", 1, listOf(0)).von)
        assertEquals(LocalTime.of(14, 30), planer.eintrag("14 30 Flöte", 1, listOf(0)).von)
    }

    @Test fun `Uhrzeit und Text im selben Feld gehoeren zusammen`() {
        val f = funde(Triple(5, 0, "18:00"), Triple(5, 0, "Sport")).single()
        assertEquals("Sport", f.titel)
        assertEquals(LocalTime.of(18, 0), f.von)
    }

    @Test fun `Tage, die es im Monat nicht gibt, fallen weg`() {
        assertTrue(planer.funde(listOf(planer.eintrag("Oma Besuch", 31, listOf(0))), YearMonth.of(2027, 2), namen).isEmpty())
    }

    @Test fun `Planer erkennen, Monatsblatt nicht`() {
        val planer = (1..20).map { Fototext.Zeile("Fr $it", 20, it * 40, 90, it * 40 + 30) }
        assertTrue(Planerfoto.vermutet(planer))
        val blatt = (1..31).map { Fototext.Zeile("$it", 20 + (it - 1) % 7 * 100, (it - 1) / 7 * 120, 60 + (it - 1) % 7 * 100, (it - 1) / 7 * 120 + 30) }
        assertFalse(Planerfoto.vermutet(blatt))
        assertFalse(Planerfoto.vermutet(listOf(Fototext.Zeile("Elternabend 12", 0, 0, 100, 20), Fototext.Zeile("Klasse 3", 0, 40, 100, 60))))
    }

    @Test fun `Monat aus dem Wochentag des Ersten`() {
        assertEquals(YearMonth.of(2027, 1), Planerfoto.monatFuer(DayOfWeek.FRIDAY, heute))
        assertEquals(YearMonth.of(2027, 2), Planerfoto.monatFuer(DayOfWeek.MONDAY, heute))
        assertEquals(YearMonth.of(2027, 3), Planerfoto.monatFuer(DayOfWeek.MONDAY, heute, nurMonat = 3))
    }

    private val personen = listOf(Person("a", "Sophie", 0), Person("b", "Jonas", 1), Person("c", "Papa", 2))

    @Test fun `Spalten den Personen zuordnen`() {
        assertEquals("a", Planerfoto.person("Sophle", personen)?.id)
        assertNull(Planerfoto.person("Mama", personen))
        val z = FotoVorschlag.zuordnen(listOf("jonas", "Mama"), personen, mapOf("mama" to "a", "jonas" to "weg"))
        assertEquals(mapOf("jonas" to "b", "Mama" to "a"), z)
    }

    @Test fun `Spalte, Titel und Monat in der Vorschau aendern`() {
        val f = funde(Triple(30, 0, "16:00"), Triple(31, 0, "-10:00"), Triple(5, 1, "15:30 Turnen"))
        var v = FotoVorschlag.aus(f, Kalenderdaten.LEER, heute, mapOf("Papa" to "c", "Mama" to null))
        assertEquals(listOf(listOf("c"), emptyList()), v.map { it.termin.personen })
        v = FotoVorschlag.spalteFuer(v, "Mama", null, "a")
        assertEquals(listOf("a"), v[1].termin.personen)
        v = FotoVorschlag.titelFuer(v, setOf(1), "Arbeit")
        assertEquals("Arbeit" to false, v[1].termin.titel to v[1].ohneTitel)
        v = FotoVorschlag.imMonat(v, YearMonth.of(2027, 2), Kalenderdaten.LEER, heute)
        assertEquals(LocalDate.of(2027, 2, 28), v[1].termin.beginn)
        assertEquals(LocalDate.of(2027, 3, 1), v[1].termin.ende)
        assertTrue(FotoVorschlag.imMonat(v, YearMonth.of(2026, 11), Kalenderdaten.LEER, heute).none { it.an })
    }
}
