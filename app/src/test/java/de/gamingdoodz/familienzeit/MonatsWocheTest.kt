package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Abfuhr
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.MonatsWoche
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Verteilung der Termine im Monatsraster: Balken über mehrere Tage, nichts überlappt, der Rest als „+n“. */
class MonatsWocheTest {
    private val montag = LocalDate.of(2026, 12, 21)

    private fun t(titel: String, tag: Int, bis: Int = tag, um: Int? = null) =
        Termin(titel, titel, montag.plusDays(tag.toLong()), montag.plusDays(bis.toLong()), um?.let { LocalTime.of(it, 0) })

    private fun woche(vararg termine: Termin, wunsch: (Termin) -> Int = { 1 }): MonatsWoche {
        val tage = (0..6L).map { d -> termine.filter { it.liegtAm(montag.plusDays(d)) } }
        val w = MonatsWoche.verteilen(montag, tage, hoechstens = 4, mindestens = 2, wunsch = wunsch)
        // Immer: kein Feld doppelt belegt, nichts unterhalb der letzten Reihe, kein Termin verschwindet
        val felder = w.stuecke.flatMap { s -> (s.spalte until s.spalte + s.breite).flatMap { x -> (s.reihe until s.reihe + s.zeilen).map { x to it } } } +
            w.mehr.mapIndexedNotNull { i, n -> if (n > 0) i to w.reihen - 1 else null }
        assertEquals("überlappt: $w", felder.size, felder.toSet().size)
        assertTrue("$w", felder.all { it.second < w.reihen } && w.reihen <= 4)
        tage.forEachIndexed { i, liste ->
            assertEquals("Tag $i: $w", liste.size, w.mehr[i] + w.stuecke.count { i in it.spalte until it.spalte + it.breite })
        }
        return w
    }

    @Test fun leereWocheBrauchtKeineReihe() = assertEquals(0, woche().reihen)

    @Test fun mehrtaegigIstEinBalken() {
        val w = woche(t("Urlaub", 4, 6), t("Grillen", 5, um = 17))
        val urlaub = w.stuecke.single { it.termin.titel == "Urlaub" }
        assertEquals(listOf(4, 3, 0), listOf(urlaub.spalte, urlaub.breite, urlaub.reihe))
        assertEquals(1, w.stuecke.single { it.termin.titel == "Grillen" }.reihe)
    }

    @Test fun balkenUeberDieWocheHinaus() {
        val b = woche(t("Kur", -3, 9)).stuecke.single()
        assertEquals(7, b.breite)
        assertTrue(b.offenLinks && b.offenRechts)
    }

    @Test fun vierPassenFuenfNicht() {
        assertEquals(0, woche(*Array(4) { t("T$it", 1, um = 8 + it) }).mehr[1])
        assertEquals(2, woche(*Array(5) { t("T$it", 1, um = 8 + it) }).mehr[1])
    }

    @Test fun muellFaelltZuerstUnterDenRest() {
        val muell = t("Restmüll", 1).copy(id = Muell.id("fam", "test", Abfuhr(montag.plusDays(1), "Restmüll")))
        val w = woche(muell, *Array(4) { t("T$it", 1, um = 8 + it) })
        assertEquals(listOf("T0", "T1", "T2"), w.stuecke.map { it.termin.titel })
    }

    @Test fun vieleBalken() {
        val w = woche(*Array(6) { t("B$it", it, 6) }, t("X", 6, um = 9))
        assertTrue(w.mehr[6] > 0)
    }

    @Test fun langeTitelNutzenFreienPlatz() {
        val w = woche(t("Lang", 0), t("Kurz", 0), t("Allein", 3), wunsch = { if (it.titel == "Kurz") 1 else 3 })
        assertEquals(2, w.stuecke.single { it.termin.titel == "Lang" }.zeilen)
        assertEquals(1, w.stuecke.single { it.termin.titel == "Kurz" }.zeilen)
        assertEquals(3, w.stuecke.single { it.termin.titel == "Allein" }.zeilen)
    }

    @Test fun woerterAnDerFugeTrennen() {
        val passt = { s: String -> s.length <= 8 }
        assertEquals("Schwimm\u00ADkurs", MonatsWoche.trennbar("Schwimmkurs", passt))
        assertEquals("Oma kommt", MonatsWoche.trennbar("Oma kommt", passt))
        assertNull(MonatsWoche.trennbar("Kieferorthopäde", passt))
    }
}
