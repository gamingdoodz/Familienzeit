package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.daten.AboGeheimnis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class AboGeheimnisTest {
    private val g = "abcdefghijklmnopqrstuvwxyz0123456789abcd"

    /** Muss zu server/pb_hooks/abogeheimnis.js passen, sonst findet oder öffnet der Server nichts. */
    @Test fun rechnetWieDerServer() {
        assertEquals("3b807f38098d2613f27ee3cd8f6a2f5b560441cf40f54611f4323327ca7ea4ed", AboGeheimnis.kennung(g))
        val roh = Base64.getDecoder().decode(AboGeheimnis.verschliessen(g, "Turnen – Halle Süd"))
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec("c9754f24faa101528f79c4baaf481b0d".toByteArray(), "AES"), GCMParameterSpec(128, roh, 0, 12))
        assertEquals("Turnen – Halle Süd", String(c.doFinal(roh, 12, roh.size - 12), Charsets.UTF_8))
    }

    @Test fun jederLinkIstAnders() {
        val a = AboGeheimnis.neu()
        assertTrue(Regex("[a-z0-9]{40}").matches(a))
        assertNotEquals(a, AboGeheimnis.neu())
        assertNotEquals(AboGeheimnis.verschliessen(a, "x"), AboGeheimnis.verschliessen(a, "x"))
        assertEquals(AboGeheimnis.pruefwert(a, "x"), AboGeheimnis.pruefwert(a, "x"))
        assertNotEquals(AboGeheimnis.pruefwert(a, "x"), AboGeheimnis.pruefwert(g, "x"))
    }

    @Test fun geheimnisAusDerAdresse() {
        assertEquals(g, AboGeheimnis.ausAdresse("https://familienzeit-app.duckdns.org/abo/$g.ics"))
        assertEquals(g, AboGeheimnis.ausAdresse("https://example.org/abo/$g.ics"))
        assertNull(AboGeheimnis.ausAdresse("https://example.org/abo/kurz.ics"))
        assertNull(AboGeheimnis.ausAdresse("https://example.org/"))
    }

    @Test fun ablauf() {
        val jetzt = Instant.parse("2026-12-27T10:00:00Z")
        assertFalse(Abo.Link("", "u").abgelaufen(jetzt))
        assertFalse(Abo.Link("", "u", bis = jetzt.plusSeconds(60)).abgelaufen(jetzt))
        assertTrue(Abo.Link("", "u", bis = jetzt).abgelaufen(jetzt))
    }
}
