package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.widget.WidgetInhalt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Was die Widgets zeigen und wann sie sich von selbst ändern (ohne Android). */
class WidgetInhaltTest {
    private val montag = LocalDate.of(2026, 12, 14)
    private val lena = Person("lena", "Lena", 3, "👧", geburtstag = LocalDate.of(2020, 12, 15))
    private val papa = Person("papa", "Papa", 5, "👨")
    private fun uhr(h: Int, m: Int = 0) = LocalTime.of(h, m)

    private val daten = Kalenderdaten(
        listOf(lena, papa),
        listOf(
            Termin("fruehstueck", "Frühstück", montag, von = uhr(8), bis = uhr(9), personen = listOf("papa")),
            Termin("kita", "Kita", montag, von = uhr(9, 30), bis = uhr(11), personen = listOf("lena", "papa")),
            Termin("anruf", "Anruf Oma", montag, von = uhr(15)),
            Termin("urlaub", "Urlaub", montag.minusDays(1), ende = montag.plusDays(2)),
            Termin("turnen", "Turnen", montag.plusDays(1), von = uhr(16), bis = uhr(17), personen = listOf("lena"), wiederholung = Wiederholung.WOECHENTLICH),
            Termin("weg", "Gelöscht", montag, von = uhr(12), bis = uhr(13), geloeschtAm = java.time.Instant.now()),
        ),
    )

    @Test fun heuteOhneVergangenes() {
        val i = WidgetInhalt.erstellen(daten, montag.atTime(10, 0), darfSchreiben = true)
        val titel = i.nochHeute.map { it.titel }
        assertEquals(listOf("Urlaub", "Kita", "Anruf Oma"), titel)
        assertTrue(i.nochHeute.first { it.titel == "Kita" }.laeuft)
        assertFalse(i.nochHeute.first { it.titel == "Anruf Oma" }.laeuft)
        // Ganztägige laufen nicht "jetzt", sind aber nie vorbei
        assertFalse(i.nochHeute.first { it.titel == "Urlaub" }.laeuft)
        assertEquals("Tag 2 von 4", i.nochHeute.first().zeit)
        assertEquals("Lena, Papa", i.nochHeute.first { it.titel == "Kita" }.wer)
        assertTrue(i.nochHeute.first { it.titel == "Kita" }.beschreibung.endsWith("läuft gerade"))
    }

    @Test fun ohneEndeEineStunde() {
        val i = WidgetInhalt.erstellen(daten, montag.atTime(15, 59), darfSchreiben = true)
        assertTrue(i.nochHeute.first { it.titel == "Anruf Oma" }.laeuft)
        val spaeter = WidgetInhalt.erstellen(daten, montag.atTime(16, 0), darfSchreiben = true)
        assertEquals(listOf("Urlaub"), spaeter.nochHeute.map { it.titel })
    }

    @Test fun tageUndPunkte() {
        val i = WidgetInhalt.erstellen(daten, montag.atTime(10, 0), darfSchreiben = false)
        assertEquals(7, i.tage.size)
        assertEquals("Heute", i.tage[0].titel)
        assertEquals("Morgen", i.tage[1].titel)
        assertEquals("Mittwoch, 16. Dez.", i.tage[2].titel)
        assertEquals("Mo", i.tage[0].kurz)
        // Heute: Papa (Frühstück, Kita), Lena (Kita), ohne Person (Urlaub, Anruf) = App-Farbe
        assertEquals(listOf(-1, 5, 3), i.tage[0].punkte)
        // Morgen: Lenas Geburtstag und Turnen, Urlaub noch
        assertEquals(listOf("Lena wird 6 🎂", "Urlaub", "Turnen"), i.tage[1].termine.map { it.titel })
        // Geburtstage öffnen den Tag, nicht einen Termin
        assertEquals(null, i.tage[1].termine.first().id)
        // Wiederholung eine Woche später, Gelöschtes nie
        assertTrue(i.tage.none { t -> t.termine.any { it.titel == "Gelöscht" } })
        assertFalse(i.darfSchreiben)
        assertEquals("14. – 20. Dezember", i.zeitraum)
    }

    @Test fun zeitraumUeberMonatsende() {
        val i = WidgetInhalt.erstellen(daten, LocalDate.of(2026, 12, 29).atTime(9, 0), darfSchreiben = true)
        assertEquals("29. Dez. – 4. Jan.", i.zeitraum)
    }

    @Test fun naechsteAenderung() {
        // Um 10 Uhr: Kita endet um 11
        assertEquals(montag.atTime(11, 0), WidgetInhalt.naechsteAenderung(daten, montag.atTime(10, 0)))
        // Vor dem Frühstück: es beginnt um 8
        assertEquals(montag.atTime(8, 0), WidgetInhalt.naechsteAenderung(daten, montag.atTime(7, 0)))
        // Nach dem Anruf (ohne Ende = 16 Uhr): erst kurz nach Mitternacht
        assertEquals(montag.plusDays(1).atTime(0, 1), WidgetInhalt.naechsteAenderung(daten, montag.atTime(16, 0)))
    }

    @Test fun nurEinePerson() {
        val i = WidgetInhalt.erstellen(daten, montag.atTime(7, 0), darfSchreiben = true, person = "lena")
        // Lenas Termine, Termine für alle (ohne Personen) und Geburtstage; Papas Frühstück fehlt
        assertEquals(listOf("Urlaub", "Kita", "Anruf Oma"), i.nochHeute.map { it.titel })
        assertEquals("Lena", i.fuer)
        assertEquals(3, i.fuerFarbe)
    }

    @Test fun mehrTage() {
        val i = WidgetInhalt.erstellen(daten, montag.atTime(7, 0), darfSchreiben = true, anzahl = 28)
        assertEquals(28, i.tage.size)
        assertEquals("14. – 20. Dezember", i.zeitraum)
        assertEquals(4, i.tage.count { t -> t.termine.any { it.titel == "Turnen" } })
    }

    @Test fun monatsraster() {
        val m = de.gamingdoodz.familienzeit.widget.WidgetMonat.erstellen(daten, java.time.YearMonth.of(2026, 12), montag)
        // Dezember 2026: Di 1. bis Do 31. -> 5 Wochen ab Mo 30. Nov.
        assertEquals(5, m.wochen.size)
        assertTrue(m.wochen.all { it.size == 7 })
        assertEquals(LocalDate.of(2026, 11, 30), m.wochen.first().first().tag)
        assertFalse(m.wochen.first().first().imMonat)
        val heute = m.wochen.flatten().single { it.heute }
        assertEquals(montag, heute.tag)
        assertEquals("Dezember", m.titel)
    }

    @Test fun werHatWas() {
        val l = de.gamingdoodz.familienzeit.widget.WidgetFamilie.erstellen(daten, montag.atTime(10, 0), darfSchreiben = true)
        assertEquals(listOf("Lena", "Papa"), l.map { it.name })
        // Lena: Kita läuft gerade (nur ausdrücklich eingetragene Termine zählen)
        assertEquals("Kita", l[0].termin?.titel)
        assertEquals("Heute", l[0].wann)
        assertEquals("Kita", l[1].termin?.titel)
    }

    @Test
    fun planerHatJedePersonAlsSpalte() {
        val jetzt = java.time.LocalDate.of(2026, 12, 16).atTime(10, 0)
        val daten = de.gamingdoodz.familienzeit.daten.Beispieldaten.erzeugen(jetzt.toLocalDate())
        val p = de.gamingdoodz.familienzeit.widget.WidgetPlaner.erstellen(daten, jetzt, darfSchreiben = true)
        org.junit.Assert.assertEquals(7, p.zeilen.size)
        val personen = p.spalten.mapNotNull { it.id }
        org.junit.Assert.assertEquals(daten.personen.take(personen.size).map { it.id }, personen)
        // Jeder Termin steht bei jeder seiner Personen (oder unter „Alle“)
        p.zeilen.forEach { z ->
            z.zellen.forEachIndexed { n, zelle ->
                val s = p.spalten[n]
                zelle.forEach { t -> org.junit.Assert.assertTrue(if (s.id == null) t.personenIds.isEmpty() else s.id in t.personenIds) }
            }
        }
    }
}
