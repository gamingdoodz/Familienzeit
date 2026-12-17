package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.konto.BildschirmCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BildschirmCodeTest {
    @Test fun ausQrCode() {
        assertEquals("ABCD2345" to "0123456789abcdef", BildschirmCode.aus("https://familienzeit.valdrakor.duckdns.org/k/ABCD2345#0123456789abcdef"))
        assertEquals("ABCD2345" to null, BildschirmCode.aus("https://familienzeit.valdrakor.duckdns.org/k/ABCD2345"))
    }

    @Test fun ausAppLinkDerSeite() {
        assertEquals("ABCD2345" to "0123456789abcdef", BildschirmCode.aus("familienzeit://k/ABCD2345/0123456789abcdef"))
        assertEquals("ABCD2345" to null, BildschirmCode.aus("familienzeit://k/ABCD2345"))
    }

    @Test fun abgetippt() {
        assertEquals("ABCD2345" to null, BildschirmCode.aus("abcd-2345"))
        assertEquals("ABCD2345" to null, BildschirmCode.aus(" ABCD 2345 "))
        assertNull(BildschirmCode.aus("ABC"))
        assertNull(BildschirmCode.aus(""))
        // falscher Fingerabdruck wird ignoriert, nicht übernommen
        assertEquals("ABCD2345" to null, BildschirmCode.aus("https://x/k/ABCD2345#zzz"))
    }
}
