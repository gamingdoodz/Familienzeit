package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Was die Suche außer Terminen noch findet. Reihenfolge wie die Bereiche der unteren Leiste. */
enum class FundArt(val titel: String) {
    EINKAUF("Einkauf"),
    AUFGABE("Aufgaben"),
    GERICHT("Essen"),
}

/** Die Listen, in denen gesucht wird. [arten]: nur die eingeschalteten Funktionen. */
data class Listendaten(
    val aufgaben: List<Aufgabe> = emptyList(),
    val haken: List<Haken> = emptyList(),
    val gerichte: List<Gericht> = emptyList(),
    val einkauf: List<Artikel> = emptyList(),
    val arten: Set<FundArt> = FundArt.entries.toSet(),
)

/** Ein Treffer in einer Liste. */
data class ListenTreffer(
    val art: FundArt,
    val id: String,
    val titel: Markiert,
    val bild: String,
    /** Kleine Zeile: wann, wie oft, wie viel. */
    val zusatz: String,
    /** Zutaten, wenn dort etwas gefunden wurde. */
    val ausschnitt: Markiert? = null,
    val personen: List<String> = emptyList(),
    /** Erledigt, im Wagen oder schon gegessen: blass. */
    val vorbei: Boolean = false,
    /** false: nur mitten in einem Wort gefunden, steht darum weiter unten. */
    val amAnfang: Boolean = true,
)

/**
 * Suche in Aufgaben, Essensplan und Einkaufsliste, nach denselben Regeln wie [Suche] (alle Wörter, Umlaute egal,
 * Teile reichen). Aufgaben findet man auch über die Person, Gerichte auch über die Zutaten.
 * Getestet in ListensucheTest.
 */
object Listensuche {
    /** So viele frühere Gerichte höchstens (die neuesten). */
    const val MAX_FRUEHER = 10

    /**
     * [personen] grenzt ein wie bei den Terminen: dann nur Aufgaben dieser Personen,
     * Gerichte und Einkäufe gehören niemandem und fallen weg.
     */
    fun suchen(
        listen: Listendaten,
        alle: List<Person>,
        frage: String,
        personen: Set<String> = emptySet(),
        heute: LocalDate = LocalDate.now(),
    ): List<ListenTreffer> {
        val woerter = Suche.woerter(frage)
        if (woerter.isEmpty() && personen.isEmpty()) return emptyList()
        return listen.arten.sorted().flatMap { art ->
            when (art) {
                FundArt.EINKAUF -> if (personen.isEmpty()) einkauf(listen.einkauf, woerter) else emptyList()
                FundArt.AUFGABE -> aufgaben(listen, alle, woerter, personen, heute)
                FundArt.GERICHT -> if (personen.isEmpty()) gerichte(listen.gerichte, woerter, heute) else emptyList()
            }
        }
    }

    private fun passt(woerter: List<String>, texte: List<String>): Boolean {
        val normal = texte.map { NormalText(it).normal }
        return woerter.all { w -> normal.any { w in it } }
    }

    private fun anfang(woerter: List<String>, vararg texte: String) = Suche.amAnfang(woerter, texte.map { NormalText(it) })

    private fun einkauf(liste: List<Artikel>, woerter: List<String>): List<ListenTreffer> =
        (Einkauf.nachAbteilung(liste).flatMap { it.second } + Einkauf.erledigte(liste))
            .filter { passt(woerter, listOf(it.titel, it.notiz)) }
            .map { a ->
                ListenTreffer(
                    FundArt.EINKAUF, a.id, Suche.markieren(a.titel, woerter), Einkauf.abteilung(a.abteilung).zeichen,
                    zusatz = listOf(a.menge, a.notiz, if (a.erledigt) "Im Wagen" else "").filter { it.isNotBlank() }.joinToString(" · "),
                    vorbei = a.erledigt, amAnfang = anfang(woerter, a.titel, a.notiz),
                )
            }
            .sortedBy { !it.amAnfang }

    private fun aufgaben(listen: Listendaten, alle: List<Person>, woerter: List<String>, personen: Set<String>, heute: LocalDate): List<ListenTreffer> {
        val ids = alle.map { it.id }.toSet()
        return listen.aufgaben
            .filter { a -> personen.isEmpty() || a.personen.any { it in personen } }
            .filter { a -> passt(woerter, listOf(a.titel) + alle.filter { it.id in a.personen }.map { it.name }) }
            .map { a ->
                // Eine Zeile je Aufgabe; erledigt erst, wenn alle fertig sind
                val l = Aufgaben.liste(listOf(a), listen.haken, heute, personen = ids)
                val zeilen = l.ueberfaellig + l.heute + l.bald + l.irgendwann + l.erledigt
                val fertig = zeilen.isNotEmpty() && zeilen.all { it.istErledigt }
                val wann = when {
                    a.wiederkehrend -> a.takt.text + if (fertig) " · Erledigt" else ""
                    fertig -> "Erledigt"
                    a.tag == null -> "Ohne Datum"
                    else -> Aufgaben.wann(a.tag, heute)
                }
                a to ListenTreffer(
                    FundArt.AUFGABE, a.id, Suche.markieren(Aufgaben.titelOhneBild(a), woerter), Aufgaben.bild(a),
                    zusatz = wann, personen = a.personen.filter { it in ids }, vorbei = fertig,
                    amAnfang = Suche.amAnfang(woerter, (listOf(a.titel) + alle.filter { it.id in a.personen }.map { it.name }).map { NormalText(it) }),
                )
            }
            .sortedWith(
                compareBy<Pair<Aufgabe, ListenTreffer>>({ !it.second.amAnfang }, { it.second.vorbei }, { it.first.tag ?: LocalDate.MAX }, { NormalText(it.second.titel.text).normal }),
            )
            .map { it.second }
    }

    private fun gerichte(gerichte: List<Gericht>, woerter: List<String>, heute: LocalDate): List<ListenTreffer> {
        val gefunden = gerichte.filter { passt(woerter, listOf(it.titel, it.zutaten)) }
        val (kommend, frueher) = gefunden.partition { it.tag >= heute }
        val folge = compareBy<Gericht>({ it.tag }, { it.mahlzeit.ordinal })
        return (kommend.sortedWith(folge) + frueher.sortedWith(folge.reversed()).take(MAX_FRUEHER)).map { g ->
            val inZutaten = NormalText(g.zutaten).normal.let { z -> woerter.any { it in z } }
            ListenTreffer(
                FundArt.GERICHT, g.id, Suche.markieren(Essen.titelOhneBild(g), woerter), Essen.bild(g),
                zusatz = tagText(g.tag, heute) + " · " + g.mahlzeit.text,
                ausschnitt = if (inZutaten) Suche.kuerzen(Suche.markieren(g.zutaten, woerter)) else null,
                vorbei = g.tag < heute, amAnfang = anfang(woerter, g.titel, g.zutaten),
            )
        }.sortedBy { !it.amAnfang }
    }

    private val WOCHENTAGE = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    /** „Heute“, „Morgen“, „Gestern“, sonst „Fr 19.12.“ (mit Jahr, wenn es nicht dieses ist). */
    fun tagText(tag: LocalDate, heute: LocalDate): String = when (ChronoUnit.DAYS.between(heute, tag)) {
        0L -> "Heute"
        1L -> "Morgen"
        -1L -> "Gestern"
        else -> "${WOCHENTAGE[tag.dayOfWeek.value - 1]} ${tag.dayOfMonth}.${tag.monthValue}." + if (tag.year != heute.year) "${tag.year}" else ""
    }
}
