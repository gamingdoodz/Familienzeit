package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * Womit die Woche beginnt (Einstellung „Woche beginnt am“, nur fürs Handy). Gilt für Woche, Planer, Monat,
 * Essensplan und Sterne der Woche. Wiederholungen „alle 2 Wochen“ zählen weiter ab Montag (Regel.kt),
 * damit eine Serie nicht springt, wenn man umstellt.
 */
object Woche {
    @Volatile var start: DayOfWeek = DayOfWeek.MONDAY

    /** Erster Tag der Woche von [tag]. */
    fun beginn(tag: LocalDate): LocalDate = tag.with(TemporalAdjusters.previousOrSame(start))

    /** Die sieben Wochentage in der eingestellten Reihenfolge. */
    fun tage(): List<DayOfWeek> = (0L until 7L).map { start.plus(it) }

    /** Letzter Tag einer Woche. */
    val ende: DayOfWeek get() = start.minus(1)
}

/** Ruhezeit ohne Ton und Vibration, zum Beispiel nachts von 22 bis 7 Uhr (auch über Mitternacht). */
object Ruhezeit {
    /** [von] und [bis] in Minuten nach Mitternacht. Gleiche Zeiten = keine Ruhezeit. */
    fun aktiv(von: Int, bis: Int, jetzt: LocalTime): Boolean {
        val m = jetzt.hour * 60 + jetzt.minute
        return when {
            von == bis -> false
            von < bis -> m in von until bis
            else -> m >= von || m < bis
        }
    }
}
