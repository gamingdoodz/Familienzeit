package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone

/** Wiederholungen, mehrtägige Termine, Geburtstage und Zeitzonen/Sommerzeit (ohne Android). */
class TerminRegelnTest {
    private val ursprung = TimeZone.getDefault()

    @After fun zoneZurueck() = TimeZone.setDefault(ursprung)

    private fun tag(j: Int, m: Int, t: Int) = LocalDate.of(j, m, t)
    private fun uhr(h: Int, m: Int = 0) = LocalTime.of(h, m)

    /** Wie vom Server: Felder plus id. */
    private fun hinUndZurueck(t: Termin, zone: ZoneId = ZoneId.systemDefault()): Termin =
        Umwandlung.termin(Umwandlung.felder(t, zone).put("id", t.id))!!

    // ---------------- Wiederholungen ----------------

    @Test fun woechentlichNurAmGleichenWochentag() {
        val t = Termin("t", "Turnen", tag(2026, 12, 14), von = uhr(15), bis = uhr(16), wiederholung = Wiederholung.WOECHENTLICH)
        assertNotNull(t.vorkommenAm(tag(2026, 12, 21)))
        assertNotNull(t.vorkommenAm(tag(2027, 3, 29)))
        assertNull(t.vorkommenAm(tag(2026, 12, 22)))
        assertNull(t.vorkommenAm(tag(2026, 12, 7))) // vor dem Beginn
    }

    @Test fun alleZweiWochen() {
        val t = Termin("t", "Müll", tag(2026, 12, 14), wiederholung = Wiederholung.ZWEIWOECHENTLICH)
        assertNull(t.vorkommenAm(tag(2026, 12, 21)))
        assertNotNull(t.vorkommenAm(tag(2026, 12, 28)))
    }

    @Test fun monatlichAm31ÜberspringtKurzeMonate() {
        val t = Termin("t", "Miete", tag(2027, 1, 31), wiederholung = Wiederholung.MONATLICH)
        assertNull(t.vorkommenAm(tag(2027, 2, 28)))
        assertNotNull(t.vorkommenAm(tag(2027, 3, 31)))
        assertNull(t.vorkommenAm(tag(2027, 4, 30)))
    }

    @Test fun jaehrlich() {
        val t = Termin("t", "Hochzeitstag", tag(2020, 6, 5), wiederholung = Wiederholung.JAEHRLICH)
        assertNotNull(t.vorkommenAm(tag(2027, 6, 5)))
        assertNull(t.vorkommenAm(tag(2027, 6, 6)))
    }

    @Test fun endeUndAusgelassen() {
        val t = Termin(
            "t", "Kita", tag(2026, 12, 14), von = uhr(8), bis = uhr(9), wiederholung = Wiederholung.TAEGLICH,
            wiederholenBis = tag(2026, 12, 18), ausgelassen = setOf(tag(2026, 12, 16)),
        )
        assertNotNull(t.vorkommenAm(tag(2026, 12, 15)))
        assertNull(t.vorkommenAm(tag(2026, 12, 16)))
        assertNotNull(t.vorkommenAm(tag(2026, 12, 18)))
        assertNull(t.vorkommenAm(tag(2026, 12, 19)))
    }

    @Test fun mehrtaegigeSerieDecktAlleTageAb() {
        // Wochenende bei Oma: Freitag bis Sonntag, alle 2 Wochen
        val t = Termin("t", "Oma", tag(2026, 12, 11), tag(2026, 12, 13), wiederholung = Wiederholung.ZWEIWOECHENTLICH)
        val sonntag = t.vorkommenAm(tag(2026, 12, 27))!!
        assertEquals(tag(2026, 12, 25), sonntag.beginn)
        assertEquals(tag(2026, 12, 27), sonntag.ende)
        assertNull(t.vorkommenAm(tag(2026, 12, 20)))
        // Serie endet am 25.: das Vorkommen ragt trotzdem bis zum 27.
        val kurz = t.copy(wiederholenBis = tag(2026, 12, 25))
        assertNotNull(kurz.vorkommenAm(tag(2026, 12, 27)))
        assertNull(kurz.vorkommenAm(tag(2027, 1, 8)))
    }

    @Test fun mehrtaegigOhneSerie() {
        val t = Termin("t", "Urlaub", tag(2026, 12, 28), tag(2027, 1, 3))
        assertNotNull(Kalenderdaten(emptyList(), listOf(t)).am(tag(2027, 1, 1)).firstOrNull())
        assertTrue(Kalenderdaten(emptyList(), listOf(t)).am(tag(2027, 1, 4)).isEmpty())
    }

    // ---------------- Geburtstage ----------------

    @Test fun geburtstagMitAlterUndSchaltjahr() {
        val p = Person("p", "Lena", 1, geburtstag = tag(2020, 2, 29))
        val d = Kalenderdaten(listOf(p), emptyList())
        assertEquals("Lena wird 7 🎂", d.am(tag(2027, 2, 28)).single().titel)
        assertEquals(8, d.am(tag(2028, 2, 29)).single().alter)
        assertTrue(d.am(tag(2028, 2, 28)).isEmpty())
        assertTrue(d.am(tag(2020, 2, 29)).isEmpty()) // Tag der Geburt selbst
        assertEquals(tag(2027, 2, 28), p.naechsterGeburtstag(tag(2026, 12, 13)))
    }

    @Test fun reihenfolgeGanztaegigZuerst() {
        val p = Person("p", "Lena", 1, geburtstag = tag(2020, 12, 14))
        val früh = Termin("a", "Arzt", tag(2026, 12, 14), von = uhr(8), bis = uhr(9))
        val spät = Termin("b", "Turnen", tag(2026, 12, 14), von = uhr(15), bis = uhr(16))
        val ganz = Termin("c", "Ausflug", tag(2026, 12, 14))
        val liste = Kalenderdaten(listOf(p), listOf(spät, früh, ganz)).am(tag(2026, 12, 14)).map { it.id }
        assertEquals(listOf("geburtstag-p-2026", "c", "a", "b"), liste)
    }

    // ---------------- Umwandlung und Zeitzonen ----------------

    @Test fun ganztaegigBleibtDerGleicheTagInJederZone() {
        val t = Termin("t", "Urlaub", tag(2027, 3, 26), tag(2027, 3, 29))
        for (z in listOf("Europe/Berlin", "America/New_York", "Pacific/Auckland", "UTC")) {
            TimeZone.setDefault(TimeZone.getTimeZone(z))
            val r = hinUndZurueck(t)
            assertEquals(z, t.beginn, r.beginn)
            assertEquals(z, t.ende, r.ende)
            assertNull(r.von)
        }
    }

    @Test fun uhrzeitÜberSommerzeitumstellung() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        // Sonntag der Umstellung (28.03.2027): 10 Uhr bleibt 10 Uhr
        val t = Termin("t", "Brunch", tag(2027, 3, 28), von = uhr(10), bis = uhr(12))
        val j = Umwandlung.felder(t)
        assertEquals("2027-03-28 08:00:00.000Z", j.getString("start_at"))
        val r = hinUndZurueck(t)
        assertEquals(uhr(10), r.von)
        assertEquals(uhr(12), r.bis)
        // Wöchentliche Serie aus dem Winter zeigt im Sommer weiter 15 Uhr
        val serie = hinUndZurueck(Termin("s", "Turnen", tag(2027, 3, 1), von = uhr(15), bis = uhr(16), wiederholung = Wiederholung.WOECHENTLICH))
        val sommer = serie.vorkommenAm(tag(2027, 4, 5))!!
        assertEquals(uhr(15), sommer.von)
    }

    @Test fun nachtÜberMitternacht() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        val t = Termin("t", "Nachtschicht", tag(2026, 12, 14), tag(2026, 12, 15), von = uhr(22), bis = uhr(6))
        val r = hinUndZurueck(t)
        assertEquals(tag(2026, 12, 14), r.beginn)
        assertEquals(tag(2026, 12, 15), r.ende)
        assertEquals(uhr(6), r.bis)
    }

    @Test fun endetUmMitternachtZähltZumVortag() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        val t = Termin("t", "Feier", tag(2026, 12, 31), von = uhr(20), bis = LocalTime.MIDNIGHT)
        val j = Umwandlung.felder(t)
        assertEquals("2027-01-01 00:00:00.000Z".let { Instant.parse(it.replace(' ', 'T')) }.minusSeconds(3600),
            Umwandlung.zeit(j.getString("end_at")))
        val r = hinUndZurueck(t)
        assertEquals(tag(2026, 12, 31), r.ende)
        assertEquals(LocalTime.MIDNIGHT, r.bis)
    }

    @Test fun andereZoneZeigtOrtszeit() {
        // In Berlin angelegt, in New York angesehen: gleicher Zeitpunkt, andere Uhrzeit
        val t = Termin("t", "Anruf", tag(2026, 12, 14), von = uhr(18), bis = uhr(19))
        val j = Umwandlung.felder(t, ZoneId.of("Europe/Berlin")).put("id", "t")
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val r = Umwandlung.termin(j)!!
        assertEquals(uhr(12), r.von)
        assertEquals("Europe/Berlin", j.getString("time_zone"))
    }

    @Test fun alleFelderÜberstehenDenServer() {
        val t = Termin(
            "t", "Turnen", tag(2026, 12, 14), von = uhr(15, 30), bis = uhr(16, 45), personen = listOf("a", "b"),
            ort = "Halle", notiz = "Turnbeutel", bringt = "a", holtAb = "b", wiederholung = Wiederholung.WOECHENTLICH,
            wiederholenBis = tag(2027, 7, 1), ausgelassen = setOf(tag(2026, 12, 28)), erinnerungen = listOf(15, 1440), countdown = true,
        )
        val r = hinUndZurueck(t, ZoneId.of("Europe/Berlin"))
        assertEquals(t, r.copy(erstelltAm = null, geaendertAm = null))
    }

    @Test fun kaputteEinträgeWerdenÜbersprungen() {
        assertNull(Umwandlung.termin(JSONObject().put("id", "x").put("start_at", "")))
        assertNull(Umwandlung.termin(JSONObject().put("id", "x").put("start_at", "kaputt")))
        // Ende vor Beginn: wird auf den Beginn gesetzt
        val r = Umwandlung.termin(
            JSONObject().put("id", "x").put("all_day", true).put("start_at", "2026-12-14 00:00:00.000Z").put("end_at", "2026-12-10 00:00:00.000Z"),
        )!!
        assertEquals(r.beginn, r.ende)
    }
}
