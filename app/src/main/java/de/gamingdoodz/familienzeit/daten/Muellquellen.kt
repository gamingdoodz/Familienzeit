package de.gamingdoodz.familienzeit.daten

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Ein Abfallbetrieb aus dem Verzeichnis (server/daten/abfall-orte.json, liegt der App bei). */
data class Betrieb(val system: String, val kennung: String, val name: String, val basis: String = "")

/**
 * Ein Ort im Verzeichnis: Name, Betrieb und Schlüssel beim Betrieb.
 * [ortsteil] ist gesetzt, wenn der Ort über einen Ortsteil gefunden wurde („Unterrombach“ gehört zu Aalen).
 */
data class MuellOrt(val name: String, val betrieb: Betrieb, val schluessel: String, val ortsteil: String? = null) {
    /** Für die Anzeige: „Unterrombach (Aalen)“. */
    val anzeige: String get() = if (ortsteil == null) name else "$ortsteil ($name)"
}

/** Straße oder Hausnummer zur Auswahl. */
data class Wahl(val name: String, val schluessel: String)

/**
 * Verzeichnis der Orte, für die der Müllkalender automatisch gefunden wird. Erzeugt jeden Monat der
 * Workflow „Müllkalender-Orte“ (werkzeuge/abfall_orte.py, Liste der Betriebe aus dem freien Projekt
 * hacs_waste_collection_schedule, MIT-Lizenz). Ortsteile („Unterrombach“ → Aalen) aus OpenStreetMap über
 * openpotato/openplzapi.data (ODbL) und GeoNames (CC BY 4.0).
 */
class Muellorte(
    val orte: List<MuellOrt>,
    val stand: String,
    /** Ortsteile, die nicht selbst im Verzeichnis stehen: Name und Index des Orts in [orte]. */
    val teile: List<Pair<String, Int>> = emptyList(),
) {
    /** Vorbereitete Namen (klein, ohne Umlaute, in Wörtern), damit die Suche beim Tippen nicht ruckelt. */
    private class Name(val n: String, val woerter: List<String>)

    private fun name(t: String): Name = Muell.normal(t).let { Name(it, it.split(' ')) }

    private val ortNamen: List<Name> by lazy { orte.map { name(it.name) } }
    private val teilNamen: List<Name> by lazy {
        // Mit dem Ort dahinter, damit auch „Aalen Unterrombach“ den Ortsteil findet
        teile.map { (t, i) -> name(t + " " + orte.getOrNull(i)?.name.orEmpty()) }
    }

    private fun rang(nm: Name, q: String, teileQ: List<String>): Int? {
        val n = nm.n
        return when {
            n == q -> 0
            n.startsWith(q) -> 1
            nm.woerter.any { it.startsWith(q) } -> 2
            // Mehrere Wörter („Aalen Unterrombach“, „Bad Urach Hengen“): jedes passt zu einem Wortanfang
            teileQ.size > 1 && teileQ.all { t -> nm.woerter.any { it.startsWith(t) } } -> 2
            q.length >= 4 && n.contains(q) -> 3
            // Ortsteil unbekannt: der Ort selbst („Aalen“ für „Aalen Unterrombach“)
            n.length >= 3 && q.startsWith("$n ") -> 4
            else -> null
        }
    }

    /** Orte, deren Name mit dem Eingetippten beginnt (Wortanfänge und Ortsteile zählen auch), beste zuerst. */
    fun suchen(eingabe: String, hoechstens: Int = 30): List<MuellOrt> {
        val q = Muell.normal(eingabe)
        if (q.length < 2) return emptyList()
        val teileQ = q.split(' ').filter { it.isNotBlank() }
        val treffer = ArrayList<Triple<Int, Int, MuellOrt>>()
        ortNamen.forEachIndexed { i, nm ->
            rang(nm, q, teileQ)?.let { treffer += Triple(it, nm.n.length, orte[i]) }
        }
        // Ortsteile („Unterrombach“ → Aalen)
        teilNamen.forEachIndexed { i, nm ->
            val r = rang(nm, q, teileQ) ?: return@forEachIndexed
            if (r == 4) return@forEachIndexed
            val (teil, idx) = teile[i]
            val o = orte.getOrNull(idx) ?: return@forEachIndexed
            treffer += Triple(r, nm.n.length, o.copy(ortsteil = teil))
        }
        return treffer.asSequence()
            .sortedWith(compareBy({ it.first }, { it.second }, { it.third.anzeige }))
            .map { it.third }
            .distinctBy { Triple(it.anzeige, it.betrieb, it.schluessel) }
            .take(hoechstens)
            .toList()
    }

    /** Ortsteile eines Orts (für den Hinweis bei der Straßensuche). */
    fun ortsteileVon(o: MuellOrt): List<String> {
        val i = orte.indexOfFirst { it.name == o.name && it.schluessel == o.schluessel && it.betrieb == o.betrieb }
        if (i < 0) return emptyList()
        return teile.filter { it.second == i }.map { it.first }
    }

    companion object {
        val LEER = Muellorte(emptyList(), "")

        fun lesen(text: String): Muellorte {
            val o = JSONObject(text)
            val a = o.getJSONArray("anbieter")
            val betriebe = (0 until a.length()).map { i ->
                val b = a.getJSONObject(i)
                Betrieb(b.getString("s"), b.getString("k"), b.optString("n"), b.optString("b"))
            }
            val l = o.getJSONArray("orte")
            // Ungültige Einträge überspringen, ohne dass sich die Indizes für die Ortsteile verschieben
            val roh = (0 until l.length()).map { i ->
                val e = l.getJSONArray(i)
                betriebe.getOrNull(e.getInt(1))?.let { MuellOrt(e.getString(0), it, e.getString(2)) }
            }
            val neuerIndex = IntArray(roh.size) { -1 }
            var n = 0
            roh.forEachIndexed { i, m -> if (m != null) neuerIndex[i] = n++ }
            val t = o.optJSONArray("teile")
            val teile = if (t == null) emptyList() else (0 until t.length()).mapNotNull { i ->
                val e = t.getJSONArray(i)
                val idx = e.getInt(1)
                neuerIndex.getOrNull(idx)?.takeIf { it >= 0 }?.let { e.getString(0) to it }
            }
            return Muellorte(roh.filterNotNull(), o.optString("stand"), teile)
        }
    }
}

/**
 * Abholtermine direkt beim Abfallbetrieb holen (vom Handy aus, nicht über unseren Server).
 * Systeme: AWIDO (viele Landkreise in Bayern, z. B. AWV Nordschwaben), AbfallNavi (regio iT),
 * Jumomind/MyMuell, Abfall+ (abfall.io, altes Formular „aio“ und neue Schnittstelle „aio3“).
 * Dazu jeder Kalender-Link (iCal/ICS) einer Gemeinde.
 * Alle Aufrufe blockieren: im Hintergrund aufrufen.
 */
object Muellquellen {
    class Fehler(val satz: String) : IOException(satz)

    /** Zum Testen austauschbar: Adresse -> Antworttext. */
    var holen: (String) -> String = ::laden

    /** Zum Testen austauschbar: POST (Adresse, Inhalt, Inhaltstyp, weitere Kopfzeilen) -> Antworttext. */
    var senden: (String, String, String, Map<String, String>) -> String = ::ladenPost

    private const val AWIDO = "https://awido.cubefour.de/WebServices/Awido.Service.svc/secure"

    private fun k(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun liste(url: String): JSONArray = runCatching { JSONArray(holen(url)) }
        .getOrElse { if (it is Fehler) throw it else throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.") }

    private fun objekt(url: String): JSONObject = runCatching { JSONObject(holen(url)) }
        .getOrElse { if (it is Fehler) throw it else throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.") }

    private fun jumo(b: String) = "https://$b.jumomind.com/mmapp/api.php"

    // ---------------- Straßen und Hausnummern ----------------

    private val STRASSENENDE = listOf(
        "strasse", "str", "weg", "platz", "gasse", "allee", "ring", "damm", "ufer", "steig", "pfad", "chaussee", "stieg", "winkel", "zeile", "promenade",
    )

    /** Sieht die Liste nach Ortsteilen statt Straßen aus? (Höchstens ein Drittel klingt nach Straße, wie bei kleinen Gemeinden.) */
    fun sindOrtsteile(l: List<Wahl>): Boolean {
        if (l.size < 2) return false
        val strassig = l.count { w -> Muell.normal(w.name).split(' ').any { t -> STRASSENENDE.any { t.endsWith(it) } } }
        return strassig * 3 <= l.size
    }

    fun strassen(o: MuellOrt): List<Wahl> {
        val b = o.betrieb
        return when (b.system) {
            "awido" -> liste("$AWIDO/getGroupedStreets/${k(o.schluessel)}?client=${k(b.kennung)}").let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("value").trim(), it.get("key").toString()) }
            }
            "navi" -> liste("${b.basis}/orte/${k(o.schluessel)}/strassen").let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("name").trim(), it.get("id").toString()) }
            }
            "jumo" -> {
                val (stadt, bereich, hatStrassen) = jumoOrt(o.schluessel)
                if (!hatStrassen) return listOf(Wahl("", bereich))
                val a = liste("${jumo(b.kennung)}?r=streets&city_id=${k(stadt)}")
                (0 until a.length()).map { a.getJSONObject(it) }.map { s ->
                    // Hausnummern mit eigenem Bereich hängen an der Straße: "nr|bereich;nr|bereich"
                    val nummern = s.optJSONArray("houseNumbers")
                    val zusatz = if (nummern != null && nummern.length() > 0) {
                        "#" + (0 until nummern.length()).joinToString(";") { i ->
                            val p = nummern.getJSONArray(i)
                            p.getString(0).replace("|", "").replace(";", "") + "|" + p.get(1)
                        }
                    } else ""
                    Wahl(s.optString("name").trim(), s.get("area_id").toString() + zusatz)
                }
            }
            "aio" -> {
                val f = Aio.schritte(b.kennung, Aio.zuweisungen(o.schluessel))
                val auswahl = f.auswahl ?: return emptyList()
                auswahl.optionen.map { (name, wert) -> Wahl(name, Aio.anhaengen(o.schluessel, auswahl.feld, wert)) }
            }
            "stadt" -> emptyList() // Straße wird gesucht, siehe strassenSuchen
            "aio3" -> {
                val (art, id, hn) = aio3Ort(o.schluessel)
                if (hn.isNotBlank()) return listOf(Wahl("", "|$hn|"))
                val g = Aio3(b)
                val feld = if (art == "d") "district" else "city"
                val st = g.frage("query S(\$id:ID!){ $feld(id:\$id){ streets { id name idHouseNumber } } }", JSONObject().put("id", id))
                    .optJSONObject(feld)?.optJSONArray("streets") ?: JSONArray()
                val bezirk = if (art == "d") id else ""
                (0 until st.length()).map { st.getJSONObject(it) }.map {
                    Wahl(it.optString("name").trim(), it.get("id").toString() + "|" + it.optStr("idHouseNumber") + "|" + bezirk)
                }
            }
            else -> emptyList()
        }.filter { it.schluessel.isNotBlank() }.sortedWith(compareBy({ Muell.normal(it.name) }))
    }

    /** Hausnummern, falls die Straße in mehrere Bezirke geteilt ist (sonst leer). */
    fun hausnummern(o: MuellOrt, strasse: Wahl): List<Wahl> {
        val b = o.betrieb
        val l = when (b.system) {
            "awido" -> liste("$AWIDO/getStreetAddons/${k(strasse.schluessel)}?client=${k(b.kennung)}").let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("value").trim(), it.get("key").toString()) }
            }
            "navi" -> objekt("${b.basis}/strassen/${k(strasse.schluessel)}").optJSONArray("hausNrList")?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("nr").trim(), it.get("id").toString()) }
            } ?: emptyList()
            "jumo" -> strasse.schluessel.substringAfter('#', "").split(';').filter { it.contains('|') }.map {
                Wahl(it.substringBefore('|').trim(), it.substringAfter('|'))
            }
            "aio" -> {
                val f = Aio.schritte(b.kennung, Aio.zuweisungen(strasse.schluessel))
                val auswahl = f.auswahl ?: return emptyList()
                auswahl.optionen.map { (name, wert) -> Wahl(name, Aio.anhaengen(strasse.schluessel, auswahl.feld, wert)) }
            }
            "aio3" -> aio3Hausnummern(b, strasse.schluessel)
            "stadt" -> if (b.kennung == "leipzig") leipzigNummern(strasse.schluessel) else emptyList()
            else -> emptyList()
        }
        // Eine einzige (oft leere) Nummer heißt: keine Wahl nötig
        if (l.size <= 1) return emptyList()
        // Bei Jumomind nur fragen, wenn die Nummern wirklich verschiedene Bezirke haben
        if (b.system == "jumo" && l.map { it.schluessel }.distinct().size <= 1) return emptyList()
        return l.sortedWith(compareBy({ it.name.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }, { it.name }))
    }

    // ---------------- Termine ----------------

    fun abfuhren(q: Muellquelle): List<Abfuhr> = when (q.system) {
        "awido" -> awido(q)
        "navi" -> navi(q)
        "jumo" -> jumoTermine(q)
        "aio" -> aioTermine(q)
        "aio3" -> aio3Termine(q)
        "stadt" -> stadtTermine(q)
        Muellquelle.LINK -> ausLink(q.link)
        else -> emptyList()
    }

    private val TAG = DateTimeFormatter.ofPattern("yyyyMMdd")

    private fun awido(q: Muellquelle): List<Abfuhr> {
        val schluessel = q.hausnummerSchluessel.ifBlank { q.strasseSchluessel }
        val d = objekt("$AWIDO/getData/${k(schluessel)}?fractions=&client=${k(q.betrieb)}")
        val fr = d.optJSONArray("fracts") ?: JSONArray()
        val namen = (0 until fr.length()).map { fr.getJSONObject(it) }.associate { it.optString("snm") to it.optString("nm") }
        val kal = d.optJSONArray("calendar") ?: JSONArray()
        return (0 until kal.length()).map { kal.getJSONObject(it) }
            .filter { !it.isNull("ad") } // ohne Adresse: Feiertag
            .flatMap { e ->
                val tag = runCatching { LocalDate.parse(e.getString("dt"), TAG) }.getOrNull() ?: return@flatMap emptyList()
                val f = e.optJSONArray("fr") ?: JSONArray()
                (0 until f.length()).mapNotNull { namen[f.getString(it)]?.let { n -> Abfuhr(tag, n) } }
            }
            .filter { !Muell.keineAbholung(it.art) }
    }

    private fun navi(q: Muellquelle): List<Abfuhr> {
        val fr = liste("${q.basis}/fraktionen")
        val namen = (0 until fr.length()).map { fr.getJSONObject(it) }.associate { it.get("id").toString() to it.optString("name") }
        val ziel = if (q.hausnummerSchluessel.isNotBlank()) "hausnummern/${k(q.hausnummerSchluessel)}" else "strassen/${k(q.strasseSchluessel)}"
        val param = namen.keys.joinToString("&") { "fraktion=${k(it)}" }
        val a = liste("${q.basis}/$ziel/termine" + if (param.isNotEmpty()) "?$param" else "")
        return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { e ->
            val tag = runCatching { LocalDate.parse(e.getString("datum")) }.getOrNull() ?: return@mapNotNull null
            val art = namen[e.optJSONObject("bezirk")?.get("fraktionId")?.toString()] ?: return@mapNotNull null
            Abfuhr(tag, art)
        }
    }

    private fun jumoOrt(s: String): Triple<String, String, Boolean> {
        val t = s.split('|')
        return Triple(t.getOrElse(0) { "" }, t.getOrElse(1) { "" }, t.getOrElse(2) { "1" } != "0")
    }

    private fun jumoTermine(q: Muellquelle): List<Abfuhr> {
        val (stadt, ortBereich, _) = jumoOrt(q.ortSchluessel)
        val bereich = q.hausnummerSchluessel.ifBlank { q.strasseSchluessel.substringBefore('#').ifBlank { ortBereich } }
        val url = jumo(q.betrieb)
        val arten = liste("$url?r=trash&city_id=${k(stadt)}&area_id=${k(bereich)}")
        val namen = (0 until arten.length()).map { arten.getJSONObject(it) }.flatMap { t ->
            listOf(t.optString("name") to t.optString("title"), t.optString("_name") to t.optString("title"))
        }.filter { it.first.isNotBlank() }.toMap()
        val a = liste("$url?r=dates/0&city_id=${k(stadt)}&area_id=${k(bereich)}&ws=3")
        return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { e ->
            val tag = runCatching { LocalDate.parse(e.getString("day")) }.getOrNull() ?: return@mapNotNull null
            val art = namen[e.optString("trash_name")] ?: e.optString("title").ifBlank { return@mapNotNull null }
            Abfuhr(tag, art)
        }
    }

    // ---------------- Großstädte mit eigener Adresssuche ----------------

    /** Straße wird beim Betrieb gesucht (Großstädte), statt aus einer Liste gewählt. */
    fun sucht(o: MuellOrt): Boolean = o.betrieb.system == "stadt"

    /** Hausnummer wird eingetippt (der Betrieb liefert keine Liste). */
    fun freieNummer(o: MuellOrt): Boolean = o.betrieb.system == "stadt" && o.betrieb.kennung in setOf("berlin", "koeln", "stuttgart")

    private const val BSR = "https://umnewforms.bsr.de/p/de.bsr.adressen.app"
    private const val KOELN = "https://www.awbkoeln.de/api"
    private const val LEIPZIG = "https://stadtreinigung-leipzig.de"
    private const val STUTTGART = "https://service.stuttgart.de/lhs-services/aws"

    /** Straßen zum Eingetippten (ab 3 Buchstaben). */
    fun strassenSuchen(o: MuellOrt, eingabe: String): List<Wahl> {
        val t = eingabe.trim()
        if (t.length < 3) return emptyList()
        return when (o.betrieb.kennung) {
            "berlin" -> liste("$BSR/streetNames?searchQuery=${k(t)}").let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("label").ifBlank { it.optString("value") }, it.optString("value")) }
            }
            "koeln" -> (objekt("$KOELN/streets?street_name=${k(t)}&building_number=1&form=json").optJSONArray("data") ?: JSONArray()).let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.distinctBy { it.optString("street_code") }.map {
                    val name = it.optString("street_name").trim()
                    Wahl(name + it.optString("district").takeIf { d -> d.isNotBlank() }?.let { d -> " ($d)" }.orEmpty(), name)
                }
            }
            "stuttgart" -> (objekt("$STUTTGART/strassennamen?street=${k(t)}").optJSONArray("suggestions") ?: JSONArray()).let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("value"), it.optString("data").ifBlank { it.optString("value") }) }
            }
            "leipzig" -> leipzigStrassen(t).let { l ->
                val mehrfach = l.groupingBy { it.optString("name") }.eachCount()
                l.map {
                    val name = it.optString("name").trim()
                    val zusatz = if ((mehrfach[name] ?: 0) > 1) " (${it.optString("district")})" else ""
                    Wahl(name + zusatz, name + "|" + it.optString("postalcode"))
                }
            }
            else -> emptyList()
        }.filter { it.schluessel.isNotBlank() }
            // Passendes zuerst (Köln liefert auch Ähnliches)
            .sortedWith(compareBy({ !Muell.normal(it.name).startsWith(Muell.normal(t)) }, { !Muell.normal(it.name).contains(Muell.normal(t)) }))
    }

    private fun stuttgartAbfrage(strasse: String, nr: String, heute: LocalDate): String {
        val f = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val formular = holen("$STUTTGART/abfuhrtermine")
        val arten = Regex("<input[^>]*name=\"calendar\\[wastetype\\]\\[\\]\"[^>]*>").findAll(formular).mapNotNull { m ->
            Regex("value=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1)
        }.toList()
        // Versteckte Felder des Formulars (z. B. Prüfzeichen) mitschicken; das Sitzungs-Cookie hält der CookieManager
        val versteckt = Aio.lesen(formular).felder.toList()
        val felder = versteckt + listOf(
            "calendar[street]" to strasse, "calendar[streetnr]" to nr,
            // Stuttgart erlaubt nur bis Ende Januar des nächsten Jahres
            "calendar[datefrom]" to heute.format(f), "calendar[dateto]" to LocalDate.of(heute.year + 1, 1, 31).format(f),
        ) + arten.map { "calendar[wastetype][]" to it } + ("calendar[submit]" to "")
        return senden("$STUTTGART/abfuhrtermine", felder.joinToString("&") { "${k(it.first)}=${k(it.second)}" }, "application/x-www-form-urlencoded", emptyMap())
    }

    /** Tabelle „awstable“: Zeile mit Art (th) und Datum in der zweiten Spalte; weitere Zeilen erben die Art. */
    internal fun stuttgartTabelle(html: String): List<Abfuhr> {
        val tabelle = Regex("<table[^>]*id=\"awstable\"[^>]*>(.*?)</table>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.get(1) ?: return emptyList()
        val datum = Regex("(\\d{2})\\.(\\d{2})\\.(\\d{4})")
        var art = ""
        return Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).findAll(tabelle).mapNotNull { z ->
            val zellen = Regex("<(th|td)[^>]*>(.*?)</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).findAll(z.groupValues[1])
                .map { it.groupValues[1].lowercase() to Aio.entschluesseln(it.groupValues[2].replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim() }
                .toList()
            if (zellen.firstOrNull()?.first == "th" && zellen[0].second.isNotBlank()) art = zellen[0].second
            val d = zellen.drop(1).firstNotNullOfOrNull { datum.find(it.second) } ?: return@mapNotNull null
            if (art.isBlank()) return@mapNotNull null
            val (t, m, j) = d.destructured
            runCatching { Abfuhr(LocalDate.of(j.toInt(), m.toInt(), t.toInt()), art) }.getOrNull()
        }.toList()
    }

    private fun leipzigStrassen(t: String): List<JSONObject> =
        (objekt("$LEIPZIG/rest/odata/Streets?search=${k(t)}").optJSONArray("results") ?: JSONArray()).let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }
        }

    /** Leipzig: Hausnummern der Straße (Schlüssel „Name|PLZ“), je mit ihren Abfuhr-Positionen. */
    private fun leipzigNummern(strasse: String): List<Wahl> {
        val name = strasse.substringBefore('|')
        val plz = strasse.substringAfter('|', "")
        val s = leipzigStrassen(name).firstOrNull { it.optString("name") == name && (plz.isBlank() || it.optString("postalcode") == plz) }
            ?: return emptyList()
        val n = s.optJSONArray("numbers") ?: return emptyList()
        return (0 until n.length()).map { n.getJSONObject(it) }.map { e ->
            val p = e.optJSONArray("position_nos") ?: JSONArray()
            Wahl(e.optString("number").trim(), (0 until p.length()).joinToString(",") { p.get(it).toString() })
        }.filter { it.schluessel.isNotBlank() }
    }

    private val BSR_ARTEN = mapOf(
        "BI" to "Biogut", "HM" to "Hausmüll", "LT" to "Laubtonne", "WS" to "Wertstoffe", "WB" to "Weihnachtsbaum",
        "BM" to "Restabfall", "BB" to "Bioabfall", "WG" to "Leichtverpackung", "WT" to "Wertstoffe", "PP" to "Papier",
    )

    private val KOELN_ARTEN = mapOf("grey" to "Restmülltonne", "blue" to "Papiertonne", "brown" to "Biotonne", "wertstoff" to "Wertstofftonne")

    private fun stadtTermine(q: Muellquelle, heute: LocalDate = LocalDate.now()): List<Abfuhr> {
        val nr = q.hausnummerSchluessel.ifBlank { q.hausnummer }.trim()
        return when (q.betrieb) {
            "berlin" -> {
                val a = liste("$BSR/plzSet/plzSet?searchQuery=${k("${q.strasseSchluessel}:::$nr")}")
                if (a.length() == 0) throw Fehler("Diese Hausnummer kennt die BSR nicht. Prüf die Schreibweise, z. B. 12a.")
                val id = a.getJSONObject(0).optString("value")
                val von = heute.withDayOfMonth(1)
                val filter = "AddrKey eq '$id' and DateFrom eq datetime'${von}T00:00:00' and DateTo eq datetime'${von.plusYears(1)}T00:00:00'"
                val tage = objekt("$BSR/abfuhrEvents?filter=${k(filter)}").optJSONObject("dates") ?: JSONObject()
                tage.keys().asSequence().flatMap { tag ->
                    val l = tage.optJSONArray(tag) ?: JSONArray()
                    (0 until l.length()).asSequence().map { l.getJSONObject(it) }.mapNotNull { e ->
                        val datum = runCatching { LocalDate.parse(e.optString("serviceDate_actual"), DateTimeFormatter.ofPattern("dd.MM.yyyy")) }
                            .getOrElse { runCatching { LocalDate.parse(tag) }.getOrNull() } ?: return@mapNotNull null
                        val art = BSR_ARTEN[e.optString("category")] ?: return@mapNotNull null
                        val firma = e.optString("disposalComp").trim()
                        Abfuhr(datum, if (firma.isBlank() || firma == "BSR") art else "$art ($firma)")
                    }
                }.toList().sortedBy { it.tag }
            }
            "koeln" -> {
                val a = objekt("$KOELN/streets?street_name=${k(q.strasseSchluessel)}&building_number=${k(nr.ifBlank { "1" })}&form=json").optJSONArray("data")
                val e = a?.optJSONObject(0) ?: throw Fehler("Diese Adresse kennt die AWB Köln nicht.")
                val bis = heute.plusYears(1)
                val d = objekt(
                    "$KOELN/calendar?street_code=${k(e.optString("street_code"))}&building_number=${k(e.optString("building_number"))}" +
                        "&start_year=${heute.year}&start_month=${heute.monthValue}&end_year=${bis.year}&end_month=${bis.monthValue}&form=json",
                ).optJSONArray("data") ?: JSONArray()
                (0 until d.length()).map { d.getJSONObject(it) }.mapNotNull { t ->
                    val tag = runCatching { LocalDate.of(t.getInt("year"), t.getInt("month"), t.getInt("day")) }.getOrNull() ?: return@mapNotNull null
                    val typ = t.optString("type")
                    Abfuhr(tag, KOELN_ARTEN[typ] ?: typ.replaceFirstChar { it.uppercase() })
                }.sortedBy { it.tag }
            }
            "stuttgart" -> stuttgartTabelle(stuttgartAbfrage(q.strasseSchluessel, nr, heute))
            "leipzig" -> {
                val pos = q.hausnummerSchluessel.ifBlank { leipzigNummern(q.strasseSchluessel).firstOrNull()?.schluessel.orEmpty() }
                if (pos.isBlank()) throw Fehler("Für diese Adresse hat die Stadtreinigung keine Termine.")
                val name = (q.strasse + " " + q.hausnummer).trim()
                val ics = holen("$LEIPZIG/wir-kommen-zu-ihnen/abfallkalender/ical.ics?position_nos=${k(pos)}&name=${k(name)}&mode=download")
                ausIcs(ics, heute).map { it.copy(art = it.art.removeSuffix(",").trim()) }
            }
            else -> emptyList()
        }.filter { !Muell.keineAbholung(it.art) }
    }

    // ---------------- Abfall+ (abfall.io) ----------------

    private fun JSONObject.optStr(n: String): String = if (isNull(n)) "" else opt(n)?.toString().orEmpty()

    /** „c:123|456“ -> (Art c/d, id, Hausnummer-id oder leer). */
    private fun aio3Ort(s: String): Triple<String, String, String> {
        val art = s.substringBefore(':', "c")
        val rest = s.substringAfter(':')
        return Triple(art, rest.substringBefore('|'), rest.substringAfter('|', ""))
    }

    /** Neue Abfall+-Schnittstelle (GraphQL): Schlüssel vom Betrieb holen, dann fragen. */
    private class Aio3(val betrieb: String, val herkunft: String) {
        constructor(b: Betrieb) : this(b.kennung, b.basis)

        private val schluessel: String by lazy {
            val t = holen("${Aio.ADRESSE}?key=${k(betrieb)}")
            runCatching { JSONObject(t).getString("apiKey") }
                .getOrElse { throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.") }
        }

        fun frage(query: String, variablen: JSONObject = JSONObject()): JSONObject {
            val kopf = mutableMapOf("x-abfallplus-api-key" to schluessel)
            if (herkunft.startsWith("http")) {
                kopf["Origin"] = herkunft.trimEnd('/')
                kopf["Referer"] = herkunft.trimEnd('/') + "/"
            }
            val t = senden(Aio.GRAPHQL, JSONObject().put("query", query).put("variables", variablen).toString(), "application/json", kopf)
            val o = runCatching { JSONObject(t) }.getOrElse { throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.") }
            if (o.has("errors") && o.optJSONObject("data") == null) throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.")
            return o.optJSONObject("data") ?: JSONObject()
        }
    }

    /** Straßen-Schlüssel „strasse|hausnummer|bezirk“. */
    private fun aio3Hausnummern(b: Betrieb, strasse: String): List<Wahl> {
        val t = strasse.split('|')
        if (t.getOrElse(1) { "" }.isNotBlank()) return emptyList()
        val v = JSONObject().put("s", t[0]).put("d", t.getOrElse(2) { "" }.ifBlank { null } ?: JSONObject.NULL)
        val a = Aio3(b).frage("query H(\$s:ID!,\$d:ID){ street(id:\$s){ houseNumbers(idDistrict:\$d){ id name } } }", v)
            .optJSONObject("street")?.optJSONArray("houseNumbers") ?: JSONArray()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { Wahl(it.optString("name").trim(), it.get("id").toString()) }
    }

    private fun aio3Termine(q: Muellquelle, heute: LocalDate = LocalDate.now()): List<Abfuhr> {
        val b = Betrieb("aio3", q.betrieb, q.betriebName, q.basis)
        val g = Aio3(b)
        val hn = q.hausnummerSchluessel.ifBlank { q.strasseSchluessel.split('|').getOrElse(1) { "" } }.ifBlank {
            // Nur eine Hausnummer (dann wurde nicht gefragt): die nehmen
            aio3Hausnummern(b, q.strasseSchluessel).firstOrNull()?.schluessel.orEmpty()
        }
        if (hn.isBlank()) throw Fehler("Für diese Adresse hat der Abfallbetrieb keine Termine.")
        val arten = g.frage("query W(\$h:ID!){ houseNumber(id:\$h){ wasteTypes { id } } }", JSONObject().put("h", hn))
            .optJSONObject("houseNumber")?.optJSONArray("wasteTypes") ?: JSONArray()
        val ids = JSONArray().apply { for (i in 0 until arten.length()) put(arten.getJSONObject(i).get("id").toString()) }
        val v = JSONObject().put("h", hn).put("a", heute.minusDays(7).toString()).put("b", heute.plusDays(400).toString())
            .put("w", if (ids.length() > 0) ids else JSONObject.NULL)
        val a = g.frage(
            "query A(\$h:ID!,\$w:[ID],\$a:Date,\$b:Date){ appointments(idHouseNumber:\$h, wasteTypes:\$w, dateMin:\$a, dateMax:\$b, showInactive:false){ date wasteType { name } } }", v,
        ).optJSONArray("appointments") ?: JSONArray()
        return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { e ->
            val tag = runCatching { LocalDate.parse(e.getString("date").take(10)) }.getOrNull() ?: return@mapNotNull null
            val art = e.optJSONObject("wasteType")?.optString("name").orEmpty().trim().ifBlank { return@mapNotNull null }
            Abfuhr(tag, art)
        }.filter { !Muell.keineAbholung(it.art) }
    }

    private fun aioTermine(q: Muellquelle, heute: LocalDate = LocalDate.now()): List<Abfuhr> {
        // Jede Stufe trägt alle gewählten Felder: die genaueste nehmen
        val schluessel = q.hausnummerSchluessel.ifBlank { q.strasseSchluessel.ifBlank { q.ortSchluessel } }
        val ics = Aio.export(q.betrieb, Aio.zuweisungen(schluessel), heute)
        if (!ics.contains("BEGIN:VCALENDAR")) throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.")
        return ausIcs(ics, heute)
    }

    /**
     * Altes Abfall+-Formular (api.abfall.io): Schritt für Schritt wie auf der Webseite des Betriebs.
     * Schlüssel sind die gewählten Felder, z. B. „f_id_kommune=1316&f_id_strasse=8811“.
     */
    internal object Aio {
        const val ADRESSE = "https://api.abfall.io/"
        const val GRAPHQL = "https://widgets.abfall.io/graphql"
        private const val MODUS = "d6c5855a62cf32a4dadbc2831f0f295f"

        class Auswahl(val feld: String, val aktion: String, val optionen: List<Pair<String, String>>)
        class Formular(val felder: Map<String, String>, val auswahl: Auswahl?)

        fun zuweisungen(s: String): List<Pair<String, String>> =
            s.split('&').filter { it.contains('=') }.map { it.substringBefore('=') to it.substringAfter('=') }

        fun anhaengen(s: String, feld: String, wert: String): String =
            (zuweisungen(s).filter { it.first != feld } + (feld to wert)).joinToString("&") { "${it.first}=${it.second}" }

        private fun url(betrieb: String, aktion: String) = "$ADRESSE?key=${k(betrieb)}&modus=$MODUS&waction=${k(aktion)}"

        private fun form(felder: Map<String, String>) = felder.entries.joinToString("&") { "${k(it.key)}=${k(it.value)}" }

        private fun posten(betrieb: String, aktion: String, felder: Map<String, String>): String =
            senden(url(betrieb, aktion), form(felder), "application/x-www-form-urlencoded", emptyMap())

        fun entschluesseln(s: String) = s.replace("&quot;", "\"").replace("&#039;", "'").replace("&#39;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&")

        private val INPUT = Regex("<input\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val ATTR = Regex("([\\w\\-\\[\\]]+)\\s*=\\s*\"([^\"]*)\"")
        private val SELECT = Regex("<select\\b([^>]*)>(.*?)</select>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val OPTION = Regex("<option\\b([^>]*)>([^<]*)", RegexOption.IGNORE_CASE)

        /** Versteckte Felder und die nächste Auswahl aus einer Antwort lesen. */
        fun lesen(html: String): Formular {
            val felder = linkedMapOf<String, String>()
            INPUT.findAll(html).forEach { m ->
                val a = ATTR.findAll(m.value).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                if (a["type"]?.lowercase() == "hidden" && !a["name"].isNullOrBlank()) felder[a["name"]!!] = entschluesseln(a["value"].orEmpty())
            }
            val auswahl = SELECT.findAll(html).mapNotNull { m ->
                val a = ATTR.findAll(m.groupValues[1]).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                val feld = a["name"] ?: return@mapNotNull null
                if (!feld.startsWith("f_id_")) return@mapNotNull null
                val optionen = OPTION.findAll(m.groupValues[2]).mapNotNull { o ->
                    val wert = ATTR.findAll(o.groupValues[1]).firstOrNull { it.groupValues[1].lowercase() == "value" }?.groupValues?.get(2)
                        ?: return@mapNotNull null
                    val name = entschluesseln(o.groupValues[2]).trim()
                    if (wert.isBlank() || wert == "0" || name.isBlank()) null else name to wert
                }.toList()
                Auswahl(feld, a["awk-data-onchange-submit-waction"] ?: "auswahl_${feld.removePrefix("f_id_")}_set", optionen)
            }.firstOrNull()
            return Formular(felder, auswahl)
        }

        /** Formular öffnen und die Felder der Reihe nach setzen; zurück kommt die nächste Auswahl. */
        fun schritte(betrieb: String, zuweisungen: List<Pair<String, String>>): Formular {
            var f = lesen(posten(betrieb, "init", emptyMap()))
            val felder = LinkedHashMap(f.felder)
            for ((feld, wert) in zuweisungen) {
                val aktion = f.auswahl?.takeIf { it.feld == feld }?.aktion ?: "auswahl_${feld.removePrefix("f_id_")}_set"
                felder[feld] = wert
                f = lesen(posten(betrieb, aktion, felder))
                felder.putAll(f.felder)
            }
            return Formular(felder, f.auswahl)
        }

        fun export(betrieb: String, zuweisungen: List<Pair<String, String>>, heute: LocalDate): String {
            val f = schritte(betrieb, zuweisungen)
            val felder = LinkedHashMap(f.felder)
            // Nur eine Wahl übrig (z. B. „Alle Hausnummern“): nehmen
            f.auswahl?.optionen?.singleOrNull()?.let { felder[f.auswahl.feld] = it.second }
            zuweisungen.forEach { felder[it.first] = it.second }
            felder["f_abfallarten_index_max"] = "0"
            felder["f_abfallarten"] = ""
            felder["f_zeitraum"] = "${heute.minusDays(7).format(TAG)}-${heute.plusDays(365).format(TAG)}"
            return posten(betrieb, "export_ics", felder)
                .replace(Regex("<br[^\\n]*|<b[^\\n]*"), "")
        }
    }

    /** Kalender-Link der Gemeinde: jede Abholung als Termin, Serien werden aufgelöst. */
    fun ausLink(link: String, heute: LocalDate = LocalDate.now()): List<Abfuhr> {
        val text = KalenderLink.laden(link)
        return ausIcs(text, heute)
    }

    fun ausIcs(text: String, heute: LocalDate = LocalDate.now()): List<Abfuhr> {
        val datei = Ics.lesen(text)
        val termine = Uebernahme.umwandeln(datei.termine, Kalenderdaten(emptyList(), emptyList()), nurKommende = true, heute = heute).termine
        val ende = heute.plusDays(400)
        return termine.flatMap { t ->
            val titel = kurzerTitel(t.titel)
            if (t.wiederholung == null) {
                listOf(Abfuhr(t.beginn, titel))
            } else {
                generateSequence(maxOf(t.beginn, heute)) { it.plusDays(1) }.takeWhile { !it.isAfter(ende) }
                    .filter { tag -> t.vorkommenAm(tag)?.beginn == tag }
                    .map { Abfuhr(it, titel) }.toList()
            }
        }.filter { !Muell.keineAbholung(it.art) }
    }

    /** „Abfuhr: Restmüll (2-wöchentlich)“ wird „Restmüll“; Ortsangaben nach Bindestrich bleiben weg. */
    fun kurzerTitel(t: String): String {
        var s = t.trim()
        s = s.replace(Regex("^(abfuhr|leerung|abholung|termin|müllabfuhr)\\s*[:\\-–]?\\s*", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("\\s*\\([^)]*\\)\\s*$"), "")
        return s.trim().take(40).ifBlank { t.trim().take(40) }
    }

    // ---------------- Netz ----------------

    init {
        // Manche Betriebe (z. B. Stuttgart) brauchen ein Sitzungs-Cookie zwischen Formular und Abfrage
        if (java.net.CookieHandler.getDefault() == null) java.net.CookieHandler.setDefault(java.net.CookieManager())
    }

    private fun laden(url: String): String = verbinden(url, null, "", emptyMap())

    private fun ladenPost(url: String, inhalt: String, typ: String, kopf: Map<String, String>): String =
        verbinden(url, inhalt, typ, kopf)

    private fun verbinden(url: String, inhalt: String?, typ: String, kopf: Map<String, String>): String {
        val v = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json, text/html, text/calendar, */*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "FamilienZeit (Familienkalender-App; Kontakt: hitradar.app@gmail.com)")
                kopf.forEach { (n, w) -> setRequestProperty(n, w) }
                if (inhalt != null) {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "$typ; charset=UTF-8")
                }
            }
        } catch (e: Exception) {
            throw Fehler("Der Abfallbetrieb ist gerade nicht erreichbar.")
        }
        try {
            val code = try {
                if (inhalt != null) v.outputStream.use { it.write(inhalt.toByteArray()) }
                v.responseCode
            } catch (e: IOException) {
                throw Fehler("Keine Verbindung. Bist du online?")
            }
            if (code !in 200..299) throw Fehler("Der Abfallbetrieb antwortet gerade nicht ($code). Versuch es später noch einmal.")
            return v.inputStream.use { it.readBytes().decodeToString() }
        } catch (e: Fehler) {
            throw e
        } catch (e: IOException) {
            throw Fehler("Die Verbindung ist abgebrochen. Versuch es noch einmal.")
        } finally {
            v.disconnect()
        }
    }
}
