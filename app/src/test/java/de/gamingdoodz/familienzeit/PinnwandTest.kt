package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Haengedauer
import de.gamingdoodz.familienzeit.daten.Pinnwand
import de.gamingdoodz.familienzeit.daten.Zettel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PinnwandTest {
    private val heute = LocalDate.of(2026, 12, 30) // Mittwoch
    private fun um(stunde: Int) = Instant.parse("2026-12-30T%02d:00:00Z".format(stunde))

    @Test fun haengtBisZumLetztenTag() {
        val z = Zettel("1", "Schlüssel liegt bei Oma", Haengedauer.DREI_TAGE.bis(heute))
        assertFalse(Pinnwand.vorbei(z, heute.plusDays(3)))
        assertTrue(Pinnwand.vorbei(z, heute.plusDays(4)))
        assertFalse(Pinnwand.vorbei(Zettel("2", "x", Haengedauer.HEUTE.bis(heute)), heute))
        assertTrue(Haengedauer.entries.all { it.tage <= 14 })
    }

    @Test fun neuestesObenAbgelaufenesWeg() {
        val l = listOf(
            Zettel("alt", "a", heute, erstellt = um(8)),
            Zettel("weg", "b", heute.minusDays(1), erstellt = um(9)),
            Zettel("neu", "c", heute, erstellt = um(10)),
            Zettel("wartet", "d", heute), // noch nicht beim Server
            Zettel("leer", "", heute, erstellt = um(11)), // nicht lesbar
        )
        assertEquals(listOf("wartet", "neu", "alt"), Pinnwand.haengend(l, heute).map { it.id })
    }

    @Test fun nurNeueVonAnderenMelden() {
        val l = listOf(
            Zettel("vorher", "a", heute, "papa", um(8)),
            Zettel("zwei", "b", heute, "papa", um(11)),
            Zettel("eins", "c", heute, "mama", um(10)),
            Zettel("meiner", "d", heute, "ich", um(12)),
            Zettel("vorbei", "e", heute.minusDays(1), "papa", um(12)),
        )
        assertEquals(listOf("eins", "zwei"), Pinnwand.neue(l, um(9), "ich", heute).map { it.id })
    }

    @Test fun bisText() {
        assertEquals("nur heute", Pinnwand.bisText(heute, heute))
        assertEquals("bis morgen", Pinnwand.bisText(heute.plusDays(1), heute))
        assertEquals("bis Samstag", Pinnwand.bisText(heute.plusDays(3), heute))
        assertEquals("bis 6. Januar", Pinnwand.bisText(heute.plusDays(7), heute))
    }

    @Test fun serverHinUndZurueck() {
        val z = Zettel("x", "Schlüssel liegt bei Oma", heute)
        assertEquals(z, Pinnwand.zettel(Pinnwand.felder(z).put("id", "x")))
        assertEquals(null, Pinnwand.zettel(Pinnwand.felder(z.copy(bis = null)).put("id", "x")).bis)
        assertEquals(Pinnwand.LAENGE, Pinnwand.felder(z.copy(text = "a".repeat(999))).getString("title").length)
    }
}
