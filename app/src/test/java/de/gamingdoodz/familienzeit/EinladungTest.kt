package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.gruss.Design
import de.gamingdoodz.familienzeit.ui.gruss.Einladung
import de.gamingdoodz.familienzeit.ui.gruss.Einladungsart
import de.gamingdoodz.familienzeit.ui.gruss.Einladungskarte
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Einladungskarten: was aus dem Termin auf die Karte kommt und welcher Anlass erkannt wird. */
class EinladungTest {
    private val tag = LocalDate.of(2027, 5, 8)

    @Test fun ausDemTermin() {
        val t = Termin("a", "Sommerfest", tag, von = LocalTime.of(15, 0), bis = LocalTime.of(18, 30), ort = "Kita Sonnenblume", notiz = "Geschenk ist im Schrank")
        val e = Einladungskarte.aus(t)
        assertEquals("15 bis 18:30 Uhr", e.uhrzeit)
        assertEquals("Sommerfest\nSamstag, 8. Mai, 15 bis 18:30 Uhr\nKita Sonnenblume", e.alsText())
        // Notizen sind oft nur für die Familie
        assertFalse(e.toString().contains("Schrank"))
    }

    @Test fun zeiten() {
        assertNull(Einladung("x", tag).uhrzeit)
        assertEquals("ab 9:05 Uhr", Einladung("x", tag, von = LocalTime.of(9, 5)).uhrzeit)
        val lang = Einladung("x", tag, bis = tag.plusDays(2), von = LocalTime.of(10, 0), ende = LocalTime.of(12, 0))
        assertEquals("ab 10 Uhr", lang.uhrzeit)
        assertEquals("8. bis 10. Mai", lang.tage)
        assertEquals("30. Mai bis 2. Juni", Einladung("x", LocalDate.of(2027, 5, 30), bis = LocalDate.of(2027, 6, 2)).tage)
    }

    @Test fun geburtstage() {
        fun titel(name: String, alter: Int?) = Einladungskarte.aus(Termin("g", "$name wird $alter", tag, geburtstagName = name, alter = alter)).titel
        assertEquals("Leas 6. Geburtstag", titel("Lea", 6))
        assertEquals("Max’ 6. Geburtstag", titel("Max", 6))
        assertEquals("Leas Geburtstag", titel("Lea", null))
        val person = Termin("p", "Lea wird 6", tag, geburtstagVon = "lea", alter = 6)
        assertEquals("Leas 6. Geburtstag", Einladungskarte.aus(person).titel)
        assertEquals(6, Einladungskarte.aus(person).alter)
        assertEquals(Einladungsart.KINDERGEBURTSTAG, Einladungsart.zu(person))
    }

    @Test fun anlassErkennen() {
        val erwartet = mapOf(
            "Kindergeburtstag Mia" to Einladungsart.KINDERGEBURTSTAG,
            "Feier zum 40. Geburtstag" to Einladungsart.GEBURTSTAG,
            "Grillen bei Müllers" to Einladungsart.GRILLEN,
            "Sommerfest Kita" to Einladungsart.GRILLEN,
            "Weihnachtsfeier Verein" to Einladungsart.WEIHNACHTSFEIER,
            "Hochzeit von Anna und Ben" to Einladungsart.HOCHZEIT,
            "Taufe Emil" to Einladungsart.TAUFE,
            "Einschulung" to Einladungsart.EINSCHULUNG,
            "Kaffee bei Oma" to Einladungsart.KAFFEE,
            "Spieleabend" to Einladungsart.SPIELE,
            "Filmabend" to Einladungsart.FILM,
            "Silvesterparty" to Einladungsart.SILVESTER,
            "Fußballturnier" to Einladungsart.VEREIN,
            "Elternabend" to Einladungsart.ALLGEMEIN,
            "Zahnarzt" to Einladungsart.ALLGEMEIN,
        )
        erwartet.forEach { (titel, art) -> assertEquals(titel, art, Einladungsart.zu(titel)) }
        assertEquals(Einladungsart.KINDERGEBURTSTAG, Einladungsart.zu("Leas 6. Geburtstag", 6))
        assertEquals(Einladungsart.GEBURTSTAG, Einladungsart.zu("Opas 70. Geburtstag", 70))
    }

    @Test fun reihenfolge() {
        assertEquals(listOf(Einladungsart.SILVESTER, Einladungsart.KINDERGEBURTSTAG), Einladungsart.sortiert(LocalDate.of(2026, 12, 28)).take(2))
        assertEquals(Einladungsart.KINDERGEBURTSTAG, Einladungsart.sortiert(LocalDate.of(2027, 7, 1)).first())
        assertEquals(Einladungsart.entries.toSet(), Einladungsart.sortiert(LocalDate.of(2027, 7, 1)).toSet())
        // Ohne Termin: ein Tag in der Zukunft, am Wochenende oder am Fest
        assertEquals(DayOfWeek.SATURDAY, Einladungskarte.leer(Einladungsart.GRILLEN, tag).tag.dayOfWeek)
        assertTrue(Einladungskarte.leer(Einladungsart.GRILLEN, tag).tag.isAfter(tag))
        assertEquals(LocalDate.of(2026, 12, 31), Einladungskarte.leer(Einladungsart.SILVESTER, LocalDate.of(2026, 12, 28)).tag)
    }

    @Test fun jederAnlassHatDesignsUndTexte() = Einladungsart.entries.forEach { a ->
        assertTrue(a.name, a.designs.size >= 4 && a.designs.toSet().size == a.designs.size && a.designs.none(Design::mitFoto))
        assertTrue(a.name, a.texte.size >= 2 && a.texte.all { it.length <= 200 })
    }
}
