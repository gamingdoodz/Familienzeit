package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.FremdeZeit
import de.gamingdoodz.familienzeit.daten.FremderTermin
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Übernommene Geburtstage („Geburtstag von Mila Geburtstag 1992“) werden echte Geburtstage. */
class GeburtstageTest {
    private val heute = LocalDate.of(2026, 12, 17)
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun erkannt(titel: String, notiz: String? = null) = Geburtstage.erkennen(titel, notiz, heute)

    @Test fun erkenntNameUndJahr() {
        assertEquals(Geburtstage.Treffer("Mila", 1992), erkannt("Geburtstag von Mila Geburtstag 1992"))
        assertEquals(Geburtstage.Treffer("Christoph Wolski", 1990), erkannt("Geburtstag von Christoph Wolski Geburtstag 1990"))
        assertEquals(Geburtstage.Treffer("Mila", null), erkannt("Geburtstag von Mila"))
        assertEquals(Geburtstage.Treffer("Oma", null), erkannt("Oma Geburtstag"))
        assertEquals(Geburtstage.Treffer("Tante Inge", 1958), erkannt("🎂 Tante Inge (1958)"))
        assertEquals(Geburtstage.Treffer("Mila", null), erkannt("Mila's Birthday"))
        assertEquals(Geburtstage.Treffer("Mila", null), erkannt("Mila hat Geburtstag"))
        assertEquals(Geburtstage.Treffer("Opa", 1946), erkannt("Opa wird 80"))
        assertEquals(Geburtstage.Treffer("Ben", 2019), erkannt("Geburtstag Ben", "Geboren 2019"))
        assertEquals(Geburtstage.Treffer("Ben", 2019), erkannt("Geb. Ben", "Jg. 2019"))
        // Jahr ohne Hinweis in der Notiz zählt nicht
        assertEquals(Geburtstage.Treffer("Ben", null), erkannt("Geburtstag Ben", "Seit 2015 in Hamburg"))
    }

    @Test fun keineGeburtstage() {
        assertNull(erkannt("Zahnarzt"))
        assertNull(erkannt("Kindergeburtstag"))
        assertNull(erkannt("Geburtstagsfeier Lena"))
        assertNull(erkannt("Geburtstag bei Oma"))
        assertNull(erkannt("Geschenk für Mila Geburtstag kaufen"))
        assertNull(erkannt("Geburtstag"))
        // mit Uhrzeit: eine Feier, kein Geburtstag
        val feier = Termin("f", "Geburtstag Mila", heute, von = LocalTime.of(15, 0))
        assertNull(Geburtstage.erkennen(feier))
    }

    @Test fun anzeigeMitTorteUndAlter() {
        val mila = Termin("m", "Geburtstag von Mila Geburtstag 1992", LocalDate.of(2026, 12, 30))
        val v = Kalenderdaten(emptyList(), listOf(mila)).am(LocalDate.of(2026, 12, 30)).single()
        assertEquals("Mila wird 34", v.titel)
        assertEquals("Mila", v.geburtstagName)
        assertEquals(34, v.alter)
        assertTrue(v.istGeburtstag)
        // gespeichert bleibt alles, wie es war (Bearbeiten nimmt den echten Termin)
        assertEquals("Geburtstag von Mila Geburtstag 1992", Kalenderdaten(emptyList(), listOf(mila)).amRoh(mila.beginn).single().titel)

        val ohneJahr = Termin("o", "Geburtstag Oma", heute, wiederholung = Wiederholung.JAEHRLICH)
        val o = Kalenderdaten(emptyList(), listOf(ohneJahr)).am(heute.plusYears(1)).single()
        assertEquals("Oma hat Geburtstag", o.titel)
        assertNull(o.alter)
    }

    @Test fun vorhandeneWerdenJaehrlich() {
        val a = Termin("a", "Geburtstag von Mila Geburtstag 1992", LocalDate.of(2026, 12, 30))
        val b = Termin("b", "Geburtstag von Mila Geburtstag 1992", LocalDate.of(2027, 12, 30))
        val anderes = Termin("z", "Zahnarzt", heute)
        val o = Geburtstage.ordnen(listOf(b, anderes, a), emptyList(), heute)
        val m = o.behalten.single()
        assertEquals("a", m.id)
        assertEquals("Geburtstag Mila", m.titel)
        assertEquals(Wiederholung.JAEHRLICH, m.wiederholung)
        assertEquals("Geboren 1992", m.notiz)
        assertEquals(listOf("b"), o.doppelt.map { it.id })
        // sauber: nichts mehr zu tun, und die Anzeige stimmt in jedem Jahr
        val nochmal = Geburtstage.ordnen(listOf(m, anderes), emptyList(), heute)
        assertTrue(nochmal.behalten.isEmpty() && nochmal.doppelt.isEmpty())
        assertEquals("Mila wird 40", Kalenderdaten(emptyList(), listOf(m)).am(LocalDate.of(2032, 12, 30)).single().titel)
    }

    @Test fun geburtstagEinerPersonIstDoppelt() {
        val lena = Person("lena", "Lena", 1, geburtstag = LocalDate.of(2020, 3, 4))
        val t = Termin("t", "Geburtstag Lena", LocalDate.of(2027, 3, 4))
        val o = Geburtstage.ordnen(listOf(t), listOf(lena), heute)
        assertTrue(o.behalten.isEmpty())
        assertEquals(listOf("t"), o.doppelt.map { it.id })
    }

    @Test fun uebernahmeMachtSaubereGeburtstage() {
        fun ganztags(titel: String, tag: LocalDate, regel: String? = null, notiz: String? = null) =
            FremderTermin(titel = titel, start = FremdeZeit(tag), ende = FremdeZeit(tag.plusDays(1)), regel = regel, notiz = notiz)
        val fremde = listOf(
            ganztags("Geburtstag von Mila", LocalDate.of(2026, 12, 30), notiz = "Geburtstag 1992"),
            ganztags("Geburtstag von Mila", LocalDate.of(2027, 12, 30), notiz = "Geburtstag 1992"),
            // Kontakte-Kalender: jährliche Serie ab dem Geburtsjahr
            ganztags("Christoph Wolski", LocalDate.of(1990, 1, 3), regel = "FREQ=YEARLY").copy(titel = "Geburtstag Christoph Wolski"),
            ganztags("Elternabend", LocalDate.of(2027, 1, 12)),
        )
        val e = Uebernahme.umwandeln(fremde, Kalenderdaten(emptyList(), emptyList()), heute = heute, zone = berlin)
        val titel = e.termine.map { it.titel }.sorted()
        assertEquals(listOf("Elternabend", "Geburtstag Christoph Wolski", "Geburtstag Mila"), titel)
        val mila = e.termine.single { it.titel == "Geburtstag Mila" }
        assertEquals(Wiederholung.JAEHRLICH, mila.wiederholung)
        assertEquals(LocalDate.of(2026, 12, 30), mila.beginn)
        val christoph = e.termine.single { it.titel == "Geburtstag Christoph Wolski" }
        assertEquals("Geboren 1990", christoph.notiz)
        assertEquals(1, e.doppelt)

        // Schon übernommen: beim zweiten Mal nichts doppelt
        val schon = Kalenderdaten(emptyList(), e.termine.mapIndexed { i, t -> t.copy(id = "t$i") })
        val nochmal = Uebernahme.umwandeln(fremde, schon, heute = heute, zone = berlin)
        assertFalse(nochmal.termine.any { it.titel.startsWith("Geburtstag") })
    }

    @Test fun vorschauMitNaechstemGeburtstag() {
        fun ganztags(titel: String, tag: LocalDate, regel: String? = null) =
            FremderTermin(titel = titel, start = FremdeZeit(tag), ende = FremdeZeit(tag.plusDays(1)), regel = regel)
        // Handy-Kalender „Geburtstage“: Serien ab dem Geburtsjahr
        val fremde = listOf(
            ganztags("Geburtstag Christa Jaensch", LocalDate.of(1959, 8, 1), "FREQ=YEARLY"),
            ganztags("Geburtstag Daniela Gipp", LocalDate.of(1988, 4, 16), "FREQ=YEARLY"),
            ganztags("Elternabend", LocalDate.of(2027, 1, 12)),
        )
        val e = Uebernahme.umwandeln(fremde, Kalenderdaten(emptyList(), emptyList()), heute = heute, zone = berlin)
        val v = Uebernahme.vorschau(e.termine, heute)
        assertEquals(listOf("Elternabend", "Daniela Gipp wird 39", "Christa Jaensch wird 68"), v.map { it.titel })
        assertEquals(listOf(LocalDate.of(2027, 1, 12), LocalDate.of(2027, 4, 16), LocalDate.of(2027, 8, 1)), v.map { it.beginn })
        assertTrue(v.drop(1).all { it.istGeburtstag })
    }

    // ---------------- Bearbeiten: alle Jahre ab dem Geburtsjahr ----------------

    private val oma = Termin("o", "Geburtstag Oma", LocalDate.of(1958, 3, 12), wiederholung = Wiederholung.JAEHRLICH, notiz = "Geboren 1958")

    @Test fun nurGeburtstageGeltenFuerAlleJahre() {
        assertTrue(Geburtstage.alleJahre(oma))
        assertTrue(Geburtstage.alleJahre(oma.copy(von = LocalTime.of(10, 0), bis = LocalTime.of(11, 0))))
        assertFalse(Geburtstage.alleJahre(oma.copy(wiederholung = null)))
        assertFalse(Geburtstage.alleJahre(oma.copy(titel = "Hochzeitstag")))
        assertFalse(Geburtstage.alleJahre(oma.copy(titel = "Geburtstagsfeier Oma")))
    }

    @Test fun andererTagGiltAuchFuerVergangeneJahre() {
        val neu = Geburtstage.reiheGeaendert(oma, oma.copy(beginn = LocalDate.of(1958, 3, 14), ende = LocalDate.of(1958, 3, 14)))
        val d = Kalenderdaten(emptyList(), listOf(neu))
        for (jahr in listOf(1959, 2020, 2026, 2027)) {
            assertTrue(d.am(LocalDate.of(jahr, 3, 12)).isEmpty())
            assertEquals("Oma wird ${jahr - 1958}", d.am(LocalDate.of(jahr, 3, 14)).single().titel)
        }
        // bleibt so: das Aufräumen ändert nichts mehr daran
        assertTrue(Geburtstage.ordnen(listOf(neu), emptyList(), heute).behalten.isEmpty())
    }

    @Test fun andersGeburtsjahrAendertDasAlter() {
        fun ab(vorher: Termin, jahr: Int, notiz: String? = vorher.notiz): String? {
            val tag = vorher.beginn.withYear(jahr)
            return Geburtstage.reiheGeaendert(vorher, vorher.copy(beginn = tag, ende = tag, notiz = notiz)).notiz
        }
        assertEquals("Geboren 1956", ab(oma, 1956))
        assertEquals("Geboren 1960", ab(oma, 1960))
        // Selbst geänderte Notiz bleibt
        assertEquals("Geboren 1957", ab(oma, 1956, "Geboren 1957"))
        // Erst später eingetragen: Geburtsjahr in der Notiz stimmt weiter
        val spaeter = oma.copy(beginn = LocalDate.of(2026, 3, 12), ende = LocalDate.of(2026, 3, 12))
        assertEquals("Geboren 1958", ab(spaeter, 1958))
        assertEquals("Geboren 1958", ab(spaeter, 2025))
        assertEquals("Geboren 1956", ab(spaeter, 1956))
    }

    @Test fun ausgelasseneJahreBleibenAusgelassen() {
        val mitLuecke = oma.copy(ausgelassen = setOf(LocalDate.of(2025, 3, 12)))
        val neu = Geburtstage.reiheGeaendert(mitLuecke, mitLuecke.copy(beginn = LocalDate.of(1958, 3, 14), ende = LocalDate.of(1958, 3, 14)))
        assertNull(neu.vorkommenAm(LocalDate.of(2025, 3, 14)))
        assertTrue(neu.vorkommenAm(LocalDate.of(2026, 3, 14)) != null)
    }

    @Test fun naechstesMalAbHeute() {
        assertEquals(LocalDate.of(2027, 3, 12), Entwurf.naechstesMal(oma, heute).beginn)
        assertEquals(heute, Entwurf.naechstesMal(oma.copy(beginn = heute.withYear(1958), ende = heute.withYear(1958)), heute).beginn)
        val kommt = oma.copy(beginn = heute.plusDays(3), ende = heute.plusDays(3))
        assertEquals(kommt, Entwurf.naechstesMal(kommt, heute))
        val einmal = oma.copy(wiederholung = null)
        assertEquals(einmal, Entwurf.naechstesMal(einmal, heute))
    }

    @Test fun alleJederEinmalMitDemNaechstenTag() {
        val lena = Person("lena", "Lena", 1, geburtstag = LocalDate.of(2020, 3, 4))
        val ohne = Person("max", "Max", 2)
        fun g(id: String, titel: String, tag: LocalDate, notiz: String? = null, w: Wiederholung? = Wiederholung.JAEHRLICH) =
            Termin(id, titel, tag, notiz = notiz, wiederholung = w)
        val daten = Kalenderdaten(
            listOf(lena, ohne),
            listOf(
                g("opa", "Geburtstag Opa", LocalDate.of(1946, 12, 16), "Geboren 1946"),
                g("heute", "Geburtstag Ben", LocalDate.of(2019, 12, 17), "Geboren 2019"),
                // einmalig und schon vorbei: kommt nächstes Jahr wieder, mit richtigem Alter
                g("inge", "Tante Inge wird 68", LocalDate.of(2026, 6, 1), w = null),
                // Person der Familie und doppelt eingetragen
                g("lena2", "Geburtstag Lena", LocalDate.of(2027, 3, 4), w = null),
                g("mila1", "Geburtstag Mila", LocalDate.of(2026, 12, 30), w = null),
                g("mila2", "Mila Geburtstag 1992", LocalDate.of(2027, 12, 30), w = null),
                // beendete Reihe und anderes
                g("alt", "Geburtstag Uropa", LocalDate.of(1920, 5, 5)).copy(wiederholenBis = LocalDate.of(2020, 5, 5)),
                g("z", "Zahnarzt", heute, w = null),
                g("weg", "Geburtstag Weg", heute).copy(geloeschtAm = java.time.Instant.EPOCH),
            ),
        )
        assertEquals(
            listOf("Ben wird 7" to heute, "Mila wird 34" to LocalDate.of(2026, 12, 30), "Lena wird 7" to LocalDate.of(2027, 3, 4), "Tante Inge wird 69" to LocalDate.of(2027, 6, 1),
                "Opa wird 81" to LocalDate.of(2027, 12, 16)),
            Geburtstage.alle(daten, heute).map { it.titel to it.beginn },
        )
    }

    @Test fun alleMitSchalttagUndAusgelassenemJahr() {
        val t = Termin("s", "Geburtstag Eva", LocalDate.of(2000, 2, 29), wiederholung = Wiederholung.JAEHRLICH, notiz = "Geboren 2000")
        assertEquals(LocalDate.of(2027, 2, 28), Geburtstage.alle(Kalenderdaten(emptyList(), listOf(t)), heute).single().beginn)
        val aus = t.copy(ausgelassen = setOf(LocalDate.of(2027, 2, 28)))
        assertEquals(LocalDate.of(2028, 2, 29), Geburtstage.alle(Kalenderdaten(emptyList(), listOf(aus)), heute).single().beginn)
    }

    @Test fun beginnDerReiheIstNichtImmerDasGeburtsjahr() {
        fun reihe(jahr: Int, notiz: String? = null) =
            Termin("o", "Geburtstag Opa", LocalDate.of(jahr, 4, 16), notiz = notiz, wiederholung = Wiederholung.JAEHRLICH)
        fun titel(t: Termin) = Geburtstage.alle(Kalenderdaten(emptyList(), listOf(t)), heute).single().titel
        // 2024 eingetragen: kein erfundenes Alter; lange vor den Handy-Kalendern: Geburtsjahr
        assertTrue(Geburtstage.ordnen(listOf(reihe(2024)), emptyList(), heute).behalten.isEmpty())
        assertEquals("Opa wird 80", titel(Geburtstage.ordnen(listOf(reihe(1947)), emptyList(), heute).behalten.single()))

        // Von früheren Fassungen falsch gespeichert: gilt beim Lesen nicht mehr, wird aber auch nicht umgeschrieben
        fun gelesen(t: Termin) = Umwandlung.termin(Umwandlung.felder(t.copy(notiz = null)).put("id", "o").put("note", t.notiz))!!
        val alt = gelesen(reihe(2024, "Geboren 2024\nmag Kuchen"))
        assertEquals("mag Kuchen", alt.notiz)
        assertEquals("Opa hat Geburtstag", titel(alt))
        assertTrue(Geburtstage.ordnen(listOf(alt), emptyList(), heute).behalten.isEmpty())
        // Sicher richtig: anderes Jahr als der Beginn oder ein alter Beginn
        assertEquals("Opa wird 80", titel(gelesen(reihe(2024, "Geboren 1947"))))
        assertEquals("Opa wird 80", titel(gelesen(reihe(1947, "Geboren 1947"))))
        // Selbst eingetragenes Kleinkind behält sein Alter, auch nach dem Speichern
        val kind = Geburtstage.eingetragen(reihe(2024).copy(titel = "Mia"), heute)
        val wieder = Umwandlung.termin(Umwandlung.felder(kind).put("id", "o"))!!
        assertEquals("Geburtsjahr 2024", wieder.notiz)
        assertEquals("Mia wird 3", titel(wieder))
        assertTrue(Geburtstage.ordnen(listOf(wieder), emptyList(), heute).behalten.isEmpty())
    }

    @Test fun geburtsjahrImEigenenFeld() {
        assertEquals("Geburtsjahr 1950\nmag Kuchen", Geburtstage.mitJahr("mag Kuchen", "1950", heute))
        assertEquals("mag Kuchen", Geburtstage.mitJahr("mag Kuchen", "195", heute))
        assertEquals("mag Kuchen", Geburtstage.mitJahr("mag Kuchen", "2050", heute))
        assertEquals("mag Kuchen ", Geburtstage.ohneJahr("Geboren 1950\nmag Kuchen "))
        assertEquals("", Geburtstage.ohneJahr("Geburtsjahr 1950"))
        assertEquals(1950, Geburtstage.jahrIn("Geburtsjahr 1950"))
        assertNull(Geburtstage.jahrIn(null))
    }

    @Test fun gluckwunschIstKeinName() {
        assertEquals(Geburtstage.Treffer("Mila", 1990), erkannt("Herzlichen Glückwunsch zum Geburtstag Mila 1990"))
        // Ohne Namen bleibt der Eintrag zu finden
        assertEquals(Geburtstage.Treffer("Herzlichen Glückwunsch", 1990), erkannt("Geburtstag Herzlichen Glückwunsch", "Geboren 1990"))
    }

    @Test fun neuEingetragenerGeburtstag() {
        val t = Termin("", "Oma", LocalDate.of(1958, 3, 12), wiederholung = Wiederholung.JAEHRLICH)
        val oma = Geburtstage.eingetragen(t, heute)
        assertEquals("Geburtstag Oma", oma.titel)
        assertEquals("Geboren 1958", oma.notiz)
        assertEquals("Oma wird 69", Geburtstage.alle(Kalenderdaten(emptyList(), listOf(oma)), heute).single().titel)
        // Ohne Geburtsjahr (nächster Geburtstag gewählt): kein Alter; schon mit „Geburtstag“ getippt: nicht doppelt
        val ohne = Geburtstage.eingetragen(t.copy(titel = "Geburtstag Oma", beginn = LocalDate.of(2027, 3, 12)), heute)
        assertEquals("Geburtstag Oma", ohne.titel)
        assertNull(ohne.notiz)
    }
}
