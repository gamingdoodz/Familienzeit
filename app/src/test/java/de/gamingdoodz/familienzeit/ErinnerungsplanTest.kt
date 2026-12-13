package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.benachrichtigung.Erinnerungsplan
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Rechnet die Erinnerungszeitpunkte nach (ohne Android). */
class ErinnerungsplanTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val montag = LocalDate.of(2026, 12, 14)

    private fun zeit(tag: LocalDate, h: Int, m: Int = 0) = tag.atTime(h, m).atZone(zone).toInstant()
    private fun daten(vararg t: Termin) = Kalenderdaten(emptyList(), t.toList())

    @Test fun terminMitUhrzeit() {
        val d = daten(Termin("a", "Turnen", montag, von = LocalTime.of(15, 0), erinnerungen = listOf(15, 60)))
        val liste = Erinnerungsplan.zwischen(d, zeit(montag, 0), zeit(montag, 23), zone)
        assertEquals(listOf(zeit(montag, 14), zeit(montag, 14, 45)), liste.map { it.zeit })
    }

    @Test fun ganztaegigUmNeunUndVortag() {
        val d = daten(Termin("b", "Ausflug", montag, erinnerungen = listOf(0, 1440)))
        val liste = Erinnerungsplan.zwischen(d, zeit(montag.minusDays(2), 0), zeit(montag, 23), zone)
        assertEquals(listOf(zeit(montag.minusDays(1), 9), zeit(montag, 9)), liste.map { it.zeit })
    }

    @Test fun mehrtaegigNurEinmal() {
        val d = daten(Termin("c", "Urlaub", montag, ende = montag.plusDays(6), erinnerungen = listOf(0)))
        val liste = Erinnerungsplan.zwischen(d, zeit(montag, 0), zeit(montag.plusDays(7), 0), zone)
        assertEquals(1, liste.size)
    }

    @Test fun woechentlich() {
        val d = daten(
            Termin("d", "Kita", montag, von = LocalTime.of(8, 0), wiederholung = Wiederholung.WOECHENTLICH, erinnerungen = listOf(30)),
        )
        val liste = Erinnerungsplan.zwischen(d, zeit(montag, 8), zeit(montag.plusDays(21), 0), zone)
        assertEquals(listOf(7L, 14L), liste.map { it.termin.beginn.toEpochDay() - montag.toEpochDay() })
        assertEquals(zeit(montag.plusDays(7), 7, 30), Erinnerungsplan.naechste(d, zeit(montag, 8), zone = zone))
    }

    @Test fun ohneErinnerungNichts() {
        val d = daten(Termin("e", "Arzt", montag, von = LocalTime.of(10, 0)))
        assertNull(Erinnerungsplan.naechste(d, zeit(montag, 0), zone = zone))
    }

    @Test fun filterNurMeine() {
        val d = daten(
            Termin("f", "Lena", montag, von = LocalTime.of(10, 0), personen = listOf("lena"), erinnerungen = listOf(10)),
            Termin("g", "Papa", montag, von = LocalTime.of(11, 0), personen = listOf("papa"), erinnerungen = listOf(10)),
        )
        val liste = Erinnerungsplan.zwischen(d, zeit(montag, 0), zeit(montag, 23), zone) { "papa" in it.personen }
        assertEquals(listOf("g"), liste.map { it.termin.id })
    }
}
