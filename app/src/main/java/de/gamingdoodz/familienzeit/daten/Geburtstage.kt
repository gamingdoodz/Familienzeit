package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.MonthDay

/**
 * Geburtstage, die als normale Termine im Kalender stehen (z. B. aus Google, Samsung oder einer ICS-Datei übernommen):
 * „Geburtstag von Nora“, „Nora Geburtstag 1992“, „🎂 Markus Herbst“, „Opa wird 80“.
 *
 * - [erkennen] findet Name und, wenn bekannt, Geburtsjahr.
 * - [dekorieren] macht daraus für die Anzeige „Nora wird 34“ mit Torte, Alter, Countdown und Grußkarte.
 * - [ordnen] macht beim Übernehmen und bei schon vorhandenen Terminen einen sauberen jährlichen Termin
 *   „Geburtstag Nora“ daraus (Geburtsjahr steht dann in der Notiz als „Geboren 1992“).
 *
 * Der Beginn einer Reihe ist nur dann sicher das Geburtsjahr, wenn er vor [KALENDER_AB] liegt: Danach kann er auch
 * das Jahr sein, in dem jemand den Geburtstag eingetragen hat. Dann lieber kein Alter als ein falsches.
 */
object Geburtstage {
    data class Treffer(val name: String, val jahr: Int?)

    private const val WORT = "(?:geburtstag|geb|bday|b-day|birthday|geburtstagskind)"
    private val STICHWORT = Regex("(?iu)(?<![\\p{L}])$WORT(?![\\p{L}])\\.?|🎂|🎉|🎁|🎈")
    /** Eins davon steckt in jedem Titel, den [STICHWORT] oder [WIRD] findet. */
    private val HINWEISE = listOf("geb", "day", "wird", "🎂", "🎉", "🎁", "🎈")
    private val WIRD = Regex("(?iu)\\bwird\\s+(\\d{1,3})\\b\\.?")
    /** Dann ist es eher eine Feier oder eine Erinnerung als der Geburtstag selbst. */
    private val KEIN = Regex(
        "(?iu)\\b(feier\\w*|party|fest|bei|beim|im|in|geschenk\\w*|kaufen|besorgen|karte|einladung|essen|grillen|brunch|" +
            "planen|vorbereiten|backen|kuchen|anrufen|gratulieren|schicken|abholen|ausflug|kino|kita|schule)\\b",
    )
    private val JAHR = Regex("(?<!\\d)(19\\d\\d|20\\d\\d)(?!\\d)")
    /** In der Notiz zählt ein Jahr nur mit Hinweis davor („Geboren 1992“, „Jg. 1992“, „* 1992“, „Geburtstag 1992“). */
    private val NOTIZ_JAHR = Regex(
        "(?iu)(?:geboren|geb\\.?|jahrgang|jg\\.?|\\*|geburtstag|geburtsjahr|born|birthday)\\s*:?\\s*(?:am\\s*)?(?:\\d{1,2}\\.\\s*\\d{1,2}\\.\\s*)?(19\\d\\d|20\\d\\d)(?!\\d)",
    )
    /** Kalender mit eigenem Feld fürs Geburtsjahr (z. B. aCalendar) schreiben nur das Jahr in die erste Zeile der Notiz. */
    private val NUR_JAHR = Regex("^\\s*(19\\d\\d|20\\d\\d)[ \\t]*(?:\\r?\\n|$)")
    /** Zweistelliges Jahr, nur mit Hinweis davor: „Jg. 46“, „Jahrgang 46“, „geb. 12.1.46“, „*46“, „'46“. Kein Tag („geb. 12. Januar“). */
    private val KURZES_JAHR = Regex(
        "(?iu)(?:(?<!\\p{L})(?:jahrgang|jg|geboren|geb|born)(?!\\p{L})\\.?|\\*|(?<![\\p{L}\\d])(?=['’]))\\s*:?\\s*(?:am\\s*)?(?:\\d{1,2}\\.\\s*\\d{1,2}\\.\\s*)?['’]?" +
            "(\\d{2})(?!\\d|[.:]\\d|\\s*uhr|\\.?\\s*(?:jan|feb|mär|mar|apr|mai|jun|jul|aug|sep|okt|nov|dez))",
    )
    /** Hinweis aufs Jahr, gehört nicht zum Namen („Nora Jg. 1992“). */
    private val JAHRGANG = Regex("(?iu)(?<!\\p{L})(?:jahrgang|jg|geboren|born)(?!\\p{L})\\.?")
    /** Erste Zeile der Notiz, wie die App sie schreibt. */
    private val JAHR_ZEILE = Regex("^(Geboren|Geburtsjahr) (\\d{4})(?:\\n|$)")
    /** Ab hier gab es Handy-Kalender. Eine Reihe, die später beginnt, sagt nichts über das Geburtsjahr. */
    private const val KALENDER_AB = 2005
    /**
     * Manche Kalender kennen keine Jahre vor 1970 und lassen solche Geburtstage 1970 beginnen, andere nehmen es, wenn das
     * Jahr fehlt (am 29. Februar das Schaltjahr 1972). Der Beginn allein sagt dann nichts über das Geburtsjahr.
     */
    private const val PLATZHALTER = 1970

    private fun platzhalter(beginn: LocalDate): Boolean =
        beginn.year == PLATZHALTER || (beginn.year == PLATZHALTER + 2 && beginn.monthValue == 2 && beginn.dayOfMonth == 29)

    /** Geburtsjahr aus dem Beginn einer jährlichen Reihe, oder null, wenn er nicht sicher das Geburtsjahr ist. */
    private fun jahrAusBeginn(t: Termin): Int? =
        t.beginn.year.takeIf { t.wiederholung == Wiederholung.JAEHRLICH && it in 1900 until KALENDER_AB && !platzhalter(t.beginn) }
    private val GRUSS = Regex("(?iu)\\bherzliche\\w*\\s+gl(?:ü|ue)ckw(?:u|ü|ue)nsch\\w*")
    private val FUELL = Regex("(?iu)\\b(vom|hat|heute|alles\\s+gute|zum|die|des|happy|of)\\b")
    /** „von“ und „der“ fallen am Anfang weg („Geburtstag von Nora“), mitten im Namen gehören sie dazu („Nora von der Berg“). */
    private val FUELL_VORN = Regex("(?iu)^((von|der)\\s+)+")

    /** Name und Geburtsjahr, wenn der Termin ein Geburtstag ist, sonst null. Nur ganztägige eintägige Termine. */
    fun erkennen(t: Termin, tag: LocalDate = t.beginn): Treffer? {
        if (t.geburtstagVon != null || !t.ganztaegig || t.mehrtaegig) return null
        return erkennen(t.titel, t.notiz, tag)
    }

    fun erkennen(titel: String, notiz: String?, tag: LocalDate): Treffer? {
        // Die meisten Titel scheiden hier schon aus, ohne die langsamen Suchmuster (läuft über alle Termine)
        if (HINWEISE.none { titel.contains(it, ignoreCase = true) }) return null
        val stichwort = STICHWORT.containsMatchIn(titel)
        val wird = WIRD.find(titel)
        if (!stichwort && wird == null) return null
        if (KEIN.containsMatchIn(titel)) return null
        val name = titel
            .replace(KURZES_JAHR, " ")
            .replace(STICHWORT, " ")
            .replace(WIRD, " ")
            .replace(JAHR, " ")
            .replace(JAHRGANG, " ")
            .replace(Regex("\\(\\s*\\d{0,3}\\s*\\)"), " ")
            .replace(Regex("(?<!\\p{L})\\d{1,3}\\.(?!\\d)"), " ")
            .replace(FUELL, " ")
            .replace(Regex("[’']s(?!\\p{L})"), " ")
            .replace(Regex("(?<!\\p{L})['’]|['’](?!\\p{L})|[^\\p{L}\\p{M}\\s.\\-'’]"), " ")
            .replace(Regex("(?<=\\s|^)[.\\-]+|[.\\-]+(?=\\s|$)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            // „Herzlichen Glückwunsch Nora“; steht nur der Gruß da, bleibt er, damit der Eintrag zu finden ist
            .let { n -> n.replace(GRUSS, " ").trim().replace(Regex("\\s+"), " ").ifEmpty { n } }
            .replace(FUELL_VORN, "")
        if (name.isEmpty() || name.length > 40 || name.split(" ").size > 4) return null
        if (!name.any { it.isLetter() }) return null
        val jahr = JAHR.find(titel)?.value?.toInt()
            ?: wird?.groupValues?.get(1)?.toIntOrNull()?.let { tag.year - it }
            ?: kurzesJahr(titel, tag)
            ?: jahrIn(notiz)
            ?: notiz?.let { kurzesJahr(it, tag) }
        return Treffer(name, jahr?.takeIf { it in 1900..tag.year })
    }

    /** „Jg. 46“ ist 1946, „Jg. 15“ ist 2015: das letzte Jahr mit dieser Endung bis [tag]. */
    private fun kurzesJahr(text: String, tag: LocalDate): Int? =
        KURZES_JAHR.find(text)?.groupValues?.get(1)?.toInt()?.let { tag.year - Math.floorMod(tag.year - it, 100) }

    /**
     * Jährlicher Geburtstag: Eine Änderung gilt für alle Jahre ab dem Beginn der Serie, nicht erst ab dem angetippten.
     * Geteilte Serien („diesen und alle folgenden“) würden hier auch nicht halten, [ordnen] macht jede wieder unbegrenzt.
     * Anders als [erkennen] auch mit Uhrzeit. [t] ist der gespeicherte Termin.
     */
    fun alleJahre(t: Termin): Boolean =
        t.wiederholung == Wiederholung.JAEHRLICH && !t.mehrtaegig && t.geburtstagVon == null &&
            erkennen(t.titel, t.notiz, t.beginn) != null

    /**
     * Ganze Geburtstagsreihe geändert: Das Geburtsjahr in der Notiz folgt dem neuen Beginn, wenn es vorher dazu passte
     * oder jetzt danach läge. Ausgelassene Jahre bleiben auch an einem anderen Tag ausgelassen.
     */
    fun reiheGeaendert(vorher: Termin, neu: Termin): Termin {
        if (vorher.beginn == neu.beginn) return neu
        val stelle = neu.notiz?.let { NOTIZ_JAHR.find(it)?.groups?.get(1) }
        val jahr = stelle?.value?.toInt()
        val unveraendert = jahr != null && jahr == vorher.notiz?.let { NOTIZ_JAHR.find(it)?.groupValues?.get(1)?.toInt() }
        val folgt = unveraendert && neu.beginn.year != vorher.beginn.year && (jahr == vorher.beginn.year || jahr!! > neu.beginn.year)
        return neu.copy(
            notiz = if (folgt) neu.notiz!!.replaceRange(stelle!!.range, neu.beginn.year.toString()) else neu.notiz,
            ausgelassen = neu.ausgelassen.map { neu.beginn.withYear(it.year) }.toSet(),
        )
    }

    /** Titel für die Anzeige: „Nora wird 34“ (mit Geburtsjahr) oder „Nora hat Geburtstag“. */
    fun anzeige(name: String, alter: Int?): String = if (alter != null && alter > 0) "$name wird $alter" else "$name hat Geburtstag"

    /** Vorkommen [v] eines erkannten Geburtstags für die Anzeige (Torte, Alter, Name); sonst unverändert. */
    fun dekorieren(v: Termin): Termin {
        if (v.geburtstagName != null) return v
        val g = erkennen(v) ?: return v
        val alter = g.jahr?.let { v.beginn.year - it }?.takeIf { it > 0 }
        return v.copy(titel = anzeige(g.name, alter), geburtstagName = g.name, alter = alter)
    }

    /**
     * Alle Geburtstage, jeder einmal mit seinem nächsten Tag ab [heute] (heute eingeschlossen), der nächste zuerst:
     * Personen der Familie und als Geburtstag erkannte Termine. Ein einmalig eingetragener Geburtstag kommt auch
     * im nächsten Jahr wieder vor, eine beendete Reihe nicht. Titel, Name und Alter sind schon für die Anzeige.
     */
    fun alle(daten: Kalenderdaten, heute: LocalDate): List<Termin> {
        val ergebnis = mutableListOf<Termin>()
        val personenTage = mutableSetOf<Pair<String, MonthDay>>()
        for (p in daten.personen) {
            val tag = p.naechsterGeburtstag(heute) ?: continue
            ergebnis += daten.geburtstageAm(tag).firstOrNull { it.geburtstagVon == p.id } ?: continue
            personenTage += p.name.trim().lowercase() to MonthDay.from(p.geburtstag!!)
        }
        // Gleicher Name am gleichen Tag ist derselbe Geburtstag: der eigene vor dem einer anderen Familie, dann der nächste
        daten.termine
            .mapNotNull { t -> naechster(t, heute)?.let { (it.geburtstagName!!.lowercase() to MonthDay.from(t.beginn)) to it } }
            .groupBy({ it.first }, { it.second })
            .filterKeys { it !in personenTage }
            .values.forEach { gleiche ->
                val v = gleiche.sortedWith(compareBy({ it.familie != null }, { it.beginn })).first()
                // Das Geburtsjahr steht vielleicht nur bei einem der doppelten
                val jahr = gleiche.firstNotNullOfOrNull { g -> g.alter?.let { g.beginn.year - it } }
                val alter = jahr?.let { v.beginn.year - it }?.takeIf { it > 0 }
                ergebnis += v.copy(titel = anzeige(v.geburtstagName!!, alter), alter = alter)
            }
        return ergebnis.sortedWith(compareBy({ it.beginn }, { it.titel }))
    }

    /** Nächster Geburtstag ab [heute] zu einem gespeicherten Termin, oder null, wenn er keiner ist. */
    private fun naechster(t: Termin, heute: LocalDate): Termin? {
        val g = erkennen(t) ?: return null
        if (t.wiederholung != null && t.wiederholung != Wiederholung.JAEHRLICH) return null
        val ab = (heute.year - t.beginn.year).coerceAtLeast(0)
        // Ein paar Jahre weiter: einzelne Jahre können ausgelassen sein
        for (k in ab..ab + 5) {
            val tag = t.beginn.plusYears(k.toLong())
            if (tag.isBefore(heute) || (t.wiederholung != null && t.vorkommenAm(tag) == null)) continue
            val alter = g.jahr?.let { tag.year - it }?.takeIf { it > 0 }
            return t.copy(beginn = tag, ende = tag, titel = anzeige(g.name, alter), geburtstagName = g.name, alter = alter)
        }
        return null
    }

    /**
     * Neu im Geburtstagskalender eingetragen: Aus „Oma“ wird „Geburtstag Oma“. Liegt der Beginn in einem früheren Jahr,
     * ist das der Tag der Geburt, das Jahr kommt für das Alter in die Notiz.
     */
    fun eingetragen(t: Termin, heute: LocalDate): Termin {
        val roh = if (STICHWORT.containsMatchIn(t.titel) || WIRD.containsMatchIn(t.titel)) t.titel else titel(t.titel.trim())
        val g = erkennen(roh, t.notiz, t.beginn) ?: return t.copy(titel = roh)
        val jahr = g.jahr ?: t.beginn.year.takeIf { it in 1900 until heute.year }
        return t.copy(titel = titel(g.name), notiz = notizMitJahr(t.notiz, jahr))
    }

    /** Sauberer gespeicherter Titel. */
    fun titel(name: String): String = "Geburtstag $name"

    /**
     * Name aus dem Adressbuch, so wie ihn [erkennen] als Geburtstag liest: ohne Zeichen und Zusätze, die es stören
     * („Nora Schule“, „Lena (Kita)“), höchstens vier Wörter. Null, wenn kein Name übrig bleibt.
     */
    fun kontaktname(roh: String): String? {
        val name = roh.replace(Regex("[\uFE0E\uFE0F\u200D\u20E3]"), "").trim().replace(Regex("\\s+"), " ")
        val ohneZusatz = name.replace(KEIN, " ").replace(Regex("\\s+"), " ").trim()
        return listOf(name, ohneZusatz, ohneZusatz.split(" ").take(4).joinToString(" "), ohneZusatz.split(" ").first().take(40))
            .firstNotNullOfOrNull { erkennen(titel(it), null, LocalDate.of(2000, 1, 1))?.name }
    }

    private fun notizMitJahr(notiz: String?, jahr: Int?): String? {
        if (jahr == null) return notiz
        if (notiz != null && NOTIZ_JAHR.find(notiz)?.groupValues?.get(1)?.toInt() == jahr) return notiz
        // Steht nur die Zahl da, wird daraus „Geboren 1946“
        val rest = if (notiz != null && NUR_JAHR.find(notiz)?.groupValues?.get(1)?.toInt() == jahr) notiz.replace(NUR_JAHR, "") else notiz
        return listOfNotNull("Geboren $jahr", rest?.takeIf { it.isNotBlank() }).joinToString("\n")
    }

    // ---------------- Geburtsjahr in der Notiz ----------------

    /** Geburtsjahr aus der Notiz, oder null. */
    fun jahrIn(notiz: String?): Int? = notiz?.let { (NOTIZ_JAHR.find(it) ?: NUR_JAHR.find(it))?.groupValues?.get(1)?.toInt() }

    /**
     * Geburtsjahr eines gespeicherten Geburtstags, oder null: aus Notiz oder Titel, sonst der Beginn der Reihe,
     * wenn er sicher das Geburtsjahr ist.
     */
    fun jahr(t: Termin): Int? = jahrIn(t.notiz) ?: erkennen(t)?.jahr
        ?: jahrAusBeginn(t)

    /** Was in der Notiz außer dem Geburtsjahr noch steht, sonst leer. */
    fun eigeneNotiz(notiz: String?): String =
        notiz.orEmpty().replace(NUR_JAHR, "").replace(NOTIZ_JAHR, "").trim { it.isWhitespace() || it in ",;.|–-" }

    /** Notiz von [a], ergänzt um Geburtsjahr und Notiz von [n], soweit [a] sie nicht hat (für [Ergaenzen]). */
    fun notizErgaenzt(a: Termin, n: Termin): String? {
        val rest = eigeneNotiz(n.notiz).takeIf { it.isNotEmpty() && eigeneNotiz(a.notiz).isEmpty() }
        val falsch = platzhalterJahr(a, n)
        val neuesJahr = if (jahr(a) == null || falsch) jahr(n) else null
        if (rest == null && neuesJahr == null) return a.notiz
        // Steht das Jahr von [a] nur im Titel oder Beginn, bleibt es dort
        return notizMitJahr(rest ?: if (falsch) ohneJahr(a.notiz) else a.notiz, neuesJahr ?: jahrIn(a.notiz))
    }

    /**
     * Bei [a] steht „Geboren 1970“ nur, weil die Reihe 1970 beginnt (so übernahm es die App bis Version 777), und [n] weiß
     * ein früheres Jahr. Das ist die einzige Angabe, die ein Import ersetzt.
     */
    fun platzhalterJahr(a: Termin, n: Termin): Boolean =
        platzhalter(a.beginn) && a.wiederholung == Wiederholung.JAEHRLICH &&
            a.notiz?.let { JAHR_ZEILE.find(it) }?.groupValues?.let { it[1] == "Geboren" && it[2] == "${a.beginn.year}" } == true &&
            (jahr(n) ?: PLATZHALTER) < PLATZHALTER

    /** Notiz ohne die Zeile mit dem Geburtsjahr, der Rest unverändert. */
    fun ohneJahr(notiz: String?): String = notiz.orEmpty().replace(JAHR_ZEILE, "")

    /** Notiz [text] mit diesem Geburtsjahr davor. Unfertige oder unmögliche Jahre zählen nicht. */
    fun mitJahr(text: String, jahr: String, heute: LocalDate = LocalDate.now()): String =
        if (jahr.toIntOrNull() in 1900..heute.year) listOf("Geburtsjahr $jahr", text).filter { it.isNotEmpty() }.joinToString("\n") else text

    /**
     * Gespeicherte Notiz lesen: Bis Version 604 schrieb die App das Jahr, in dem eine Reihe beginnt, immer als „Geboren 2024“
     * hinein, auch wenn das nur das Jahr des Eintragens war. Solche Zeilen gelten nicht (gespeichert bleiben sie, sonst
     * schreiben ältere Fassungen auf anderen Handys sie immer wieder). Richtige heißen [geschrieben] „Geburtsjahr 2024“.
     */
    fun gelesen(notiz: String?, beginn: LocalDate, w: Wiederholung?): String? =
        if (zweifelhaft(notiz, beginn, w)) ohneJahr(notiz).ifBlank { null } else notiz

    /** Gegenstück zu [gelesen]: Was jetzt noch „Geboren 2024“ heißt, ist wirklich gemeint. */
    fun geschrieben(notiz: String?, beginn: LocalDate, w: Wiederholung?): String? =
        if (zweifelhaft(notiz, beginn, w)) notiz!!.replaceFirst("Geboren", "Geburtsjahr") else notiz

    private fun zweifelhaft(notiz: String?, beginn: LocalDate, w: Wiederholung?): Boolean {
        val m = JAHR_ZEILE.find(notiz ?: return false) ?: return false
        return w == Wiederholung.JAEHRLICH && beginn.year >= KALENDER_AB && m.groupValues[1] == "Geboren" && m.groupValues[2] == "${beginn.year}"
    }

    /** Ergebnis von [ordnen]: geänderte oder neue Termine und die, die doppelt waren. */
    data class Ordnung(val behalten: List<Termin>, val doppelt: List<Termin>)

    /**
     * Erkannte Geburtstage zu je einem jährlichen Termin „Geburtstag Name“ zusammenfassen (gleicher Name, gleicher Tag
     * im Jahr). Der früheste bleibt, die anderen sind [Ordnung.doppelt]. Andere Termine bleiben, wie sie sind.
     * Gibt in [Ordnung.behalten] nur Termine zurück, die sich geändert haben (oder alle, wenn [alle]).
     * Geburtstage, die schon eine Person der Familie hat, sind ebenfalls doppelt.
     */
    fun ordnen(termine: List<Termin>, personen: List<Person>, heute: LocalDate = LocalDate.now(), alle: Boolean = false): Ordnung {
        val behalten = mutableListOf<Termin>()
        val doppelt = mutableListOf<Termin>()
        val gruppen = LinkedHashMap<Pair<String, MonthDay>, MutableList<Pair<Termin, Treffer>>>()
        for (t in termine) {
            val g = if (t.imPapierkorb || t.familie != null) null else erkennen(t)
            if (g == null) {
                if (alle) behalten += t
                continue
            }
            gruppen.getOrPut(g.name.lowercase() to MonthDay.from(t.beginn)) { mutableListOf() } += t to g
        }
        val personenTage = personen.mapNotNull { p -> p.geburtstag?.let { p.name.trim().lowercase() to MonthDay.from(it) } }.toSet()
        for ((schluessel, liste) in gruppen) {
            val sortiert = liste.sortedWith(compareBy({ it.first.beginn }, { it.first.id }))
            if (schluessel in personenTage) {
                doppelt += sortiert.map { it.first }
                continue
            }
            val (erster, g) = sortiert.first()
            // Jahr: aus Titel oder Notiz, sonst Beginn einer Serie, wenn der sicher das Geburtsjahr ist (z. B. Kontakte-Kalender)
            val jahr = sortiert.firstNotNullOfOrNull { it.second.jahr }
                ?: jahrAusBeginn(erster)?.takeIf { it < heute.year }
            // Notiz: am liebsten eine, in der mehr steht als das Geburtsjahr
            val notizen = sortiert.mapNotNull { it.first.notiz?.takeIf(String::isNotBlank) }
            val notiz = notizMitJahr(notizen.firstOrNull { eigeneNotiz(it).isNotEmpty() } ?: notizen.firstOrNull(), jahr)
            val sauber = erster.copy(
                titel = titel(g.name),
                ende = erster.beginn,
                wiederholung = Wiederholung.JAEHRLICH,
                wiederholenBis = null,
                notiz = notiz,
                ort = sortiert.firstNotNullOfOrNull { it.first.ort?.takeIf(String::isNotBlank) },
                // Personen und Erinnerungen der zusammengefassten zusammenlegen
                personen = sortiert.flatMap { it.first.personen }.distinct(),
                erinnerungen = sortiert.flatMap { it.first.erinnerungen }.distinct(),
            )
            if (alle || sauber != erster) behalten += sauber
            doppelt += sortiert.drop(1).map { it.first }
        }
        return Ordnung(behalten, doppelt)
    }
}
