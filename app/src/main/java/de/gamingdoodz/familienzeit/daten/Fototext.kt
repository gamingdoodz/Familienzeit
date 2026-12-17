package de.gamingdoodz.familienzeit.daten

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Findet Termine in Text, den die Texterkennung aus einem Foto gelesen hat: Terminkarte, Elternbrief, Einladung,
 * gedruckter Schul- oder Müllkalender. Läuft ganz auf dem Handy (getestet in FototextTest).
 *
 * - Zeilen, die nebeneinander stehen (Tabellen: Datum links, Was rechts), werden über ihre Lage zu einer Zeile.
 * - Mehrere Zeilen mit Datum = Liste: jede Zeile ein Termin, mehrere Daten in einer Zeile („Restmüll: 7.1., 21.1.“)
 *   ergeben mehrere Termine mit gleichem Titel. Zeilen ohne Titel nehmen die Überschrift darüber.
 * - Nur ein Datum = einzelner Termin: Titel aus „Was:“, einem typischen Wort (Elternabend, Geburtstag …) oder der
 *   größten Zeile; Ort aus „Ort:“/„Wo:“ oder einer Adresse; Uhrzeit von irgendwo im Text.
 * - Jahr: aus dem Datum, sonst „Schuljahr 2026/27“, sonst ein Jahr im Text, sonst das nächste passende.
 * - Monat als Überschrift („Januar 2027“) gilt für folgende Zeilen mit nur einem Tag („12. Elternabend“).
 * - Typische Lesefehler bei Zahlen (O statt 0, l statt 1) werden ausgebessert.
 */
object Fototext {

    /** Eine erkannte Textzeile mit ihrer Lage im Bild (Pixel). Ohne Lage alle 0. */
    data class Zeile(val text: String, val links: Int = 0, val oben: Int = 0, val rechts: Int = 0, val unten: Int = 0) {
        val hoehe: Int get() = unten - oben
        val mitte: Int get() = (oben + unten) / 2
    }

    data class Fund(
        val titel: String,
        val beginn: LocalDate,
        val ende: LocalDate = beginn,
        val von: LocalTime? = null,
        val bis: LocalTime? = null,
        val ort: String? = null,
        /** Die Zeile, aus der der Termin stammt (zum Nachsehen in der Vorschau). */
        val quelle: String = "",
        /** Titel fehlte und wurde geraten. */
        val ohneTitel: Boolean = false,
    )

    enum class Art { KEINE, EINZELN, LISTE }

    data class Ergebnis(val art: Art, val funde: List<Fund>, val text: String)

    fun lesen(zeilen: List<Zeile>, heute: LocalDate = LocalDate.now()): Ergebnis {
        val reihen = reihen(zeilen.filter { it.text.isNotBlank() })
        val text = reihen.joinToString("\n") { it.text }
        val jahre = Jahre.aus(text)
        val gelesen = reihen.map { r -> r to datenIn(r.text, jahre, heute) }
        val mitDatum = gelesen.count { it.second.isNotEmpty() }
        // Monatsüberschriften + Zeilen mit nur Tag
        val mitTagen = tageUnterMonaten(reihen, jahre, heute)
        return when {
            mitDatum == 0 && mitTagen.isEmpty() -> Ergebnis(Art.KEINE, emptyList(), text)
            mitDatum + mitTagen.size == 1 && mitTagen.isEmpty() -> Ergebnis(Art.EINZELN, listOfNotNull(einzeln(reihen, gelesen)), text)
            else -> Ergebnis(Art.LISTE, liste(gelesen, mitTagen), text)
        }
    }

    /** Bequem für Tests: jede Zeile des Textes ist eine Zeile ohne Lage. */
    fun lesen(text: String, heute: LocalDate = LocalDate.now()): Ergebnis =
        lesen(text.lines().map { Zeile(it) }, heute)

    // ---------------- Zeilen zu Reihen ----------------

    class Reihe(val text: String, val hoehe: Int)

    private fun reihen(zeilen: List<Zeile>): List<Reihe> {
        if (zeilen.all { it.hoehe <= 0 }) return zeilen.map { Reihe(sauber(it.text), 0) }
        val sortiert = zeilen.sortedBy { it.mitte }
        val gruppen = mutableListOf<MutableList<Zeile>>()
        for (z in sortiert) {
            val g = gruppen.lastOrNull()
            val bezug = g?.let { gr -> gr.sumOf { it.mitte } / gr.size }
            val h = g?.let { gr -> maxOf(z.hoehe, gr.maxOf { it.hoehe }) } ?: 0
            if (g != null && bezug != null && kotlin.math.abs(z.mitte - bezug) * 2 < h * 0.8) g += z else gruppen += mutableListOf(z)
        }
        return gruppen.map { g ->
            Reihe(g.sortedBy { it.links }.joinToString("  ") { sauber(it.text) }, g.maxOf { it.hoehe })
        }
    }

    // ---------------- Ausbessern ----------------

    private val ZAHLENWORT = Regex("[0-9OoQDlI|]*[0-9][0-9OoQDlI|.:,\\-–]*|[OoQDlI|]+[0-9][0-9OoQDlI|.:,\\-–]*")

    /** Lesefehler in Zahlen ausbessern, Striche und Leerzeichen vereinheitlichen. */
    fun sauber(s: String): String {
        var t = s.replace(' ', ' ').replace(Regex("[–—‒−]"), "-").replace(Regex("\\s+"), " ").trim()
        t = ZAHLENWORT.replace(t) { m ->
            m.value.map { c ->
                when (c) {
                    'O', 'o', 'Q', 'D' -> '0'
                    'l', 'I', '|' -> '1'
                    else -> c
                }
            }.joinToString("")
        }
        // „12. 01. 2027“ → „12.01.2027“, „19 : 30“ → „19:30“
        t = t.replace(Regex("(\\d{1,2})\\. (\\d{1,2})\\.( (\\d{4}|\\d{2})\\b)?")) { m ->
            m.groupValues[1] + "." + m.groupValues[2] + "." + (m.groupValues[4])
        }
        t = t.replace(Regex("(\\d{1,2}) ?: ?(\\d{2})\\b"), "$1:$2")
        // Handschrift: „Uhr“ wird oft als „lhr“, „Ukr“, „Vhr“, „ubr“, „hr“ gelesen, „um“ als „un“/„wm“
        t = t.replace(Regex("(?<=\\d) ?\\b(?:[uUvVlIyY][hkbHKB]r|[hH]r)\\b"), " Uhr")
        t = t.replace(Regex("\\b(?:un|wm|vm)\\b(?= \\d)"), "um")
        return t
    }

    // ---------------- Jahr ----------------

    private class Jahre(val schuljahr: Int?, val jahr: Int?) {
        fun fuer(monat: Int, tag: Int, heute: LocalDate): Int {
            if (schuljahr != null) return if (monat >= 8) schuljahr else schuljahr + 1
            if (jahr != null) return jahr
            // Nächstes Vorkommen: was mehr als einen Monat zurückliegt, ist wohl nächstes Jahr gemeint
            val d = sicher(heute.year, monat, tag) ?: return heute.year
            return if (d.isBefore(heute.minusDays(31))) heute.year + 1 else heute.year
        }

        companion object {
            fun aus(text: String): Jahre {
                val sj = Regex("\\b(20\\d{2}) ?[/-] ?(20)?(\\d{2})\\b").findAll(text)
                    .firstOrNull { m -> (m.groupValues[3].toInt() - m.groupValues[1].takeLast(2).toInt() + 100) % 100 == 1 }
                    ?.groupValues?.get(1)?.toInt()
                val jahr = Regex("(?<![\\d.])(20[2-4]\\d)(?!\\d)").findAll(text).map { it.value.toInt() }
                    .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                return Jahre(sj, jahr)
            }
        }
    }

    private fun sicher(j: Int, m: Int, t: Int): LocalDate? = try {
        LocalDate.of(j, m, t)
    } catch (_: DateTimeException) {
        null
    }

    // ---------------- Datum ----------------

    private val MONATE = mapOf(
        "januar" to 1, "jänner" to 1, "jan" to 1, "februar" to 2, "feb" to 2, "märz" to 3, "maerz" to 3, "mär" to 3, "mrz" to 3,
        "april" to 4, "apr" to 4, "mai" to 5, "juni" to 6, "jun" to 6, "juli" to 7, "jul" to 7, "august" to 8, "aug" to 8,
        "september" to 9, "sep" to 9, "sept" to 9, "oktober" to 10, "okt" to 10, "november" to 11, "nov" to 11,
        "dezember" to 12, "dez" to 12,
    )
    private val MONAT_RE = MONATE.keys.sortedByDescending { it.length }.joinToString("|")
    private const val WT = "(?:montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonnabend|sonntag|mo|di|mi|do|fr|sa|so)\\.?,?"

    /** Ein gefundenes Datum (oder Zeitraum) mit Lage im Text. */
    private data class Datum(val von: LocalDate, val bis: LocalDate, val start: Int, val ende: Int)

    private val NUM = Regex("(?<![\\d.:])(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4}|\\d{2}(?!\\d))?(?![\\d:])")
    private val NUM_OHNE_PUNKT = Regex("(?<![\\d.:])(\\d{1,2})\\.(\\d{1,2})(?![\\d.:])(?! ?(?:uhr|h)\\b)")
    private val ISO = Regex("(?<!\\d)(20\\d{2})-(\\d{2})-(\\d{2})(?!\\d)")
    private val WORT = Regex("(?<![\\d.])(\\d{1,2})\\.? ?($MONAT_RE)\\.?(?: ?(\\d{4}))?(?![a-zäöü])", RegexOption.IGNORE_CASE)
    private val BEREICH_NUM = Regex("(?<![\\d.])(\\d{1,2})\\.(?:(\\d{1,2})\\.(\\d{4}|\\d{2})?)? ?(?:-|bis) ?(?:$WT )?(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4}|\\d{2}(?!\\d))?", RegexOption.IGNORE_CASE)
    private val BEREICH_WORT = Regex("(?<![\\d.])(\\d{1,2})\\.(?: ?($MONAT_RE)\\.?)?(?: ?(\\d{4}))? ?(?:-|bis) ?(?:$WT )?(\\d{1,2})\\.? ?($MONAT_RE)\\.?(?: ?(\\d{4}))?(?![a-zäöü])", RegexOption.IGNORE_CASE)

    private fun jahrAus(s: String?, monat: Int, tag: Int, jahre: Jahre, heute: LocalDate): Int = when {
        s.isNullOrEmpty() -> jahre.fuer(monat, tag, heute)
        s.length == 2 -> 2000 + s.toInt()
        else -> s.toInt()
    }

    private fun datenIn(text: String, jahre: Jahre, heute: LocalDate): List<Datum> {
        val funde = mutableListOf<Datum>()
        val belegt = BooleanArray(text.length + 1)
        fun frei(r: IntRange) = r.none { belegt[it] }
        fun nimm(d: Datum?) {
            if (d == null || d.bis.isBefore(d.von) || ChronoUnit.DAYS.between(d.von, d.bis) > 120) return
            if (!frei(d.start until d.ende)) return
            for (i in d.start until d.ende) belegt[i] = true
            funde += d
        }
        for (m in BEREICH_NUM.findAll(text)) {
            val g = m.groupValues
            val m2 = g[5].toInt()
            val j2 = jahrAus(g[6], m2, g[4].toInt(), jahre, heute)
            val bis = sicher(j2, m2, g[4].toInt()) ?: continue
            val m1 = g[2].ifEmpty { g[5] }.toInt()
            val j1 = if (g[3].isNotEmpty()) jahrAus(g[3], m1, g[1].toInt(), jahre, heute) else if (m1 > m2) j2 - 1 else j2
            nimm(sicher(j1, m1, g[1].toInt())?.let { Datum(it, bis, m.range.first, m.range.last + 1) })
        }
        for (m in BEREICH_WORT.findAll(text)) {
            val g = m.groupValues
            val m2 = MONATE[g[5].lowercase()] ?: continue
            val j2 = jahrAus(g[6], m2, g[4].toInt(), jahre, heute)
            val bis = sicher(j2, m2, g[4].toInt()) ?: continue
            val m1 = if (g[2].isEmpty()) m2 else MONATE[g[2].lowercase()] ?: continue
            val j1 = if (g[3].isNotEmpty()) g[3].toInt() else if (m1 > m2) j2 - 1 else j2
            nimm(sicher(j1, m1, g[1].toInt())?.let { Datum(it, bis, m.range.first, m.range.last + 1) })
        }
        for (m in ISO.findAll(text)) {
            val g = m.groupValues
            nimm(sicher(g[1].toInt(), g[2].toInt(), g[3].toInt())?.let { Datum(it, it, m.range.first, m.range.last + 1) })
        }
        for (m in NUM.findAll(text)) {
            val g = m.groupValues
            val mo = g[2].toInt()
            val d = sicher(jahrAus(g[3], mo, g[1].toInt(), jahre, heute), mo, g[1].toInt())
            nimm(d?.let { Datum(it, it, m.range.first, m.range.last + 1) })
        }
        for (m in WORT.findAll(text)) {
            val g = m.groupValues
            val mo = MONATE[g[2].lowercase()] ?: continue
            val d = sicher(jahrAus(g[3], mo, g[1].toInt(), jahre, heute), mo, g[1].toInt())
            nimm(d?.let { Datum(it, it, m.range.first, m.range.last + 1) })
        }
        // „12.01“ ohne Schlusspunkt: nur, wenn es keine Uhrzeit sein kann (Monat ≤ 12 und nicht nach „um“/„ab“)
        for (m in NUM_OHNE_PUNKT.findAll(text)) {
            val vorher = text.substring(0, m.range.first).trimEnd().lowercase()
            if (vorher.endsWith("um") || vorher.endsWith("ab") || vorher.endsWith("von") || vorher.endsWith("bis") || vorher.endsWith("-")) continue
            val nachher = text.substring(m.range.last + 1).trimStart()
            if (nachher.startsWith("-") && Regex("^- ?\\d{1,2}[.:]\\d{2}").containsMatchIn(nachher)) continue
            val g = m.groupValues
            val mo = g[2].toInt()
            if (mo !in 1..12) continue
            nimm(sicher(jahrAus(null, mo, g[1].toInt(), jahre, heute), mo, g[1].toInt())?.let { Datum(it, it, m.range.first, m.range.last + 1) })
        }
        return funde.sortedBy { it.start }
    }

    // ---------------- Uhrzeit ----------------

    private data class Zeit(val von: LocalTime, val bis: LocalTime?, val start: Int, val ende: Int)

    private const val UHR = "(\\d{1,2})(?:[:.](\\d{2}))?"
    private val ZEIT_BEREICH = Regex("(?<![\\d.:])(?:von )?$UHR ?(?:uhr|h)? ?(?:-|bis) ?$UHR ?(?:uhr|h)?(?![\\d.])", RegexOption.IGNORE_CASE)
    private val ZEIT_EINZELN = Regex("(?<![\\d.:])(?:(um|ab|gegen|beginn:?|start:?) )?(\\d{1,2})(?:[:.](\\d{2}))? ?(uhr|h\\b)?(?![\\d.]\\d)", RegexOption.IGNORE_CASE)

    private fun uhr(h: String, m: String): LocalTime? {
        val hh = h.toIntOrNull() ?: return null
        val mm = m.ifEmpty { "0" }.toIntOrNull() ?: return null
        return if (hh in 0..24 && mm in 0..59) LocalTime.of(hh % 24, mm) else null
    }

    private fun zeitenIn(text: String, belegt: List<IntRange>): List<Zeit> {
        val funde = mutableListOf<Zeit>()
        fun frei(a: Int, b: Int) = belegt.none { it.first < b && a <= it.last } && funde.none { it.start < b && a < it.ende }
        for (m in ZEIT_BEREICH.findAll(text)) {
            val g = m.groupValues
            val sicher = g[2].isNotEmpty() || g[4].isNotEmpty() || m.value.contains(Regex("uhr|h\\b", RegexOption.IGNORE_CASE))
            if (!sicher) continue
            val a = uhr(g[1], g[2]) ?: continue
            val b = uhr(g[3], g[4]) ?: continue
            if (!b.isAfter(a) || !frei(m.range.first, m.range.last + 1)) continue
            funde += Zeit(a, b, m.range.first, m.range.last + 1)
        }
        for (m in ZEIT_EINZELN.findAll(text)) {
            val g = m.groupValues
            val sicher = g[3].isNotEmpty() && g[2].length <= 2 || g[4].isNotEmpty()
            if (!sicher) continue
            // „19.30“ ohne „Uhr“ nur mit Doppelpunkt oder nach „um“/„ab“
            if (g[4].isEmpty() && m.value.contains('.') && g[1].isEmpty()) continue
            val a = uhr(g[2], g[3]) ?: continue
            if (!frei(m.range.first, m.range.last + 1)) continue
            funde += Zeit(a, null, m.range.first, m.range.last + 1)
        }
        return funde.sortedBy { it.start }
    }

    // ---------------- Titel ----------------

    private val WT_ALLEIN = Regex("(?<![a-zäöüß])$WT(?![a-zäöüß])", RegexOption.IGNORE_CASE)
    private val FUELLWORT = Regex("^(?:am|den|um|ab|von|bis|vom|und|bzw|ca|uhr|hr|h|termin|datum|zeit|wann|beginn|start|kw ?\\d*)\\.?$", RegexOption.IGNORE_CASE)

    /** Datum, Uhrzeit, Wochentage und Füllwörter aus einem Textstück entfernen. */
    private fun titelAus(text: String, weg: List<IntRange>): String {
        val sb = StringBuilder()
        text.forEachIndexed { i, c -> sb.append(if (weg.any { i in it }) ' ' else c) }
        var t = WT_ALLEIN.replace(sb.toString(), " ")
        // Füllwörter nur am Rand („am“, „um“, „Uhr“), in der Mitte bleiben sie („nach den Ferien“)
        val woerter = t.split(' ').filter { it.isNotBlank() }.toMutableList()
        fun fuell(w: String) = w.trim(',', ':', ';', '-', '.').isEmpty() || FUELLWORT.matches(w.trim(',', ':', ';')) || '?' in w
        while (woerter.isNotEmpty() && fuell(woerter.first())) woerter.removeAt(0)
        while (woerter.isNotEmpty() && fuell(woerter.last())) woerter.removeAt(woerter.lastIndex)
        t = woerter.joinToString(" ")
        return t.trim(' ', ',', ':', ';', '-', '|', '•', '·', '/', '*', '(', ')', '.').replace(Regex("\\s+"), " ")
            .replace(Regex("^(?:[-:,|•·] ?)+"), "").trim()
    }

    private val TITELWOERTER = listOf(
        "elternabend", "elternsprechtag", "elterngespräch", "geburtstag", "feier", "fest", "party", "ausflug", "aufführung",
        "konzert", "theater", "fotograf", "schulfoto", "wandertag", "projekttag", "sportfest", "bundesjugendspiele",
        "laternenumzug", "martinsumzug", "nikolaus", "weihnacht", "sommerfest", "flohmarkt", "untersuchung", "impfung",
        "zahnarzt", "kinderarzt", "praxis", "arzt", "training", "turnier", "spiel", "probe", "kurs", "schwimmen",
        "einschulung", "zeugnis", "ferien", "hochzeit", "taufe", "kommunion", "konfirmation", "termin bei", "treffen",
        "versammlung", "sitzung", "infoabend", "tag der offenen tür", "abholung", "restmüll", "biotonne", "gelber sack",
        "papier", "sperrmüll",
    )
    private val NICHT_TITEL = Regex(
        "^(liebe|lieber|hallo|sehr geehrte|mit freundlichen|viele grüße|herzliche grüße|bitte|tel|telefon|fax|e-?mail|www\\.|http|seite \\d)",
        RegexOption.IGNORE_CASE,
    )
    private val ORT_LABEL = Regex("^(?:ort|wo|treffpunkt|adresse|veranstaltungsort|in der|im)\\s*:?\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val WAS_LABEL = Regex("^(?:was|anlass|betreff|thema|veranstaltung|betr\\.)\\s*:\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val ADRESSE = Regex("[A-ZÄÖÜ][a-zäöüß]+(?:straße|str\\.|weg|platz|allee|gasse|ring|damm)\\s*\\d+[a-z]?", RegexOption.IGNORE_CASE)

    private fun einzeln(reihen: List<Reihe>, gelesen: List<Pair<Reihe, List<Datum>>>): Fund? {
        val (datumsReihe, daten) = gelesen.first { it.second.isNotEmpty() }
        val d = daten.first()
        val dRange = d.start until d.ende
        // Uhrzeit: zuerst in der Datumszeile, sonst irgendwo
        val zeit = zeitenIn(datumsReihe.text, listOf(dRange)).firstOrNull()
            ?: reihen.asSequence().filter { it !== datumsReihe }.mapNotNull { r -> zeitenIn(r.text, datenIn(r.text, Jahre(null, null), d.von).map { it.start until it.ende }).firstOrNull() }.firstOrNull()

        val ort = reihen.firstNotNullOfOrNull { r -> ORT_LABEL.find(r.text)?.groupValues?.get(1)?.takeIf { r.text.contains(':') || r.text.lowercase().startsWith("in ") || r.text.lowercase().startsWith("im ") } }
            ?: reihen.firstNotNullOfOrNull { r -> ADRESSE.find(r.text)?.let { r.text } }

        val rest = titelAus(datumsReihe.text, listOfNotNull(dRange, zeit?.let { z -> z.start until z.ende }.takeIf { zeitenIn(datumsReihe.text, listOf(dRange)).isNotEmpty() }))
        val titel = reihen.firstNotNullOfOrNull { r -> WAS_LABEL.find(r.text)?.groupValues?.get(1)?.trim() }
            ?: kandidat(reihen.filter { it !== datumsReihe && !it.text.contains(':') || WAS_LABEL.containsMatchIn(it.text) }, ort)
            ?: rest.takeIf { it.length >= 3 }
        return Fund(
            titel = (titel ?: "Termin").take(120),
            beginn = d.von,
            ende = d.bis,
            von = if (d.bis.isAfter(d.von)) null else zeit?.von,
            bis = if (d.bis.isAfter(d.von)) null else zeit?.bis,
            ort = ort?.take(200),
            quelle = datumsReihe.text,
            ohneTitel = titel == null,
        )
    }

    /** Beste Titelzeile: typisches Wort, sonst die größte Zeile, die nach Text aussieht. */
    private fun kandidat(reihen: List<Reihe>, ort: String?): String? {
        val passend = reihen.filter { r ->
            val t = r.text.trim()
            t.length in 3..80 && t.count { it.isLetter() } >= 3 && !NICHT_TITEL.containsMatchIn(t) && t != ort && !ADRESSE.containsMatchIn(t) &&
                !Regex("^\\d{5}\\b").containsMatchIn(t)
        }
        val mitWort = passend.firstOrNull { r -> TITELWOERTER.any { r.text.lowercase().contains(it) } }
        if (mitWort != null) return mitWort.text.trim().trimEnd('!', '.', ':')
        val groesste = passend.maxByOrNull { it.hoehe }?.takeIf { it.hoehe > 0 } ?: passend.firstOrNull()
        return groesste?.text?.trim()?.trimEnd('!', '.', ':')
    }

    // ---------------- Liste ----------------

    private class TagZeile(val index: Int, val tag: LocalDate, val titel: String, val zeit: Zeit?, val text: String)

    private val MONATS_UEBERSCHRIFT = Regex("^($MONAT_RE)\\.?(?: (\\d{4}))?$", RegexOption.IGNORE_CASE)
    private val NUR_TAG = Regex("^(?:$WT )?(\\d{1,2})\\.?(?: $WT)?(?= |$)", RegexOption.IGNORE_CASE)

    /** Monat als Überschrift, darunter Zeilen wie „12. Elternabend“ oder „Di 7 Biotonne“. */
    private fun tageUnterMonaten(reihen: List<Reihe>, jahre: Jahre, heute: LocalDate): List<TagZeile> {
        val ergebnis = mutableListOf<TagZeile>()
        var monat: Int? = null
        var jahr: Int? = null
        reihen.forEachIndexed { i, r ->
            val t = r.text.trim()
            val ue = MONATS_UEBERSCHRIFT.find(t)
            if (ue != null) {
                monat = MONATE[ue.groupValues[1].lowercase()]
                jahr = ue.groupValues[2].toIntOrNull()
                return@forEachIndexed
            }
            val mo = monat ?: return@forEachIndexed
            if (datenIn(t, jahre, heute).isNotEmpty()) return@forEachIndexed
            val m = NUR_TAG.find(t) ?: return@forEachIndexed
            val tagNr = m.groupValues[1].toInt()
            // Uhrzeit wie „19 Uhr“ ist kein Tag
            if (Regex("^\\d{1,2} ?(uhr|h)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t.substring(m.range.first).trimStart().replace(Regex("^$WT ", RegexOption.IGNORE_CASE), ""))) return@forEachIndexed
            val tag = sicher(jahr ?: jahre.fuer(mo, tagNr, heute), mo, tagNr) ?: return@forEachIndexed
            val weg = m.range.first..m.range.last
            val zeit = zeitenIn(t, listOf(weg)).firstOrNull()
            val titel = titelAus(t, listOfNotNull(weg, zeit?.let { it.start until it.ende }))
            if (titel.isNotEmpty()) ergebnis += TagZeile(i, tag, titel, zeit, t)
        }
        return ergebnis
    }

    private fun liste(gelesen: List<Pair<Reihe, List<Datum>>>, mitTagen: List<TagZeile>): List<Fund> {
        val funde = mutableListOf<Pair<Int, Fund>>()
        var ueberschrift: String? = null
        var ueberschriftZeile = -1
        gelesen.forEachIndexed { i, (r, daten) ->
            val t = r.text
            if (daten.isEmpty()) {
                val tz = mitTagen.firstOrNull { it.index == i }
                if (tz != null) {
                    funde += i to Fund(tz.titel, tz.tag, tz.tag, tz.zeit?.von, tz.zeit?.bis, quelle = tz.text)
                } else {
                    val k = titelAus(t, emptyList())
                    if (k.length in 3..60 && k.count { it.isLetter() } >= 3 && !NICHT_TITEL.containsMatchIn(k) && MONATS_UEBERSCHRIFT.find(t.trim()) == null) {
                        ueberschrift = k
                        ueberschriftZeile = i
                    }
                }
                return@forEachIndexed
            }
            val zeiten = zeitenIn(t, daten.map { it.start until it.ende })
            val weg = daten.map { it.start until it.ende } + zeiten.map { it.start until it.ende }
            var titel = titelAus(t, weg)
            var ohne = false
            if (titel.length < 2) {
                // Titel steht direkt darüber („Restmüll:“), sonst vielleicht in der nächsten Zeile ohne Datum
                val darueber = ueberschrift?.takeIf { ueberschriftZeile == i - 1 && (gelesen[i - 1].first.text.trimEnd().endsWith(":") || gelesen.getOrNull(i + 1)?.second?.isNotEmpty() != false) }
                val naechste = gelesen.getOrNull(i + 1)?.takeIf { it.second.isEmpty() && mitTagen.none { tz -> tz.index == i + 1 } }?.first?.text
                titel = darueber ?: naechste?.let { titelAus(it, emptyList()) }?.takeIf { it.length >= 3 && zeitenIn(it, emptyList()).isEmpty() }
                    ?: ueberschrift ?: "Termin".also { ohne = true }
            }
            val zeit = zeiten.firstOrNull()
            for (d in daten) {
                val mehrtaegig = d.bis.isAfter(d.von)
                funde += i to Fund(
                    titel = titel.take(120),
                    beginn = d.von,
                    ende = d.bis,
                    von = if (mehrtaegig) null else zeit?.von,
                    bis = if (mehrtaegig) null else zeit?.bis,
                    quelle = t,
                    ohneTitel = ohne,
                )
            }
        }
        val gesehen = HashSet<String>()
        return funde.sortedWith(compareBy({ it.second.beginn }, { it.second.von }, { it.first })).map { it.second }
            .filter { gesehen.add(it.titel.lowercase() + it.beginn + it.von) }
    }
}
