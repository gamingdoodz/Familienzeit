package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Mahlzeit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class EssenTest {
    private val montag = LocalDate.of(2026, 12, 14)

    @Test fun wocheNachMahlzeit() {
        val g = listOf(
            Gericht("1", montag, Mahlzeit.ABEND, "Suppe"),
            Gericht("2", montag, Mahlzeit.MITTAG, "Nudeln"),
            Gericht("3", montag.plusDays(6), Mahlzeit.ABEND, "Pizza"),
            Gericht("4", montag.plusDays(7), Mahlzeit.ABEND, "Nächste Woche"),
        )
        val w = Essen.woche(g, montag)
        assertEquals(7, w.size)
        assertEquals(listOf("2", "1"), w[0].second.map { it.id })
        assertEquals(listOf("3"), w[6].second.map { it.id })
        assertEquals(emptyList<Gericht>(), w[1].second)
    }

    @Test fun lieblingeUndZutaten() {
        val g = listOf(
            Gericht("1", montag.minusDays(14), titel = "Spaghetti", zutaten = "Nudeln, Hack"),
            Gericht("2", montag.minusDays(7), titel = "spaghetti ", zutaten = "Nudeln, Hack, Parmesan"),
            Gericht("3", montag.minusDays(3), titel = "Spaghetti", zutaten = ""),
            Gericht("4", montag.minusDays(5), titel = "Pfannkuchen", zutaten = "Mehl, Eier, Milch"),
            Gericht("5", montag, titel = "Pizza"),
        )
        val l = Essen.lieblinge(g, schonDa = listOf("Pizza"))
        assertEquals(listOf("Spaghetti", "Pfannkuchen"), l.map { it.titel })
        assertEquals(3, l[0].anzahl)
        // die zuletzt benutzten Zutaten (leere zählen nicht)
        assertEquals("Nudeln, Hack, Parmesan", l[0].zutaten)
        assertEquals("Mehl, Eier, Milch", Essen.zutatenVon(g, "pfannkuchen"))
        assertEquals("", Essen.zutatenVon(g, "Unbekannt"))
    }

    @Test fun einkaufTextOhneDoppelte() {
        val g = listOf(
            Gericht("1", montag, titel = "Spaghetti", zutaten = "Nudeln, 500 g Hackfleisch\nTomaten"),
            Gericht("2", montag, titel = "Auflauf", zutaten = "nudeln, Käse"),
        )
        assertEquals("Nudeln, 500 g Hackfleisch, Tomaten, Käse", Essen.einkaufText(g))
        assertEquals(3, Essen.anzahlZutaten(g[0]))
    }

    @Test fun bilder() {
        assertEquals("🍕", Essen.bild(Gericht("", montag, titel = "Pizza Margherita")))
        assertEquals("🍝", Essen.bild(Gericht("", montag, titel = "Spaghetti Bolognese")))
        assertEquals("🍳", Essen.bild(Gericht("", montag, titel = "Rührei mit Speck").copy(titel = "Ei mit Speck")))
        assertEquals("🥐", Essen.bild(Gericht("", montag, Mahlzeit.FRUEH, "Brei")))
        assertEquals("🎂", Essen.bild(Gericht("", montag, titel = "🎂 Torte")))
    }

    @Test fun serverHinUndZurueck() {
        val g = Gericht("x", montag, Mahlzeit.MITTAG, "Suppe", "Kartoffeln, Lauch")
        assertEquals(g, Essen.gericht(Essen.felder(g).put("id", "x")))
        assertNull(Essen.gericht(org.json.JSONObject().put("id", "y").put("day", "")))
    }

    @Test fun rezepteSchlagenZutatenVor() {
        assert(de.gamingdoodz.familienzeit.daten.Rezepte.zutaten("Spaghetti Bolognese").startsWith("Spaghetti, 500 g Hackfleisch"))
        // das längste Stichwort gewinnt
        assert(de.gamingdoodz.familienzeit.daten.Rezepte.zutaten("Gulaschsuppe").contains("Kartoffeln"))
        assert(de.gamingdoodz.familienzeit.daten.Rezepte.zutaten("Kartoffelsalat mit Würstchen").startsWith("2 kg Kartoffeln"))
        assertEquals("", de.gamingdoodz.familienzeit.daten.Rezepte.zutaten("Omas Geheimrezept"))
        assertEquals("", de.gamingdoodz.familienzeit.daten.Rezepte.zutaten("Ei"))
        // eigene Zutaten von früher gehen vor
        val frueher = listOf(Gericht("1", montag.minusDays(7), titel = "Lasagne", zutaten = "Lasagneplatten, Hack"))
        assertEquals("Lasagneplatten, Hack", Essen.zutatenVorschlag(frueher, "lasagne"))
        assert(Essen.zutatenVorschlag(frueher, "Pizza").startsWith("Pizzateig"))
    }

    @Test fun auswahlWasFehltNoch() {
        val g = listOf(
            Gericht("a", montag, titel = "Lasagne", zutaten = "Lasagneplatten, 500 g Hackfleisch, Salz, Milch"),
            Gericht("b", montag.plusDays(1), titel = "Pfannkuchen", zutaten = "Mehl, Milch, Eier"),
        )
        val liste = listOf(
            de.gamingdoodz.familienzeit.daten.Artikel("x", "Eier"),
            de.gamingdoodz.familienzeit.daten.Artikel("y", "Milch", erledigt = true),
        )
        val a = Essen.auswahl(g, liste, vorhanden = setOf("a|lasagneplatten"))
        assertEquals(listOf("Lasagneplatten", "Hackfleisch", "Salz", "Milch", "Mehl", "Eier"), a.map { it.titel })
        val z = a.associateBy { it.titel }
        assertEquals(false, z.getValue("Lasagneplatten").fehlt) // schon mal „haben wir“ gesagt
        assertEquals(true, z.getValue("Hackfleisch").fehlt)
        assertEquals("500 g", z.getValue("Hackfleisch").menge)
        assertEquals(false, z.getValue("Salz").fehlt) // Vorrat
        assertEquals(false, z.getValue("Mehl").fehlt)
        assertEquals(true, z.getValue("Milch").fehlt) // abgehakt zählt nicht als offen
        assertEquals(listOf("a", "b"), z.getValue("Milch").gerichte)
        assertEquals("Lasagne, Pfannkuchen", z.getValue("Milch").fuer)
        assertEquals(true, z.getValue("Eier").schonDrauf)
        assertEquals(false, z.getValue("Eier").fehlt)
    }

    @Test fun vorhandenKommtNichtMehrAlsVorschlag() {
        val heute = montag
        val g = listOf(Gericht("a", heute.plusDays(1), titel = "Lasagne", zutaten = "Lasagneplatten, Hackfleisch"))
        val auswahl = Essen.auswahl(g).map { if (it.titel == "Lasagneplatten") it.copy(fehlt = false) else it }
        val ged = de.gamingdoodz.familienzeit.daten.Gewohnheiten.vorhandenMerken(de.gamingdoodz.familienzeit.daten.Gedaechtnis.LEER, auswahl, g, heute)
        assertEquals(setOf("a|lasagneplatten"), ged.vorhanden.keys)
        val v = de.gamingdoodz.familienzeit.daten.Gewohnheiten.ausEssensplan(g, ged, emptyList(), heute)
        assertEquals(listOf("Hackfleisch"), v.map { it.titel })
        // bleibt beim Speichern erhalten
        val zurueck = de.gamingdoodz.familienzeit.daten.Gewohnheiten.ausJson(de.gamingdoodz.familienzeit.daten.Gewohnheiten.alsJson(ged))
        assertEquals(ged.vorhanden, zurueck.vorhanden)
        // nach dem Tag des Gerichts verfällt es
        val spaeter = de.gamingdoodz.familienzeit.daten.Gewohnheiten.vorhandenMerken(ged, emptyList(), g, heute.plusDays(2))
        assertEquals(emptySet<String>(), spaeter.vorhanden.keys)
    }
}
