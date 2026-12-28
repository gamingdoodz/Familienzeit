package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.daten.FreieZeit.Dauer
import de.gamingdoodz.familienzeit.daten.FreieZeit.Fenster
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Gemeinsame freie Zeit: wer wann belegt ist und was übrig bleibt. */
class FreieZeitTest {
    private val samstag = LocalDate.of(2027, 3, 6)
    private val montag = LocalDate.of(2027, 3, 8)
    private val alle = setOf("a", "b")
    private fun uhr(h: Int, m: Int = 0) = LocalTime.of(h, m)
    private fun f(von: LocalTime, bis: LocalTime) = Fenster(von, bis)
    private fun t(titel: String, tag: LocalDate, von: LocalTime?, bis: LocalTime?, vararg wer: String) =
        Termin(titel, titel, tag, von = von, bis = bis, personen = wer.toList())

    private fun daten(vararg termine: Termin, besondere: BesondereTage = BesondereTage.KEINE) =
        Kalenderdaten(listOf(Person("a", "Anna", 1), Person("b", "Ben", 2), Person("c", "Cleo", 3)), termine.toList(), besondere = besondere)

    private fun am(
        tag: LocalDate,
        vararg termine: Termin,
        wer: Set<String> = alle,
        ab: LocalDateTime = tag.atStartOfDay(),
        dauer: Dauer = Dauer.ZWEI,
        werktagsAb: LocalTime = uhr(16),
    ): List<Fenster> = FreieZeit.finden(daten(*termine), wer, ab, tag, dauer, werktagsAb = werktagsAb).flatMap { it.fenster }

    @Test fun leererTag() {
        assertEquals(listOf(f(uhr(9), uhr(21))), am(samstag))
        assertTrue(am(samstag).single().ganzerTag)
        assertEquals(listOf(f(uhr(16), uhr(21))), am(montag))
        assertEquals(listOf(f(uhr(13, 30), uhr(21))), am(montag, werktagsAb = uhr(13, 30)))
        // Früher als neun fängt die Suche nie an
        assertEquals(listOf(f(uhr(9), uhr(21))), am(montag, werktagsAb = uhr(5)))
        assertTrue(am(montag, werktagsAb = uhr(22)).isEmpty())
        assertTrue(am(samstag, wer = emptySet()).isEmpty())
    }

    @Test fun termineAllerGewaehltenZaehlen() {
        val anna = t("Sport", samstag, uhr(11), uhr(13), "a")
        val ben = t("Kino", samstag, uhr(12), uhr(15), "b")
        val cleo = t("Chor", samstag, uhr(16), uhr(18), "c")
        assertEquals(listOf(f(uhr(9), uhr(11)), f(uhr(15), uhr(21))), am(samstag, anna, ben, cleo))
        assertEquals(listOf(f(uhr(18), uhr(21))), am(samstag, anna, ben, cleo, wer = setOf("a", "b", "c"), dauer = Dauer.ZWEI).drop(1))
        assertEquals(listOf(f(uhr(15), uhr(21))), am(samstag, anna, ben, dauer = Dauer.VIER))
        assertTrue(am(samstag, anna, dauer = Dauer.GANZER_TAG).isEmpty())
    }

    @Test fun kurzerTerminMittenInEinemLangen() {
        val lang = t("Ausflug", samstag, uhr(10), uhr(18), "a")
        val kurz = t("Anruf", samstag, uhr(11), uhr(12), "b")
        assertEquals(listOf(f(uhr(18), uhr(21))), am(samstag, lang, kurz))
    }

    @Test fun ohnePersonenBelegtAlleUndOhneEndeEineStunde() {
        assertEquals(listOf(f(uhr(9), uhr(14)), f(uhr(15), uhr(21))), am(samstag, t("Besuch", samstag, uhr(14), null)))
    }

    @Test fun bringenUndAbholen() {
        val turnen = t("Turnen", samstag, uhr(12), uhr(15), "c").copy(bringt = "a", holtAb = "b")
        assertEquals(
            listOf(f(uhr(9), uhr(11, 30)), f(uhr(12, 30), uhr(14, 30)), f(uhr(15, 30), uhr(21))),
            am(samstag, turnen),
        )
        // Geht das Kind selbst mit in die Suche ein, ist die ganze Zeit belegt, samt Weg
        assertEquals(listOf(f(uhr(9), uhr(11, 30)), f(uhr(15, 30), uhr(21))), am(samstag, turnen, wer = alle + "c"))
    }

    @Test fun ganztaegigesIstNurEinHinweis() {
        val d = daten(t("Kita zu", samstag, null, null, "a"), t("Papiertonne", samstag, null, null))
        val tag = FreieZeit.finden(d, alle, samstag.atStartOfDay(), samstag).single()
        assertTrue(tag.fenster.single().ganzerTag)
        assertEquals(listOf("Kita zu"), tag.hinweise.map { it.titel })
    }

    @Test fun mehrereTageWegGehtNichtZusammen() {
        val weg = t("Dienstreise", samstag.minusDays(1), null, null, "a").copy(ende = samstag)
        assertTrue(am(samstag, weg).isEmpty())
        assertEquals(1, am(samstag, weg, wer = setOf("b")).size)
        assertEquals(1, am(samstag, weg.copy(titel = "Urlaub")).size)
        // Alle zusammen unterwegs: gemeinsame Zeit
        assertEquals(1, am(samstag, weg.copy(personen = listOf("a", "b"))).size)
    }

    @Test fun ueberMitternachtUndSerie() {
        val nacht = t("Nachtdienst", samstag.minusDays(1), uhr(20), uhr(12), "a").copy(ende = samstag)
        assertEquals(listOf(f(uhr(12), uhr(21))), am(samstag, nacht))
        val serie = t("Yoga", samstag.minusWeeks(3), uhr(9), uhr(12), "b").copy(wiederholung = Wiederholung.WOECHENTLICH)
        assertEquals(listOf(f(uhr(12), uhr(21))), am(samstag, serie))
        assertEquals(listOf(f(uhr(9), uhr(20))), am(samstag, t("Party", samstag, uhr(20), uhr(0), "a")))
    }

    @Test fun heuteNurNochWasKommt() {
        assertEquals(listOf(f(uhr(17), uhr(21))), am(samstag, ab = samstag.atTime(17, 0)))
        assertTrue(am(samstag, ab = samstag.atTime(20, 0)).isEmpty())
        assertTrue(am(samstag, ab = samstag.atTime(22, 0)).isEmpty())
        assertEquals(samstag.atTime(17, 30), FreieZeit.naechsteHalbe(samstag.atTime(17, 1)))
        assertEquals(samstag.atTime(18, 0), FreieZeit.naechsteHalbe(samstag.atTime(17, 31)))
        assertEquals(samstag.atTime(17, 0), FreieZeit.naechsteHalbe(samstag.atTime(17, 0)))
        assertEquals(samstag.plusDays(1).atStartOfDay(), FreieZeit.naechsteHalbe(samstag.atTime(23, 45)))
    }

    @Test fun nurFreieTageMitFeiertag() {
        // Ostermontag, 29. März 2027
        val d = daten(besondere = BesondereTage(Bundesland.BY, feiertage = true, ferien = emptyList()))
        val tage = FreieZeit.finden(d, alle, LocalDate.of(2027, 3, 29).atStartOfDay(), LocalDate.of(2027, 4, 4), nurFreieTage = true)
        assertEquals(listOf(29, 3, 4), tage.map { it.tag.dayOfMonth })
        assertEquals("Ostermontag", tage.first().feiertag)
        assertTrue(tage.all { it.fenster.single().ganzerTag })
    }

    @Test fun vorschlagFuerDenTermin() {
        val leer = Entwurf.neu(montag, samstag.atTime(12, 0))
        val kurz = FreieZeit.termin(leer, montag, f(uhr(16), uhr(21)), Dauer.ZWEI, listOf("a", "b"))
        assertEquals(listOf(uhr(16), uhr(18)), listOf(kurz.von, kurz.bis))
        assertEquals(listOf("a", "b"), kurz.personen)
        assertEquals(montag, kurz.beginn)
        assertEquals(uhr(10), FreieZeit.termin(leer, samstag, f(uhr(9), uhr(21)), Dauer.VIER, listOf("a")).von)
        assertTrue(FreieZeit.termin(leer, samstag, f(uhr(9), uhr(21)), Dauer.GANZER_TAG, listOf("a")).ganztaegig)
    }
}
