package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Ueberschneidungen
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** Regeln von "Termin anlegen und bearbeiten" (ohne Android). */
class TerminBearbeitenTest {
    private val montag = LocalDate.of(2026, 12, 14)
    private val lena = Person("lena", "Lena", 3, "👧")
    private val papa = Person("papa", "Papa", 5, "👨")
    private fun uhr(h: Int, m: Int = 0) = LocalTime.of(h, m)

    private fun termin(id: String, tag: LocalDate, von: Int, bis: Int, vararg wer: String, w: Wiederholung? = null) =
        Termin(id, id, tag, von = uhr(von), bis = uhr(bis), personen = wer.toList(), wiederholung = w)

    // ---------------- Entwurf ----------------

    @Test fun neuHeuteZurNaechstenVollenStunde() {
        val t = Entwurf.neu(montag, montag.atTime(14, 20))
        assertEquals(uhr(15), t.von)
        assertEquals(uhr(16), t.bis)
        assertEquals(listOf(15), t.erinnerungen)
        assertEquals("", t.id)
    }

    @Test fun neuAnderemTagUm10() {
        val t = Entwurf.neu(montag.plusDays(2), montag.atTime(14, 20))
        assertEquals(montag.plusDays(2), t.beginn)
        assertEquals(uhr(10), t.von)
    }

    @Test fun neuSpaetAbendsMorgenFrueh() {
        val t = Entwurf.neu(montag, montag.atTime(23, 30))
        assertEquals(montag.plusDays(1), t.beginn)
        assertEquals(uhr(9), t.von)
    }

    @Test fun beginnVerschiebenNimmtEndeMit() {
        val t = termin("a", montag, 15, 17)
        val z = Entwurf.beginnZeit(t, uhr(16))
        assertEquals(uhr(18), z.bis)
        val tag = Entwurf.beginnTag(t, montag.plusDays(3))
        assertEquals(montag.plusDays(3), tag.ende)
        assertEquals(uhr(17), tag.bis)
    }

    @Test fun beginnUeberMitternachtMacht2Tage() {
        val t = termin("a", montag, 15, 17)
        val z = Entwurf.beginnZeit(t, uhr(23))
        assertEquals(montag.plusDays(1), z.ende)
        assertEquals(uhr(1), z.bis)
    }

    @Test fun endeVorBeginnGehtAufNaechstenTag() {
        val t = termin("a", montag, 22, 23)
        val z = Entwurf.endeZeit(t, uhr(1))
        assertEquals(montag.plusDays(1), z.ende)
        assertEquals(Duration.ofHours(3), Entwurf.dauer(z))
    }

    @Test fun endeTagVorBeginnWirdBeginn() {
        val t = Termin("u", "Urlaub", montag, montag.plusDays(4))
        assertEquals(montag, Entwurf.endeTag(t, montag.minusDays(2)).ende)
    }

    @Test fun ganztaegigUmschaltenStelltErinnerungUm() {
        val t = Entwurf.neu(montag, montag.atTime(8, 0))
        val g = Entwurf.ganztaegig(t, true)
        assertTrue(g.ganztaegig)
        assertEquals(listOf(0), g.erinnerungen)
        val zurueck = Entwurf.ganztaegig(g, false, uhr(9))
        assertEquals(uhr(9), zurueck.von)
        assertEquals(uhr(10), zurueck.bis)
        assertEquals(listOf(15), zurueck.erinnerungen)
    }

    @Test fun mehrtaegigGanztaegigBeginnVerschieben() {
        val t = Termin("u", "Urlaub", montag, montag.plusDays(6))
        val z = Entwurf.beginnTag(t, montag.plusDays(7))
        assertEquals(montag.plusDays(13), z.ende)
    }

    @Test fun laengeWaehlen() {
        val t = termin("a", montag, 15, 16)
        assertEquals(uhr(15, 30), Entwurf.laenge(t, Duration.ofMinutes(30)).bis)
    }

    @Test fun aufraeumen() {
        val t = Termin(
            "", "  Turnen ", montag, ort = "  ", notiz = " Beutel ", personen = listOf("lena", "fremd", "lena"),
            bringt = "fremd", holtAb = "papa", wiederholenBis = montag, erinnerungen = listOf(15, 0, 15),
        )
        val s = Entwurf.aufraeumen(t, setOf("lena", "papa"))
        assertEquals("Turnen", s.titel)
        assertNull(s.ort)
        assertEquals("Beutel", s.notiz)
        assertEquals(listOf("lena"), s.personen)
        assertNull(s.bringt)
        assertEquals("papa", s.holtAb)
        assertNull(s.wiederholenBis)
        assertEquals(listOf(0, 15), s.erinnerungen)
    }

    @Test fun nurDiesesVorkommen() {
        val serie = termin("s", montag, 15, 16, "lena", w = Wiederholung.WOECHENTLICH)
        val tag = montag.plusWeeks(2)
        val vorkommen = serie.vorkommenAm(tag)!!
        val (neueSerie, einzel) = Entwurf.nurDieses(serie, tag, vorkommen.copy(von = uhr(17), bis = uhr(18)))
        assertNull(neueSerie.vorkommenAm(tag))
        assertTrue(neueSerie.vorkommenAm(montag.plusWeeks(3)) != null)
        assertEquals("", einzel.id)
        assertNull(einzel.wiederholung)
        assertEquals(tag, einzel.beginn)
        assertEquals(uhr(17), einzel.von)
    }

    @Test fun abHierAlleFolgenden() {
        val serie = termin("s", montag, 15, 16, w = Wiederholung.WOECHENTLICH)
        val tag = montag.plusWeeks(2)
        val (alt, neu) = Entwurf.abHier(serie, tag, serie.vorkommenAm(tag)!!.copy(titel = "Neu"))
        assertTrue(alt.vorkommenAm(montag.plusWeeks(1)) != null)
        assertNull(alt.vorkommenAm(tag))
        assertEquals(Wiederholung.WOECHENTLICH, neu.wiederholung)
        assertEquals(tag, neu.beginn)
        assertTrue(neu.vorkommenAm(montag.plusWeeks(5)) != null)
    }

    // ---------------- Überschneidungen ----------------

    private fun daten(vararg t: Termin) = Kalenderdaten(listOf(lena, papa), t.toList())

    @Test fun gleichzeitigFuerSelbePerson() {
        val d = daten(termin("turnen", montag, 15, 16, "lena"))
        val l = Ueberschneidungen.finden(termin("", montag, 15, 17, "lena"), d)
        assertEquals(1, l.size)
        assertEquals("Lena", l[0].person.name)
        assertEquals("turnen", l[0].termin.id)
    }

    @Test fun direktDanachIstKeineUeberschneidung() {
        val d = daten(termin("turnen", montag, 15, 16, "lena"))
        assertTrue(Ueberschneidungen.finden(termin("", montag, 16, 17, "lena"), d).isEmpty())
    }

    @Test fun anderePersonStoertNicht() {
        val d = daten(termin("turnen", montag, 15, 16, "lena"))
        assertTrue(Ueberschneidungen.finden(termin("", montag, 15, 16, "papa"), d).isEmpty())
    }

    @Test fun ganztaegigStoertNicht() {
        val d = daten(Termin("urlaub", "Urlaub", montag, montag.plusDays(5), personen = listOf("lena")))
        assertTrue(Ueberschneidungen.finden(termin("", montag, 15, 16, "lena"), d).isEmpty())
    }

    @Test fun sichSelbstBeimBearbeitenNicht() {
        val t = termin("turnen", montag, 15, 16, "lena")
        assertTrue(Ueberschneidungen.finden(t.copy(bis = uhr(17)), daten(t)).isEmpty())
    }

    @Test fun wiederholungTrifftSpaeteren() {
        val d = daten(termin("arzt", montag.plusWeeks(3), 15, 16, "lena"))
        val l = Ueberschneidungen.finden(termin("", montag, 15, 16, "lena", w = Wiederholung.WOECHENTLICH), d)
        assertEquals(1, l.size)
        assertEquals(montag.plusWeeks(3), l[0].tag)
    }

    @Test fun ohneEndeEineStunde() {
        val d = daten(Termin("a", "Arzt", montag, von = uhr(15), personen = listOf("papa")))
        assertFalse(Ueberschneidungen.finden(termin("", montag, 15, 16, "papa").copy(bis = uhr(15, 30)), d).isEmpty())
        assertTrue(Ueberschneidungen.finden(termin("", montag, 16, 17, "papa"), d).isEmpty())
    }
}
