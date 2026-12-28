package de.gamingdoodz.familienzeit.daten

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.zone.ZoneOffsetTransitionRule

/**
 * ICS-Dateien (iCalendar, RFC 5545) lesen und schreiben, ohne Zusatzbibliothek.
 *
 * Das ist das Standardformat aller Kalender: Google, Outlook, Apple, Samsung, Cozi, TimeTree, FamilyWall …
 * Beim Schreiben kommen eigene Felder (X-FAMILIENZEIT-…) dazu, damit Personen, Bringen und Abholen
 * beim Einlesen in FamilienZeit erhalten bleiben. Andere Programme ignorieren sie.
 */
object Ics {
    const val MIME = "text/calendar"

    /** Inhalt einer ICS-Datei. */
    data class Datei(val name: String?, val termine: List<FremderTermin>)

    // ======================================================================
    // Lesen
    // ======================================================================

    /** Eine Zeile wie `DTSTART;TZID=Europe/Berlin:20261215T150000`. */
    private class Eigenschaft(val name: String, val parameter: Map<String, String>, val wert: String)

    fun lesen(text: String, zone: ZoneId = ZoneId.systemDefault()): Datei {
        val zeilen = entfalten(text)
        var name: String? = null
        var kalenderZone: ZoneId? = null
        val termine = mutableListOf<FremderTermin>()
        var aktuell: MutableList<Eigenschaft>? = null
        val alarme = mutableListOf<Eigenschaft>()
        var tiefe = 0 // Unterbereiche im Termin (VALARM …)
        for (zeile in zeilen) {
            val e = eigenschaft(zeile) ?: continue
            when {
                e.name == "BEGIN" && e.wert.equals("VEVENT", true) && aktuell == null -> {
                    aktuell = mutableListOf()
                    alarme.clear()
                    tiefe = 0
                }
                e.name == "END" && e.wert.equals("VEVENT", true) && aktuell != null -> {
                    termin(aktuell, alarme, kalenderZone ?: zone)?.let(termine::add)
                    aktuell = null
                }
                aktuell != null && e.name == "BEGIN" -> {
                    tiefe++
                    if (e.wert.equals("VALARM", true)) alarme += Eigenschaft("ALARM-BEGINN", emptyMap(), "")
                }
                aktuell != null && e.name == "END" -> tiefe = maxOf(0, tiefe - 1)
                aktuell != null && tiefe > 0 -> if (e.name == "TRIGGER") alarme += e
                aktuell != null -> aktuell += e
                e.name == "X-WR-CALNAME" -> name = wertText(e.wert).ifBlank { null }
                e.name == "X-WR-TIMEZONE" -> kalenderZone = zoneVon(e.wert.trim())
            }
        }
        return Datei(name, termine)
    }

    private fun termin(e: List<Eigenschaft>, alarme: List<Eigenschaft>, zone: ZoneId): FremderTermin? {
        fun erste(n: String) = e.firstOrNull { it.name == n }
        fun text(n: String) = erste(n)?.wert?.let(::wertText)?.trim()?.ifBlank { null }
        val startE = erste("DTSTART") ?: return null
        val start = zeit(startE, zone) ?: return null
        val ende = erste("DTEND")?.let { zeit(it, zone) }
        val dauer = erste("DURATION")?.wert?.let(::dauer)
        val ausnahmen = e.filter { it.name == "EXDATE" }.flatMap { ex ->
            ex.wert.split(',').mapNotNull { zeit(Eigenschaft(ex.name, ex.parameter, it), zone) }
        }
        val eigene = erste("X-FAMILIENZEIT-PERSONEN") != null
        // Erinnerungen: TRIGGER:-PT15M (vor dem Beginn); absolute Zeitpunkte werden umgerechnet
        val minuten = alarme.filter { it.name == "TRIGGER" }.mapNotNull { t ->
            if (t.parameter["VALUE"].equals("DATE-TIME", true)) {
                val um = zeit(t, zone)?.um ?: return@mapNotNull null
                val beginn = start.um ?: start.tag.atStartOfDay(zone)
                Duration.between(beginn, um).toMinutes().toInt()
            } else if (t.parameter["RELATED"].equals("END", true)) {
                null
            } else {
                dauer(t.wert)?.toMinutes()?.toInt()
            }
        }
        return FremderTermin(
            uid = text("UID"),
            titel = text("SUMMARY") ?: "",
            start = start,
            ende = ende,
            dauer = dauer,
            ort = text("LOCATION"),
            notiz = if (eigene) text("X-FAMILIENZEIT-NOTIZ") else text("DESCRIPTION"),
            regel = erste("RRULE")?.wert?.trim()?.ifBlank { null },
            ausnahmen = ausnahmen,
            ersetzt = erste("RECURRENCE-ID")?.let { zeit(it, zone) },
            abgesagt = text("STATUS").equals("CANCELLED", true),
            alarme = minuten.distinct(),
            personen = text("X-FAMILIENZEIT-PERSONEN")?.let(::liste).orEmpty(),
            bringt = text("X-FAMILIENZEIT-BRINGT"),
            holtAb = text("X-FAMILIENZEIT-HOLT"),
            geburtstag = erste("X-FAMILIENZEIT-GEBURTSTAG") != null,
        )
    }

    /** Fortsetzungszeilen (beginnen mit Leerzeichen oder Tab) wieder anhängen. */
    private fun entfalten(text: String): List<String> {
        val ergebnis = mutableListOf<StringBuilder>()
        for (roh in text.removePrefix("\uFEFF").split("\r\n", "\n", "\r")) {
            if ((roh.startsWith(" ") || roh.startsWith("\t")) && ergebnis.isNotEmpty()) {
                ergebnis.last().append(roh, 1, roh.length)
            } else if (roh.isNotBlank()) {
                ergebnis += StringBuilder(roh)
            }
        }
        return ergebnis.map { it.toString() }
    }

    private fun eigenschaft(zeile: String): Eigenschaft? {
        // Doppelpunkt nach Name und Parametern finden (Doppelpunkte in "…" gehören zum Parameter)
        var inAnfuehrung = false
        var trenner = -1
        for (i in zeile.indices) {
            val c = zeile[i]
            if (c == '"') inAnfuehrung = !inAnfuehrung
            if (c == ':' && !inAnfuehrung) {
                trenner = i
                break
            }
        }
        if (trenner <= 0) return null
        val teile = mutableListOf<String>()
        val kopf = zeile.substring(0, trenner)
        var anfang = 0
        inAnfuehrung = false
        for (i in kopf.indices) {
            if (kopf[i] == '"') inAnfuehrung = !inAnfuehrung
            if (kopf[i] == ';' && !inAnfuehrung) {
                teile += kopf.substring(anfang, i)
                anfang = i + 1
            }
        }
        teile += kopf.substring(anfang)
        val parameter = teile.drop(1).mapNotNull { p ->
            val g = p.indexOf('=')
            if (g <= 0) null else p.substring(0, g).uppercase() to p.substring(g + 1).trim('"')
        }.toMap()
        // Gruppen-Präfix (item1.SUMMARY) weglassen
        val name = teile[0].substringAfterLast('.').trim().uppercase()
        return Eigenschaft(name, parameter, zeile.substring(trenner + 1))
    }

    /** Zeitwert wie `20261215T150000Z`, `20261215T150000` (mit [tzid]) oder `20261215`. */
    fun zeitAus(wert: String, tzid: String?, zone: ZoneId = ZoneId.systemDefault()): FremdeZeit? =
        zeit(Eigenschaft("DTSTART", if (tzid != null) mapOf("TZID" to tzid) else emptyMap(), wert), zone)

    private fun zeit(e: Eigenschaft, zone: ZoneId): FremdeZeit? {
        val w = e.wert.trim()
        return try {
            if (e.parameter["VALUE"].equals("DATE", true) || (w.length == 8 && w.all(Char::isDigit))) {
                FremdeZeit(LocalDate.parse(w.take(8), TAG))
            } else {
                val lokal = LocalDateTime.parse(w.removeSuffix("Z").take(15), ZEIT)
                val um = when {
                    w.endsWith("Z") -> lokal.atZone(ZoneOffset.UTC)
                    e.parameter["TZID"] != null -> lokal.atZone(zoneVon(e.parameter.getValue("TZID")) ?: zone)
                    else -> lokal.atZone(zone) // "schwebende" Zeit: wie hier
                }.withZoneSameInstant(zone)
                FremdeZeit.von(um)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** TZID auflösen, auch Windows-Namen von Outlook ("W. Europe Standard Time"). */
    fun zoneVon(tzid: String): ZoneId? {
        val id = tzid.trim().removePrefix("/")
        try {
            return ZoneId.of(id)
        } catch (_: DateTimeException) {
        }
        WINDOWS_ZONEN[id]?.let { return ZoneId.of(it) }
        // z. B. "/mozilla.org/20050126_1/Europe/Berlin" oder "(UTC+01:00) Amsterdam, Berlin …"
        Regex("([A-Za-z]+/[A-Za-z_]+(?:/[A-Za-z_]+)?)$").find(id)?.let { m ->
            try {
                return ZoneId.of(m.value)
            } catch (_: DateTimeException) {
            }
        }
        if (id.contains("Berlin") || id.contains("Amsterdam") || id.contains("Wien") || id.contains("Vienna")) return ZoneId.of("Europe/Berlin")
        return null
    }

    private val WINDOWS_ZONEN = mapOf(
        "W. Europe Standard Time" to "Europe/Berlin",
        "Central Europe Standard Time" to "Europe/Budapest",
        "Romance Standard Time" to "Europe/Paris",
        "Central European Standard Time" to "Europe/Warsaw",
        "GMT Standard Time" to "Europe/London",
        "Greenwich Standard Time" to "Atlantic/Reykjavik",
        "E. Europe Standard Time" to "Europe/Chisinau",
        "FLE Standard Time" to "Europe/Kiev",
        "GTB Standard Time" to "Europe/Bucharest",
        "Turkey Standard Time" to "Europe/Istanbul",
        "Russian Standard Time" to "Europe/Moscow",
        "Eastern Standard Time" to "America/New_York",
        "Central Standard Time" to "America/Chicago",
        "Mountain Standard Time" to "America/Denver",
        "Pacific Standard Time" to "America/Los_Angeles",
        "UTC" to "UTC",
        "Coordinated Universal Time" to "UTC",
    )

    /** Dauer wie `PT1H30M`, `P1D`, `-PT15M`, `P1W`. */
    fun dauer(text: String): Duration? {
        // Android speichert Dauern oft nur in Sekunden: P3600S
        Regex("^([+-])?P(\\d+)S$").find(text.trim().uppercase())?.let { m ->
            val s = m.groupValues[2].toLong()
            return Duration.ofSeconds(if (m.groupValues[1] == "-") -s else s)
        }
        val m = Regex("^([+-])?P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?$").find(text.trim().uppercase()) ?: return null
        fun z(i: Int) = m.groupValues[i].toLongOrNull() ?: 0
        val sekunden = ((z(2) * 7 + z(3)) * 24 * 3600) + z(4) * 3600 + z(5) * 60 + z(6)
        return Duration.ofSeconds(if (m.groupValues[1] == "-") -sekunden else sekunden)
    }

    /** Text-Werte: \n, \, \; \\ zurückwandeln. */
    private fun wertText(w: String): String {
        val b = StringBuilder()
        var i = 0
        while (i < w.length) {
            val c = w[i]
            if (c == '\\' && i + 1 < w.length) {
                when (val n = w[i + 1]) {
                    'n', 'N' -> b.append('\n')
                    else -> b.append(n)
                }
                i += 2
            } else {
                b.append(c)
                i++
            }
        }
        return b.toString()
    }

    /** Kommaliste aus einem Textwert (Komma ist dort als \, geschützt, der Wert ist schon zurückgewandelt). */
    private fun liste(text: String): List<String> = text.split('|').map { it.trim() }.filter { it.isNotEmpty() }

    // ======================================================================
    // Schreiben
    // ======================================================================

    /**
     * ICS-Datei mit [termine] (Serien als Serie) und den Geburtstagen von [geburtstage].
     * [daten] liefert die Namen der Personen.
     */
    fun schreiben(
        termine: List<Termin>,
        daten: Kalenderdaten,
        kalenderName: String,
        geburtstage: List<Person> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
        jetzt: Instant = Instant.now(),
    ): String {
        val z = Zeilen()
        z.add("BEGIN:VCALENDAR")
        z.add("VERSION:2.0")
        z.add("PRODID:-//gamingdoodz//FamilienZeit//DE")
        z.add("CALSCALE:GREGORIAN")
        z.add("METHOD:PUBLISH")
        z.add("X-WR-CALNAME:" + escape(kalenderName))
        z.add("X-WR-TIMEZONE:" + zone.id)
        if (termine.any { !it.ganztaegig }) zeitzone(z, zone)
        val stempel = UTC.format(jetzt)
        for (t in termine) termin(z, t, daten, zone, stempel)
        for (p in geburtstage) {
            val g = p.geburtstag ?: continue
            z.add("BEGIN:VEVENT")
            z.add("UID:geburtstag-${p.id}@familienzeit")
            z.add("DTSTAMP:$stempel")
            z.add("SUMMARY:" + escape("Geburtstag ${p.name}"))
            z.add("DTSTART;VALUE=DATE:" + TAG.format(g))
            z.add("DTEND;VALUE=DATE:" + TAG.format(g.plusDays(1)))
            z.add("RRULE:FREQ=YEARLY")
            z.add("TRANSP:TRANSPARENT")
            z.add("X-FAMILIENZEIT-GEBURTSTAG:1")
            z.add("X-FAMILIENZEIT-PERSONEN:" + escape(p.name))
            z.add("END:VEVENT")
        }
        z.add("END:VCALENDAR")
        return z.text()
    }

    /** Ein einzelner Termin als eigene Datei, z. B. zum Weitergeben. */
    fun einzeln(termin: Termin, daten: Kalenderdaten, zone: ZoneId = ZoneId.systemDefault()): String =
        schreiben(listOf(termin), daten, termin.titel, zone = zone)

    /**
     * Ein Termin für einen QR-Code, den jede Handykamera versteht: nur Titel, Zeit, Wiederholung und Ort.
     * Namen, Notiz und Fahrten bleiben weg, weil auch Fremde den Code scannen. Uhrzeiten ohne Zeitzone („15 Uhr“, wie
     * auf einer Einladung) und keine gefalteten Zeilen: beides verstehen nicht alle Kamera-Apps.
     * [t] ist das gezeigte Vorkommen, eine Serie beginnt also mit ihm.
     */
    fun qr(t: Termin): String = buildList {
        add("BEGIN:VCALENDAR")
        add("VERSION:2.0")
        add("BEGIN:VEVENT")
        add("SUMMARY:" + escape(kurz(t.titel, 100)))
        if (t.ganztaegig) {
            add("DTSTART;VALUE=DATE:" + TAG.format(t.beginn))
            add("DTEND;VALUE=DATE:" + TAG.format(maxOf(t.ende, t.beginn).plusDays(1)))
        } else {
            val (s, e) = zeitraum(t)
            add("DTSTART:" + ZEIT.format(s))
            if (e.isAfter(s)) add("DTEND:" + ZEIT.format(e))
        }
        t.wiederholung?.let { w ->
            val bis = t.wiederholenBis?.let { ";UNTIL=" + if (t.ganztaegig) TAG.format(it) else ZEIT.format(it.atTime(23, 59, 59)) }
            add("RRULE:" + regelText(w) + bis.orEmpty())
        }
        t.ort?.let { add("LOCATION:" + escape(kurz(it, 120))) }
        add("END:VEVENT")
        add("END:VCALENDAR")
    }.joinToString("\r\n")

    /**
     * „Zum Kalender hinzufügen“ aus einer anderen App (z. B. Kamera nach dem Scannen) als Kalendertext.
     * Alles kommt von außen: Texte werden gekürzt, eine unbekannte Wiederholung fällt weg.
     */
    fun ausEinfuegen(
        titel: String?,
        ort: String?,
        notiz: String?,
        beginn: Instant,
        ende: Instant?,
        ganztaegig: Boolean,
        regel: String?,
    ): String = buildList {
        add("BEGIN:VCALENDAR")
        add("VERSION:2.0")
        add("BEGIN:VEVENT")
        add("SUMMARY:" + escape(kurz(titel.orEmpty().ifBlank { "Termin" }, 200)))
        if (ganztaegig) {
            // Android gibt ganztägige Termine als Mitternacht UTC an
            val tag = beginn.atZone(ZoneOffset.UTC).toLocalDate()
            add("DTSTART;VALUE=DATE:" + TAG.format(tag))
            ende?.atZone(ZoneOffset.UTC)?.toLocalDate()?.takeIf { it.isAfter(tag) }?.let { add("DTEND;VALUE=DATE:" + TAG.format(it)) }
        } else {
            add("DTSTART:" + UTC.format(beginn))
            ende?.takeIf { it.isAfter(beginn) }?.let { add("DTEND:" + UTC.format(it)) }
        }
        regel?.trim()?.takeIf { it.length <= 200 && it.matches(Regex("[A-Za-z0-9=;,+:-]+")) }?.let { add("RRULE:" + it.removePrefix("RRULE:")) }
        ort?.takeIf { it.isNotBlank() }?.let { add("LOCATION:" + escape(kurz(it, 200))) }
        notiz?.takeIf { it.isNotBlank() }?.let { add("DESCRIPTION:" + escape(kurz(it, 900))) }
        add("END:VEVENT")
        add("END:VCALENDAR")
    }.joinToString("\r\n")

    /** Höchstens [laenge] Zeichen, ohne ein Zeichen aus zwei Teilen (Emoji) zu zerschneiden. */
    private fun kurz(text: String, laenge: Int): String {
        val t = text.trim()
        if (t.length <= laenge) return t
        return t.take(if (t[laenge - 1].isHighSurrogate()) laenge - 1 else laenge)
    }

    /** Beginn und Ende eines Termins mit Uhrzeit; Ende um Mitternacht ist der nächste Tag. */
    private fun zeitraum(t: Termin): Pair<LocalDateTime, LocalDateTime> {
        val von = t.von!!
        val s = t.beginn.atTime(von)
        var e = maxOf(t.ende, t.beginn).atTime(t.bis ?: von)
        if (!e.isAfter(s) && t.bis == LocalTime.MIDNIGHT) e = e.plusDays(1)
        return s to e
    }

    private fun regelText(w: Wiederholung): String = "FREQ=" + when (w) {
        Wiederholung.TAEGLICH -> "DAILY"
        Wiederholung.WOECHENTLICH -> "WEEKLY"
        Wiederholung.ZWEIWOECHENTLICH -> "WEEKLY;INTERVAL=2"
        Wiederholung.MONATLICH -> "MONTHLY"
        Wiederholung.JAEHRLICH -> "YEARLY"
    }

    private fun termin(z: Zeilen, t: Termin, daten: Kalenderdaten, zone: ZoneId, stempel: String) {
        val personen = t.personen.mapNotNull { daten.person(it)?.name }
        val bringt = t.bringt?.let { daten.person(it)?.name }
        val holt = t.holtAb?.let { daten.person(it)?.name }
        z.add("BEGIN:VEVENT")
        z.add("UID:" + escape(t.id.ifBlank { "neu" }) + "@familienzeit")
        z.add("DTSTAMP:$stempel")
        t.erstelltAm?.let { z.add("CREATED:" + UTC.format(it)) }
        (t.geaendertAm ?: t.erstelltAm)?.let { z.add("LAST-MODIFIED:" + UTC.format(it)) }
        z.add("SUMMARY:" + escape(t.titel))
        if (t.ganztaegig) {
            z.add("DTSTART;VALUE=DATE:" + TAG.format(t.beginn))
            z.add("DTEND;VALUE=DATE:" + TAG.format(maxOf(t.ende, t.beginn).plusDays(1)))
            z.add("TRANSP:TRANSPARENT")
        } else {
            val tz = ";TZID=" + zone.id
            val (s, e) = zeitraum(t)
            z.add("DTSTART$tz:" + ZEIT.format(s))
            if (e.isAfter(s)) z.add("DTEND$tz:" + ZEIT.format(e))
        }
        t.wiederholung?.let { w ->
            val regel = StringBuilder(regelText(w))
            t.wiederholenBis?.let { bis ->
                // UNTIL ist bei Uhrzeit ein UTC-Zeitpunkt, bei ganztägigen ein Tag
                regel.append(";UNTIL=")
                regel.append(if (t.ganztaegig) TAG.format(bis) else UTC.format(bis.atTime(23, 59, 59).atZone(zone).toInstant()))
            }
            z.add("RRULE:$regel")
            if (t.ausgelassen.isNotEmpty()) {
                val tage = t.ausgelassen.sorted()
                if (t.ganztaegig) {
                    z.add("EXDATE;VALUE=DATE:" + tage.joinToString(",") { TAG.format(it) })
                } else {
                    z.add("EXDATE;TZID=${zone.id}:" + tage.joinToString(",") { ZEIT.format(it.atTime(t.von)) })
                }
            }
        }
        t.ort?.let { z.add("LOCATION:" + escape(it)) }
        // Beschreibung für andere Kalender: Notiz und wer dabei ist
        val beschreibung = buildList {
            t.notiz?.let(::add)
            if (personen.isNotEmpty()) add("Für: " + personen.joinToString(", "))
            if (bringt != null) add("Bringt: $bringt")
            if (holt != null) add("Holt ab: $holt")
        }.joinToString("\n")
        if (beschreibung.isNotBlank()) z.add("DESCRIPTION:" + escape(beschreibung))
        if (personen.isNotEmpty()) z.add("CATEGORIES:" + personen.joinToString(",") { escape(it) })
        // Eigene Felder für FamilienZeit: genau zurück beim Einlesen
        z.add("X-FAMILIENZEIT-PERSONEN:" + escape(personen.joinToString(" | ")))
        t.notiz?.let { z.add("X-FAMILIENZEIT-NOTIZ:" + escape(it)) }
        bringt?.let { z.add("X-FAMILIENZEIT-BRINGT:" + escape(it)) }
        holt?.let { z.add("X-FAMILIENZEIT-HOLT:" + escape(it)) }
        for (m in t.erinnerungen.distinct()) {
            // Ganztägig: Minuten vor 9 Uhr am ersten Tag (siehe Termin.erinnerungen)
            val vorBeginn = if (t.ganztaegig) m - 9 * 60 else m
            z.add("BEGIN:VALARM")
            z.add("ACTION:DISPLAY")
            z.add("DESCRIPTION:" + escape(t.titel))
            z.add("TRIGGER:" + dauerText(-vorBeginn))
            z.add("END:VALARM")
        }
        z.add("END:VEVENT")
    }

    /** Zeitzone für Programme, die TZID nicht selbst kennen (z. B. ältere Outlook-Versionen). */
    private fun zeitzone(z: Zeilen, zone: ZoneId) {
        val regeln = zone.rules
        z.add("BEGIN:VTIMEZONE")
        z.add("TZID:" + zone.id)
        val wechsel = regeln.transitionRules
        if (wechsel.isEmpty()) {
            val o = regeln.getOffset(Instant.now())
            z.add("BEGIN:STANDARD")
            z.add("DTSTART:19700101T000000")
            z.add("TZOFFSETFROM:" + versatz(o))
            z.add("TZOFFSETTO:" + versatz(o))
            z.add("END:STANDARD")
        } else {
            for (r in wechsel) {
                val tr = r.createTransition(1970)
                val sommer = tr.offsetAfter.totalSeconds > r.standardOffset.totalSeconds
                val art = if (sommer) "DAYLIGHT" else "STANDARD"
                z.add("BEGIN:$art")
                z.add("DTSTART:" + ZEIT.format(tr.dateTimeBefore))
                z.add("TZOFFSETFROM:" + versatz(tr.offsetBefore))
                z.add("TZOFFSETTO:" + versatz(tr.offsetAfter))
                z.add("RRULE:" + jaehrlich(r))
                z.add("END:$art")
            }
        }
        z.add("END:VTIMEZONE")
    }

    private fun jaehrlich(r: ZoneOffsetTransitionRule): String {
        val monat = "FREQ=YEARLY;BYMONTH=${r.month.value}"
        val tag = r.dayOfWeek ?: return "$monat;BYMONTHDAY=${r.dayOfMonthIndicator}"
        val kurz = Regel.KUERZEL.getValue(tag)
        val ab = r.dayOfMonthIndicator
        return if (ab < 0) {
            // "letzter Sonntag am oder vor dem n-ten Tag vom Monatsende"
            "$monat;BYDAY=$kurz;BYMONTHDAY=" + (ab - 6..ab).joinToString(",")
        } else {
            "$monat;BYDAY=$kurz;BYMONTHDAY=" + (ab..minOf(ab + 6, 31)).joinToString(",")
        }
    }

    private fun versatz(o: ZoneOffset): String {
        val s = o.totalSeconds
        val v = if (s < 0) "-" else "+"
        return v + "%02d%02d".format(Math.abs(s) / 3600, Math.abs(s) % 3600 / 60)
    }

    private fun dauerText(minuten: Int): String {
        val v = if (minuten < 0) "-" else ""
        val m = Math.abs(minuten)
        return when {
            m == 0 -> "PT0M"
            m % 1440 == 0 -> "${v}P${m / 1440}D"
            else -> "${v}PT" + (if (m >= 60) "${m / 60}H" else "") + (if (m % 60 != 0) "${m % 60}M" else "")
        }
    }

    private fun escape(text: String): String =
        text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n")

    /** Zeilen mit CRLF, lange Zeilen nach 75 Bytes gefaltet (ohne UTF-8-Zeichen zu zerschneiden). */
    private class Zeilen {
        private val b = StringBuilder()
        fun add(zeile: String) {
            var bytes = 0
            var erste = true
            var i = 0
            while (i < zeile.length) {
                val cp = zeile.codePointAt(i)
                val c = String(Character.toChars(cp))
                i += c.length
                val laenge = c.toByteArray(Charsets.UTF_8).size
                if (bytes + laenge > (if (erste) 75 else 74)) {
                    b.append("\r\n ")
                    bytes = 0
                    erste = false
                }
                b.append(c)
                bytes += laenge
            }
            b.append("\r\n")
        }

        fun text() = b.toString()
    }

    private val TAG = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val ZEIT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
}
