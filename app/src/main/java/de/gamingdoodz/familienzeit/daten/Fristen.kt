package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Eine Frist an einer wichtigen Info: TÜV, Ausweis, Versicherung, letzter Tag zum Kündigen. */
data class Frist(
    /** Letzter Tag. */
    val am: LocalDate,
    /** So viele Tage vorher meldet sich die App zum ersten Mal, [Fristen.NIE] = gar nicht. */
    val vorher: Int = Fristen.VORSCHLAG,
    /** Wiederholt sich nach so vielen Monaten (12 = jedes Jahr), 0 = einmalig. */
    val monate: Int = 0,
)

/**
 * Regeln für Fristen ohne Oberfläche: Speicherform, Reihenfolge, Texte und wann erinnert wird.
 * Eine Frist steht im Feld `frist` der Info ([Info.frist]), auf dem Server verschlüsselt wie der Titel. Getestet in FristenTest.
 */
object Fristen {
    const val NIE = -1
    /** Sechs Wochen vorher: genug Zeit für einen Termin beim TÜV oder im Bürgeramt. */
    const val VORSCHLAG = 42

    /** Wahl beim Bearbeiten. */
    val VORHER = listOf(7 to "1 Woche", 14 to "2 Wochen", 42 to "6 Wochen", 90 to "3 Monate", NIE to "Nicht")
    val TAKTE = listOf(0 to "Einmalig", 12 to "Jedes Jahr", 24 to "Alle 2 Jahre")

    /** Vorschläge für eine neue Frist: Name und üblicher Takt. */
    val VORSCHLAEGE = listOf("TÜV" to 24, "Personalausweis" to 0, "Reisepass" to 0, "Versicherung" to 12, "Handyvertrag" to 0)

    /** Zählt hier eher der letzte Tag zum Kündigen als das Ende? */
    fun kuendbar(titel: String): Boolean = Einkauf.schluessel(titel).let { t -> listOf("vertrag", "versicherung", "abo", "mitglied").any { it in t } }

    /** Speicherform „2027-03-31|42|24“. */
    fun text(f: Frist?): String = f?.let { "${it.am}|${it.vorher}|${it.monate}" }.orEmpty()

    fun lesen(text: String): Frist? {
        val teile = text.split("|")
        val am = runCatching { LocalDate.parse(teile[0]) }.getOrNull() ?: return null
        return Frist(
            am,
            teile.getOrNull(1)?.toIntOrNull()?.coerceIn(NIE, 366) ?: VORSCHLAG,
            teile.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 120) ?: 0,
        )
    }

    /** Alle Infos mit Frist, die nächste zuerst (Abgelaufenes steht damit ganz oben). */
    fun sortiert(infos: List<Info>): List<Info> =
        infos.filter { it.frist != null }.sortedWith(compareBy({ it.frist!!.am }, { Einkauf.schluessel(it.titel) }))

    /** Was jetzt ansteht: abgelaufen oder schon in der Zeit, in der die App erinnert (z. B. für die Startseite). */
    fun anstehend(infos: List<Info>, heute: LocalDate): List<Info> = sortiert(infos).filter { stehtAn(it.frist!!, heute) }

    /** Ohne Erinnerung gilt eine Woche vorher. */
    fun stehtAn(f: Frist, heute: LocalDate): Boolean =
        ChronoUnit.DAYS.between(heute, f.am) <= (if (f.vorher == NIE) 7 else f.vorher)

    // ---------------- Texte ----------------

    private val DATUM = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMANY)

    fun datum(tag: LocalDate): String = DATUM.format(tag)

    private val KURZ = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMANY)

    /** „10. Feb. 2027“, damit Rest und Datum in eine Zeile passen. */
    fun datumKurz(tag: LocalDate): String = KURZ.format(tag)

    /** „noch 6 Wochen“, „morgen“, „seit 3 Tagen abgelaufen“. */
    fun rest(am: LocalDate, heute: LocalDate): String {
        val tage = ChronoUnit.DAYS.between(heute, am)
        return when {
            tage < -1 -> "seit ${-tage} Tagen abgelaufen"
            tage == -1L -> "seit gestern abgelaufen"
            tage == 0L -> "heute"
            tage == 1L -> "morgen"
            tage < 14 -> "noch $tage Tage"
            tage < 92 -> "noch ${tage / 7} Wochen"
            tage < 730 -> "noch ${ChronoUnit.MONTHS.between(heute, am)} Monate"
            else -> "noch ${ChronoUnit.YEARS.between(heute, am)} Jahre"
        }
    }

    // ---------------- Erledigt ----------------

    /** Die nächste Frist nach „Erledigt“, null = einmalig. Liegt immer in der Zukunft, auch wenn lange nichts passiert ist. */
    fun danach(f: Frist, heute: LocalDate): Frist? {
        if (f.monate <= 0) return null
        // Immer vom ersten Tag aus rechnen, sonst wird aus dem 31. über den Februar der 28.
        return generateSequence(1L) { it + 1 }.map { f.am.plusMonths(f.monate * it) }.first { it.isAfter(heute) }.let { f.copy(am = it) }
    }

    /** Die Info nach „Erledigt“. Null = ganz weg: eine einmalige Frist ohne Nummer und Notiz hat danach nichts mehr zu sagen. */
    fun erledigt(i: Info, heute: LocalDate): Info? {
        val weiter = i.frist?.let { danach(it, heute) }
        return if (weiter == null && i.telefon.isBlank() && i.notiz.isBlank()) null else i.copy(frist = weiter)
    }

    // ---------------- Erinnern ----------------

    /** An diesen Tagen vorher meldet sich die App: wie gewählt, noch einmal eine Woche und einen Tag vorher. */
    fun stufen(f: Frist): List<Int> = if (f.vorher == NIE) emptyList() else (listOf(f.vorher) + listOf(7, 1).filter { it < f.vorher })

    /** Letzte schon erreichte Stufe, null = noch keine oder schon vorbei. */
    private fun stufe(f: Frist, heute: LocalDate): Int? {
        val tage = ChronoUnit.DAYS.between(heute, f.am)
        return if (tage < 0) null else stufen(f).lastOrNull { tage <= it }
    }

    private fun kennung(f: Frist) = "${f.am}|${f.vorher}"

    /**
     * Merker, was schon gemeldet ist: id der Info → „Frist|Stufe“. Neue und geänderte Fristen werden mit der schon
     * erreichten Stufe vorgemerkt, damit nicht gleich nach dem Eintragen eine Meldung kommt. Weggefallenes verschwindet.
     */
    fun merken(alt: Map<String, String>, infos: List<Info>, heute: LocalDate): Map<String, String> =
        sortiert(infos).associate { i ->
            val f = i.frist!!
            val bisher = alt[i.id]?.takeIf { it.startsWith(kennung(f) + "|") }
            i.id to (bisher ?: gemerkt(f, heute))
        }

    /** Merker, wenn die heutige Stufe gemeldet ist. */
    fun gemerkt(f: Frist, heute: LocalDate): String = kennung(f) + "|" + (stufe(f, heute) ?: "")

    /** Was heute zu melden ist: eine Stufe ist erreicht, die noch nicht gemerkt ist. */
    fun faellig(merker: Map<String, String>, infos: List<Info>, heute: LocalDate): List<Info> =
        sortiert(infos).filter { i ->
            val f = i.frist!!
            val alt = merker[i.id] ?: return@filter false
            stufe(f, heute) != null && alt.startsWith(kennung(f) + "|") && alt != gemerkt(f, heute)
        }

    /** Nächster Tag nach [heute], an dem eine Stufe erreicht wird. */
    fun naechsterTag(infos: List<Info>, heute: LocalDate): LocalDate? =
        sortiert(infos).flatMap { i -> stufen(i.frist!!).map { i.frist.am.minusDays(it.toLong()) } }.filter { it.isAfter(heute) }.minOrNull()
}
