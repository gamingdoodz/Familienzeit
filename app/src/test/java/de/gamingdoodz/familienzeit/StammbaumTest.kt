package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Stammbaum-Dateien (GEDCOM) lesen und Geburtstage daraus übernehmen. Alle Namen sind erfunden. */
class StammbaumTest {
    private val heute = LocalDate.of(2026, 12, 29)

    private fun mensch(name: String, geburt: String, mehr: String = "", namen: String = "") =
        "0 @I${name.hashCode()}@ INDI\n1 NAME $name\n$namen" + "1 SEX F\n1 BIRT\n2 DATE $geburt\n$mehr"

    private fun ged(vararg menschen: String, kopf: String = "1 CHAR UTF-8\n") =
        "0 HEAD\n1 GEDC\n2 VERS 5.5.1\n$kopf" + menschen.joinToString("") + "0 @F1@ FAM\n1 MARR\n2 DATE 1 MAY 2010\n0 TRLR\n"

    private fun lesen(bytes: ByteArray) = Stammbaum.lesen(bytes.inputStream(), heute)
    private fun lesen(text: String) = lesen(text.toByteArray())!!
    private fun eintraege(text: String, termine: List<Termin> = emptyList(), personen: List<Person> = emptyList()) =
        Stammbaum.eintraege(lesen(text), Kalenderdaten(personen, termine), heute)

    /** So sieht eine Person aus MyHeritage aus. */
    private val nora = mensch(
        "Nora /Berger/", "5 MAR 1992",
        mehr = "2 PLAC Neustadt\n2 SOUR @S1@\n3 DATA\n4 DATE 1 JAN 2020\n1 RESI\n2 DATE 7 JUL 2015\n1 RIN MH:I1\n",
        namen = "2 GIVN Nora\n2 SURN Berger\n2 _MARNM Herbst\n",
    )

    @Test fun myHeritage() {
        val d = lesen("\uFEFF" + ged(nora, mensch("Karl /Berger/", "ABT 1890"), "0 @I9@ INDI\n1 NAME Ohne /Datum/\n").replace("\n", "\r\n"))
        assertEquals(2, d.unvollstaendig)
        val m = d.menschen.single()
        assertEquals(Stammbaum.Mensch("Nora", null, "Herbst", "Berger", LocalDate.of(1992, 3, 5)), m)
        assertEquals("Nora Herbst", eintraege(ged(nora)).single().name)
    }

    @Test fun datum() {
        val soll = LocalDate.of(1992, 3, 5)
        listOf("5 MAR 1992", "05 Mar 1992", "@#DGREGORIAN@ 5 MAR 1992", "5 MÄR 1992", "5. März 1992", "05.03.1992").forEach { assertEquals(it, soll, Stammbaum.datum(it)) }
        listOf("1992", "MAR 1992", "ABT 5 MAR 1992", "BET 1 JAN 1990 AND 5 MAR 1992", "@#DJULIAN@ 5 MAR 1692", "31 FEB 1992", "5 XYZ 1992", "(5. März)", "").forEach {
            assertNull(it, Stammbaum.datum(it))
        }
    }

    @Test fun verstorbeneSindNichtAngehakt() {
        val e = eintraege(
            ged(
                mensch("Karl /Berger/", "1 JAN 1930", "1 DEAT Y\n"),
                mensch("Emma /Berger/", "1 JAN 1932", "1 DEAT\n2 DATE 3 FEB 2001\n"),
                mensch("Otto /Berger/", "1 JAN 1880"),
                mensch("Ida /Berger/", "1 JAN 1940", "1 BURI\n2 PLAC Neustadt\n"),
                mensch("Lena /Berger/", "1 JAN 1990", "1 DEAT N\n"),
            ),
        )
        assertEquals(listOf("Lena Berger"), e.filter { it.vorgewaehlt }.map { it.name })
        assertTrue(e.all { it.waehlbar })
        assertEquals("Lena Berger", e.first().name)
    }

    @Test fun namen() {
        fun name(name: String, namen: String = "") = eintraege(ged(mensch(name, "5 MAR 1992", namen = namen))).map { it.name }.singleOrNull()
        assertEquals("Anna Lena Berger", name("Anna Lena /Berger/"))
        assertEquals("Anna Lena Berger", name("Anna Lena Maria /Berger/"))
        assertEquals("Karl Berger", name("Hans Karl* /Berger/"))
        assertEquals("Karl Berger", name("Hans Karl /Berger/", "2 _RUFNAME Karl\n"))
        assertEquals("Anna von der Berg", name("Anna Lena /von der Berg/"))
        assertEquals("Nora", name("Nora //"))
        assertEquals("Nora Berger", name("Nora \"Nori\" /Berger/"))
        // Zweiter Name (Heirat) ändert den Nachnamen, der Rest bleibt vom ersten
        assertEquals("Nora Herbst", name("Nora /Berger/", "2 GIVN Nora\n1 NAME Nora /Herbst/\n2 TYPE married\n2 SURN Herbst\n"))
        listOf("/Berger/", "NN /Berger/", "Living /Berger/", "<Private> /Berger/", "? /Berger/").forEach { assertNull(it, name(it)) }
    }

    @Test fun zeichensaetze() {
        val text = ged(mensch("Jörg /Müßig/", "5 MAR 1992"), kopf = "1 CHAR ANSI\n")
        listOf("windows-1252", "UTF-8", "UTF-16LE", "UTF-16BE").forEach { z ->
            assertEquals(z, "Jörg Müßig", Stammbaum.eintraege(lesen(text.toByteArray(Charset.forName(z)))!!, Kalenderdaten.LEER, heute).single().name)
        }
        // ANSEL: die Punkte stehen vor dem Buchstaben
        val ansel = ged(mensch("J#org /M#u~ig/", "5 MAR 1992"), kopf = "1 CHAR ANSEL\n").map { c ->
            when (c) { '#' -> 0xE8.toByte(); '~' -> 0xCF.toByte(); else -> c.code.toByte() }
        }.toByteArray()
        assertEquals("Jörg" to "Müßig", lesen(ansel)!!.menschen.single().let { it.vornamen to it.nachname })
    }

    @Test fun zipUndAnderes() {
        val zip = ByteArrayOutputStream().also { aus ->
            ZipOutputStream(aus).use { z ->
                z.putNextEntry(ZipEntry("fotos/a.jpg")); z.write(ByteArray(5000)); z.closeEntry()
                z.putNextEntry(ZipEntry("Baum.GED")); z.write(ged(nora).toByteArray()); z.closeEntry()
            }
        }.toByteArray()
        assertEquals(1, lesen(zip)!!.menschen.size)
        listOf("BEGIN:VCALENDAR\r\nEND:VCALENDAR", "", "0", "{\"a\":1}", "PK").forEach { assertNull(it, lesen(it.toByteArray())) }
        // Kaputte Zeilen und eine Datei ohne Ende stören nicht
        assertEquals(1, lesen(ged("ohne Stufe\n99\n", nora).substringBefore("0 @F1@")).menschen.size)
    }

    @Test fun schonDa() {
        fun termin(name: String, notiz: String? = null) =
            Termin("t", "Geburtstag $name", LocalDate.of(2024, 3, 5), notiz = notiz, wiederholung = Wiederholung.JAEHRLICH)
        fun stand(t: Termin) = eintraege(ged(nora), listOf(t)).single()
        assertEquals(Stammbaum.Stand.NEU, stand(termin("Markus")).stand)
        assertEquals(Stammbaum.Stand.ERGAENZT, stand(termin("Nora Herbst")).stand)
        assertEquals(Stammbaum.Stand.DA, stand(termin("Nora Herbst", "Geboren 1992")).stand)
        assertEquals(Stammbaum.Stand.VIELLEICHT, stand(termin("Nora")).stand)
        // Noch mit Geburtsnamen im Kalender: trotzdem dieselbe
        stand(termin("Nora Berger")).let {
            assertEquals(Stammbaum.Stand.ERGAENZT, it.stand)
            assertEquals("Nora Berger", it.name)
        }
        val person = Person("p", "Nora", 0, geburtstag = LocalDate.of(1992, 3, 5))
        assertEquals(Stammbaum.Stand.FAMILIE, eintraege(ged(nora), personen = listOf(person)).single().stand)
        assertEquals(Stammbaum.Stand.NEU, eintraege(ged(nora), personen = listOf(person.copy(geburtstag = LocalDate.of(1993, 3, 5)))).single().stand)
    }

    @Test fun uebernehmen() {
        val kind = mensch("Mia /von Berg/", "10 JAN 2019")
        val e = eintraege(ged(nora, kind))
        val u = Uebernahme.umwandeln(Stammbaum.fremde(e), Kalenderdaten.LEER, heute = heute)
        assertEquals(2, u.termine.size)
        // Auch bei Kindern stimmt das Alter, obwohl die Reihe nach 2005 beginnt
        val alle = Geburtstage.alle(Kalenderdaten(emptyList(), u.termine.mapIndexed { i, t -> t.copy(id = "$i") }), heute)
        assertEquals(listOf("Mia von Berg wird 8", "Nora Herbst wird 35"), alle.map { it.titel })
        // Noch einmal: nichts doppelt
        val nochmal = Uebernahme.umwandeln(Stammbaum.fremde(e), Kalenderdaten(emptyList(), u.termine.mapIndexed { i, t -> t.copy(id = "$i") }), heute = heute)
        assertTrue(nochmal.termine.isEmpty() && nochmal.ergaenzt.isEmpty() && nochmal.vielleicht.isEmpty())
        // Nur das Jahr fehlt: wird ergänzt
        val ohneJahr = Termin("t", "Geburtstag Nora Herbst", LocalDate.of(2024, 3, 5), wiederholung = Wiederholung.JAEHRLICH)
        val x = Uebernahme.umwandeln(Stammbaum.fremde(eintraege(ged(nora), listOf(ohneJahr))), Kalenderdaten(emptyList(), listOf(ohneJahr)), heute = heute)
        assertEquals(1992, Geburtstage.jahr(x.ergaenzt.single().nachher))
    }

    @Test fun nameMitVon() {
        fun name(titel: String) = Geburtstage.erkennen(titel, null, heute)?.name
        assertEquals("Nora von der Berg", name("Geburtstag Nora von der Berg"))
        assertEquals("Nora von der Berg", name("Geburtstag von Nora von der Berg"))
        assertEquals("Nora", name("Geburtstag von der Nora"))
        assertEquals("Nora", name("Happy Birthday von Nora"))
        assertEquals("Tim O'Neill", name("Geburtstag Tim O'Neill"))
        assertEquals("Nora", name("Nora's Geburtstag"))
        assertEquals("Nora", name("'Nora' Geburtstag"))
    }

    @Test fun grosserBaum() {
        val d = lesen(ged(*Array(20_000) { mensch("Person$it /Berger/".replace(Regex("\\d+")) { z -> z.value.map { c -> 'a' + (c - '0') }.joinToString("") }, "5 MAR ${1920 + it % 100}") }))
        assertEquals(20_000, d.menschen.size)
        val termine = List(500) { Termin("$it", "Geburtstag Tier$it", LocalDate.of(2020, 3, 5), wiederholung = Wiederholung.JAEHRLICH) }
        val beginn = System.nanoTime()
        assertEquals(20_000, Stammbaum.eintraege(d, Kalenderdaten(emptyList(), termine), heute).size)
        assertTrue((System.nanoTime() - beginn) / 1_000_000_000 < 60)
    }
}
