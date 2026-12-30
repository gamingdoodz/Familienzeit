package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/** Eine Person im Kalender, auch ohne Handy (z. B. kleine Kinder). Entspricht `persons` auf dem Server. */
data class Person(
    val id: String,
    val name: String,
    /** Index in [de.gamingdoodz.familienzeit.ui.theme.PersonFarben]. */
    val farbe: Int,
    /** Symbol (Emoji). Leer = erster Buchstabe des Namens. */
    val symbol: String = "",
    val geburtstag: LocalDate? = null,
    /** Verknüpftes Konto, falls die Person die App selbst nutzt. */
    val nutzer: String? = null,
    val sortierung: Int = 0,
    /** Foto auf dem Handy (abgeglichen über [Fotos]), sonst null. */
    val foto: File? = null,
    /** Stand des Fotos, damit ein neues Foto sofort neu geladen wird. */
    val fotoStand: Long = 0,
) {
    /** Was im runden Bild steht, wenn es kein Foto gibt. */
    val zeichen: String get() = symbol.takeIf { it.isNotBlank() && !Bildsymbole.istMensch(it) }
        ?: name.trim().take(1).uppercase().ifBlank { "🙂" }

    /** Kein Emoji gewählt: der Buchstabe wird kräftig in der Personenfarbe gezeigt. */
    val istBuchstabe: Boolean get() = symbol.isBlank() || Bildsymbole.istMensch(symbol)

    /** Alter am [tag] in Jahren, oder null ohne Geburtstag. Am 29. Februar Geborene feiern sonst am 28. */
    fun alterAm(tag: LocalDate): Int? {
        val g = geburtstag ?: return null
        val jahre = tag.year - g.year
        return if (geburtstagIm(tag.year)!!.isAfter(tag)) jahre - 1 else jahre
    }

    /** Geburtstag im Jahr [jahr] (29. Februar in anderen Jahren am 28.). */
    fun geburtstagIm(jahr: Int): LocalDate? {
        val g = geburtstag ?: return null
        val tag = minOf(g.dayOfMonth, g.month.length(java.time.Year.isLeap(jahr.toLong())))
        return LocalDate.of(jahr, g.month, tag)
    }

    /** Nächster Geburtstag ab [heute] (heute eingeschlossen), oder null. */
    fun naechsterGeburtstag(heute: LocalDate): LocalDate? {
        val g = geburtstag ?: return null
        var tag = geburtstagIm(heute.year) ?: return null
        if (tag.isBefore(heute)) tag = geburtstagIm(heute.year + 1) ?: return null
        return if (tag.isAfter(g)) tag else null
    }
}

enum class Wiederholung(val wert: String, val titel: String) {
    TAEGLICH("daily", "Täglich"),
    WOECHENTLICH("weekly", "Wöchentlich"),
    ZWEIWOECHENTLICH("biweekly", "Alle 2 Wochen"),
    MONATLICH("monthly", "Monatlich"),
    JAEHRLICH("yearly", "Jährlich"),
    ;

    companion object {
        fun aus(wert: String?): Wiederholung? = entries.firstOrNull { it.wert == wert }
    }
}

/**
 * Wer einen Termin sieht (z. B. „Geburtstagsgeschenk besorgen“ nicht für das Geburtstagskind).
 * Der Server gibt verborgene Termine an die Handys der Ausgeschlossenen gar nicht heraus.
 */
enum class Sicht(val wert: String) {
    ALLE(""),
    /** Nur das eigene Konto (auf dem Server: sicht_von). */
    NUR_ICH("ich"),
    /** Nur die Personen in [Termin.nurFuer] (deren Handys) und wer es eingestellt hat (auf dem Server: sicht_von). */
    NUR_FUER("mit"),
    /** Alle außer den Personen in [Termin.verborgenVor] (und deren Handys). */
    OHNE("ohne"),
    ;

    companion object {
        fun aus(wert: String?): Sicht = entries.firstOrNull { it.wert == wert } ?: ALLE
    }
}

/** Ein Termin. Entspricht `events` auf dem Server (Umwandlung in [Umwandlung]). */
data class Termin(
    val id: String,
    val titel: String,
    val beginn: LocalDate,
    /** Letzter Tag (einschließlich). Gleich [beginn] bei eintägigen Terminen. */
    val ende: LocalDate = beginn,
    /** Ohne Uhrzeit ist der Termin ganztägig. */
    val von: LocalTime? = null,
    val bis: LocalTime? = null,
    val personen: List<String> = emptyList(),
    val ort: String? = null,
    val notiz: String? = null,
    val bringt: String? = null,
    val holtAb: String? = null,
    val wiederholung: Wiederholung? = null,
    /** Letzter Tag, an dem die Wiederholung noch beginnt (einschließlich). */
    val wiederholenBis: LocalDate? = null,
    /** Einzelne ausgelassene Wiederholungen (Beginn-Tag). */
    val ausgelassen: Set<LocalDate> = emptySet(),
    /** Erinnerungen in Minuten vor Beginn. */
    val erinnerungen: List<Int> = emptyList(),
    val countdown: Boolean = false,
    /** Im Papierkorb seit. */
    val geloeschtAm: Instant? = null,
    val erstelltVon: String? = null,
    /** Auf dem Server angelegt (für Hinweise "neu" oder "geändert"). */
    val erstelltAm: Instant? = null,
    val geaendertVon: String? = null,
    val geaendertAm: Instant? = null,
    /** Automatischer Geburtstag dieser Person (kein echter Termin, nicht bearbeitbar). */
    val geburtstagVon: String? = null,
    /** Alter, das an diesem Geburtstag erreicht wird. */
    val alter: Int? = null,
    /** Als Geburtstag erkannter normaler Termin (z. B. übernommen): Name des Geburtstagskinds. Nur Anzeige, siehe [Geburtstage]. */
    val geburtstagName: String? = null,
    /** Termin einer anderen Familie auf diesem Handy (Platz), nur zum Ansehen in der gemeinsamen Ansicht. */
    val familie: Int? = null,
    /** Wer den Termin sieht. */
    val sicht: Sicht = Sicht.ALLE,
    /** Bei [Sicht.OHNE]: Personen, die ihn nicht sehen. */
    val verborgenVor: List<String> = emptyList(),
    /** Bei [Sicht.NUR_FUER]: Personen, die ihn sehen (dazu immer, wer es eingestellt hat). */
    val nurFuer: List<String> = emptyList(),
    /** Merker beim Aufräumen alter Termine ([Aufraeumen.AUTO], [Aufraeumen.NIE] oder leer), schreibt nur der [Kalender]. */
    val raeumen: String = "",
    /** Erscheint auch in anderen Gruppen ([Teilen]): Kennung der Gruppe → Kennung der Kopie dort. */
    val geteiltIn: Map<String, String> = emptyMap(),
    /** Aus einer anderen Gruppe geteilt: nur ansehen, geändert wird das Original. */
    val kopie: Boolean = false,
    /** Bei einer Kopie im Papierkorb: Das Original ist weg (sonst hat sie jemand aus dieser Gruppe entfernt). */
    val kopieZurueckgezogen: Boolean = false,
) {
    /** Nicht für alle sichtbar: erscheint nie auf gemeinsamen Bildschirmen (Wand, Kinderansicht, Abo, Google). */
    val privat: Boolean get() = sicht != Sicht.ALLE
    /** Geburtstag einer Person der Familie oder als Geburtstag erkannter Termin: mit Torte zeigen. */
    val istGeburtstag: Boolean get() = geburtstagVon != null || geburtstagName != null
    val ganztaegig: Boolean get() = von == null
    val mehrtaegig: Boolean get() = ende.isAfter(beginn)
    val imPapierkorb: Boolean get() = geloeschtAm != null

    /** Liegt dieses einzelne Vorkommen am [tag]? (Wiederholungen siehe [vorkommenAm].) */
    fun liegtAm(tag: LocalDate): Boolean = !tag.isBefore(beginn) && !tag.isAfter(ende)

    /**
     * Das Vorkommen, das am [tag] liegt, mit verschobenem Beginn und Ende, oder null.
     * Ohne Wiederholung ist das der Termin selbst.
     */
    fun vorkommenAm(tag: LocalDate): Termin? {
        if (wiederholung == null) return if (liegtAm(tag)) this else null
        if (tag.isBefore(beginn)) return null
        val dauer = ChronoUnit.DAYS.between(beginn, ende).coerceIn(0, 366)
        var start = tag.minusDays(dauer)
        while (!start.isAfter(tag)) {
            if (beginntAm(start)) return copy(beginn = start, ende = start.plusDays(dauer))
            start = start.plusDays(1)
        }
        return null
    }

    private fun beginntAm(tag: LocalDate): Boolean {
        val regel = wiederholung ?: return tag == beginn
        if (tag.isBefore(beginn)) return false
        if (wiederholenBis != null && tag.isAfter(wiederholenBis)) return false
        if (tag in ausgelassen) return false
        return when (regel) {
            Wiederholung.TAEGLICH -> true
            Wiederholung.WOECHENTLICH -> ChronoUnit.DAYS.between(beginn, tag) % 7 == 0L
            Wiederholung.ZWEIWOECHENTLICH -> ChronoUnit.DAYS.between(beginn, tag) % 14 == 0L
            Wiederholung.MONATLICH -> beginn.plusMonths(ChronoUnit.MONTHS.between(beginn, tag)) == tag
            Wiederholung.JAEHRLICH -> beginn.plusYears((tag.year - beginn.year).toLong()) == tag // 29. Februar sonst am 28.
        }
    }
}

/** Alle Termine und Personen der Familie, wie sie die Ansichten brauchen. */
class Kalenderdaten(
    val personen: List<Person>,
    /** Alle Termine, auch die im Papierkorb. */
    alleTermine: List<Termin>,
    /** Nur Beispieldaten zum Umsehen (noch keine Familie). */
    val beispiel: Boolean = false,
    /** Feiertage und Schulferien. */
    val besondere: BesondereTage = BesondereTage.KEINE,
    /** Vorlagen der Familie, in ihrer Reihenfolge. */
    val vorlagen: List<Vorlage> = emptyList(),
) {
    private val alle = alleTermine

    /** Stehen genau diese Personen, Termine und Vorlagen schon darin? Termine sind dafür dieselbe Liste (siehe [Vorrat]). */
    internal fun gleich(personen: List<Person>, termine: List<Termin>, vorlagen: List<Vorlage>): Boolean =
        alle === termine && this.personen == personen && this.vorlagen == vorlagen

    /** Gleiche Daten mit anderen Feiertagen/Ferien. */
    fun mit(neu: BesondereTage): Kalenderdaten =
        if (neu === besondere) this else Kalenderdaten(personen, alle, beispiel, neu, vorlagen)

    /** Ohne private Termine (für gemeinsame Bildschirme: Wand, Kinderansicht). */
    fun ohnePrivate(): Kalenderdaten =
        if (alle.none { it.privat }) this else Kalenderdaten(personen, alle.filter { !it.privat }, beispiel, besondere, vorlagen)

    /** Ohne diese Termine. */
    fun ohne(ids: Set<String>): Kalenderdaten =
        if (alle.none { it.id in ids }) this else Kalenderdaten(personen, alle.filter { it.id !in ids }, beispiel, besondere, vorlagen)

    /** Feiertag und/oder Ferien am [tag], oder null. */
    fun besondereAm(tag: LocalDate): Besonderes? = besondere.am(tag)

    val termine: List<Termin> = alleTermine.filter { !it.imPapierkorb }
    /** Gelöschte Termine, neueste zuerst (abgelaufene räumt der [Kalender] beim Laden weg). */
    val papierkorb: List<Termin> = alleTermine.filter { it.imPapierkorb }.sortedByDescending { it.geloeschtAm }

    private val personNachId = personen.associateBy { it.id }
    private val terminNachId by lazy { alleTermine.associateBy { it.id } }
    /** Nachschlagen nach Tag, damit nicht jeder gezeigte Tag alle Termine durchgeht. */
    private val nachTag by lazy { Tagesregister(termine) }
    /** Schon zusammengestellte Tage (Blättern vor und zurück, mehrere Ansichten und Widgets fragen dieselben). */
    private val fertigeTage = ConcurrentHashMap<LocalDate, List<Termin>>()

    fun person(id: String): Person? = personNachId[id]

    fun vorlage(id: String): Vorlage? = vorlagen.firstOrNull { it.id == id }

    /** Vorschläge für neue Vorlagen aus häufigen Terminen (erst bei Bedarf berechnet). */
    val vorschlaege: List<Vorlage> by lazy { Vorlagen.vorschlaege(termine, vorlagen) }

    fun termin(id: String): Termin? = terminNachId[id]

    fun personenVon(termin: Termin): List<Person> = termin.personen.mapNotNull(::person)

    /** Termine eines Tages (Wiederholungen eingerechnet), dazu Geburtstage: erst ganztägige, dann nach Uhrzeit. */
    fun am(tag: LocalDate): List<Termin> = fertigeTage.getOrPut(tag) {
        (geburtstageAm(tag) + nachTag.am(tag).map(Geburtstage::dekorieren))
            .sortedWith(compareBy<Termin>({ !it.ganztaegig }, { !it.istGeburtstag }, { it.von }, { it.titel }))
    }

    /** Termine eines Tages, wie sie gespeichert sind (ohne Geburtstage der Personen, Titel nicht für die Anzeige geändert). */
    fun amRoh(tag: LocalDate): List<Termin> = nachTag.am(tag)

    /** Geburtstage am [tag], jedes Jahr automatisch mit Alter. */
    fun geburtstageAm(tag: LocalDate): List<Termin> =
        personen.mapNotNull { p ->
            val g = p.geburtstag ?: return@mapNotNull null
            if (p.geburtstagIm(tag.year) != tag || !tag.isAfter(g)) return@mapNotNull null
            val alter = p.alterAm(tag) ?: return@mapNotNull null
            Termin(
                id = "geburtstag-${p.id}-${tag.year}",
                titel = "${p.name} wird $alter",
                beginn = tag,
                personen = listOf(p.id),
                geburtstagVon = p.id,
                alter = alter,
            )
        }

    /** Tage mit Terminen von [ab] bis [bis] (einschließlich), für die Liste. */
    fun tageMitTerminen(ab: LocalDate, bis: LocalDate): List<Pair<LocalDate, List<Termin>>> {
        val ergebnis = mutableListOf<Pair<LocalDate, List<Termin>>>()
        var tag = ab
        while (!tag.isAfter(bis)) {
            val liste = am(tag)
            if (liste.isNotEmpty()) ergebnis += tag to liste
            tag = tag.plusDays(1)
        }
        return ergebnis
    }

    companion object {
        val LEER = Kalenderdaten(emptyList(), emptyList())
    }
}
