package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Kontakte
import de.gamingdoodz.familienzeit.daten.Kontakte.Ereignis
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Geburtstage aus den Kontakten: Auswahl von Android und Kontaktdateien. Alle Namen sind erfunden. */
class KontakteTest {
    private val heute = LocalDate.of(2026, 12, 29)

    private fun karte(vararg zeilen: String, version: String = "3.0") =
        "BEGIN:VCARD\r\nVERSION:$version\r\n" + zeilen.joinToString("") { "$it\r\n" } + "END:VCARD\r\n"

    private fun lesen(text: String) = Kontakte.lesen(text.toByteArray().inputStream(), heute)
    private fun einer(vararg zeilen: String) = lesen(karte(*zeilen))!!.menschen.single()

    @Test fun datum() {
        val soll = LocalDate.of(1992, 3, 5)
        listOf("1992-03-05", "19920305", "1992-03-05T00:00:00Z", "1992-03-05 00:00:00", "5. März 1992", "05.03.1992").forEach { assertEquals(it, soll to true, Kontakte.datum(it, heute)) }
        // Ohne Jahr, Apples 1604, unmögliche Jahre
        listOf("--03-05", "--0305", "1604-03-05", "0000-03-05", "2092-03-05").forEach { assertEquals(it, LocalDate.of(2026, 3, 5) to false, Kontakte.datum(it, heute)) }
        assertEquals(LocalDate.of(2024, 2, 29) to false, Kontakte.datum("--02-29", heute))
        listOf("", "1992", "1992-13-05", "--02-31", "Frühling").forEach { assertNull(it, Kontakte.datum(it, heute)) }
    }

    @Test fun kontaktdatei() {
        val d = lesen(
            karte("N:Berger;Nora;;;", "FN:Nora Berger", "TEL;CELL:0170 000000", "PHOTO;ENCODING=b;TYPE=JPEG:AAAA", " BBBB=", " BDAY:x", "BDAY:1992-03-05") +
                karte("N:Sommer;Tim;;;", "FN:Tim Sommer") +
                karte("N:Winter;Lotte;;;", "BDAY:--12-12", version = "4.0"),
        )!!
        assertEquals(1, d.unvollstaendig)
        assertEquals(listOf("Nora Berger", "Lotte Winter"), d.menschen.map { it.anzeige })
        assertEquals(listOf(true, false), d.menschen.map { it.jahrBekannt })
    }

    @Test fun schreibweisen() {
        assertEquals("Jörg Müller", einer("FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:J=C3=B6rg M=", "=C3=BCller", "BDAY:1980-01-02").anzeige)
        assertEquals("Lena Berger", einer("item1.FN:Lena", "  Berger", "item2.BDAY;VALUE=date;X-APPLE-OMIT-YEAR=1604:1604-05-01").anzeige)
        assertEquals("Nora Berger", einer("FN:Nora\\, Berger", "BDAY;X=\"a:b\":19920305").anzeige)
    }

    @Test fun keineKontaktdatei() {
        listOf("", "BEGIN:VCALENDAR\r\nEND:VCALENDAR", "0 HEAD\n1 CHAR UTF-8", "Milch\nBrot").forEach { assertNull(it, lesen(it)) }
    }

    @Test fun namen() {
        mapOf(
            "Oma" to "Oma", "Nora ❤️" to "Nora", "Lena (Kita)" to "Lena", "Nora Schule" to "Nora",
            "Anna Maria Lena von Hohenstein" to "Anna Maria Lena von", "Dr. Paul Berger" to "Dr Paul Berger",
        ).forEach { (roh, soll) -> assertEquals(roh, soll, Geburtstage.kontaktname(roh)) }
        assertNull(Geburtstage.kontaktname("0170 000000"))
    }

    @Test fun auswahlVonAndroid() {
        val d = Kontakte.ausEreignissen(
            listOf(
                // Zwei Konten: einmal ohne, einmal mit Jahr
                Ereignis("a", "Nora Berger", "--03-05", true),
                Ereignis("a", "Nora Berger", "1992-03-05", true),
                Ereignis("a", "Nora Berger", "2015-07-07", false),
                Ereignis("b", "Tim Sommer", "2010-05-01", false),
                Ereignis("c", "nora berger", "--03-05", true),
            ),
            heute,
        )
        assertEquals(1, d.unvollstaendig)
        assertEquals(LocalDate.of(1992, 3, 5), d.menschen.single().geburt)
    }

    @Test fun inDenKalender() {
        val da = Kalenderdaten(
            listOf(Person("p", "Mia", 2, geburtstag = LocalDate.of(2019, 1, 10))),
            listOf(
                Termin("a", "Geburtstag Paul Berger", LocalDate.of(2024, 2, 2), wiederholung = Wiederholung.JAEHRLICH),
                Termin("b", "Geburtstag Lotte Winter", LocalDate.of(1955, 12, 12), notiz = "Geboren 1955", wiederholung = Wiederholung.JAEHRLICH),
            ),
        )
        val d = lesen(
            karte("FN:Mia Herbst", "BDAY:--01-10") + karte("FN:Paul Berger", "BDAY:1961-02-02") + karte("FN:Lotte Winter", "BDAY:--12-12") +
                karte("FN:Nora Berger", "BDAY:--03-05") + karte("FN:Tim Sommer", "BDAY:2001-04-30"),
        )!!
        val e = Stammbaum.eintraege(d, da, heute)
        assertEquals(
            mapOf(
                "Mia Herbst" to Stammbaum.Stand.FAMILIE, "Paul Berger" to Stammbaum.Stand.ERGAENZT, "Lotte Winter" to Stammbaum.Stand.DA,
                "Nora Berger" to Stammbaum.Stand.NEU, "Tim Sommer" to Stammbaum.Stand.NEU,
            ),
            e.associate { it.name to it.stand },
        )
        val u = Uebernahme.umwandeln(Stammbaum.fremde(e.filter { it.vorgewaehlt }), da, heute = heute)
        assertEquals(1, u.ergaenzt.size)
        val neu = Uebernahme.vorschau(u.termine, heute).associateBy { it.geburtstagName }
        assertEquals(setOf("Nora Berger", "Tim Sommer"), neu.keys)
        // Ohne Jahr kein Alter, statt eines falschen
        assertNull(neu["Nora Berger"]!!.alter)
        assertEquals(LocalDate.of(2027, 3, 5), neu["Nora Berger"]!!.beginn)
        assertEquals(26, neu["Tim Sommer"]!!.alter)
        assertTrue(u.termine.all { it.wiederholung == Wiederholung.JAEHRLICH && Geburtstage.jahr(it) != 2026 })
    }
}
