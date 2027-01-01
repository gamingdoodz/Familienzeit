package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.gestalten.Einzeln
import de.gamingdoodz.familienzeit.ui.gestalten.FertigeAnsicht
import de.gamingdoodz.familienzeit.ui.gestalten.Was
import de.gamingdoodz.familienzeit.ui.gestalten.Wer
import de.gamingdoodz.familienzeit.ui.gestalten.PLAETZE
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import de.gamingdoodz.familienzeit.ui.gestalten.IM_ORDNER
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.KachelGruppe
import de.gamingdoodz.familienzeit.ui.gestalten.Ordner
import de.gamingdoodz.familienzeit.ui.gestalten.OrdnerSymbol
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Leiste, Ordner und Kacheln: jede Funktion steht genau einmal, nichts geht verloren. */
@RunWith(RobolectricTestRunner::class)
class GestaltungTest {
    private val alles = Lage(mitFamilie = true, ersteller = true, schreiben = true)
    private val kind = Lage(mitFamilie = true, ersteller = false, schreiben = false)
    private val neu = Gestaltung.standard()

    private fun leiste(g: Gestaltung) = g.leiste.map { p -> if (p is Einzeln) p.kachel.name else (p as Ordner).inhalt.joinToString("+", "(", ")") { it.name } }

    /** Alles, was es gibt, steht genau einmal irgendwo. */
    private fun vollstaendig(g: Gestaltung) {
        val alle = g.inDerLeiste + KachelGruppe.entries.flatMap { g.kacheln(it, alles) } + g.ausgeblendet(alles)
        assertEquals(Kachel.waehlbar.sorted(), alle.sorted())
    }

    @Test fun ohneAnpassenWieBisher() {
        assertEquals(listOf("KALENDER", "EINKAUF", "AUFGABEN", "ESSEN"), leiste(neu))
        assertEquals(listOf("KALENDER", "AUFGABEN"), leiste(Gestaltung.standard(setOf(Funktion.EINKAUF, Funktion.ESSEN))))
        assertEquals(Kachel.KALENDER, neu.start(alles))
        vollstaendig(neu)
    }

    @Test fun volleLeisteNimmtNichtsMehr() {
        assertEquals(neu, neu.inLeiste(Kachel.DRUCKEN))
        val frei = neu.heraus(Kachel.KALENDER)
        assertEquals(Kachel.EINKAUF, frei.start(alles))
        assertTrue(Kachel.KALENDER in frei.kacheln(KachelGruppe.KALENDER, alles))
        assertEquals(listOf("EINKAUF", "AUFGABEN", "ESSEN", "DRUCKEN"), leiste(frei.inLeiste(Kachel.DRUCKEN)))
        vollstaendig(frei.inLeiste(Kachel.DRUCKEN))
    }

    @Test fun aufBelegtenPlatzTauscht() {
        assertEquals(listOf("ESSEN", "EINKAUF", "AUFGABEN", "KALENDER"), leiste(neu.aufPlatz(Kachel.ESSEN, 0)))
        val g = neu.aufPlatz(Kachel.KARTEN, 1)
        assertEquals(listOf("KALENDER", "KARTEN", "AUFGABEN", "ESSEN"), leiste(g))
        assertTrue(Kachel.EINKAUF in g.kacheln(KachelGruppe.ZUHAUSE, alles))
        vollstaendig(g)
    }

    @Test fun ordner() {
        val (g, nr) = neu.zuOrdner(3)!!
        assertNull(neu.mitOrdner())
        val voll = Kachel.waehlbar.fold(g) { x, k -> if (k == Kachel.KALENDER) x else x.inOrdner(k, nr) }
        assertEquals(IM_ORDNER, voll.ordner(nr)!!.inhalt.size)
        vollstaendig(voll)
        // Aus dem Ordner auf einen Platz: der Ordner bleibt, wo er ist
        val raus = g.inOrdner(Kachel.KARTEN, nr).aufPlatz(Kachel.KARTEN, 0)
        assertEquals(listOf("KARTEN", "EINKAUF", "AUFGABEN", "(ESSEN)"), leiste(raus))
        vollstaendig(raus)
        vollstaendig(voll.ohneOrdner(nr))
        // Leere Ordner sieht man in der Leiste nicht
        assertEquals(3, g.heraus(Kachel.ESSEN).sichtbareLeiste(alles).size)
        assertEquals(4, g.heraus(Kachel.ESSEN).leiste.size)
    }

    @Test fun ausblendenAberNieDenKalender() {
        assertEquals(neu, neu.verstecken(Kachel.KALENDER))
        val g = neu.verstecken(Kachel.ESSEN).verstecken(Kachel.DRUCKEN)
        assertEquals(listOf(Kachel.DRUCKEN, Kachel.ESSEN), g.ausgeblendet(alles))
        vollstaendig(g)
        assertEquals(emptyList<Kachel>(), g.inLeiste(Kachel.ESSEN).zeigen(Kachel.DRUCKEN).ausgeblendet(alles))
    }

    /** „Heute“ steht ganz oben, sonst aber wie jede andere Kachel in einer Gruppe mit Überschrift. */
    @Test fun heuteIstEineKachelWieAlle() {
        assertEquals(KachelGruppe.UEBERBLICK, KachelGruppe.entries.first())
        assertEquals(listOf(Kachel.HEUTE), neu.kacheln(KachelGruppe.UEBERBLICK, alles))
        assertTrue(KachelGruppe.entries.all { it.titel.isNotBlank() })
    }

    @Test fun kachelnSortieren() {
        val vorher = neu.kacheln(KachelGruppe.TEILEN, alles)
        val g = neu.kachelNeben(vorher.last(), vorher.first(), dahinter = false, alles)
        assertEquals(listOf(vorher.last()) + vorher.dropLast(1), g.kacheln(KachelGruppe.TEILEN, alles))
        assertEquals(neu, neu.kachelNeben(vorher.first(), Kachel.INFOS, dahinter = false, alles))
        vollstaendig(g)
    }

    @Test fun speichernUndLesen() {
        val (g, nr) = neu.zuOrdner(3)!!
        val fertig = g.inOrdner(Kachel.KARTEN, nr).aendern(nr) { it.copy(name = "Zu Hause", symbol = OrdnerSymbol.HAUS) }
            .verstecken(Kachel.DRUCKEN).kachelNeben(Kachel.FREIE_ZEIT, Kachel.GEBURTSTAGE, dahinter = false, alles)
        assertEquals(fertig, Gestaltung.aus(fertig.json()))
        assertNull(Gestaltung.aus("kaputt"))
        // Aus einer neueren Fassung: Unbekanntes und Doppeltes fällt weg, der Kalender lässt sich nicht ausblenden
        val fremd = Gestaltung.aus("""{"leiste":["NEU","EINKAUF",{"nr":1,"name":"Ein viel zu langer Name","symbol":"X","inhalt":["EINKAUF","ESSEN","HILFE"]}],"versteckt":["KALENDER","ESSEN","KARTEN","MUELL"]}""")!!
        assertEquals(listOf("EINKAUF", "(ESSEN)"), leiste(fremd))
        assertEquals(setOf(Kachel.KARTEN), fremd.versteckt)
        vollstaendig(fremd)
    }

    @Test fun ohneFamilieNurWasGeht() {
        val allein = alles.copy(mitFamilie = false)
        val g = neu.aufPlatz(Kachel.ABSTIMMUNGEN, 0)
        assertEquals(listOf(Kachel.EINKAUF, Kachel.AUFGABEN, Kachel.ESSEN), g.sichtbareLeiste(allein).flatMap { it.inhalt })
        assertFalse(Kachel.ABSTIMMUNGEN in neu.kacheln(KachelGruppe.TEILEN, allein))
    }

    @Test fun lupeFindetFunktionen() {
        assertEquals(Kachel.DRUCKEN, Kachel.suchen("druck", alles).first())
        assertEquals(Kachel.MUELL, Kachel.suchen("Tonne", alles).first())
        assertEquals(Kachel.GEBURTSTAGE, Kachel.suchen("geburtstag", alles).first())
        assertTrue(Kachel.MUELL !in Kachel.suchen("müll", kind))
        assertTrue(Kachel.suchen("a", alles).isEmpty() && Kachel.suchen("xyz", alles).isEmpty())
    }

    /** Ordner und Ansichten überstehen Speichern und Weitergeben. */
    @Test fun weitergeben() {
        val (g, nr) = neu.zuOrdner(3)!!
        val alles = g.aendern(nr) { it.copy(name = "Für uns", inhalt = Kachel.waehlbar.filter { k -> k !in g.inDerLeiste }.take(IM_ORDNER)) }.copy(
            ansichten = listOf(Ansicht.MONAT, Ansicht.TAG),
        )
        assertEquals(alles, Gestaltung.aus(alles.json()))
        val code = alles.code()
        assertEquals(alles, Gestaltung.ausCode(code))
        assertTrue("QR-Code zu dicht: ${code.length}", code.length < 700)
        assertNull(Gestaltung.ausCode("https://example.org"))
        assertNull(Gestaltung.ausCode("familienzeit-einrichtung:kaputt"))
        // Vor diesem Umbau Gespeichertes: alle Ansichten, nichts ausgeblendet
        assertEquals(Ansicht.entries, Gestaltung.aus("""{"leiste":["KALENDER"]}""")!!.ansichten)
    }

    @Test fun fertigeAnsichten() {
        val eigene = neu.copy(ansichten = listOf(Ansicht.MONAT))
        FertigeAnsicht.entries.forEach { a ->
            val g = a.gestaltung
            vollstaendig(g)
            assertEquals(a.titel, g, Gestaltung.aus(g.json()))
            assertTrue(Kachel.KALENDER in g.inDerLeiste)
            // Ansichten oben im Kalender bleiben, erkannt wird sie trotzdem
            assertEquals(listOf(Ansicht.MONAT), a.auf(eigene).ansichten)
            assertEquals(a, FertigeAnsicht.wie(a.auf(eigene)))
            // Die Seite „Heute“ zeigt nur, was nicht ausgeblendet ist
            assertTrue(a.titel, a.seite.bausteine.all { it.art.geht(alles, g.versteckt) })
        }
        assertNull(FertigeAnsicht.wie(neu.verstecken(Kachel.KARTEN)))
        assertEquals(Kachel.HEUTE, FertigeAnsicht.UEBERBLICK.gestaltung.start(alles))
    }

    @Test fun fragenAmAnfang() {
        assertEquals(FertigeAnsicht.KINDER, FertigeAnsicht.passend(Wer.KINDER, Was.ALLTAG))
        assertEquals(FertigeAnsicht.ZU_ZWEIT, FertigeAnsicht.passend(Wer.OHNE, Was.ALLTAG))
        Wer.entries.forEach {
            assertEquals(FertigeAnsicht.KALENDER, FertigeAnsicht.passend(it, Was.TERMINE))
            assertEquals(FertigeAnsicht.UEBERBLICK, FertigeAnsicht.passend(it, Was.ALLES))
        }
    }
}
