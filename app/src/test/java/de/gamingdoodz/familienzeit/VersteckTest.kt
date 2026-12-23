package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.ui.versteck.Spass
import de.gamingdoodz.familienzeit.ui.versteck.Tippzaehler
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Versteckte Überraschungen: wann sie kommen und wann nicht. */
class VersteckTest {
    @Test fun nurSchnelleTippsZaehlen() {
        val z = Tippzaehler(3, pause = 700)
        assertFalse(z.tipp(0))
        assertFalse(z.tipp(300))
        assertTrue(z.tipp(600))
        // Danach von vorn
        assertFalse(z.tipp(900))
        assertFalse(z.tipp(1200))
        // Zu lange gewartet
        assertFalse(z.tipp(3000))
        assertFalse(z.tipp(3300))
        z.vergessen()
        assertFalse(z.tipp(3600))
        assertFalse(z.tipp(3900))
        assertTrue(z.tipp(4200))
    }

    @Test fun suchwoerterNurGanz() {
        assertEquals(Spass.KONFETTI, Versteck.zumWort(" konfetti "))
        assertEquals(Spass.FEUERWERK, Versteck.zumWort("Feuerwerk"))
        assertEquals(Spass.SCHNEE, Versteck.zumWort("SCHNEE"))
        assertNull(Versteck.zumWort(""))
        assertNull(Versteck.zumWort("Schneeanzug"))
        assertNull(Versteck.zumWort("Turnen"))
    }

    @Test fun passendZumTag() {
        fun am(monat: Int, tag: Int, geburtstag: Boolean = false) = Versteck.zumTag(LocalDate.of(2027, monat, tag), geburtstag)
        assertEquals(Spass.FEUERWERK, am(1, 1))
        assertEquals(Spass.FEUERWERK, am(12, 31))
        assertEquals(Spass.SCHNEE, am(12, 24))
        assertEquals(Spass.SCHNEE, am(2, 28))
        assertEquals(Spass.BLUETEN, am(3, 1))
        assertEquals(Spass.SEIFENBLASEN, am(8, 31))
        assertEquals(Spass.LAUB, am(10, 5))
        assertEquals(Spass.BALLONS, am(10, 5, geburtstag = true))
        assertEquals(Spass.BALLONS, am(1, 1, geburtstag = true))
    }
}
