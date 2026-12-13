package de.gamingdoodz.familienzeit.daten

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Zeitpunkt aus einem fremden Kalender: nur ein Tag (ganztägig) oder Tag mit Uhrzeit und Zeitzone.
 * [um] ist null bei ganztägigen Terminen.
 */
data class FremdeZeit(val tag: LocalDate, val um: ZonedDateTime? = null) {
    val ganztaegig: Boolean get() = um == null

    companion object {
        fun von(um: ZonedDateTime) = FremdeZeit(um.toLocalDate(), um)
    }
}

/**
 * Ein Termin aus einer fremden Quelle (ICS-Datei oder Kalender auf dem Handy), noch in deren Form.
 * [Uebernahme] macht daraus FamilienZeit-Termine.
 */
data class FremderTermin(
    val uid: String? = null,
    val titel: String,
    val start: FremdeZeit,
    /** Ende wie in ICS: bei ganztägigen der Tag *nach* dem letzten Tag, sonst der Endzeitpunkt. */
    val ende: FremdeZeit? = null,
    /** Dauer, falls kein Ende angegeben ist. */
    val dauer: Duration? = null,
    val ort: String? = null,
    val notiz: String? = null,
    /** Wiederholungsregel wie in ICS (RRULE ohne "RRULE:"). */
    val regel: String? = null,
    val ausnahmen: List<FremdeZeit> = emptyList(),
    /** Gesetzt bei einer geänderten einzelnen Wiederholung einer Serie (gleiche [uid]). */
    val ersetzt: FremdeZeit? = null,
    val abgesagt: Boolean = false,
    /** Erinnerungen in Minuten relativ zum Beginn (negativ = vorher). */
    val alarme: List<Int> = emptyList(),
    /** Nur aus FamilienZeit-Dateien: Namen der Personen, wer bringt und wer abholt. */
    val personen: List<String> = emptyList(),
    val bringt: String? = null,
    val holtAb: String? = null,
    /** Automatischer Geburtstag aus FamilienZeit (kommt beim Übernehmen von den Personen). */
    val geburtstag: Boolean = false,
)
