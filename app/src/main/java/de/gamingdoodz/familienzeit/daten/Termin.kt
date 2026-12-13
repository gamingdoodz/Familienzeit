package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.LocalTime

/**
 * Vorläufiges lokales Datenmodell. Wird mit "Personen", "Offline und Abgleich"
 * und "Termin anlegen" erweitert und an den Server angebunden.
 */
data class Person(
    val id: String,
    val name: String,
    /** Index in [de.gamingdoodz.familienzeit.ui.theme.PersonFarben]. */
    val farbe: Int,
    /** Symbol (Emoji) statt Foto, bis Fotos kommen. */
    val symbol: String,
)

data class Termin(
    val id: String,
    val titel: String,
    val beginn: LocalDate,
    /** Letzter Tag (einschließlich). Gleich [beginn] bei eintägigen Terminen. */
    val ende: LocalDate = beginn,
    /** Ohne Uhrzeit ist der Termin ganztägig. */
    val von: LocalTime? = null,
    val bis: LocalTime? = null,
    val personen: List<String> = emptyList(),
    val ort: String? = null,
    val notiz: String? = null,
) {
    val ganztaegig: Boolean get() = von == null
    val mehrtaegig: Boolean get() = ende.isAfter(beginn)
    fun liegtAm(tag: LocalDate): Boolean = !tag.isBefore(beginn) && !tag.isAfter(ende)
}

/** Alle Termine und Personen der Familie, wie sie die Ansichten brauchen. */
class Kalenderdaten(val personen: List<Person>, val termine: List<Termin>) {
    private val personNachId = personen.associateBy { it.id }

    fun person(id: String): Person? = personNachId[id]

    fun personenVon(termin: Termin): List<Person> = termin.personen.mapNotNull(::person)

    /** Termine eines Tages: erst ganztägige, dann nach Uhrzeit. */
    fun am(tag: LocalDate): List<Termin> =
        termine.filter { it.liegtAm(tag) }
            .sortedWith(compareBy<Termin>({ !it.ganztaegig }, { it.von }, { it.titel }))

    /** Tage mit Terminen von [ab] bis [bis] (einschließlich), für die Liste. */
    fun tageMitTerminen(ab: LocalDate, bis: LocalDate): List<Pair<LocalDate, List<Termin>>> {
        val ergebnis = mutableListOf<Pair<LocalDate, List<Termin>>>()
        var tag = ab
        while (!tag.isAfter(bis)) {
            val liste = am(tag)
            if (liste.isNotEmpty()) ergebnis += tag to liste
            tag = tag.plusDays(1)
        }
        return ergebnis
    }
}
