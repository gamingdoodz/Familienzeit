package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Einkauf
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class EinkaufTest {
    @Test fun mengeVorneUndHinten() {
        assertEquals("Milch" to "2 l", Einkauf.zerlegen("2 l Milch"))
        assertEquals("Milch" to "2 l", Einkauf.zerlegen("Milch 2l"))
        assertEquals("Joghurt" to "3x", Einkauf.zerlegen("3x Joghurt"))
        assertEquals("Joghurt" to "3x", Einkauf.zerlegen("3 x joghurt"))
        assertEquals("Hackfleisch" to "500 g", Einkauf.zerlegen("500g Hackfleisch"))
        assertEquals("Milch" to "1 liter", Einkauf.zerlegen("1 Liter Milch"))
        assertEquals("Äpfel" to "6", Einkauf.zerlegen("6 äpfel"))
        assertEquals("Brot" to "", Einkauf.zerlegen("  brot "))
        assertEquals("7up" to "", Einkauf.zerlegen("7up"))
    }

    @Test fun mehrereMitKomma() {
        val l = Einkauf.eingabe("2 l Milch, Brot;Eier\n, brot")
        assertEquals(listOf("Milch" to "2 l", "Brot" to "", "Eier" to ""), l)
    }

    @Test fun abteilungen() {
        assertEquals(Einkauf.KUEHL, Einkauf.abteilungFuer("Milch"))
        assertEquals(Einkauf.SUESS, Einkauf.abteilungFuer("Milchschokolade"))
        assertEquals(Einkauf.GETRAENKE, Einkauf.abteilungFuer("Hafermilch"))
        assertEquals(Einkauf.OBST, Einkauf.abteilungFuer("Äpfel"))
        assertEquals(Einkauf.VORRAT, Einkauf.abteilungFuer("Reis"))
        assertEquals(Einkauf.KUEHL, Einkauf.abteilungFuer("Eier"))
        assertEquals(Einkauf.KUEHL, Einkauf.abteilungFuer("Ei"))
        assertEquals(Einkauf.VORRAT, Einkauf.abteilungFuer("Passierte Tomaten"))
        assertEquals(Einkauf.TIEFKUEHL, Einkauf.abteilungFuer("Fischstäbchen"))
        assertEquals(Einkauf.DROGERIE, Einkauf.abteilungFuer("Klopapier"))
        assertEquals(Einkauf.BABY, Einkauf.abteilungFuer("Windeln"))
        assertEquals(Einkauf.OBST, Einkauf.abteilungFuer("Wassermelone"))
        assertEquals(Einkauf.SONSTIGES, Einkauf.abteilungFuer("Geschenkpapier"))
    }

    @Test fun sortierungUndVorschlaege() {
        val liste = listOf(
            Artikel("1", "Zucker", abteilung = "vorrat"),
            Artikel("2", "Bananen", abteilung = "obst"),
            Artikel("3", "Apfel", abteilung = "obst"),
            Artikel("4", "Milch", abteilung = "kuehl", erledigt = true, geaendert = Instant.parse("2026-12-01T10:00:00Z")),
            Artikel("5", "Kekse", abteilung = "suess", erledigt = true, geaendert = Instant.parse("2026-12-02T10:00:00Z")),
        )
        val g = Einkauf.nachAbteilung(liste)
        assertEquals(listOf("obst", "vorrat"), g.map { it.first.schluessel })
        assertEquals(listOf("Apfel", "Bananen"), g[0].second.map { it.titel })
        assertEquals(listOf("Kekse", "Milch"), Einkauf.erledigte(liste).map { it.titel })
        val v = Einkauf.vorschlaege(liste + Artikel("6", "Brot"), 4)
        assertEquals(listOf("Kekse", "Milch", "Eier", "Butter"), v)
    }
}
