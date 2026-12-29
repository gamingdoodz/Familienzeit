package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Ergaenzen
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Import ergänzt, was vorhandenen Einträgen fehlt, und überschreibt nichts. */
class ErgaenzenTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val heute = LocalDate.of(2026, 12, 13)
    private val tag = LocalDate.of(2026, 12, 18)
    private val lena = Person("p1", "Lena", 0)

    private fun importieren(vorhanden: List<Termin>, vararg termine: String, fuer: List<String> = emptyList()): Uebernahme.Ergebnis {
        val ics = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\n" + termine.joinToString("") { "BEGIN:VEVENT\r\n$it\r\nEND:VEVENT\r\n" } + "END:VCALENDAR\r\n"
        return Uebernahme.umwandeln(Ics.lesen(ics, berlin).termine, Kalenderdaten(listOf(lena), vorhanden), fuer = fuer, heute = heute, zone = berlin)
    }

    private val zahnarzt = Termin("z", "Zahnarzt", tag, von = LocalTime.of(15, 0))
    private val zahnarztMehr =
        "DTSTART;TZID=Europe/Berlin:20261218T150000\r\nDTEND;TZID=Europe/Berlin:20261218T153000\r\nSUMMARY:Zahnarzt\r\nLOCATION:Praxis Süd\r\nDESCRIPTION:Karte mitnehmen"

    private fun nora(notiz: String? = null, jahr: Int = 2024) =
        Termin("n", "Geburtstag Nora", LocalDate.of(jahr, 3, 5), notiz = notiz, wiederholung = Wiederholung.JAEHRLICH)

    @Test fun leereFelderWerdenGefuellt() {
        val e = importieren(listOf(zahnarzt), zahnarztMehr, fuer = listOf("p1"))
        assertTrue(e.termine.isEmpty() && e.vielleicht.isEmpty())
        assertEquals(0, e.doppelt)
        val x = e.ergaenzt.single()
        assertEquals(zahnarzt.copy(bis = LocalTime.of(15, 30), ort = "Praxis Süd", notiz = "Karte mitnehmen"), x.nachher)
        assertEquals(listOf("Bis 15:30 Uhr", "Ort: Praxis Süd", "Notiz: Karte mitnehmen"), Ergaenzen.inWorten(x, listOf(lena)))
        // Danach ist nichts mehr zu tun
        val nochmal = importieren(listOf(x.nachher), zahnarztMehr)
        assertTrue(nochmal.ergaenzt.isEmpty() && nochmal.termine.isEmpty())
        assertEquals(1, nochmal.doppelt)
    }

    @Test fun vorhandenesBleibt() {
        val voll = zahnarzt.copy(bis = LocalTime.of(16, 0), ort = "Bahnhofstraße", notiz = "Nüchtern kommen")
        val e = importieren(listOf(voll), zahnarztMehr)
        assertTrue(e.ergaenzt.isEmpty())
        assertEquals(1, e.doppelt)
    }

    @Test fun kopienUndSerienBleiben() {
        assertTrue(importieren(listOf(zahnarzt.copy(kopie = true)), zahnarztMehr).ergaenzt.isEmpty())
        // Ein einzelner Termin ändert nicht die ganze Serie
        val serie = zahnarzt.copy(beginn = tag.minusDays(7), ende = tag.minusDays(7), wiederholung = Wiederholung.WOECHENTLICH)
        val e = importieren(listOf(serie), zahnarztMehr)
        assertTrue(e.ergaenzt.isEmpty() && e.termine.isEmpty())
        // Dieselbe Serie schon
        val gleiche = importieren(listOf(serie), "$zahnarztMehr\r\nRRULE:FREQ=WEEKLY").ergaenzt.single()
        assertEquals(serie.beginn, gleiche.nachher.beginn)
        assertEquals(serie.beginn, gleiche.nachher.ende)
        assertEquals("Praxis Süd", gleiche.nachher.ort)
    }

    @Test fun geburtsjahrKommtDazu() {
        val mitJahr = "DTSTART;VALUE=DATE:20270305\r\nSUMMARY:Nora Geburtstag\r\nDESCRIPTION:Geburtstag 1992"
        val kontakte = "DTSTART;VALUE=DATE:19920305\r\nSUMMARY:Geburtstag von Nora\r\nRRULE:FREQ=YEARLY"
        for (quelle in listOf(mitJahr, kontakte)) {
            val e = importieren(listOf(nora()), quelle)
            assertTrue(e.termine.isEmpty())
            val x = e.ergaenzt.single()
            assertEquals(listOf("Geburtsjahr 1992"), Ergaenzen.inWorten(x, emptyList()))
            assertEquals(nora().beginn, x.nachher.beginn)
            assertEquals("Nora wird 35", Kalenderdaten(emptyList(), listOf(x.nachher)).am(LocalDate.of(2027, 3, 5)).single().titel)
            // Jahr steht schon da: bleibt, auch wenn der Import etwas anderes sagt
            assertTrue(importieren(listOf(x.nachher), quelle).ergaenzt.isEmpty())
            assertTrue(importieren(listOf(nora("Geburtsjahr 1990")), quelle).ergaenzt.isEmpty())
        }
        // Eigene Notiz bleibt
        assertEquals("Geboren 1992\nMag Blumen", importieren(listOf(nora("Mag Blumen")), mitJahr).ergaenzt.single().nachher.notiz)
        // Beginn vor den Handy-Kalendern ist schon das Geburtsjahr
        assertTrue(importieren(listOf(nora(jahr = 1992)), mitJahr).ergaenzt.isEmpty())
    }

    @Test fun andersherumFehltNichts() {
        // Erst mit Jahr, dann ohne: nichts doppelt, Jahr bleibt
        val e = importieren(listOf(nora("Geboren 1992")), "DTSTART;VALUE=DATE:20250305\r\nSUMMARY:Nora Geburtstag\r\nRRULE:FREQ=YEARLY")
        assertTrue(e.termine.isEmpty() && e.ergaenzt.isEmpty() && e.vielleicht.isEmpty())
        assertEquals(1, e.doppelt)
    }

    @Test fun aehnlicherNameFragtNach() {
        val e = importieren(listOf(nora()), "DTSTART;VALUE=DATE:19920305\r\nSUMMARY:Geburtstag Nora Berger\r\nRRULE:FREQ=YEARLY")
        assertTrue(e.termine.isEmpty() && e.ergaenzt.isEmpty())
        val x = e.vielleicht.single().ergaenzung!!
        assertEquals("Geburtstag Nora", x.nachher.titel)
        assertEquals(1992, Geburtstage.jahr(x.nachher))
        // Anderer Name am selben Tag im Jahr: einfach neu
        assertEquals(1, importieren(listOf(nora()), "DTSTART;VALUE=DATE:19920305\r\nSUMMARY:Geburtstag Markus\r\nRRULE:FREQ=YEARLY").termine.size)
    }

    @Test fun zweiKalenderInEinemImport() {
        val e = importieren(emptyList(), "DTSTART;TZID=Europe/Berlin:20261218T150000\r\nSUMMARY:Zahnarzt", zahnarztMehr)
        assertEquals("Praxis Süd", e.termine.single().ort)
        assertEquals(1, e.doppelt)
        val g = importieren(
            emptyList(),
            "DTSTART;VALUE=DATE:20270305\r\nSUMMARY:Nora Geburtstag\r\nDESCRIPTION:Geburtstag 1992",
            "DTSTART;VALUE=DATE:20270305\r\nSUMMARY:Geburtstag Nora\r\nDESCRIPTION:Mag Blumen\r\nLOCATION:Garten",
        ).termine.single()
        assertEquals("Geboren 1992\nMag Blumen", g.notiz)
        assertEquals("Garten", g.ort)
    }

    @Test fun zweiQuellenFuerEinen() {
        val e = importieren(
            listOf(zahnarzt),
            "DTSTART;TZID=Europe/Berlin:20261218T150000\r\nSUMMARY:Zahnarzt\r\nLOCATION:Praxis Süd",
            "DTSTART;TZID=Europe/Berlin:20261218T150000\r\nSUMMARY:Zahnarzt\r\nDESCRIPTION:Karte mitnehmen",
        )
        val x = e.ergaenzt.single()
        assertEquals("Praxis Süd" to "Karte mitnehmen", x.nachher.ort to x.nachher.notiz)
        assertEquals(1, e.doppelt)
    }

    @Test fun anwendenUndRueckgaengig() {
        val e = importieren(listOf(zahnarzt), zahnarztMehr).ergaenzt.single()
        // Seit der Vorschau hat jemand den Ort eingetragen: der bleibt
        val a = Ergaenzen.anwenden(e, zahnarzt.copy(ort = "Bahnhofstraße"))!!
        assertEquals("Bahnhofstraße", a.nachher.ort)
        assertEquals("Karte mitnehmen", a.nachher.notiz)
        assertNull(Ergaenzen.anwenden(e, e.nachher))
        assertEquals(zahnarzt, Ergaenzen.zuruecknehmen(e, e.nachher))
        // Nach dem Ergänzen geändert: bleibt beim Rückgängigmachen
        assertEquals("Anders", Ergaenzen.zuruecknehmen(e, e.nachher.copy(notiz = "Anders")).notiz)
    }
}
