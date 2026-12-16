package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import org.junit.Assert.assertEquals
import org.junit.Test

class InfosTest {
    @Test fun sortierung() {
        val l = listOf(Info("1", "Zahnarzt"), Info("2", "WLAN", oben = true), Info("3", "Ärztlicher Dienst"), Info("4", "Kita"))
        assertEquals(listOf("2", "3", "4", "1"), Infos.sortiert(l).map { it.id })
    }

    @Test fun suche() {
        val l = listOf(
            Info("1", "Kinderarzt Dr. Sommer", "0221 / 12 34 56", "Mo–Fr 8–12 Uhr, Hauptstraße 3"),
            Info("2", "WLAN", notiz = "Passwort: Sonnenblume"),
        )
        assertEquals(listOf("1"), Infos.suchen(l, "hauptstrasse").map { it.id })
        assertEquals(listOf("1"), Infos.suchen(l, "123456").map { it.id })
        assertEquals(listOf("2"), Infos.suchen(l, "sonnen wlan").map { it.id })
        assertEquals(2, Infos.suchen(l, "  ").size)
    }

    @Test fun waehlbar() {
        assertEquals("0221123456", Infos.waehlbar("0221 / 12 34-56"))
        assertEquals("+4917012345", Infos.waehlbar(" +49 170 12345"))
        assertEquals("", Infos.waehlbar("keine"))
    }

    @Test fun bilder() {
        assertEquals("🧸", Infos.bild(Info("", "Kinderarzt")))
        assertEquals("🦷", Infos.bild(Info("", "Zahnarzt Dr. X")))
        assertEquals("🩺", Infos.bild(Info("", "Hausarzt")))
        assertEquals("📶", Infos.bild(Info("", "WLAN")))
        assertEquals("🐶", Infos.bild(Info("", "Hundesitter", symbol = "🐶")))
        assertEquals("📌", Infos.bild(Info("", "Irgendwas")))
    }

    @Test fun serverHinUndZurueck() {
        val i = Info("x", "Kita", "0221 1", "Notiz", "🧸", true)
        assertEquals(i, Infos.info(Infos.felder(i).put("id", "x")))
    }
}
