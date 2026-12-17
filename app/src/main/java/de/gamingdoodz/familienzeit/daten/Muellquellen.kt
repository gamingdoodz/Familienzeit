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

/** Ein Ort im Verzeichnis: Name, Betrieb und Schlüssel beim Betrieb. */
data class MuellOrt(val name: String, val betrieb: Betrieb, val schluessel: String)

/** Straße oder Hausnummer zur Auswahl. */
data class Wahl(val name: String, val schluessel: String)

/**
 * Verzeichnis der Orte, für die der Müllkalender automatisch gefunden wird. Erzeugt jeden Monat der
 * Workflow „Müllkalender-Orte“ (werkzeuge/abfall_orte.py, Liste der Betriebe aus dem freien Projekt
 * hacs_waste_collection_schedule, MIT-Lizenz).
 */
class Muellorte(val orte: List<MuellOrt>, val stand: String) {
    /** Orte, deren Name mit dem Eingetippten beginnt (Wortanfänge zählen auch), beste zuerst. */
    fun suchen(eingabe: String, hoechstens: Int = 30): List<MuellOrt> {
        val q = Muell.normal(eingabe)
        if (q.length < 2) return emptyList()
        return orte.asSequence()
            .mapNotNull { o ->
                val n = Muell.normal(o.name)
                val rang = when {
                    n == q -> 0
                    n.startsWith(q) -> 1
                    n.split(' ').any { it.startsWith(q) } -> 2
                    q.length >= 4 && n.contains(q) -> 3
                    else -> return@mapNotNull null
                }
                rang to o
            }
            .sortedWith(compareBy({ it.first }, { it.second.name.length }, { it.second.name }))
            .map { it.second }
            .take(hoechstens)
            .toList()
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
            val orte = (0 until l.length()).mapNotNull { i ->
                val e = l.getJSONArray(i)
                val b = betriebe.getOrNull(e.getInt(1)) ?: return@mapNotNull null
                MuellOrt(e.getString(0), b, e.getString(2))
            }
            return Muellorte(orte, o.optString("stand"))
        }
    }
}

/**
 * Abholtermine direkt beim Abfallbetrieb holen (vom Handy aus, nicht über unseren Server).
 * Systeme: AWIDO (viele Landkreise in Bayern, z. B. Landratsamt Regensburg), AbfallNavi (regio iT),
 * Jumomind/MyMuell. Dazu jeder Kalender-Link (iCal/ICS) einer Gemeinde.
 * Alle Aufrufe blockieren: im Hintergrund aufrufen.
 */
object Muellquellen {
    class Fehler(val satz: String) : IOException(satz)

    /** Zum Testen austauschbar: Adresse -> Antworttext. */
    var holen: (String) -> String = ::laden

    private const val AWIDO = "https://awido.cubefour.de/WebServices/Awido.Service.svc/secure"

    private fun k(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun liste(url: String): JSONArray = runCatching { JSONArray(holen(url)) }
        .getOrElse { if (it is Fehler) throw it else throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.") }

    private fun objekt(url: String): JSONObject = runCatching { JSONObject(holen(url)) }
        .getOrElse { if (it is Fehler) throw it else throw Fehler("Der Abfallbetrieb hat unerwartet geantwortet.") }

    private fun jumo(b: String) = "https://$b.jumomind.com/mmapp/api.php"

    // ---------------- Straßen und Hausnummern ----------------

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

    private fun laden(url: String): String {
        val v = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "FamilienZeit")
            }
        } catch (e: Exception) {
            throw Fehler("Der Abfallbetrieb ist gerade nicht erreichbar.")
        }
        try {
            val code = try {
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
