package de.gamingdoodz.familienzeit.ui.kalender

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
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

    /** Erster Tag der Woche von [tag] (Montag oder Sonntag, siehe Einstellungen). */
    fun montag(tag: LocalDate): LocalDate = de.gamingdoodz.familienzeit.daten.Woche.beginn(tag)

    /** Kalenderwoche einer Woche, die am [start] beginnt (bei Sonntag zählt der Montag danach). */
    fun kw(start: LocalDate): Int = start.plusDays(1).get(WeekFields.ISO.weekOfWeekBasedYear())
    fun monat(tag: LocalDate): YearMonth = YearMonth.from(tag)

    /** „KW 51“ für die Woche, in der [tag] liegt (überall gleich geschrieben). */
    fun kwText(tag: LocalDate): String = "KW ${kw(montag(tag))}"

    /** „Diese Woche“, „Nächste Woche“, „Letzte Woche“ oder null, für die Woche ab [montag]. */
    fun wocheRelativ(montag: LocalDate, heute: LocalDate): String? = when (montag) {
        montag(heute) -> "Diese Woche"
        montag(heute).plusWeeks(1) -> "Nächste Woche"
        montag(heute).minusWeeks(1) -> "Letzte Woche"
        else -> null
    }

    /** Kalenderwoche immer vorn, dazu wenn passend „Diese Woche“: „KW 51 · Diese Woche“ oder „KW 3“. */
    fun wocheName(montag: LocalDate, heute: LocalDate): String =
        listOfNotNull("KW ${kw(montag)}", wocheRelativ(montag, heute)).joinToString(" · ")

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
        Ansicht.WOCHE, Ansicht.PLANER -> {
            val montag = montag(heute).plusWeeks(versatz.toLong())
            val kw = kw(montag)
            "KW $kw · ${monatKurz.format(montag.plusDays(3))}"
        }
        Ansicht.MONAT -> monatTitel.format(monat(heute).plusMonths(versatz.toLong()))
        Ansicht.LISTE -> "Alle Termine"
    }

    private val tagMitMonat = DateTimeFormatter.ofPattern("d. MMMM", DEUTSCH)
    private val wochentag = DateTimeFormatter.ofPattern("EEEE", DEUTSCH)
    private val jahr = DateTimeFormatter.ofPattern("yyyy", DEUTSCH)
    private val tagKurz = DateTimeFormatter.ofPattern("EE, d. MMM", DEUTSCH)

    /**
     * Kopfzeile in zwei Teilen: kleine Zeile oben und großer Titel, zum Beispiel
     * „KW 51“ / „Dezember“ oder „Montag, 14. Dezember“ / „Heute“.
     */
    fun kopf(ansicht: Ansicht, heute: LocalDate, versatz: Int): Pair<String, String> = when (ansicht) {
        Ansicht.TAG -> {
            val tag = heute.plusDays(versatz.toLong())
            when (versatz) {
                in -1..1 -> tagKurz.format(tag) + " · " + kwText(tag) to titel(ansicht, heute, versatz)
                else -> tagMitMonat.format(tag) + (if (tag.year != heute.year) " " + jahr.format(tag) else "") + " · " + kwText(tag) to wochentag.format(tag)
            }
        }
        Ansicht.WOCHE, Ansicht.PLANER -> {
            val montag = montag(heute).plusWeeks(versatz.toLong())
            val kw = kw(montag)
            val sonntag = montag.plusDays(6)
            // kurz halten, die Zeile teilt sich den Platz mit der Werkzeugleiste
            // Planer: das Band jeder Woche sagt schon „Diese Woche“, oben darum nur die KW (sonst doppelt)
            // Woche: Kalenderwoche immer sichtbar, dazu „Diese Woche“ usw.
            val oben = if (ansicht == Ansicht.PLANER) "KW $kw" else wocheName(montag, heute)
            val haupt = if (montag.month == sonntag.month) monatKurz.format(montag)
            else monatKurz.format(montag).take(3) + ". / " + monatKurz.format(sonntag).take(3) + "."
            oben to haupt + (if (sonntag.year != heute.year) " " + jahr.format(sonntag) else "")
        }
        Ansicht.MONAT -> {
            val m = monat(heute).plusMonths(versatz.toLong())
            jahr.format(m) to monatKurz.format(m)
        }
        Ansicht.LISTE -> "Ab heute" to "Termine"
    }
}
