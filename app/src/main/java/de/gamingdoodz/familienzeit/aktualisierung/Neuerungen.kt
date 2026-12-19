package de.gamingdoodz.familienzeit.aktualisierung

import android.content.Context
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Neuerungen der App aus assets/neuerungen.txt (eine Quelle für die Seite „Neuerungen“, die Karte nach
 * einem Update und die Play-Versionshinweise in werkzeuge/play.py).
 */
object Neuerungen {
    data class Punkt(val titel: String, val text: String)
    data class Ausgabe(val datum: LocalDate, val punkte: List<Punkt>)

    private val DATUM = DateTimeFormatter.ofPattern("d.M.uuuu")

    /** Liest die Datei. Zeilen mit # sind Kommentare, "== TT.MM.JJJJ" beginnt eine Ausgabe, "Titel | Text" ist ein Punkt. */
    fun lesen(text: String): List<Ausgabe> {
        val ausgaben = mutableListOf<Ausgabe>()
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { zeile ->
            if (zeile.startsWith("==")) {
                val datum = runCatching { LocalDate.parse(zeile.removePrefix("==").trim(), DATUM) }.getOrNull() ?: return@forEach
                ausgaben += Ausgabe(datum, emptyList())
            } else if (ausgaben.isNotEmpty()) {
                val teile = zeile.split("|", limit = 2).map { it.trim() }
                val letzte = ausgaben.removeAt(ausgaben.lastIndex)
                ausgaben += letzte.copy(punkte = letzte.punkte + Punkt(teile[0], teile.getOrElse(1) { "" }))
            }
        }
        return ausgaben.filter { it.punkte.isNotEmpty() }.sortedByDescending { it.datum }
    }

    fun laden(context: Context): List<Ausgabe> =
        runCatching { context.assets.open("neuerungen.txt").bufferedReader().use { lesen(it.readText()) } }.getOrDefault(emptyList())

    /**
     * Was die Karte nach einem Update zeigt. [gesehen] = Datum der zuletzt gesehenen Ausgabe.
     * Noch nie gesehen (erstes Update mit dieser Funktion): nur die neueste Ausgabe.
     */
    fun ungelesen(alle: List<Ausgabe>, gesehen: LocalDate?): List<Ausgabe> =
        if (gesehen == null) alle.take(1) else alle.filter { it.datum.isAfter(gesehen) }

    fun datumText(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d. MMMM uuuu", java.util.Locale.GERMAN))
}
