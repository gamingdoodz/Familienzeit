package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.FundArt
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Listendaten
import de.gamingdoodz.familienzeit.daten.Listensuche
import de.gamingdoodz.familienzeit.daten.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ListensucheTest {
    private val heute = LocalDate.of(2026, 12, 23) // Mittwoch
    private val personen = listOf(Person("lena", "Lena", 3), Person("max", "Max", 1))
    private val listen = Listendaten(
        aufgaben = listOf(
            Aufgabe("a1", "Müll rausbringen", listOf("max"), heute.minusDays(2)),
            Aufgabe("a2", "Zimmer aufräumen", listOf("lena", "max"), null, AufgabenTakt.TAEGLICH),
            Aufgabe("a3", "Müllbeutel sortieren"),
        ),
        haken = listOf(Haken("h1", "a2", "lena", heute), Haken("h2", "a1", "max", heute)),
        gerichte = (1L..15L).map { Gericht("alt$it", heute.minusDays(it), titel = "Nudelauflauf") } +
            Gericht("g1", heute.plusDays(2), titel = "Lasagne", zutaten = "500 g Hackfleisch, Milch, Käse") +
            Gericht("g2", heute, titel = "Nudelsuppe"),
        einkauf = listOf(
            Artikel("e1", "Milch", "2 l"),
            Artikel("e2", "Hafermilch", erledigt = true),
            Artikel("e3", "Brötchen"),
        ),
    )

    private fun suche(frage: String, wer: Set<String> = emptySet(), l: Listendaten = listen) = Listensuche.suchen(l, personen, frage, wer, heute)

    @Test fun leerFindetNichts() = assertTrue(suche("  ").isEmpty())

    @Test fun ueberAlleListen() {
        val t = suche("milch")
        assertEquals(listOf("e1", "e2", "g1"), t.map { it.id })
        assertEquals(listOf("2 l", "Im Wagen", "Fr 25.12. · Abend"), t.map { it.zusatz })
        assertEquals(listOf(false, true, false), t.map { it.vorbei })
        // Bei der Lasagne steht es in den Zutaten, die sieht man dann
        assertTrue("Milch" in t.last().ausschnitt!!.text)
    }

    @Test fun umlauteEgalUndErledigteZuletzt() {
        val t = suche("mull")
        assertEquals(listOf("a3", "a1"), t.map { it.id })
        assertEquals(listOf("Ohne Datum", "Erledigt"), t.map { it.zusatz })
        assertEquals("e3", suche("broetchen").single().id)
    }

    @Test fun aufgabeErstFertigWennAlleFertig() {
        val t = suche("zimmer").single()
        assertEquals("Jeden Tag", t.zusatz)
        assertEquals(false, t.vorbei)
    }

    @Test fun personenNurAufgaben() {
        assertEquals(listOf("a2"), suche("", setOf("lena")).map { it.id })
        assertEquals(listOf("a2"), suche("lena").map { it.id })
        assertTrue(suche("milch", setOf("lena")).isEmpty())
    }

    @Test fun gerichteKommendeZuerstFruehereBegrenzt() {
        val t = suche("nudel")
        assertEquals("g2", t.first().id)
        assertEquals("Heute · Abend", t.first().zusatz)
        assertEquals("alt1", t[1].id)
        assertEquals(1 + Listensuche.MAX_FRUEHER, t.size)
        assertNull(t.first().ausschnitt)
    }

    @Test fun ausgeschalteteListeWirdNichtDurchsucht() {
        assertEquals(listOf("g1"), suche("milch", l = listen.copy(arten = setOf(FundArt.GERICHT))).map { it.id })
    }
}
