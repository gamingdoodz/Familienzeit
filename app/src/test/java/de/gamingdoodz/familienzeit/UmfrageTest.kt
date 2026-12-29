package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.benachrichtigung.Texte
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Moeglichkeit
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.UmfrageAntwort
import de.gamingdoodz.familienzeit.daten.UmfrageGeheimnis
import de.gamingdoodz.familienzeit.daten.UmfrageInhalt
import de.gamingdoodz.familienzeit.daten.Umfragen
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.daten.Zusage
import de.gamingdoodz.familienzeit.konto.Verschluesselung
import de.gamingdoodz.familienzeit.ui.kalender.AntwortArt
import de.gamingdoodz.familienzeit.ui.kalender.WerKommt
import de.gamingdoodz.familienzeit.ui.kalender.moeglichkeiten
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** „Wer kommt?“ und Abstimmungen: Regeln und das Format, das auch die Gästeseite (web/umfrage.js) spricht. */
@RunWith(RobolectricTestRunner::class)
class UmfrageTest {
    private val g = "abcdefghijklmnopqrstuvwxyz012345"
    private val tag = LocalDate.of(2027, 7, 10)
    private val fest = Termin("fest", "Sommerfest", tag, von = LocalTime.of(15, 0), bis = LocalTime.of(18, 0), ort = "Kita")

    private fun ja(id: String, user: String = "", n: Int = 1) = UmfrageAntwort(id, user, id, Zusage.JA, n)
    private fun wahl(id: String, vararg w: String, user: String = "") = UmfrageAntwort(id, user, id, wahl = w.toSet())
    private fun umfrage(inhalt: UmfrageInhalt, vararg a: UmfrageAntwort, user: String = "ich") = Umfrage("u", user, g, inhalt, antworten = a.toList())

    /** Werte aus dem Browser (WebCrypto): Kennung, Schlüssel und Geheimtext müssen gleich herauskommen. */
    @Test fun gleicheRechnungWieImBrowser() {
        assertEquals("f5d211eb0b178d80e2ba9d3b32dd9e3f16a071027f239717838fffedad0dd23b", UmfrageGeheimnis.kennung(g))
        val k = UmfrageGeheimnis.schluessel(g)
        assertEquals("312c9f7f799b8211bd81405202db9e632bd0832cbfc52baf73f0683dd541d2af", k.joinToString("") { "%02x".format(it) })
        val vonOma = "fz1:BwcHBwcHBwcHBwcHLnuq88/e3J+BoeCOh7s/Uq/Mz8sYaSb1+UsKkbi7RS2byicJjmDXbzLRXkPvg5Tq3+qwgtkIAECRnwPllWundPxwBni1k9oNR92g1ZQ5VrHio3laVTObnivJ3WEqYA"
        val a = UmfrageAntwort.aus("a", "", null, Verschluesselung.entschluesseln(k, Umfrage.aad("umfragetest0001", "antwort"), vonOma))!!
        assertEquals(UmfrageAntwort("a", "", "Oma Inge", Zusage.JA, 2, "Ich bringe Kuchen mit"), a)
        // An eine andere Umfrage gehängt lässt sie sich nicht öffnen
        assertNull(Verschluesselung.entschluesseln(k, Umfrage.aad("umfragetest0002", "antwort"), vonOma))
        assertTrue(UmfrageGeheimnis.gueltig(UmfrageGeheimnis.neu()))
        assertTrue(UmfrageGeheimnis.adresse(g).endsWith("/u#$g"))
    }

    @Test fun inhaltHinUndZurueck() {
        val i = UmfrageInhalt(
            zusage = false, von = "Papa", frage = "Welcher Tag passt?",
            moeglich = listOf(Moeglichkeit("1", "Samstag", tag, LocalTime.of(18, 0)), Moeglichkeit("2", "Sonntag", tag.plusDays(1)), Moeglichkeit("3", "Stadtpark", istOrt = true)),
            mehrere = true, schluss = Instant.parse("2027-07-01T22:00:00Z"),
        )
        val mit = Umfrage.mitTermin(i, fest.copy(wiederholung = Wiederholung.WOECHENTLICH), ZoneId.of("Europe/Berlin"))
        assertEquals(mit, UmfrageInhalt.aus(mit.text()))
        assertEquals("2027-07-10T13:00:00Z", mit.beginn)
        assertEquals("2027-07-10T16:00:00Z", mit.ende)
        assertEquals(tag, mit.tag)
        val ganz = Umfrage.mitTermin(i, Termin("t", "Zelten", tag, tag.plusDays(2)))
        assertEquals("2027-07-10" to "2027-07-13", ganz.beginn to ganz.ende)
        assertNull(UmfrageInhalt.aus("kaputt"))
    }

    private fun antwortVomServer(inhalt: UmfrageInhalt, event: String, vararg antworten: JSONObject): JSONObject {
        val k = UmfrageGeheimnis.schluessel(g)
        return JSONObject().put("umfragen", JSONArray().put(
            JSONObject().put("id", "u").put("event", event).put("user", "ich").put("link", g)
                .put("inhalt", Verschluesselung.verschluesseln(k, Umfrage.aad("u", "inhalt"), inhalt.text())).put("antworten", JSONArray(antworten.toList())),
        ))
    }

    private fun geschickt(id: String, text: String, wann: String) = JSONObject().put("id", id).put("user", "").put("updated", wann)
        .put("inhalt", Verschluesselung.verschluesseln(UmfrageGeheimnis.schluessel(g), Umfrage.aad("u", "antwort"), text))

    /** Der Server und Gäste können nichts unterschieben: falscher Termin, Unverschlossenes, zu spät, Unsinn, Drehzeichen. */
    @Test fun nurEchteAntwortenZaehlen() {
        val i = Umfrage.mitTermin(UmfrageInhalt(zusage = true, von = "Papa", schluss = Instant.parse("2027-07-01T00:00:00Z")), fest)
        val lesen = { j: JSONObject -> Umfrage.lesen(j, link = { _, w -> w }) }
        assertTrue(lesen(antwortVomServer(i, "anderer")).isEmpty())
        val u = lesen(
            antwortVomServer(
                i, "fest",
                geschickt("gut", """{"name":"Oma\u202e\n Inge","wert":"ja","anzahl":999}""", "2027-06-30 10:00:00.000Z"),
                geschickt("spaet", """{"name":"Zu spät","wert":"ja"}""", "2027-07-02 10:00:00.000Z"),
                geschickt("unsinn", "kein json", "2027-06-30 10:00:00.000Z"),
                JSONObject().put("id", "offen").put("inhalt", """{"name":"Server","wert":"ja"}""").put("updated", "2027-06-30 10:00:00.000Z"),
            ),
        ).single()
        assertEquals(listOf("gut"), u.antworten.map { it.id })
        assertEquals("Oma Inge", u.antworten.single().name.replace(Regex(" +"), " "))
        assertEquals(20, u.kommen())
    }

    /** Anonym: nichts, was der Server mitschickt, darf eine Stimme zuordnen, und er muss die Abstimmung selbst als anonym führen. */
    @Test fun anonymOhneNamen() {
        val i = UmfrageInhalt(zusage = false, von = "Papa", frage = "Wohin?", moeglich = listOf(Moeglichkeit("1", "See"), Moeglichkeit("2", "Berge")), anonym = true)
        assertEquals(i, UmfrageInhalt.aus(i.text()))
        val j = antwortVomServer(i, "", geschickt("a", """{"name":"Mama","wahl":["1"]}""", "2027-06-30 10:00:00.000Z").put("user", "mama"))
        val lesen = { Umfrage.lesen(j, link = { _, w -> w }, eigene = { setOf("2") }) }
        assertTrue(lesen().isEmpty())
        j.getJSONArray("umfragen").getJSONObject(0).put("anonym", true).put("stimmen", 4).put("gestimmt", true)
        val u = lesen().single()
        assertEquals(listOf(UmfrageAntwort("", "", "", wahl = setOf("1"))), u.antworten)
        assertEquals(4, u.stimmen)
        assertTrue(u.gestimmt)
        assertEquals(setOf("2"), u.eigeneWahl)
        // Neue Stimmen lösen keine Meldung aus, eine neue anonyme Abstimmung schon
        assertTrue(Umfragen.neues(listOf(u.copy(antworten = emptyList())), listOf(u), "ich").isEmpty())
        assertEquals(1, Umfragen.neues(emptyList(), listOf(u), "mama").size)
    }

    @Test fun ergebnisInWorten() {
        val i = UmfrageInhalt(zusage = true, von = "")
        assertEquals("", umfrage(i).ergebnis())
        assertEquals("1 kommt", umfrage(i, ja("a")).ergebnis())
        assertEquals("1 kommt nicht", umfrage(i, UmfrageAntwort("a", "", "a", Zusage.NEIN)).ergebnis())
        assertEquals("4 kommen, 1 vielleicht, 1 nicht", umfrage(i, ja("a", n = 3), ja("b"), UmfrageAntwort("c", "", "c", Zusage.VIELLEICHT), UmfrageAntwort("d", "", "d", Zusage.NEIN)).ergebnis())
    }

    @Test fun vornNurOhneGleichstand() {
        val i = UmfrageInhalt(zusage = false, von = "", moeglich = listOf(Moeglichkeit("1", "A"), Moeglichkeit("2", "B")))
        assertNull(umfrage(i).vorn())
        assertNull(umfrage(i, wahl("a", "1"), wahl("b", "2")).vorn())
        assertEquals("B", umfrage(i, wahl("a", "1", "2"), wahl("b", "2")).vorn()?.text)
    }

    /** Der Server löscht am Ersten eines Monats: daran lässt sich der Tag des Termins nicht ablesen. */
    @Test fun loeschdatumVerraetDenTagNicht() {
        val heute = LocalDate.of(2027, 6, 1)
        assertEquals(Instant.parse("2027-09-01T00:00:00Z"), Umfrage.bis(LocalDate.of(2027, 7, 10), heute))
        assertEquals(Umfrage.bis(LocalDate.of(2027, 7, 3), heute), Umfrage.bis(LocalDate.of(2027, 7, 31), heute))
        // Schon vorbei: trotzdem in der Zukunft, sonst lehnt der Server ab
        assertTrue(Umfrage.bis(LocalDate.of(2020, 1, 1), heute).isAfter(Instant.parse("2027-06-30T00:00:00Z")))
        assertEquals(Instant.parse("2027-12-01T00:00:00Z"), Umfrage.bis(null, heute))
    }

    @Test fun terminUebernehmen() {
        val m = Moeglichkeit("1", "x", tag.plusDays(7), LocalTime.of(23, 0))
        val neu = Umfrage.uebernehmen(fest, m)
        assertEquals(tag.plusDays(7) to LocalTime.of(23, 0), neu.beginn to neu.von)
        // drei Stunden lang, also über Mitternacht
        assertEquals(tag.plusDays(8) to LocalTime.of(2, 0), neu.ende to neu.bis)
        assertEquals(LocalTime.of(15, 0), Umfrage.uebernehmen(fest, m.copy(zeit = null)).von)
        assertEquals("Stadtpark", Umfrage.uebernehmen(fest, Moeglichkeit("1", "Stadtpark", istOrt = true)).ort)
    }

    @Test fun serieGiltNurFuerDiesenTag() {
        val serie = Termin("s", "Training", tag, wiederholung = Wiederholung.WOECHENTLICH)
        val u = umfrage(Umfrage.mitTermin(UmfrageInhalt(zusage = true, von = ""), serie))
        assertEquals(1, Umfrage.zumTermin(listOf(u), serie).size)
        assertTrue(Umfrage.zumTermin(listOf(u), serie.vorkommenAm(tag.plusDays(7))!!).isEmpty())
    }

    @Test fun eingabenAufraeumen() {
        assertEquals(listOf("Pizza", "Nudeln"), moeglichkeiten(AntwortArt.TEXT, listOf(" Pizza ", "", "pizza", "Nudeln"), emptyList()).map { it.text })
        val tage = moeglichkeiten(AntwortArt.TAG, emptyList(), listOf(tag.plusDays(1) to null, tag to LocalTime.of(18, 0), tag to LocalTime.of(18, 0)))
        assertEquals(listOf("Samstag, 10. Juli, 18:00 Uhr", "Sonntag, 11. Juli"), tage.map { it.text })
        assertTrue(moeglichkeiten(AntwortArt.ORT, listOf("Park", "Bad"), emptyList()).all { it.istOrt })
    }

    @Test fun hinweiseNurFuerNeues() {
        val i = UmfrageInhalt(zusage = true, von = "Papa", titel = "Sommerfest")
        val vorher = listOf(umfrage(i, ja("a")))
        val neu = Umfragen.neues(vorher, listOf(umfrage(i, ja("a"), ja("Oma Inge", n = 2), ja("m", user = "ich"))), "ich")
        assertEquals(listOf("Oma Inge"), neu.map { it.antwort?.id })
        val leer = Kalenderdaten(emptyList(), emptyList())
        assertEquals("Oma Inge kommt (2 Personen)" to "Sommerfest", Texte.umfrage(neu[0].umfrage, listOf(neu[0].antwort!!), leer))
        // Abstimmung von jemand anderem: einmal melden, Antworten darauf nicht
        val fremd = umfrage(UmfrageInhalt(zusage = false, von = "Mama", frage = "Was essen wir?"), user = "mama")
        assertEquals(1, Umfragen.neues(emptyList(), listOf(fremd), "ich").size)
        assertTrue(Umfragen.neues(listOf(fremd), listOf(fremd.copy(antworten = listOf(wahl("x", "1")))), "ich").isEmpty())
        assertEquals("Mama fragt: Was essen wir?", Texte.umfrage(fremd, emptyList(), leer).first)
    }

    /** Ein Gast kann sich „Papa“ nennen, bekommt aber nie den Namen oder das Bild der Person. */
    @Test fun gastBleibtGast() {
        val daten = Kalenderdaten(listOf(Person("p", "Papa", 0, nutzer = null)), emptyList())
        val a = ja("Papa").copy(name = "Papa?")
        assertTrue(a.gast)
        assertEquals("Papa? kommt", Texte.umfrage(umfrage(UmfrageInhalt(zusage = true, von = "")), listOf(a), daten).first)
    }

    @Test fun nachrichtUndZeile() {
        val u = umfrage(Umfrage.mitTermin(UmfrageInhalt(zusage = true, von = "Papa"), fest), ja("a", n = 4))
        assertEquals("Sommerfest\nSamstag, 10. Juli, 15:00 bis 18:00 Uhr\nKita\nKommst du? Hier antworten, ohne App:\n${UmfrageGeheimnis.adresse(g)}", WerKommt.nachricht(u))
        assertEquals("4 kommen", WerKommt.kurz(listOf(u), fest))
        assertNull(WerKommt.kurz(emptyList(), fest))
        assertNull(WerKommt.kurz(listOf(u), fest.copy(familie = 1)))
        assertFalse(u.vorbei())
    }
}
