package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.widget.WidgetInhalt
import de.gamingdoodz.familienzeit.widget.WidgetCountdown
import de.gamingdoodz.familienzeit.widget.CountdownQuelle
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
        assertEquals(listOf("Lena wird 6", "Urlaub", "Turnen"), i.tage[1].termine.map { it.titel })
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

    @Test fun einkaufFuersWidget() {
        val l = listOf(
            de.gamingdoodz.familienzeit.daten.Artikel("1", "Zahnpasta", abteilung = "drogerie"),
            de.gamingdoodz.familienzeit.daten.Artikel("2", "Bananen", abteilung = "obst"),
            de.gamingdoodz.familienzeit.daten.Artikel("3", "Milch", "2 l", abteilung = "kuehl", erledigt = true),
        )
        val e = de.gamingdoodz.familienzeit.widget.WidgetEinkauf.erstellen(l, darfSchreiben = true)
        // Laden-Reihenfolge: Obst vor Drogerie; Abgehaktes darunter zum Zurückholen
        assertEquals(listOf("Bananen", "Zahnpasta"), e.offen.map { it.titel })
        assertEquals(listOf("Milch"), e.zuletzt.map { it.titel })
    }

    @Test fun aufgabenFuersWidget() {
        val a = listOf(
            de.gamingdoodz.familienzeit.daten.Aufgabe("z", "Zimmer aufräumen", listOf("lena"), takt = de.gamingdoodz.familienzeit.daten.AufgabenTakt.TAEGLICH, sterne = 2),
            de.gamingdoodz.familienzeit.daten.Aufgabe("m", "Müll", listOf("papa"), takt = de.gamingdoodz.familienzeit.daten.AufgabenTakt.TAEGLICH),
        )
        val h = listOf(de.gamingdoodz.familienzeit.daten.Haken("h", "z", "lena", montag, 2))
        val w = de.gamingdoodz.familienzeit.widget.WidgetAufgaben.erstellen(daten, a, h, montag)
        assertEquals(1, w.offen)
        assertEquals("Müll", w.zeilen.first().titel) // Offene zuerst
        assertEquals(listOf("Lena" to 2), w.sterne.map { it.name to it.sterne })
        val nurLena = de.gamingdoodz.familienzeit.widget.WidgetAufgaben.erstellen(daten, a, h, montag, person = "lena")
        assertEquals(listOf("Zimmer aufräumen"), nurLena.zeilen.map { it.titel })
        val p = de.gamingdoodz.familienzeit.widget.WidgetAufgaben.pflicht(daten, a, h, montag, w.zeilen.first().schluessel)
        assertEquals("m", p?.aufgabe?.id)
    }

    @Test fun countdownFuersWidget() {
        val d = Kalenderdaten(
            listOf(lena, papa),
            listOf(Termin("ostsee", "Urlaub Ostsee 🏖️", montag.plusDays(5), ende = montag.plusDays(9), countdown = true)),
        )
        val alle = de.gamingdoodz.familienzeit.widget.WidgetCountdown.alle(d, montag)
        // Lenas Geburtstag morgen zählt von selbst, dann der Urlaub
        assertEquals(listOf("g:lena", "ostsee"), alle.map { it.schluessel })
        assertEquals("Noch 5 Tage", alle[1].text)
        assertEquals("🏖️", alle[1].bild)
        assertEquals(listOf("ostsee"), de.gamingdoodz.familienzeit.widget.WidgetCountdown.fuerWidget(alle, "ostsee").map { it.schluessel })
        // Gewählter Countdown ist vorbei: alle zeigen
        assertEquals(2, de.gamingdoodz.familienzeit.widget.WidgetCountdown.fuerWidget(alle, "weg").size)
    }

    @Test fun countdownOhneMarkierteZeigtVonSelbstEtwas() {
        val ferien = listOf(de.gamingdoodz.familienzeit.daten.Ferien(montag.plusDays(20), montag.plusDays(30), "Osterferien"))
        val d = Kalenderdaten(
            listOf(lena.copy(geburtstag = null), papa),
            listOf(
                Termin("zahnarzt", "Zahnarzt", montag.plusDays(2), von = LocalTime.of(9, 0)),
                Termin("urlaub", "Urlaub", montag.plusDays(40), ende = montag.plusDays(45)),
                Termin("mila", "Geburtstag Mila", montag.plusDays(12), wiederholung = Wiederholung.JAEHRLICH),
            ),
            besondere = de.gamingdoodz.familienzeit.daten.BesondereTage(null, feiertage = false, ferien = ferien),
        )
        // Nichts markiert: Mila, Ferien und Urlaub von selbst, der nächste zuerst, alle als automatisch erkennbar
        val auto = WidgetCountdown.fuerWidget(d, montag, geburtstage = true, gewaehlt = null)
        assertEquals(listOf("mila", "fe:Osterferien", "urlaub"), auto.map { it.schluessel })
        assertTrue(auto.all { it.automatisch })
        assertEquals(CountdownQuelle.GEBURTSTAG, auto[0].quelle)
        assertEquals("Mila hat Geburtstag", auto[0].titel)
        // Ein normaler Termin lässt sich wählen und bleibt dann stehen
        val zahnarzt = WidgetCountdown.fuerWidget(d, montag, geburtstage = true, gewaehlt = "zahnarzt")
        assertEquals(listOf("zahnarzt"), zahnarzt.map { it.schluessel })
        assertFalse(zahnarzt[0].automatisch)
        assertEquals("Noch 2 Tage", zahnarzt[0].text)
        // In der Auswahl steht alles
        val wahl = WidgetCountdown.auswahl(d, montag).map { it.schluessel }
        assertTrue(wahl.containsAll(listOf("mila", "fe:Osterferien", "urlaub", "zahnarzt")))
        // Ohne besondere Tage: der nächste Termin
        val nurTermin = Kalenderdaten(listOf(papa), listOf(Termin("zahnarzt", "Zahnarzt", montag.plusDays(2), von = LocalTime.of(9, 0))))
        assertEquals(listOf("zahnarzt"), WidgetCountdown.fuerWidget(nurTermin, montag, true, null).map { it.schluessel })
        assertEquals(CountdownQuelle.TERMIN, WidgetCountdown.fuerWidget(nurTermin, montag, true, null)[0].quelle)
        // Feiertage zählen mit (Weihnachten)
        val dez = LocalDate.of(2026, 12, 17)
        val mitFeiertagen = Kalenderdaten(emptyList(), emptyList(), besondere = de.gamingdoodz.familienzeit.daten.BesondereTage(null, true, emptyList()))
        val f = WidgetCountdown.fuerWidget(mitFeiertagen, dez, true, null).first()
        assertEquals("ft:1. Weihnachtstag", f.schluessel)
        assertEquals(8, f.tage)
        // Gar nichts: leer
        assertTrue(WidgetCountdown.fuerWidget(Kalenderdaten.LEER, montag, true, null).isEmpty())
    }

    @Test fun planerSpalten() {
        val p = de.gamingdoodz.familienzeit.widget.WidgetPlaner.erstellen(daten, montag.atTime(10, 0), darfSchreiben = true)
        // "Alle" für Termine ohne Person (Urlaub, Anruf Oma), dann die Personen
        assertEquals(listOf("Alle", "Lena", "Papa"), p.spalten.map { it.name })
        assertEquals(7, p.zellen.size)
        assertEquals(listOf("Urlaub", "Anruf Oma"), p.zellen[0][0].map { it.titel })
        assertEquals(listOf("Kita"), p.zellen[0][1].map { it.titel })
        // Papas Frühstück ist um 10 Uhr schon vorbei
        assertEquals(listOf("Kita"), p.zellen[0][2].map { it.titel })
        assertTrue(p.zellen[1][1].any { it.titel == "Turnen" })
    }
}
