package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.daten.Ferien
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.ui.einstellungen.zeigeBundeslandHinweis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class FeiertageTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun bundeslandHinweis() {
        val z = ::zeigeBundeslandHinweis
        assertTrue(z(true, true, false, false))
        assertTrue(!z(false, false, false, false)) // ohne Familie: Beispielfamilie, kein Hinweis
        assertTrue(!z(true, false, false, false)) // nur der Ersteller darf wählen
        assertTrue(!z(true, true, true, false)) // schon gewählt
        assertTrue(!z(true, true, false, true)) // weggetippt
    }

    @Test fun ostern() {
        assertEquals(d("2024-03-31"), Feiertage.ostern(2024))
        assertEquals(d("2025-04-20"), Feiertage.ostern(2025))
        assertEquals(d("2026-04-05"), Feiertage.ostern(2026))
        assertEquals(d("2027-03-28"), Feiertage.ostern(2027))
        assertEquals(d("2038-04-25"), Feiertage.ostern(2038))
    }

    @Test fun bundesweit2026() {
        val f = Feiertage.imJahr(2026, null)
        assertEquals(
            listOf("2026-01-01", "2026-04-03", "2026-04-06", "2026-05-01", "2026-05-14", "2026-05-25", "2026-10-03", "2026-12-25", "2026-12-26").map(::d),
            f.keys.toList(),
        )
    }

    @Test fun laender2026() {
        val nw = Feiertage.imJahr(2026, Bundesland.NW)
        assertEquals("Fronleichnam", nw[d("2026-06-04")])
        assertEquals("Allerheiligen", nw[d("2026-11-01")])
        assertNull(nw[d("2026-10-31")])
        val sn = Feiertage.imJahr(2026, Bundesland.SN)
        assertEquals("Buß- und Bettag", sn[d("2026-11-18")])
        assertEquals("Reformationstag", sn[d("2026-10-31")])
        assertEquals("Internationaler Frauentag", Feiertage.imJahr(2026, Bundesland.BE)[d("2026-03-08")])
        assertEquals("Internationaler Frauentag", Feiertage.imJahr(2026, Bundesland.MV)[d("2026-03-08")])
        assertEquals("Weltkindertag", Feiertage.imJahr(2026, Bundesland.TH)[d("2026-09-20")])
        assertEquals("Mariä Himmelfahrt", Feiertage.imJahr(2026, Bundesland.SL)[d("2026-08-15")])
        assertEquals("Heilige Drei Könige", Feiertage.imJahr(2026, Bundesland.BY)[d("2026-01-06")])
        assertEquals("Pfingstsonntag", Feiertage.imJahr(2026, Bundesland.BB)[d("2026-05-24")])
        assertEquals(10, Feiertage.imJahr(2026, Bundesland.HH).size)
    }

    @Test fun bussUndBettag() {
        // Mittwoch vor dem 23. November, auch wenn der 22. ein Mittwoch ist
        assertEquals("Buß- und Bettag", Feiertage.imJahr(2028, Bundesland.SN)[d("2028-11-22")])
        assertEquals("Buß- und Bettag", Feiertage.imJahr(2023, Bundesland.SN)[d("2023-11-22")])
        assertEquals("Buß- und Bettag", Feiertage.imJahr(2025, Bundesland.SN)[d("2025-11-19")])
    }

    @Test fun besondereTage() {
        val b = BesondereTage(Bundesland.NW, feiertage = true, ferien = listOf(Ferien(d("2026-03-30"), d("2026-04-11"), "Osterferien")))
        val ostermontag = b.am(d("2026-04-06"))!!
        assertEquals("Ostermontag", ostermontag.feiertag)
        assertEquals("Osterferien", ostermontag.ferien)
        assertEquals("Osterferien", b.am(d("2026-04-11"))?.ferien)
        assertNull(b.am(d("2026-04-12")))
        assertNull(BesondereTage(Bundesland.NW, feiertage = false, ferien = emptyList()).am(d("2026-04-06")))
    }

    @Test fun ferienDatei() {
        val t = Ferientabelle.lesen(File("../server/daten/ferien.json").readText())
        assertTrue(t.stand.isNotBlank())
        assertTrue(t.quelle.contains("ODbL"))
        for (land in Bundesland.entries) {
            val f = t.von(land)
            assertTrue("$land hat Ferien", f.isNotEmpty())
            assertTrue("$land Sommerferien 2027", f.any { it.name == "Sommerferien" && it.von.year == 2027 })
            f.forEach { assertTrue("$land ${it.name}", !it.bis.isBefore(it.von)) }
        }
        // Stichprobe NRW Sommerferien 2026
        assertTrue(t.von(Bundesland.NW).contains(Ferien(d("2026-07-20"), d("2026-09-01"), "Sommerferien")))
    }
}
