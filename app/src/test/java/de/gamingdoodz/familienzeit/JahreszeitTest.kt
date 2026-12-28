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

    @Test fun festeKommenJedesJahrVonSelbst() {
        fun am(jahr: Int, monat: Int, tag: Int) = Jahreszeit.am(LocalDate.of(jahr, monat, tag))
        // 2027: Ostersonntag 28. März, Rosenmontag 8. Februar
        assertEquals(Jahreszeit.WINTER, am(2027, 2, 3))
        assertEquals(Jahreszeit.KARNEVAL, am(2027, 2, 4))
        assertEquals(Jahreszeit.KARNEVAL, am(2027, 2, 8))
        assertEquals(Jahreszeit.KARNEVAL, am(2027, 2, 9))
        assertEquals(Jahreszeit.WINTER, am(2027, 2, 10))
        assertEquals(Jahreszeit.WINTER, am(2027, 2, 12))
        assertEquals(Jahreszeit.VALENTINSTAG, am(2027, 2, 13))
        assertEquals(Jahreszeit.VALENTINSTAG, am(2027, 2, 14))
        assertEquals(Jahreszeit.WINTER, am(2027, 2, 15))
        assertEquals(Jahreszeit.FRUEHLING, am(2027, 3, 14))
        assertEquals(Jahreszeit.OSTERN, am(2027, 3, 15))
        assertEquals(Jahreszeit.OSTERN, am(2027, 3, 29))
        assertEquals(Jahreszeit.FRUEHLING, am(2027, 3, 30))
        assertEquals(Jahreszeit.HERBST, am(2027, 10, 24))
        assertEquals(Jahreszeit.HALLOWEEN, am(2027, 10, 25))
        assertEquals(Jahreszeit.HALLOWEEN, am(2027, 10, 31))
        assertEquals(Jahreszeit.HERBST, am(2027, 11, 1))
        // 2028: Ostersonntag 16. April, Rosenmontag 28. Februar (Schaltjahr); 2030: Rosenmontag 4. März
        assertEquals(Jahreszeit.KARNEVAL, am(2028, 2, 28))
        assertEquals(Jahreszeit.KARNEVAL, am(2028, 2, 29))
        assertEquals(Jahreszeit.OSTERN, am(2028, 4, 16))
        assertEquals(Jahreszeit.KARNEVAL, am(2030, 3, 4))
    }

    /** 2029 fällt der Valentinstag auf Aschermittwoch, der 13. ist Faschingsdienstag: das kürzere Fest geht vor. */
    @Test fun ueberschneidungen() {
        assertEquals(Jahreszeit.KARNEVAL, Jahreszeit.am(LocalDate.of(2029, 2, 12)))
        assertEquals(Jahreszeit.VALENTINSTAG, Jahreszeit.am(LocalDate.of(2029, 2, 13)))
        // Ein Geburtstag geht allem vor
        listOf(LocalDate.of(2027, 12, 24), LocalDate.of(2027, 12, 31), LocalDate.of(2027, 2, 8), LocalDate.of(2027, 7, 5)).forEach {
            assertEquals(Jahreszeit.GEBURTSTAG, Jahreszeit.am(it, geburtstag = true))
        }
    }

    @Test fun jedeJahreszeitHatIhrDesign() {
        Jahreszeit.entries.forEach { assertEquals(it, it.design.jahreszeit) }
    }

    /** Text bleibt auf dem Hintergrund lesbar, egal welche Farbe dort gerade vorbeizieht, in jedem Design. */
    @Test fun hintergrundStoertDenTextNicht() {
        val farben = listOf(0xFF6FA8D6, 0xFFEC7FA9, 0xFFD9772B, 0xFF9A6A3A, 0xFF3E9CC4, 0xFFFFC53D, 0xFFFFFFFF, 0xFF9FDCF5, 0xFFD9A21B, 0xFFFFD777, 0xFF5468C9, 0xFFF0719E, 0xFFF4B52E, 0xFF3FBFAE, 0xFFA97FE3, 0xFFD8567C, 0xFF7B5A9C).map { Color(it) }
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
