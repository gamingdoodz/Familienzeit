package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.daten.Fototext.Art
import de.gamingdoodz.familienzeit.daten.Fototext.Zeile
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Termine aus Fotos: Terminkarten, Elternbriefe, Einladungen, Schul- und Müllkalender (Text wie von der Texterkennung). */
class FototextTest {
    private val heute = LocalDate.of(2026, 12, 16)
    private fun d(j: Int, m: Int, t: Int) = LocalDate.of(j, m, t)
    private fun u(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test fun arztTerminkarte() {
        val e = Fototext.lesen(
            """
            Kinderarztpraxis Dr. Sonnenschein
            Hauptstraße 12, 12345 Musterstadt
            Ihr nächster Termin:
            Di, 12.01.2027 um 10:15 Uhr
            Bitte bringen Sie die Versichertenkarte mit.
            """.trimIndent(),
            heute,
        )
        assertEquals(Art.EINZELN, e.art)
        val f = e.funde.single()
        assertEquals(d(2027, 1, 12), f.beginn)
        assertEquals(u(10, 15), f.von)
        assertEquals("Kinderarztpraxis Dr. Sonnenschein", f.titel)
        assertEquals("Hauptstraße 12, 12345 Musterstadt", f.ort)
    }

    @Test fun einladungMitLabeln() {
        val e = Fototext.lesen(
            """
            Einladung!
            Lena wird 6 und feiert
            Wann: Samstag, 23. Januar von 14 bis 17 Uhr
            Wo: Indoorspielplatz Kunterbunt
            Bitte gebt bis 15.1. Bescheid
            """.trimIndent(),
            heute,
        )
        // Zwei Daten → Liste wäre falsch; das zweite steht in einem Bitte-Satz
        val f = e.funde.first { it.beginn == d(2027, 1, 23) }
        assertEquals(u(14), f.von)
        assertEquals(u(17), f.bis)
    }

    @Test fun elternbriefEinzeln() {
        val e = Fototext.lesen(
            """
            Liebe Eltern,
            herzliche Einladung zum Elternabend der Klasse 2b
            am Donnerstag, 14. Januar 2027, um 19.30 Uhr
            Ort: Raum 104
            Mit freundlichen Grüßen
            """.trimIndent(),
            heute,
        )
        assertEquals(Art.EINZELN, e.art)
        val f = e.funde.single()
        assertEquals(d(2027, 1, 14), f.beginn)
        assertEquals(u(19, 30), f.von)
        assertEquals("Raum 104", f.ort)
        assertTrue(f.titel, f.titel.contains("Elternabend"))
    }

    @Test fun schulkalenderListe() {
        val e = Fototext.lesen(
            """
            Termine Schuljahr 2026/27
            Mo 11.01. Unterrichtsbeginn nach den Ferien
            Do 14.01. 19:30 Elternabend Klasse 2
            29.01. Zeugnisausgabe, Unterrichtsende 11:15 Uhr
            02.02.-06.02. Winterferien
            12.09. Sommerfest
            """.trimIndent(),
            heute,
        )
        assertEquals(Art.LISTE, e.art)
        assertEquals(5, e.funde.size)
        val eltern = e.funde.first { it.titel.startsWith("Elternabend") }
        assertEquals(d(2027, 1, 14), eltern.beginn)
        assertEquals(u(19, 30), eltern.von)
        val ferien = e.funde.first { it.titel == "Winterferien" }
        assertEquals(d(2027, 2, 2), ferien.beginn)
        assertEquals(d(2027, 2, 6), ferien.ende)
        assertNull(ferien.von)
        // September gehört im Schuljahr 2026/27 zu 2026
        assertEquals(d(2026, 9, 12), e.funde.first { it.titel == "Sommerfest" }.beginn)
        assertEquals("Unterrichtsbeginn nach den Ferien", e.funde.first { it.beginn == d(2027, 1, 11) }.titel)
    }

    @Test fun muellMehrereDatenInEinerZeile() {
        val e = Fototext.lesen(
            """
            Abfuhrtermine 2027
            Restmüll: 07.01., 21.01., 04.02.
            Biotonne: 14.01., 28.01.
            """.trimIndent(),
            heute,
        )
        assertEquals(Art.LISTE, e.art)
        assertEquals(3, e.funde.count { it.titel == "Restmüll" })
        assertEquals(2, e.funde.count { it.titel == "Biotonne" })
        assertEquals(d(2027, 1, 7), e.funde.first().beginn)
    }

    @Test fun ueberschriftAlsTitel() {
        val e = Fototext.lesen(
            """
            Gelber Sack
            Fr 08.01.2027
            Fr 22.01.2027
            """.trimIndent(),
            heute,
        )
        assertEquals(listOf("Gelber Sack", "Gelber Sack"), e.funde.map { it.titel })
    }

    @Test fun monatAlsUeberschrift() {
        val e = Fototext.lesen(
            """
            Januar 2027
            12. Elternabend 19 Uhr
            20. Schulfotograf
            Februar 2027
            3. Fasching
            """.trimIndent(),
            heute,
        )
        assertEquals(Art.LISTE, e.art)
        assertEquals(listOf(d(2027, 1, 12), d(2027, 1, 20), d(2027, 2, 3)), e.funde.map { it.beginn })
        assertEquals("Elternabend", e.funde[0].titel)
        assertEquals(u(19), e.funde[0].von)
    }

    @Test fun tabelleNebeneinander() {
        // Datum links, Titel rechts als eigene Blöcke derselben Höhe
        val zeilen = listOf(
            Zeile("Datum", 10, 0, 100, 30), Zeile("Veranstaltung", 200, 2, 500, 32),
            Zeile("15.03.2027", 10, 50, 120, 80), Zeile("Schwimmfest", 200, 52, 400, 82),
            Zeile("22.03.2027", 10, 100, 120, 130), Zeile("Osterbasteln 8:00 - 11:30", 200, 101, 450, 131),
        )
        val e = Fototext.lesen(zeilen, heute)
        assertEquals(Art.LISTE, e.art)
        assertEquals(listOf("Schwimmfest", "Osterbasteln"), e.funde.map { it.titel })
        assertEquals(u(8), e.funde[1].von)
        assertEquals(u(11, 30), e.funde[1].bis)
    }

    @Test fun groessteZeileIstTitel() {
        val zeilen = listOf(
            Zeile("Save the Date", 10, 0, 300, 20),
            Zeile("Opa Heinz 80", 10, 40, 600, 120),
            Zeile("Samstag 6. März 2027", 10, 140, 400, 170),
            Zeile("ab 15 Uhr", 10, 180, 200, 200),
        )
        val f = Fototext.lesen(zeilen, heute).funde.single()
        assertEquals("Opa Heinz 80", f.titel)
        assertEquals(d(2027, 3, 6), f.beginn)
        assertEquals(u(15), f.von)
    }

    @Test fun lesefehlerInZahlen() {
        val f = Fototext.lesen("Zahnarzt Kontrolle 1O.O2.2027 um O9:3O Uhr", heute).funde.single()
        assertEquals(d(2027, 2, 10), f.beginn)
        assertEquals(u(9, 30), f.von)
        assertEquals("Zahnarzt Kontrolle", f.titel)
    }

    @Test fun ohneJahrKommtDasNaechste() {
        // Heute 16.12.2026: der 10. Januar ist im neuen Jahr gemeint, der 20. Dezember noch dieses Jahr
        val e = Fototext.lesen("10.01. Turnen\n20.12. Weihnachtsfeier", heute)
        assertEquals(d(2027, 1, 10), e.funde.first { it.titel == "Turnen" }.beginn)
        assertEquals(d(2026, 12, 20), e.funde.first { it.titel == "Weihnachtsfeier" }.beginn)
    }

    @Test fun zeitraumMitWorten() {
        val f = Fototext.lesen("Skifreizeit vom 15. bis 19. Februar 2027", heute).funde.single()
        assertEquals(d(2027, 2, 15), f.beginn)
        assertEquals(d(2027, 2, 19), f.ende)
        assertEquals("Skifreizeit", f.titel)
    }

    @Test fun ferienUeberJahreswechsel() {
        val f = Fototext.lesen("Weihnachtsferien 23.12.2026 - 06.01.2027", heute).funde.single()
        assertEquals(d(2026, 12, 23), f.beginn)
        assertEquals(d(2027, 1, 6), f.ende)
    }

    @Test fun ohneDatumNichts() {
        val e = Fototext.lesen("Einkaufsliste\nMilch\nBrot", heute)
        assertEquals(Art.KEINE, e.art)
        assertTrue(e.funde.isEmpty())
    }

    @Test fun uhrzeitNichtAlsDatum() {
        val f = Fototext.lesen("Fußballtraining 18.01.2027 von 17.30 bis 19.00 Uhr", heute).funde.single()
        assertEquals(u(17, 30), f.von)
        assertEquals(u(19), f.bis)
        assertEquals("Fußballtraining", f.titel)
    }

    @Test fun isoUndKurzesJahr() {
        val e = Fototext.lesen("2027-03-01 Kita geschlossen\n02.03.27 Elterncafé", heute)
        assertEquals(listOf(d(2027, 3, 1), d(2027, 3, 2)), e.funde.map { it.beginn })
    }

    // ---------- Echte Ergebnisse der Texterkennung vom Emulator (FotoErkennung) ----------

    @Test fun muellUeberschriftDarueber() {
        val e = Fototext.lesen("Abfuhrkalender 2027\nRestmüll:\n07.01., 21.01., 04.02., 18.02.\nBiotonne:\n14.01., 28.01., 11.02.\nGelber Sack:\n08.01., 22.01., 05.02.\nPapier:\n19.01., 16.02.", heute)
        assertEquals(12, e.funde.size)
        assertEquals(4, e.funde.count { it.titel == "Restmüll" })
        assertEquals(3, e.funde.count { it.titel == "Biotonne" })
        assertEquals(3, e.funde.count { it.titel == "Gelber Sack" })
        assertEquals(2, e.funde.count { it.titel == "Papier" })
    }

    @Test fun handschriftLesefehler() {
        val e = Fototext.lesen("Termine Januar\nZahnarzt Cena 14.01. 15:30 lhr\nElternabend 21.1. un 1? hr\nOma Geburtstag 3.2.\nTurnen Ben Di 16 hr", heute)
        // „Turnen Ben Di 16 hr“ steht ohne Datum: nächster Dienstag (heute ist Mittwoch, 16.12.)
        assertEquals(listOf("Turnen Ben", "Zahnarzt Cena", "Elternabend", "Oma Geburtstag"), e.funde.map { it.titel })
        assertEquals(d(2026, 12, 22), e.funde[0].beginn)
        assertEquals(u(16), e.funde[0].von)
        assertEquals(u(15, 30), e.funde[1].von)
        val k = Fototext.lesen("Zahnrzł Lena 14.01. 15:50 Ukr  uhr\neternabend 21.1. wm 19 ubr", heute)
        assertEquals("Zahnrzł Lena", k.funde[0].titel)
        assertEquals(u(19), k.funde[1].von)
        assertEquals("eternabend", k.funde[1].titel)
    }

    // ---------- Wochentage ohne Datum (heute = Mittwoch, 16.12.2026) ----------

    @Test fun wochentagMitUhrzeitEinzeln() {
        val e = Fototext.lesen("Physiotherapie Müller\nNächster Termin:\nDi 16 Uhr\nBahnhofstraße 3", heute)
        assertEquals(Art.EINZELN, e.art)
        val f = e.funde.single()
        assertEquals(d(2026, 12, 22), f.beginn)
        assertEquals(u(16), f.von)
        assertEquals("Physiotherapie Müller", f.titel)
        assertEquals("Bahnhofstraße 3", f.ort)
        assertNull(f.wiederholung)
    }

    @Test fun wochentagInEinerZeile() {
        val f = Fototext.lesen("Zahnarzt Lena Do, 10:30", heute).funde.single()
        assertEquals(d(2026, 12, 17), f.beginn)
        assertEquals(u(10, 30), f.von)
        assertEquals("Zahnarzt Lena", f.titel)
        val g = Fototext.lesen("Dienstag Elternabend 19.30 Uhr", heute).funde.single()
        assertEquals(d(2026, 12, 22), g.beginn)
        assertEquals(u(19, 30), g.von)
        assertEquals("Elternabend", g.titel)
    }

    @Test fun heuteZaehltNaechsterNicht() {
        assertEquals(d(2026, 12, 16), Fototext.lesen("Mi 15 Uhr Kinderarzt", heute).funde.single().beginn)
        assertEquals(d(2026, 12, 23), Fototext.lesen("Nächsten Mittwoch 15 Uhr Kinderarzt", heute).funde.single().beginn)
        assertEquals("Kinderarzt", Fototext.lesen("Nächsten Mittwoch 15 Uhr Kinderarzt", heute).funde.single().titel)
    }

    @Test fun trainingsplanWoechentlich() {
        val e = Fototext.lesen("Trainingszeiten U9\nMo 17-18.30 Uhr Fußball\nMi und Fr 16 Uhr Schwimmen", heute)
        assertEquals(Art.LISTE, e.art)
        assertEquals(3, e.funde.size)
        assertTrue(e.funde.all { it.wiederholung == Wiederholung.WOECHENTLICH })
        val fussball = e.funde.single { it.titel == "Fußball" }
        assertEquals(d(2026, 12, 21), fussball.beginn)
        assertEquals(u(17), fussball.von)
        assertEquals(u(18, 30), fussball.bis)
        assertEquals(listOf(d(2026, 12, 16), d(2026, 12, 18)), e.funde.filter { it.titel == "Schwimmen" }.map { it.beginn })
    }

    @Test fun dienstagsUndAlleZweiWochen() {
        val a = Fototext.lesen("Turnen dienstags 16:00 Uhr", heute).funde.single()
        assertEquals(Wiederholung.WOECHENTLICH, a.wiederholung)
        assertEquals("Turnen", a.titel)
        assertEquals(d(2026, 12, 22), a.beginn)
        assertEquals(Wiederholung.WOECHENTLICH, Fototext.lesen("Jeden Sa 10 Uhr Schwimmkurs", heute).funde.single().wiederholung)
        val b = Fototext.lesen("Klavier alle 2 Wochen Do 15 Uhr", heute).funde.single()
        assertEquals(Wiederholung.ZWEIWOECHENTLICH, b.wiederholung)
        assertEquals("Klavier", b.titel)
    }

    @Test fun oeffnungszeitenNicht() {
        val e = Fototext.lesen("Praxis Dr. Klein\nSprechzeiten:\nMo-Fr 8-12 Uhr\nDi 15-18 Uhr\nIhr Termin: Do 9:15 Uhr", heute)
        val f = e.funde.single()
        assertEquals(d(2026, 12, 17), f.beginn)
        assertEquals(u(9, 15), f.von)
        assertEquals("Praxis Dr. Klein", f.titel)
        assertEquals(Art.KEINE, Fototext.lesen("Öffnungszeiten\nMo bis Fr 9-18 Uhr\nSa 9-13 Uhr", heute).art)
    }

    @Test fun kurzformAlsNormalesWort() {
        // „So“ und „so“ sind hier keine Sonntage
        assertEquals(Art.KEINE, Fototext.lesen("So kommt ihr um 15 Uhr hin", heute).art)
        assertEquals(Art.KEINE, Fototext.lesen("Bitte so gegen 16 Uhr abholen", heute).art)
        assertEquals(d(2026, 12, 20), Fototext.lesen("So 11 Uhr Brunch bei Oma", heute).funde.single().beginn)
    }

    @Test fun wochentagOhneUhrzeitNicht() {
        assertEquals(Art.KEINE, Fototext.lesen("Am Dienstag bringt bitte jeder etwas mit", heute).art)
    }
}
