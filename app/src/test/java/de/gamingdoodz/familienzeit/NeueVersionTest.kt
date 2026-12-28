package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion
import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion.Quelle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeueVersionTest {
    @Test
    fun buildNummerVomServer() {
        assertEquals(297, NeueVersion.buildNummer("""{"build":297}""", Quelle.APK))
        assertNull(NeueVersion.buildNummer("""{"build":0}""", Quelle.APK))
        assertNull(NeueVersion.buildNummer("<html>", Quelle.APK))
    }

    @Test
    fun playUndApkGetrennt() {
        // Die APK ist neuer als das, was Play schon anbietet: jeder bekommt nur seine Version
        val antwort = """{"build":697,"play":690}"""
        assertEquals(697, NeueVersion.buildNummer(antwort, Quelle.APK))
        assertEquals(690, NeueVersion.buildNummer(antwort, Quelle.PLAY))
        // Play bietet noch nichts an (oder nicht mehr): zählt als Antwort und führt nie zu einem Hinweis
        assertEquals(0, NeueVersion.buildNummer("""{"build":697,"play":0}""", Quelle.PLAY))
        assertFalse(NeueVersion.erinnernPlay(690, 0, 0, jetzt))
        // Der Server kennt die Angabe noch nicht
        assertNull(NeueVersion.buildNummer("""{"build":697}""", Quelle.PLAY))
    }

    @Test
    fun playHoechstensEinmalAmTag() {
        assertTrue(NeueVersion.erinnernPlay(690, 697, 0, jetzt))
        assertFalse(NeueVersion.erinnernPlay(690, 698, jetzt - 23 * stunde, jetzt))
        assertTrue(NeueVersion.erinnernPlay(690, 698, jetzt - 24 * stunde, jetzt))
        // Play hat von selbst aktualisiert
        assertFalse(NeueVersion.erinnernPlay(697, 697, 0, jetzt))
        assertFalse(NeueVersion.erinnernPlay(698, 697, 0, jetzt))
    }

    @Test
    fun quelleDerInstallation() {
        assertEquals(Quelle.PLAY, NeueVersion.quelle("com.android.vending", uploadSchluessel = false))
        assertEquals(Quelle.APK, NeueVersion.quelle(null, uploadSchluessel = true))
        assertEquals(Quelle.APK, NeueVersion.quelle("com.android.packageinstaller", uploadSchluessel = true))
        assertNull(NeueVersion.quelle(null, uploadSchluessel = false))
        assertNull(NeueVersion.quelle("com.andere.quelle", uploadSchluessel = false))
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
