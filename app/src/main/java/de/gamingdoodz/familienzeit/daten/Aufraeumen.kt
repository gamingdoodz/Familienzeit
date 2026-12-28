package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Alte Termine aufräumen: Die Familie stellt ein, wie viele Jahre vergangene Termine bleiben (0 = alles).
 * Was älter ist, legen die Handys der Erwachsenen beim Abgleich in den Papierkorb (dort 30 Tage). Der Server kann das nicht
 * selbst, die Zeiten sind verschlüsselt.
 *
 * Es bleiben immer: Geburtstage, Serien, die noch laufen, und was jemand bewusst behalten hat ([NIE]).
 */
object Aufraeumen {
    /** Mögliche Einstellungen in Jahren, 0 = alles behalten. Gleiche Liste in familie.pb.js. */
    val JAHRE = listOf(0, 5, 2, 1)

    /** Merker am Termin: von selbst aufgeräumt. Liegt er trotzdem nicht im Papierkorb, hat ihn jemand zurückgeholt. */
    const val AUTO = "auto"

    /** Merker am Termin: zurückgeholt oder erst nachträglich eingetragen, nicht wieder aufräumen. */
    const val NIE = "nie"

    /** Höchstens so viele auf einmal, der Rest kommt mit dem nächsten Abgleich. */
    const val AUF_EINMAL = 300

    /** Zurückgeholt wird erst mit etwas Abstand, damit Handys in verschiedenen Zeitzonen nicht hin und her räumen. */
    private const val ABSTAND_TAGE = 7L

    fun titel(jahre: Int): String = when (jahre) {
        0 -> "Alles behalten"
        1 -> "1 Jahr"
        else -> "$jahre Jahre"
    }

    /** Letzter Tag, an dem der Termin (oder die Serie) stattfindet. null = Serie ohne Ende. */
    fun letzterTag(t: Termin): LocalDate? {
        if (t.wiederholung == null) return t.ende
        val bis = t.wiederholenBis ?: return null
        return bis.plusDays(ChronoUnit.DAYS.between(t.beginn, t.ende).coerceAtLeast(0))
    }

    /** Älter als [jahre] Jahre und nichts, was immer bleibt? */
    fun zuAlt(t: Termin, jahre: Int, heute: LocalDate): Boolean {
        if (jahre <= 0 || t.geburtstagVon != null || Geburtstage.erkennen(t) != null) return false
        return letzterTag(t)?.isBefore(heute.minusYears(jahre.toLong())) == true
    }

    /** Was jetzt in den Papierkorb kommt, Ältestes zuerst. */
    fun weg(termine: List<Termin>, jahre: Int, heute: LocalDate): List<Termin> =
        termine.filter { !it.imPapierkorb && it.familie == null && it.raeumen.isEmpty() && zuAlt(it, jahre, heute) }.sortedBy { it.beginn }

    /** Was von selbst aufgeräumt wurde und nach der (längeren) Einstellung doch bleibt: kommt aus dem Papierkorb zurück. */
    fun zurueck(papierkorb: List<Termin>, jahre: Int, heute: LocalDate): List<Termin> =
        papierkorb.filter { it.imPapierkorb && it.raeumen == AUTO && !zuAlt(it, jahre, heute.plusDays(ABSTAND_TAGE)) }.sortedByDescending { it.beginn }
}
