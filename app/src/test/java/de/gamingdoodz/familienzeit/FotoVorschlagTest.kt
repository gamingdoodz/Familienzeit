package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.FotoVorschlag
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Vorschau der Termine vom Foto: Personen, Doppeltes, Vergangenes, für alle setzen. */
class FotoVorschlagTest {
    private val heute = LocalDate.of(2026, 12, 16)
    private val lena = Person("lena", "Lena", 3)
    private val max = Person("max", "Max", 1)

    @Test fun personenAusDemTitel() {
        assertEquals(listOf("lena"), FotoVorschlag.personenIn("Zahnarzt Lena", listOf(lena, max)))
        assertEquals(listOf("lena", "max"), FotoVorschlag.personenIn("Lena und Max: Schwimmen", listOf(lena, max)))
        // „Maximal“ ist nicht Max
        assertTrue(FotoVorschlag.personenIn("Maximal 10 Kinder", listOf(lena, max)).isEmpty())
    }

    @Test fun doppeltUndVorbeiNichtAngehakt() {
        val da = Termin("t1", "Turnen", LocalDate.of(2027, 1, 12), von = LocalTime.of(15, 0))
        val daten = Kalenderdaten(listOf(lena, max), listOf(da))
        val e = Fototext.lesen("12.01.2027 15:00 Turnen\n10.12.2026 Weihnachtsbasteln\n20.01.2027 Zahnarzt Lena", heute)
        val v = FotoVorschlag.aus(e.funde, daten, heute)
        val turnen = v.first { it.termin.titel == "Turnen" }
        assertTrue(turnen.schonDa)
        assertFalse(turnen.an)
        val basteln = v.first { it.termin.titel == "Weihnachtsbasteln" }
        assertTrue(basteln.vorbei)
        assertFalse(basteln.an)
        val zahnarzt = v.first { it.termin.titel == "Zahnarzt Lena" }
        assertTrue(zahnarzt.an)
        assertEquals(listOf("lena"), zahnarzt.termin.personen)
        assertEquals(Entwurf.vorschlagGanztags, zahnarzt.termin.erinnerungen)
    }

    @Test fun vielleichtDoppeltNichtAngehakt() {
        val da = Termin("t1", "Turnen", LocalDate.of(2027, 1, 12), von = LocalTime.of(15, 0))
        val daten = Kalenderdaten(listOf(lena, max), listOf(da))
        val e = Fototext.lesen("12.01.2027 15:30 Turnen Lena", heute)
        val v = FotoVorschlag.aus(e.funde, daten, heute).single()
        assertEquals(da, v.vielleicht)
        assertFalse(v.schonDa)
        assertFalse(v.an)
    }

    @Test fun fuerAlleNurAngehakte() {
        val daten = Kalenderdaten(listOf(lena, max), emptyList())
        val e = Fototext.lesen("12.01.2027 Elternabend\n13.01.2027 Laternenbasteln", heute)
        val v = FotoVorschlag.aus(e.funde, daten, heute).mapIndexed { i, x -> if (i == 1) x.copy(an = false) else x }
        val neu = FotoVorschlag.personenFuerAlle(v, listOf("max"))
        assertEquals(listOf("max"), neu[0].termin.personen)
        assertTrue(neu[1].termin.personen.isEmpty())
        val speichern = FotoVorschlag.zumSpeichern(neu)
        assertEquals(1, speichern.size)
        assertEquals("", speichern[0].id)
    }

    @Test fun leererTitelWirdTermin() {
        val daten = Kalenderdaten(emptyList(), emptyList())
        val v = FotoVorschlag.aus(Fototext.lesen("12.01.2027 Elternabend", heute).funde, daten, heute)
        val leer = v.map { it.copy(termin = it.termin.copy(titel = "  ")) }
        assertEquals("Termin", FotoVorschlag.zumSpeichern(leer).single().titel)
    }

    @Test fun beispielfamilieOhnePersonen() {
        val daten = Kalenderdaten(listOf(lena), emptyList(), beispiel = true)
        val v = FotoVorschlag.aus(Fototext.lesen("12.01.2027 Zahnarzt Lena", heute).funde, daten, heute)
        assertTrue(v.single().termin.personen.isEmpty())
    }

    @Test fun wochentagWirdWiederholung() {
        val e = Fototext.lesen("Turnen Lena dienstags 16 Uhr", heute)
        val v = FotoVorschlag.aus(e.funde, Kalenderdaten(listOf(lena, max), emptyList()), heute).single()
        assertEquals(Wiederholung.WOECHENTLICH, v.termin.wiederholung)
        assertEquals(LocalDate.of(2026, 12, 22), v.termin.beginn)
        assertEquals(listOf("lena"), v.termin.personen)
        assertTrue(v.an)
    }
}
