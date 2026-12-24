package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeueVersionTest {
    @Test
    fun buildNummerVomServer() {
        assertEquals(297, NeueVersion.buildNummer("""{"build":297}"""))
        assertNull(NeueVersion.buildNummer("""{"build":0}"""))
        assertNull(NeueVersion.buildNummer("<html>"))
    }

    private val stunde = 60L * 60 * 1000
    private val jetzt = 1_800_000_000_000

    @Test
    fun jedeNeueVersionSofort() {
        // Gerade eben an 598 erinnert, jetzt liegt 604 bereit
        assertTrue(NeueVersion.erinnern(590, 604, gezeigterBuild = 598, gezeigtUm = jetzt - stunde, jetzt = jetzt))
        // Noch nie etwas gezeigt, auch mit dem Zeitpunkt aus einer älteren App-Version
        assertTrue(NeueVersion.erinnern(590, 604, 0, 0, jetzt))
        assertTrue(NeueVersion.erinnern(590, 604, 0, jetzt - stunde, jetzt))
    }

    @Test
    fun dieselbeVersionEinmalAmTag() {
        assertFalse(NeueVersion.erinnern(590, 604, 604, jetzt - 23 * stunde, jetzt))
        assertTrue(NeueVersion.erinnern(590, 604, 604, jetzt - 24 * stunde, jetzt))
        // Uhr wurde zurückgestellt
        assertTrue(NeueVersion.erinnern(590, 604, 604, jetzt + 48 * stunde, jetzt))
    }

    @Test
    fun aktuelleVersionOhneHinweis() {
        assertFalse(NeueVersion.erinnern(604, 604, 0, 0, jetzt))
        assertFalse(NeueVersion.erinnern(605, 604, 0, 0, jetzt))
        assertFalse(NeueVersion.erinnern(590, 0, 0, 0, jetzt))
    }

    @Test
    fun nurVonHandInstalliert() {
        assertTrue(NeueVersion.vonHand(null, uploadSchluessel = true))
        assertTrue(NeueVersion.vonHand("com.android.packageinstaller", uploadSchluessel = true))
        assertFalse(NeueVersion.vonHand("com.android.vending", uploadSchluessel = true))
        assertFalse(NeueVersion.vonHand("com.android.vending", uploadSchluessel = false))
        assertFalse(NeueVersion.vonHand(null, uploadSchluessel = false))
    }
}
