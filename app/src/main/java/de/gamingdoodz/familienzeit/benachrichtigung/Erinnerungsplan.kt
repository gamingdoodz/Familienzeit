package de.gamingdoodz.familienzeit.benachrichtigung

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Eine fällige Erinnerung: ein Vorkommen eines Termins und wie viele Minuten vorher. */
data class Erinnerung(val zeit: Instant, val termin: Termin, val minuten: Int) {
    /** Bleibt gleich, solange sich Termin, Tag und Vorlauf nicht ändern (für die Benachrichtigung). */
    val schluessel: String get() = "${termin.id}|${termin.beginn}|$minuten"
}

/**
 * Rechnet aus, wann welche Erinnerung fällig ist. Ohne Android, damit es sich einfach testen lässt.
 *
 * Termine mit Uhrzeit: so viele Minuten vor Beginn, wie am Termin steht.
 * Ganztägige Termine: bezogen auf [GANZTAGS_UHRZEIT] am ersten Tag, also 0 = am Tag um 9 Uhr,
 * 1440 = am Vortag um 9 Uhr.
 * Mehrtägige Termine erinnern nur einmal, vor dem ersten Tag.
 */
object Erinnerungsplan {
    val GANZTAGS_UHRZEIT: LocalTime = LocalTime.of(9, 0)

    /** Längster Vorlauf, der berücksichtigt wird (eine Woche plus Puffer). */
    private const val MAX_VORLAUF_TAGE = 8L

    /** Beginn eines Vorkommens als Zeitpunkt. */
    fun beginn(t: Termin, zone: ZoneId): Instant =
        t.beginn.atTime(t.von ?: GANZTAGS_UHRZEIT).atZone(zone).toInstant()

    /**
     * Alle Erinnerungen mit Zeitpunkt in (nach, bis], nach Zeit sortiert.
     * [filter] entscheidet, welche Termine erinnern (z. B. nur meine).
     */
    fun zwischen(
        daten: Kalenderdaten,
        nach: Instant,
        bis: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
        filter: (Termin) -> Boolean = { true },
    ): List<Erinnerung> {
        if (!bis.isAfter(nach)) return emptyList()
        val erster: LocalDate = nach.atZone(zone).toLocalDate().minusDays(1)
        val letzter = bis.atZone(zone).toLocalDate().plusDays(MAX_VORLAUF_TAGE)
        // Vergangenes und weit Entferntes gleich weglassen, der Rest wird für jeden Tag geprüft
        val kandidaten = daten.termine.filter {
            it.erinnerungen.isNotEmpty() && !it.beginn.isAfter(letzter) &&
                (if (it.wiederholung == null) !it.beginn.isBefore(erster) else it.wiederholenBis?.isBefore(erster) != true) && filter(it)
        }
        if (kandidaten.isEmpty()) return emptyList()
        val ergebnis = mutableListOf<Erinnerung>()
        var tag = erster
        while (!tag.isAfter(letzter)) {
            for (t in kandidaten) {
                val v = t.vorkommenAm(tag) ?: continue
                if (v.beginn != tag) continue // mehrtägig: nur am ersten Tag
                val start = beginn(v, zone)
                for (m in t.erinnerungen.distinct()) {
                    if (m < 0) continue
                    val zeit = start.minusSeconds(m * 60L)
                    if (zeit.isAfter(nach) && !zeit.isAfter(bis)) ergebnis += Erinnerung(zeit, v, m)
                }
            }
            tag = tag.plusDays(1)
        }
        return ergebnis.sortedBy { it.zeit }
    }

    /** Nächster Erinnerungszeitpunkt nach [nach], höchstens [tage] Tage voraus. */
    fun naechste(
        daten: Kalenderdaten,
        nach: Instant,
        tage: Long = 14,
        zone: ZoneId = ZoneId.systemDefault(),
        filter: (Termin) -> Boolean = { true },
    ): Instant? = zwischen(daten, nach, nach.plusSeconds(tage * 86_400), zone, filter).firstOrNull()?.zeit
}
