package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.konto.Ableitung
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Wiederherstellungscode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AbleitungTest {
    // Gleiche Werte liefert server/pb_hooks/lib.js (weitererZugang), sonst findet die Löschseite die Konten nicht
    @Test fun gleichWieAmServer() {
        assertEquals("GH2RT6TC" to "MYJLFGKAU5DK6WZC", Ableitung.zugang("ABCDEFGHJKLMNPQR", 1))
        assertEquals("D97MCUZS" to "DXESKMX6BNTVA4P8", Ableitung.zugang("ABCDEFGHJKLMNPQR", 2))
    }

    @Test fun jederPlatzEigenUndGueltig() {
        val zugaenge = (1..Ableitung.GROESSTER_PLATZ).map { Ableitung.zugang("XYZ23456789ABCDE", it) }
        assertEquals(zugaenge.size, zugaenge.toSet().size)
        for ((k, p) in zugaenge) {
            assertEquals(8, k.length)
            assertEquals(16, p.length)
            assertTrue((k + p).all { it in Wiederherstellungscode.ZEICHEN })
        }
        assertNotEquals(Ableitung.zugang("XYZ23456789ABCDE", 1), Ableitung.zugang("XYZ23456789ABCDF", 1))
    }

    @Test fun dateinamenJePlatz() {
        assertEquals("familienzeit", Familien.name("familienzeit", 0))
        assertEquals("konto_2", Familien.name("konto", 2))
    }
}
