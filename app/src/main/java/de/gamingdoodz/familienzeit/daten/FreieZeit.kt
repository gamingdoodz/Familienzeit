package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Findet Zeiten, in denen alle gewählten Personen nichts vorhaben.
 *
 * - Gesucht wird zwischen [MORGENS] und [ABENDS], Montag bis Freitag erst ab einer wählbaren Uhrzeit, weil Arbeit und
 *   Schule meist nicht im Kalender stehen. An Feiertagen gilt der ganze Tag.
 * - Ein Termin belegt seine Personen, ohne Personen alle. Wer bringt oder abholt, ist [WEG] um Beginn oder Ende belegt.
 * - Ganztägiges belegt niemanden (Geburtstag, „Kita geschlossen“), steht aber als Hinweis am Tag. Ausnahme: mehrere Tage,
 *   die nur einen Teil der Gewählten betreffen und kein Urlaub sind (Dienstreise, Klassenfahrt), dann fehlt jemand.
 */
object FreieZeit {
    val MORGENS: LocalTime = LocalTime.of(9, 0)
    val ABENDS: LocalTime = LocalTime.of(21, 0)
    private const val WEG = 30L
    private val FREI = Regex("(?iu)urlaub|ferien|\\bfrei\\b|elternzeit")

    /** Wie lange mindestens; [GANZER_TAG] = von [MORGENS] bis [ABENDS] nichts. */
    enum class Dauer(val titel: String, val minuten: Long) {
        EINE("1 Std.", 60),
        ZWEI("2 Std.", 120),
        VIER("4 Std.", 240),
        GANZER_TAG("Ganzer Tag", Duration.between(MORGENS, ABENDS).toMinutes()),
    }

    data class Fenster(val von: LocalTime, val bis: LocalTime) {
        val minuten: Long get() = Duration.between(von, bis).toMinutes()
        val ganzerTag: Boolean get() = von == MORGENS && bis == ABENDS
    }

    /** Ein Tag mit gemeinsamer Zeit und dem, was an ihm ganztägig ansteht. */
    data class Tag(val tag: LocalDate, val fenster: List<Fenster>, val hinweise: List<Termin>, val feiertag: String?)

    /** Die nächste volle oder halbe Stunde: früher fängt heute nichts mehr an. */
    fun naechsteHalbe(jetzt: LocalDateTime): LocalDateTime {
        val stunde = jetzt.truncatedTo(ChronoUnit.HOURS)
        return when {
            jetzt == stunde -> stunde
            jetzt <= stunde.plusMinutes(30) -> stunde.plusMinutes(30)
            else -> stunde.plusHours(1)
        }
    }

    /** Alle passenden Tage von [ab] bis einschließlich [bis], der nächste zuerst. */
    fun finden(
        daten: Kalenderdaten,
        wer: Set<String>,
        ab: LocalDateTime,
        bis: LocalDate,
        dauer: Dauer = Dauer.ZWEI,
        nurFreieTage: Boolean = false,
        werktagsAb: LocalTime = LocalTime.of(16, 0),
    ): List<Tag> {
        if (wer.isEmpty()) return emptyList()
        val ergebnis = mutableListOf<Tag>()
        var tag = ab.toLocalDate()
        while (!tag.isAfter(bis)) {
            amTag(daten, wer, ab, tag, dauer, nurFreieTage, werktagsAb)?.let { ergebnis += it }
            tag = tag.plusDays(1)
        }
        return ergebnis
    }

    private fun amTag(
        daten: Kalenderdaten,
        wer: Set<String>,
        ab: LocalDateTime,
        tag: LocalDate,
        dauer: Dauer,
        nurFreieTage: Boolean,
        werktagsAb: LocalTime,
    ): Tag? {
        val feiertag = daten.besondereAm(tag)?.feiertag
        val freierTag = feiertag != null || tag.dayOfWeek == DayOfWeek.SATURDAY || tag.dayOfWeek == DayOfWeek.SUNDAY
        if (nurFreieTage && !freierTag) return null
        val anfang = maxOf(tag.atTime(if (freierTag) MORGENS else maxOf(MORGENS, werktagsAb)), ab)
        val schluss = tag.atTime(ABENDS)
        val termine = daten.am(tag)
        if (termine.any { fehltJemand(it, wer) }) return null

        val fenster = mutableListOf<Fenster>()
        var frei = anfang
        fun bisHier(ende: LocalDateTime) {
            if (Duration.between(frei, ende).toMinutes() >= dauer.minuten) fenster += Fenster(frei.toLocalTime(), ende.toLocalTime())
        }
        for ((s, e) in termine.flatMap { belegt(it, wer) }.sortedBy { it.first }) {
            bisHier(minOf(s, schluss))
            if (e > frei) frei = e
        }
        bisHier(schluss)
        if (fenster.isEmpty()) return null
        return Tag(tag, fenster, termine.filter { t -> t.ganztaegig && t.personen.any { it in wer } }, feiertag)
    }

    /** Wann dieser Termin jemanden von [wer] belegt. */
    private fun belegt(t: Termin, wer: Set<String>): List<Pair<LocalDateTime, LocalDateTime>> {
        if (t.ganztaegig) return emptyList()
        val (s, e) = Ueberschneidungen.spanne(t)
        if (t.personen.isEmpty() || t.personen.any { it in wer }) {
            // Wer bringt oder abholt, ist schon vorher oder noch danach unterwegs
            return listOf((if (t.bringt in wer) s.minusMinutes(WEG) else s) to (if (t.holtAb in wer) e.plusMinutes(WEG) else e))
        }
        return listOfNotNull(
            (s.minusMinutes(WEG) to s.plusMinutes(WEG)).takeIf { t.bringt in wer },
            (e.minusMinutes(WEG) to e.plusMinutes(WEG)).takeIf { t.holtAb in wer },
        )
    }

    private fun fehltJemand(t: Termin, wer: Set<String>): Boolean =
        t.ganztaegig && t.mehrtaegig && !t.istGeburtstag && wer.any { it in t.personen } && !t.personen.containsAll(wer) && !FREI.containsMatchIn(t.titel)

    /** Vorschlag fürs Terminformular: so lang wie gesucht, ein ganzer freier Tag beginnt nicht schon um neun. */
    fun termin(vorlage: Termin, tag: LocalDate, fenster: Fenster, dauer: Dauer, wer: List<String>): Termin {
        if (dauer == Dauer.GANZER_TAG) return Entwurf.ganztaegig(vorlage, true).copy(beginn = tag, ende = tag, personen = wer)
        val von = if (fenster.ganzerTag) fenster.von.plusHours(1) else fenster.von
        return vorlage.copy(beginn = tag, ende = tag, von = von, bis = von.plusMinutes(dauer.minuten), personen = wer)
    }
}
