package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Wiederholungsregel aus fremden Kalendern (RRULE nach RFC 5545), z. B. `FREQ=WEEKLY;BYDAY=MO,WE;UNTIL=20270701`.
 *
 * FamilienZeit kennt nur einfache Wiederholungen ([Wiederholung]). Was sich so ausdrücken lässt, wird zur Serie
 * ([einfach]), alles andere (z. B. "jeden 2. Dienstag im Monat") wird in einzelne Termine aufgelöst ([vorkommen]).
 */
class Regel private constructor(
    val frequenz: Frequenz,
    val intervall: Int,
    /** Letzter möglicher Tag (aus UNTIL), oder null. */
    val bis: LocalDate?,
    val anzahl: Int?,
    private val tage: List<Pair<Int?, DayOfWeek>>,
    private val monatstage: List<Int>,
    private val monate: List<Int>,
    /** Teile der Regel, die hier nicht ausgewertet werden (BYSETPOS, BYWEEKNO …). */
    val vollstaendig: Boolean,
) {
    enum class Frequenz { TAEGLICH, WOECHENTLICH, MONATLICH, JAEHRLICH }

    /** Einfache Serie: [wiederholung], bei wöchentlichen mit den [wochentagen] (eine Serie pro Wochentag). */
    data class Einfach(val wiederholung: Wiederholung, val wochentage: List<DayOfWeek> = emptyList())

    /** Einmal im Jahr, auch umständlich geschrieben („alle 12 Monate“). */
    val jedesJahr: Boolean get() = (frequenz == Frequenz.JAEHRLICH && intervall == 1) || (frequenz == Frequenz.MONATLICH && intervall == 12)

    /** Lässt sich die Regel ab [start] als FamilienZeit-Serie ausdrücken? */
    fun einfach(start: LocalDate): Einfach? {
        if (!vollstaendig) return null
        return when (frequenz) {
            Frequenz.TAEGLICH ->
                if (intervall == 1 && tage.isEmpty() && monatstage.isEmpty() && monate.isEmpty()) Einfach(Wiederholung.TAEGLICH) else null
            Frequenz.WOECHENTLICH -> {
                if (intervall !in 1..2 || monatstage.isNotEmpty() || monate.isNotEmpty() || tage.any { it.first != null }) return null
                val w = if (intervall == 1) Wiederholung.WOECHENTLICH else Wiederholung.ZWEIWOECHENTLICH
                Einfach(w, tage.map { it.second }.distinct().ifEmpty { listOf(start.dayOfWeek) })
            }
            Frequenz.MONATLICH ->
                // Am 29.–31. springt FamilienZeit in kurzen Monaten auf den letzten Tag; fremde Kalender lassen ihn aus.
                if (intervall == 1 && tage.isEmpty() && monate.isEmpty() && monatstage.all { it == start.dayOfMonth } && start.dayOfMonth <= 28) {
                    Einfach(Wiederholung.MONATLICH)
                } else {
                    null
                }
            Frequenz.JAEHRLICH ->
                if (intervall == 1 && tage.isEmpty() && monate.all { it == start.monthValue } && monatstage.all { it == start.dayOfMonth }) {
                    Einfach(Wiederholung.JAEHRLICH)
                } else {
                    null
                }
        }
    }

    /**
     * Beginn-Tage der Vorkommen ab [start] bis [ende] (einschließlich), nur die ab [ab],
     * höchstens [hoechstens]. [start] zählt immer als erstes Vorkommen (wie in RFC 5545).
     */
    fun vorkommen(start: LocalDate, ab: LocalDate, ende: LocalDate, hoechstens: Int = 500, ausnahmen: Set<LocalDate> = emptySet()): List<LocalDate> {
        val ergebnis = mutableListOf<LocalDate>()
        val letzter = listOfNotNull(ende, bis).min()
        var tag = start
        var n = 0
        while (!tag.isAfter(letzter)) {
            if (tag == start || passt(start, tag)) {
                n++
                if (anzahl != null && n > anzahl) break
                if (!tag.isBefore(ab) && tag !in ausnahmen) {
                    ergebnis += tag
                    if (ergebnis.size >= hoechstens) break
                }
            }
            tag = tag.plusDays(1)
        }
        return ergebnis
    }

    /** Letzter Beginn-Tag bei begrenzten Regeln (UNTIL oder COUNT), sonst null. */
    fun letzter(start: LocalDate): LocalDate? = when {
        // Geburtstage können früh beginnen: ausrechnen statt suchen, sonst wäre nach 50 Jahren Schluss
        anzahl != null && einfach(start)?.wiederholung == Wiederholung.JAEHRLICH -> start.plusYears(minOf(anzahl - 1, 500).toLong())
        anzahl != null -> vorkommen(start, start, start.plusYears(50), hoechstens = anzahl).lastOrNull()
        else -> bis
    }

    private fun passt(start: LocalDate, tag: LocalDate): Boolean {
        val abstand = when (frequenz) {
            Frequenz.TAEGLICH -> ChronoUnit.DAYS.between(start, tag)
            Frequenz.WOECHENTLICH -> ChronoUnit.WEEKS.between(montag(start), montag(tag))
            Frequenz.MONATLICH -> (tag.year * 12L + tag.monthValue) - (start.year * 12L + start.monthValue)
            Frequenz.JAEHRLICH -> (tag.year - start.year).toLong()
        }
        if (abstand < 0 || abstand % intervall != 0L) return false

        val monateHier = monate.ifEmpty { if (frequenz == Frequenz.JAEHRLICH) listOf(start.monthValue) else emptyList() }
        if (monateHier.isNotEmpty() && tag.monthValue !in monateHier) return false

        val laenge = tag.lengthOfMonth()
        val tageHier = monatstage.ifEmpty {
            if (tage.isEmpty() && (frequenz == Frequenz.MONATLICH || frequenz == Frequenz.JAEHRLICH)) listOf(start.dayOfMonth) else emptyList()
        }
        if (tageHier.isNotEmpty() && tageHier.none { d -> if (d > 0) d == tag.dayOfMonth else laenge + d + 1 == tag.dayOfMonth }) return false

        val wochentageHier = tage.ifEmpty { if (frequenz == Frequenz.WOECHENTLICH) listOf(null to start.dayOfWeek) else emptyList() }
        if (wochentageHier.isNotEmpty() && wochentageHier.none { (nr, wt) ->
                wt == tag.dayOfWeek && when {
                    nr == null || frequenz == Frequenz.WOECHENTLICH || frequenz == Frequenz.TAEGLICH -> true
                    nr > 0 -> (tag.dayOfMonth - 1) / 7 + 1 == nr
                    else -> (laenge - tag.dayOfMonth) / 7 + 1 == -nr
                }
            }
        ) {
            return false
        }
        return true
    }

    private fun montag(t: LocalDate) = t.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    companion object {
        val KUERZEL = mapOf(
            DayOfWeek.MONDAY to "MO", DayOfWeek.TUESDAY to "TU", DayOfWeek.WEDNESDAY to "WE", DayOfWeek.THURSDAY to "TH",
            DayOfWeek.FRIDAY to "FR", DayOfWeek.SATURDAY to "SA", DayOfWeek.SUNDAY to "SU",
        )
        private val TAG_NACH_KUERZEL = KUERZEL.entries.associate { (k, v) -> v to k }
        private val TAG = DateTimeFormatter.ofPattern("yyyyMMdd")
        private val ZEIT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

        /** Regel lesen (mit oder ohne "RRULE:"), null wenn unbrauchbar. [zone] für UNTIL mit Uhrzeit. */
        fun lesen(text: String?, zone: ZoneId = ZoneId.systemDefault()): Regel? {
            if (text.isNullOrBlank()) return null
            val teile = text.trim().removePrefix("RRULE:").split(';').mapNotNull { t ->
                val g = t.indexOf('=')
                if (g <= 0) null else t.substring(0, g).trim().uppercase() to t.substring(g + 1).trim()
            }.toMap()
            val frequenz = when (teile["FREQ"]?.uppercase()) {
                "DAILY" -> Frequenz.TAEGLICH
                "WEEKLY" -> Frequenz.WOECHENTLICH
                "MONTHLY" -> Frequenz.MONATLICH
                "YEARLY" -> Frequenz.JAEHRLICH
                else -> return null // HOURLY, MINUTELY … gibt es im Familienkalender nicht
            }
            val bis = teile["UNTIL"]?.let { u ->
                runCatching {
                    if (u.length == 8) {
                        LocalDate.parse(u, TAG)
                    } else {
                        val lokal = LocalDateTime.parse(u.removeSuffix("Z").take(15), ZEIT)
                        if (u.endsWith("Z")) lokal.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDate() else lokal.toLocalDate()
                    }
                }.getOrNull()
            }
            val tage = teile["BYDAY"]?.split(',')?.mapNotNull { d ->
                val m = Regex("^([+-]?\\d{1,2})?([A-Za-z]{2})$").find(d.trim()) ?: return@mapNotNull null
                val wt = TAG_NACH_KUERZEL[m.groupValues[2].uppercase()] ?: return@mapNotNull null
                m.groupValues[1].ifBlank { null }?.toIntOrNull() to wt
            }.orEmpty()
            val unbekannt = setOf("BYSETPOS", "BYWEEKNO", "BYYEARDAY", "BYHOUR", "BYMINUTE", "BYSECOND")
            return Regel(
                frequenz = frequenz,
                intervall = teile["INTERVAL"]?.toIntOrNull()?.coerceIn(1, 1000) ?: 1,
                bis = bis,
                anzahl = teile["COUNT"]?.toIntOrNull()?.coerceIn(1, 100000),
                tage = tage,
                monatstage = teile["BYMONTHDAY"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty(),
                monate = teile["BYMONTH"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty(),
                vollstaendig = teile.keys.none { it in unbekannt },
            )
        }
    }
}
