package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Regel
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ImportExportTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val heute = LocalDate.of(2026, 12, 13)
    private val lena = Person("p1", "Lena", 0)
    private val mama = Person("p2", "Mama", 1)
    private val daten = Kalenderdaten(listOf(lena, mama), emptyList())

    private fun lesen(ics: String, vorhanden: Kalenderdaten = daten, nurKommende: Boolean = true) =
        Uebernahme.umwandeln(Ics.lesen(ics, berlin).termine, vorhanden, nurKommende = nurKommende, heute = heute, zone = berlin)

    private fun kalender(vararg termine: String) =
        "BEGIN:VCALENDAR\r\nVERSION:2.0\r\n" + termine.joinToString("") { "BEGIN:VEVENT\r\n$it\r\nEND:VEVENT\r\n" } + "END:VCALENDAR\r\n"

    @Test fun hinUndZurueck() {
        val t = Termin(
            id = "abc", titel = "Turnen, mit; Ball\\Netz", beginn = LocalDate.of(2026, 12, 15),
            von = LocalTime.of(15, 0), bis = LocalTime.of(16, 30), personen = listOf("p1"),
            ort = "Turnhalle Süd", notiz = "Turnbeutel 🎒 nicht vergessen\nund Wasser", bringt = "p2", holtAb = "p1",
            wiederholung = Wiederholung.WOECHENTLICH, wiederholenBis = LocalDate.of(2027, 6, 29),
            ausgelassen = setOf(LocalDate.of(2026, 12, 29)), erinnerungen = listOf(15, 60),
        )
        val u = Termin(id = "def", titel = "Urlaub Ostsee", beginn = LocalDate.of(2027, 7, 1), ende = LocalDate.of(2027, 7, 14), erinnerungen = listOf(1440))
        val ics = Ics.schreiben(listOf(t, u), daten, "Familie Test", geburtstage = listOf(lena.copy(geburtstag = LocalDate.of(2019, 3, 3))), zone = berlin)
        // Alle Zeilen höchstens 75 Bytes
        ics.split("\r\n").forEach { assertTrue(it, it.toByteArray().size <= 75) }
        val datei = Ics.lesen(ics, berlin)
        assertEquals("Familie Test", datei.name)
        assertEquals(3, datei.termine.size)
        val e = Uebernahme.umwandeln(datei.termine, Kalenderdaten(listOf(lena, mama), emptyList()), heute = heute, zone = berlin)
        assertEquals(1, e.geburtstage)
        assertEquals(2, e.termine.size)
        val t2 = e.termine[0]
        assertEquals(t.copy(id = ""), t2)
        val u2 = e.termine[1]
        assertEquals(u.copy(id = ""), u2)
    }

    @Test fun googleExport() {
        val ics = """
            BEGIN:VCALENDAR
            PRODID:-//Google Inc//Google Calendar 70.9054//EN
            X-WR-CALNAME:Familie
            X-WR-TIMEZONE:Europe/Berlin
            BEGIN:VEVENT
            DTSTART;TZID=Europe/Berlin:20261216T080000
            DTEND;TZID=Europe/Berlin:20261216T120000
            RRULE:FREQ=WEEKLY;WKST=MO;BYDAY=MO,WE,FR;UNTIL=20270131T225959Z
            EXDATE;TZID=Europe/Berlin:20261225T080000
            UID:abc@google.com
            SUMMARY:Kita
            DESCRIPTION:Bitte Hausschuhe\, Wechselsachen
            BEGIN:VALARM
            ACTION:DISPLAY
            TRIGGER:-P0DT0H30M0S
            END:VALARM
            END:VEVENT
            BEGIN:VEVENT
            DTSTART:20261218T140000Z
            DTEND:20261218T150000Z
            UID:x@google.com
            SUMMARY:Zahnarzt
            LOCATION:Hauptstr. 1\, Berlin
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20200101
            DTEND;VALUE=DATE:20200102
            UID:alt@google.com
            SUMMARY:Alt
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val e = lesen(ics)
        assertEquals(1, e.vergangen)
        // Mo, Mi, Fr als drei Serien + Zahnarzt
        assertEquals(4, e.termine.size)
        val kita = e.termine.filter { it.titel == "Kita" }
        assertEquals(listOf(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 21)), kita.map { it.beginn }.sorted())
        kita.forEach {
            assertEquals(Wiederholung.WOECHENTLICH, it.wiederholung)
            assertEquals(LocalDate.of(2027, 1, 31), it.wiederholenBis)
            assertEquals(LocalTime.of(8, 0), it.von)
            assertEquals(LocalTime.of(12, 0), it.bis)
            assertEquals(listOf(30), it.erinnerungen)
            assertEquals("Bitte Hausschuhe, Wechselsachen", it.notiz)
        }
        assertEquals(setOf(LocalDate.of(2026, 12, 25)), kita.first { it.beginn.dayOfWeek.value == 5 }.ausgelassen)
        val zahn = e.termine.first { it.titel == "Zahnarzt" }
        assertEquals(LocalTime.of(15, 0), zahn.von) // UTC → Berlin
        assertEquals("Hauptstr. 1, Berlin", zahn.ort)
    }

    @Test fun doppelteUndAbgesagte() {
        val vorhanden = Kalenderdaten(
            listOf(lena),
            listOf(Termin("t", "Zahnarzt", LocalDate.of(2026, 12, 18), von = LocalTime.of(15, 0))),
        )
        val e = lesen(
            kalender(
                "DTSTART;TZID=Europe/Berlin:20261218T150000\r\nSUMMARY:zahnarzt ",
                "DTSTART;TZID=Europe/Berlin:20261219T150000\r\nSUMMARY:Abgesagt\r\nSTATUS:CANCELLED",
                "DTSTART;TZID=Europe/Berlin:20261220T150000\r\nSUMMARY:Neu",
                "DTSTART;TZID=Europe/Berlin:20261220T150000\r\nSUMMARY:Neu",
            ),
            vorhanden,
        )
        assertEquals(1, e.abgesagt)
        assertEquals(2, e.doppelt)
        assertEquals(listOf("Neu"), e.termine.map { it.titel })
    }

    @Test fun vielleichtDoppelteZumAnhaken() {
        val tag = LocalDate.of(2026, 12, 18)
        val vorhanden = Kalenderdaten(
            listOf(lena),
            listOf(
                Termin("a", "Zahnarzt", tag, von = LocalTime.of(15, 0)),
                Termin("b", "Fußball", tag.plusDays(1), von = LocalTime.of(10, 0)),
                Termin("c", "Kita zu", tag.plusDays(2)),
            ),
        )
        val e = lesen(
            kalender(
                "DTSTART;TZID=Europe/Berlin:20261218T153000\r\nSUMMARY:Zahnarzt Lena", // ähnlich, 30 Min. später
                "DTSTART;TZID=Europe/Berlin:20261218T090000\r\nSUMMARY:zahnarzt", // gleicher Titel, andere Zeit
                "DTSTART;TZID=Europe/Berlin:20261219T100000\r\nSUMMARY:Fussball", // ß/ss
                "DTSTART;TZID=Europe/Berlin:20261219T180000\r\nSUMMARY:Fussballtraining", // anderes Wort, später: neu
                "DTSTART;VALUE=DATE:20261220\r\nSUMMARY:Kita geschlossen", // anderer Titel: neu
                "DTSTART;VALUE=DATE:20261220\r\nSUMMARY:Kita zu!", // gleicher Titel mit Satzzeichen
                "DTSTART;TZID=Europe/Berlin:20261221T150000\r\nSUMMARY:Zahnarzt", // anderer Tag: neu
            ),
            vorhanden,
        )
        assertEquals(listOf("Fussballtraining", "Kita geschlossen", "Zahnarzt"), e.termine.map { it.titel }.sorted())
        assertEquals(listOf("Zahnarzt Lena" to "Zahnarzt", "zahnarzt" to "Zahnarzt", "Fussball" to "Fußball", "Kita zu!" to "Kita zu"),
            e.vielleicht.map { it.neu.titel to it.vorhanden.titel })
        assertEquals(0, e.doppelt)
    }

    @Test fun vielleichtGleichRegeln() {
        val tag = LocalDate.of(2027, 1, 5)
        fun t(titel: String, von: Int? = null) = Termin("", titel, tag, von = von?.let { LocalTime.of(it, 0) })
        assertTrue(Uebernahme.vielleichtGleich(t("Elternabend", 19), t("Elternabnd", 20))) // Tippfehler
        assertTrue(!Uebernahme.vielleichtGleich(t("Elternabend", 19), t("Elternabend Kita", 9))) // Zeit zu weit weg
        assertTrue(!Uebernahme.vielleichtGleich(t("Arzt", 9), t("Oma", 9)))
        assertTrue(!Uebernahme.vielleichtGleich(t("Kino"), t("Kinder", null)))
        assertTrue(!Uebernahme.vielleichtGleich(t("Turnen", 15), t("Turnen Halle")))
    }

    @Test fun seltsameRegelnWerdenAufgeloest() {
        // Jeden 2. Dienstag im Monat, 5 Mal
        val e = lesen(kalender("DTSTART;TZID=Europe/Berlin:20261208T190000\r\nRRULE:FREQ=MONTHLY;BYDAY=2TU;COUNT=5\r\nSUMMARY:Elternabend"))
        assertEquals(1, e.aufgeloest)
        assertEquals(
            listOf(LocalDate.of(2027, 1, 12), LocalDate.of(2027, 2, 9), LocalDate.of(2027, 3, 9), LocalDate.of(2027, 4, 13)),
            e.termine.map { it.beginn },
        )
        assertTrue(e.termine.all { it.wiederholung == null })
    }

    @Test fun outlookUndGefaltet() {
        val ics = "BEGIN:VCALENDAR\r\nBEGIN:VTIMEZONE\r\nTZID:W. Europe Standard Time\r\nEND:VTIMEZONE\r\n" +
            "BEGIN:VEVENT\r\nDTSTART;TZID=\"W. Europe Standard Time\":20261222T093000\r\nDTEND;TZID=\"W. Europe Standard Time\":20261222T101500\r\n" +
            "SUMMARY:Sehr langer Titel der über mehrere Zeilen gefaltet wurde weil er so l\r\n ang ist\r\nEND:VEVENT\r\nEND:VCALENDAR"
        val t = lesen(ics).termine.single()
        assertEquals("Sehr langer Titel der über mehrere Zeilen gefaltet wurde weil er so lang ist", t.titel)
        assertEquals(LocalTime.of(9, 30), t.von)
        assertEquals(LocalTime.of(10, 15), t.bis)
    }

    @Test fun ganztaegigOhneEndeUndMitDauer() {
        val e = lesen(kalender("DTSTART;VALUE=DATE:20261224\r\nSUMMARY:Heiligabend", "DTSTART:20261227T100000\r\nDURATION:PT2H\r\nSUMMARY:Brunch"))
        val h = e.termine.first { it.titel == "Heiligabend" }
        assertTrue(h.ganztaegig)
        assertEquals(h.beginn, h.ende)
        val b = e.termine.first { it.titel == "Brunch" }
        assertEquals(LocalTime.of(12, 0), b.bis)
    }

    @Test fun regeln() {
        val start = LocalDate.of(2026, 1, 31)
        val r = Regel.lesen("FREQ=MONTHLY", berlin)!!
        assertNull(r.einfach(start)) // 31. gibt es nicht jeden Monat
        assertEquals(listOf(start, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 5, 31)), r.vorkommen(start, start, LocalDate.of(2026, 6, 30)))
        val j = Regel.lesen("RRULE:FREQ=YEARLY;BYMONTH=3;BYDAY=-1SU", berlin)!!
        assertEquals(LocalDate.of(2027, 3, 28), j.vorkommen(LocalDate.of(2026, 3, 29), LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)).single())
        assertEquals(Wiederholung.ZWEIWOECHENTLICH, Regel.lesen("FREQ=WEEKLY;INTERVAL=2", berlin)!!.einfach(start)?.wiederholung)
        assertEquals(LocalDate.of(2026, 2, 2), Regel.lesen("FREQ=DAILY;COUNT=3", berlin)!!.letzter(start))
    }
}
