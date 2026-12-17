package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sprachsatz
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorlage
import de.gamingdoodz.familienzeit.daten.Vorlagen
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Termin per Sprache: Sätze verstehen (ohne Android) und Vorlagen. */
class SprachsatzTest {
    /** Montag, 14.12.2026, 10 Uhr. */
    private val jetzt = LocalDateTime.of(2026, 12, 14, 10, 0)
    private val montag = jetzt.toLocalDate()
    private val familie = listOf(
        Person("mama", "Mama", 7), Person("papa", "Papa", 5), Person("lena", "Lena", 3), Person("max", "Max", 1),
    )
    private val turnen = Vorlage(
        "v1", "Turnen", "🤸", von = LocalTime.of(15, 0), dauerMin = 90, personen = listOf("lena"),
        ort = "Turnhalle Lindenschule", holtAb = "papa", erinnerungen = listOf(30),
    )
    private val kinderarzt = Vorlage("v2", "Kinderarzt", dauerMin = 45, ort = "Praxis Dr. Sommer")

    private fun lies(satz: String, vorlagen: List<Vorlage> = emptyList(), um: LocalDateTime = jetzt): Termin =
        Sprachsatz.verstehen(satz, familie, vorlagen, um).termin

    private fun uhr(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test fun beispielAusDerAufgabe() {
        val t = lies("Morgen 15 Uhr Turnen Lena")
        assertEquals("Turnen", t.titel)
        assertEquals(montag.plusDays(1), t.beginn)
        assertEquals(uhr(15), t.von)
        assertEquals(uhr(16), t.bis)
        assertEquals(listOf("lena"), t.personen)
        assertEquals(listOf(15), t.erinnerungen)
    }

    /** So liefert das Sprachpaket (ohne Google) den Satz: klein, Zahlen als Wörter. */
    @Test fun satzVomSprachpaket() {
        val t = lies("Morgen fünfzehn uhr turnen lena")
        assertEquals("Turnen", t.titel)
        assertEquals(montag.plusDays(1), t.beginn)
        assertEquals(uhr(15), t.von)
        assertEquals(listOf("lena"), t.personen)
        val z = lies("Am freitag um siebzehn uhr dreißig kinderarzt max")
        assertEquals(LocalDate.of(2026, 12, 18), z.beginn)
        assertEquals(uhr(17, 30), z.von)
        assertEquals(listOf("max"), z.personen)
        assertEquals("Kinderarzt", z.titel)
    }

    @Test fun ganzerSatzMitFuellwoertern() {
        val t = lies("Lena hat am Freitag um halb vier Turnen")
        assertEquals("Turnen", t.titel)
        assertEquals(LocalDate.of(2026, 12, 18), t.beginn)
        assertEquals(uhr(15, 30), t.von)
        assertEquals(listOf("lena"), t.personen)
    }

    @Test fun wiederholungZeitspanneUndAbholen() {
        val t = lies("Jeden Dienstag 16:30 bis 18 Uhr Fußball Max, Papa holt ab")
        assertEquals("Fußball", t.titel)
        assertEquals(Wiederholung.WOECHENTLICH, t.wiederholung)
        assertEquals(LocalDate.of(2026, 12, 15), t.beginn)
        assertEquals(uhr(16, 30), t.von)
        assertEquals(uhr(18), t.bis)
        assertEquals(listOf("max"), t.personen)
        assertEquals("papa", t.holtAb)
    }

    @Test fun bringenUndAbholenMitNamen() {
        val t = lies("Donnerstag 9 Uhr Kita-Ausflug Lena, Mama bringt und Papa holt sie ab")
        assertEquals("Kita-Ausflug", t.titel)
        assertEquals(listOf("lena"), t.personen)
        assertEquals("mama", t.bringt)
        assertEquals("papa", t.holtAb)
        assertEquals(uhr(9), t.von)
    }

    @Test fun mehrtaegigOhneUhrzeitIstGanztaegig() {
        val t = lies("Urlaub vom 24.12. bis 28.12. alle")
        assertEquals("Urlaub", t.titel)
        assertTrue(t.ganztaegig)
        assertEquals(LocalDate.of(2026, 12, 24), t.beginn)
        assertEquals(LocalDate.of(2026, 12, 28), t.ende)
        assertEquals(familie.map { it.id }, t.personen)
        assertEquals(listOf(0), t.erinnerungen)
    }

    @Test fun datumMitMonatsnamenImNaechstenJahr() {
        val t = lies("Kita geschlossen am 3. März ganztägig")
        assertEquals("Kita geschlossen", t.titel)
        assertEquals(LocalDate.of(2027, 3, 3), t.beginn)
        assertTrue(t.ganztaegig)
        val g = lies("Geburtstag Oma zwölfter Mai")
        assertEquals("Geburtstag Oma", g.titel)
        assertEquals(LocalDate.of(2027, 5, 12), g.beginn)
    }

    @Test fun laengeUndMehrerePersonen() {
        val t = lies("Übermorgen Kinderarzt mit Mama und Lena um 9:30 für 45 Minuten")
        assertEquals("Kinderarzt", t.titel)
        assertEquals(montag.plusDays(2), t.beginn)
        assertEquals(uhr(9, 30), t.von)
        assertEquals(uhr(10, 15), t.bis)
        assertEquals(listOf("mama", "lena"), t.personen)
    }

    @Test fun tageszeiten() {
        assertEquals(uhr(19), lies("Nächste Woche Mittwoch abends Elternabend").von)
        assertEquals(LocalDate.of(2026, 12, 23), lies("Nächste Woche Mittwoch abends Elternabend").beginn)
        assertEquals(uhr(20), lies("Heute Abend 8 Uhr Kino").von)
        assertEquals(uhr(7), lies("morgen früh um 7 Bäcker").von)
        assertEquals("Bäcker", lies("morgen früh um 7 Bäcker").titel)
        assertEquals(uhr(8), lies("In zwei Wochen Zahnarzt Max 8 Uhr").von)
        assertEquals(montag.plusWeeks(2), lies("In zwei Wochen Zahnarzt Max 8 Uhr").beginn)
    }

    @Test fun uhrzeitInWorten() {
        assertEquals(uhr(15, 15), lies("Zahnarzt morgen viertel nach drei").von)
        assertEquals(uhr(15, 45), lies("Zahnarzt morgen viertel vor vier").von)
        assertEquals(uhr(15, 30), lies("um fünfzehn Uhr dreißig Turnen").von)
        assertEquals(uhr(16, 10), lies("zehn nach vier Training").von)
        val t = lies("Freitag von 9 bis 12 Flohmarkt")
        assertEquals(uhr(9), t.von)
        assertEquals(uhr(12), t.bis)
        val u = lies("Samstag 15-17 Uhr Kindergeburtstag")
        assertEquals(uhr(15), u.von)
        assertEquals(uhr(17), u.bis)
        assertEquals("Kindergeburtstag", u.titel)
    }

    @Test fun vorbeiHeuteHeisstMorgen() {
        val t = lies("15 Uhr Turnen", um = jetzt.withHour(16))
        assertEquals(montag.plusDays(1), t.beginn)
        assertEquals(montag, lies("17 Uhr Turnen", um = jetzt.withHour(16)).beginn)
    }

    @Test fun vorlageFuelltDenRest() {
        val r = Sprachsatz.verstehen("Morgen Turnen", familie, listOf(turnen, kinderarzt), jetzt)
        val t = r.termin
        assertEquals(turnen, r.vorlage)
        assertEquals("Turnen", t.titel)
        assertEquals(uhr(15), t.von)
        assertEquals(uhr(16, 30), t.bis)
        assertEquals(listOf("lena"), t.personen)
        assertEquals("Turnhalle Lindenschule", t.ort)
        assertEquals("papa", t.holtAb)
        assertEquals(listOf(30), t.erinnerungen)
        // Gesagtes geht vor
        val s = lies("Turnen Freitag 16 Uhr Max, Mama holt ab", listOf(turnen))
        assertEquals(uhr(16), s.von)
        assertEquals(uhr(17, 30), s.bis)
        assertEquals(listOf("max"), s.personen)
        assertEquals("mama", s.holtAb)
        // Vorlage ohne feste Uhrzeit: Länge aus der Vorlage
        val k = lies("Kinderarzt Freitag halb zehn", listOf(kinderarzt))
        assertEquals(uhr(9, 30), k.von)
        assertEquals(uhr(10, 15), k.bis)
        assertEquals("Praxis Dr. Sommer", k.ort)
    }

    @Test fun ortUndErinnerung() {
        val t = lies("Lena hat morgen Turnen in der Lindenschule um 15 Uhr, erinnere mich eine Stunde vorher")
        assertEquals("Turnen", t.titel)
        assertEquals("Lindenschule", t.ort)
        assertEquals(listOf(60), t.erinnerungen)
        assertEquals(listOf<Int>(), lies("Morgen 9 Uhr Friseur ohne Erinnerung").erinnerungen)
        assertEquals("Friseur", lies("Morgen 9 Uhr Friseur ohne Erinnerung").titel)
    }

    @Test fun alltagsSaetze() {
        val s = lies("Schwimmen am Samstag um 11 mit Lena und Max im Hallenbad")
        assertEquals("Schwimmen", s.titel)
        assertEquals("Hallenbad", s.ort)
        assertEquals(uhr(11), s.von)
        assertEquals(LocalDate.of(2026, 12, 19), s.beginn)
        assertEquals(listOf("lena", "max"), s.personen)
        val z = lies("Termin beim Zahnarzt am Freitag um 8")
        assertEquals("Zahnarzt", z.titel)
        assertEquals(uhr(8), z.von)
        assertEquals(uhr(15), lies("Morgen um 3 Turnen").von)
        val e = lies("Elternabend am 12.1. um 19:30")
        assertEquals(LocalDate.of(2027, 1, 12), e.beginn)
        assertEquals(uhr(19, 30), e.von)
        val n = lies("Turnen")
        assertEquals(montag, n.beginn)
        assertTrue(n.ganztaegig)
        assertEquals("Geburtstag", lies("Geburtstag bei Oma am Sonntag").titel)
        assertEquals("Oma", lies("Geburtstag bei Oma am Sonntag").ort)
    }

    @Test fun weitereWiederholungen() {
        assertEquals(Wiederholung.ZWEIWOECHENTLICH, lies("Alle 2 Wochen Montag 17 Uhr Klavier Max").wiederholung)
        assertEquals("Klavier", lies("Alle 2 Wochen Montag 17 Uhr Klavier Max").titel)
        assertEquals(LocalDate.of(2026, 12, 21), lies("Alle 2 Wochen Montag 17 Uhr Klavier Max").beginn)
        val m = lies("montags 16 Uhr Schwimmen")
        assertEquals(Wiederholung.WOECHENTLICH, m.wiederholung)
        assertEquals(montag, m.beginn)
        assertEquals(Wiederholung.TAEGLICH, lies("täglich 7 Uhr Tabletten Papa").wiederholung)
    }

    @Test fun besitzUndOhneTitel() {
        val t = lies("Lenas Turnen morgen")
        assertEquals(listOf("lena"), t.personen)
        assertEquals("Turnen", t.titel)
        assertTrue(t.ganztaegig)
        val leer = Sprachsatz.verstehen("morgen 15 Uhr", familie, emptyList(), jetzt)
        assertFalse(leer.hatTitel)
    }

    @Test fun teileFuerDieAnzeige() {
        val satz = "Morgen 15 Uhr Turnen Lena"
        val r = Sprachsatz.verstehen(satz, familie, emptyList(), jetzt)
        val arten = r.teile.map { it.art to satz.substring(it.von, it.bis) }
        assertEquals(
            listOf(Sprachsatz.Art.DATUM to "Morgen", Sprachsatz.Art.ZEIT to "15 Uhr", Sprachsatz.Art.PERSON to "Lena"),
            arten,
        )
    }

    // ---------------- Vorlagen ----------------

    @Test fun vorlageAufTerminBehaeltDenTag() {
        val tag = LocalDate.of(2026, 12, 17)
        val t = turnen.aufTermin(Termin("", "", tag, von = uhr(10), bis = uhr(11)))
        assertEquals(tag, t.beginn)
        assertEquals(uhr(15), t.von)
        assertEquals(uhr(16, 30), t.bis)
        assertEquals("Turnen", t.titel)
        val ohneZeit = kinderarzt.aufTermin(Termin("", "", tag, von = uhr(11), bis = uhr(12)))
        assertEquals(uhr(11), ohneZeit.von)
        assertEquals(uhr(11, 45), ohneZeit.bis)
        val ganz = Vorlage("v3", "Kita zu", ganztaegig = true, erinnerungen = listOf(1440)).aufTermin(Termin("", "", tag, von = uhr(10), bis = uhr(11)))
        assertTrue(ganz.ganztaegig)
        assertEquals(listOf(1440), ganz.erinnerungen)
    }

    @Test fun vorlageAusTerminUndZurueck() {
        val t = Termin("x", "Schwimmkurs", montag, von = uhr(11), bis = uhr(12, 30), personen = listOf("lena", "max"), ort = "Hallenbad", erinnerungen = listOf(60))
        val v = Vorlage.aus(t, symbol = "🏊")
        assertEquals(90, v.dauerMin)
        assertEquals(uhr(11), v.von)
        assertEquals(listOf("lena", "max"), v.personen)
        val zurueck = v.alsTermin(montag.plusDays(5))
        assertEquals(uhr(11), zurueck.von)
        assertEquals(uhr(12, 30), zurueck.bis)
        assertEquals("Hallenbad", zurueck.ort)
        assertNull(Vorlage.aus(t, mitUhrzeit = false).von)
    }

    @Test fun vorschlaegeAusHaeufigenTerminen() {
        val termine = listOf(
            Termin("1", "Fußball", montag, von = uhr(16), bis = uhr(17), personen = listOf("max")),
            Termin("2", "fußball", montag.plusDays(7), von = uhr(16, 30), bis = uhr(18), personen = listOf("max")),
            Termin("3", "Turnen", montag, von = uhr(15), bis = uhr(16), wiederholung = Wiederholung.WOECHENTLICH),
            Termin("4", "Zahnarzt", montag, von = uhr(8), bis = uhr(9)),
            Termin("5", "Kinderarzt", montag, von = uhr(8), bis = uhr(9)),
            Termin("6", "Kinderarzt", montag.plusDays(3), von = uhr(8), bis = uhr(9)),
        )
        val v = Vorlagen.vorschlaege(termine, listOf(kinderarzt))
        assertEquals(listOf("Turnen", "fußball"), v.map { it.titel })
        assertEquals(uhr(16, 30), v[1].von) // vom jüngsten Termin
        assertTrue(v.all { it.vorschlag && it.wiederholung == null })
    }

    @Test fun vorschlaegeOhneGeburtstageUndFremdeFamilien() {
        val termine = listOf(
            // übernommener Geburtstag: einzelne ganztägige Termine, einer pro Jahr
            Termin("1", "Christa", montag),
            Termin("2", "Christa", montag.plusYears(1)),
            Termin("3", "Jahrestag", montag, wiederholung = Wiederholung.JAEHRLICH),
            Termin("4", "Oma Kaffee", montag, von = uhr(15), bis = uhr(16), familie = 1),
            Termin("5", "Oma Kaffee", montag.plusDays(7), von = uhr(15), bis = uhr(16), familie = 1),
            // ganztägig, aber öfter im Jahr: bleibt
            Termin("6", "Kita zu", java.time.LocalDate.of(2027, 3, 1)),
            Termin("7", "Kita zu", java.time.LocalDate.of(2027, 3, 8)),
        )
        assertEquals(listOf("Kita zu"), Vorlagen.vorschlaege(termine, emptyList()).map { it.titel })
    }

    @Test fun passendeVorlage() {
        val liste = listOf(turnen, kinderarzt, Vorlage("v4", "Kita abholen"))
        assertEquals(turnen, Vorlagen.passend("turnen", liste))
        assertEquals(turnen, Vorlagen.passend("Turnen mit Freunden", liste))
        assertEquals("Kita abholen", Vorlagen.passend("Kita", liste)?.titel)
        assertNull(Vorlagen.passend("Schwimmen", liste))
    }

    @Test fun symbole() {
        assertEquals("🤸", Vorlagen.symbolFuer("Kinderturnen"))
        assertEquals("🦷", Vorlagen.symbolFuer("Zahnarzt Max"))
        assertEquals("🩺", Vorlagen.symbolFuer("Kinderarzt"))
        assertEquals("🐶", Vorlagen.symbolFuer("Tierarzt"))
        assertEquals("🧸", Vorlagen.symbolFuer("Kita abholen"))
        assertEquals("⭐", Vorlagen.symbolFuer("Irgendwas"))
    }
}
