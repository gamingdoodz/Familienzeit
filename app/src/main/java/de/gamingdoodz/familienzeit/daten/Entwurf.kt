package de.gamingdoodz.familienzeit.daten

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Regeln für das Formular "Termin anlegen und bearbeiten", ohne Oberfläche (getestet in EntwurfTest).
 * Beginn und Ende bleiben immer stimmig: Wer den Beginn verschiebt, verschiebt das Ende mit.
 */
object Entwurf {
    /** Vorschlag für Erinnerungen: 15 Minuten vorher, ganztägig am Tag um 9 Uhr. */
    const val ERINNERUNG_UHRZEIT = 15
    const val ERINNERUNG_GANZTAGS = 0

    /** Was neue Termine bekommen (Einstellung „Standard-Erinnerung“, leer = keine). */
    @Volatile var vorschlagUhrzeit: List<Int> = listOf(ERINNERUNG_UHRZEIT)
    @Volatile var vorschlagGanztags: List<Int> = listOf(ERINNERUNG_GANZTAGS)

    /** Neuer Termin am [tag]: heute zur nächsten vollen Stunde, sonst um 10 Uhr, eine Stunde lang. */
    fun neu(tag: LocalDate, jetzt: LocalDateTime = LocalDateTime.now()): Termin {
        var beginn = if (tag == jetzt.toLocalDate()) jetzt.truncatedTo(ChronoUnit.HOURS).plusHours(1) else tag.atTime(10, 0)
        // Kurz vor Mitternacht: lieber morgen früh
        if (beginn.toLocalDate() != tag && tag == jetzt.toLocalDate()) beginn = tag.plusDays(1).atTime(9, 0)
        val ende = beginn.plusHours(1)
        return Termin(
            id = "",
            titel = "",
            beginn = beginn.toLocalDate(),
            ende = ende.toLocalDate().let { if (ende.toLocalTime() == LocalTime.MIDNIGHT) beginn.toLocalDate() else it },
            von = beginn.toLocalTime(),
            bis = ende.toLocalTime(),
            erinnerungen = vorschlagUhrzeit,
        )
    }

    private fun start(t: Termin): LocalDateTime = t.beginn.atTime(t.von ?: LocalTime.MIDNIGHT)

    private fun schluss(t: Termin): LocalDateTime {
        val bis = t.bis ?: return start(t)
        if (bis == LocalTime.MIDNIGHT && !t.mehrtaegig) return t.beginn.plusDays(1).atStartOfDay()
        return t.ende.atTime(bis)
    }

    /** Dauer eines Termins mit Uhrzeit (mindestens 0). */
    fun dauer(t: Termin): Duration = Duration.between(start(t), schluss(t)).let { if (it.isNegative) Duration.ZERO else it }

    private fun mitZeiten(t: Termin, s: LocalDateTime, e: LocalDateTime): Termin {
        val endeTag = if (e.toLocalTime() == LocalTime.MIDNIGHT && e.toLocalDate().isAfter(s.toLocalDate())) e.toLocalDate().minusDays(1) else e.toLocalDate()
        return t.copy(beginn = s.toLocalDate(), von = s.toLocalTime(), ende = maxOf(endeTag, s.toLocalDate()), bis = e.toLocalTime())
    }

    /** Anderer erster Tag: Ende rutscht mit (gleiche Länge). */
    fun beginnTag(t: Termin, tag: LocalDate): Termin {
        if (t.ganztaegig) {
            val tage = ChronoUnit.DAYS.between(t.beginn, t.ende)
            return t.copy(beginn = tag, ende = tag.plusDays(tage))
        }
        val d = dauer(t)
        val s = tag.atTime(t.von!!)
        return mitZeiten(t, s, s.plus(d))
    }

    /** Andere Anfangszeit: Ende rutscht mit (gleiche Länge). */
    fun beginnZeit(t: Termin, zeit: LocalTime): Termin {
        val d = dauer(t)
        val s = t.beginn.atTime(zeit)
        return mitZeiten(t, s, s.plus(d))
    }

    /** Anderer letzter Tag. Liegt er vor dem Beginn, wird er der Beginn. */
    fun endeTag(t: Termin, tag: LocalDate): Termin {
        val neu = t.copy(ende = maxOf(tag, t.beginn))
        if (neu.ganztaegig) return neu
        // Ende darf nicht vor dem Beginn liegen
        return if (!schluss(neu).isAfter(start(neu))) mitZeiten(neu, start(neu), start(neu).plusHours(1)) else neu
    }

    /** Andere Endzeit. Liegt sie am selben Tag vor dem Beginn, endet der Termin am nächsten Tag. */
    fun endeZeit(t: Termin, zeit: LocalTime): Termin {
        val neu = t.copy(bis = zeit)
        if (schluss(neu).isAfter(start(neu))) return neu
        return mitZeiten(t, start(t), t.ende.plusDays(1).atTime(zeit).let { if (it.isAfter(start(t))) it else start(t).plusHours(1) })
    }

    /** Schnell eine Länge wählen (z. B. 30 Min., 1 Std.). */
    fun laenge(t: Termin, d: Duration): Termin = if (t.ganztaegig) t else mitZeiten(t, start(t), start(t).plus(d))

    /** Ganztägig an oder aus. Erinnerungen werden passend umgestellt, wenn sie noch dem Vorschlag entsprechen. */
    fun ganztaegig(t: Termin, an: Boolean, vorher: LocalTime? = null): Termin {
        if (an == t.ganztaegig) return t
        return if (an) {
            t.copy(
                von = null,
                bis = null,
                erinnerungen = if (t.erinnerungen == vorschlagUhrzeit) vorschlagGanztags else t.erinnerungen.filter { it % 1440 == 0 },
            )
        } else {
            val von = vorher ?: LocalTime.of(10, 0)
            val s = t.beginn.atTime(von)
            mitZeiten(
                t.copy(
                    erinnerungen = if (t.erinnerungen == vorschlagGanztags) vorschlagUhrzeit else t.erinnerungen,
                ),
                s,
                t.ende.atTime(von).plusHours(1).let { if (it.isAfter(s)) it else s.plusHours(1) },
            )
        }
    }

    /** Jährlicher Termin, der früher begonnen hat (z. B. im Geburtsjahr): das nächste Mal ab [heute]. Sonst unverändert. */
    fun naechstesMal(t: Termin, heute: LocalDate): Termin {
        if (t.wiederholung != Wiederholung.JAEHRLICH || !t.ende.isBefore(heute)) return t
        val jahre = (heute.year - t.beginn.year).toLong()
        val tag = t.beginn.plusYears(jahre).let { if (it.isBefore(heute)) t.beginn.plusYears(jahre + 1) else it }
        return t.copy(beginn = tag, ende = tag.plusDays(ChronoUnit.DAYS.between(t.beginn, t.ende)))
    }

    /** Fertig zum Speichern: Leerzeichen weg, leere Felder als null, Bringt/Holt nur aus der Familie. */
    fun aufraeumen(t: Termin, personen: Set<String>): Termin = t.copy(
        titel = t.titel.trim(),
        ort = t.ort?.trim()?.ifBlank { null },
        notiz = t.notiz?.trim()?.ifBlank { null },
        personen = t.personen.filter { it in personen }.distinct(),
        bringt = t.bringt?.takeIf { it in personen },
        holtAb = t.holtAb?.takeIf { it in personen },
        wiederholenBis = if (t.wiederholung == null) null else t.wiederholenBis?.takeIf { !it.isBefore(t.beginn) },
        ausgelassen = if (t.wiederholung == null) emptySet() else t.ausgelassen,
        erinnerungen = t.erinnerungen.distinct().sorted(),
    ).let { neu ->
        // „Alle außer …“ ohne gültige Person heißt: alle sehen ihn
        val ohne = neu.verborgenVor.filter { it in personen }.distinct()
        val mit = neu.nurFuer.filter { it in personen }.distinct()
        when {
            // „Nur für …“ ohne Person: lieber zu eng (nur ich) als für alle
            neu.sicht == Sicht.NUR_FUER && mit.isEmpty() -> neu.copy(sicht = Sicht.NUR_ICH, verborgenVor = emptyList(), nurFuer = emptyList())
            neu.sicht == Sicht.NUR_FUER -> neu.copy(verborgenVor = emptyList(), nurFuer = mit)
            neu.sicht != Sicht.OHNE -> neu.copy(verborgenVor = emptyList(), nurFuer = emptyList())
            ohne.isEmpty() -> neu.copy(sicht = Sicht.ALLE, verborgenVor = emptyList(), nurFuer = emptyList())
            else -> neu.copy(verborgenVor = ohne, nurFuer = emptyList())
        }
    }

    /**
     * Nur ein Vorkommen einer Serie ändern: Die Serie lässt den Tag aus, das geänderte Vorkommen
     * wird ein eigener Termin ohne Wiederholung. Gibt (Serie, neuer Einzeltermin) zurück.
     */
    fun nurDieses(serie: Termin, tag: LocalDate, geaendert: Termin): Pair<Termin, Termin> =
        serie.copy(ausgelassen = serie.ausgelassen + tag) to
            geaendert.copy(id = "", wiederholung = null, wiederholenBis = null, ausgelassen = emptySet())

    /** Ab einem Vorkommen alles ändern: alte Serie endet am Vortag, ab [tag] gilt die neue. */
    fun abHier(serie: Termin, tag: LocalDate, geaendert: Termin): Pair<Termin, Termin> =
        serie.copy(wiederholenBis = tag.minusDays(1)) to
            geaendert.copy(id = "", ausgelassen = geaendert.ausgelassen.filter { !it.isBefore(tag) }.toSet())
}
