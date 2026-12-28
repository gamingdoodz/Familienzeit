package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferien
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.daten.Wochenvorschau
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class WochenvorschauTest {
    private val sonntag = LocalDate.of(2027, 1, 10)
    private val montag = sonntag.plusDays(1)

    private fun zeilen(vararg t: Termin, personen: List<Person> = emptyList()): List<String> {
        val d = Kalenderdaten(personen, t.toList())
        return Wochenvorschau.zeilen(sonntag, d::am)
    }

    private fun termin(titel: String, tag: Long, um: Int? = null, bis: Long = tag, wdh: Wiederholung? = null) =
        Termin("$titel$tag$um", titel, montag.plusDays(tag), montag.plusDays(bis), von = um?.let { LocalTime.of(it, 30) }, wiederholung = wdh)

    @Test fun eineZeileJeTag() {
        val lena = Person("lena", "Lena", 0, geburtstag = LocalDate.of(2019, 1, 15))
        val z = zeilen(
            termin("Turnen", 0, 15), termin("Zahnarzt", 0, 8), termin("Papiertonne", 2),
            termin("Heute noch", -1, 20), termin("Übernächste Woche", 7, 9), personen = listOf(lena),
        )
        assertEquals(listOf("Mo: 8:30 Zahnarzt, 15:30 Turnen", "Mi: Papiertonne", "Fr: Lena wird 8"), z)
        assertEquals("Nächste Woche (KW 2)", Wochenvorschau.titel(sonntag))
    }

    @Test fun kalenderwocheAmJahreswechsel() {
        assertEquals("Nächste Woche (KW 53)", Wochenvorschau.titel(LocalDate.of(2026, 12, 27)))
        assertEquals("Nächste Woche (KW 1)", Wochenvorschau.titel(LocalDate.of(2027, 1, 3)))
    }

    @Test fun nichtsLos() {
        assertTrue(zeilen().isEmpty())
        // Nur das Übliche ist kein Grund für einen Hinweis
        assertTrue(zeilen(termin("Kita", -30, 8, wdh = Wiederholung.TAEGLICH)).isEmpty())
    }

    @Test fun mehrtaegigesNurEinmal() {
        assertEquals(listOf("Di: Urlaub bis Do"), zeilen(termin("Urlaub", 1, bis = 3)))
        assertEquals(listOf("Mo: Kur bis 20.1."), zeilen(termin("Kur", -3, bis = 9)))
        assertEquals(listOf("Mo: Besuch"), zeilen(termin("Besuch", -2, bis = 0)))
    }

    @Test fun fastTaeglichesAmEnde() {
        // Kita Mo–Fr als fünf wöchentliche Serien
        val kita = (0L..4L).map { termin("Kita", it, 8, wdh = Wiederholung.WOECHENTLICH) }
        assertEquals(listOf("Mi: 15:30 Turnen", "Fast jeden Tag: 8:30 Kita"), zeilen(*kita.toTypedArray(), termin("Turnen", 2, 15)))
    }

    @Test fun volleTageGekuerzt() {
        val vier = (8..11).map { termin("T$it", 0, it) }
        assertEquals(listOf("Mo: 8:30 T8, 9:30 T9, 10:30 T10, 11:30 T11"), zeilen(*vier.toTypedArray()))
        val fuenf = vier + termin("T12", 0, 12)
        assertEquals(listOf("Mo: 8:30 T8, 9:30 T9, 10:30 T10 und 2 weitere"), zeilen(*fuenf.toTypedArray()))
        // Volle Woche: je Tag nur zwei
        val voll = fuenf + (1L..4L).map { termin("Tag$it", it, 9) }
        assertEquals("Mo: 8:30 T8, 9:30 T9 und 3 weitere", zeilen(*voll.toTypedArray()).first())
    }

    @Test fun feiertagFerienAufgabenEssen() {
        val ostersonntag = LocalDate.of(2027, 3, 28)
        val vorher = ostersonntag.minusDays(7)
        val besondere = BesondereTage(Bundesland.BY, true, listOf(Ferien(vorher.plusDays(1), vorher.plusDays(12), "Osterferien")))
        val z = Wochenvorschau.zeilen(
            vorher, { emptyList() }, besondere,
            aufgaben = listOf(
                Aufgabe("1", "Nest basteln", tag = vorher.plusDays(3)),
                Aufgabe("2", "Eier kaufen", tag = vorher.plusDays(2)),
                Aufgabe("3", "Fertig", tag = vorher.plusDays(2)),
                Aufgabe("4", "Für Lena", listOf("lena"), tag = vorher.plusDays(2)),
                Aufgabe("5", "Später", tag = vorher.plusDays(8)),
            ),
            haken = listOf(Haken("h", "3", "papa", vorher)),
            personen = listOf(Person("lena", "Lena", 0), Person("papa", "Papa", 1)),
            essen = listOf(Gericht("g", vorher, titel = "Suppe")),
            ich = "papa",
        )
        assertEquals("Mo: Osterferien beginnen", z.first())
        assertTrue(z.toString(), "Fr: Karfreitag" in z)
        assertEquals(listOf("Aufgaben: Eier kaufen und Nest basteln", "Essen: noch nichts geplant"), z.takeLast(2))
    }
}
