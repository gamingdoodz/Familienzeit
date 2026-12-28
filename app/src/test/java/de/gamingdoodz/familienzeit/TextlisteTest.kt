package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.KalenderLink
import de.gamingdoodz.familienzeit.daten.Textliste
import de.gamingdoodz.familienzeit.daten.Umzug
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Listen aus anderen Apps als Text, Kalender-Links und die Umzugs-Anleitungen. */
class TextlisteTest {
    @Test fun einfacheZeilen() {
        val e = Textliste.lesen("Milch\nBrot\n\n6 Eier\n")
        assertEquals(listOf("Milch", "Brot", "6 Eier"), e.eintraege)
        assertEquals(0, e.abgehakt)
    }

    @Test fun aufzaehlungUndKaestchen() {
        val e = Textliste.lesen("• Milch\n- Brot\n* Butter\n1. Äpfel\n2) Birnen\n☐ Käse\n- [ ] Joghurt\n[ ] Saft")
        assertEquals(listOf("Milch", "Brot", "Butter", "Äpfel", "Birnen", "Käse", "Joghurt", "Saft"), e.eintraege)
    }

    @Test fun abgehaktesBleibtWeg() {
        val e = Textliste.lesen("☐ Milch\n☑ Brot\n✅ Eier\n- [x] Butter\n✓ Salz\n~~Zucker~~\n☐ Mehl")
        assertEquals(listOf("Milch", "Mehl"), e.eintraege)
        assertEquals(5, e.abgehakt)
    }

    @Test fun ueberschriftLinksUndWerbung() {
        val text = """
            Einkaufsliste Zuhause
            Milch
            Brot
            Drogerie:
            Zahnpasta
            https://example.com/liste/123
            Gesendet mit Meine Listen-App
        """.trimIndent()
        val e = Textliste.lesen(text)
        assertEquals(listOf("Milch", "Brot", "Zahnpasta"), e.eintraege)
        assertEquals("Einkaufsliste Zuhause", e.titel)
    }

    @Test fun eineZeileMitKommas() {
        assertEquals(listOf("Milch", "Brot", "6 Eier"), Textliste.lesen("Milch, Brot, 6 Eier").eintraege)
        // Mehrere Zeilen: Kommas bleiben im Eintrag
        assertEquals(listOf("Äpfel, rot", "Brot"), Textliste.lesen("Äpfel, rot\nBrot").eintraege)
    }

    @Test fun doppelteUndLeeres() {
        val e = Textliste.lesen("Milch\nmilch\n🛒\n---\nMILCH!\nBrot")
        assertEquals(listOf("Milch", "Brot"), e.eintraege)
    }

    @Test fun kommazahlenSindKeineNummern() {
        assertEquals(listOf("1.5 l Milch"), Textliste.lesen("1.5 l Milch").eintraege)
    }

    @Test fun mengen() {
        assertEquals("Milch" to "2 l", Textliste.artikel("Milch (2 l)"))
        assertEquals("Eier" to "10", Textliste.artikel("Eier – 10"))
        assertEquals("Milch" to "2 l", Textliste.artikel("2 l Milch"))
        assertEquals("Brot (dunkel)", Textliste.artikel("Brot (dunkel)").first)
    }

    @Test fun kalenderErkennen() {
        assertTrue(Textliste.istKalender("BEGIN:VCALENDAR\nVERSION:2.0\nEND:VCALENDAR"))
        assertFalse(Textliste.istKalender("Milch\nBrot"))
    }

    @Test fun linksNormalisieren() {
        assertEquals("https://p01-caldav.icloud.com/published/2/abc", KalenderLink.normalisieren("webcal://p01-caldav.icloud.com/published/2/abc"))
        assertEquals("https://example.com/a.ics", KalenderLink.normalisieren("http://example.com/a.ics"))
        assertEquals("https://example.com/a.ics", KalenderLink.normalisieren(" <https://example.com/a.ics> "))
        assertEquals("https://example.com/a.ics", KalenderLink.normalisieren("Hier mein Kalender: https://example.com/a.ics"))
        assertEquals("https://rest.cozi.com/api/ext/1103/abc/icalendar/feed/feed.ics", KalenderLink.normalisieren("rest.cozi.com/api/ext/1103/abc/icalendar/feed/feed.ics"))
        assertNull(KalenderLink.normalisieren("Milch"))
        assertNull(KalenderLink.normalisieren(""))
        assertNull(KalenderLink.normalisieren("ftp://example.com/a.ics"))
    }

    @Test fun linkImText() {
        assertEquals("webcal://example.com/k.ics", KalenderLink.finden("Abonnier das: webcal://example.com/k.ics."))
        assertNull(KalenderLink.finden("Schau mal https://example.com/rezept"))
        assertEquals("https://example.com/rezept", KalenderLink.finden("Schau mal https://example.com/rezept", jeder = true))
    }

    @Test fun anleitungen() {
        assertTrue(Umzug.APPS.map { it.schluessel }.toSet().size == Umzug.APPS.size)
        Umzug.APPS.forEach { a ->
            assertTrue(a.name, a.teile.isNotEmpty())
            a.anleitungen.forEach { (teil, anl) ->
                assertTrue("${a.name} $teil", anl.schritte.isNotEmpty())
                if (teil != Umzug.Teil.TERMINE) assertEquals(Umzug.Weg.TEXT, anl.weg)
            }
        }
        assertEquals(Umzug.Weg.LINK, Umzug.app("familywall")!!.anleitungen[Umzug.Teil.TERMINE]!!.weg)
        assertTrue(Umzug.KACHELN.none { it.schluessel == Umzug.ANDERE })
        assertEquals(Umzug.Weg.KEINER, Umzug.app("timetree")!!.anleitungen[Umzug.Teil.TERMINE]!!.weg)
    }
}
