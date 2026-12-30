package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay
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
 *   Wissen sie mehr als der vorhandene (Geburtsjahr, Ort, Notiz …), kommt das in [Ergebnis.ergaenzt] ([Ergaenzen]).
 * - Vielleicht Doppelte (gleicher Tag, ähnlicher Titel oder andere Uhrzeit) kommen in [Ergebnis.vielleicht]:
 *   nur dazu, wenn man sie in der Vorschau anhakt.
 * - Ein Titel, der zu lang ist, steht ganz in der Notiz.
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
        /** Vielleicht schon da: kommt nur dazu, wenn man es in der Vorschau anhakt. */
        val vielleicht: List<Paar> = emptyList(),
        /** Schon da, aber es fehlt etwas, das der Import weiß. Nicht in [doppelt] mitgezählt. */
        val ergaenzt: List<Ergaenzen.Ergaenzung> = emptyList(),
    ) {
        val serien: Int get() = termine.count { it.wiederholung != null }
    }

    /** Ein neuer Termin und der ähnliche, der schon im Kalender steht. */
    data class Paar(
        val neu: Termin,
        val vorhanden: Termin,
        /** Falls es derselbe ist: das könnte der vorhandene vom neuen bekommen. */
        val ergaenzung: Ergaenzen.Ergaenzung? = null,
    )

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
            // Ein Geburtstag bleibt immer eine jährliche Reihe ab seinem Beginn, sonst ginge das Geburtsjahr im Datum verloren
            val einfach = regel.einfach(t0.beginn)
                ?: Regel.Einfach(Wiederholung.JAEHRLICH).takeIf { regel.jedesJahr && Geburtstage.erkennen(t0) != null }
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

        // Geburtstage („Geburtstag von Nora“, „Nora Geburtstag 1992“): ein sauberer jährlicher Termin je Geburtstag
        val geordnet = Geburtstage.ordnen(neu, vorhanden.personen, heute, alle = true)
        val schonDa = if (vorhanden.beispiel) Kalenderdaten.LEER else vorhanden
        val geburtstagsliste = Ergaenzen.Geburtstagsliste(schonDa.termine)
        // „Für wen“ gilt nur für neue Termine, vorhandene bekommen Personen nur aus der Datei selbst
        fun quelle(t: Termin) = if (t.personen == fuer) t.copy(personen = emptyList()) else t
        var doppelt = geordnet.doppelt.size
        val ergaenzt = LinkedHashMap<String, Ergaenzen.Ergaenzung>()
        val gesehen = HashMap<String, Int>()
        val ohneDoppelte = mutableListOf<Termin>()
        for (t in geordnet.behalten) {
            val k = schluessel(t)
            val da = geburtstagsliste.gleicher(t) ?: vorhandener(t, k, schonDa)
            if (da != null) {
                val bisher = ergaenzt[da.id]
                val e = if (bisher != null) Ergaenzen.dazu(bisher, quelle(t)) else Ergaenzen.ergaenzung(da, quelle(t))
                if (e != null) ergaenzt[da.id] = e
                if (e == null || bisher != null) doppelt++
                continue
            }
            // Zweimal im selben Import (z. B. aus zwei Kalendern): einer bleibt und bekommt, was nur beim anderen steht
            val stelle = gesehen[k]
            if (stelle != null) {
                ohneDoppelte[stelle] = Ergaenzen.fuellen(ohneDoppelte[stelle], t)
                doppelt++
                continue
            }
            gesehen[k] = ohneDoppelte.size
            ohneDoppelte += t
        }
        val vielleicht = mutableListOf<Paar>()
        val ergebnis = ohneDoppelte.filter { t ->
            val aehnlich = geburtstagsliste.aehnlicher(t) ?: aehnlicherVorhanden(t, schonDa)
            if (aehnlich != null) {
                val gespeichert = schonDa.termin(aehnlich.id) ?: aehnlich
                vielleicht += Paar(t, aehnlich, Ergaenzen.ergaenzung(gespeichert, quelle(t)))
            }
            aehnlich == null
        }
        return Ergebnis(ergebnis, doppelt, vergangen, aufgeloest, abgesagt, geburtstage, vielleicht, ergaenzt.values.sortedBy { (Countdown.naechstes(it.nachher, heute) ?: it.nachher).beginn })
    }

    /** Der gespeicherte Termin mit gleichem Titel, Tag und Uhrzeit, am liebsten einer, der sich ergänzen lässt. */
    private fun vorhandener(t: Termin, k: String, vorhanden: Kalenderdaten): Termin? =
        vorhanden.amRoh(t.beginn)
            .filter { schluessel(it.copy(beginn = t.beginn)) == k }
            .minByOrNull { (if (it.kopie || it.familie != null) 2 else 0) + (if (it.wiederholung != t.wiederholung) 1 else 0) }
            ?.let { vorhanden.termin(it.id) ?: it }

    /**
     * Für die Vorschau: Serien mit ihrem nächsten Termin (Geburtstage nicht im Geburtsjahr), Geburtstage mit Name und
     * Alter („Nora wird 34“), nach Datum sortiert.
     */
    fun vorschau(termine: List<Termin>, heute: LocalDate = LocalDate.now()): List<Termin> =
        termine.map { t -> Geburtstage.dekorieren((if (t.wiederholung != null) Countdown.naechstes(t, heute) else null) ?: t) }
            .sortedWith(compareBy({ it.beginn }, { it.von }, { it.titel }))

    /** Ein Termin am selben Tag, der vielleicht derselbe ist (exakt gleiche sind vorher schon aussortiert). */
    fun aehnlicherVorhanden(t: Termin, vorhanden: Kalenderdaten): Termin? =
        vorhanden.amRoh(t.beginn)
            .filter { !it.imPapierkorb }
            .firstOrNull { vielleichtGleich(t, it) }
            ?: gleicheReihe(t, vorhanden)

    /** Jährliche Reihe mit gleichem Titel am gleichen Tag, die später beginnt (z. B. 1970 statt im richtigen Jahr). */
    private fun gleicheReihe(t: Termin, vorhanden: Kalenderdaten): Termin? {
        if (t.wiederholung != Wiederholung.JAEHRLICH) return null
        val titel = vergleichbar(t.titel).ifEmpty { return null }
        return vorhanden.termine.firstOrNull {
            it.wiederholung == Wiederholung.JAEHRLICH && !it.imPapierkorb && it.beginn.isAfter(t.beginn) &&
                MonthDay.from(it.beginn) == MonthDay.from(t.beginn) && vergleichbar(it.titel) == titel
        }
    }

    /**
     * Gleicher Tag und
     * - gleicher Titel, egal welche Uhrzeit, oder
     * - ähnlicher Titel („Zahnarzt“ / „Zahnarzt Lena“, „Fussball“ / „Fußball“, kleiner Tippfehler)
     *   und ähnliche Zeit (beide ganztägig oder höchstens 90 Minuten auseinander).
     */
    fun vielleichtGleich(a: Termin, b: Termin): Boolean {
        val x = vergleichbar(a.titel)
        val y = vergleichbar(b.titel)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y) return true
        val zeitNah = when {
            a.von == null && b.von == null -> true
            a.von != null && b.von != null -> kotlin.math.abs(a.von.toSecondOfDay() - b.von.toSecondOfDay()) <= 90 * 60
            else -> false
        }
        return zeitNah && aehnlicherTitel(x, y)
    }

    /** Kleinbuchstaben, ß/Umlaute vereinheitlicht, nur Buchstaben und Ziffern mit einfachen Leerzeichen. */
    private fun vergleichbar(titel: String): String =
        titel.lowercase()
            .replace("ß", "ss").replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun aehnlicherTitel(x: String, y: String): Boolean {
        // Alle Wörter des kürzeren stecken im längeren („zahnarzt“ in „zahnarzt lena“)
        val wx = x.split(" ").toSet()
        val wy = y.split(" ").toSet()
        val (kurz, lang) = if (wx.size <= wy.size) wx to wy else wy to wx
        if (kurz.joinToString("").length >= 4 && lang.containsAll(kurz)) return true
        // Kleiner Tippfehler: höchstens 1 Zeichen anders, ab 8 Zeichen höchstens 2
        val kuerzer = minOf(x.length, y.length)
        if (kuerzer < 4) return false
        return abstand(x, y) <= if (kuerzer >= 8) 2 else 1
    }

    /** Levenshtein-Abstand. */
    private fun abstand(a: String, b: String): Int {
        var vorher = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val jetzt = IntArray(b.length + 1)
            jetzt[0] = i
            for (j in 1..b.length) {
                jetzt[j] = minOf(vorher[j] + 1, jetzt[j - 1] + 1, vorher[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            vorher = jetzt
        }
        return vorher[b.length]
    }

    /** Gleicher Titel, gleicher Tag, gleiche Uhrzeit = derselbe Termin. */
    fun schluessel(t: Termin): String = t.titel.trim().lowercase() + "|" + t.beginn + "|" + (t.von ?: "")

    /** Zeiten, Titel, Ort und Notiz (ohne Personen und Wiederholung). */
    private fun basis(fremd: FremderTermin, zone: ZoneId): Termin? {
        val f = ganzeTage(fremd, zone)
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
        val titel = f.titel.trim().replace(Regex("\\s+"), " ").ifBlank { "Ohne Titel" }
        val notiz = f.notiz?.trim()?.ifBlank { null }
        return Termin(
            id = "",
            titel = titel.take(TITEL_LAENGE),
            beginn = beginn,
            ende = ende,
            von = von,
            bis = bis,
            ort = f.ort?.trim()?.ifBlank { null }?.take(200),
            notiz = (if (titel.length > TITEL_LAENGE) listOfNotNull(titel, notiz).joinToString("\n\n") else notiz)?.take(1000),
        )
    }

    /**
     * Manche Kalender (z. B. Outlook) schreiben ganze Tage als Zeitpunkte, Geburtstage von früher sogar mit Sommerzeit in
     * Jahren, in denen es keine gab: dann beginnt der Tag hier um 23 oder 1 Uhr. Nur jährliche Reihen vor 1980.
     */
    private fun ganzeTage(f: FremderTermin, zone: ZoneId): FremderTermin {
        val um = f.start.um?.withZoneSameInstant(zone) ?: return f
        if (um.year >= SOMMERZEIT_AB || Regel.lesen(f.regel, zone)?.frequenz != Regel.Frequenz.JAEHRLICH) return f
        val ende = f.ende?.um ?: f.dauer?.let { um.plus(it) } ?: return f
        val minuten = ChronoUnit.MINUTES.between(um, ende)
        val mitte = um.plusHours(12)
        val abstand = ChronoUnit.MINUTES.between(mitte.toLocalDate().atStartOfDay(zone), um)
        if (minuten <= 0 || minuten % (24 * 60) != 0L || abstand !in -60..60) return f
        val tag = mitte.toLocalDate()
        return f.copy(start = FremdeZeit(tag), ende = FremdeZeit(tag.plusDays(minuten / (24 * 60))), dauer = null)
    }

    /** Seit 1980 gibt es in Deutschland die Sommerzeit. */
    private const val SOMMERZEIT_AB = 1980

    /** So lang darf ein Titel sein (auch auf dem Server). */
    private const val TITEL_LAENGE = 120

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
