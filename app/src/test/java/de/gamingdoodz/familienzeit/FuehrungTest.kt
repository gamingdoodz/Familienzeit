package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.ui.fuehrung.Fuehrung
import de.gamingdoodz.familienzeit.ui.fuehrung.Punkt
import de.gamingdoodz.familienzeit.ui.fuehrung.einleitung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** „Das kann die App“: jeder sieht nur, was bei ihm auch geht. */
class FuehrungTest {
    @Test fun erstellerSiehtAlles() {
        val p = Fuehrung.punkte(Fuehrung.Lage(mitFamilie = true, ersteller = true, schreiben = true))
        assertEquals(Punkt.entries.toList(), p)
    }

    @Test fun beigetretenOhneEinladenUndBundesland() {
        val p = Fuehrung.punkte(Fuehrung.Lage(mitFamilie = true, ersteller = false, schreiben = true))
        assertEquals(Punkt.entries - Punkt.EINLADEN - Punkt.FERIEN, p)
    }

    @Test fun kindSiehtNurWasEsDarf() {
        val p = Fuehrung.punkte(Fuehrung.Lage(mitFamilie = true, ersteller = false, schreiben = false))
        assertEquals(listOf(Punkt.INFOS, Punkt.KINDER, Punkt.WAND, Punkt.DRUCKEN, Punkt.GEBURTSTAGE, Punkt.FREIE_ZEIT, Punkt.KARTEN, Punkt.ABSTIMMUNGEN, Punkt.TERMINE_TEILEN, Punkt.WIDGET, Punkt.ERINNERUNGEN, Punkt.AUSSEHEN), p)
    }

    @Test fun ohneFamilieUndOhneInfos() {
        val p = Fuehrung.punkte(Fuehrung.Lage(mitFamilie = false, ersteller = false, schreiben = true, infos = false, widget = false))
        assertFalse(Punkt.EINLADEN in p || Punkt.PERSONEN in p || Punkt.COMPUTER in p || Punkt.INFOS in p || Punkt.WIDGET in p || Punkt.ABSTIMMUNGEN in p)
        assertTrue(Punkt.FERIEN in p && Punkt.MUELL in p)
    }

    @Test fun einleitungNenntNurEingeschaltetes() {
        assertTrue(einleitung(listOf("Einkauf", "Essen"), seitlich = false).startsWith("Kalender, Einkauf und Essen findest du unten"))
        assertEquals("Alles zum Antippen.", einleitung(emptyList(), seitlich = false))
    }
}
