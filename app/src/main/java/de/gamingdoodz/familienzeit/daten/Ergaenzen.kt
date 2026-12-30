package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Derselbe Eintrag kommt noch einmal (Import) und weiß mehr als der im Kalender: Was dort leer ist, wird ergänzt.
 * Geburtsjahr, Uhrzeit bis wann, Ort, Notiz, für wen, wer bringt und holt. Was schon dasteht, bleibt immer, wie es ist.
 * Einzige Ausnahme: ein Geburtsjahr 1970, das nur ein Platzhalter war ([Geburtstage.platzhalterJahr]).
 * Erinnerungen werden nicht ergänzt: Keine Erinnerung ist oft Absicht.
 */
object Ergaenzen {
    /** Ein Termin im Kalender und was ihm die [quellen] aus dem Import dazugeben. */
    data class Ergaenzung(val vorher: Termin, val nachher: Termin, val quellen: List<Termin>)

    /** [quelle] ergänzt [vorhanden] (gespeicherter Termin, kein einzelnes Vorkommen), oder null, wenn nichts dazukommt. */
    fun ergaenzung(vorhanden: Termin, quelle: Termin): Ergaenzung? {
        if (!aenderbar(vorhanden)) return null
        val nachher = fuellen(vorhanden, quelle)
        return if (nachher == vorhanden) null else Ergaenzung(vorhanden, nachher, listOf(quelle))
    }

    /** Noch eine Quelle für denselben Termin. */
    fun dazu(e: Ergaenzung, quelle: Termin): Ergaenzung {
        val nachher = fuellen(e.nachher, quelle)
        return if (nachher == e.nachher) e else e.copy(nachher = nachher, quellen = e.quellen + quelle)
    }

    /** Dasselbe auf den jetzigen Stand anwenden (er kann sich seit der Vorschau geändert haben). */
    fun anwenden(e: Ergaenzung, jetzt: Termin): Ergaenzung? {
        if (!aenderbar(jetzt)) return null
        val nachher = e.quellen.fold(jetzt, ::fuellen)
        return if (nachher == jetzt) null else Ergaenzung(jetzt, nachher, e.quellen)
    }

    /** Rückgängig: nur zurücknehmen, was ergänzt wurde und seitdem nicht geändert ist. */
    fun zuruecknehmen(e: Ergaenzung, jetzt: Termin): Termin {
        val v = e.vorher
        val n = e.nachher
        val endeGleich = jetzt.von == n.von && jetzt.bis == n.bis && jetzt.ende == n.ende
        return jetzt.copy(
            ende = if (endeGleich) v.ende else jetzt.ende,
            bis = if (endeGleich) v.bis else jetzt.bis,
            ort = if (jetzt.ort == n.ort) v.ort else jetzt.ort,
            notiz = if (jetzt.notiz == n.notiz) v.notiz else jetzt.notiz,
            personen = if (jetzt.personen == n.personen) v.personen else jetzt.personen,
            bringt = if (jetzt.bringt == n.bringt) v.bringt else jetzt.bringt,
            holtAb = if (jetzt.holtAb == n.holtAb) v.holtAb else jetzt.holtAb,
            wiederholung = if (jetzt.wiederholung == n.wiederholung) v.wiederholung else jetzt.wiederholung,
        )
    }

    /** Kopien aus einer anderen Gruppe ändert nur das Original. */
    private fun aenderbar(t: Termin) = t.id.isNotEmpty() && !t.kopie && t.familie == null && !t.imPapierkorb && t.geburtstagVon == null

    /** Leere Felder von [a] aus [n] füllen. Eine Serie und ein einzelner Termin ergänzen sich nicht, außer bei Geburtstagen. */
    fun fuellen(a: Termin, n: Termin): Termin {
        val geburtstag = istGeburtstag(a) && istGeburtstag(n) && MonthDay.from(a.beginn) == MonthDay.from(n.beginn)
        if (!geburtstag && a.wiederholung != n.wiederholung) return a
        val mitEnde = a.von != null && a.von == n.von && a.bis == null && n.bis != null && !a.mehrtaegig
        return a.copy(
            ende = if (mitEnde) a.beginn.plusDays(ChronoUnit.DAYS.between(n.beginn, n.ende)) else a.ende,
            bis = if (mitEnde) n.bis else a.bis,
            ort = a.ort?.ifBlank { null } ?: n.ort,
            notiz = if (geburtstag) Geburtstage.notizErgaenzt(a, n) else a.notiz?.ifBlank { null } ?: n.notiz,
            personen = a.personen.ifEmpty { n.personen },
            bringt = a.bringt ?: n.bringt,
            holtAb = a.holtAb ?: n.holtAb,
            wiederholung = if (geburtstag) a.wiederholung ?: Wiederholung.JAEHRLICH else a.wiederholung,
        )
    }

    private fun istGeburtstag(t: Termin) = Geburtstage.erkennen(t) != null

    /** Was dazukommt, in Worten: „Geburtsjahr 1992“, „Ort: Praxis Süd“. */
    fun inWorten(e: Ergaenzung, personen: List<Person>): List<String> = buildList {
        val v = e.vorher
        val n = e.nachher
        fun name(id: String?) = personen.firstOrNull { it.id == id }?.name
        val jahr = if (istGeburtstag(n)) Geburtstage.jahr(n).takeIf { Geburtstage.jahr(v) == null } else null
        if (jahr != null) add("Geburtsjahr $jahr")
        if (Geburtstage.platzhalterJahr(v, n)) add("Geburtsjahr ${Geburtstage.jahr(n)} statt ${Geburtstage.jahr(v)}")
        if (v.wiederholung == null && n.wiederholung != null) add("Jedes Jahr")
        if (v.bis != n.bis) add("Bis ${uhr.format(n.bis)} Uhr")
        if (v.ort != n.ort && n.ort != null) add("Ort: ${n.ort}")
        val notiz = if (istGeburtstag(n)) Geburtstage.eigeneNotiz(n.notiz).takeIf { Geburtstage.eigeneNotiz(v.notiz).isEmpty() } else n.notiz.takeIf { v.notiz != n.notiz }
        if (!notiz.isNullOrBlank()) add("Notiz: ${notiz.lines().joinToString(" ") { it.trim() }.trim()}")
        if (v.personen != n.personen) n.personen.mapNotNull(::name).takeIf { it.isNotEmpty() }?.let { add("Für " + it.joinToString(", ")) }
        if (v.bringt != n.bringt) name(n.bringt)?.let { add("Bringt: $it") }
        if (v.holtAb != n.holtAb) name(n.holtAb)?.let { add("Holt ab: $it") }
    }

    private val uhr = DateTimeFormatter.ofPattern("HH:mm")

    /** Geburtstage im Kalender nach Tag im Jahr, damit der Import sie auch bei einem anderen Beginn-Jahr findet. */
    class Geburtstagsliste(termine: List<Termin>) {
        private val nachTag: Map<MonthDay, List<Pair<String, Termin>>> = termine
            .filter { it.familie == null && !it.imPapierkorb && it.wiederholenBis == null && (it.wiederholung == null || it.wiederholung == Wiederholung.JAEHRLICH) }
            .mapNotNull { t -> Geburtstage.erkennen(t)?.let { MonthDay.from(t.beginn) to (it.name to t) } }
            .groupBy({ it.first }, { it.second })

        private fun beste(liste: List<Termin>): Termin? =
            liste.sortedWith(compareBy({ it.kopie }, { it.wiederholung == null }, { it.beginn }, { it.id })).firstOrNull()

        /** Derselbe Geburtstag: gleicher Name, gleicher Tag im Jahr. */
        fun gleicher(t: Termin): Termin? {
            val name = Geburtstage.erkennen(t)?.name ?: return null
            return beste(am(t.beginn).filter { it.first.equals(name, ignoreCase = true) }.map { it.second })
        }

        /** Vielleicht derselbe: „Nora“ und „Nora Berger“ am gleichen Tag im Jahr. */
        fun aehnlicher(t: Termin): Termin? {
            val name = Geburtstage.erkennen(t)?.name ?: return null
            val w = woerter(name)
            return beste(am(t.beginn).filter { (n, _) -> woerter(n).let { it.containsAll(w) || w.containsAll(it) } }.map { it.second })
        }

        private fun am(tag: LocalDate) = nachTag[MonthDay.from(tag)].orEmpty()

        private fun woerter(name: String) = name.lowercase().split(Regex("[^\\p{L}\\p{M}]+")).filter { it.isNotEmpty() }.toSet()
    }
}
