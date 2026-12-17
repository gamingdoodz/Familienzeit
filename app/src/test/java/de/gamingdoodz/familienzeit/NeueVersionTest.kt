package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NeueVersionTest {
    @Test
    fun buildNummerAusTitel() {
        assertEquals(297, NeueVersion.buildNummer("Testversion (Build 297)"))
        assertNull(NeueVersion.buildNummer("Testversion"))
    }
}
