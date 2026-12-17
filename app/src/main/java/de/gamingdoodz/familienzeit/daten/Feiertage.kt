package de.gamingdoodz.familienzeit.daten

import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.ConcurrentHashMap

enum class Bundesland(val titel: String) {
    BW("Baden-Württemberg"),
    BY("Bayern"),
    BE("Berlin"),
    BB("Brandenburg"),
    HB("Bremen"),
    HH("Hamburg"),
    HE("Hessen"),
    MV("Mecklenburg-Vorpommern"),
    NI("Niedersachsen"),
    NW("Nordrhein-Westfalen"),
    RP("Rheinland-Pfalz"),
    SL("Saarland"),
    SN("Sachsen"),
    ST("Sachsen-Anhalt"),
    SH("Schleswig-Holstein"),
    TH("Thüringen"),
    ;

    companion object {
        fun aus(kurz: String?): Bundesland? = entries.firstOrNull { it.name == kurz?.trim()?.uppercase() }
    }
}

/**
 * Gesetzliche Feiertage, ausgerechnet (keine Daten nötig, gilt für jedes Jahr).
 * Ohne Bundesland nur die bundesweiten. Stand der Regeln: 2026.
 */
object Feiertage {
    private val ALLE = Bundesland.entries.toSet()

    /** Ostersonntag nach der Gaußschen Osterformel (gregorianisch). */
    fun ostern(jahr: Int): LocalDate {
        val a = jahr % 19
        val b = jahr / 100
        val c = jahr % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val monat = (h + l - 7 * m + 114) / 31
        val tag = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(jahr, monat, tag)
    }

    /** Alle Feiertage im [jahr] für das [land] (null = nur bundesweite), nach Datum. */
    fun imJahr(jahr: Int, land: Bundesland?): Map<LocalDate, String> {
        val o = ostern(jahr)
        val liste = mutableListOf<Triple<LocalDate, String, Set<Bundesland>>>()
        fun f(tag: LocalDate, name: String, laender: Set<Bundesland> = ALLE) { liste += Triple(tag, name, laender) }
        fun d(monat: Int, tag: Int) = LocalDate.of(jahr, monat, tag)

        f(d(1, 1), "Neujahr")
        f(d(1, 6), "Heilige Drei Könige", setOf(Bundesland.BW, Bundesland.BY, Bundesland.ST))
        val frauentag = buildSet {
            if (jahr >= 2019) add(Bundesland.BE)
            if (jahr >= 2023) add(Bundesland.MV)
        }
        f(d(3, 8), "Internationaler Frauentag", frauentag)
        f(o.minusDays(2), "Karfreitag")
        f(o, "Ostersonntag", setOf(Bundesland.BB))
        f(o.plusDays(1), "Ostermontag")
        f(d(5, 1), "Tag der Arbeit")
        f(o.plusDays(39), "Christi Himmelfahrt")
        f(o.plusDays(49), "Pfingstsonntag", setOf(Bundesland.BB))
        f(o.plusDays(50), "Pfingstmontag")
        f(
            o.plusDays(60), "Fronleichnam",
            setOf(Bundesland.BW, Bundesland.BY, Bundesland.HE, Bundesland.NW, Bundesland.RP, Bundesland.SL),
        )
        f(d(8, 15), "Mariä Himmelfahrt", setOf(Bundesland.BY, Bundesland.SL))
        if (jahr >= 2019) f(d(9, 20), "Weltkindertag", setOf(Bundesland.TH))
        f(d(10, 3), "Tag der Deutschen Einheit")
        val reformation = if (jahr == 2017) ALLE else buildSet {
            addAll(listOf(Bundesland.BB, Bundesland.MV, Bundesland.SN, Bundesland.ST, Bundesland.TH))
            if (jahr >= 2018) addAll(listOf(Bundesland.HB, Bundesland.HH, Bundesland.NI, Bundesland.SH))
        }
        f(d(10, 31), "Reformationstag", reformation)
        f(d(11, 1), "Allerheiligen", setOf(Bundesland.BW, Bundesland.BY, Bundesland.NW, Bundesland.RP, Bundesland.SL))
        // Mittwoch vor dem 23. November
        f(d(11, 23).with(TemporalAdjusters.previous(DayOfWeek.WEDNESDAY)), "Buß- und Bettag", setOf(Bundesland.SN))
        f(d(12, 25), "1. Weihnachtstag")
        f(d(12, 26), "2. Weihnachtstag")
        // Einmalige Feiertage
        if (jahr == 2025) f(d(5, 8), "Tag der Befreiung", setOf(Bundesland.BE))
        if (jahr == 2028) f(d(6, 17), "Jahrestag Volksaufstand 1953", setOf(Bundesland.BE))

        return liste
            .filter { (_, _, laender) -> if (land == null) laender == ALLE else land in laender }
            .sortedBy { it.first }
            .associate { it.first to it.second }
    }
}

/** Ein Ferienabschnitt (erster und letzter Tag einschließlich). */
data class Ferien(val von: LocalDate, val bis: LocalDate, val name: String)

/** Schulferien aller Bundesländer, aus `ferien.json` (Quelle: OpenHolidays API, ODbL 1.0). */
class Ferientabelle(val stand: String, val bis: LocalDate?, val quelle: String, private val laender: Map<Bundesland, List<Ferien>>) {
    fun von(land: Bundesland): List<Ferien> = laender[land].orEmpty()

    companion object {
        val LEER = Ferientabelle("", null, "", emptyMap())

        fun lesen(text: String): Ferientabelle {
            val j = JSONObject(text)
            val l = j.getJSONObject("laender")
            val laender = Bundesland.entries.associateWith { land ->
                val a = l.optJSONArray(land.name) ?: return@associateWith emptyList()
                (0 until a.length()).map { i ->
                    val e = a.getJSONArray(i)
                    Ferien(LocalDate.parse(e.getString(0)), LocalDate.parse(e.getString(1)), e.getString(2))
                }
            }
            return Ferientabelle(
                stand = j.optString("stand"),
                bis = j.optString("bis").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                quelle = j.optString("quelle"),
                laender = laender,
            )
        }
    }
}

/** Was an einem Tag besonders ist: Feiertag und/oder Schulferien. */
data class Besonderes(val feiertag: String? = null, val ferien: String? = null) {
    /** Kein Schultag für die Kinder. */
    val schulfrei: Boolean get() = feiertag != null || ferien != null
}

/**
 * Feiertage und Ferien für die Ansichten, je nach Bundesland und Einstellungen.
 * Rechnet jedes Jahr nur einmal und merkt es sich.
 */
class BesondereTage(
    val land: Bundesland?,
    private val feiertage: Boolean,
    ferien: List<Ferien>,
) {
    private val ferien = ferien.sortedBy { it.von }
    private val jahre = ConcurrentHashMap<Int, Map<LocalDate, String>>()

    fun feiertagAm(tag: LocalDate): String? {
        if (!feiertage) return null
        return jahre.getOrPut(tag.year) { Feiertage.imJahr(tag.year, land) }[tag]
    }

    fun ferienAm(tag: LocalDate): Ferien? = ferien.firstOrNull { !tag.isBefore(it.von) && !tag.isAfter(it.bis) }

    /** Kommende Schulferien, die ab [tag] beginnen (einzelne bewegliche Ferientage ohne „ferien“ im Namen bleiben weg). */
    fun ferienAb(tag: LocalDate): List<Ferien> =
        ferien.filter { !it.von.isBefore(tag) && (it.bis.isAfter(it.von) || it.name.contains("ferien", ignoreCase = true)) }

    /** Kommende Feiertage ab [tag] (eingeschlossen) in den nächsten [tage] Tagen, mit Namen. */
    fun feiertageAb(tag: LocalDate, tage: Int = 366): List<Pair<LocalDate, String>> {
        if (!feiertage) return emptyList()
        val bis = tag.plusDays(tage.toLong())
        return (tag.year..bis.year).flatMap { j -> jahre.getOrPut(j) { Feiertage.imJahr(j, land) }.entries }
            .filter { !it.key.isBefore(tag) && !it.key.isAfter(bis) }
            .sortedBy { it.key }
            .map { it.key to it.value }
    }

    fun am(tag: LocalDate): Besonderes? {
        val f = feiertagAm(tag)
        val s = ferienAm(tag)?.name
        return if (f == null && s == null) null else Besonderes(f, s)
    }

    companion object {
        val KEINE = BesondereTage(null, feiertage = false, ferien = emptyList())
    }
}
