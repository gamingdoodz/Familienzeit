package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NeueVersionTest {
    @Test
    fun buildNummerVomServer() {
        assertEquals(297, NeueVersion.buildNummer("""{"build":297}"""))
        assertNull(NeueVersion.buildNummer("""{"build":0}"""))
        assertNull(NeueVersion.buildNummer("<html>"))
    }
}
