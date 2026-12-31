package de.gamingdoodz.familienzeit.ui.heute

import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import org.json.JSONArray
import org.json.JSONObject

const val HEUTE_TITEL = "Heute"
const val HEUTE_ZEILE = "Das Wichtigste aus allen Bereichen"

/** Wie hoch ein Baustein sein darf: größer zeigt mehr, abgeschnitten wird nie etwas. */
enum class Groesse(val titel: String, val zeilen: Int) {
    KLEIN("Klein", 1),
    MITTEL("Mittel", 3),
    GROSS("Groß", 8),
}

/**
 * Bausteine der Startseite. [kachel] ist die Funktion dahinter: ohne sie (ausgeblendet, für Kinder gesperrt) fehlt auch
 * der Baustein, und Antippen öffnet sie. null = eigene Überschrift, Text, Bild oder Knöpfe.
 */
enum class Bausteinart(
    val titel: String,
    val wozu: String,
    symbol: () -> ImageVector,
    val kachel: Kachel? = null,
    /** Nur Eigenes statt alles zeigen. */
    val mitIch: Boolean = false,
    /** Auch morgen zeigen. */
    val mitMorgen: Boolean = false,
    val groessen: Boolean = true,
    val start: Groesse = Groesse.MITTEL,
    /** So breit kommt er auf die Seite. */
    val breit: Boolean = true,
) {
    TERMINE("Termine", "Was heute noch ansteht", { Symbole.Heute }, Kachel.KALENDER, mitIch = true, mitMorgen = true),
    EINKAUF("Einkauf", "Was noch fehlt, zum Abhaken", { Symbole.Einkauf }, Kachel.EINKAUF, breit = false),
    ESSEN("Essen", "Was es heute gibt", { Symbole.Essen }, Kachel.ESSEN, mitMorgen = true, breit = false),
    AUFGABEN("Aufgaben", "Was heute zu tun ist, zum Abhaken", { Symbole.Aufgaben }, Kachel.AUFGABEN, mitIch = true),
    GEBURTSTAGE("Geburtstage", "Wer als Nächstes feiert", { Symbole.Torte }, Kachel.GEBURTSTAGE, start = Groesse.KLEIN),
    MUELL("Nächste Abholung", "Welche Tonne raus muss", { Symbole.Muell }, Kachel.KALENDER, start = Groesse.KLEIN, breit = false),
    COUNTDOWN("Countdown", "Wie lange es noch dauert", { Symbole.Sanduhr }, Kachel.KALENDER, start = Groesse.KLEIN, breit = false),
    INFOS("Wichtige Infos", "Nummern und Notizen, Angeheftetes zuerst", { Symbole.Info }, Kachel.INFOS),
    FRISTEN("Fristen", "Was bald abläuft: TÜV, Ausweis, Verträge", { Symbole.Kalender }, Kachel.INFOS, start = Groesse.KLEIN),
    PINNWAND("Pinnwand", "Die neuesten Zettel der Familie", { Symbole.Pin }, Kachel.PINNWAND),
    MONAT("Monat", "Der ganze Monat im Kleinen", { Symbole.Monat }, Kachel.KALENDER, groessen = false),
    FREIE_ZEIT("Freie Zeit", "Wann alle zusammen Zeit haben", { Symbole.Uhr }, Kachel.FREIE_ZEIT),
    ABSTIMMUNGEN("Abstimmungen", "Was gerade offen ist", { Symbole.Abstimmen }, Kachel.ABSTIMMUNGEN),
    KNOEPFE("Knöpfe", "Direkt zu deinen liebsten Funktionen", { Symbole.Kacheln }, groessen = false),
    UEBERSCHRIFT("Überschrift", "Teilt die Seite in Abschnitte", { Symbole.Bearbeiten }),
    TEXT("Text", "Ein eigener Satz, nur auf diesem Handy", { Symbole.Notiz }),
    BILD("Bild", "Ein Foto von dir, nur auf diesem Handy", { Symbole.Galerie }),
    ;

    val symbol: ImageVector by lazy(symbol)

    /** Überschriften gehen immer über die ganze Seite. */
    val halbMoeglich: Boolean get() = this != UEBERSCHRIFT

    val eigener: Boolean get() = this == UEBERSCHRIFT || this == TEXT || this == BILD

    fun geht(lage: Lage, versteckt: Set<Kachel>): Boolean =
        kachel == null || kachel.geht(lage) && kachel !in versteckt
}

data class Baustein(
    val nr: Int,
    val art: Bausteinart,
    val breit: Boolean = art.breit,
    val groesse: Groesse = art.start,
    /** Überschrift und Text: was dasteht. Bild: Name der Datei auf diesem Handy. */
    val text: String = "",
    val nurIch: Boolean = false,
    val morgen: Boolean = false,
    /** Nur Knöpfe: wohin sie führen. */
    val kacheln: List<Kachel> = emptyList(),
) {
    /** So heißt er beim Bearbeiten und für den Bildschirmleser. */
    val name: String get() = if ((art == Bausteinart.UEBERSCHRIFT || art == Bausteinart.TEXT) && text.isNotBlank()) "${art.titel} „${text.take(24)}“" else art.titel
}

/** Die Startseite „Heute“ dieses Handys: Bausteine von oben nach unten. Unveränderlich wie die Gestaltung. */
data class Startseite(val bausteine: List<Baustein>) {
    fun finde(nr: Int?): Baustein? = bausteine.firstOrNull { it.nr == nr }

    fun mit(art: Bausteinart, text: String = "", kacheln: List<Kachel> = emptyList()): Pair<Startseite, Int> {
        val nr = (bausteine.maxOfOrNull { it.nr } ?: 0) + 1
        return Startseite(bausteine + Baustein(nr, art, text = text, kacheln = kacheln)) to nr
    }

    fun aendern(nr: Int, wie: (Baustein) -> Baustein) = Startseite(bausteine.map { if (it.nr == nr) wie(it) else it })

    fun ohne(nr: Int) = Startseite(bausteine.filter { it.nr != nr })

    /** Einen Schritt nach oben (-1) oder unten (1). */
    fun schieben(nr: Int, um: Int): Startseite {
        val i = bausteine.indexOfFirst { it.nr == nr }
        val j = i + um
        if (i < 0 || j !in bausteine.indices) return this
        return Startseite(bausteine.toMutableList().apply { add(j, removeAt(i)) })
    }

    /** An die Stelle von [ziel] ziehen, das rückt dafür in die andere Richtung. */
    fun ziehen(nr: Int, ziel: Int): Startseite {
        val i = bausteine.indexOfFirst { it.nr == nr }
        val j = bausteine.indexOfFirst { it.nr == ziel }
        return if (i < 0 || j < 0) this else schieben(nr, j - i)
    }

    fun json(): String = JSONObject().put("v", 1).put(
        "bausteine",
        JSONArray().apply {
            bausteine.forEach { b ->
                put(
                    JSONObject().put("nr", b.nr).put("art", b.art.name).put("breit", b.breit).put("groesse", b.groesse.name)
                        .put("text", b.text).put("ich", b.nurIch).put("morgen", b.morgen).put("kacheln", JSONArray(b.kacheln.map { it.name })),
                )
            }
        },
    ).toString()

    companion object {
        val STANDARD = Startseite(
            listOf(Bausteinart.TERMINE, Bausteinart.EINKAUF, Bausteinart.ESSEN, Bausteinart.AUFGABEN, Bausteinart.GEBURTSTAGE)
                .mapIndexed { i, a -> Baustein(i + 1, a, morgen = a == Bausteinart.ESSEN) },
        )

        /** Knöpfe, mit denen ein neuer Baustein beginnt. */
        val KNOEPFE = listOf(Kachel.EINKAUF, Kachel.AUFGABEN, Kachel.GEBURTSTAGE, Kachel.INFOS)

        fun aus(text: String?): Startseite? = runCatching {
            val a = JSONObject(text ?: return null).getJSONArray("bausteine")
            val nummern = mutableSetOf<Int>()
            Startseite(
                (0 until a.length()).mapNotNull { i ->
                    val o = a.getJSONObject(i)
                    // Aus einer neueren Fassung: unbekannte Bausteine fallen weg
                    val art = Bausteinart.entries.firstOrNull { it.name == o.optString("art") } ?: return@mapNotNull null
                    var nr = o.optInt("nr", 1)
                    while (!nummern.add(nr)) nr++
                    Baustein(
                        nr, art,
                        breit = o.optBoolean("breit", art.breit) || !art.halbMoeglich,
                        groesse = Groesse.entries.firstOrNull { it.name == o.optString("groesse") } ?: art.start,
                        text = o.optString("text"),
                        nurIch = o.optBoolean("ich"),
                        morgen = o.optBoolean("morgen"),
                        kacheln = o.optJSONArray("kacheln").let { k -> if (k == null) emptyList() else (0 until k.length()).mapNotNull { Kachel.aus(k.getString(it)) } }.distinct(),
                    )
                },
            )
        }.getOrNull()

        /**
         * Was zu sehen ist: ohne leere Bausteine. Eine Überschrift verschwindet nur, wenn unter ihr (bis zur nächsten)
         * alles leer ist; steht gar nichts unter ihr, bleibt sie.
         */
        fun sichtbar(bausteine: List<Baustein>, leer: (Baustein) -> Boolean): List<Baustein> = bausteine.filterIndexed { i, b ->
            if (b.art != Bausteinart.UEBERSCHRIFT) return@filterIndexed !leer(b)
            if (b.text.isBlank()) return@filterIndexed false
            val darunter = bausteine.drop(i + 1).takeWhile { it.art != Bausteinart.UEBERSCHRIFT }
            darunter.isEmpty() || darunter.any { !leer(it) }
        }

        /** Verteilt auf Reihen: [platz] Hälften nebeneinander (Handy 2, breite Bildschirme 4). [halb] = false: alles über die ganze Breite (sehr große Schrift). */
        fun reihen(bausteine: List<Baustein>, platz: Int = 2, halb: Boolean = true): List<List<Baustein>> {
            val reihen = mutableListOf<MutableList<Baustein>>()
            var frei = 0
            bausteine.forEach { b ->
                val n = if (b.art == Bausteinart.UEBERSCHRIFT) platz else if (b.breit || !halb) 2 else 1
                if (n > frei) {
                    reihen += mutableListOf<Baustein>()
                    frei = platz
                }
                reihen.last() += b
                frei -= n
            }
            return reihen
        }
    }
}
