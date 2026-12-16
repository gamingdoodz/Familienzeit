package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Listen
import de.gamingdoodz.familienzeit.daten.Listensicherung
import de.gamingdoodz.familienzeit.daten.Mahlzeit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ListensicherungTest {
    private val tag = LocalDate.of(2026, 12, 16)
    private val listen = Listen(
        aufgaben = listOf(
            Aufgabe("a1", "Müll rausbringen", listOf("max", "lena"), tag, AufgabenTakt.WOECHENTLICH, 2),
            Aufgabe("a2", "Zimmer aufräumen", listOf("lena")),
        ),
        haken = listOf(
            Haken("h1", "a1", "max", tag, 2),
            Haken("h2", "a1", "lena", tag, 2),
            Haken("h3", "a2", null, tag),
        ),
        essen = listOf(Gericht("g1", tag, Mahlzeit.MITTAG, "Nudeln", "Nudeln, Soße")),
        infos = listOf(Info("i1", "Kinderarzt", "0123 456", "Mo–Fr 8–12", "🩺", oben = true)),
    )

    private fun ids(): () -> String { var n = 0; return { "n${++n}" } }

    @Test fun hinUndZurueck() {
        val l = Listensicherung.lesen(JSONObject(Listensicherung.schreiben(listen, JSONObject()).toString()))
        assertEquals(listen, l)
        assertEquals(4, l.anzahl)
    }

    @Test fun alteSicherungOhneListen() {
        val l = Listensicherung.lesen(JSONObject("""{"app":"FamilienZeit","termine":[]}"""))
        assertTrue(l.leer)
    }

    @Test fun allesFehltNeueIdsUndHakenZeigenAufNeueAufgabe() {
        val f = Listensicherung.fehlende(listen, Listen(), { it }, ids())
        assertEquals(listOf("Müll rausbringen", "Zimmer aufräumen"), f.aufgaben.map { it.titel })
        assertTrue(f.aufgaben.none { it.id == "a1" || it.id == "a2" })
        val muell = f.aufgaben[0].id
        assertEquals(listOf(muell, muell), f.haken.filter { it.person != null }.map { it.aufgabe })
        assertEquals(3, f.haken.size)
        assertEquals(1, f.essen.size)
        assertEquals(1, f.infos.size)
        assertEquals(4, f.anzahl)
    }

    @Test fun vorhandeneNichtDoppelt() {
        val jetzt = Listen(
            aufgaben = listOf(Aufgabe("a1", "Anders genannt"), Aufgabe("x", " zimmer AUFRÄUMEN ")),
            essen = listOf(Gericht("y", tag, Mahlzeit.MITTAG, "nudeln")),
            infos = listOf(Info("i1", "Umbenannt")),
        )
        val f = Listensicherung.fehlende(listen, jetzt, { it }, ids())
        assertTrue(f.leer)
    }

    @Test fun gleichesGerichtAndererTagKommtZurueck() {
        val jetzt = Listen(essen = listOf(Gericht("y", tag.plusDays(1), Mahlzeit.MITTAG, "Nudeln")))
        assertEquals(1, Listensicherung.fehlende(listen, jetzt, { it }, ids()).essen.size)
    }

    @Test fun unbekanntePersonenFallenWeg() {
        val f = Listensicherung.fehlende(listen, Listen(), { if (it == "max") "max2" else null }, ids())
        assertEquals(listOf("max2"), f.aufgaben[0].personen)
        assertEquals(emptyList<String>(), f.aufgaben[1].personen)
        // Haken von Lena fällt weg, Haken ohne Person bleibt
        assertEquals(listOf("max2", null), f.haken.map { it.person })
    }
}
