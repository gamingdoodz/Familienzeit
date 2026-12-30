package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Ergaenzen
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.HandyKalender
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Import von Geburtstagen vor 1970 und von langen Titeln. */
class AlteGeburtstageTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val heute = LocalDate.of(2026, 12, 30)

    private fun importieren(vararg termine: String, vorhanden: List<Termin> = emptyList()): Uebernahme.Ergebnis {
        val ics = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\n" + termine.joinToString("") { "BEGIN:VEVENT\r\n$it\r\nEND:VEVENT\r\n" } + "END:VCALENDAR\r\n"
        return Uebernahme.umwandeln(Ics.lesen(ics, berlin).termine, Kalenderdaten(emptyList(), vorhanden), heute = heute, zone = berlin)
    }

    private fun jaehrlich(titel: String, tag: String, regel: String = "FREQ=YEARLY") =
        "SUMMARY:$titel\r\nDTSTART;VALUE=DATE:$tag\r\nRRULE:$regel"

    private fun anzeige(t: Termin) = Uebernahme.vorschau(listOf(t), heute).single().titel

    @Test fun echterBeginnVor1970() {
        val t = importieren(jaehrlich("Geburtstag Helga Winter", "19590809")).termine.single()
        assertEquals(LocalDate.of(1959, 8, 9), t.beginn)
        assertEquals("Helga Winter wird 68", anzeige(t))
    }

    /** Manche Kalender schreiben 1970 (Schaltjahr 1972), wenn das Jahr davor liegt oder fehlt. */
    @Test fun platzhalter1970IstKeinGeburtsjahr() {
        val t = importieren(jaehrlich("Geburtstag Helga Winter", "19700809")).termine.single()
        assertNull(t.notiz)
        assertEquals("Helga Winter hat Geburtstag", anzeige(t))
        assertEquals("Werner hat Geburtstag", anzeige(importieren(jaehrlich("🎂 Werner", "19720229")).termine.single()))
        assertEquals("Werner wird 55", anzeige(importieren(jaehrlich("🎂 Werner", "19720301")).termine.single()))
        // Steht das Jahr dabei, gilt es, auch 1970
        assertEquals("Helga Winter wird 79", anzeige(importieren(jaehrlich("🎂 Helga Winter (1948)", "19700809")).termine.single()))
        assertEquals("Gerda wird 57", anzeige(importieren(jaehrlich("🎂 Gerda (1970)", "19700809")).termine.single()))
    }

    @Test fun begrenzteReiheAbFrueh() {
        val t = importieren(jaehrlich("Geburtstag Helga Winter", "19590809", "FREQ=YEARLY;COUNT=100")).termine.single()
        assertEquals("Helga Winter wird 68", anzeige(t))
    }

    /** Outlook rechnet Mitternacht auch in Jahren mit Sommerzeit, in denen es bei uns keine gab. */
    @Test fun ganzerTagAlsZeitpunkt() {
        for (von in listOf("19590808T220000Z" to "19590809T220000Z", "19590808T230000Z" to "19590809T230000Z")) {
            val t = importieren("SUMMARY:Geburtstag Helga Winter\r\nDTSTART:${von.first}\r\nDTEND:${von.second}\r\nRRULE:FREQ=YEARLY").termine.single()
            assertTrue(t.ganztaegig && !t.mehrtaegig)
            assertEquals(LocalDate.of(1959, 8, 9), t.beginn)
        }
    }

    /** Handy-Kalender: Zeitpunkte vor 1970 sind negativ, manche Apps nehmen Mitternacht hier statt in UTC. */
    @Test fun handyKalenderVor1970() {
        val tag = LocalDate.of(1959, 8, 9)
        val utc = tag.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        assertTrue(utc < 0)
        for (stunden in listOf(0, -1, -2, 5)) assertEquals(tag, HandyKalender.zeit(utc + stunden * 3_600_000L, true, berlin).tag)
    }

    private val falsch = Termin("h", "Geburtstag Helga Winter", LocalDate.of(1970, 8, 9), notiz = "Geboren 1970\nmag Kuchen", wiederholung = Wiederholung.JAEHRLICH)

    @Test fun nochmalImportierenBerichtigt() {
        val e = importieren(jaehrlich("Geburtstag Helga Winter", "19590809"), vorhanden = listOf(falsch))
        assertTrue(e.termine.isEmpty() && e.vielleicht.isEmpty())
        val x = e.ergaenzt.single()
        assertEquals("Geboren 1959\nmag Kuchen", x.nachher.notiz)
        assertEquals(listOf("Geburtsjahr 1959 statt 1970"), Ergaenzen.inWorten(x, emptyList()))
        assertEquals("Helga Winter wird 68", anzeige(x.nachher))
        assertEquals(falsch, Ergaenzen.zuruecknehmen(x, x.nachher))
        val nochmal = importieren(jaehrlich("Geburtstag Helga Winter", "19590809"), vorhanden = listOf(x.nachher))
        assertTrue(nochmal.ergaenzt.isEmpty() && nochmal.termine.isEmpty())
    }

    @Test fun richtigesJahrBleibt() {
        // Quelle weiß es auch nicht, oder das vorhandene Jahr ist kein Platzhalter
        assertTrue(importieren(jaehrlich("Geburtstag Helga Winter", "19700809"), vorhanden = listOf(falsch)).ergaenzt.isEmpty())
        val sicher = falsch.copy(beginn = LocalDate.of(1961, 8, 9), ende = LocalDate.of(1961, 8, 9), notiz = "Geboren 1961")
        assertTrue(importieren(jaehrlich("Geburtstag Helga Winter", "19590809"), vorhanden = listOf(sicher)).ergaenzt.isEmpty())
        assertEquals(1970, Geburtstage.jahr(falsch))
    }

    /** Nur der Name als Titel, die Reihe beginnt jetzt in einem anderen Jahr: nicht still ein zweites Mal. */
    @Test fun gleicheReiheMitAnderemBeginnIstVielleichtDa() {
        val da = Termin("h", "Helga Winter", LocalDate.of(1970, 8, 9), wiederholung = Wiederholung.JAEHRLICH)
        val e = importieren(jaehrlich("Helga Winter", "19590809"), vorhanden = listOf(da))
        assertTrue(e.termine.isEmpty())
        assertEquals("h", e.vielleicht.single().vorhanden.id)
    }

    @Test fun langerTitelGehtNichtVerloren() {
        val lang = "Elternabend der Klasse 3b mit Wahl der Elternvertretung, Planung der Klassenfahrt, Besprechung des Sommerfests und danach gemeinsames Aufräumen im Klassenzimmer"
        val zeile = "SUMMARY:${lang.replace(",", "\\,")}\r\nDTSTART;VALUE=DATE:20270112\r\nDESCRIPTION:Stifte mitbringen"
        val t = importieren(zeile).termine.single()
        assertEquals(lang.take(120), t.titel)
        assertEquals("$lang\n\nStifte mitbringen", t.notiz)
        // Früher gekürzt übernommen: der ganze Text kommt beim nächsten Import dazu, nichts doppelt
        val e = importieren(zeile, vorhanden = listOf(t.copy(id = "a", notiz = null)))
        assertTrue(e.termine.isEmpty() && e.vielleicht.isEmpty())
        assertEquals(t.notiz, e.ergaenzt.single().nachher.notiz)
        assertNull(importieren("SUMMARY:Zahnarzt\r\nDTSTART;VALUE=DATE:20270112").termine.single().notiz)
    }

    private fun erkannt(titel: String, notiz: String? = null, jahr: Int = 2027) = Geburtstage.erkennen(titel, notiz, LocalDate.of(jahr, 1, 9))

    @Test fun kurzeUndLangeJahrgaenge() {
        val werner = Geburtstage.Treffer("Winter Werner", 1946)
        for (zusatz in listOf(
            "Jg. 46", "Jg 46", "Jg.46", "jg. 1946", "Jg 1946", "Jahrgang 46", "Jahrgang 1946", "(Jg. 46)", "geb. 1946", "geb. 46", "geboren 1946",
            "*1946", "* 1946", "*46", "(*1946)", "geb. 9.1.1946", "geb. 09.01.46", "*09.01.1946", "'46",
        )) {
            assertEquals(zusatz, werner, erkannt("Geburtstag Winter Werner $zusatz"))
            assertEquals(zusatz, werner, erkannt("Geburtstag Winter Werner $zusatz", jahr = 1946))
        }
        assertEquals(Geburtstage.Treffer("Mia", 2015), erkannt("Geburtstag Mia Jg. 15"))
        // Ohne Jahr bleibt vom Hinweis nichts im Namen, ein Tag ist kein Jahr
        assertEquals(Geburtstage.Treffer("Winter Werner", null), erkannt("Geburtstag Winter Werner Jg."))
        assertNull(erkannt("Geburtstag Werner", "geb. 12. Januar")!!.jahr)
        assertNull(erkannt("Geburtstag Werner", "geb. 12.1.")!!.jahr)
        assertEquals("Jgor", erkannt("Geburtstag Jgor")!!.name)
        // Auch in der Notiz, auch nur die Zahl
        for (notiz in listOf("1946", "1946\nmag Kuchen", "Jg. 46", "geb. 9.1.46", "*1946")) assertEquals(notiz, 1946, erkannt("Geburtstag Werner", notiz)!!.jahr)
        assertNull(erkannt("Geburtstag Werner", "Haus Nr. 1946")!!.jahr)
    }

    @Test fun jahrgangImTitelUndJahrInDerNotiz() {
        val zeile = jaehrlich("Geburtstag Winter Werner Jg. 46", "20270112") + "\r\nDESCRIPTION:1946"
        val t = importieren(zeile).termine.single()
        assertEquals("Geburtstag Winter Werner", t.titel)
        assertEquals("Geboren 1946", t.notiz)
        assertEquals("Winter Werner wird 81", anzeige(t))
    }

    /** So legte es die App bis Version 779 an. */
    @Test fun falschAngelegterJahrgangWirdBerichtigt() {
        val da = Termin("w", "Geburtstag Winter Werner Jg", LocalDate.of(2027, 1, 12), notiz = "1946", wiederholung = Wiederholung.JAEHRLICH)
        assertEquals("Winter Werner wird 81", anzeige(da))
        val e = importieren(jaehrlich("Geburtstag Winter Werner Jg. 46", "20270112") + "\r\nDESCRIPTION:1946", vorhanden = listOf(da))
        assertTrue(e.termine.isEmpty() && e.vielleicht.isEmpty())
        // Beim Abgleich räumt die App ihn von selbst auf
        val sauber = Geburtstage.ordnen(listOf(da), emptyList(), heute).behalten.single()
        assertEquals("Geburtstag Winter Werner" to "Geboren 1946", sauber.titel to sauber.notiz)
        assertEquals("w", sauber.id)
        assertTrue(Geburtstage.ordnen(listOf(sauber), emptyList(), heute).behalten.isEmpty())
        // Ohne Jahr in der Notiz ergänzt es der Import
        val ohne = importieren(jaehrlich("Geburtstag Winter Werner Jg. 46", "20270112"), vorhanden = listOf(da.copy(notiz = null)))
        assertTrue(ohne.termine.isEmpty() && ohne.vielleicht.isEmpty())
        assertEquals("Geboren 1946", ohne.ergaenzt.single().nachher.notiz)
    }

    /** Das Jahr steht im Datum: gilt immer, egal was im Titel und in der Notiz steht. */
    @Test fun jahrAusDemDatum() {
        for (zusatz in listOf("", " Jg. 46", " Jg.")) {
            for (notiz in listOf("", "\r\nDESCRIPTION:1946")) {
                val t = importieren(jaehrlich("Geburtstag Winter Werner$zusatz", "19460112") + notiz).termine.single()
                assertEquals("Winter Werner wird 81", anzeige(t))
                assertEquals("Geboren 1946", t.notiz)
            }
        }
    }

    @Test fun umstaendlicheRegelBehaeltDasJahr() {
        for (regel in listOf("FREQ=MONTHLY;INTERVAL=12", "FREQ=YEARLY;BYYEARDAY=12", "FREQ=YEARLY;BYMONTH=1;BYMONTHDAY=12;BYSETPOS=1")) {
            val t = importieren(jaehrlich("Geburtstag Winter Werner", "19460112", regel)).termine.single()
            assertEquals(regel, "Winter Werner wird 81", anzeige(t))
        }
    }
}
