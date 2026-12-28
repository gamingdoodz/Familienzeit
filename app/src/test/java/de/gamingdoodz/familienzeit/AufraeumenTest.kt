package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Aufraeumen
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Papierkorb
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.einstellungen.folgeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class AufraeumenTest {
    private val heute = LocalDate.of(2026, 12, 28)
    private fun t(titel: String, tag: LocalDate, ende: LocalDate = tag) = Termin(id = titel, titel = titel, beginn = tag, ende = ende)
    private fun alt(t: Termin, jahre: Int = 1) = Aufraeumen.zuAlt(t, jahre, heute)

    @Test fun nurWasAelterIst() {
        assertTrue(alt(t("Zahnarzt", heute.minusYears(1).minusDays(1))))
        assertFalse(alt(t("Zahnarzt", heute.minusYears(1))))
        assertFalse(alt(t("Zahnarzt", heute.minusYears(1).minusDays(1)), 2))
        assertTrue(alt(t("Zahnarzt", heute.minusYears(6)), 5))
        assertFalse("0 behält alles", alt(t("Zahnarzt", heute.minusYears(30)), 0))
        // Mehrtägig zählt der letzte Tag
        assertFalse(alt(t("Urlaub", heute.minusYears(1).minusDays(5), heute.minusYears(1))))
    }

    @Test fun serienUndGeburtstageBleiben() {
        val start = heute.minusYears(4)
        val serie = t("Turnen", start).copy(wiederholung = Wiederholung.WOECHENTLICH)
        assertFalse("läuft noch", alt(serie))
        assertNull(Aufraeumen.letzterTag(serie))
        assertFalse("endete gerade erst", alt(serie.copy(wiederholenBis = heute.minusMonths(2))))
        assertTrue("lange vorbei", alt(serie.copy(wiederholenBis = heute.minusYears(2))))
        assertFalse(alt(t("Geburtstag von Nora", start)))
        assertFalse(alt(t("Geburtstag von Nora", start).copy(wiederholung = Wiederholung.JAEHRLICH)))
    }

    @Test fun zurueckgeholtesWirdNichtWiederAufgeraeumt() {
        val a = t("Einschulung", heute.minusYears(3))
        assertEquals(listOf(a), Aufraeumen.weg(listOf(a), 1, heute))
        assertTrue(Aufraeumen.weg(listOf(a.copy(raeumen = Aufraeumen.NIE)), 1, heute).isEmpty())
        // im Browser oder mit einer älteren App zurückgeholt: der Merker „auto“ steht noch da
        assertTrue(Aufraeumen.weg(listOf(a.copy(raeumen = Aufraeumen.AUTO)), 1, heute).isEmpty())
        assertTrue("schon im Papierkorb", Aufraeumen.weg(listOf(a.copy(geloeschtAm = Instant.now())), 1, heute).isEmpty())
    }

    @Test fun laengerBehaltenHoltZurueck() {
        val weg = Instant.parse("2026-12-20T10:00:00Z")
        val auto = t("Ausflug", heute.minusYears(3)).copy(geloeschtAm = weg, raeumen = Aufraeumen.AUTO)
        val selbst = t("Selbst gelöscht", heute.minusYears(3)).copy(geloeschtAm = weg)
        assertTrue(Aufraeumen.zurueck(listOf(auto, selbst), 2, heute).isEmpty())
        assertEquals(listOf(auto), Aufraeumen.zurueck(listOf(auto, selbst), 5, heute))
        assertEquals(listOf(auto), Aufraeumen.zurueck(listOf(auto, selbst), 0, heute))
        // Genau an der Grenze: kein Hin und Her zwischen Handys in verschiedenen Zeitzonen
        val grenze = auto.copy(beginn = heute.minusYears(1), ende = heute.minusYears(1))
        assertTrue(Aufraeumen.zurueck(listOf(grenze), 1, heute).isEmpty())
    }

    @Test fun vorschauUndPapierkorb() {
        val weg = Instant.parse("2026-12-28T10:00:00Z")
        val auto = t("Ausflug", heute.minusYears(3)).copy(geloeschtAm = weg, raeumen = Aufraeumen.AUTO)
        val selbst = t("Turnen", heute).copy(geloeschtAm = weg.minusSeconds(60))
        val d = Kalenderdaten(emptyList(), listOf(t("Eins", heute.minusYears(3)), t("Zwei", heute.minusYears(2)), auto, selbst))
        assertTrue(folgeText(d, 1, heute).startsWith("2 Termine sind älter."))
        assertTrue(folgeText(d, 2, heute).startsWith("Ein Termin ist älter."))
        assertEquals("Im Moment ist kein Termin so alt. Später kommen sie von selbst in den Papierkorb. Ein aufgeräumter Termin kommt aus dem Papierkorb zurück.", folgeText(d, 5, heute))
        assertEquals(listOf("Heute gelöscht", Papierkorb.AUFGERAEUMT), Papierkorb.gruppen(d.papierkorb, heute, ZoneOffset.UTC).map { it.first })
    }
}
