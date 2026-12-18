package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.konto.GeraetVerbinden
import de.gamingdoodz.familienzeit.konto.Mitglied
import de.gamingdoodz.familienzeit.konto.Rolle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeraetVerbindenTest {
    private val code = "ABCDEFGHJKLMNPQRSTUVWXYZ"

    @Test fun qrHinUndZurueck() {
        val qr = GeraetVerbinden.qrText("ABCD-EFGH-JKLM-NPQR-STUV-WXYZ")
        assertEquals("FAMILIENZEIT-KONTO:$code", qr)
        assertEquals(code, GeraetVerbinden.codeAus(qr))
        assertEquals(code, GeraetVerbinden.codeAus("  familienzeit-konto:abcd efgh jklm npqr stuv wxyz \n"))
    }

    @Test fun nackterCodeGehtAuch() {
        assertEquals(code, GeraetVerbinden.codeAus("ABCD-EFGH-JKLM-NPQR-STUV-WXYZ"))
    }

    @Test fun anderesWirdNichtGelesen() {
        assertNull(GeraetVerbinden.codeAus("https://familienzeit.valdrakor.duckdns.org/e/K7PM3QXR"))
        assertNull(GeraetVerbinden.codeAus("FAMILIENZEIT-KONTO:ABCD"))
        assertNull(GeraetVerbinden.codeAus("Hallo, das ist ein Satz mit vielen Buchstaben"))
        assertNull(GeraetVerbinden.codeAus("ABCD-EFGH-JKLM-NPQR-STUV-WXY0")) // 0 gibt es im Code nicht
        assertNull(GeraetVerbinden.codeAus(""))
    }

    @Test fun gleicherNameOhneGrossKleinUndLeerzeichen() {
        assertTrue(GeraetVerbinden.gleicherName("Manfred", "  manfred "))
        assertTrue(GeraetVerbinden.gleicherName("Anna  Lena", "anna lena"))
        assertFalse(GeraetVerbinden.gleicherName("Manfred", "Manuela"))
        assertFalse(GeraetVerbinden.gleicherName("", " "))
    }

    @Test fun namensgleicheOhneMichSelbst() {
        val mitglieder = listOf(
            Mitglied("ich", "Manfred", Rolle.ERWACHSENER),
            Mitglied("alt", "manfred", Rolle.ERWACHSENER),
            Mitglied("kev", "Kev", Rolle.ERSTELLER),
        )
        assertEquals(listOf("alt"), GeraetVerbinden.namensgleiche(mitglieder, "ich", "Manfred").map { it.id })
        assertTrue(GeraetVerbinden.namensgleiche(mitglieder, "ich", "Lena").isEmpty())
    }
}
