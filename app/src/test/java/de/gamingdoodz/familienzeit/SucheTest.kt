package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Fundstelle
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Suche
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class SucheTest {
    private val heute = LocalDate.of(2026, 12, 14) // Montag

    private val personen = listOf(
        Person("lena", "Lena", 3, geburtstag = LocalDate.of(2020, 12, 20)),
        Person("max", "Max", 1),
        Person("oma", "Oma Müller", 5),
    )

    private val termine = listOf(
        Termin("1", "Kinderturnen", heute.plusDays(1), von = LocalTime.of(15, 0), personen = listOf("lena"), ort = "Turnhalle Lindenschule"),
        Termin("2", "Zahnarzt", heute.minusDays(10), von = LocalTime.of(9, 0), personen = listOf("max"), notiz = "Bonusheft und Versichertenkarte mitnehmen"),
        Termin("3", "Kaffee", heute.plusDays(3), personen = listOf("oma"), ort = "Café Schöne Aussicht"),
        Termin("4", "Fußball", heute.minusDays(30), von = LocalTime.of(16, 30), personen = listOf("max"), wiederholung = Wiederholung.WOECHENTLICH, holtAb = "oma"),
        Termin("5", "Gelöscht", heute, geloeschtAm = Instant.now()),
        Termin("6", "Schwimmen", heute.minusDays(100), wiederholung = Wiederholung.WOECHENTLICH, wiederholenBis = heute.minusDays(20)),
    )

    private val daten = Kalenderdaten(personen, termine)

    private fun titel(frage: String, auswahl: Set<String> = emptySet()) =
        Suche.suchen(daten, frage, auswahl, heute).let { e -> (e.kommend + e.vorbei).map { it.termin.titel } }

    @Test fun leereFrageFindetNichts() {
        assertTrue(Suche.suchen(daten, "   ", heute = heute).leer)
    }

    @Test fun teilVomWortUndGrossKlein() {
        assertEquals(listOf("Kinderturnen"), titel("TURN"))
    }

    /** Was mit dem Suchwort beginnt, steht vor dem, wo es nur mitten im Wort steckt. */
    @Test fun wortanfangZuerst() {
        val d = Kalenderdaten(personen, listOf(Termin("a", "Tomaten pflanzen", heute), Termin("b", "Essen bei Oma", heute.plusDays(5))))
        assertEquals(listOf("Essen bei Oma", "Tomaten pflanzen"), Suche.suchen(d, "oma", heute = heute).kommend.map { it.termin.titel })
        assertEquals(listOf(true, false), Suche.suchen(d, "oma", heute = heute).kommend.map { it.amAnfang })
    }

    @Test fun umlauteUndAkzenteEgal() {
        assertEquals(listOf("Kaffee"), titel("cafe"))
        assertEquals(listOf("Kaffee"), titel("schoene"))
        assertTrue("Fußball" in titel("fussball"))
        // Personen über den Namen, auch ohne Umlaut
        assertTrue("Kaffee" in titel("muller"))
    }

    @Test fun ortNotizUndAbholen() {
        assertEquals(listOf("Kinderturnen"), titel("lindenschule"))
        val zahnarzt = Suche.suchen(daten, "bonusheft", heute = heute).vorbei.single()
        assertEquals(Fundstelle.NOTIZ, zahnarzt.ausschnitt?.first)
        val fussball = Suche.suchen(daten, "oma fußball", heute = heute).kommend.single()
        assertEquals(Fundstelle.HOLT, fussball.ausschnitt?.first)
    }

    @Test fun alleWoerterMuessenPassen() {
        assertEquals(listOf("Zahnarzt"), titel("max zahn"))
        assertTrue(titel("max kaffee").isEmpty())
    }

    @Test fun papierkorbWirdNichtGefunden() {
        assertTrue(titel("gelöscht").isEmpty())
    }

    @Test fun personenFilter() {
        assertEquals(setOf("Zahnarzt", "Fußball"), titel("", setOf("max")).toSet())
        // Lena: Turnen und ihr Geburtstag
        assertEquals(listOf("Kinderturnen", "Lena wird 6"), titel("", setOf("lena")))
    }

    @Test fun serieZeigtNaechstesMal() {
        val t = Suche.suchen(daten, "fußball", heute = heute).kommend.single()
        assertEquals(heute.plusDays(5), t.tag) // Samstag: 30 Tage zurück war ein Samstag
        assertEquals(t.tag, t.termin.beginn)
    }

    @Test fun beendeteSerieZeigtLetztesMal() {
        val t = Suche.suchen(daten, "schwimmen", heute = heute).vorbei.single()
        assertTrue(!t.tag.isAfter(heute.minusDays(20)))
        assertTrue(t.tag.isAfter(heute.minusDays(28)))
    }

    @Test fun reihenfolge() {
        val e = Suche.suchen(daten, "", setOf("max", "lena", "oma"), heute)
        assertEquals(e.kommend.map { it.tag }, e.kommend.map { it.tag }.sorted())
        assertEquals(e.vorbei.map { it.tag }, e.vorbei.map { it.tag }.sortedDescending())
    }

    @Test fun markierungImOriginal() {
        val m = Suche.markieren("Café Schöne Aussicht", Suche.woerter("schoene cafe"))
        assertEquals(listOf("Café", "Schöne"), m.stellen.map { m.text.substring(it.first, it.last + 1) })
        val n = Suche.markieren("Fußball", Suche.woerter("fussb"))
        assertEquals("Fußb", n.text.substring(n.stellen[0].first, n.stellen[0].last + 1))
    }

    @Test fun langeNotizWirdUmDenFundGekuerzt() {
        val lang = "Bitte unbedingt daran denken: " + "bla ".repeat(40) + "Turnbeutel mit Hallenschuhen einpacken"
        val m = Suche.kuerzen(Suche.markieren(lang, Suche.woerter("turnbeutel")))
        assertTrue(m.text.startsWith("…"))
        assertEquals("Turnbeutel", m.text.substring(m.stellen[0].first, m.stellen[0].last + 1))
        assertNotNull(m.stellen.firstOrNull())
    }

    @Test fun keinGeburtstagOhneDatum() {
        assertNull(Suche.suchen(daten, "max geburtstag", heute = heute).kommend.firstOrNull { it.termin.geburtstagVon != null })
    }
}
