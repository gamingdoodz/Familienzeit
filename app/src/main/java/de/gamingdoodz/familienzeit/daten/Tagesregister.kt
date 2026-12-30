package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Findet die Termine eines Tages, ohne alle durchzugehen: Einmalige stehen bei ihren Tagen, wöchentliche beim Wochentag,
 * jährliche beim Tag im Jahr. Was in kein Fach passt (täglich, monatlich, mehrtägige Serien, sehr lange Termine), wird
 * immer geprüft. Ein Fach ist nur eine Vorauswahl, ob der Termin wirklich an dem Tag liegt, sagt [Termin.vorkommenAm].
 */
internal class Tagesregister(private val termine: List<Termin>) {
    // Gemerkt wird die Stelle in [termine], damit die Reihenfolge gleich bleibt
    private val einmalig = HashMap<LocalDate, MutableList<Int>>()
    private val woechentlich = HashMap<DayOfWeek, MutableList<Int>>()
    private val jaehrlich = HashMap<Int, MutableList<Int>>()
    private val immer = mutableListOf<Int>()

    init {
        termine.forEachIndexed { i, t ->
            when {
                t.wiederholung == null && !t.ende.isAfter(t.beginn.plusDays(LANG)) -> {
                    var tag = t.beginn
                    while (!tag.isAfter(t.ende)) {
                        einmalig.getOrPut(tag) { ArrayList(4) } += i
                        tag = tag.plusDays(1)
                    }
                }
                t.wiederholung == null || t.mehrtaegig -> immer += i
                t.wiederholung == Wiederholung.WOECHENTLICH || t.wiederholung == Wiederholung.ZWEIWOECHENTLICH ->
                    woechentlich.getOrPut(t.beginn.dayOfWeek) { mutableListOf() } += i
                t.wiederholung == Wiederholung.JAEHRLICH -> {
                    jaehrlich.getOrPut(jahrestag(t.beginn)) { ArrayList(4) } += i
                    // Am 29. Februar begonnen: in anderen Jahren am 28.
                    if (jahrestag(t.beginn) == SCHALTTAG) jaehrlich.getOrPut(SCHALTTAG - 1) { ArrayList(4) } += i
                }
                else -> immer += i
            }
        }
    }

    /** Vorkommen am [tag], in der Reihenfolge der Termine. */
    fun am(tag: LocalDate): List<Termin> {
        val stellen = ArrayList<Int>(immer)
        einmalig[tag]?.let(stellen::addAll)
        woechentlich[tag.dayOfWeek]?.let(stellen::addAll)
        jaehrlich[jahrestag(tag)]?.let(stellen::addAll)
        stellen.sort()
        return stellen.mapNotNull { termine[it].vorkommenAm(tag) }
    }

    private fun jahrestag(tag: LocalDate): Int = tag.monthValue * 100 + tag.dayOfMonth

    private companion object {
        /** Längere einmalige Termine stehen nicht bei jedem Tag einzeln. */
        const val LANG = 60L
        const val SCHALTTAG = 229
    }
}
