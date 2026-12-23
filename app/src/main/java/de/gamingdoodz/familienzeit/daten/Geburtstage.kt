package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.MonthDay

/**
 * Geburtstage, die als normale Termine im Kalender stehen (z. B. aus Google, Samsung oder einer ICS-Datei übernommen):
 * „Geburtstag von Mila“, „Mila Geburtstag 1992“, „🎂 Christoph Wolski“, „Opa wird 80“.
 *
 * - [erkennen] findet Name und, wenn bekannt, Geburtsjahr.
 * - [dekorieren] macht daraus für die Anzeige „Mila wird 34“ mit Torte, Alter, Countdown und Grußkarte.
 * - [ordnen] macht beim Übernehmen und bei schon vorhandenen Terminen einen sauberen jährlichen Termin
 *   „Geburtstag Mila“ daraus (Geburtsjahr steht dann in der Notiz als „Geboren 1992“).
 */
object Geburtstage {
    data class Treffer(val name: String, val jahr: Int?)

    private const val WORT = "(?:geburtstag|geb|bday|b-day|birthday|geburtstagskind)"
    private val STICHWORT = Regex("(?iu)(?<![\\p{L}])$WORT(?![\\p{L}])\\.?|🎂|🎉|🎁|🎈")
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
    private val FUELL = Regex("(?iu)\\b(von|vom|hat|heute|alles\\s+gute|zum|der|die|des|happy|of)\\b")

    /** Name und Geburtsjahr, wenn der Termin ein Geburtstag ist, sonst null. Nur ganztägige eintägige Termine. */
    fun erkennen(t: Termin, tag: LocalDate = t.beginn): Treffer? {
        if (t.geburtstagVon != null || !t.ganztaegig || t.mehrtaegig) return null
        return erkennen(t.titel, t.notiz, tag)
    }

    fun erkennen(titel: String, notiz: String?, tag: LocalDate): Treffer? {
        val stichwort = STICHWORT.containsMatchIn(titel)
        val wird = WIRD.find(titel)
        if (!stichwort && wird == null) return null
        if (KEIN.containsMatchIn(titel)) return null
        val name = titel
            .replace(STICHWORT, " ")
            .replace(WIRD, " ")
            .replace(JAHR, " ")
            .replace(Regex("\\(\\s*\\d{0,3}\\s*\\)"), " ")
            .replace(Regex("(?<!\\p{L})\\d{1,3}\\.(?!\\d)"), " ")
            .replace(FUELL, " ")
            .replace(Regex("[’']s(?!\\p{L})"), " ")
            .replace(Regex("[^\\p{L}\\p{M}\\s.\\-]"), " ")
            .replace(Regex("(?<=\\s|^)[.\\-]+|[.\\-]+(?=\\s|$)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (name.isEmpty() || name.length > 40 || name.split(" ").size > 4) return null
        if (!name.any { it.isLetter() }) return null
        val jahr = JAHR.find(titel)?.value?.toInt()
            ?: wird?.groupValues?.get(1)?.toIntOrNull()?.let { tag.year - it }
            ?: notiz?.let { NOTIZ_JAHR.find(it)?.groupValues?.get(1)?.toInt() }
        return Treffer(name, jahr?.takeIf { it in 1900..tag.year })
    }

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

    /** Titel für die Anzeige: „Mila wird 34“ (mit Geburtsjahr) oder „Mila hat Geburtstag“. */
    fun anzeige(name: String, alter: Int?): String = if (alter != null && alter > 0) "$name wird $alter" else "$name hat Geburtstag"

    /** Vorkommen [v] eines erkannten Geburtstags für die Anzeige (Torte, Alter, Name); sonst unverändert. */
    fun dekorieren(v: Termin): Termin {
        if (v.geburtstagName != null) return v
        val g = erkennen(v) ?: return v
        val alter = g.jahr?.let { v.beginn.year - it }?.takeIf { it > 0 }
        return v.copy(titel = anzeige(g.name, alter), geburtstagName = g.name, alter = alter)
    }

    /** Sauberer gespeicherter Titel. */
    fun titel(name: String): String = "Geburtstag $name"

    private fun notizMitJahr(notiz: String?, jahr: Int?): String? {
        if (jahr == null) return notiz
        if (notiz != null && NOTIZ_JAHR.find(notiz)?.groupValues?.get(1)?.toInt() == jahr) return notiz
        return listOfNotNull("Geboren $jahr", notiz?.takeIf { it.isNotBlank() }).joinToString("\n")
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
            // Jahr: aus Titel oder Notiz, sonst Beginn einer Serie, die schon lange läuft (z. B. Kontakte-Kalender)
            val jahr = sortiert.firstNotNullOfOrNull { it.second.jahr }
                ?: erster.beginn.year.takeIf { erster.wiederholung == Wiederholung.JAEHRLICH && it in 1900..heute.year - 1 }
            val notiz = notizMitJahr(sortiert.firstNotNullOfOrNull { it.first.notiz?.takeIf(String::isNotBlank) }, jahr)
            val sauber = erster.copy(
                titel = titel(g.name),
                ende = erster.beginn,
                wiederholung = Wiederholung.JAEHRLICH,
                wiederholenBis = null,
                notiz = notiz,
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
