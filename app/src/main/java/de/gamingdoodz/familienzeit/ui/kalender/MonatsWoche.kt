package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Termin
import java.time.LocalDate

/**
 * Ein Termin in einer Woche des Monatsrasters. Mehrtägige Termine sind ein Balken über [breite] Tage,
 * [offenLinks]/[offenRechts]: er geht in der Woche davor oder danach weiter.
 * [folgt]: schließt direkt an den Termin darüber an, auch wenn der weniger Zeilen braucht als gedacht.
 */
data class MonatsStueck(
    val termin: Termin,
    val spalte: Int,
    val breite: Int,
    val reihe: Int,
    val zeilen: Int = 1,
    val offenLinks: Boolean = false,
    val offenRechts: Boolean = false,
    val folgt: Boolean = false,
)

/** Verteilung einer Woche: [mehr] = Zahl der Termine pro Tag, die nicht mehr hineinpassen („+2“ in der letzten Reihe). */
data class MonatsWoche(val stuecke: List<MonatsStueck>, val mehr: List<Int>, val reihen: Int) {
    companion object {
        /**
         * Verteilt die Termine der sieben [tage] ab [start] auf höchstens [hoechstens] Reihen. Mehrtägige stehen einmal als
         * Balken oben, darunter die einzelnen in ihrer Reihenfolge, Müllabfuhr zuletzt (sie fällt zuerst unter „+2“).
         * Bleibt Platz, bekommen lange Titel mehr Zeilen; [wunsch] sagt, wie viele ein Titel braucht.
         * Wochen mit Terminen haben mindestens [mindestens] Reihen.
         */
        fun verteilen(
            start: LocalDate,
            tage: List<List<Termin>>,
            hoechstens: Int,
            mindestens: Int = 1,
            wunsch: (Termin) -> Int = { 1 },
        ): MonatsWoche {
            val balken = tage.flatMapIndexed { i, liste -> liste.filter { it.mehrtaegig }.map { i to it } }
                .groupBy({ (_, t) -> t.id to t.beginn }, { it })
                .values
                .map { MonatsStueck(
                    it.first().second, it.first().first, it.last().first - it.first().first + 1, 0,
                    offenLinks = it.first().second.beginn < start,
                    offenRechts = it.first().second.ende > start.plusDays(6),
                ) }
                .sortedWith(compareBy({ it.spalte }, { -it.breite }))
            val einzelne = tage.map { liste -> liste.filter { !it.mehrtaegig }.sortedBy { Muell.tonneVon(it) != null } }

            // Balken, die in einem vollen Tag nicht mehr Platz haben, fallen für alle ihre Tage unter „+n“
            var sichtbar = balken
            var gelegt: List<MonatsStueck>
            var belegt: List<Set<Int>>
            var grenzen: List<Int>
            while (true) {
                val voll = List(7) { mutableSetOf<Int>() }
                gelegt = sichtbar.map { b ->
                    val spalten = b.spalte until b.spalte + b.breite
                    val reihe = generateSequence(0) { it + 1 }.first { r -> spalten.none { r in voll[it] } }
                    spalten.forEach { voll[it] += reihe }
                    b.copy(reihe = reihe)
                }
                belegt = voll
                grenzen = tage.indices.map { i -> if (tage[i].size > hoechstens || voll[i].any { it >= hoechstens } || verdeckt(balken, sichtbar, i) > 0 || einzelne[i].size > (0 until hoechstens).count { it !in voll[i] }) hoechstens - 1 else hoechstens }
                val weg = gelegt.filter { b -> (b.spalte until b.spalte + b.breite).any { b.reihe >= grenzen[it] } }.map { it.termin }
                if (weg.isEmpty()) break
                sichtbar = sichtbar.filter { it.termin !in weg }
            }

            val gezeigt = tage.indices.map { i ->
                val frei = (0 until grenzen[i]).filter { it !in belegt[i] }
                einzelne[i].zip(frei)
            }
            val mehr = tage.indices.map { i -> einzelne[i].size - gezeigt[i].size + verdeckt(balken, sichtbar, i) }

            // Tage, deren einzelne Termine lückenlos unter den Balken stehen, dürfen nach unten wachsen
            fun waechst(i: Int): Boolean {
                val reihen = gezeigt[i].map { it.second }
                return mehr[i] == 0 && reihen.isNotEmpty() && reihen.last() - reihen.first() == reihen.size - 1 && belegt[i].none { it > reihen.first() }
            }
            val benutzt = tage.indices.maxOf { i ->
                if (mehr[i] > 0) hoechstens
                else maxOf(belegt[i].maxOfOrNull { it + 1 } ?: 0, gezeigt[i].lastOrNull()?.let { it.second + 1 } ?: 0)
            }
            val gewuenscht = tage.indices.filter(::waechst).maxOfOrNull { i ->
                gezeigt[i].first().second + gezeigt[i].sumOf { wunsch(it.first).coerceIn(1, 2) }
            } ?: 0
            val reihen = if (benutzt == 0) 0 else maxOf(benutzt, minOf(hoechstens, gewuenscht), mindestens)

            val stuecke = gelegt + tage.indices.flatMap { i ->
                val zeilen = IntArray(gezeigt[i].size) { 1 }
                if (waechst(i)) {
                    var uebrig = reihen - gezeigt[i].last().second - 1
                    var runde = 2
                    while (uebrig > 0 && runde <= 3) {
                        gezeigt[i].forEachIndexed { n, (t, _) -> if (uebrig > 0 && wunsch(t) >= runde && zeilen[n] == runde - 1) { zeilen[n]++; uebrig-- } }
                        runde++
                    }
                }
                var dazu = 0
                gezeigt[i].mapIndexed { n, (t, r) ->
                    MonatsStueck(t, i, 1, r + dazu, zeilen[n], folgt = n > 0 && dazu > 0).also { dazu += zeilen[n] - 1 }
                }
            }
            return MonatsWoche(stuecke, mehr, reihen)
        }

        private fun verdeckt(alle: List<MonatsStueck>, sichtbar: List<MonatsStueck>, spalte: Int): Int =
            alle.count { b -> spalte in b.spalte until b.spalte + b.breite && sichtbar.none { it.termin == b.termin && it.spalte == b.spalte } }

        // Hintere Teile zusammengesetzter Wörter aus dem Familienalltag: dort lässt sich gut trennen
        private val FUGE = Regex(
            "(?<=\\p{L}{3})(arzt|ärztin|kurs|schule|training|einkauf|abend|termin|stunde|probe|fest|feier|party|besuch|reise|essen|" +
                "treffen|dienst|schicht|spiel|turnier|umzug|geburtstag|sprechtag|sprechstunde|müll|tonne|sack|kontrolle|untersuchung|" +
                "unterricht|garten|gruppe|ausflug|prüfung|arbeit|markt|frühstück|gymnastik)(?=\\p{L}{0,2}$)",
        )

        /**
         * Lange zusammengesetzte Wörter an der Fuge trennbar machen („Schwimm-kurs“). [passt] prüft einen Zeilenteil.
         * Gibt null zurück, wenn ein Wort nicht in die Zeile passt und auch an der Fuge nicht sauber zu trennen ist.
         */
        fun trennbar(text: String, passt: (String) -> Boolean): String? = text.split(' ').map { wort ->
            if (passt(wort)) return@map wort
            val fuge = FUGE.find(wort)?.range?.first ?: return null
            if (!passt(wort.take(fuge) + "-") || !passt(wort.drop(fuge))) return null
            wort.take(fuge) + "\u00AD" + wort.drop(fuge)
        }.joinToString(" ")
    }
}
