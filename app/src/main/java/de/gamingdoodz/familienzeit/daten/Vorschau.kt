package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Eine Zeile im Abend-Hinweis: Bild und kurzer Satz. [wichtig] = Geburtstag morgen (kommt in den Titel).
 * [termin] = ein Termin von morgen (steht als Zeile unter "Für morgen", nie allein im Titel).
 */
data class Hinweis(val bild: String, val text: String, val wichtig: Boolean = false, val termin: Boolean = false) {
    val zeile: String get() = text
}

/**
 * Was abends kurz Bescheid geben soll, damit morgen nichts überrascht. Ohne Android, getestet in VorschauTest.
 *
 * - Geburtstage morgen und in einer Woche (Zeit für ein Geschenk)
 * - alle Termine von morgen, ganztägige zuerst (z. B. Papiertonne)
 * - eigene Aufgaben, die heute noch offen sind, und was morgen fällig ist
 * - was es morgen zu essen gibt, sonntags ein Hinweis, wenn für die neue Woche noch nichts geplant ist
 */
object Vorschau {

    fun hinweise(
        personen: List<Person>,
        aufgaben: List<Aufgabe>,
        haken: List<Haken>,
        essen: List<Gericht>,
        heute: LocalDate,
        /** Die eigene Person: Aufgaben nur für sie und für alle. Null = alle Aufgaben. */
        ich: String?,
        /** Termine von morgen (schon gefiltert, z. B. "nur meine"). Geburtstage darin werden übersprungen. */
        termine: List<Termin> = emptyList(),
        /** Sonntags kommt auch die [Wochenvorschau]: die sagt selbst, wenn für die neue Woche kein Essen geplant ist. */
        mitWochenvorschau: Boolean = false,
    ): List<Hinweis> {
        val morgen = heute.plusDays(1)
        val ergebnis = mutableListOf<Hinweis>()

        // Geburtstage
        for (p in personen) {
            if (p.geburtstagIm(morgen.year) == morgen) {
                val alter = p.alterAm(morgen)
                ergebnis += Hinweis("🎂", "Morgen hat ${p.name} Geburtstag" + (alter?.takeIf { it > 0 }?.let { " und wird $it" } ?: ""), wichtig = true)
            }
        }
        val woche = heute.plusDays(7)
        for (p in personen) {
            if (p.geburtstagIm(woche.year) == woche) ergebnis += Hinweis("🎁", "In einer Woche hat ${p.name} Geburtstag. Schon ein Geschenk?")
        }

        // Müllabfuhr morgen: eine Zeile, die gleich sagt, was raus muss
        val tonnen = termine.filter { Muell.ist(it) }
        if (tonnen.isNotEmpty()) ergebnis += Hinweis("🗑️", Muell.rausstellen(tonnen.map { it.titel }), wichtig = true)

        // Termine von morgen: ganztägige zuerst, dann nach Uhrzeit
        termine.filter { it.geburtstagVon == null && !Muell.ist(it) }
            .sortedWith(compareBy<Termin>({ !it.ganztaegig }, { it.von }, { it.titel }))
            .forEach { t ->
                val wann = if (t.ganztaegig || t.von == null) "Ganztägig" else "%d:%02d Uhr".format(t.von.hour, t.von.minute)
                ergebnis += Hinweis("📅", "$wann: ${t.titel.ifBlank { "Termin" }}", termin = true)
            }

        // Aufgaben
        val ids = personen.map { it.id }.toSet()
        val heuteListe = Aufgaben.liste(aufgaben, haken, heute, nur = ich, personen = ids)
        val meineOffen = (heuteListe.ueberfaellig + heuteListe.heute.filter { !it.istErledigt })
            .filter { ich == null || it.fuer(ich) }
            .map { Aufgaben.titelOhneBild(it.aufgabe) }.distinct()
        if (meineOffen.isNotEmpty()) ergebnis += Hinweis("✅", "Heute noch offen: " + aufzaehlen(meineOffen))
        val morgenFaellig = faellig(aufgaben, haken, personen, ich) { it == morgen }
        if (morgenFaellig.isNotEmpty()) ergebnis += Hinweis("📋", "Morgen fällig: " + aufzaehlen(morgenFaellig))

        // Essen
        val morgenEssen = essen.filter { it.tag == morgen }.sortedBy { it.mahlzeit.ordinal }
        if (morgenEssen.isNotEmpty()) {
            ergebnis += Hinweis("🍽️", "Morgen gibt es " + aufzaehlen(morgenEssen.map { Essen.titelOhneBild(it) }))
        } else if (heute.dayOfWeek == DayOfWeek.SUNDAY && !mitWochenvorschau && essenFehlt(essen, heute)) {
            ergebnis += Hinweis("🍽️", "Für die neue Woche ist noch kein Essen geplant")
        }
        return ergebnis
    }

    /** Einmalige, noch offene Aufgaben an passenden Tagen, für [ich] und für alle. Titel ohne Bild, früheste zuerst. */
    internal fun faellig(aufgaben: List<Aufgabe>, haken: List<Haken>, personen: List<Person>, ich: String?, wann: (LocalDate) -> Boolean): List<String> {
        val ids = personen.map { it.id }.toSet()
        return aufgaben.filter { a -> !a.wiederkehrend && a.tag?.let(wann) == true }
            .filter { a -> ich == null || a.personen.isEmpty() || ich in a.personen || a.personen.none { it in ids } }
            .filter { a -> haken.none { it.aufgabe == a.id } }
            .sortedBy { it.tag }
            .map { Aufgaben.titelOhneBild(it) }
    }

    /** Die Familie benutzt den Essensplan, hat für die sieben Tage nach dem [sonntag] aber noch nichts eingetragen. */
    internal fun essenFehlt(essen: List<Gericht>, sonntag: LocalDate): Boolean {
        val neueWoche = (1L..7L).map { sonntag.plusDays(it) }.toSet()
        return essen.isNotEmpty() && essen.none { it.tag in neueWoche }
    }

    /** Titel der Benachrichtigung. */
    fun titel(hinweise: List<Hinweis>): String =
        hinweise.firstOrNull { it.wichtig }?.text
            ?: if (hinweise.size == 1 && !hinweise[0].termin) hinweise[0].text else "Für morgen"

    internal fun aufzaehlen(l: List<String>): String = when (l.size) {
        1 -> l[0]
        2 -> "${l[0]} und ${l[1]}"
        3 -> "${l[0]}, ${l[1]} und ${l[2]}"
        else -> "${l[0]}, ${l[1]} und ${l.size - 2} weitere"
    }
}
