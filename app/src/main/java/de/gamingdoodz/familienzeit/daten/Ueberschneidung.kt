package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Eine Person hat zur selben Zeit schon einen anderen Termin. */
data class Ueberschneidung(val person: Person, val termin: Termin, val tag: LocalDate)

/**
 * Prüft, ob Personen des [neuen] Termins zur selben Zeit schon etwas anderes haben.
 *
 * - Nur Termine mit Uhrzeit zählen (ganztägige wie Urlaub oder Geburtstag stören nicht).
 * - Ohne Ende gilt ein Termin als eine Stunde lang.
 * - Bei Wiederholungen werden die nächsten [vorkommen] Termine innerhalb eines Jahres geprüft.
 * - [ausser]: ids, die nicht zählen (der Termin selbst, beim Bearbeiten).
 */
object Ueberschneidungen {
    fun finden(
        neu: Termin,
        daten: Kalenderdaten,
        ausser: Set<String> = setOfNotNull(neu.id.ifBlank { null }),
        vorkommen: Int = 10,
    ): List<Ueberschneidung> {
        if (neu.ganztaegig || neu.personen.isEmpty()) return emptyList()
        val ergebnis = mutableListOf<Ueberschneidung>()
        val gesehen = mutableSetOf<Pair<String, String>>()
        var gefunden = 0
        var tag = neu.beginn
        val grenze = neu.beginn.plusYears(1)
        while (gefunden < vorkommen && !tag.isAfter(grenze)) {
            val v = neu.vorkommenAm(tag)?.takeIf { it.beginn == tag }
            if (v != null) {
                gefunden++
                val (s, e) = spanne(v)
                // Andere Termine an allen Tagen dieses Vorkommens
                var t = v.beginn
                while (!t.isAfter(v.ende)) {
                    for (anderer in daten.am(t)) {
                        if (anderer.id in ausser || anderer.ganztaegig) continue
                        val (as_, ae) = spanne(anderer)
                        if (!(s < ae && as_ < e)) continue
                        for (pid in neu.personen) {
                            if (pid !in anderer.personen) continue
                            if (!gesehen.add(pid to anderer.id)) continue
                            daten.person(pid)?.let { ergebnis += Ueberschneidung(it, anderer, anderer.beginn) }
                        }
                    }
                    t = t.plusDays(1)
                }
            }
            tag = tag.plusDays(1)
        }
        return ergebnis
    }

    /** Beginn und Ende, auch ohne eingetragenes Ende oder bis Mitternacht. */
    internal fun spanne(t: Termin): Pair<LocalDateTime, LocalDateTime> {
        val von = t.von ?: LocalTime.MIDNIGHT
        val s = t.beginn.atTime(von)
        var e = t.bis?.let { t.ende.atTime(it) } ?: s.plusHours(1)
        if (!e.isAfter(s)) e = if (t.bis == LocalTime.MIDNIGHT) t.ende.plusDays(1).atStartOfDay() else s.plusHours(1)
        return s to e
    }
}
