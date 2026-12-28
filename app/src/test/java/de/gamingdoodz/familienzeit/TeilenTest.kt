package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahl
import de.gamingdoodz.familienzeit.ui.familie.qrMatrix
import de.gamingdoodz.familienzeit.ui.kalender.qrText
import de.gamingdoodz.familienzeit.ui.scanner.QrLeser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Termin als QR-Code weitergeben und mehrere Termine zusammen schicken. */
class TeilenTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val heute = LocalDate.of(2027, 6, 1)
    private val lena = Person("lena", "Lena", 1)
    private val leer = Kalenderdaten(emptyList(), emptyList())

    private val fest = Termin(
        "fest", "Süßes Straßenfest, Teil 1; mit „Übung“ 🎈", LocalDate.of(2027, 6, 19),
        von = LocalTime.of(15, 0), bis = LocalTime.of(18, 30), personen = listOf("lena"), ort = "Kita Sonnenblume, Hof",
        notiz = "Geschenk ist im Schrank", bringt = "lena",
    )

    /** Vom gezeigten Code durch die Kamera bis zum Termin im anderen Kalender. */
    private fun scannen(text: String): List<Termin> {
        val m = qrMatrix(text)
        val punkt = 4
        val rand = 4 * punkt
        val seite = m.width * punkt + 2 * rand
        val bild = ByteArray(seite * seite) { i ->
            val x = (i % seite - rand).floorDiv(punkt)
            val y = (i / seite - rand).floorDiv(punkt)
            if (x in 0 until m.width && y in 0 until m.width && m[x, y]) 20 else 235.toByte()
        }
        val gelesen = QrLeser.lies(bild, seite, seite)
        assertEquals(text, gelesen)
        return Uebernahme.umwandeln(Ics.lesen(gelesen!!, zone).termine, leer, heute = heute, zone = zone).termine
    }

    @Test fun qrHinUndZurueck() {
        val t = scannen(Ics.qr(fest)).single()
        assertEquals(fest.titel, t.titel)
        assertEquals(fest.beginn, t.beginn)
        assertEquals(fest.von, t.von)
        assertEquals(fest.bis, t.bis)
        assertEquals(fest.ort, t.ort)
    }

    @Test fun qrVerraetNichtsPrivates() {
        val text = Ics.qr(fest)
        assertFalse(text.contains("Lena"))
        assertFalse(text.contains("Schrank"))
        assertFalse(text.contains("UID"))
    }

    @Test fun qrGanztaegigMehrtaegigUndSerie() {
        val urlaub = Termin("u", "Urlaub", LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 14))
        val u = scannen(Ics.qr(urlaub)).single()
        assertEquals(urlaub.beginn, u.beginn)
        assertEquals(urlaub.ende, u.ende)
        assertTrue(u.ganztaegig)
        val turnen = Termin(
            "s", "Turnen", LocalDate.of(2027, 6, 3), von = LocalTime.of(23, 0), bis = LocalTime.MIDNIGHT,
            wiederholung = Wiederholung.ZWEIWOECHENTLICH, wiederholenBis = LocalDate.of(2027, 12, 16),
        )
        val s = scannen(Ics.qr(turnen)).single()
        assertEquals(Wiederholung.ZWEIWOECHENTLICH, s.wiederholung)
        assertEquals(turnen.wiederholenBis, s.wiederholenBis)
    }

    @Test fun geburtstagJedesJahrOhneAlter() {
        val t = Termin("g", "Lena wird 8", LocalDate.of(2027, 8, 2), geburtstagVon = "lena", alter = 8)
        val text = qrText(t, Kalenderdaten(listOf(lena), emptyList()))
        assertTrue(text.contains("SUMMARY:Geburtstag Lena"))
        assertTrue(text.contains("RRULE:FREQ=YEARLY"))
    }

    /** Auch mit sehr langem Titel und Ort bleibt der Code klein genug zum Scannen. */
    @Test fun qrBleibtLesbar() {
        val lang = fest.copy(titel = "Ä".repeat(99) + "🎈".repeat(50), ort = "ß".repeat(500))
        assertTrue(qrMatrix(Ics.qr(lang)).width <= 121)
        assertEquals(1, scannen(Ics.qr(lang)).size)
    }

    @Test fun hinzufuegenAusAndererApp() {
        val beginn = fest.beginn.atTime(15, 0).atZone(zone).toInstant()
        val ics = Ics.ausEinfuegen("Fest", "Hof", "Zeile 1\nZeile 2", beginn, beginn.plusSeconds(3600), false, "FREQ=WEEKLY")
        val t = Uebernahme.umwandeln(Ics.lesen(ics, zone).termine, leer, heute = heute, zone = zone).termine.single()
        assertEquals(LocalTime.of(15, 0), t.von)
        assertEquals(LocalTime.of(16, 0), t.bis)
        assertEquals("Zeile 1\nZeile 2", t.notiz)
        assertEquals(Wiederholung.WOECHENTLICH, t.wiederholung)
        val tag = Ics.ausEinfuegen(null, null, null, Instant.parse("2027-06-19T00:00:00Z"), Instant.parse("2027-06-20T00:00:00Z"), true, null)
        val g = Uebernahme.umwandeln(Ics.lesen(tag, zone).termine, leer, heute = heute, zone = zone).termine.single()
        assertEquals(LocalDate.of(2027, 6, 19), g.beginn)
        assertEquals(LocalDate.of(2027, 6, 19), g.ende)
    }

    /** Von außen lassen sich keine weiteren Termine oder Riesentexte unterschieben. */
    @Test fun hinzufuegenLaesstSichNichtUnterwandern() {
        val boese = "x\r\nEND:VEVENT\r\nBEGIN:VEVENT\r\nSUMMARY:Zwei\r\nDTSTART:20270619T150000"
        val ics = Ics.ausEinfuegen(boese + "y".repeat(100_000), boese, boese, Instant.parse("2027-06-19T10:00:00Z"), null, false, boese)
        val termine = Ics.lesen(ics, zone).termine
        assertEquals(1, termine.size)
        assertTrue(termine[0].titel.length <= 200)
        assertEquals(null, termine[0].regel)
    }

    @Test fun auswahl() {
        val spiel1 = Termin("a", "Fußballspiel", LocalDate.of(2027, 6, 20), von = LocalTime.of(10, 30), personen = listOf("lena"))
        val spiel2 = spiel1.copy(id = "b", beginn = LocalDate.of(2027, 6, 27), ende = LocalDate.of(2027, 6, 27))
        val alt = Termin("alt", "Früher", LocalDate.of(2026, 1, 1))
        val turnen = Termin("t", "Turnen", LocalDate.of(2027, 1, 5), von = LocalTime.of(16, 0), wiederholung = Wiederholung.WOECHENTLICH)
        val daten = Kalenderdaten(listOf(lena), listOf(spiel2, spiel1, alt, turnen, fest))
        // Der geöffnete zuerst, Vergangenes fehlt, Serien stehen einmal mit dem nächsten Mal da
        assertEquals(listOf("b", "t", "fest", "a"), TerminAuswahl.liste(daten, "b", heute).map { it.id })
        assertEquals(heute, TerminAuswahl.liste(daten, "", heute).first().beginn)
        assertEquals("alt", TerminAuswahl.liste(daten, "alt", heute).first().id)
        assertTrue(TerminAuswahl.passt(spiel1, daten, "fussball lena"))
        assertFalse(TerminAuswahl.passt(turnen, daten, "fußball"))
        val gewaehlt = TerminAuswahl.gewaehlte(daten, listOf("b", "t", "a", "weg"))
        assertEquals(listOf("t", "a", "b"), gewaehlt.map { it.id })
        assertEquals("Termine", TerminAuswahl.name(gewaehlt))
        assertEquals("Fußballspiel", TerminAuswahl.name(gewaehlt.drop(1)))
        val zurueck = Uebernahme.umwandeln(Ics.lesen(Ics.schreiben(gewaehlt, daten, "Termine", zone = zone), zone).termine, leer, heute = heute, zone = zone)
        assertEquals(3, zurueck.termine.size)
    }
}
