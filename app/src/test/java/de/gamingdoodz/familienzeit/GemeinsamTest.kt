package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Gemeinsam
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class GemeinsamTest {
    private val tag = LocalDate.of(2026, 12, 18)
    private val eigene = Kalenderdaten(
        listOf(Person("p1", "Kev", 9), Person("p2", "Lena", 8)),
        listOf(Termin("e1", "Turnen", tag, von = LocalTime.of(15, 0), personen = listOf("p2"))),
    )
    private val freunde = Kalenderdaten(
        listOf(Person("f1", "Fritz", 9)),
        listOf(
            Termin("f-t1", "Grillen", tag, von = LocalTime.of(18, 0), personen = listOf("f1"), bringt = "f1", erinnerungen = listOf(15)),
            Termin("f-t2", "Weg", tag, geloeschtAm = java.time.Instant.now()),
        ),
    )

    @Test fun fremdeTermineMitFamilienFarbe() {
        val d = Gemeinsam.zusammen(eigene, listOf(Gemeinsam.Fremd(1, "Familie Müller", freunde)))
        val grillen = d.am(tag).first { it.titel == "Grillen" }
        assertEquals(1, grillen.familie)
        assertEquals(listOf("familie-1"), grillen.personen)
        assertNull(grillen.bringt)
        assertTrue(grillen.erinnerungen.isEmpty())
        val haus = d.personenVon(grillen).single()
        assertEquals("Familie Müller", haus.name)
        // Farbe frei in der eigenen Familie (9 und 8 sind belegt)
        assertEquals(7, haus.farbe)
        // Eigene bleiben unverändert, Papierkorb der Freunde nicht dabei
        assertNull(d.am(tag).first { it.titel == "Turnen" }.familie)
        assertTrue(d.termine.none { it.titel == "Weg" })
        assertTrue(d.papierkorb.isEmpty())
    }

    @Test fun ohneAndereOderBeispielUnveraendert() {
        assertSame(eigene, Gemeinsam.zusammen(eigene, emptyList()))
        val bsp = Kalenderdaten(emptyList(), emptyList(), beispiel = true)
        assertSame(eigene, Gemeinsam.zusammen(eigene, listOf(Gemeinsam.Fremd(1, "X", bsp))))
    }
}
