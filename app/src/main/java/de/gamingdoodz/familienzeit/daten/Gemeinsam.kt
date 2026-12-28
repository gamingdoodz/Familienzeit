package de.gamingdoodz.familienzeit.daten

/**
 * Gemeinsame Ansicht mehrerer Familien auf einem Handy: Termine der anderen Familien erscheinen im Kalender
 * der angezeigten Familie, jede andere Familie als eine „Person“ mit Haus-Symbol und eigener Farbe.
 * Geteilte Termine ([Teilen]) stehen dabei nur einmal da.
 * Fremde Termine sind nur zum Ansehen ([Termin.familie] gesetzt): ändern geht nur in ihrer Familie.
 * Nur für die Kalenderansichten; Erinnerungen, Spiegelung, Sicherung, Suche usw. nutzen weiter nur die eigenen Daten.
 */
object Gemeinsam {
    data class Fremd(val platz: Int, val name: String, val daten: Kalenderdaten)

    fun personId(platz: Int) = "familie-$platz"

    fun zusammen(eigene: Kalenderdaten, fremde: List<Fremd>, farben: Int = 10): Kalenderdaten {
        val echte = Teilen.nurEinmal(eigene, fremde.filter { !it.daten.beispiel })
        if (echte.isEmpty() || eigene.beispiel) return eigene
        // Farbe, die in der eigenen Familie noch frei ist (von hinten), damit man fremde Termine gleich erkennt
        val belegt = eigene.personen.map { it.farbe.mod(farben) }.toMutableSet()
        val familien = echte.map { f ->
            val farbe = (farben - 1 downTo 0).firstOrNull { it !in belegt } ?: (f.platz * 3).mod(farben)
            belegt += farbe
            Person(personId(f.platz), f.name.ifBlank { "Familie" }, farbe, symbol = "🏠", sortierung = Int.MAX_VALUE - 10 + f.platz)
        }
        val termine = echte.flatMap { f ->
            f.daten.termine.map {
                it.copy(personen = listOf(personId(f.platz)), bringt = null, holtAb = null, erinnerungen = emptyList(), familie = f.platz)
            }
        }
        return Kalenderdaten(
            eigene.personen + familien,
            eigene.termine + eigene.papierkorb + termine,
            beispiel = false,
            besondere = eigene.besondere,
            vorlagen = eigene.vorlagen,
        )
    }
}
