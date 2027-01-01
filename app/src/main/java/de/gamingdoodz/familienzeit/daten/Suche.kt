package de.gamingdoodz.familienzeit.daten

import java.text.Normalizer
import java.time.LocalDate

/** Wo ein Suchwort gefunden wurde. */
enum class Fundstelle(val titel: String) {
    TITEL("Titel"),
    ORT("Ort"),
    NOTIZ("Notiz"),
    PERSON("Person"),
    BRINGT("Bringt"),
    HOLT("Holt ab"),
}

/** Ein Text mit den Stellen (Zeichenbereiche im Text), die zur Suche passen. */
data class Markiert(val text: String, val stellen: List<IntRange> = emptyList())

/**
 * Ein Treffer: das Vorkommen des Termins, das gezeigt wird (bei Serien das nächste, sonst das letzte),
 * dazu, was gepasst hat.
 */
data class Treffer(
    val termin: Termin,
    val tag: LocalDate,
    val titel: Markiert,
    val ort: Markiert?,
    /** Ausschnitt aus Notiz, Bringen oder Abholen, wenn dort etwas gefunden wurde. */
    val ausschnitt: Pair<Fundstelle, Markiert>?,
    val kommend: Boolean,
    /** false: nur mitten in einem Wort gefunden („Oma“ in „Tomaten“), steht darum weiter unten. */
    val amAnfang: Boolean = true,
)

data class Suchergebnis(val kommend: List<Treffer>, val vorbei: List<Treffer>) {
    val anzahl: Int get() = kommend.size + vorbei.size
    val leer: Boolean get() = anzahl == 0

    companion object {
        val LEER = Suchergebnis(emptyList(), emptyList())
    }
}

/**
 * Suche nach Terminen, ganz auf dem Handy (geht offline).
 *
 * - Alle Wörter müssen irgendwo vorkommen: in Titel, Ort, Notiz, bei den Personen oder wer bringt/abholt.
 * - Groß/klein, Umlaute und Akzente sind egal: „muller“, „mueller“ und „Müller“ finden dasselbe.
 * - Teile von Wörtern reichen: „turn“ findet „Kinderturnen“.
 * - Was mit dem Suchwort anfängt, steht zuerst: „oma“ findet erst Oma, dann „Tomaten“.
 * - [personen] grenzt zusätzlich ein (mindestens eine davon muss dabei sein).
 * - Serien erscheinen einmal, mit dem nächsten Termin. Geburtstage findet man über den Namen oder „Geburtstag“.
 */
object Suche {
    /** Nicht mehr als so viele vergangene Treffer (die ältesten fallen weg). */
    const val MAX_VORBEI = 200

    fun suchen(daten: Kalenderdaten, frage: String, personen: Set<String> = emptySet(), heute: LocalDate = LocalDate.now()): Suchergebnis {
        val woerter = woerter(frage)
        if (woerter.isEmpty() && personen.isEmpty()) return Suchergebnis.LEER
        val kommend = mutableListOf<Treffer>()
        val vorbei = mutableListOf<Treffer>()

        for (t in daten.termine) {
            if (personen.isNotEmpty() && t.personen.none { it in personen }) continue
            val felder = felder(t, daten)
            if (!woerter.all { w -> felder.any { (_, text) -> w in text.normal } }) continue
            val (vorkommen, istKommend) = zeigeVorkommen(t, heute) ?: continue
            val treffer = treffer(vorkommen, felder, woerter, istKommend).copy(amAnfang = amAnfang(woerter, felder.map { it.second }))
            if (istKommend) kommend += treffer else vorbei += treffer
        }

        // Nächster Geburtstag jeder passenden Person
        for (p in daten.personen) {
            if (personen.isNotEmpty() && p.id !in personen) continue
            val tag = p.naechsterGeburtstag(heute) ?: continue
            val g = daten.geburtstageAm(tag).firstOrNull { it.geburtstagVon == p.id } ?: continue
            val text = NormalText(g.titel + " Geburtstag")
            if (!woerter.all { it in text.normal || it in NormalText(p.name).normal }) continue
            kommend += Treffer(g, tag, markieren(g.titel, woerter), null, null, kommend = true, amAnfang = amAnfang(woerter, listOf(text, NormalText(p.name))))
        }

        return Suchergebnis(
            kommend = kommend.sortedWith(compareBy<Treffer>({ !it.amAnfang }, { it.tag }, { it.termin.von }, { it.termin.titel })),
            vorbei = vorbei.sortedWith(compareBy<Treffer> { !it.amAnfang }.thenByDescending { it.tag }.thenByDescending { it.termin.von }).take(MAX_VORBEI),
        )
    }

    /** Beginnt in einem der [texte] ein Wort mit jedem der [woerter]? Sonst steht es nur mitten im Wort. */
    fun amAnfang(woerter: List<String>, texte: List<NormalText>): Boolean = woerter.all { w ->
        texte.any { t ->
            generateSequence(t.normal.indexOf(w)) { t.normal.indexOf(w, it + 1) }.takeWhile { it >= 0 }.any { it == 0 || !t.normal[it - 1].isLetterOrDigit() }
        }
    }

    /** Suchwörter, schon vereinfacht. */
    fun woerter(frage: String): List<String> =
        frage.split(Regex("\\s+")).map { NormalText(it).normal }.filter { it.isNotEmpty() }.distinct()

    private fun felder(t: Termin, daten: Kalenderdaten): List<Pair<Fundstelle, NormalText>> = buildList {
        add(Fundstelle.TITEL to NormalText(t.titel))
        t.ort?.takeIf { it.isNotBlank() }?.let { add(Fundstelle.ORT to NormalText(it)) }
        t.notiz?.takeIf { it.isNotBlank() }?.let { add(Fundstelle.NOTIZ to NormalText(it)) }
        daten.personenVon(t).forEach { add(Fundstelle.PERSON to NormalText(it.name)) }
        t.bringt?.let { name(it, daten) }?.let { add(Fundstelle.BRINGT to NormalText(it)) }
        t.holtAb?.let { name(it, daten) }?.let { add(Fundstelle.HOLT to NormalText(it)) }
    }

    /** Bringen/Abholen speichert die Person; ältere Einträge können freier Text sein. */
    private fun name(wert: String, daten: Kalenderdaten): String? =
        (daten.person(wert)?.name ?: wert).takeIf { it.isNotBlank() }

    private fun treffer(t: Termin, felder: List<Pair<Fundstelle, NormalText>>, woerter: List<String>, kommend: Boolean): Treffer {
        val titel = markieren(t.titel, woerter)
        val ort = t.ort?.takeIf { it.isNotBlank() }?.let { markieren(it, woerter) }
        // Nur zeigen, was sonst nicht zu sehen wäre und gepasst hat (Personen sieht man an den Bildern).
        val ausschnitt = felder
            .filter { (stelle, _) -> stelle == Fundstelle.NOTIZ || stelle == Fundstelle.BRINGT || stelle == Fundstelle.HOLT }
            .firstOrNull { (_, text) -> woerter.any { it in text.normal } }
            ?.let { (stelle, text) ->
                val m = markieren(text.original, woerter)
                stelle to if (stelle == Fundstelle.NOTIZ) kuerzen(m) else m
            }
        return Treffer(t, t.beginn, titel, ort, ausschnitt, kommend)
    }

    /**
     * Welches Vorkommen gezeigt wird: läuft der Termin noch oder kommt er, dann das nächste,
     * sonst das letzte. Bei Serien wird höchstens gut ein Jahr voraus und zurück geschaut.
     */
    fun zeigeVorkommen(t: Termin, heute: LocalDate): Pair<Termin, Boolean>? {
        if (t.wiederholung == null) return t to !t.ende.isBefore(heute)
        // Läuft gerade (z. B. mehrtägig) oder kommt noch
        t.vorkommenAm(heute)?.let { return it to true }
        val ab = maxOf(heute, t.beginn)
        val grenze = t.wiederholenBis?.let { minOf(it, ab.plusDays(400)) } ?: ab.plusDays(400)
        var tag = ab
        while (!tag.isAfter(grenze)) {
            t.vorkommenAm(tag)?.takeIf { it.beginn == tag }?.let { return it to true }
            tag = tag.plusDays(1)
        }
        // Serie ist vorbei: das letzte Vorkommen
        var zurueck = minOf(heute.minusDays(1), t.wiederholenBis ?: heute)
        val bis = maxOf(t.beginn, zurueck.minusDays(400))
        while (!zurueck.isBefore(bis)) {
            t.vorkommenAm(zurueck)?.let { return it to false }
            zurueck = zurueck.minusDays(1)
        }
        return if (heute.isAfter(t.beginn)) t to false else null
    }

    /** Markiert alle Stellen in [text], an denen eines der [woerter] steht. */
    fun markieren(text: String, woerter: List<String>): Markiert {
        val n = NormalText(text)
        val stellen = woerter.flatMap { w ->
            generateSequence(n.normal.indexOf(w).takeIf { it >= 0 }) { vorher ->
                n.normal.indexOf(w, vorher + 1).takeIf { it >= 0 }
            }.map { n.original(it, it + w.length) }.toList()
        }
        return Markiert(text, zusammenfassen(stellen))
    }

    private fun zusammenfassen(stellen: List<IntRange>): List<IntRange> {
        val sortiert = stellen.sortedBy { it.first }
        val ergebnis = mutableListOf<IntRange>()
        for (s in sortiert) {
            val letzte = ergebnis.lastOrNull()
            if (letzte != null && s.first <= letzte.last + 1) {
                ergebnis[ergebnis.lastIndex] = letzte.first..maxOf(letzte.last, s.last)
            } else {
                ergebnis += s
            }
        }
        return ergebnis
    }

    /** Lange Notizen auf den Teil um den ersten Fund kürzen, damit man ihn sofort sieht. */
    fun kuerzen(m: Markiert, laenge: Int = 90): Markiert {
        val text = m.text.replace('\n', ' ')
        if (text.length <= laenge) return m.copy(text = text)
        val erster = m.stellen.firstOrNull()?.first ?: 0
        var anfang = (erster - 30).coerceAtLeast(0)
        if (anfang > 0) {
            // Am Wortanfang beginnen
            val leer = text.lastIndexOf(' ', anfang)
            anfang = if (leer >= 0 && erster - leer < 45) leer + 1 else anfang
        }
        val ende = (anfang + laenge).coerceAtMost(text.length)
        val vorne = if (anfang > 0) "…" else ""
        val hinten = if (ende < text.length) "…" else ""
        val versatz = vorne.length - anfang
        val stellen = m.stellen
            .filter { it.first >= anfang && it.last < ende }
            .map { (it.first + versatz)..(it.last + versatz) }
        return Markiert(vorne + text.substring(anfang, ende) + hinten, stellen)
    }
}

/**
 * Vereinfachter Text zum Vergleichen, mit Rückweg zu den Stellen im Original.
 * Klein, ohne Akzente, ä/ae → a, ö/oe → o, ü/ue → u, ß → ss.
 */
class NormalText(val original: String) {
    val normal: String
    /** Für jedes Zeichen in [normal]: Anfang und Ende (ausschließlich) im Original. */
    private val von: IntArray
    private val bis: IntArray

    init {
        val sb = StringBuilder()
        val v = ArrayList<Int>()
        val b = ArrayList<Int>()
        fun an(s: String, a: Int, e: Int) = s.forEach { sb.append(it); v += a; b += e }
        var i = 0
        while (i < original.length) {
            val c = original[i]
            val lc = c.lowercaseChar()
            val naechstes = original.getOrNull(i + 1)?.lowercaseChar()
            when {
                (lc == 'a' || lc == 'o' || lc == 'u') && naechstes == 'e' -> { an(lc.toString(), i, i + 2); i += 2; continue }
                lc == 'ä' -> an("a", i, i + 1)
                lc == 'ö' -> an("o", i, i + 1)
                lc == 'ü' -> an("u", i, i + 1)
                lc == 'ß' -> an("ss", i, i + 1)
                else -> {
                    val ohne = Normalizer.normalize(lc.toString(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
                    an(ohne.ifEmpty { lc.toString() }, i, i + 1)
                }
            }
            i++
        }
        normal = sb.toString()
        von = v.toIntArray()
        bis = b.toIntArray()
    }

    /** Stelle [anfang] bis [ende] (ausschließlich) in [normal] als Zeichenbereich im Original. */
    fun original(anfang: Int, ende: Int): IntRange = von[anfang] until bis[ende - 1]
}
