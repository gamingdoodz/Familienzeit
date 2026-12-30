package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.gestalten.Einzeln
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.heute.Baustein
import de.gamingdoodz.familienzeit.ui.heute.Bausteinart
import de.gamingdoodz.familienzeit.ui.heute.Groesse
import de.gamingdoodz.familienzeit.ui.heute.HeuteDaten
import de.gamingdoodz.familienzeit.ui.heute.Startseite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.LocalTime

/** Bausteine der Startseite „Heute“: was sie zeigen, wann sie verschwinden und wie sie sich anordnen. */
@RunWith(RobolectricTestRunner::class)
class HeuteTest {
    private val jetzt = LocalDateTime.of(2027, 3, 10, 14, 0)
    private val heute = jetzt.toLocalDate()
    private val nora = Person("n", "Nora", 0)
    private val ben = Person("b", "Ben", 1)
    private fun termin(id: String, titel: String, tag: Long = 0, von: Int? = null, wer: List<String> = emptyList()) =
        Termin(id, titel, heute.plusDays(tag), von = von?.let { LocalTime.of(it, 0) }, bis = von?.let { LocalTime.of(it + 1, 0) }, personen = wer)

    private fun b(art: Bausteinart, nr: Int = 1, text: String = "") = Baustein(nr, art, text = text)
    private val d = HeuteDaten(
        Kalenderdaten(
            listOf(nora, ben),
            listOf(termin("1", "Zahnarzt", von = 9), termin("2", "Turnen", von = 16, wer = listOf("b")), termin("3", "Chor", von = 19, wer = listOf("n")), termin("4", "Markt", 1, 8)),
        ),
        einkauf = listOf("Milch", "Brot", "Eier", "Käse").map { Artikel(it, it) } + Artikel("x", "Salz", erledigt = true),
        essen = listOf(Gericht("g", heute.plusDays(1), titel = "Suppe")),
        ich = "n",
        jetzt = jetzt,
    )

    @Test fun termine() {
        assertEquals(listOf("Turnen", "Chor"), d.inhalt(b(Bausteinart.TERMINE))!!.zeilen.map { it.titel })
        assertEquals("nur meine", listOf("Chor"), d.inhalt(b(Bausteinart.TERMINE).copy(nurIch = true))!!.zeilen.map { it.titel })
        val z = d.inhalt(b(Bausteinart.TERMINE).copy(morgen = true))!!.zeilen
        assertEquals(listOf("" to "16:00", "" to "19:00", "Morgen" to "08:00"), z.map { it.gruppe to it.vorn })
    }

    @Test fun groesserZeigtMehr() {
        val e = b(Bausteinart.EINKAUF)
        assertEquals(listOf(1, 3, 4), Groesse.entries.map { d.inhalt(e.copy(groesse = it))!!.zeilen.size })
        assertEquals("4 offen" to 1, d.inhalt(e)!!.let { it.kopf to it.mehr })
    }

    @Test fun leereVerschwinden() {
        assertNull(d.inhalt(b(Bausteinart.ESSEN)))
        assertTrue(!d.leer(b(Bausteinart.ESSEN).copy(morgen = true)))
        val liste = listOf(
            b(Bausteinart.UEBERSCHRIFT, 1, "Küche"), b(Bausteinart.ESSEN, 2),
            b(Bausteinart.UEBERSCHRIFT, 3, "Tag"), b(Bausteinart.AUFGABEN, 4), b(Bausteinart.TERMINE, 5),
            b(Bausteinart.TEXT, 6), b(Bausteinart.UEBERSCHRIFT, 7, "Ende"),
        )
        // „Küche“ hat nichts mehr unter sich, „Tag“ schon noch etwas, „Ende“ steht für sich
        assertEquals(listOf(3, 5, 7), Startseite.sichtbar(liste, d::leer).map { it.nr })
    }

    @Test fun reihen() {
        val s = Startseite.STANDARD.bausteine
        fun nr(l: List<List<Baustein>>) = l.map { r -> r.map { it.nr } }
        assertEquals(listOf(listOf(1), listOf(2, 3), listOf(4), listOf(5)), nr(Startseite.reihen(s)))
        assertEquals("große Schrift", s.map { listOf(it.nr) }, nr(Startseite.reihen(s, halb = false)))
        assertEquals("breit", listOf(listOf(1, 2, 3), listOf(4, 5)), nr(Startseite.reihen(s, 4)))
        // Fehlt der Nachbar, bleibt der halbe allein
        assertEquals(listOf(listOf(1), listOf(3), listOf(4)), nr(Startseite.reihen(s.filter { it.nr in listOf(1, 3, 4) })))
    }

    @Test fun speichernUndOrdnen() {
        val (mit, nr) = Startseite.STANDARD.mit(Bausteinart.UEBERSCHRIFT, "Für später")
        val s = mit.aendern(2) { it.copy(breit = true, groesse = Groesse.GROSS) }.ziehen(nr, 4)
        assertEquals(listOf(1, 2, 3, nr, 4, 5), s.bausteine.map { it.nr })
        assertEquals(s, Startseite.aus(s.json()))
        assertEquals(s, s.schieben(1, -1))
        assertEquals(listOf(1), Startseite.aus("""{"bausteine":[{"nr":1,"art":"TERMINE"},{"nr":2,"art":"GIBTS_NICHT"}]}""")!!.bausteine.map { it.nr })
        assertNull(Startseite.aus("kaputt"))
    }

    @Test fun damitBeginnen() {
        val (g, weg) = Gestaltung.standard().beginnenMit(Kachel.HEUTE)
        assertEquals(Kachel.ESSEN, weg)
        assertEquals(listOf(Kachel.HEUTE, Kachel.KALENDER, Kachel.EINKAUF, Kachel.AUFGABEN), g.inDerLeiste)
        // Nur Kalender und Ordner: ein Platz mehr geht nicht verloren, sondern nichts muss weichen
        val platz = Gestaltung(listOf(Einzeln(Kachel.KALENDER))).beginnenMit(Kachel.HEUTE)
        assertEquals(null, platz.second)
        assertEquals(listOf(Kachel.HEUTE, Kachel.KALENDER), platz.first.inDerLeiste)
    }
}
