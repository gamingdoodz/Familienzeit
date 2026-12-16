package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Vorschau
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VorschauTest {
    // Sonntag
    private val heute = LocalDate.of(2026, 12, 20)
    private val lena = Person("lena", "Lena", 0, geburtstag = LocalDate.of(2019, 12, 21))
    private val oma = Person("oma", "Oma", 1, geburtstag = LocalDate.of(1950, 12, 27))
    private val papa = Person("papa", "Papa", 2, nutzer = "u1")

    @Test fun geburtstage() {
        val h = Vorschau.hinweise(listOf(lena, oma, papa), emptyList(), emptyList(), emptyList(), heute, null)
        assertEquals(listOf("🎂 Morgen hat Lena Geburtstag und wird 7", "🎁 In einer Woche hat Oma Geburtstag. Schon ein Geschenk?"), h.map { it.zeile })
        assertEquals("Morgen hat Lena Geburtstag und wird 7", Vorschau.titel(h))
    }

    @Test fun aufgabenNurMeine() {
        val a = listOf(
            Aufgabe("1", "Müll rausbringen", listOf("papa"), takt = AufgabenTakt.TAEGLICH),
            Aufgabe("2", "Zimmer", listOf("lena"), takt = AufgabenTakt.TAEGLICH),
            Aufgabe("3", "Tisch decken", takt = AufgabenTakt.TAEGLICH),
            Aufgabe("4", "Geschenk kaufen", tag = heute.plusDays(1)),
            Aufgabe("5", "Kita-Formular", listOf("lena"), tag = heute.plusDays(1)),
        )
        val h = Vorschau.hinweise(listOf(lena.copy(geburtstag = null), papa), a, listOf(Haken("h", "3", "lena", heute)), emptyList(), heute, "papa")
        assertEquals(listOf("✅ Heute noch offen: Müll rausbringen", "📋 Morgen fällig: Geschenk kaufen"), h.map { it.zeile })
        assertEquals("Für morgen", Vorschau.titel(h))
    }

    @Test fun essen() {
        val alt = Gericht("1", heute.minusDays(3), titel = "Suppe")
        var h = Vorschau.hinweise(emptyList(), emptyList(), emptyList(), listOf(alt), heute, null)
        assertEquals(listOf("🍽️ Für die neue Woche ist noch kein Essen geplant"), h.map { it.zeile })
        h = Vorschau.hinweise(emptyList(), emptyList(), emptyList(), listOf(alt, Gericht("2", heute.plusDays(1), titel = "🍕 Pizza")), heute, null)
        assertEquals(listOf("🍽️ Morgen gibt es Pizza"), h.map { it.zeile })
        // Wer den Essensplan nie benutzt, bekommt keinen Hinweis
        assertTrue(Vorschau.hinweise(emptyList(), emptyList(), emptyList(), emptyList(), heute, null).isEmpty())
    }
}
