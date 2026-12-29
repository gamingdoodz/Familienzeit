package de.gamingdoodz.familienzeit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.hilfe.Hilfe
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.hilfe.Stelle
import de.gamingdoodz.familienzeit.ui.hilfe.Stueck
import de.gamingdoodz.familienzeit.ui.hilfe.Thema
import de.gamingdoodz.familienzeit.ui.hilfe.Weg
import de.gamingdoodz.familienzeit.ui.hilfe.kartenPlatz
import de.gamingdoodz.familienzeit.ui.hilfe.tutorialSchritte
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hilfe: jeder sieht nur, was bei ihm geht, und jedes farbige Wort führt irgendwohin. */
class HilfeTest {
    private val ersteller = Lage(mitFamilie = true, ersteller = true, schreiben = true)
    private val kind = Lage(mitFamilie = true, ersteller = false, schreiben = false)

    @Test fun jederWegKommtVorUndIstLesbar() {
        val wege = Thema.entries.flatMap { t -> Hilfe.stuecke(t.text).mapNotNull { it.weg } }.toSet()
        // Das Tutorial steht als eigene Karte oben
        assertEquals(Weg.entries.toSet() - Weg.TUTORIAL, wege)
        Thema.entries.forEach { t ->
            val lesbar = Hilfe.stuecke(t.text).joinToString("") { it.text }
            assertFalse("${t.name}: $lesbar", lesbar.contains('[') || lesbar.contains("]("))
        }
    }

    @Test fun textInStuecke() {
        assertEquals(
            listOf(Stueck("Der ", null), Stueck("Papierkorb", Weg.PAPIERKORB), Stueck(" hilft.", null)),
            Hilfe.stuecke("Der [Papierkorb](PAPIERKORB) hilft."),
        )
    }

    @Test fun erstellerSiehtAllesUndAllesGeht() {
        assertEquals(Thema.entries.toList(), Hilfe.themen(ersteller))
        assertTrue(Weg.entries.all { Hilfe.geht(it, ersteller) })
    }

    @Test fun kindSiehtNurWasEsDarf() {
        val t = Hilfe.themen(kind)
        assertFalse(listOf(Thema.NEUER_TERMIN, Thema.FOTO, Thema.MUELL, Thema.EINLADEN, Thema.PERSONEN, Thema.SICHERN).any { it in t })
        assertTrue(Thema.AUFGABEN in t && Thema.KINDER in t && Thema.AUSSEHEN in t)
        assertFalse(Hilfe.geht(Weg.NEUER_TERMIN, kind) || Hilfe.geht(Weg.FERIEN, kind))
    }

    @Test fun ausgeschaltetesUndOhneFamilie() {
        val t = Hilfe.themen(Lage(mitFamilie = false, ersteller = false, schreiben = true, funktionen = setOf(Funktion.EINKAUF), widget = false))
        assertTrue(Thema.EINKAUF in t)
        assertFalse(listOf(Thema.AUFGABEN, Thema.ESSEN, Thema.INFOS, Thema.WIDGET, Thema.ABSTIMMUNGEN, Thema.WER_KOMMT, Thema.EINLADEN).any { it in t })
    }

    @Test fun sucheFindetMitAnderenWorten() {
        val alle = Thema.entries.toList()
        assertEquals(Thema.MUELL, Hilfe.suchen("tonne", alle).first())
        assertEquals(Thema.TERMINE_TEILEN, Hilfe.suchen("Kalenderdatei", alle).first())
        assertEquals(Thema.PAPIERKORB, Hilfe.suchen("papierkorb", alle).first())
        assertTrue(Thema.GERAETE in Hilfe.suchen("handy verloren", alle))
        assertTrue(Hilfe.suchen("xyz", alle).isEmpty())
        assertEquals(alle, Hilfe.suchen("  ", alle))
    }

    @Test fun tutorialPasstZumHandy() {
        val alle = tutorialSchritte(schreiben = true, listen = listOf("Einkauf", "Aufgaben", "Essen"))
        assertEquals(listOf(null, Stelle.ANSICHTEN, Stelle.PLUS, Stelle.LEISTE, Stelle.MENUE, null), alle.map { it.stelle })
        assertTrue(alle[3].text.startsWith("Einkauf, Aufgaben und Essen:"))
        assertEquals(listOf(null, Stelle.ANSICHTEN, Stelle.MENUE, null), tutorialSchritte(schreiben = false, listen = emptyList()).map { it.stelle })
    }

    @Test fun karteVerdecktNichts() {
        val handy = IntSize(1080, 2340)
        val karte = IntSize(980, 600)
        // Oben: Karte darunter. Unten: Karte darüber.
        assertEquals(IntOffset(50, 440), kartenPlatz(handy, karte, Rect(40f, 300f, 1040f, 400f), 40))
        assertEquals(IntOffset(50, 1460), kartenPlatz(handy, karte, Rect(0f, 2100f, 1080f, 2340f), 40))
        // Hohe Leiste links: Karte rechts daneben
        val quer = IntSize(2340, 1080)
        val x = kartenPlatz(quer, karte, Rect(0f, 0f, 240f, 1080f), 40).x
        assertEquals(280, x)
        // Ohne Ziel in der Mitte
        assertEquals(IntOffset(50, 870), kartenPlatz(handy, karte, null, 40))
    }
}
