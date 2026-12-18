package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Abfuhr
import de.gamingdoodz.familienzeit.daten.Betrieb
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Muelleinrichtung
import de.gamingdoodz.familienzeit.daten.MuellOrt
import de.gamingdoodz.familienzeit.daten.Muellorte
import de.gamingdoodz.familienzeit.daten.Muellquelle
import de.gamingdoodz.familienzeit.daten.Muellquellen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Tonne
import de.gamingdoodz.familienzeit.daten.Vorschau
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class MuellTest {
    private val heute = LocalDate.of(2026, 12, 17)
    private val quelle = Muellquelle("awido", "awv-nordschwaben", betriebName = "AWV Nordschwaben", ort = "Munningen", ortSchluessel = "o1", strasse = "Laub", strasseSchluessel = "s1")

    @After fun zurueck() {
        Muellquellen.holen = { error("kein Netz im Test") }
        Muellquellen.senden = { _, _, _, _ -> error("kein Netz im Test") }
    }

    @Test fun mehrereWoerterSuchen() {
        val json = """{"stand":"2026-12-17","anbieter":[{"s":"aio","k":"goa","n":"Ostalbkreis"},{"s":"aio3","k":"rt","n":"Reutlingen"}],
            "orte":[["Aalen",0,"f_id_kommune=1316"],["Abtsgmünd",0,"f_id_kommune=1317"],["Walddorfhäslach",1,"c:1277|"],["Walddorfhäslach (Häslach)",1,"d:56913|"]]}"""
        val o = Muellorte.lesen(json)
        assertEquals(listOf("Aalen"), o.suchen("Aalen Unterrombach").map { it.name })
        assertEquals("Walddorfhäslach (Häslach)", o.suchen("walddorfhäslach häslach").first().name)
        assertEquals(2, o.suchen("Walddorfhäs").size)
    }

    @Test fun ortsteilListeErkennen() {
        fun w(vararg n: String) = n.map { de.gamingdoodz.familienzeit.daten.Wahl(it, it) }
        assertTrue(Muellquellen.sindOrtsteile(w("Laub", "Mühlhof", "Neuhof", "Ödenthal", "Ringelhof", "Schwörsheim", "Munningen")))
        assertFalse(Muellquellen.sindOrtsteile(w("Aalener Straße", "Ebnater Hauptstraße", "Am Viehtrieb", "Friedrichstr.", "Lindenweg")))
    }

    @Test fun ortsteileFinden() {
        val json = """{"stand":"2026-12-18","anbieter":[{"s":"aio","k":"goa","n":"Ostalbkreis"}],
            "orte":[["Aalen",0,"f_id_kommune=1316"],["Unterschneidheim",0,"f_id_kommune=1400"]],
            "teile":[["Unterrombach",0],["Wasseralfingen",0],["Zipplingen",1]]}"""
        val o = Muellorte.lesen(json)
        val t = o.suchen("unterrombach")
        assertEquals("Unterrombach (Aalen)", t.first().anzeige)
        assertEquals("Aalen", t.first().name)
        assertEquals("f_id_kommune=1316", t.first().schluessel)
        assertEquals("Unterrombach (Aalen)", o.suchen("Aalen Unterrombach").first().anzeige)
        // „Unter“ findet Orte und Ortsteile, auch Ortsteile eines passenden Orts
        assertEquals(listOf("Unterrombach (Aalen)", "Unterschneidheim", "Zipplingen (Unterschneidheim)"), o.suchen("Unter").map { it.anzeige }.sorted())
        assertEquals(listOf("Unterrombach", "Wasseralfingen"), o.ortsteileVon(o.orte[0]))
    }

    // Abfall+ altes Formular, Antworten wie im Probe-Workflow gesehen (gekürzt)
    @Test fun abfallPlusAltAuswerten() {
        val t1 = LocalDate.now().plusDays(3)
        val t2 = LocalDate.now().plusDays(10)
        val f = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")
        val posts = mutableListOf<Pair<String, String>>()
        Muellquellen.senden = { url, inhalt, _, _ ->
            posts += url to inhalt
            when {
                "waction=init" in url -> """<input type="hidden" name="f_posts_json[]" value="a:0:{}" /><input type="hidden" name="tok" value="abc" />
                    <select size="1" name="f_id_kommune" awk-data-onchange-submit-waction="auswahl_kommune_set"><option value="0">Bitte auswählen...</option><option value="1316">Aalen</option></select>"""
                "waction=auswahl_kommune_set" in url -> {
                    assertTrue(inhalt, inhalt.contains("f_id_kommune=1316") && inhalt.contains("tok=abc"))
                    """<input type="hidden" name="f_posts_json[]" value="a:1:{s:12:&quot;f_id_kommune&quot;;}" />
                    <select name="f_id_strasse" awk-data-onchange-submit-waction="auswahl_strasse_set"><option value="0">Bitte auswählen...</option>
                    <option value="8811">Ebnater Hauptstraße</option><option value="7238">Aalener Straße</option></select>"""
                }
                "waction=auswahl_strasse_set" in url -> """<input type="hidden" name="f_posts_json[]" value="a:2:{}" />
                    <select name="f_id_strasse_hnr" awk-data-onchange-submit-waction="auswahl_hnr_set"><option value="8811">Alle Hausnummern</option></select>"""
                "waction=export_ics" in url -> {
                    assertTrue(inhalt, inhalt.contains("f_id_strasse=8811") && inhalt.contains("f_id_strasse_hnr=8811") && inhalt.contains("f_zeitraum="))
                    "BEGIN:VCALENDAR\r\nVERSION:2.0\r\n<b>Hinweis</b>\r\nBEGIN:VEVENT\r\nDTSTART;VALUE=DATE:${t1.format(f)}\r\nSUMMARY:Bioabfall\r\nUID:1\r\nEND:VEVENT\r\n" +
                        "BEGIN:VEVENT\r\nDTSTART;VALUE=DATE:${t2.format(f)}\r\nSUMMARY:Gelber Sack\r\nUID:2\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n"
                }
                else -> error(url)
            }
        }
        val ort = MuellOrt("Aalen", Betrieb("aio", "goa", "Ostalbkreis"), "f_id_kommune=1316")
        val st = Muellquellen.strassen(ort)
        assertEquals(listOf("Aalener Straße", "Ebnater Hauptstraße"), st.map { it.name })
        val ebnat = st[1]
        assertEquals("f_id_kommune=1316&f_id_strasse=8811", ebnat.schluessel)
        assertTrue(Muellquellen.hausnummern(ort, ebnat).isEmpty())
        val q = Muellquelle("aio", "goa", ortSchluessel = ort.schluessel, strasseSchluessel = ebnat.schluessel)
        assertEquals(listOf(Abfuhr(t1, "Bioabfall"), Abfuhr(t2, "Gelber Sack")), Muellquellen.abfuhren(q))
    }

    // Großstädte, Antworten wie im Probe-Workflow gesehen (gekürzt)
    @Test fun berlinUndKoelnAuswerten() {
        Muellquellen.holen = { url ->
            when {
                "streetNames" in url -> """[{"value":"Kurfürstendamm","label":"Kurfürstendamm"},{"value":"Kurfürstenstr.","label":"Kurfürstenstr."}]"""
                "plzSet" in url -> {
                    assertTrue(url, url.contains(java.net.URLEncoder.encode("Kurfürstendamm:::21", "UTF-8")))
                    """[{"value":"0490110001","label":"Kurfürstendamm 21, 10719 Berlin"}]"""
                }
                "abfuhrEvents" in url -> """{"AddrKey":"0490110001","dates":{"2027-01-05":[{"category":"BM","serviceDate_actual":"05.01.2027","disposalComp":"BSR"}],
                    "2027-01-07":[{"category":"WS","serviceDate_actual":"08.01.2027","disposalComp":"ALBA"}]}}"""
                "awbkoeln.de/api/streets" in url -> """{"data":[{"street_name":"Aachener Str.","building_number":"50","street_code":"2","district":"Neustadt-Süd"},
                    {"street_name":"Aachener Str.","building_number":"52","street_code":"2","district":"Neustadt-Süd"}]}"""
                "awbkoeln.de/api/calendar" in url -> {
                    assertTrue(url, url.contains("street_code=2") && url.contains("building_number=50"))
                    """{"data":[{"day":2,"month":1,"year":2027,"type":"grey"},{"day":4,"month":1,"year":2027,"type":"blue"}]}"""
                }
                else -> error(url)
            }
        }
        val berlin = MuellOrt("Berlin", Betrieb("stadt", "berlin", "BSR"), "")
        assertTrue(Muellquellen.sucht(berlin) && Muellquellen.freieNummer(berlin))
        assertTrue(Muellquellen.strassenSuchen(berlin, "Ku").isEmpty())
        val st = Muellquellen.strassenSuchen(berlin, "Kurfürsten")
        assertEquals(listOf("Kurfürstendamm", "Kurfürstenstr."), st.map { it.name })
        val qb = Muellquelle("stadt", "berlin", ort = "Berlin", strasse = st[0].name, strasseSchluessel = st[0].schluessel, hausnummer = "21", hausnummerSchluessel = "21")
        assertEquals(listOf(Abfuhr(LocalDate.of(2027, 1, 5), "Restabfall"), Abfuhr(LocalDate.of(2027, 1, 8), "Wertstoffe (ALBA)")), Muellquellen.abfuhren(qb))

        val koeln = MuellOrt("Köln", Betrieb("stadt", "koeln", "AWB Köln"), "")
        val sk = Muellquellen.strassenSuchen(koeln, "Aachener")
        assertEquals(listOf("Aachener Str. (Neustadt-Süd)"), sk.map { it.name })
        val qk = Muellquelle("stadt", "koeln", ort = "Köln", strasse = sk[0].name, strasseSchluessel = sk[0].schluessel, hausnummer = "50", hausnummerSchluessel = "50")
        assertEquals(listOf(Abfuhr(LocalDate.of(2027, 1, 2), "Restmülltonne"), Abfuhr(LocalDate.of(2027, 1, 4), "Papiertonne")), Muellquellen.abfuhren(qk))
    }

    @Test fun stuttgartTabelle() {
        val html = """<table id="awstable"><tr><th>Restmüll 02-wöchentl.</th><td>Fr</td><td>08.01.2027</td></tr>
            <tr><td>Fr</td><td>22.01.2027</td></tr><tr><th>Altpapier</th><td>Mo</td><td>11.01.2027</td></tr></table>"""
        assertEquals(
            listOf(Abfuhr(LocalDate.of(2027, 1, 8), "Restmüll 02-wöchentl."), Abfuhr(LocalDate.of(2027, 1, 22), "Restmüll 02-wöchentl."), Abfuhr(LocalDate.of(2027, 1, 11), "Altpapier")),
            Muellquellen.stuttgartTabelle(html),
        )
    }

    @Test fun abfallPlusNeuAuswerten() {
        Muellquellen.holen = { url ->
            assertTrue(url, url.startsWith("https://api.abfall.io/?key=rt"))
            """{"apiKey":"geheim","settings":{}}"""
        }
        Muellquellen.senden = { url, inhalt, typ, kopf ->
            assertEquals("https://widgets.abfall.io/graphql", url)
            assertEquals("application/json", typ)
            assertEquals("geheim", kopf["x-abfallplus-api-key"])
            assertEquals("https://www.kreis-reutlingen.de", kopf["Origin"])
            when {
                "streets" in inhalt -> """{"data":{"district":{"streets":[{"id":"56914","name":"Achalmstraße","idHouseNumber":null},{"id":"57073","name":"Galgenbergweg","idHouseNumber":"57073"}]}}}"""
                "houseNumbers" in inhalt -> """{"data":{"street":{"houseNumbers":[{"id":"56914","name":"1"},{"id":"56916","name":"3"}]}}}"""
                "appointments" in inhalt -> {
                    assertTrue(inhalt, inhalt.contains("\"h\":\"56916\"") && inhalt.contains("\"50\""))
                    """{"data":{"appointments":[{"date":"2026-12-28","wasteType":{"name":"Papiertonne"}},{"date":"2027-01-04","wasteType":{"name":"Biotonne"}}]}}"""
                }
                "wasteTypes" in inhalt -> """{"data":{"houseNumber":{"wasteTypes":[{"id":"50","name":"Biotonne"},{"id":"19","name":"Papiertonne"}]}}}"""
                else -> error(inhalt)
            }
        }
        val b = Betrieb("aio3", "rt", "Landkreis Reutlingen", "https://www.kreis-reutlingen.de")
        val ort = MuellOrt("Walddorfhäslach (Häslach)", b, "d:56913|")
        val st = Muellquellen.strassen(ort)
        assertEquals(listOf("Achalmstraße", "Galgenbergweg"), st.map { it.name })
        assertTrue(Muellquellen.hausnummern(ort, st[1]).isEmpty())
        val nr = Muellquellen.hausnummern(ort, st[0])
        assertEquals(listOf("1", "3"), nr.map { it.name })
        val q = Muellquelle("aio3", "rt", basis = b.basis, ortSchluessel = ort.schluessel, strasseSchluessel = st[0].schluessel, hausnummer = "3", hausnummerSchluessel = nr[1].schluessel)
        assertEquals(listOf(Abfuhr(LocalDate.of(2026, 12, 28), "Papiertonne"), Abfuhr(LocalDate.of(2027, 1, 4), "Biotonne")), Muellquellen.abfuhren(q))
    }

    @Test fun tonnenErkennen() {
        val erwartet = mapOf(
            "Restmüll" to Tonne.REST, "Restabfall 2wö" to Tonne.REST, "Hausmüll" to Tonne.REST,
            "Biotonne" to Tonne.BIO, "Bioabfall" to Tonne.BIO, "Papiertonne" to Tonne.PAPIER, "Altpapier 4wö" to Tonne.PAPIER,
            "Blaue Tonne" to Tonne.PAPIER, "PPK" to Tonne.PAPIER, "Gelbe Tonne" to Tonne.GELB, "Gelber Sack" to Tonne.GELB,
            "Wertstofftonne" to Tonne.GELB, "Glas" to Tonne.GLAS, "Grüngut" to Tonne.GRUEN, "Christbaum" to Tonne.GRUEN,
            "Sperrmüll-Sammlung" to Tonne.SPERR, "Umweltmobil" to Tonne.SCHADSTOFF, "Kühlgeräte-Sammlung" to Tonne.SONST,
        )
        erwartet.forEach { (name, tonne) -> assertEquals(name, tonne, Tonne.erkennen(name)) }
    }

    @Test fun vorauswahl() {
        assertTrue(Muell.vorgewaehlt("Restmüll"))
        assertTrue(Muell.vorgewaehlt("Papiertonne"))
        assertTrue(Muell.vorgewaehlt("Gelbe Tonne"))
        assertFalse(Muell.vorgewaehlt("Restmüllcontainer"))
        assertFalse(Muell.vorgewaehlt("Gelber Container"))
        assertFalse(Muell.vorgewaehlt("Sperrmüll-Sammlung"))
        assertFalse(Muell.vorgewaehlt("Ferien"))
        assertTrue(Muell.keineAbholung("Ferien"))
        // Munningen: Tonnen ja, Container und Sammlungen nein
        assertEquals(setOf("Restmüll", "Papiertonne", "Gelbe Tonne"), Muell.vorauswahl(listOf("Restmüll", "Restmüllcontainer", "Papiertonne", "Gelbe Tonne", "Sperrmüll-Sammlung", "Umweltmobil")))
        // Kummerfeld: mehrere Restabfall-Rhythmen, da muss die Familie wählen
        val k = listOf("Restabfall 2wö", "Restabfall 4wö Lila", "Biotonne", "Papiertonne")
        assertEquals(setOf("Biotonne", "Papiertonne"), Muell.vorauswahl(k))
        assertEquals(listOf(Tonne.REST), Muell.mehrdeutig(k))
    }

    @Test fun festeIds() {
        val a = Abfuhr(LocalDate.of(2027, 1, 13), "Restmüll")
        val id = Muell.id("fam", quelle.kennung, a)
        assertEquals(15, id.length)
        assertTrue(id.all { it in 'a'..'z' || it in '0'..'9' })
        assertEquals(id, Muell.id("fam", quelle.kennung, a))
        assertNotEquals(id, Muell.id("fam2", quelle.kennung, a))
        assertNotEquals(id, Muell.id("fam", quelle.kennung, a.copy(art = "Papiertonne")))
        assertTrue(Muell.istId(id))
        // Zufällige ids (auch mit gleicher Vorsilbe) gelten praktisch nie als Müll
        val zufall = java.util.Random(1)
        val zeichen = "abcdefghijklmnopqrstuvwxyz0123456789"
        val treffer = (1..20000).count { Muell.istId("mll" + (1..12).map { zeichen[zufall.nextInt(36)] }.joinToString("")) }
        assertTrue("$treffer", treffer < 1500)
        assertFalse(Muell.istId("abcdefghijklmno"))
    }

    @Test fun termineUndAbgleich() {
        val e = Muelleinrichtung(quelle, setOf("Restmüll", "Papiertonne"), vorabend = 18 * 60)
        val abfuhren = listOf(
            Abfuhr(heute.minusDays(3), "Restmüll"),
            Abfuhr(heute.plusDays(5), "Restmüll"),
            Abfuhr(heute.plusDays(5), "Restmüll"), // doppelt
            Abfuhr(heute.plusDays(6), "Papiertonne"),
            Abfuhr(heute.plusDays(7), "Restmüllcontainer"),
        )
        val t = Muell.termine("fam", e, abfuhren, heute)
        assertEquals(listOf("Restmüll", "Papiertonne"), t.map { it.titel })
        assertTrue(t.all { it.ganztaegig && Muell.ist(it) && it.personen.isEmpty() })
        // 18 Uhr am Vortag = 15 Stunden vor 9 Uhr
        assertEquals(listOf(900), t[0].erinnerungen)
        assertEquals(Tonne.REST, Muell.tonneVon(t[0]))

        // Im Kalender: ein alter Müll-Termin der Vergangenheit, einer, den es nicht mehr gibt, einer im Papierkorb
        val vorbei = Termin(Muell.id("fam", quelle.kennung, Abfuhr(heute.minusDays(3), "Restmüll")), "Restmüll", heute.minusDays(3))
        val weg = Termin(Muell.id("fam", quelle.kennung, Abfuhr(heute.plusDays(9), "Restmüll")), "Restmüll", heute.plusDays(9))
        val geloescht = t[1].copy(geloeschtAm = Instant.now())
        val eigener = Termin("abcdefghijklmno", "Zahnarzt", heute.plusDays(9))
        val daten = Kalenderdaten(emptyList(), listOf(vorbei, weg, geloescht, eigener, t[0]))
        val ab = Muell.abgleichen(t, daten, heute)
        assertEquals(emptyList<String>(), ab.speichern.map { it.titel }) // t[0] unverändert, t[1] im Papierkorb
        assertEquals(listOf(weg.id), ab.loeschen)

        // Andere Erinnerung: wird gespeichert
        val ohne = Muell.termine("fam", e.copy(vorabend = null), abfuhren, heute)
        assertEquals(listOf(ohne[0].id), Muell.abgleichen(ohne, daten, heute).speichern.map { it.id })
    }

    @Test fun einrichtungMerken() {
        val e = Muelleinrichtung(quelle, setOf("Restmüll"), vorabend = null, zuletzt = 5, bis = heute)
        assertEquals(e, Muelleinrichtung.aus(e.json()))
        assertNull(Muelleinrichtung.aus("kaputt"))
        assertEquals("Munningen, Laub", quelle.adresse)
    }

    @Test fun auffrischenFaellig() {
        val tag = 86_400_000L
        val jetzt = 100 * tag
        val e = Muelleinrichtung(quelle, setOf("Restmüll"), zuletzt = jetzt - tag, bis = heute.plusDays(200))
        assertFalse(Muell.auffrischenFaellig(e, jetzt, heute))
        assertTrue(Muell.auffrischenFaellig(e.copy(zuletzt = jetzt - 31 * tag), jetzt, heute))
        // Im Dezember sind nur noch zwei Wochen bekannt: alle zwei Tage nachsehen
        assertTrue(Muell.auffrischenFaellig(e.copy(zuletzt = jetzt - 3 * tag, bis = heute.plusDays(14)), jetzt, heute))
        assertFalse(Muell.auffrischenFaellig(e.copy(zuletzt = jetzt - tag, bis = heute.plusDays(14)), jetzt, heute))
    }

    @Test fun verzeichnisSuchen() {
        val json = """{"stand":"2026-12-17","anbieter":[{"s":"awido","k":"awv-nordschwaben","n":"AWV Nordschwaben"},{"s":"navi","k":"pi","n":"Kreis Pinneberg","b":"https://x/rest"}],
            "orte":[["Wemding",0,"a"],["Regensdorf",0,"b"],["Munningen",0,"c"],["Bad Munningen-Nord",1,"d"]]}"""
        val o = Muellorte.lesen(json)
        assertEquals(4, o.orte.size)
        assertEquals(listOf("Munningen", "Bad Munningen-Nord"), o.suchen("munni").map { it.name })
        assertEquals("https://x/rest", o.suchen("munningen-nord")[0].betrieb.basis)
        assertEquals(listOf("Regensdorf"), o.suchen("regen").map { it.name })
        assertTrue(o.suchen("z").isEmpty())
    }

    @Test fun echtesVerzeichnisHatMunningen() {
        val datei = listOf("../server/daten/abfall-orte.json", "server/daten/abfall-orte.json").map { java.io.File(it) }.firstOrNull { it.exists() } ?: return
        val o = Muellorte.lesen(datei.readText())
        assertTrue(o.orte.size > 1000)
        val z = o.suchen("Munningen").first()
        assertEquals("Munningen", z.name)
        assertEquals("awido", z.betrieb.system)
        assertEquals("awv-nordschwaben", z.betrieb.kennung)
    }

    // Antworten wie im Workflow „Müllkalender-Orte“ gesehen (gekürzt)
    @Test fun awidoAuswerten() {
        Muellquellen.holen = { url ->
            when {
                "getGroupedStreets" in url -> """[{"key":"s-laub","value":"Laub"},{"key":"s-muehl","value":"Mühlhof"}]"""
                "getStreetAddons" in url -> """[{"key":"h1","value":""}]"""
                "getData" in url -> {
                    assertTrue(url, url.contains("getData/s-laub") && url.contains("client=awv-nordschwaben"))
                    """{"fracts":[{"snm":"RM","nm":"Restmüll"},{"snm":"RC","nm":"Restmüllcontainer"},{"snm":"PT","nm":"Papiertonne"},{"snm":"FE","nm":"Ferien"}],
                    "calendar":[{"ad":null,"dt":"20270101","fr":[],"ft":"Neujahr"},{"ad":["Munningen, Laub"],"dt":"20270102","fr":["FE"]},
                    {"ad":["Munningen, Laub","Munningen, Laub"],"dt":"20270113","fr":["RM","RC"]},{"ad":["Munningen, Laub"],"dt":"20270120","fr":["PT"]}]}"""
                }
                else -> error(url)
            }
        }
        val ort = MuellOrt("Munningen", Betrieb("awido", "awv-nordschwaben", "AWV Nordschwaben"), "o1")
        val st = Muellquellen.strassen(ort)
        assertEquals(listOf("Laub", "Mühlhof"), st.map { it.name })
        assertTrue(Muellquellen.hausnummern(ort, st[0]).isEmpty())
        val a = Muellquellen.abfuhren(quelle.copy(strasseSchluessel = "s-laub"))
        assertEquals(
            listOf(Abfuhr(LocalDate.of(2027, 1, 13), "Restmüll"), Abfuhr(LocalDate.of(2027, 1, 13), "Restmüllcontainer"), Abfuhr(LocalDate.of(2027, 1, 20), "Papiertonne")),
            a,
        )
        assertEquals(listOf("Restmüll", "Papiertonne", "Restmüllcontainer").sorted(), Muell.arten(a, heute).map { it.first }.sorted())
    }

    @Test fun abfallNaviAuswerten() {
        Muellquellen.holen = { url ->
            when {
                url.endsWith("/orte/17565527/strassen") -> """[{"id":17565529,"name":"Achter de Kark","hausNrList":[]},{"id":17565537,"name":"Akazienweg","hausNrList":[]}]"""
                url.endsWith("/strassen/17565529") -> """{"id":17565529,"name":"Achter de Kark","hausNrList":[]}"""
                url.endsWith("/fraktionen") -> """[{"id":0,"name":"Restabfall 2wö"},{"id":4,"name":"Biotonne"}]"""
                "/strassen/17565529/termine" in url -> {
                    assertTrue(url, url.contains("fraktion=0") && url.contains("fraktion=4"))
                    """[{"id":1,"bezirk":{"id":9,"fraktionId":0},"datum":"2027-01-14"},{"id":2,"bezirk":{"id":9,"fraktionId":4},"datum":"2027-01-15"}]"""
                }
                else -> error(url)
            }
        }
        val ort = MuellOrt("Kummerfeld", Betrieb("navi", "pi", "Kreis Pinneberg", "https://pi-abfallapp.regioit.de/abfall-app-pi/rest"), "17565527")
        val st = Muellquellen.strassen(ort)
        assertEquals("Achter de Kark", st[0].name)
        assertTrue(Muellquellen.hausnummern(ort, st[0]).isEmpty())
        val q = Muellquelle("navi", "pi", basis = ort.betrieb.basis, ortSchluessel = "17565527", strasseSchluessel = st[0].schluessel)
        assertEquals(listOf(Abfuhr(LocalDate.of(2027, 1, 14), "Restabfall 2wö"), Abfuhr(LocalDate.of(2027, 1, 15), "Biotonne")), Muellquellen.abfuhren(q))
    }

    @Test fun jumomindAuswerten() {
        Muellquellen.holen = { url ->
            when {
                "r=streets" in url -> """[{"name":"Achatweg","_name":"Achatweg","id":"96032","area_id":"1"},
                    {"name":"Lange Straße","id":"2","area_id":"7","houseNumbers":[["1","7"],["2","8"]]}]"""
                "r=trash" in url -> {
                    assertTrue(url, url.contains("area_id=8"))
                    """[{"title":"Bioabfall","name":"DA_BIO","_name":"DA_BIO"},{"title":"Altpapier","name":"DA_PAP","_name":"DA_PAP"}]"""
                }
                "r=dates" in url -> """[{"title":"Altpapier","trash_name":"DA_PAP","day":"2026-12-19"},{"title":"Bioabfall","trash_name":"DA_BIO","day":"2026-12-21"}]"""
                else -> error(url)
            }
        }
        val ort = MuellOrt("Darmstadt", Betrieb("jumo", "mymuell", "MyMuell App"), "9934|0|1")
        val st = Muellquellen.strassen(ort)
        assertEquals(listOf("Achatweg", "Lange Straße"), st.map { it.name })
        val nummern = Muellquellen.hausnummern(ort, st[1])
        assertEquals(listOf("1", "2"), nummern.map { it.name })
        val q = Muellquelle("jumo", "mymuell", ortSchluessel = ort.schluessel, strasseSchluessel = st[1].schluessel, hausnummer = "2", hausnummerSchluessel = nummern[1].schluessel)
        assertEquals(listOf(Abfuhr(LocalDate.of(2026, 12, 19), "Altpapier"), Abfuhr(LocalDate.of(2026, 12, 21), "Bioabfall")), Muellquellen.abfuhren(q))
    }

    @Test fun kalenderLinkAuswerten() {
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:1
            DTSTART;VALUE=DATE:20261222
            SUMMARY:Abfuhr: Restmüll (2-wöchentlich)
            END:VEVENT
            BEGIN:VEVENT
            UID:2
            DTSTART;VALUE=DATE:20261228
            SUMMARY:Biotonne
            RRULE:FREQ=WEEKLY;INTERVAL=2;COUNT=3
            END:VEVENT
            BEGIN:VEVENT
            UID:3
            DTSTART;VALUE=DATE:20261201
            SUMMARY:Papier
            END:VEVENT
            END:VCALENDAR
        """.trimIndent().replace("\n", "\r\n")
        val a = Muellquellen.ausIcs(ics, heute)
        assertEquals(
            listOf(
                Abfuhr(LocalDate.of(2026, 12, 22), "Restmüll"),
                Abfuhr(LocalDate.of(2026, 12, 28), "Biotonne"),
                Abfuhr(LocalDate.of(2027, 1, 11), "Biotonne"),
                Abfuhr(LocalDate.of(2027, 1, 25), "Biotonne"),
            ),
            a.sortedBy { it.tag },
        )
    }

    @Test fun abendHinweis() {
        val e = Muelleinrichtung(quelle, setOf("Restmüll", "Papiertonne"))
        val morgen = heute.plusDays(1)
        val tonnen = Muell.termine("fam", e, listOf(Abfuhr(morgen, "Restmüll"), Abfuhr(morgen, "Papiertonne")), heute)
        val turnen = Termin("abcdefghijklmno", "Turnen", morgen, von = java.time.LocalTime.of(15, 0))
        val h = Vorschau.hinweise(emptyList(), emptyList(), emptyList(), emptyList(), heute, null, tonnen + turnen)
        assertEquals(listOf("Morgen Restmüll und Papiertonne rausstellen", "15:00 Uhr: Turnen"), h.map { it.zeile })
        assertEquals("Morgen Restmüll und Papiertonne rausstellen", Vorschau.titel(h))
    }

    @Test fun kurzeTitel() {
        assertEquals("Restmüll", Muellquellen.kurzerTitel("Abfuhr: Restmüll (2-wöchentlich)"))
        assertEquals("Gelber Sack", Muellquellen.kurzerTitel("Gelber Sack"))
        assertEquals("Morgen Glas rausstellen", Muell.rausstellen(listOf("Glas")))
    }

    @Test fun alteTonnenTermineErsetzen() {
        val e = Muelleinrichtung(quelle, setOf("Papiertonne", "Restmüll"))
        val muell = Muell.termine("fam", e, listOf(Abfuhr(heute, "Papiertonne"), Abfuhr(heute.plusDays(12), "Restmüll"), Abfuhr(heute.plusDays(28), "Papiertonne")), heute)
        val alt = Termin("aaaaaaaaaaaaaa1", "Papiertonne in Munningen", heute)
        val altVorbei = Termin("aaaaaaaaaaaaaa2", "Papiertonne in Munningen", heute.minusDays(28))
        val andereTonne = Termin("aaaaaaaaaaaaaa3", "Gelber Sack", heute.plusDays(12))
        val serie = Termin("aaaaaaaaaaaaaa4", "Restmüll", heute.minusDays(2), wiederholung = de.gamingdoodz.familienzeit.daten.Wiederholung.WOECHENTLICH)
        val restaurant = Termin("aaaaaaaaaaaaaa5", "Restaurant Papier", heute)
        val daten = Kalenderdaten(emptyList(), muell + listOf(alt, altVorbei, andereTonne, serie, restaurant))
        val d = Muell.doppelte(daten, heute)
        assertEquals(listOf(alt.id), d.papierkorb)
        assertEquals(1, d.serien.size)
        assertEquals(setOf(heute.plusDays(12)), d.serien[0].ausgelassen)
        assertTrue(Muell.siehtNachMuellAus("Papiertonne in Munningen"))
        assertFalse(Muell.siehtNachMuellAus("Restaurant"))
    }

    @Test fun wechselUndDoppelteMuellTermine() {
        val e = Muelleinrichtung(quelle, setOf("Papiertonne", "Restmüll"))
        val jetzt = Muell.termine("fam", e, listOf(Abfuhr(heute, "Papiertonne"), Abfuhr(heute.plusDays(7), "Restmüll")), heute)
        // Frühere Adresse (Aalen) und dieselbe Abholung aus einer anderen Einrichtung
        val alteAdresse = Muell.termine("fam", e.copy(quelle = quelle.copy(ort = "Aalen", ortSchluessel = "f_id_kommune=1316")),
            listOf(Abfuhr(heute.plusDays(3), "Restmüll"), Abfuhr(heute.minusDays(3), "Restmüll")), heute.minusDays(5))
        val daten = Kalenderdaten(emptyList(), jetzt + alteAdresse)
        val d = Muell.doppelte(daten, heute, eigene = jetzt.map { it.id }.toSet())
        // Kommendes der alten Adresse geht weg, Vergangenes bleibt
        assertEquals(listOf(alteAdresse.first { it.beginn == heute.plusDays(3) }.id), d.loeschen)
        // Ohne gemerkte ids: doppelt am selben Tag mit gleichem Titel bleibt einmal
        val zweite = Muell.termine("fam", e.copy(quelle = quelle.copy(strasseSchluessel = "anders")), listOf(Abfuhr(heute, "Papiertonne")), heute)
        val d2 = Muell.doppelte(Kalenderdaten(emptyList(), jetzt + zweite), heute)
        assertEquals(1, d2.loeschen.size)
        // Eigene ids, die es (noch) nicht gibt: nichts löschen
        assertTrue(Muell.doppelte(daten, heute, eigene = setOf("mllxxxxxxxxxxxx")).loeschen.isEmpty())
    }

    @Test fun alteTerminMitUhrzeitUndOrtImTitel() {
        val e = Muelleinrichtung(quelle, setOf("Restmüll", "Papier"))
        val muell = Muell.termine("fam", e, listOf(Abfuhr(heute, "Restmüll"), Abfuhr(heute.plusDays(1), "Papier")), heute)
        // Import aus einem anderen Kalender: 6 Uhr bis Mitternacht, „in Laub“ darf nicht als Laub-Sammlung gelten
        val rest = Termin("aaaaaaaaaaaaab1", "Restmüll in Laub", heute, ende = heute.plusDays(1),
            von = java.time.LocalTime.of(6, 0), bis = java.time.LocalTime.MIDNIGHT)
        val papier = Termin("aaaaaaaaaaaaab2", "Papier", heute.plusDays(1))
        val urlaub = Termin("aaaaaaaaaaaaab3", "Mülltrennung erklären", heute, ende = heute.plusDays(5))
        val glasKaufen = Termin("aaaaaaaaaaaaab4", "Glas kaufen beim Baumarkt", heute)
        val d = Muell.doppelte(Kalenderdaten(emptyList(), muell + listOf(rest, papier, urlaub, glasKaufen)), heute, orte = listOf("Munningen", "Laub"))
        assertEquals(listOf(rest.id, papier.id), d.papierkorb)
        assertEquals(Tonne.REST, Muell.tonneImTitel("Restmüll Laub", listOf("Laub")))
        assertEquals(Tonne.REST, Muell.tonneImTitel("Restmüll in Laub"))
    }
}
