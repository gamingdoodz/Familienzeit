package de.gamingdoodz.familienzeit.daten

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Müllkalender: Abholtermine der Tonnen stehen als ganztägige Termine im Familienkalender,
 * damit sie überall auftauchen (Woche, Widgets, Web, Wand, Abend-Hinweis „Für morgen“).
 *
 * Diese Datei ist ohne Android und ohne Netz, damit sie sich einfach testen lässt (MuellTest).
 * Abholen bei den Abfallbetrieben: [Muellquellen]. Einrichten und Auffrischen: [Muellkalender].
 */

/** Art der Tonne: Farbe und Symbol im Kalender. Gespeichert wird nur der Titel des Betriebs. */
enum class Tonne(val titel: String, val symbol: String, val farbeHell: Long, val farbeDunkel: Long) {
    REST("Restmüll", "🗑️", 0xFF505A62, 0xFFB7C0C7),
    BIO("Biotonne", "🌿", 0xFF7A5230, 0xFFD2B48C),
    PAPIER("Papier", "📰", 0xFF1E63C6, 0xFF9CC3FF),
    GELB("Gelbe Tonne", "♻️", 0xFF9A7400, 0xFFFFDB6E),
    GLAS("Glas", "🍾", 0xFF2E7D32, 0xFFA5D6A7),
    GRUEN("Grüngut", "🌱", 0xFF4E7D1E, 0xFFC5E1A5),
    SPERR("Sperrmüll", "🛋️", 0xFF8A4B14, 0xFFFFCC99),
    SCHADSTOFF("Schadstoffe", "🔋", 0xFFB3261E, 0xFFFFB4AB),
    SONST("Abholung", "🚛", 0xFF5D5C72, 0xFFC8C6E0),
    ;

    companion object {
        /** Art aus dem Namen beim Betrieb oder im Kalender-Link („Restabfall 2wö“, „Wertstofftonne“, „PPK“ …). */
        fun erkennen(name: String): Tonne {
            val n = Muell.normal(name)
            fun hat(vararg w: String) = w.any { n.contains(it) }
            return when {
                hat("sperr") -> SPERR
                hat("schadstoff", "umweltmobil", "giftmobil", "problemabfall", "problemstoff", "sondermuell", "schadstoffmobil") -> SCHADSTOFF
                hat("bio", "braun", "kompost", "organ", "kuechenabfall") -> BIO
                hat("papier", "pappe", "ppk", "karton", "blau") -> PAPIER
                hat("gelb", "wertstoff", "verpackung", "lvp", "plastik", "leichtstoff") -> GELB
                hat("glas") -> GLAS
                hat("gruen", "garten", "baum", "laub", "strauch", "schnitt") -> GRUEN
                hat("rest", "haus", "schwarz", "grau") -> REST
                else -> SONST
            }
        }
    }
}

/** Eine Abholung: Tag und Name der Tonne beim Betrieb. */
data class Abfuhr(val tag: LocalDate, val art: String) {
    val tonne: Tonne get() = Tonne.erkennen(art)
}

/** Woher die Termine kommen. Wird auf dem Handy gemerkt (JSON), damit es sich selbst auffrischen kann. */
data class Muellquelle(
    /** awido, navi, jumo, aio (Abfall+ alt), aio3 (Abfall+ neu) oder link */
    val system: String,
    /** Kennung des Betriebs (z. B. awv-nordschwaben) */
    val betrieb: String = "",
    /** Adresse der Schnittstelle (nur AbfallNavi) */
    val basis: String = "",
    /** Name des Betriebs für die Anzeige */
    val betriebName: String = "",
    val ort: String = "",
    val ortSchluessel: String = "",
    val strasse: String = "",
    val strasseSchluessel: String = "",
    val hausnummer: String = "",
    val hausnummerSchluessel: String = "",
    /** Kalender-Link (nur bei system = link) */
    val link: String = "",
) {
    /** Kurz für die Anzeige: „Munningen, Laub“. */
    val adresse: String
        get() = if (system == LINK) linkName(link)
        else listOf(ort, listOf(strasse, hausnummer).filter { it.isNotBlank() }.joinToString(" "))
            .filter { it.isNotBlank() }.distinct().joinToString(", ")

    /** Gleiche Adresse ergibt auf jedem Handy dieselben Termin-ids (keine Doppelten). */
    val kennung: String
        get() = if (system == LINK) "link|$link" else "$system|$betrieb|$ortSchluessel|$strasseSchluessel|$hausnummerSchluessel"

    fun json(): JSONObject = JSONObject()
        .put("system", system).put("betrieb", betrieb).put("basis", basis).put("betriebName", betriebName)
        .put("ort", ort).put("ortSchluessel", ortSchluessel).put("strasse", strasse).put("strasseSchluessel", strasseSchluessel)
        .put("hausnummer", hausnummer).put("hausnummerSchluessel", hausnummerSchluessel).put("link", link)

    companion object {
        const val LINK = "link"

        fun aus(o: JSONObject) = Muellquelle(
            system = o.optString("system"), betrieb = o.optString("betrieb"), basis = o.optString("basis"),
            betriebName = o.optString("betriebName"), ort = o.optString("ort"), ortSchluessel = o.optString("ortSchluessel"),
            strasse = o.optString("strasse"), strasseSchluessel = o.optString("strasseSchluessel"),
            hausnummer = o.optString("hausnummer"), hausnummerSchluessel = o.optString("hausnummerSchluessel"),
            link = o.optString("link"),
        )

        private fun linkName(link: String): String =
            runCatching { java.net.URL(link).host.removePrefix("www.") }.getOrDefault("Kalender-Link")
    }
}

/** Alles, was zur Einrichtung auf diesem Handy gehört. */
data class Muelleinrichtung(
    val quelle: Muellquelle,
    /** Gewählte Tonnen (Namen wie beim Betrieb). */
    val arten: Set<String>,
    /** Erinnerung am Vorabend, Minuten nach Mitternacht; null = keine eigene Erinnerung. */
    val vorabend: Int? = 18 * 60,
    /** Zuletzt erfolgreich abgeholt (Millisekunden). */
    val zuletzt: Long = 0,
    /** Letzter bekannter Abholtag (zum Erkennen, wann neue Termine fällig sind). */
    val bis: LocalDate? = null,
) {
    fun json(): String = JSONObject()
        .put("quelle", quelle.json())
        .put("arten", JSONArray(arten.sorted()))
        .put("vorabend", vorabend ?: -1)
        .put("zuletzt", zuletzt)
        .put("bis", bis?.toString() ?: "")
        .toString()

    companion object {
        fun aus(text: String?): Muelleinrichtung? = runCatching {
            val o = JSONObject(text ?: return null)
            val a = o.getJSONArray("arten")
            Muelleinrichtung(
                quelle = Muellquelle.aus(o.getJSONObject("quelle")),
                arten = (0 until a.length()).map { a.getString(it) }.toSet(),
                vorabend = o.optInt("vorabend", 18 * 60).takeIf { it >= 0 },
                zuletzt = o.optLong("zuletzt"),
                bis = o.optString("bis").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
            )
        }.getOrNull()
    }
}

object Muell {
    /** Klein, ohne Umlaute und Akzente, einfache Leerzeichen. */
    fun normal(t: String): String {
        val klein = t.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        val ascii = if (klein.all { it < '\u0080' }) klein
        else java.text.Normalizer.normalize(klein, java.text.Normalizer.Form.NFD).replace(AKZENTE, "")
        return ascii.replace(ANDERE, " ").trim()
    }

    private val AKZENTE = Regex("\\p{M}")
    private val ANDERE = Regex("[^a-z0-9]+")

    private const val ZEICHEN = "abcdefghijklmnopqrstuvwxyz0123456789"
    private const val VORSILBE = "mll"

    /**
     * Feste id für eine Abholung: „mll“ + 11 Zeichen aus einer Prüfsumme + Prüfzeichen (15 Zeichen wie bei PocketBase).
     * Dieselbe Adresse ergibt auf jedem Handy dieselbe id, so entstehen beim Auffrischen keine Doppelten.
     */
    fun id(familie: String, quelle: String, a: Abfuhr): String {
        val roh = MessageDigest.getInstance("SHA-256").digest("$familie|$quelle|${a.tag}|${Muell.normal(a.art)}".toByteArray())
        val mitte = (0 until 11).map { ZEICHEN[(roh[it].toInt() and 0xFF) % ZEICHEN.length] }.joinToString("")
        val ohne = VORSILBE + mitte
        return ohne + pruefzeichen(ohne)
    }

    private fun pruefzeichen(s: String): Char = ZEICHEN[s.sumOf { it.code * 7 + 3 } % ZEICHEN.length]

    /** Stammt der Termin aus dem Müllkalender? (Prüfzeichen schließt zufällige ids praktisch aus.) */
    fun ist(t: Termin): Boolean = istId(t.id)

    fun istId(id: String): Boolean =
        id.length == 15 && id.startsWith(VORSILBE) && id[14] == pruefzeichen(id.substring(0, 14))

    /** Tonne eines Müll-Termins, sonst null. */
    fun tonneVon(t: Termin): Tonne? = if (ist(t)) Tonne.erkennen(t.titel) else null

    /** Gehört standardmäßig dazu? Tonnen am Haus ja; Container, Ferien, Sammlungen auf Anmeldung nein. */
    fun vorgewaehlt(art: String): Boolean {
        val n = Muell.normal(art)
        if (listOf("container", "ferien", "feiertag", "direktanlieferung", "anmeldung", "kuehl", "reifen", "folie").any { n.contains(it) }) return false
        return Tonne.erkennen(art) in setOf(Tonne.REST, Tonne.BIO, Tonne.PAPIER, Tonne.GELB, Tonne.GLAS)
    }

    /**
     * Vorauswahl für eine Adresse. Gibt es von einer Tonne mehrere Rhythmen („Restabfall 2wö“, „Restabfall 4wö Lila“),
     * muss die Familie selbst wählen: dann ist keiner davon vorgewählt.
     */
    fun vorauswahl(arten: Collection<String>): Set<String> {
        val passend = arten.filter(::vorgewaehlt)
        return passend.groupBy { Tonne.erkennen(it) }.values.filter { it.size == 1 }.flatten().toSet()
    }

    /** Tonnen, bei denen die Familie zwischen mehreren Rhythmen wählen muss. */
    fun mehrdeutig(arten: Collection<String>): List<Tonne> =
        arten.filter(::vorgewaehlt).groupBy { Tonne.erkennen(it) }.filter { it.value.size > 1 }.keys.toList()

    /** Arten, die keine Abholung sind (stehen bei manchen Betrieben im selben Kalender). */
    fun keineAbholung(art: String): Boolean {
        val n = Muell.normal(art)
        return n.isBlank() || n == "ferien" || n.startsWith("ferien ") || n.contains("feiertag") || n.contains("schulferien")
    }

    /** Erinnerung in Minuten vor 9 Uhr des Abholtags (so rechnet [de.gamingdoodz.familienzeit.benachrichtigung.Erinnerungsplan]). */
    fun erinnerungMinuten(vorabend: Int): Int = 24 * 60 - vorabend + 9 * 60

    /** Die Termine für den Kalender: ab [heute], nur die gewählten Arten, eine pro Tag und Tonne. */
    fun termine(
        familie: String,
        e: Muelleinrichtung,
        abfuhren: List<Abfuhr>,
        heute: LocalDate = LocalDate.now(),
    ): List<Termin> {
        val kennung = e.quelle.kennung
        val notiz = "Automatisch aus dem Müllkalender" + (e.quelle.betriebName.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
        return abfuhren.asSequence()
            .filter { !it.tag.isBefore(heute) && it.art in e.arten }
            .distinctBy { it.tag to Muell.normal(it.art) }
            .sortedWith(compareBy({ it.tag }, { it.tonne.ordinal }))
            .map { a ->
                Termin(
                    id = id(familie, kennung, a),
                    titel = a.art.trim(),
                    beginn = a.tag,
                    notiz = notiz,
                    erinnerungen = e.vorabend?.let { listOf(erinnerungMinuten(it)) } ?: emptyList(),
                )
            }.toList()
    }

    /** Was beim Auffrischen passiert. */
    data class Abgleich(val speichern: List<Termin>, val loeschen: List<String>)

    /**
     * Neue Termine mit dem Kalender vergleichen: Neues und Geändertes speichern, kommende Müll-Termine,
     * die es nicht mehr gibt, löschen. Vergangenes bleibt. Was jemand in den Papierkorb gelegt hat, kommt nicht wieder.
     */
    fun abgleichen(neu: List<Termin>, daten: Kalenderdaten, heute: LocalDate = LocalDate.now()): Abgleich {
        val vorhanden = daten.termine.filter(::ist).associateBy { it.id }
        val imPapierkorb = daten.papierkorb.filter(::ist).map { it.id }.toSet()
        val neuIds = neu.map { it.id }.toSet()
        val speichern = neu.filter { t ->
            if (t.id in imPapierkorb) return@filter false
            val alt = vorhanden[t.id] ?: return@filter true
            alt.titel != t.titel || alt.erinnerungen != t.erinnerungen || alt.beginn != t.beginn || alt.notiz != t.notiz
        }
        val loeschen = vorhanden.values.filter { !it.beginn.isBefore(heute) && it.id !in neuIds }.map { it.id }
        return Abgleich(speichern, loeschen)
    }

    /** Was beim Aufräumen alter, von Hand oder per Import eingetragener Tonnen-Termine passiert. */
    data class Ersetzen(
        /** Einzelne alte Termine: in den Papierkorb (zurückholbar). */
        val papierkorb: List<String>,
        /** Alte Serien: die Tage mit Müllkalender-Abholung werden ausgelassen. */
        val serien: List<Termin>,
        /** Müll-Termine einer früheren Adresse oder doppelt eingetragene: ganz weg. */
        val loeschen: List<String> = emptyList(),
    ) {
        val anzahl: Int get() = papierkorb.size + serien.size + loeschen.size
    }

    private val TONNEN_WOERTER = listOf(
        "tonne", "muell", "abfall", "sack", "wertstoff", "altpapier", "glascontainer", "abfuhr", "leerung", "umweltmobil", "schadstoffmobil",
    )

    /** Kurze Titel, die allein schon eine Tonne meinen („Papier“, „Bio“, „Gelbe“). */
    private val KURZ = setOf("papier", "bio", "gelb", "gelbe", "gelber", "rest", "blau", "blaue", "braun", "braune", "glas", "ppk", "lvp")

    /** Sieht der Titel nach Müllabfuhr aus? („Papiertonne in Munningen“, „Gelber Sack“, „Restmüll“, „Papier“) */
    fun siehtNachMuellAus(titel: String): Boolean {
        val n = normal(titel)
        if (TONNEN_WOERTER.any { n.contains(it) }) return true
        val w = n.split(' ').filter { it.isNotBlank() }
        return w.size in 1..2 && w[0] in KURZ
    }

    /**
     * Tonne eines alten Titels. Ortsangaben stören („Restmüll in Laub“ ist keine Laubsammlung):
     * alles ab „in“/„für“ und die Namen von Ort und Straße fallen weg.
     */
    fun tonneImTitel(titel: String, orte: Collection<String> = emptyList()): Tonne {
        var n = " " + normal(titel) + " "
        for (w in listOf(" in ", " fuer ", " im ", " ot ")) {
            val i = n.indexOf(w)
            if (i > 0) n = n.substring(0, i + 1)
        }
        orte.map { normal(it) }.filter { it.length >= 3 }.forEach { n = n.replace(" $it ", " ") }
        return Tonne.erkennen(n)
    }

    /**
     * Was beim Aufräumen weg muss, ab heute (Vergangenes bleibt):
     * - Müll-Termine, die nicht zur jetzigen Einrichtung gehören ([eigene], z. B. nach einem Umzug oder Wechsel der Adresse),
     *   und Müll-Termine, die am selben Tag mit derselben Tonne doppelt stehen.
     * - Alte Tonnen-Termine (von Hand, Foto, Import), ganztägig oder kurz, am selben Tag wie eine Abholung derselben Tonne.
     *   Einzelne kommen in den Papierkorb, bei Serien werden nur die doppelten Tage ausgelassen.
     */
    fun doppelte(
        daten: Kalenderdaten,
        heute: LocalDate = LocalDate.now(),
        eigene: Set<String>? = null,
        orte: Collection<String> = emptyList(),
    ): Ersetzen {
        val alleMuell = daten.termine.filter { ist(it) && !it.beginn.isBefore(heute) }
        if (alleMuell.isEmpty()) return Ersetzen(emptyList(), emptyList())
        val loeschen = mutableListOf<String>()
        // Fremde Adresse: nur wenn die eigene Einrichtung wirklich Termine hat (sonst wäre alles weg)
        val behalten = if (eigene != null && alleMuell.any { it.id in eigene }) {
            alleMuell.filter { it.id in eigene }.also { b -> loeschen += alleMuell.filter { it !in b }.map { it.id } }
        } else alleMuell
        // Doppelt am selben Tag (z. B. zwei Handys mit verschiedener Einrichtung): eigene zuerst, sonst die erste
        behalten.groupBy { it.beginn to normal(it.titel) }
            .values.filter { it.size > 1 }
            .forEach { l ->
                val bleibt = l.firstOrNull { eigene != null && it.id in eigene } ?: l.minBy { it.id }
                loeschen += l.filter { it !== bleibt }.map { it.id }
            }
        val muell = behalten.filter { it.id !in loeschen }
        val nachTag = muell.groupBy { it.beginn }.mapValues { (_, l) -> l.map { Tonne.erkennen(it.titel) }.toSet() }
        val bis = muell.maxOf { it.beginn }
        val papierkorb = mutableListOf<String>()
        val serien = mutableListOf<Termin>()
        for (t in daten.termine) {
            if (ist(t) || t.geburtstagVon != null || t.familie != null) continue
            // Ganztägig oder kurz: höchstens bis zum nächsten Tag (manche Kalender enden um Mitternacht)
            if (ChronoUnit.DAYS.between(t.beginn, t.ende) > 1) continue
            if (!siehtNachMuellAus(t.titel)) continue
            val tonne = tonneImTitel(t.titel, orte)
            fun doppeltAm(tag: LocalDate): Boolean {
                val arten = nachTag[tag] ?: return false
                // Ohne erkennbare Art („Müllabfuhr“) zählt jede Abholung am Tag
                return tonne == Tonne.SONST || tonne in arten
            }
            if (t.wiederholung == null) {
                if (!t.beginn.isBefore(heute) && doppeltAm(t.beginn)) papierkorb += t.id
            } else {
                val tage = nachTag.keys.filter { tag -> !tag.isBefore(heute) && !tag.isAfter(bis) && tag !in t.ausgelassen && t.vorkommenAm(tag)?.beginn == tag && doppeltAm(tag) }
                if (tage.isNotEmpty()) serien += t.copy(ausgelassen = t.ausgelassen + tage)
            }
        }
        return Ersetzen(papierkorb, serien, loeschen.distinct())
    }

    /** Kommende Müll-Termine (zum Entfernen und für die Übersicht). */
    fun kommende(daten: Kalenderdaten, heute: LocalDate = LocalDate.now()): List<Termin> =
        daten.termine.filter { ist(it) && !it.beginn.isBefore(heute) }.sortedBy { it.beginn }

    /** Arten mit ihrer nächsten Abholung, für die Auswahl. */
    fun arten(abfuhren: List<Abfuhr>, heute: LocalDate = LocalDate.now()): List<Pair<String, LocalDate?>> =
        abfuhren.filter { !keineAbholung(it.art) }
            .groupBy { it.art.trim() }
            .map { (art, l) -> art to l.map { it.tag }.filter { !it.isBefore(heute) }.minOrNull() }
            .sortedWith(compareBy({ Tonne.erkennen(it.first).ordinal }, { it.first }))

    /** Soll neu abgeholt werden? Monatlich, und öfter, sobald die bekannten Termine knapp werden. */
    fun auffrischenFaellig(e: Muelleinrichtung, jetztMs: Long, heute: LocalDate = LocalDate.now()): Boolean {
        val tage = (jetztMs - e.zuletzt) / 86_400_000L
        if (tage >= 30) return true
        val bis = e.bis ?: return tage >= 2
        return ChronoUnit.DAYS.between(heute, bis) < 45 && tage >= 2
    }

    /** Text für die Rausstell-Erinnerung: „Restmüll und Papier rausstellen“. */
    fun rausstellen(titel: List<String>): String {
        val l = titel.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val teil = when (l.size) {
            0 -> "Tonne"
            1 -> l[0]
            2 -> "${l[0]} und ${l[1]}"
            else -> l.dropLast(1).joinToString(", ") + " und " + l.last()
        }
        return "Morgen $teil rausstellen"
    }
}
