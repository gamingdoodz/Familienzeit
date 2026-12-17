package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenArt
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
    @Test fun abwechselndTaeglich() {
        val a = Aufgabe("1", "Tisch decken", listOf("lena", "max", "mia"), tag = heute, takt = AufgabenTakt.TAEGLICH, art = AufgabenArt.ABWECHSELND)
        assertEquals(listOf("lena", "max", "mia", "lena"), (0L..3L).map { Aufgaben.dranIst(a, heute.plusDays(it)) })
        // Auf der Liste steht nur, wer heute dran ist; mit Filter sieht Max sie nur an seinem Tag
        assertEquals(listOf("lena"), Aufgaben.liste(listOf(a), emptyList(), heute).heute.map { it.person })
        assertTrue(Aufgaben.liste(listOf(a), emptyList(), heute, nur = "max").heute.isEmpty())
        assertEquals(listOf("max"), Aufgaben.liste(listOf(a), emptyList(), heute.plusDays(1), nur = "max").heute.map { it.person })
        // Gelöschte Person fällt aus der Reihe
        assertEquals("lena", Aufgaben.liste(listOf(a), emptyList(), heute.plusDays(2), personen = setOf("lena", "max")).heute.single().person)
    }

    @Test fun abwechselndWoechentlichUndWerktags() {
        val montags = Aufgabe("m", "Müll", listOf("lena", "max"), tag = LocalDate.of(2026, 12, 14), takt = AufgabenTakt.WOECHENTLICH, art = AufgabenArt.ABWECHSELND)
        assertEquals("lena", Aufgaben.dranIst(montags, LocalDate.of(2026, 12, 14)))
        assertEquals("max", Aufgaben.dranIst(montags, LocalDate.of(2026, 12, 21)))
        assertEquals("lena", Aufgaben.dranIst(montags, LocalDate.of(2026, 12, 28)))
        // Nächste Woche in "bald" mit der richtigen Person
        assertEquals(listOf("max"), Aufgaben.liste(listOf(montags), emptyList(), heute).bald.map { it.person })
        // Werktags: Fr Lena, Mo Max (das Wochenende zählt nicht)
        val werktags = Aufgabe("w", "Ranzen", listOf("lena", "max"), tag = LocalDate.of(2026, 12, 18), takt = AufgabenTakt.WERKTAGS, art = AufgabenArt.ABWECHSELND)
        assertEquals("lena", Aufgaben.dranIst(werktags, LocalDate.of(2026, 12, 18)))
        assertEquals("max", Aufgaben.dranIst(werktags, LocalDate.of(2026, 12, 21)))
        assertEquals("lena", Aufgaben.dranIst(werktags, LocalDate.of(2026, 12, 22)))
        assertEquals("max", Aufgaben.dranIst(werktags, LocalDate.of(2026, 12, 31)))
    }

    @Test fun gemeinsamEineZeile() {
        val a = Aufgabe("z", "Zimmer", listOf("lena", "max"), takt = AufgabenTakt.TAEGLICH, sterne = 2, art = AufgabenArt.GEMEINSAM)
        val l = Aufgaben.liste(listOf(a), emptyList(), heute)
        val p = l.heute.single()
        assertNull(p.person)
        assertEquals(listOf("lena", "max"), p.gemeinsam)
        // Abhaken gibt jedem einen Haken (und Sterne)
        assertEquals(listOf("lena", "max"), Aufgaben.hakenFuerAlle(p, "mama"))
        val h = listOf(Haken("h1", "z", "lena", heute, 2), Haken("h2", "z", "max", heute, 2), Haken("h3", "z", "lena", heute.minusDays(1), 2))
        val fertig = Aufgaben.liste(listOf(a), h, heute).heute.single()
        assertTrue(fertig.istErledigt)
        assertEquals(setOf("h1", "h2"), Aufgaben.hakenDerZeile(fertig, h).map { it.id }.toSet())
        assertEquals(mapOf("lena" to 4, "max" to 2), Aufgaben.sterneDerWoche(h, heute))
        // Mit Filter auf eine der beiden: sichtbar; für andere nicht
        assertEquals(1, Aufgaben.liste(listOf(a), emptyList(), heute, nur = "max").heute.size)
        assertTrue(Aufgaben.liste(listOf(a), emptyList(), heute, nur = "papa").heute.isEmpty())
    }

    @Test fun artNurWennSinnvoll() {
        // Abwechselnd ohne Wiederholung und eine einzelne Person gelten als "jeder für sich"
        assertEquals(AufgabenArt.JEDER, Aufgabe("1", "x", listOf("a", "b"), art = AufgabenArt.ABWECHSELND).wirkArt)
        assertEquals(AufgabenArt.JEDER, Aufgabe("1", "x", listOf("a"), art = AufgabenArt.GEMEINSAM).wirkArt)
        assertEquals(AufgabenArt.GEMEINSAM, Aufgabe("1", "x", listOf("a", "b"), art = AufgabenArt.GEMEINSAM).wirkArt)
        val a = Aufgabe("abc", "Zimmer", listOf("p1", "p2"), null, AufgabenTakt.TAEGLICH, 1, art = AufgabenArt.ABWECHSELND)
        assertEquals(a, Aufgaben.aufgabe(Aufgaben.felder(a).put("id", "abc")))
        assertEquals("together", Aufgaben.felder(a.copy(art = AufgabenArt.GEMEINSAM)).getString("mode"))
    }

    @Test fun namen() {
        assertEquals("Lena", de.gamingdoodz.familienzeit.daten.namenListe(listOf("Lena")))
        assertEquals("Lena und Max", de.gamingdoodz.familienzeit.daten.namenListe(listOf("Lena", "Max")))
        assertEquals("Lena, Max und Mia", de.gamingdoodz.familienzeit.daten.namenListe(listOf("Lena", "Max", "Mia")))
    }
}
