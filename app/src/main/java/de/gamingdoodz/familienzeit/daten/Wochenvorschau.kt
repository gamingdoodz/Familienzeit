package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Sonntagabends kurz, was in der nächsten Woche (Montag bis Sonntag) ansteht. Ohne Android, getestet in WochenvorschauTest.
 *
 * Eine Zeile je Tag, an dem etwas ist: „Mo: 8:30 Zahnarzt, 15:00 Turnen“. Mehrtägiges steht nur einmal („Urlaub bis Fr“),
 * was fast jeden Tag gleich ist (Kita), steht einmal am Ende. Dazu Feiertage, Ferienbeginn und fällige Aufgaben.
 */
object Wochenvorschau {
    /** Ab so vielen Tagen in der Woche gilt derselbe Termin als „fast täglich“. */
    private const val FAST_TAEGLICH = 4

    /** Der Montag nach dem [sonntag]. */
    fun montag(sonntag: LocalDate): LocalDate = sonntag.with(TemporalAdjusters.next(DayOfWeek.MONDAY))

    fun titel(sonntag: LocalDate): String =
        "Nächste Woche (KW ${montag(sonntag).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)})"

    /** Die Zeilen des Hinweises, leer = nichts Besonderes, dann kommt kein Hinweis. */
    fun zeilen(
        sonntag: LocalDate,
        /** Termine eines Tages wie in den Ansichten, mit Geburtstagen (schon gefiltert, z. B. „nur meine“). */
        termineAm: (LocalDate) -> List<Termin>,
        besondere: BesondereTage = BesondereTage.KEINE,
        aufgaben: List<Aufgabe> = emptyList(),
        haken: List<Haken> = emptyList(),
        personen: List<Person> = emptyList(),
        essen: List<Gericht> = emptyList(),
        /** Die eigene Person: Aufgaben nur für sie und für alle. Null = alle Aufgaben. */
        ich: String? = null,
    ): List<String> {
        val montag = montag(sonntag)
        val tage = (0L..6L).map { montag.plusDays(it) }
        val termine = tage.associateWith { termineAm(it) }

        // Kita, Tabletten: stünde sonst an jedem Tag
        val fastTaeglich = termine.values.flatMap { l -> l.filter { !it.mehrtaegig }.map(::kurz).distinct() }
            .groupingBy { it }.eachCount().filterValues { it >= FAST_TAEGLICH }.keys
        val ferien = besondere.ferienAb(montag).associateBy { it.von }

        val jeTag = tage.mapNotNull { tag ->
            val punkte = buildList {
                besondere.feiertagAm(tag)?.let(::add)
                ferien[tag]?.let { add(if (it.name.endsWith("ferien", ignoreCase = true)) "${it.name} beginnen" else it.name) }
                termine.getValue(tag).forEach { t ->
                    when {
                        !t.mehrtaegig -> kurz(t).takeIf { it !in fastTaeglich }?.let(::add)
                        // Läuft schon länger oder beginnt heute: nur einmal nennen
                        t.beginn == tag || tag == montag -> add(if (t.ende == tag) kurz(t) else "${kurz(t)} bis ${bis(t.ende, tage.last())}")
                    }
                }
            }.distinct()
            if (punkte.isEmpty()) null else tag to punkte
        }
        // Das Handy zeigt nur etwa ein Dutzend Zeilen: volle Woche = je Tag weniger
        val hoechstens = if (jeTag.size >= 5) 2 else 3
        val ergebnis = jeTag.map { (tag, punkte) -> "${kurzerTag(tag)}: " + punkte(punkte, hoechstens) }.toMutableList()

        val faellig = Vorschau.faellig(aufgaben, haken, personen, ich) { it in tage }
        if (faellig.isNotEmpty()) ergebnis += "Aufgaben: " + Vorschau.aufzaehlen(faellig)
        // Nur wenn die Familie den Essensplan überhaupt benutzt
        if (Vorschau.essenFehlt(essen, sonntag)) ergebnis += "Essen: noch nichts geplant"
        // Allein ist das nichts Besonderes
        if (ergebnis.isNotEmpty() && fastTaeglich.isNotEmpty()) ergebnis += "Fast jeden Tag: " + punkte(fastTaeglich.toList(), 3)
        return ergebnis
    }

    private fun kurz(t: Termin): String {
        val titel = t.titel.trim().ifBlank { "Termin" }
        return t.von?.let { "%d:%02d %s".format(it.hour, it.minute, titel) } ?: titel
    }

    private fun kurzerTag(tag: LocalDate): String = tag.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.GERMAN).removeSuffix(".")

    private fun bis(ende: LocalDate, sonntag: LocalDate): String =
        if (ende.isAfter(sonntag)) "${ende.dayOfMonth}.${ende.monthValue}." else kurzerTag(ende)

    private fun punkte(l: List<String>, hoechstens: Int): String =
        // „und 1 weiterer“ braucht so viel Platz wie der Termin selbst
        if (l.size <= hoechstens + 1) l.joinToString(", ") else l.take(hoechstens).joinToString(", ") + " und ${l.size - hoechstens} weitere"
}
