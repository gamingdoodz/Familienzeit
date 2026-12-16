package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Haken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AufgabenTest {
    // Mittwoch
    private val heute = LocalDate.of(2026, 12, 16)

    @Test fun wannDran() {
        val taeglich = Aufgabe("t", "Zähne", takt = AufgabenTakt.TAEGLICH)
        assertTrue(Aufgaben.dranAm(taeglich, heute))
        val werktags = Aufgabe("w", "Ranzen", takt = AufgabenTakt.WERKTAGS)
        assertTrue(Aufgaben.dranAm(werktags, heute))
        assertFalse(Aufgaben.dranAm(werktags, LocalDate.of(2026, 12, 19)))
        val montags = Aufgabe("m", "Müll", tag = LocalDate.of(2026, 12, 14), takt = AufgabenTakt.WOECHENTLICH)
        assertFalse(Aufgaben.dranAm(montags, heute))
        assertTrue(Aufgaben.dranAm(montags, LocalDate.of(2026, 12, 21)))
        assertFalse(Aufgaben.dranAm(montags, LocalDate.of(2026, 12, 7)))
        assertEquals(LocalDate.of(2026, 12, 21), Aufgaben.naechsterTag(montags, heute))
        val ab = Aufgabe("a", "Gießen", tag = LocalDate.of(2026, 12, 20), takt = AufgabenTakt.TAEGLICH)
        assertFalse(Aufgaben.dranAm(ab, heute))
    }

    @Test fun abschnitte() {
        val a = listOf(
            Aufgabe("1", "Zimmer aufräumen", personen = listOf("lena", "max"), takt = AufgabenTakt.TAEGLICH, sterne = 2),
            Aufgabe("2", "Arzt anrufen", tag = LocalDate.of(2026, 12, 14)),
            Aufgabe("3", "Geschenk kaufen", tag = LocalDate.of(2026, 12, 18)),
            Aufgabe("4", "Keller", tag = null),
            Aufgabe("5", "Brief", tag = heute),
            Aufgabe("6", "Müll", tag = LocalDate.of(2026, 12, 14), takt = AufgabenTakt.WOECHENTLICH),
            Aufgabe("7", "Weit weg", tag = LocalDate.of(2027, 2, 1)),
        )
        val h = listOf(
            Haken("h1", "1", "lena", heute, 2),
            Haken("h2", "1", "lena", heute.minusDays(1), 2),
            Haken("h3", "5", null, heute),
        )
        val l = Aufgaben.liste(a, h, heute)
        assertEquals(listOf("2"), l.ueberfaellig.map { it.aufgabe.id })
        // Zimmer für Lena erledigt, für Max offen: Offene zuerst
        assertEquals(listOf("1_max", "1_lena"), l.heute.map { it.aufgabe.id + "_" + it.person })
        assertTrue(l.heute.last().istErledigt)
        assertEquals(listOf("3", "6"), l.bald.map { it.aufgabe.id })
        assertEquals(LocalDate.of(2026, 12, 21), l.bald.last().tag)
        assertEquals(listOf("4", "7"), l.irgendwann.map { it.aufgabe.id })
        assertEquals(listOf("5"), l.erledigt.map { it.aufgabe.id })
        // Überfällig + offen heute
        assertEquals(2, l.offenHeute)
    }

    @Test fun nurEinePerson() {
        val a = listOf(
            Aufgabe("1", "Zimmer", personen = listOf("lena", "max"), takt = AufgabenTakt.TAEGLICH),
            Aufgabe("2", "Tisch decken", takt = AufgabenTakt.TAEGLICH),
            Aufgabe("3", "Hund", personen = listOf("weg"), takt = AufgabenTakt.TAEGLICH),
        )
        val l = Aufgaben.liste(a, emptyList(), heute, nur = "max", personen = setOf("lena", "max"))
        // Max und Aufgaben für alle; gelöschte Person zählt wie "für alle"
        assertEquals(listOf("3_null", "2_null", "1_max"), l.heute.map { it.aufgabe.id + "_" + it.person })
    }

    @Test fun hakenOhnePersonZaehltFuerAlle() {
        val a = Aufgabe("1", "Tisch decken", takt = AufgabenTakt.TAEGLICH)
        val h = listOf(Haken("h", "1", "max", heute))
        assertTrue(Aufgaben.liste(listOf(a), h, heute).heute.single().istErledigt)
        assertFalse(Aufgaben.liste(listOf(a), h, heute.plusDays(1)).heute.single().istErledigt)
    }

    @Test fun sterneDieseWoche() {
        val h = listOf(
            Haken("1", "a", "lena", heute, 2),
            Haken("2", "a", "lena", LocalDate.of(2026, 12, 14), 3),
            Haken("3", "a", "lena", LocalDate.of(2026, 12, 13), 5), // letzte Woche
            Haken("4", "a", "max", heute, 0),
            Haken("5", "a", null, heute, 2),
        )
        assertEquals(mapOf("lena" to 5), Aufgaben.sterneDerWoche(h, heute))
    }

    @Test fun wannText() {
        assertEquals("Heute", Aufgaben.wann(heute, heute))
        assertEquals("Morgen", Aufgaben.wann(heute.plusDays(1), heute))
        assertEquals("Seit 2 Tagen", Aufgaben.wann(heute.minusDays(2), heute))
        assertEquals("Fr 18.12.", Aufgaben.wann(heute.plusDays(2), heute))
        assertEquals("", Aufgaben.wann(null, heute))
    }

    @Test fun bilder() {
        assertEquals("🗑️", Aufgaben.bild(Aufgabe("", "Müll rausbringen")))
        assertEquals("🪥", Aufgaben.bild(Aufgabe("", "Zähne putzen")))
        assertEquals("🐕", Aufgaben.bild(Aufgabe("", "🐕 Gassi")))
        assertEquals("Gassi", Aufgaben.titelOhneBild(Aufgabe("", "🐕 Gassi")))
        assertEquals("✅", Aufgaben.bild(Aufgabe("", "Irgendwas")))
        assertEquals("🪴", Aufgaben.bild(Aufgabe("", "Blumen gießen")))
    }

    @Test fun serverHinUndZurueck() {
        val a = Aufgabe("abc", "Zimmer", listOf("p1", "p2"), LocalDate.of(2026, 12, 14), AufgabenTakt.WOECHENTLICH, 3)
        val j = Aufgaben.felder(a).put("id", "abc")
        assertEquals(a, Aufgaben.aufgabe(j))
        val h = Haken("h", "abc", null, heute, 3)
        assertEquals(h, Aufgaben.haken(Aufgaben.felder(h).put("id", "h")))
        assertNull(Aufgaben.haken(org.json.JSONObject().put("id", "x").put("day", "kaputt")))
    }
}
