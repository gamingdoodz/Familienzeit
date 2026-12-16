package de.gamingdoodz.familienzeit.daten

/**
 * Eine Liste aus einer anderen App, als Text geteilt oder kopiert (Bring!, Google Notizen, Cozi, FamilyWall,
 * WhatsApp-Nachricht …), in einzelne Einträge zerlegen. Ohne Oberfläche, getestet in TextlisteTest.
 *
 * Erkennt Aufzählungszeichen, Kästchen und Nummern, lässt Abgehaktes, Überschriften, Links und
 * Werbezeilen („Gesendet mit …“) weg. Eine einzelne Zeile mit Kommas wird an den Kommas geteilt.
 */
object Textliste {
    data class Ergebnis(
        /** Offene Einträge in der Reihenfolge des Textes, ohne Doppelte. */
        val eintraege: List<String>,
        /** So viele waren schon abgehakt und bleiben weg. */
        val abgehakt: Int,
        /** Überschrift der Liste, falls eine erkannt wurde (z. B. „Einkauf“). */
        val titel: String?,
    )

    private const val LAENGE = 120

    private val ERLEDIGT = Regex("^(?:[-*+•]\\s*)?(?:\\[[xX✓✔]\\]|\\([xX✓✔]\\)|[☑☒✅✔✓✗✘])\\s*")
    private val OFFEN = Regex("^(?:[-*+•]\\s*)?(?:\\[\\s?\\]|\\(\\s?\\)|[☐□▢○◯⬜◻◽])\\s*")
    private val PUNKT = Regex("^(?:[-*+•·‣▪◦●■–—>]|\\d{1,3}[.)](?=\\s)|[a-zA-Z][.)](?=\\s))\\s*")
    private val DURCHGESTRICHEN = Regex("^~~.+~~$")
    private val LINK = Regex("^(?:https?://|www\\.)\\S+$", RegexOption.IGNORE_CASE)
    private val TRENNER = Regex("^[-=_*~.·•]{3,}$")
    private val WERBUNG = Regex(
        "^(?:gesendet|geteilt|erstellt|sent|shared|created)\\s+(?:mit|von|über|via|from|with)\\b.*" +
            "|.*\\b(?:lade|hol)\\s+dir\\b.*|.*\\bdownload\\b.*app.*|^(?:meine|unsere|my|our)\\s+liste\\b.*:?$",
        RegexOption.IGNORE_CASE,
    )
    private val TITELWORT = Regex(
        "\\b(?:liste|einkauf\\w*|einkaufszettel|shopping|list|aufgaben|to-?dos?|todo|putzplan)\\b",
        RegexOption.IGNORE_CASE,
    )
    /** Nur Zeichen ohne Buchstaben oder Ziffern (Emoji, Striche …). */
    private val LEER = Regex("^[^\\p{L}\\p{N}]*$")

    fun lesen(text: String): Ergebnis {
        val zeilen = text.replace("\r\n", "\n").replace('\r', '\n').replace(' ', '\n')
            .split('\n').map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }

        var titel: String? = null
        var abgehakt = 0
        val roh = mutableListOf<String>()
        zeilen.forEachIndexed { i, z0 ->
            var z = z0
            when {
                LINK.matches(z) || TRENNER.matches(z) || LEER.matches(z) -> return@forEachIndexed
                WERBUNG.matches(z) -> return@forEachIndexed
                DURCHGESTRICHEN.matches(z) -> { abgehakt++; return@forEachIndexed }
                ERLEDIGT.containsMatchIn(z) -> { abgehakt++; return@forEachIndexed }
            }
            // Überschrift: endet mit Doppelpunkt, oder erste Zeile mit Listenwort ohne Aufzählungszeichen
            val ohneZeichen = OFFEN.replaceFirst(z, "")
            val hatteZeichen = ohneZeichen != z || PUNKT.containsMatchIn(z)
            if (!hatteZeichen && z.endsWith(":") && z.length <= 60) {
                if (titel == null) titel = z.trimEnd(':').trim().trim('*', '_', '"', '„', '“', '\'').ifBlank { null }
                return@forEachIndexed
            }
            if (i == 0 && zeilen.size > 1 && !hatteZeichen && TITELWORT.containsMatchIn(z) && z.split(' ').size <= 5) {
                titel = z.trim('*', '_', '"', '„', '“', '\'', '#', ' ').ifBlank { null }
                return@forEachIndexed
            }
            z = PUNKT.replaceFirst(ohneZeichen, "").trim()
            // Markdown-Fett und Anführungen außen
            z = z.trim('*', '_').trim()
            if (z.isEmpty() || LEER.matches(z)) return@forEachIndexed
            roh += z
        }

        // Eine einzelne Zeile wie "Milch, Brot, Eier" sind drei Einträge
        val teile = if (roh.size == 1 && roh[0].contains(',')) roh[0].split(',', ';').map { it.trim() }.filter { it.isNotEmpty() } else roh

        val gesehen = HashSet<String>()
        val eintraege = teile.map { it.take(LAENGE).trim() }.filter { it.isNotEmpty() && gesehen.add(schluessel(it)) }
        return Ergebnis(eintraege, abgehakt, titel)
    }

    /** Zum Vergleichen: klein, ohne Leerzeichen und Satzzeichen. */
    fun schluessel(t: String): String = t.lowercase().filter { it.isLetterOrDigit() }

    private val KLAMMER_MENGE = Regex("^(.+?)\\s*\\(([^()]{1,24})\\)$")
    private val STRICH_MENGE = Regex("^(.+?)\\s+[–—-]\\s+(\\d[^–—-]{0,20})$")

    /**
     * Ein Eintrag für die Einkaufsliste: Titel und Menge. Kennt zusätzlich zu [Einkauf.zerlegen]
     * Mengen in Klammern („Milch (2 l)“, so teilen es viele Einkaufs-Apps) und nach Strich („Eier – 10“).
     */
    fun artikel(eintrag: String): Pair<String, String> {
        KLAMMER_MENGE.matchEntire(eintrag)?.let { m ->
            val menge = m.groupValues[2].trim()
            if (menge.any { it.isDigit() }) return Einkauf.zerlegen(m.groupValues[1]).first to menge
        }
        STRICH_MENGE.matchEntire(eintrag)?.let { m -> return Einkauf.zerlegen(m.groupValues[1]).first to m.groupValues[2].trim() }
        return Einkauf.zerlegen(eintrag)
    }

    /** Sieht der Text nach einer Kalenderdatei aus? */
    fun istKalender(text: String): Boolean = text.contains("BEGIN:VCALENDAR", ignoreCase = true)
}
