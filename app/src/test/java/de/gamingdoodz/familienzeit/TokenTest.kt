package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.konto.Token
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class TokenTest {
    private fun token(exp: Long): String {
        val kopf = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"HS256"}""".toByteArray())
        val inhalt = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"id":"abc","exp":$exp,"type":"auth"}""".toByteArray())
        return "$kopf.$inhalt.unterschrift"
    }

    @Test fun ablaufLesen() {
        assertEquals(1_800_000_000L, Token.ablauf(token(1_800_000_000L)))
        assertNull(Token.ablauf("kaputt"))
        assertNull(Token.ablauf("a.!!!.c"))
    }

    @Test fun nurMitGenugRestzeitGueltig() {
        val jetzt = 1_700_000_000L
        assertTrue(Token.gueltig(token(jetzt + 7 * 86_400), jetzt))
        assertFalse(Token.gueltig(token(jetzt + 3_600), jetzt))
        assertFalse(Token.gueltig(token(jetzt - 10), jetzt))
        assertFalse(Token.gueltig("", jetzt))
    }
}
