package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.AboKopie
import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.ui.termin.ohneHandyWarnung
import de.gamingdoodz.familienzeit.ui.termin.sichtKurz
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** „Wer sieht das?“: Umwandlung, Aufräumen, gemeinsame Bildschirme und Abo-Link (ohne Android). */
class SichtTest {
    private val tag = LocalDate.of(2026, 12, 20)
    private val lena = Person("lena", "Lena", 3)
    private val max = Person("max", "Max", 1)
    private val geschenk = Termin("g", "Geschenk", tag, von = LocalTime.of(17, 0), bis = LocalTime.of(18, 0), sicht = Sicht.OHNE, verborgenVor = listOf("lena"))

    private fun hinUndZurueck(t: Termin) = Umwandlung.termin(Umwandlung.felder(t).put("id", t.id))!!

    @Test fun umwandlungBehaeltSicht() {
        val j = Umwandlung.felder(geschenk)
        assertEquals("ohne", j.getString("sicht"))
        assertEquals(listOf("lena"), (0 until j.getJSONArray("sicht_ohne").length()).map { j.getJSONArray("sicht_ohne").getString(it) })
        assertEquals(geschenk.copy(), hinUndZurueck(geschenk).copy(geaendertAm = null, erstelltAm = null))
        val ich = geschenk.copy(sicht = Sicht.NUR_ICH, verborgenVor = emptyList())
        assertEquals(Sicht.NUR_ICH, hinUndZurueck(ich).sicht)
        val alle = Umwandlung.felder(geschenk.copy(sicht = Sicht.ALLE))
        assertEquals("", alle.getString("sicht"))
        assertEquals(0, alle.getJSONArray("sicht_ohne").length())
    }

    @Test fun aeltererServerOhneFeldIstAlle() {
        val j = Umwandlung.felder(geschenk).put("id", "g")
        j.remove("sicht"); j.remove("sicht_ohne")
        assertEquals(Sicht.ALLE, Umwandlung.termin(j)!!.sicht)
        assertFalse(Umwandlung.termin(j)!!.privat)
    }

    @Test fun aufraeumen() {
        val ids = setOf("lena", "max")
        assertEquals(Sicht.ALLE, Entwurf.aufraeumen(geschenk.copy(verborgenVor = emptyList()), ids).sicht)
        assertEquals(Sicht.ALLE, Entwurf.aufraeumen(geschenk.copy(verborgenVor = listOf("weg")), ids).sicht)
        assertEquals(listOf("lena"), Entwurf.aufraeumen(geschenk.copy(verborgenVor = listOf("lena", "lena", "weg")), ids).verborgenVor)
        assertEquals(emptyList<String>(), Entwurf.aufraeumen(geschenk.copy(sicht = Sicht.NUR_ICH), ids).verborgenVor)
    }

    @Test fun gemeinsameBildschirmeOhnePrivate() {
        val offen = Termin("o", "Turnen", tag)
        val d = Kalenderdaten(listOf(lena, max), listOf(offen, geschenk, geschenk.copy(id = "i", sicht = Sicht.NUR_ICH)))
        assertEquals(3, d.am(tag).size)
        assertEquals(listOf("o"), d.ohnePrivate().am(tag).map { it.id })
        val ohne = Kalenderdaten(listOf(lena), listOf(offen))
        assertTrue(ohne.ohnePrivate() === ohne)
    }

    @Test fun aboKopieOhnePrivate() {
        val termine = listOf(
            Umwandlung.felder(Termin("o", "Turnen", tag)).put("id", "o"),
            Umwandlung.felder(geschenk).put("id", "g"),
        )
        val kopie = AboKopie.kopie(emptyList(), termine, "", Instant.parse("2026-12-01T00:00:00Z"))
        val liste = kopie.getJSONArray("termine")
        assertEquals(listOf("o"), (0 until liste.length()).map { liste.getJSONObject(it).getString("id") })
    }

    /** Link für eine Person: nur ihr Geburtstag und die Namen, die in ihren Terminen vorkommen. */
    @Test fun aboKopieNurNoetiges() {
        fun person(id: String) = JSONObject().put("id", id).put("name", id).put("birthday", "2015-03-01 00:00:00.000Z")
        val personen = listOf(person("lena"), person("max"), person("oma"))
        val termine = listOf(
            Umwandlung.felder(Termin("o", "Turnen", tag, personen = listOf("lena"), holtAb = "oma")).put("id", "o"),
            Umwandlung.felder(Termin("m", "Skat", tag, personen = listOf("max"))).put("id", "m"),
        )
        val jetzt = Instant.parse("2026-12-01T00:00:00Z")
        val eine = AboKopie.kopie(personen, termine, "lena", jetzt).getJSONObject("personen")
        assertEquals(setOf("lena", "oma"), eine.keys().asSequence().toSet())
        assertTrue(eine.getJSONObject("lena").has("birthday"))
        assertTrue(!eine.getJSONObject("oma").has("birthday"))
        val alle = AboKopie.kopie(personen, termine, "", jetzt).getJSONObject("personen")
        assertEquals(3, alle.length())
        assertTrue(alle.getJSONObject("max").has("birthday"))
    }

    @Test fun kurztext() {
        assertEquals("Nicht für Lena", sichtKurz(geschenk, listOf(lena, max)))
        assertEquals("Nicht für Lena und Max", sichtKurz(geschenk.copy(verborgenVor = listOf("lena", "max")), listOf(lena, max)))
        assertEquals("Nur für dich", sichtKurz(geschenk.copy(sicht = Sicht.NUR_ICH), listOf(lena)))
        assertEquals(null, sichtKurz(geschenk.copy(sicht = Sicht.ALLE), listOf(lena)))
    }


    @Test fun nurFuer() {
        val t = geschenk.copy(sicht = Sicht.NUR_FUER, verborgenVor = emptyList(), nurFuer = listOf("max"))
        val j = Umwandlung.felder(t)
        assertEquals("mit", j.getString("sicht"))
        assertEquals("max", j.getJSONArray("sicht_mit").getString(0))
        assertEquals(0, j.getJSONArray("sicht_ohne").length())
        assertEquals(listOf("max"), hinUndZurueck(t).nurFuer)
        assertTrue(hinUndZurueck(t).privat)
        // ohne Person: nur ich (lieber zu eng als für alle)
        assertEquals(Sicht.NUR_ICH, Entwurf.aufraeumen(t.copy(nurFuer = listOf("weg")), setOf("lena", "max")).sicht)
        assertEquals(Sicht.NUR_ICH, hinUndZurueck(t.copy(nurFuer = emptyList())).sicht)
        assertEquals("Nur für Max", sichtKurz(t, listOf(lena, max)))
        val d = Kalenderdaten(listOf(lena, max), listOf(t))
        assertTrue(d.ohnePrivate().am(tag).isEmpty())
    }

    @Test fun warnungBeiDoppelterOderHandyloserPerson() {
        val renateHand = Person("r1", "Renate", 2)
        val renateHandy = Person("r2", "Renate", 4, nutzer = "u2")
        val t = geschenk.copy(verborgenVor = listOf("r1"))
        val w = ohneHandyWarnung(t, listOf(renateHand, renateHandy, max))
        assertTrue(w!!.contains("zweimal"))
        assertEquals(null, ohneHandyWarnung(t.copy(verborgenVor = listOf("r1", "r2")), listOf(renateHand, renateHandy, max))?.takeIf { it.contains("zweimal") })
        assertTrue(ohneHandyWarnung(geschenk.copy(verborgenVor = listOf("max")), listOf(max))!!.contains("kein Handy"))
        assertEquals(null, ohneHandyWarnung(geschenk.copy(verborgenVor = listOf("r2")), listOf(renateHandy)))
    }
}
