package de.gamingdoodz.familienzeit.daten

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Regeln für den Papierkorb: gelöschte Termine bleiben [TAGE] Tage und verschwinden dann von selbst.
 * Auf dem Server räumt nachts ein Zeitplan auf (familie.pb.js), das Handy räumt beim Laden mit auf
 * (falls es länger offline war oder keine Familie hat).
 */
object Papierkorb {
    const val TAGE = 30L

    /** Ab diesem Zeitpunkt wird der Termin endgültig gelöscht. */
    fun endetAm(t: Termin): Instant? = t.geloeschtAm?.plus(Duration.ofDays(TAGE))

    fun abgelaufen(t: Termin, jetzt: Instant): Boolean = endetAm(t)?.let { !it.isAfter(jetzt) } ?: false

    /** Ganze Tage, die der Termin noch im Papierkorb bleibt (mindestens 1, solange er noch da ist). */
    fun restTage(t: Termin, jetzt: Instant): Int {
        val ende = endetAm(t) ?: return 0
        val ms = Duration.between(jetzt, ende).toMillis()
        if (ms <= 0) return 0
        return ((ms + TAG_MS - 1) / TAG_MS).toInt().coerceIn(1, TAGE.toInt())
    }

    /** Wie viel der Frist schon um ist, 0 (gerade gelöscht) bis 1 (wird gleich gelöscht). */
    fun verbraucht(t: Termin, jetzt: Instant): Float {
        val seit = t.geloeschtAm ?: return 0f
        return (Duration.between(seit, jetzt).toMillis().toFloat() / (TAGE * TAG_MS)).coerceIn(0f, 1f)
    }

    fun restText(t: Termin, jetzt: Instant): String = when (val n = restTage(t, jetzt)) {
        0, 1 -> "Noch heute"
        2 -> "Noch 2 Tage"
        else -> "Noch $n Tage"
    }

    const val AUFGERAEUMT = "Automatisch aufgeräumt"

    /**
     * Überschriften nach Löschzeit: Heute, Gestern, Diese Woche, Früher. Reihenfolge wie die Liste (neueste zuerst).
     * Von selbst Aufgeräumtes ([Aufraeumen]) steht für sich am Ende, damit man selbst Gelöschtes dazwischen noch findet.
     */
    fun gruppen(liste: List<Termin>, heute: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Pair<String, List<Termin>>> =
        liste.sortedWith(compareBy<Termin> { it.raeumen == Aufraeumen.AUTO }.thenByDescending { it.geloeschtAm })
            .groupBy { t ->
                if (t.raeumen == Aufraeumen.AUTO) return@groupBy AUFGERAEUMT
                val tag = t.geloeschtAm!!.atZone(zone).toLocalDate()
                when (ChronoUnit.DAYS.between(tag, heute)) {
                    in Long.MIN_VALUE..0L -> "Heute gelöscht"
                    1L -> "Gestern gelöscht"
                    in 2L..6L -> "Diese Woche gelöscht"
                    else -> "Früher gelöscht"
                }
            }
            .toList()

    private const val TAG_MS = 24L * 3600 * 1000
}
