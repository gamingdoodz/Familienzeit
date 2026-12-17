package de.gamingdoodz.familienzeit.widget

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Ein Tag im Monats-Widget. */
data class MonatsTag(
    val tag: LocalDate,
    /** Gehört zum gezeigten Monat (sonst blass, Rand der ersten und letzten Woche). */
    val imMonat: Boolean,
    val heute: Boolean,
    /** Personenfarben der Termine (höchstens 3). */
    val punkte: List<Int>,
    val anzahl: Int,
    val schulfrei: Boolean,
    val besonderes: String?,
)

/** Ein Monat als Raster, Wochen von Montag bis Sonntag. */
data class WidgetMonat(
    val monat: YearMonth,
    val heute: LocalDate,
    val wochen: List<List<MonatsTag>>,
    val fuer: String? = null,
    val fuerFarbe: Int = -1,
) {
    /** "Dezember", in anderen Jahren "Januar 2027". */
    val titel: String
        get() = if (monat.year == heute.year) MONAT.format(monat) else MONAT_JAHR.format(monat)

    /** Kurz für schmale Widgets: „Dez.“ oder „1/27“. */
    val titelKurz: String
        get() = if (monat.year == heute.year) MONAT.format(monat).take(3) + "." else "${monat.monthValue}/${monat.year % 100}"

    val istAktuell: Boolean get() = monat == YearMonth.from(heute)

    companion object {
        private val DE = Locale.GERMAN
        private val MONAT = DateTimeFormatter.ofPattern("LLLL", DE)
        private val MONAT_JAHR = DateTimeFormatter.ofPattern("LLLL yyyy", DE)
        private val KURZ = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

        /** Wochentage in der eingestellten Reihenfolge (Montag oder Sonntag zuerst) mit Wochenende ja/nein. */
        val WOCHENTAGE: List<Pair<String, Boolean>>
            get() = de.gamingdoodz.familienzeit.daten.Woche.tage().map { KURZ[it.value - 1] to (it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY) }

        fun erstellen(daten: Kalenderdaten, monat: YearMonth, heute: LocalDate, person: String? = null): WidgetMonat {
            val p = person?.let { daten.person(it) }
            val start = de.gamingdoodz.familienzeit.daten.Woche.beginn(monat.atDay(1))
            val ende = monat.atEndOfMonth().with(TemporalAdjusters.nextOrSame(de.gamingdoodz.familienzeit.daten.Woche.ende))
            val tage = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(ende) }.map { tag ->
                val termine = daten.am(tag).filter { WidgetInhalt.gehoertZu(it, p?.id) }
                val b = daten.besondereAm(tag)
                MonatsTag(
                    tag = tag,
                    imMonat = YearMonth.from(tag) == monat,
                    heute = tag == heute,
                    punkte = termine.flatMap { t -> daten.personenVon(t).map { it.farbe }.ifEmpty { listOf(-1) } }.distinct().take(3),
                    anzahl = termine.size,
                    schulfrei = b?.schulfrei == true,
                    besonderes = b?.feiertag ?: b?.ferien,
                )
            }.toList()
            return WidgetMonat(monat, heute, tage.chunked(7), p?.name, p?.farbe ?: -1)
        }
    }
}

/** Eine Person im Widget „Wer hat was“: ihr nächster Termin in den nächsten 7 Tagen. */
data class PersonNaechstes(
    val id: String,
    val name: String,
    val zeichen: String,
    val farbe: Int,
    val termin: WidgetTermin?,
    /** "Heute", "Morgen", "Fr" */
    val wann: String,
    /** Wie viele Termine die Person heute noch hat (mit dem ersten). */
    val heuteNoch: Int,
)

object WidgetFamilie {
    private val KURZ = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)

    /** Nur Termine, bei denen die Person ausdrücklich eingetragen ist (sonst hätten alle dasselbe). */
    fun erstellen(daten: Kalenderdaten, jetzt: LocalDateTime, darfSchreiben: Boolean): List<PersonNaechstes> {
        val i = WidgetInhalt.erstellen(daten, jetzt, darfSchreiben)
        return daten.personen.map { p ->
            val treffer = i.tage.asSequence().flatMap { tag ->
                tag.termine.asSequence().filter { t -> !t.vorbei && p.id in t.personenIds }
            }.toList()
            val erster = treffer.firstOrNull()
            PersonNaechstes(
                id = p.id,
                name = p.name,
                zeichen = p.zeichen,
                farbe = p.farbe,
                termin = erster,
                wann = when (erster?.tag) {
                    null -> ""
                    i.heute -> "Heute"
                    i.heute.plusDays(1) -> "Morgen"
                    else -> KURZ.format(erster.tag)
                },
                heuteNoch = treffer.count { it.tag == i.heute },
            )
        }
    }
}

/** Spalte im Planer-Widget: eine Person oder „Alle“ (id null) für Termine ohne Person. */
data class PlanerSpalteW(val id: String?, val name: String, val zeichen: String, val farbe: Int)

/** Planer fürs Widget: 7 Tage als Zeilen, Personen als Spalten (wie an der Kühlschranktür). */
data class WidgetPlaner(
    val spalten: List<PlanerSpalteW>,
    val tage: List<WidgetTag>,
    /** zellen[tag][spalte]: Termine dieser Person an diesem Tag (heute nur, was noch kommt). */
    val zellen: List<List<List<WidgetTermin>>>,
    val heute: LocalDate,
    val darfSchreiben: Boolean,
    val beispiel: Boolean,
) {
    companion object {
        /** Mehr Spalten passen nicht nebeneinander. */
        const val MAX_PERSONEN = 5

        fun erstellen(daten: Kalenderdaten, jetzt: LocalDateTime, darfSchreiben: Boolean): WidgetPlaner {
            val i = WidgetInhalt.erstellen(daten, jetzt, darfSchreiben)
            val termine = i.tage.map { t -> t.termine.filter { !it.vorbei } }
            val personen = daten.personen.take(MAX_PERSONEN).map { PlanerSpalteW(it.id, it.name, it.zeichen, it.farbe) }
            val mitAlle = termine.flatten().any { it.personenIds.isEmpty() }
            val spalten = (if (mitAlle) listOf(PlanerSpalteW(null, "Alle", "👨‍👩‍👧", -1)) else emptyList()) + personen
            val zellen = termine.map { liste ->
                spalten.map { s -> liste.filter { t -> if (s.id == null) t.personenIds.isEmpty() else s.id in t.personenIds } }
            }
            return WidgetPlaner(spalten, i.tage, zellen, i.heute, darfSchreiben, i.beispiel)
        }
    }
}
