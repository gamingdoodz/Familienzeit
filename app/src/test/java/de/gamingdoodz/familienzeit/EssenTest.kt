package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Rezepte as R
import de.gamingdoodz.familienzeit.daten.Vorlieben as V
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

    @Test fun ideenNachVorlieben() {
        val alle = R.ideen(V(), false, emptyList(), 1, 0)
        assertEquals(6, alle.size)
        assertEquals(6, alle.map { it.name }.distinct().size)
        // andere Runde, andere Ideen; gleiche Runde, gleiche Ideen
        assertEquals(alle, R.ideen(V(), false, emptyList(), 1, 0))
        assert(alle != R.ideen(V(), false, emptyList(), 1, 1))
        // vegetarisch und ohne Käse
        val veg = R.ideen(V(vegetarisch = true, magNicht = setOf("Käse")), false, emptyList(), 2, 0, anzahl = 20)
        assert(veg.isNotEmpty())
        assert(veg.all { it.vegetarisch })
        assert(veg.none { de.gamingdoodz.familienzeit.daten.Einkauf.schluessel(it.zutaten).let { z -> z.contains("kaese") || z.contains("parmesan") || z.contains("mozzarella") } })
        // Kinder: aus der eigenen Liste nur, was Kinder mögen
        assert(R.ideen(V(kinder = true), false, emptyList(), 3, 0, 20).filter { !it.kochbuch }.all { it.kinder })
        // Frühstück: nur Frühstücksgerichte
        assert(R.ideen(V(), true, emptyList(), 4, 0, 20).all { it.fruehstueck })
        // Gerade Gekochtes kommt nicht
        assert(R.ideen(V(), false, listOf("Pizza", "Spaghetti Bolognese"), 5, 0, 200).none { it.name == "Pizza" || it.name == "Spaghetti Bolognese" })
    }

    @Test fun kochbuchIstLesbar() {
        // Die Datei kommt aus dem Workflow „Rezepte“; fehlt sie, gibt es nur die eigene Liste
        val buch = de.gamingdoodz.familienzeit.daten.Rezepte.kochbuch
        if (buch.isEmpty()) return
        assert(buch.size > 300) { "nur ${buch.size} Rezepte im Kochbuch" }
        assert(buch.all { it.name.isNotBlank() && de.gamingdoodz.familienzeit.daten.Einkauf.eingabe(it.zutaten).size >= 2 })
        // Keine Reste aus dem Wikitext wie „L Milch“, „1 P. Backpulver“, „Zutat 3: …“, „Zwiebel-“ (werkzeuge/rezepte.py)
        val unsauber = Regex("""^(?:(?:kg|g|ml|l|cl|dl|EL|TL)(?:[\s.].*)?|\d+ P\..*|.*(?::|[|{}\[\]<>]|&\w+;).*|.*-|.*\s(?:und|oder|n\.\s?B\.?))$""", RegexOption.IGNORE_CASE)
        val schlecht = buch.flatMap { it.zutaten.split(",") }.map { it.trim() }.filter { unsauber.matches(it) }
        assert(schlecht.isEmpty()) { "unsaubere Zutaten: ${schlecht.take(20)}" }
    }
}
