package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.aktualisierung.Neuerungen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class NeuerungenTest {
    private val beispiel = """
        # Kommentar
        == 17.12.2026
        Alt | Etwas Altes

        == 19.12.2026
        Neu | Etwas Neues
        Ohne Erklärung
        == 18.12.2026
        Mitte | Dazwischen
        == kaputt
        Wird übersprungen | weil das Datum fehlt
    """.trimIndent()

    @Test fun lesenSortiertNeuesteZuerst() {
        val a = Neuerungen.lesen(beispiel)
        assertEquals(listOf(LocalDate.of(2026, 12, 19), LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 17)), a.map { it.datum })
        assertEquals(Neuerungen.Punkt("Neu", "Etwas Neues"), a[0].punkte[0])
        assertEquals(Neuerungen.Punkt("Ohne Erklärung", ""), a[0].punkte[1])
        // Punkte unter einem kaputten Datum landen bei der Ausgabe davor
        assertEquals(2, a[1].punkte.size)
    }

    @Test fun ungelesen() {
        val a = Neuerungen.lesen(beispiel)
        assertEquals(1, Neuerungen.ungelesen(a, null).size)
        assertEquals(2, Neuerungen.ungelesen(a, LocalDate.of(2026, 12, 17)).size)
        assertTrue(Neuerungen.ungelesen(a, LocalDate.of(2026, 12, 19)).isEmpty())
    }

    /** Die echte Datei: lesbar, jeder Punkt mit Titel und Erklärung, keine Emojis. */
    @Test fun echteDatei() {
        val text = File("src/main/assets/neuerungen.txt").readText()
        val a = Neuerungen.lesen(text)
        assertTrue(a.isNotEmpty())
        a.flatMap { it.punkte }.forEach { p ->
            assertTrue("Titel fehlt: $p", p.titel.isNotBlank())
            assertTrue("Erklärung fehlt: ${p.titel}", p.text.isNotBlank())
            assertTrue("Emoji in ${p.titel}", (p.titel + p.text).codePoints().noneMatch { it >= 0x1F000 })
        }
        assertEquals("19. Dezember 2026", Neuerungen.datumText(LocalDate.of(2026, 12, 19)))
    }
}
