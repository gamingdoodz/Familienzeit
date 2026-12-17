package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Wie oft eine Aufgabe dran ist. Wert wie auf dem Server (`tasks.repeat`). */
enum class AufgabenTakt(val wert: String, val text: String) {
    EINMAL("", "Einmal"),
    TAEGLICH("daily", "Jeden Tag"),
    WERKTAGS("weekdays", "Mo bis Fr"),
    WOECHENTLICH("weekly", "Jede Woche"),
    ;

    companion object {
        fun aus(wert: String?): AufgabenTakt = entries.firstOrNull { it.wert == wert } ?: EINMAL
    }
}

/**
 * Wie sich mehrere Personen eine Aufgabe teilen. Wert wie auf dem Server (`tasks.mode`).
 * Bei nur einer (oder keiner) Person spielt es keine Rolle.
 */
enum class AufgabenArt(val wert: String, val text: String) {
    /** Jeder hakt für sich ab und bekommt seine Sterne. */
    JEDER("", "Jeder für sich"),
    /** Reihum: an jedem Tag (bzw. jeder Woche) ist nur einer dran. Nur bei Wiederkehrenden. */
    ABWECHSELND("turns", "Abwechselnd"),
    /** Zusammen: einer hakt für alle ab, alle bekommen die Sterne. */
    GEMEINSAM("together", "Gemeinsam"),
    ;

    companion object {
        fun aus(wert: String?): AufgabenArt = entries.firstOrNull { it.wert == wert } ?: JEDER
    }
}

/** „Lena“, „Lena und Tim“, „Lena, Tim und Mia“. */
fun namenListe(namen: List<String>): String = when (namen.size) {
    0 -> ""
    1 -> namen.first()
    else -> namen.dropLast(1).joinToString(", ") + " und " + namen.last()
}

/** Eine Aufgabe oder ein Ämtchen (`tasks` auf dem Server). */
data class Aufgabe(
    val id: String,
    val titel: String,
    /** Für wen (Personen-ids). Leer = egal wer. */
    val personen: List<String> = emptyList(),
    /** Fällig am (einmalig) bzw. ab diesem Tag (wiederkehrend). Null = ohne Datum bzw. ab sofort. */
    val tag: LocalDate? = null,
    val takt: AufgabenTakt = AufgabenTakt.EINMAL,
    /** Sterne fürs Erledigen (0 = keine). */
    val sterne: Int = 0,
    /** Konto, das sie eingetragen hat (setzt der Server). */
    val von: String? = null,
    /** Wie mehrere Personen sie sich teilen. */
    val art: AufgabenArt = AufgabenArt.JEDER,
) {
    val wiederkehrend: Boolean get() = takt != AufgabenTakt.EINMAL

    /** Die Art, die wirklich gilt: Abwechselnd nur bei Wiederkehrenden, beides nur bei mehreren Personen. */
    val wirkArt: AufgabenArt
        get() = when {
            personen.size < 2 -> AufgabenArt.JEDER
            art == AufgabenArt.ABWECHSELND && !wiederkehrend -> AufgabenArt.JEDER
            else -> art
        }
}

/** Erledigt-Eintrag (`task_log`): Aufgabe, für wen, an welchem Tag, wie viele Sterne (setzt der Server). */
data class Haken(
    val id: String,
    val aufgabe: String,
    val person: String? = null,
    val tag: LocalDate,
    val sterne: Int = 0,
    val von: String? = null,
)

/**
 * Eine Zeile auf der Liste: eine Aufgabe für eine Person (oder für alle), bei Wiederkehrenden an einem Tag.
 * [erledigt] ist der passende Haken, falls schon abgehakt.
 * [gemeinsam]: bei „Gemeinsam“ alle, die zusammen dran sind ([person] ist dann null).
 */
data class Pflicht(
    val aufgabe: Aufgabe,
    val person: String?,
    val tag: LocalDate?,
    val erledigt: Haken?,
    val gemeinsam: List<String> = emptyList(),
) {
    val schluessel: String get() = "${aufgabe.id}_${person ?: gemeinsam.joinToString("+")}_${tag ?: ""}"
    val istErledigt: Boolean get() = erledigt != null

    /** Alle Personen dieser Zeile (eine, mehrere bei Gemeinsam, keine bei „egal wer“). */
    val leute: List<String> get() = if (person != null) listOf(person) else gemeinsam

    /** Gehört die Zeile zu [id]? Zeilen für „egal wer“ gehören allen. */
    fun fuer(id: String): Boolean = leute.isEmpty() || id in leute
}

/** Die Aufgabenliste in Abschnitten, wie sie der Bildschirm zeigt. */
data class Aufgabenliste(
    val ueberfaellig: List<Pflicht>,
    val heute: List<Pflicht>,
    val bald: List<Pflicht>,
    val irgendwann: List<Pflicht>,
    val erledigt: List<Pflicht>,
) {
    /** Was heute noch zu tun ist (auch Überfälliges). */
    val offenHeute: Int get() = ueberfaellig.size + heute.count { !it.istErledigt }
    val leer: Boolean get() = ueberfaellig.isEmpty() && heute.isEmpty() && bald.isEmpty() && irgendwann.isEmpty() && erledigt.isEmpty()
}

/**
 * Regeln für Aufgaben und Ämtchen ohne Oberfläche: wann dran, was erledigt ist, Abschnitte, Sterne der Woche.
 * Getestet in AufgabenTest.
 */
object Aufgaben {

    /** Ist die wiederkehrende Aufgabe an [tag] dran? Einmalige: am Fälligkeitstag (ohne Datum: nie). */
    fun dranAm(a: Aufgabe, tag: LocalDate): Boolean {
        val start = a.tag
        if (a.takt == AufgabenTakt.EINMAL) return start == tag
        if (start != null && tag < start) return false
        return when (a.takt) {
            AufgabenTakt.TAEGLICH -> true
            AufgabenTakt.WERKTAGS -> tag.dayOfWeek != DayOfWeek.SATURDAY && tag.dayOfWeek != DayOfWeek.SUNDAY
            // ohne Starttag: jeden Montag
            AufgabenTakt.WOECHENTLICH -> tag.dayOfWeek == (start?.dayOfWeek ?: DayOfWeek.MONDAY)
            AufgabenTakt.EINMAL -> false
        }
    }

    /** Nächster Tag ab [ab] (einschließlich), an dem die Aufgabe dran ist, höchstens 8 Tage voraus. */
    fun naechsterTag(a: Aufgabe, ab: LocalDate): LocalDate? {
        if (a.takt == AufgabenTakt.EINMAL) return a.tag?.takeIf { it >= ab }
        var t = maxOf(ab, a.tag ?: ab)
        repeat(8) {
            if (dranAm(a, t)) return t
            t = t.plusDays(1)
        }
        return null
    }

    /** Startpunkt fürs Reihum-Zählen, wenn die Aufgabe keinen Starttag hat (ein Montag). */
    private val ANKER: LocalDate = LocalDate.of(2024, 1, 1)

    /** Wie viele Male die Aufgabe von ihrem Start bis vor [tag] schon dran war (fürs Abwechseln). */
    fun runde(a: Aufgabe, tag: LocalDate): Long {
        val start = a.tag ?: ANKER
        val tage = ChronoUnit.DAYS.between(start, tag)
        return when (a.takt) {
            AufgabenTakt.TAEGLICH -> tage
            AufgabenTakt.WOECHENTLICH -> Math.floorDiv(tage, 7L)
            AufgabenTakt.WERKTAGS -> {
                // Werktage in [start, tag): volle Wochen à 5, Rest einzeln zählen
                if (tage <= 0) return Math.floorDiv(tage, 7L) * 5
                var n = (tage / 7) * 5
                var t = start.plusDays((tage / 7) * 7)
                while (t < tag) {
                    if (t.dayOfWeek != DayOfWeek.SATURDAY && t.dayOfWeek != DayOfWeek.SUNDAY) n++
                    t = t.plusDays(1)
                }
                n
            }
            AufgabenTakt.EINMAL -> 0
        }
    }

    /** Wer bei „Abwechselnd“ an [tag] dran ist (aus [leute] in ihrer Reihenfolge). */
    fun dranIst(a: Aufgabe, tag: LocalDate, leute: List<String> = a.personen): String? {
        if (leute.isEmpty()) return null
        return leute[Math.floorMod(runde(a, tag), leute.size.toLong()).toInt()]
    }

    /** Bekannte Personen der Aufgabe (gelöschte fallen weg), in ihrer Reihenfolge. */
    private fun bekannte(a: Aufgabe, personen: Set<String>?): List<String> =
        if (personen == null) a.personen else a.personen.filter { it in personen }

    /**
     * Die Zeilen einer Aufgabe an [tag]: jede Person einzeln, bei „Gemeinsam“ eine Zeile für alle,
     * bei „Abwechselnd“ nur wer dran ist, ohne Person eine Zeile für egal wen.
     */
    private fun zeilen(a: Aufgabe, tag: LocalDate?, personen: Set<String>?): List<Pair<String?, List<String>>> {
        val leute = bekannte(a, personen)
        if (leute.isEmpty()) return listOf(null to emptyList())
        if (leute.size == 1) return listOf(leute.first() to emptyList())
        return when (a.wirkArt) {
            AufgabenArt.GEMEINSAM -> listOf(null to leute)
            AufgabenArt.ABWECHSELND -> listOf((tag?.let { dranIst(a, it, leute) } ?: leute.first()) to emptyList())
            AufgabenArt.JEDER -> leute.map { it to emptyList() }
        }
    }

    /** Der passende Haken: ohne Person zählt jeder Haken der Aufgabe, bei Wiederkehrenden nur am Tag. */
    fun hakenFuer(a: Aufgabe, person: String?, tag: LocalDate?, haken: List<Haken>): Haken? =
        haken.firstOrNull { h ->
            h.aufgabe == a.id &&
                (person == null || h.person == person) &&
                (!a.wiederkehrend || h.tag == tag)
        }

    /**
     * Die Liste in Abschnitten. [nur] grenzt auf eine Person ein (dann auch Aufgaben für alle).
     * [personen] sind die bekannten Personen (gelöschte fallen weg), null = alle ids gelten.
     */
    fun liste(
        aufgaben: List<Aufgabe>,
        haken: List<Haken>,
        heute: LocalDate,
        nur: String? = null,
        personen: Set<String>? = null,
    ): Aufgabenliste {
        val ueberfaellig = mutableListOf<Pflicht>()
        val heuteListe = mutableListOf<Pflicht>()
        val bald = mutableListOf<Pflicht>()
        val irgendwann = mutableListOf<Pflicht>()
        val erledigt = mutableListOf<Pflicht>()
        val baldBis = heute.plusDays(7)
        for (a in aufgaben) {
            fun pflicht(p: String?, mit: List<String>, t: LocalDate?, h: Haken?) = Pflicht(a, p, t, h, mit)
            fun passt(p: String?, mit: List<String>) = nur == null || (p == null && mit.isEmpty()) || p == nur || nur in mit
            if (a.wiederkehrend) {
                if (dranAm(a, heute)) {
                    for ((p, mit) in zeilen(a, heute, personen)) {
                        if (passt(p, mit)) heuteListe += pflicht(p, mit, heute, hakenFuer(a, p, heute, haken))
                    }
                } else if (a.takt == AufgabenTakt.WOECHENTLICH) {
                    // Wöchentliche zeigen den nächsten Tag (Tägliche wären morgen sowieso wieder da)
                    val n = naechsterTag(a, heute.plusDays(1))
                    if (n != null && n <= baldBis) {
                        for ((p, mit) in zeilen(a, n, personen)) {
                            if (passt(p, mit)) bald += pflicht(p, mit, n, hakenFuer(a, p, n, haken))
                        }
                    }
                }
                continue
            }
            for ((p, mit) in zeilen(a, a.tag, personen)) {
                if (!passt(p, mit)) continue
                val h = hakenFuer(a, p, a.tag, haken)
                val t = a.tag
                when {
                    h != null -> erledigt += pflicht(p, mit, t, h)
                    t == null -> irgendwann += pflicht(p, mit, null, null)
                    t < heute -> ueberfaellig += pflicht(p, mit, t, null)
                    t == heute -> heuteListe += pflicht(p, mit, t, null)
                    t <= baldBis -> bald += pflicht(p, mit, t, null)
                    else -> irgendwann += pflicht(p, mit, t, null)
                }
            }
        }
        val nachTitel = compareBy<Pflicht> { Einkauf.schluessel(it.aufgabe.titel) }
        return Aufgabenliste(
            ueberfaellig = ueberfaellig.sortedWith(compareBy<Pflicht> { it.tag }.then(nachTitel)),
            // Offene zuerst, Erledigte rutschen nach unten
            heute = heuteListe.sortedWith(compareBy<Pflicht> { it.istErledigt }.then(nachTitel)),
            bald = bald.sortedWith(compareBy<Pflicht> { it.tag }.then(nachTitel)),
            irgendwann = irgendwann.sortedWith(compareBy<Pflicht, LocalDate?>(nullsFirst()) { it.tag }.then(nachTitel)),
            erledigt = erledigt.sortedWith(compareByDescending<Pflicht> { it.erledigt?.tag }.then(nachTitel)),
        )
    }

    /** Erster Tag der Woche von [tag] (Montag, oder Sonntag wenn so eingestellt). */
    fun wochenbeginn(tag: LocalDate): LocalDate = Woche.beginn(tag)

    /** Sterne je Person in der Woche von [heute] (eine ganze Woche). Nur Personen mit Sternen. */
    fun sterneDerWoche(haken: List<Haken>, heute: LocalDate): Map<String, Int> {
        val von = wochenbeginn(heute)
        val bis = von.plusDays(6)
        return haken.filter { it.person != null && it.sterne > 0 && it.tag in von..bis }
            .groupBy { it.person!! }
            .mapValues { (_, l) -> l.sumOf { it.sterne } }
    }

    /** Wer bekommt den Haken: die Person der Zeile, sonst die eigene Person (falls es eine gibt). */
    fun fuerHaken(p: Pflicht, eigenePerson: String?): String? = p.person ?: eigenePerson

    /** Wer beim Abhaken einen Haken bekommt: bei „Gemeinsam“ alle, sonst einer (oder niemand bestimmtes). */
    fun hakenFuerAlle(p: Pflicht, eigenePerson: String?): List<String?> =
        p.gemeinsam.ifEmpty { listOf(fuerHaken(p, eigenePerson)) }

    /** Alle Haken, die zur Zeile gehören (bei „Gemeinsam“ die aller), zum Zurücknehmen. */
    fun hakenDerZeile(p: Pflicht, haken: List<Haken>): List<Haken> {
        val h = p.erledigt ?: return emptyList()
        if (p.gemeinsam.isEmpty()) return listOf(h)
        return haken.filter { it.aufgabe == p.aufgabe.id && (!p.aufgabe.wiederkehrend || it.tag == h.tag) && it.person in p.gemeinsam }
            .ifEmpty { listOf(h) }
    }

    /** Tag des Hakens: bei Wiederkehrenden der Tag der Zeile, sonst heute. */
    fun hakenTag(p: Pflicht, heute: LocalDate): LocalDate = if (p.aufgabe.wiederkehrend) p.tag ?: heute else heute

    /** Kurz, wann: "Heute", "Morgen", "Fr 19.12.", "Seit 2 Tagen". */
    fun wann(tag: LocalDate?, heute: LocalDate): String {
        if (tag == null) return ""
        val d = ChronoUnit.DAYS.between(heute, tag)
        return when {
            d == 0L -> "Heute"
            d == 1L -> "Morgen"
            d == -1L -> "Seit gestern"
            d < -1L -> "Seit ${-d} Tagen"
            d < 7L -> "${WOCHENTAGE[tag.dayOfWeek.value - 1]} ${tag.dayOfMonth}.${tag.monthValue}."
            else -> "${tag.dayOfMonth}.${tag.monthValue}."
        }
    }

    private val WOCHENTAGE = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    /** Bild für die Aufgabe: Emoji im Titel, sonst nach Stichwort. */
    fun bild(a: Aufgabe): String = Bildwahl.emoji(a.titel)?.takeIf { Bildsymbole.kennt(it) } ?: stichwortBild(a.titel)

    /** Titel ohne Emoji (das steht schon im Bild). */
    fun titelOhneBild(a: Aufgabe): String = Bildwahl.ohneEmoji(a.titel).ifBlank { a.titel }

    private val STICHWOERTER = listOf(
        "zimmer" to "🧸", "aufraeum" to "🧹", "staub" to "🧹", "saug" to "🧹", "fegen" to "🧹", "wisch" to "🧽",
        "muell" to "🗑️", "abfall" to "🗑️", "tonne" to "🗑️", "papier" to "♻️", "glas" to "♻️", "pfand" to "♻️",
        "spuel" to "🍽️", "geschirr" to "🍽️", "tisch" to "🍽️", "kochen" to "🍳", "backen" to "🧁",
        "waesche" to "👕", "waschen" to "👕", "buegel" to "👕", "socken" to "🧦", "bett" to "🛏️",
        "hund" to "🐕", "gassi" to "🐕", "katze" to "🐈", "fuetter" to "🐾", "hamster" to "🐹", "kaninchen" to "🐇",
        "fisch" to "🐟", "pflanze" to "🪴", "blume" to "🪴", "giess" to "🪴", "garten" to "🌱", "rasen" to "🌱",
        "hausaufgabe" to "📚", "lernen" to "📚", "lesen" to "📖", "ueben" to "🎵", "klavier" to "🎹", "gitarre" to "🎸",
        "zaehne" to "🪥", "zahn" to "🪥", "duschen" to "🚿", "baden" to "🛁", "anziehen" to "👕", "schulranzen" to "🎒",
        "ranzen" to "🎒", "tasche" to "🎒", "einkauf" to "🛒", "auto" to "🚗", "fahrrad" to "🚲", "post" to "✉️",
        "brief" to "✉️", "anruf" to "📞", "anrufen" to "📞", "termin" to "📅", "arzt" to "🩺", "rechnung" to "🧾",
        "geschenk" to "🎁", "bad" to "🛁", "klo" to "🚽", "fenster" to "🪟", "schuhe" to "👟", "spielzeug" to "🧸",
    )

    private fun stichwortBild(titel: String): String {
        val n = Einkauf.schluessel(titel)
        return STICHWOERTER.firstOrNull { (k, _) -> n.contains(k) }?.second ?: "✅"
    }

    // ---------------- Server ↔ App ----------------

    fun aufgabe(j: JSONObject): Aufgabe = Aufgabe(
        id = j.getString("id"),
        titel = j.optString("title"),
        personen = j.optJSONArray("persons")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
        tag = tagAus(j.optString("due")),
        takt = AufgabenTakt.aus(j.optString("repeat")),
        sterne = j.optInt("stars").coerceIn(0, 5),
        von = j.optString("created_by").ifBlank { null },
        art = AufgabenArt.aus(j.optString("mode")),
    )

    fun felder(a: Aufgabe): JSONObject = JSONObject()
        .put("title", a.titel.trim().take(120))
        .put("persons", JSONArray(a.personen))
        .put("due", a.tag?.toString().orEmpty())
        .put("repeat", a.takt.wert)
        .put("stars", a.sterne.coerceIn(0, 5))
        .put("mode", a.art.wert)

    fun haken(j: JSONObject): Haken? {
        val tag = tagAus(j.optString("day")) ?: return null
        return Haken(
            id = j.getString("id"),
            aufgabe = j.optString("task"),
            person = j.optString("person").ifBlank { null },
            tag = tag,
            sterne = j.optInt("stars").coerceIn(0, 5),
            von = j.optString("created_by").ifBlank { null },
        )
    }

    /** Neuer Haken. Die Sterne schreibt der Server selbst, das Handy nimmt sie vorab von der Aufgabe. */
    fun felder(h: Haken): JSONObject = JSONObject()
        .put("task", h.aufgabe)
        .put("person", h.person.orEmpty())
        .put("day", h.tag.toString())
        .put("stars", h.sterne)

    private fun tagAus(t: String?): LocalDate? = t?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}
