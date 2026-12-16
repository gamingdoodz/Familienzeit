package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Was in den Google Kalender gespiegelt wird (ohne Handy-Kalender). */
class SpiegelTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val lena = Person("p1", "Lena", 0, geburtstag = LocalDate.of(2019, 3, 3))
    private val mama = Person("p2", "Mama", 1)
    private val papa = Person("p3", "Papa", 2, geburtstag = LocalDate.of(1984, 2, 29))

    private val turnen = Termin(
        id = "t1", titel = "Turnen", beginn = LocalDate.of(2026, 12, 15), von = LocalTime.of(15, 0), bis = LocalTime.of(16, 30),
        personen = listOf("p1"), ort = "Turnhalle", notiz = "Turnbeutel", bringt = "p2", holtAb = "p3",
        wiederholung = Wiederholung.WOECHENTLICH, wiederholenBis = LocalDate.of(2027, 6, 29), ausgelassen = setOf(LocalDate.of(2026, 12, 29)),
    )
    private val urlaub = Termin(id = "t2", titel = "Urlaub", beginn = LocalDate.of(2027, 7, 1), ende = LocalDate.of(2027, 7, 14))
    private val arzt = Termin(id = "t3", titel = "Arzt", beginn = LocalDate.of(2027, 7, 1), von = LocalTime.of(9, 0), bis = LocalTime.of(9, 30), personen = listOf("p2"))
    private val weg = Termin(id = "t4", titel = "Gelöscht", beginn = LocalDate.of(2027, 1, 1), geloeschtAm = Instant.now())
    private val daten = Kalenderdaten(listOf(lena, mama, papa), listOf(turnen, urlaub, arzt, weg))

    @Test fun serieMitZeitzone() {
        val e = Spiegel.eintraege(daten, emptySet(), geburtstage = true, zone = berlin)
        val t = e.getValue("t1")
        assertEquals("Turnen (Lena)", t.titel)
        assertEquals(LocalDate.of(2026, 12, 15).atTime(15, 0).atZone(berlin).toInstant().toEpochMilli(), t.beginn)
        assertNull(t.ende)
        assertEquals("P5400S", t.dauer)
        assertEquals("Europe/Berlin", t.zone)
        assertEquals("FREQ=WEEKLY;UNTIL=20270629T215959Z", t.regel)
        assertEquals("20261229T140000Z", t.ausnahmen)
        assertTrue(t.beschreibung, t.beschreibung.contains("Turnbeutel") && t.beschreibung.contains("Bringt: Mama") && t.beschreibung.contains("Holt ab: Papa"))
        assertFalse(t.frei)
        assertFalse("Papierkorb bleibt draußen", "t4" in e)
    }

    @Test fun ganztaegigMehrtaegig() {
        val u = Spiegel.eintraege(daten, emptySet(), geburtstage = false, zone = berlin).getValue("t2")
        assertTrue(u.ganztags)
        assertEquals("UTC", u.zone)
        assertEquals(LocalDate.of(2027, 7, 1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), u.beginn)
        assertEquals(LocalDate.of(2027, 7, 15).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), u.ende)
        assertNull(u.regel)
        assertEquals("Urlaub", u.titel) // ohne Personen: kein Zusatz
        assertTrue(u.frei)
    }

    @Test fun geburtstage() {
        val e = Spiegel.eintraege(daten, emptySet(), geburtstage = true, zone = berlin)
        assertEquals("FREQ=YEARLY", e.getValue("geburtstag-p1").regel)
        assertEquals("P1D", e.getValue("geburtstag-p1").dauer)
        assertEquals("FREQ=YEARLY;BYMONTH=2;BYMONTHDAY=-1", e.getValue("geburtstag-p3").regel)
        assertFalse(Spiegel.eintraege(daten, emptySet(), geburtstage = false, zone = berlin).keys.any { it.startsWith("geburtstag-") })
    }

    @Test fun nurBestimmtePersonen() {
        val e = Spiegel.eintraege(daten, setOf("p3"), geburtstage = true, zone = berlin)
        assertTrue("Papa holt ab", "t1" in e)
        assertTrue("Termin für alle", "t2" in e)
        assertFalse("Mamas Arzt nicht", "t3" in e)
        assertTrue("geburtstag-p3" in e)
        assertFalse("geburtstag-p1" in e)
    }

    @Test fun gleicherStandGleicherPruefwert() {
        val a = Spiegel.eintraege(daten, emptySet(), true, berlin)
        val b = Spiegel.eintraege(Kalenderdaten(daten.personen, listOf(turnen, urlaub, arzt, weg)), emptySet(), true, berlin)
        assertEquals(a.mapValues { it.value.hashCode() }, b.mapValues { it.value.hashCode() })
        val c = Spiegel.eintraege(Kalenderdaten(daten.personen, listOf(turnen.copy(ort = "Halle 2"), urlaub, arzt)), emptySet(), true, berlin)
        assertTrue(a.getValue("t1").hashCode() != c.getValue("t1").hashCode())
    }

    @Test fun terminAusUri() {
        assertEquals("t1", Spiegel.terminAus("familienzeit://termin/t1"))
        assertNull(Spiegel.terminAus("familienzeit://termin/geburtstag-p1"))
        assertNull(Spiegel.terminAus("https://example.com"))
        assertNull(Spiegel.terminAus(null))
        // Weitere Familien auf dem Handy: eigener Anfang, getrennt von der Hauptfamilie
        assertEquals("t2", Spiegel.terminAus("familienzeit://termin/f2/t2"))
        assertEquals(2, Spiegel.platzAus("familienzeit://termin/f2/t2"))
        assertEquals(0, Spiegel.platzAus("familienzeit://termin/t1"))
        assertNull(Spiegel.schluesselAus("familienzeit://termin/f2/t2", 0))
        assertNull(Spiegel.schluesselAus("familienzeit://termin/t1", 2))
        assertEquals("t1", Spiegel.schluesselAus("familienzeit://termin/t1", 0))
    }
}
