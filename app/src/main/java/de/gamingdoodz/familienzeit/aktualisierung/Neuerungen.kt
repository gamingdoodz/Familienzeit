package de.gamingdoodz.familienzeit.aktualisierung

import android.content.Context
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Neuerungen der App aus assets/neuerungen.txt (eine Quelle für die Seite „Neuerungen“, die Karte nach
 * einem Update und die Play-Versionshinweise in werkzeuge/play.py).
 */
object Neuerungen {
    /** [klein] = Kleinigkeit, steht zusammengefasst in einer Zeile und klappt erst beim Antippen auf. */
    data class Punkt(val titel: String, val text: String, val klein: Boolean = false)
    data class Ausgabe(val datum: LocalDate, val punkte: List<Punkt>) {
        val wichtig: List<Punkt> get() = punkte.filter { !it.klein }
        val kleinigkeiten: List<Punkt> get() = punkte.filter { it.klein }
    }

    private val DATUM = DateTimeFormatter.ofPattern("d.M.uuuu")

    /** Liest die Datei. Zeilen mit # sind Kommentare, "== TT.MM.JJJJ" beginnt eine Ausgabe, "Titel | Text" ist ein Punkt, mit "- " davor eine Kleinigkeit. */
    fun lesen(text: String): List<Ausgabe> {
        val ausgaben = mutableListOf<Ausgabe>()
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { zeile ->
            if (zeile.startsWith("==")) {
                val datum = runCatching { LocalDate.parse(zeile.removePrefix("==").trim(), DATUM) }.getOrNull() ?: return@forEach
                ausgaben += Ausgabe(datum, emptyList())
            } else if (ausgaben.isNotEmpty()) {
                val teile = zeile.removePrefix("- ").split("|", limit = 2).map { it.trim() }
                val letzte = ausgaben.removeAt(ausgaben.lastIndex)
                ausgaben += letzte.copy(punkte = letzte.punkte + Punkt(teile[0], teile.getOrElse(1) { "" }, klein = zeile.startsWith("- ")))
            }
        }
        return ausgaben.filter { it.punkte.isNotEmpty() }.sortedByDescending { it.datum }
    }

    fun laden(context: Context): List<Ausgabe> =
        runCatching { context.assets.open("neuerungen.txt").bufferedReader().use { lesen(it.readText()) } }.getOrDefault(emptyList())

    /** Ein Punkt wird einzeln gemerkt, damit mehrere Updates am selben Tag jeweils ihre neuen Punkte zeigen. */
    fun schluessel(a: Ausgabe, p: Punkt): String = "${a.datum}|${p.titel}"

    fun alleSchluessel(alle: List<Ausgabe>): Set<String> = alle.flatMap { a -> a.punkte.map { schluessel(a, it) } }.toSet()

    /**
     * Was die Karte nach einem Update zeigt: alle Punkte, die noch nicht in [gesehenePunkte] stehen.
     * Ohne gemerkte Punkte, aber mit altem Datum [gesehenAm]: alles ab diesem Tag (auch der Tag selbst,
     * weil früher später am Tag ergänzte Punkte verloren gingen). Ganz ohne: nur die neueste Ausgabe.
     */
    fun ungelesen(alle: List<Ausgabe>, gesehenePunkte: Set<String>?, gesehenAm: LocalDate? = null): List<Ausgabe> = when {
        gesehenePunkte != null -> alle.map { a -> a.copy(punkte = a.punkte.filter { schluessel(a, it) !in gesehenePunkte }) }
            .filter { it.punkte.isNotEmpty() }
        gesehenAm != null -> alle.filter { !it.datum.isBefore(gesehenAm) }
        else -> alle.take(1)
    }

    fun datumText(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d. MMMM uuuu", java.util.Locale.GERMAN))
}
