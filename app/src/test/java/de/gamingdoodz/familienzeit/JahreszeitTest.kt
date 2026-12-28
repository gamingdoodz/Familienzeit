package de.gamingdoodz.familienzeit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import de.gamingdoodz.familienzeit.ui.jahreszeit.dezent
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.Jahreszeit
import de.gamingdoodz.familienzeit.ui.theme.kontrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JahreszeitTest {
    @Test fun wechseltZumRichtigenTag() {
        fun am(monat: Int, tag: Int) = Jahreszeit.am(LocalDate.of(2027, monat, tag))
        assertEquals(Jahreszeit.WEIHNACHTEN, am(1, 6))
        assertEquals(Jahreszeit.WINTER, am(1, 7))
        assertEquals(Jahreszeit.WINTER, am(2, 28))
        assertEquals(Jahreszeit.FRUEHLING, am(3, 1))
        assertEquals(Jahreszeit.FRUEHLING, am(5, 31))
        assertEquals(Jahreszeit.SOMMER, am(6, 1))
        assertEquals(Jahreszeit.HERBST, am(9, 1))
        assertEquals(Jahreszeit.HERBST, am(11, 30))
        assertEquals(Jahreszeit.WEIHNACHTEN, am(12, 1))
        assertEquals(Jahreszeit.WEIHNACHTEN, am(12, 29))
        assertEquals(Jahreszeit.SILVESTER, am(12, 30))
        assertEquals(Jahreszeit.SILVESTER, am(12, 31))
        assertEquals(Jahreszeit.SILVESTER, am(1, 1))
        assertEquals(Jahreszeit.WEIHNACHTEN, am(1, 2))
    }

    @Test fun jedeJahreszeitHatIhrDesign() {
        Jahreszeit.entries.forEach { assertEquals(it, it.design.jahreszeit) }
    }

    /** Text bleibt auf dem Hintergrund lesbar, egal welche Farbe dort gerade vorbeizieht, in jedem Design. */
    @Test fun hintergrundStoertDenTextNicht() {
        val farben = listOf(0xFF6FA8D6, 0xFFEC7FA9, 0xFFD9772B, 0xFF9A6A3A, 0xFF3E9CC4, 0xFFFFC53D, 0xFFFFFFFF, 0xFF9FDCF5, 0xFFD9A21B, 0xFFFFD777, 0xFF5468C9).map { Color(it) }
        Design.entries.forEach { d ->
            listOf(false, true).forEach { dunkel ->
                val s = d.werte.schema(dunkel)
                farben.forEach { f ->
                    val grund = dezent(f, s).compositeOver(s.surface)
                    listOf(s.onSurface, s.onSurfaceVariant, s.primary).forEach { t ->
                        val k = kontrast(t, grund)
                        assertTrue("${d.titel} ${if (dunkel) "dunkel" else "hell"}: $k auf $f", k >= 4.45f)
                    }
                }
            }
        }
    }
}
