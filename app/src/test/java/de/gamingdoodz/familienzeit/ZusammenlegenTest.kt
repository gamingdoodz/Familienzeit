package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorlage
import de.gamingdoodz.familienzeit.daten.Zusammenlegen
import de.gamingdoodz.familienzeit.ui.familie.doppelteMitglieder
import de.gamingdoodz.familienzeit.ui.familie.doppeltePersonen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ZusammenlegenTest {
    private val ohne = Person("alt", "Renate", 1, geburtstag = LocalDate.of(1960, 3, 4), symbol = "🌻")
    private val mit = Person("neu", "renate", 2, nutzer = "konto1")
    private val tag = LocalDate.of(2026, 12, 22)

    @Test fun personMitHandyBleibt() {
        assertEquals(mit to ohne, Zusammenlegen.wasBleibt(ohne, mit))
        assertEquals(mit to ohne, Zusammenlegen.wasBleibt(mit, ohne))
        assertNull(Zusammenlegen.wasBleibt(mit, mit.copy(id = "x", nutzer = "konto2")))
        val zwei = Person("b", "Oma", 3)
        assertEquals(ohne to zwei, Zusammenlegen.wasBleibt(ohne, zwei))
    }

    @Test fun fehlendesKommtDazu() {
        val p = Zusammenlegen.person(mit, ohne)
        assertEquals(LocalDate.of(1960, 3, 4), p.geburtstag)
        assertEquals("🌻", p.symbol)
        assertEquals("renate", p.name)
        assertEquals("konto1", p.nutzer)
    }

    @Test fun terminZeigtAufBleibende() {
        val t = Termin("t", "Arzt", tag, personen = listOf("alt", "neu", "kev"), bringt = "alt", holtAb = "kev", sicht = Sicht.OHNE, verborgenVor = listOf("alt"))
        val n = Zusammenlegen.termin(t, "alt", "neu")!!
        assertEquals(listOf("neu", "kev"), n.personen)
        assertEquals("neu", n.bringt)
        assertEquals("kev", n.holtAb)
        assertEquals(listOf("neu"), n.verborgenVor)
        assertNull(Zusammenlegen.termin(Termin("u", "Turnen", tag, personen = listOf("kev")), "alt", "neu"))
    }

    @Test fun idsOhneDoppelte() {
        assertEquals(listOf("neu", "kev"), Zusammenlegen.ids(listOf("alt", "neu", "kev"), "alt", "neu"))
    }

    @Test fun vorlageUndAufgabe() {
        assertEquals(listOf("neu"), Zusammenlegen.vorlage(Vorlage("v", "Kita", personen = listOf("alt")), "alt", "neu")!!.personen)
        assertEquals(listOf("neu", "kev"), Zusammenlegen.aufgabe(Aufgabe("a", "Müll", personen = listOf("alt", "kev")), "alt", "neu")!!.personen)
        assertNull(Zusammenlegen.aufgabe(Aufgabe("b", "Spülen", personen = listOf("kev")), "alt", "neu"))
    }

    @Test fun hakenOhneDoppelte() {
        val alle = listOf(
            Haken("1", "a", "alt", tag),
            Haken("2", "a", "neu", tag),
            Haken("3", "b", "alt", tag),
            Haken("4", "b", "kev", tag),
        )
        val plan = Zusammenlegen.haken(alle, "alt", "neu")
        assertEquals(listOf("3"), plan.umziehen.map { it.id })
        assertEquals(listOf("1"), plan.wegfallen.map { it.id })
    }

    @Test fun doppelteWerdenErkannt() {
        val kev = Person("kev", "Kev", 0, nutzer = "k")
        assertEquals(listOf(mit to ohne), doppeltePersonen(listOf(kev, ohne, mit)))
        assertTrue(doppeltePersonen(listOf(kev, mit, mit.copy(id = "zz", nutzer = "k2"))).isEmpty())
    }

    @Test fun doppelteMitgliederMitZweiHandys() {
        val zweites = mit.copy(id = "zz", name = "Renate ", nutzer = "konto2")
        assertEquals(listOf("neu"), doppelteMitglieder(listOf(ohne, mit, zweites)).map { it.id })
        assertTrue(doppelteMitglieder(listOf(ohne, mit)).isEmpty())
    }

    @Test fun mitHandyNurAufDemEigenenHandy() {
        assertTrue(Zusammenlegen.darf(ohne, mit, "konto1"))
        assertFalse(Zusammenlegen.darf(ohne, mit, "kev"))
        assertFalse(Zusammenlegen.darf(ohne, mit, null))
        assertTrue(Zusammenlegen.darf(ohne, Person("b", "Oma", 3), "kev"))
        assertFalse(Zusammenlegen.darf(mit, mit.copy(id = "x", nutzer = "konto2"), "konto1"))
    }
}
