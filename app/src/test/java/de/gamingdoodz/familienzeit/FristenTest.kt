package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Frist
import de.gamingdoodz.familienzeit.daten.Fristen
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FristenTest {
    private val heute = LocalDate.of(2027, 1, 10)
    private fun tuev(am: LocalDate, vorher: Int = 42, monate: Int = 24) = Info("t", "TÜV", frist = Frist(am, vorher, monate))

    @Test fun speicherform() {
        val i = Info("x", "Reisepass", "", "Nr. im Ordner", frist = Frist(LocalDate.of(2027, 3, 31), 90, 0))
        assertEquals("2027-03-31|90|0", Infos.felder(i).getString("frist"))
        assertEquals(i, Infos.info(Infos.felder(i).put("id", "x")))
        // Von älteren Apps, leer oder kaputt: einfach keine Frist
        assertNull(Infos.info(Infos.felder(i).put("id", "x").put("frist", "")).frist)
        assertNull(Fristen.lesen("fz1:abc"))
        assertEquals(Frist(LocalDate.of(2027, 3, 31), 42, 0), Fristen.lesen("2027-03-31"))
    }

    @Test fun reihenfolgeUndAnstehendes() {
        val l = listOf(
            Info("a", "Ausweis", frist = Frist(heute.plusDays(200))),
            Info("b", "WLAN"),
            Info("c", "TÜV", frist = Frist(heute.plusDays(42))),
            Info("d", "Versicherung", frist = Frist(heute.minusDays(2))),
            Info("e", "Abo", frist = Frist(heute.plusDays(20), Fristen.NIE)),
        )
        assertEquals(listOf("d", "e", "c", "a"), Fristen.sortiert(l).map { it.id })
        assertEquals(listOf("d", "c"), Fristen.anstehend(l, heute).map { it.id })
    }

    @Test fun texte() {
        fun rest(tage: Long) = Fristen.rest(heute.plusDays(tage), heute)
        assertEquals(
            listOf("seit 3 Tagen abgelaufen", "seit gestern abgelaufen", "heute", "morgen", "noch 7 Tage", "noch 6 Wochen", "noch 3 Monate", "noch 2 Jahre"),
            listOf(-3L, -1L, 0L, 1L, 7L, 42L, 100L, 740L).map(::rest),
        )
    }

    @Test fun erledigt() {
        // Alle zwei Jahre: gleicher Tag, auch wenn man früher dran ist
        assertEquals(heute.plusDays(20).plusYears(2), Fristen.erledigt(tuev(heute.plusDays(20)), heute)!!.frist!!.am)
        // Lange liegen geblieben: trotzdem in der Zukunft
        assertEquals(LocalDate.of(2027, 5, 1), Fristen.erledigt(tuev(LocalDate.of(2023, 5, 1)), heute)!!.frist!!.am)
        // Monatsende bleibt Monatsende
        assertEquals(LocalDate.of(2028, 2, 29), Fristen.danach(Frist(LocalDate.of(2024, 2, 29), 42, 12), LocalDate.of(2027, 12, 1))!!.am)
        // Einmalig: die Nummer bleibt stehen, sonst ist der Eintrag weg
        val einmal = Info("v", "Versicherung", "0221 1", frist = Frist(heute))
        assertEquals(einmal.copy(frist = null), Fristen.erledigt(einmal, heute))
        assertNull(Fristen.erledigt(einmal.copy(telefon = ""), heute))
    }

    /** Ein Handy über Wochen: genau sechs Wochen, eine Woche und einen Tag vorher eine Meldung. */
    @Test fun meldetDreimal() {
        val am = heute.plusDays(60)
        val liste = listOf(tuev(am))
        assertEquals(listOf(42L, 7L, 1L), gemeldet(liste, 0..70L).map { java.time.temporal.ChronoUnit.DAYS.between(it, am) })
        assertEquals(am.minusDays(42), Fristen.naechsterTag(liste, heute))
        assertNull(Fristen.naechsterTag(liste, am))
        assertTrue(gemeldet(listOf(tuev(am, Fristen.NIE)), 0..70L).isEmpty())
    }

    @Test fun nichtGleichNachDemEintragen() {
        // Schon in den sechs Wochen: erst eine Woche vorher melden
        val am = heute.plusDays(20)
        assertEquals(listOf(am.minusDays(7), am.minusDays(1)), gemeldet(listOf(tuev(am)), 0..30L))
    }

    @Test fun handyWarAus() {
        // Am Stichtag aus, vier Tage später wieder an: einmal nachholen
        val am = heute.plusDays(45)
        val liste = listOf(tuev(am))
        val merker = Fristen.merken(emptyMap(), liste, heute)
        assertEquals(1, Fristen.faellig(merker, liste, heute.plusDays(7)).size)
        // Verschoben: von vorn, ohne alte Meldung
        val neu = listOf(tuev(am.plusYears(2)))
        assertTrue(Fristen.faellig(Fristen.merken(merker, neu, heute.plusDays(7)), neu, heute.plusDays(7)).isEmpty())
        // Gelöscht: der Merker verschwindet
        assertTrue(Fristen.merken(merker, emptyList(), heute).isEmpty())
    }

    private fun gemeldet(liste: List<Info>, tage: LongRange): List<LocalDate> {
        var merker = emptyMap<String, String>()
        return tage.map { heute.plusDays(it) }.filter { tag ->
            merker = Fristen.merken(merker, liste, tag)
            val f = Fristen.faellig(merker, liste, tag)
            merker = merker + f.associate { it.id to Fristen.gemerkt(it.frist!!, tag) }
            f.isNotEmpty()
        }
    }
}
