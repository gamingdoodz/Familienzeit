package de.gamingdoodz.familienzeit.ui.kalender

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** Hilfen für Datum und Titel. Seite [START] ist immer heute. */
object Zeitraum {
    const val SEITEN = 20_000
    const val START = SEITEN / 2

    val DEUTSCH: Locale = Locale.GERMANY
    private val tagTitel = DateTimeFormatter.ofPattern("EEEE, d. MMMM", DEUTSCH)
    private val monatTitel = DateTimeFormatter.ofPattern("LLLL yyyy", DEUTSCH)
    private val monatKurz = DateTimeFormatter.ofPattern("MMMM", DEUTSCH)

    fun montag(tag: LocalDate): LocalDate = tag.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun monat(tag: LocalDate): YearMonth = YearMonth.from(tag)

    fun titel(ansicht: Ansicht, heute: LocalDate, versatz: Int): String = when (ansicht) {
        Ansicht.TAG -> {
            val tag = heute.plusDays(versatz.toLong())
            when (versatz) {
                0 -> "Heute"
                1 -> "Morgen"
                -1 -> "Gestern"
                else -> tagTitel.format(tag)
            }
        }
        Ansicht.WOCHE -> {
            val montag = montag(heute).plusWeeks(versatz.toLong())
            val kw = montag.get(WeekFields.ISO.weekOfWeekBasedYear())
            "KW $kw · ${monatKurz.format(montag.plusDays(3))}"
        }
        Ansicht.MONAT -> monatTitel.format(monat(heute).plusMonths(versatz.toLong()))
        Ansicht.LISTE -> "Alle Termine"
    }
}
