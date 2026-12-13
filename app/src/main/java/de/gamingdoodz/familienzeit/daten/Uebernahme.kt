package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Macht aus fremden Terminen (ICS-Datei, Kalender auf dem Handy) FamilienZeit-Termine.
 *
 * - Abgesagte Termine und FamilienZeit-Geburtstage (kommen von den Personen) fallen weg.
 * - Serien bleiben Serien, wenn FamilienZeit sie kennt. Wöchentlich an mehreren Tagen wird zu einer Serie pro Tag.
 *   Andere Regeln (z. B. "jeden 2. Dienstag") werden für zwei Jahre in einzelne Termine aufgelöst.
 * - Doppelte (gleicher Titel, gleicher Tag, gleiche Uhrzeit) werden nicht noch einmal angelegt.
 */
object Uebernahme {
    /** So weit in die Zukunft werden Serien aufgelöst, die FamilienZeit nicht kennt. */
    const val JAHRE_AUFLOESEN = 2L

    data class Ergebnis(
        /** Neue Termine (ohne id), bereit zum Speichern. */
        val termine: List<Termin>,
        /** Schon vorhanden, nicht noch einmal angelegt. */
        val doppelt: Int = 0,
        /** Liegt in der Vergangenheit (nur wenn [nurKommende]). */
        val vergangen: Int = 0,
        /** Serien, die in einzelne Termine aufgelöst wurden. */
        val aufgeloest: Int = 0,
        val abgesagt: Int = 0,
        val geburtstage: Int = 0,
    ) {
        val serien: Int get() = termine.count { it.wiederholung != null }
    }

    fun umwandeln(
        fremde: List<FremderTermin>,
        vorhanden: Kalenderdaten,
        /** Für wen die Termine sind, wenn die Datei es nicht selbst sagt (ids). */
        fuer: List<String> = emptyList(),
        nurKommende: Boolean = true,
        heute: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Ergebnis {
        val personNachName = vorhanden.personen.associateBy { it.name.trim().lowercase() }
        fun personId(name: String?) = name?.let { personNachName[it.trim().lowercase()]?.id }

        // Geänderte einzelne Wiederholungen: in der Serie auslassen, selbst als Einzeltermin übernehmen
        val ersetzt = fremde.filter { it.ersetzt != null && it.uid != null }.groupBy({ it.uid!! }, { it.ersetzt!!.tag })

        var vergangen = 0
        var aufgeloest = 0
        var abgesagt = 0
        var geburtstage = 0
        val neu = mutableListOf<Termin>()
        for (f in fremde) {
            if (f.abgesagt) {
                abgesagt++
                continue
            }
            if (f.geburtstag) {
                geburtstage++
                continue
            }
            val basis = basis(f, zone) ?: continue
            val personen = f.personen.mapNotNull(::personId).distinct().ifEmpty { fuer }
            val t0 = basis.copy(
                personen = personen,
                bringt = personId(f.bringt),
                holtAb = personId(f.holtAb),
                erinnerungen = erinnerungen(f, basis.ganztaegig),
            )
            val regel = if (f.ersetzt == null) Regel.lesen(f.regel, zone) else null
            if (regel == null) {
                if (nurKommende && t0.ende.isBefore(heute)) vergangen++ else neu += t0
                continue
            }
            val ausnahmen = (f.ausnahmen.map { it.tag } + ersetzt[f.uid].orEmpty()).toSet()
            val einfach = regel.einfach(t0.beginn)
            if (einfach != null) {
                val letzter = regel.letzter(t0.beginn)
                if (nurKommende && letzter != null && letzter.isBefore(heute)) {
                    vergangen++
                    continue
                }
                val dauer = ChronoUnit.DAYS.between(t0.beginn, t0.ende)
                val starts = if (einfach.wochentage.isEmpty()) listOf(t0.beginn) else einfach.wochentage.map { erster(t0.beginn, it) }
                for (s in starts.distinct().sorted()) {
                    if (letzter != null && s.isAfter(letzter)) continue
                    neu += t0.copy(
                        beginn = s,
                        ende = s.plusDays(dauer),
                        wiederholung = einfach.wiederholung,
                        wiederholenBis = letzter,
                        ausgelassen = ausnahmen.filter { !it.isBefore(s) && (letzter == null || !it.isAfter(letzter)) }.toSet(),
                    )
                }
            } else {
                // Unbekannte Regel: einzelne Termine für die nächsten zwei Jahre
                aufgeloest++
                val dauer = ChronoUnit.DAYS.between(t0.beginn, t0.ende)
                val tage = if (regel.vollstaendig) {
                    regel.vorkommen(
                        start = t0.beginn,
                        ab = if (nurKommende) heute.minusDays(dauer) else t0.beginn,
                        ende = maxOf(heute, t0.beginn).plusYears(JAHRE_AUFLOESEN),
                        ausnahmen = ausnahmen,
                    )
                } else {
                    listOf(t0.beginn).filter { !nurKommende || !it.plusDays(dauer).isBefore(heute) }
                }
                if (tage.isEmpty()) vergangen++
                tage.forEach { neu += t0.copy(beginn = it, ende = it.plusDays(dauer)) }
            }
        }

        // Doppelte weglassen: schon im Kalender oder mehrfach in der Quelle
        val schonDa = if (vorhanden.beispiel) Kalenderdaten.LEER else vorhanden
        val gesehen = HashSet<String>()
        var doppelt = 0
        val ergebnis = neu.filter { t ->
            val k = schluessel(t)
            val da = !gesehen.add(k) || schonDa.am(t.beginn).any { schluessel(it.copy(beginn = t.beginn)) == k }
            if (da) doppelt++
            !da
        }
        return Ergebnis(ergebnis, doppelt, vergangen, aufgeloest, abgesagt, geburtstage)
    }

    /** Gleicher Titel, gleicher Tag, gleiche Uhrzeit = derselbe Termin. */
    fun schluessel(t: Termin): String = t.titel.trim().lowercase() + "|" + t.beginn + "|" + (t.von ?: "")

    /** Zeiten, Titel, Ort und Notiz (ohne Personen und Wiederholung). */
    private fun basis(f: FremderTermin, zone: ZoneId): Termin? {
        val beginn: LocalDate
        var ende: LocalDate
        var von: LocalTime? = null
        var bis: LocalTime? = null
        val um = f.start.um?.withZoneSameInstant(zone)
        if (um == null) {
            beginn = f.start.tag
            ende = when {
                f.ende != null && f.ende.ganztaegig -> f.ende.tag.minusDays(1)
                f.ende != null -> f.ende.tag
                f.dauer != null -> beginn.plusDays(maxOf(0, f.dauer.toDays() - 1))
                else -> beginn
            }
        } else {
            beginn = um.toLocalDate()
            von = um.toLocalTime().withSecond(0).withNano(0)
            val e = (f.ende?.um ?: f.ende?.tag?.atStartOfDay(zone) ?: f.dauer?.let { um.plus(it) })?.withZoneSameInstant(zone)
            if (e == null || !e.isAfter(um)) {
                ende = beginn
            } else {
                ende = e.minusNanos(1).toLocalDate()
                bis = e.toLocalTime().withSecond(0).withNano(0)
                // Mehrtägig bis Mitternacht: als 23:59 am letzten Tag (eindeutig für alle Ansichten)
                if (bis == LocalTime.MIDNIGHT && ende.isAfter(beginn)) bis = LocalTime.of(23, 59)
            }
        }
        if (ende.isBefore(beginn)) ende = beginn
        // Mehr als ein Jahr lang ist kein Familientermin, sondern ein Fehler in der Quelle
        if (ChronoUnit.DAYS.between(beginn, ende) > 366) ende = beginn.plusDays(366)
        return Termin(
            id = "",
            titel = f.titel.trim().replace(Regex("\\s+"), " ").ifBlank { "Ohne Titel" }.take(120),
            beginn = beginn,
            ende = ende,
            von = von,
            bis = bis,
            ort = f.ort?.trim()?.ifBlank { null }?.take(200),
            notiz = f.notiz?.trim()?.ifBlank { null }?.take(1000),
        )
    }

    /** Fremde Alarme (Minuten relativ zum Beginn) in FamilienZeit-Erinnerungen umrechnen. */
    private fun erinnerungen(f: FremderTermin, ganztaegig: Boolean): List<Int> =
        f.alarme.mapNotNull { a ->
            // Ganztägig: Minuten vor 9 Uhr am ersten Tag; mit Uhrzeit: Minuten vor Beginn
            val m = if (ganztaegig) 9 * 60 - a else -a
            m.takeIf { it in 0..MAX_ERINNERUNG }
        }.distinct().sorted().take(5)

    private const val MAX_ERINNERUNG = 4 * 7 * 24 * 60

    private fun erster(ab: LocalDate, tag: DayOfWeek) = ab.with(TemporalAdjusters.nextOrSame(tag))
}
