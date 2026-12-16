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
}
