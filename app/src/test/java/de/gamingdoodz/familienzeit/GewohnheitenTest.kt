package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Einkauf
import de.gamingdoodz.familienzeit.daten.Gedaechtnis
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Gewohnheiten
import de.gamingdoodz.familienzeit.daten.Kauf
import de.gamingdoodz.familienzeit.daten.Vorschlag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class GewohnheitenTest {
    private val heute = LocalDate.of(2026, 12, 16)
    private val utc = ZoneOffset.UTC

    private fun kauf(titel: String, vorTagen: Long, menge: String = "", id: String = "$titel$vorTagen") =
        Kauf(id, titel, menge, Einkauf.abteilungFuer(titel).schluessel, heute.minusDays(vorTagen))

    private fun artikel(id: String, titel: String, erledigt: Boolean = false, vorTagen: Long? = null, abteilung: String? = null) = Artikel(
        id, titel, "", abteilung ?: Einkauf.abteilungFuer(titel).schluessel, erledigt,
        geaendert = vorTagen?.let { heute.minusDays(it).atTime(10, 0).toInstant(utc) },
    )

    @Test fun wiederFaelligNachRhythmus() {
        // Milch jede Woche, zuletzt vor 7 Tagen → fällig. Brot alle 3 Tage, zuletzt gestern → noch nicht.
        val g = Gedaechtnis(
            listOf(kauf("Milch", 28, "2 l"), kauf("Milch", 21, "2 l"), kauf("Milch", 14, "2 l"), kauf("Milch", 7, "2 l")) +
                listOf(kauf("Brot", 10), kauf("Brot", 7), kauf("Brot", 4), kauf("Brot", 1)),
        )
        val f = Gewohnheiten.faellig(g, emptyList(), heute)
        assertEquals(listOf(Vorschlag("Milch", "2 l", "jede Woche")), f)
    }

    @Test fun nichtFaelligWennSchonAufDerListeOderZuSelten() {
        val g = Gedaechtnis(listOf(kauf("Milch", 21), kauf("Milch", 14), kauf("Milch", 7), kauf("Käse", 14), kauf("Käse", 7)))
        assertTrue(Gewohnheiten.faellig(g, listOf(artikel("1", "milch")), heute).isEmpty())
        // Käse nur zweimal: noch kein Rhythmus
        assertTrue(Gewohnheiten.faellig(g, emptyList(), heute).none { it.titel == "Käse" })
    }

    @Test fun eingeschlafeneGewohnheitKommtNichtMehr() {
        val g = Gedaechtnis(listOf(kauf("Windeln", 120), kauf("Windeln", 113), kauf("Windeln", 106)))
        assertTrue(Gewohnheiten.faellig(g, emptyList(), heute).isEmpty())
    }

    @Test fun eigenerHakenZaehltHeuteUndVersehenWirdVergessen() {
        val a = artikel("x", "Eier", vorTagen = 5)
        var g = Gewohnheiten.gekauft(Gedaechtnis.LEER, a, heute)
        assertEquals(listOf(heute), g.kaeufe.map { it.tag })
        // Liste kommt mit altem Änderungsdatum: nicht doppelt
        g = Gewohnheiten.merken(g, listOf(a.copy(erledigt = true)), heute, utc)
        assertEquals(1, g.kaeufe.size)
        // Danach mit Serverzeit von heute: auch nicht doppelt
        g = Gewohnheiten.merken(g, listOf(artikel("x", "Eier", erledigt = true, vorTagen = 0)), heute, utc)
        assertEquals(1, g.kaeufe.size)
        // Haken wieder weg
        assertTrue(Gewohnheiten.nichtGekauft(g, "x", heute).kaeufe.isEmpty())
    }

    @Test fun kaeufeDerAnderenKommenUeberDieListe() {
        var g = Gewohnheiten.merken(Gedaechtnis.LEER, listOf(artikel("a", "Butter", erledigt = true, vorTagen = 2)), heute, utc)
        assertEquals(listOf(heute.minusDays(2)), g.kaeufe.map { it.tag })
        // Später wieder gekauft (gleiche Sache wiederverwendet): neuer Kauf
        g = Gewohnheiten.merken(g, listOf(artikel("a", "Butter", erledigt = true, vorTagen = 0)), heute.plusDays(0), utc)
        assertEquals(2, g.kaeufe.size)
    }

    @Test fun abteilungVonHandWirdGemerkt() {
        val g = Gewohnheiten.merken(Gedaechtnis.LEER, listOf(artikel("a", "Hafer-Drink", abteilung = Einkauf.GETRAENKE.schluessel)), heute, utc)
        assertEquals(Einkauf.GETRAENKE.schluessel, Gewohnheiten.abteilung(g, "hafer-drink"))
        assertEquals(Einkauf.KUEHL.schluessel, Gewohnheiten.abteilung(g, "Milch"))
    }

    @Test fun zutatenAusDemEssensplan() {
        val gerichte = listOf(
            Gericht("1", heute.plusDays(1), titel = "Lasagne", zutaten = "500 g Hackfleisch, Lasagneplatten, Tomaten"),
            Gericht("2", heute.plusDays(2), titel = "Salat", zutaten = "Tomaten, Gurke"),
            Gericht("3", heute.plusDays(10), titel = "Später", zutaten = "Lachs"),
            Gericht("4", heute.minusDays(1), titel = "Gestern", zutaten = "Reis"),
        )
        val g = Gedaechtnis(listOf(kauf("Gurke", 1)))
        val v = Gewohnheiten.ausEssensplan(gerichte, g, listOf(artikel("t", "Tomaten")), heute)
        assertEquals(listOf("Hackfleisch", "Lasagneplatten"), v.map { it.titel })
        assertEquals("500 g Hackfleisch", v.first().eingabe)
        assertEquals("für Lasagne", v.first().grund)
    }

    @Test fun ergaenzenBeimTippen() {
        val g = Gedaechtnis(listOf(kauf("Milchreis", 3), kauf("Mineralwasser", 9, "6 Flaschen"), kauf("Mineralwasser", 2, "6 Flaschen")))
        val v = Gewohnheiten.ergaenzen(g, emptyList(), "Brot, mi")
        // eigene Käufe zuerst (häufige vorne), dann gängige
        assertEquals("Mineralwasser", v[0].titel)
        assertEquals("6 Flaschen", v[0].menge)
        assertEquals("Milchreis", v[1].titel)
        assertTrue(v.any { it.titel == "Milch" })
        // Wortanfang mitten im Namen
        assertTrue(Gewohnheiten.ergaenzen(Gedaechtnis.LEER, emptyList(), "milch").any { it.titel == "H-Milch" })
        assertTrue(Gewohnheiten.ergaenzen(g, emptyList(), "  ").isEmpty())
        // Was offen drauf steht, kommt nicht
        assertFalse(Gewohnheiten.ergaenzen(g, listOf(artikel("1", "Milch")), "mil").any { it.titel == "Milch" })
    }

    @Test fun vorschlagErsetztDenLetztenTeil() {
        assertEquals("Brot, 6 Flaschen Mineralwasser", Gewohnheiten.mitVorschlag("Brot, mi", Vorschlag("Mineralwasser", "6 Flaschen")))
        assertEquals("2 l Milch", Gewohnheiten.mitVorschlag("2 l mi", Vorschlag("Milch", "1 l")))
        assertEquals("Milch", Gewohnheiten.mitVorschlag("mi", Vorschlag("Milch")))
    }

    @Test fun oftGekauftUndOhneVerlaufGrundvorrat() {
        val leer = Gewohnheiten.oft(Gedaechtnis.LEER, emptyList(), heute)
        assertEquals(Einkauf.GRUNDVORRAT.take(6), leer.map { it.titel })
        val g = Gedaechtnis(listOf(kauf("Nudeln", 30), kauf("Nudeln", 10), kauf("Nudeln", 2), kauf("Senf", 40), kauf("Senf", 5)))
        assertEquals(listOf("Nudeln", "Senf"), Gewohnheiten.oft(g, emptyList(), heute).take(2).map { it.titel })
    }

    @Test fun gruppenOhneDoppelte() {
        val g = Gedaechtnis(listOf(kauf("Milch", 21), kauf("Milch", 14), kauf("Milch", 7)))
        val gerichte = listOf(Gericht("1", heute, titel = "Pudding", zutaten = "Milch, Zucker"))
        val v = Gewohnheiten.vorschlaege(g, emptyList(), heute, gerichte)
        assertEquals(listOf("Milch"), v.faellig.map { it.titel })
        assertEquals(listOf("Zucker"), v.essen.map { it.titel })
        assertTrue(v.oft.none { it.titel == "Milch" || it.titel == "Zucker" })
    }

    @Test fun speichernUndLaden() {
        val g = Gedaechtnis(listOf(kauf("Milch", 3, "2 l")), mapOf("haferdrink" to "getraenke"))
        assertEquals(g, Gewohnheiten.ausJson(Gewohnheiten.alsJson(g)))
        assertEquals(Gedaechtnis.LEER, Gewohnheiten.ausJson("kaputt"))
    }

    @Test fun rhythmusText() {
        assertEquals("alle 3 Tage", Gewohnheiten.rhythmusText(3))
        assertEquals("jede Woche", Gewohnheiten.rhythmusText(7))
        assertEquals("alle 2 Wochen", Gewohnheiten.rhythmusText(14))
        assertEquals("etwa jeden Monat", Gewohnheiten.rhythmusText(30))
    }
}
