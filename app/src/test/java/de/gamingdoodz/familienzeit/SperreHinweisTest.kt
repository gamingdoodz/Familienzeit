package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.ui.einstellungen.zeigeSperreHinweis
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SperreHinweisTest {
    private val tag = 24 * 3600 * 1000L

    @Test fun nurOhneSperreUndNichtAmErstenTag() {
        assertTrue(zeigeSperreHinweis(sperreFehlt = true, hatFamilie = true, installiertSeit = tag, weggetippt = false))
        assertFalse(zeigeSperreHinweis(sperreFehlt = false, hatFamilie = true, installiertSeit = tag, weggetippt = false))
        assertFalse(zeigeSperreHinweis(sperreFehlt = true, hatFamilie = false, installiertSeit = tag, weggetippt = false))
        assertFalse(zeigeSperreHinweis(sperreFehlt = true, hatFamilie = true, installiertSeit = tag - 1, weggetippt = false))
        assertFalse(zeigeSperreHinweis(sperreFehlt = true, hatFamilie = true, installiertSeit = tag, weggetippt = true))
    }
}
