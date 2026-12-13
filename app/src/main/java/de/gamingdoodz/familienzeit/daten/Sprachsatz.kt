package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * Versteht einen kurzen deutschen Satz wie „Morgen 15 Uhr Turnen Lena“ und macht daraus einen Termin.
 * Läuft ganz auf dem Handy, ohne Server und ohne fremde Dienste (getestet in SprachsatzTest).
 *
 * Erkannt werden Tag (heute, morgen, Freitag, nächste Woche Dienstag, 24.12., 3. März, in zwei Wochen, vom … bis …),
 * Uhrzeit (15 Uhr, 15:30, halb vier, viertel nach drei, von 9 bis 12, abends), Länge (für 2 Stunden), ganztägig,
 * Wiederholung (jeden Dienstag, alle 2 Wochen, täglich), Personen der Familie (auch „alle“), wer bringt und wer abholt
 * („Papa bringt, Mama holt ab“), Erinnerung („erinnere mich eine Stunde vorher“) und ein Ort („in der Turnhalle“).
 * Der Rest ist der Titel. Passt der Titel zu einer Vorlage, füllt sie alles aus, was nicht gesagt wurde.
 */
object Sprachsatz {

    enum class Art { DATUM, ZEIT, DAUER, GANZTAGS, WIEDERHOLUNG, PERSON, BRINGEN, ERINNERUNG, ORT }

    /** Erkannter Teil des Satzes (Zeichen [von] bis ausschließlich [bis]), für die farbige Anzeige. */
    data class Teil(val art: Art, val von: Int, val bis: Int)

    data class Ergebnis(
        val termin: Termin,
        val teile: List<Teil>,
        /** Benutzte Vorlage (auch ein Vorschlag aus häufigen Terminen), oder null. */
        val vorlage: Vorlage?,
        /** Es wurde ein Titel erkannt (sonst fehlt noch, worum es geht). */
        val hatTitel: Boolean,
    )

    fun verstehen(
        satz: String,
        personen: List<Person>,
        vorlagen: List<Vorlage> = emptyList(),
        jetzt: LocalDateTime = LocalDateTime.now(),
    ): Ergebnis = Leser(satz, personen, vorlagen, jetzt).lesen()

    // ---------------- Wörter ----------------

    private val EINER = listOf(
        "null", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn",
        "elf", "zwölf", "dreizehn", "vierzehn", "fünfzehn", "sechzehn", "siebzehn", "achtzehn", "neunzehn",
    )
    private val ZEHNER = mapOf(20 to "zwanzig", 30 to "dreißig", 40 to "vierzig", 50 to "fünfzig")

    /** Zahlwörter 0 bis 59 (auch „zwo“, „dreissig“). */
    private val ZAHLWOERTER: Map<String, Int> = buildMap {
        EINER.forEachIndexed { i, w -> put(w, i) }
        put("zwo", 2); put("ein", 1); put("sechszehn", 16)
        for ((z, w) in ZEHNER) {
            put(w, z)
            for (e in 1..9) put((if (e == 1) "ein" else EINER[e]) + "und" + w, z + e)
        }
        for ((k, v) in entries.map { it.key to it.value }) if (k.contains("ß")) put(k.replace("ß", "ss"), v)
        for ((k, v) in entries.map { it.key to it.value }) if (k.contains("ü")) put(k.replace("ü", "ue"), v)
    }

    /** Ordnungszahlen als Wort für Tage: „ersten“ bis „einunddreißigsten“ (auch -ter, -te). */
    private val ORDNUNGSWOERTER: Map<String, Int> = buildMap {
        for (n in 1..31) {
            val stamm = when (n) {
                1 -> "ers"; 3 -> "drit"; 7 -> "sieb"; 8 -> "ach"
                else -> ZAHLWOERTER.entries.first { it.value == n && !it.key.contains("ss") && !it.key.contains("ue") && it.key != "ein" && it.key != "zwo" }.key
            }
            val basis = if (n >= 20) stamm + "s" else stamm
            for (endung in listOf("ten", "ter", "te", "tem")) put(basis + endung, n)
        }
        for ((k, v) in entries.map { it.key to it.value }) if (k.contains("ß")) put(k.replace("ß", "ss"), v)
    }

    private val MONATE = mapOf(
        "januar" to 1, "jänner" to 1, "jan" to 1, "februar" to 2, "feber" to 2, "feb" to 2, "märz" to 3, "maerz" to 3, "mär" to 3,
        "april" to 4, "apr" to 4, "mai" to 5, "juni" to 6, "jun" to 6, "juli" to 7, "jul" to 7, "august" to 8, "aug" to 8,
        "september" to 9, "sep" to 9, "sept" to 9, "oktober" to 10, "okt" to 10, "november" to 11, "nov" to 11,
        "dezember" to 12, "dez" to 12,
    )

    private val WOCHENTAGE = mapOf(
        "montag" to DayOfWeek.MONDAY, "dienstag" to DayOfWeek.TUESDAY, "mittwoch" to DayOfWeek.WEDNESDAY,
        "donnerstag" to DayOfWeek.THURSDAY, "freitag" to DayOfWeek.FRIDAY, "samstag" to DayOfWeek.SATURDAY,
        "sonnabend" to DayOfWeek.SATURDAY, "sonntag" to DayOfWeek.SUNDAY,
    )

    enum class Tageszeit(val start: LocalTime) {
        MORGENS(LocalTime.of(8, 0)), VORMITTAGS(LocalTime.of(10, 0)), MITTAGS(LocalTime.of(12, 0)),
        NACHMITTAGS(LocalTime.of(15, 0)), ABENDS(LocalTime.of(19, 0)), NACHTS(LocalTime.of(21, 0)),
    }

    private val TAGESZEITEN = mapOf(
        "morgens" to Tageszeit.MORGENS, "früh" to Tageszeit.MORGENS, "frueh" to Tageszeit.MORGENS, "frühmorgens" to Tageszeit.MORGENS,
        "vormittags" to Tageszeit.VORMITTAGS, "mittags" to Tageszeit.MITTAGS, "nachmittags" to Tageszeit.NACHMITTAGS,
        "abends" to Tageszeit.ABENDS, "nachts" to Tageszeit.NACHTS,
    )
    private val TAGESZEIT_NOMEN = mapOf(
        "morgen" to Tageszeit.MORGENS, "vormittag" to Tageszeit.VORMITTAGS, "mittag" to Tageszeit.MITTAGS,
        "nachmittag" to Tageszeit.NACHMITTAGS, "abend" to Tageszeit.ABENDS, "nacht" to Tageszeit.NACHTS,
    )

    /** Wörter, die am Rand des Titels wegfallen. */
    private val FUELLWOERTER = setOf(
        "am", "um", "für", "fuer", "mit", "und", "von", "vom", "bis", "der", "die", "das", "den", "dem", "des", "ab",
        "bitte", "noch", "termin", "neuer", "neuen", "einen", "ein", "eine", "einer", "trag", "trage", "eintragen", "eintrag",
        "erstelle", "erstellen", "anlegen", "lege", "leg", "an", "hat", "haben", "habe", "hab", "ist", "sind", "es", "gibt",
        "zum", "zur", "beim", "im", "in", "dann", "also", "ok", "okay", "hey", "so", "gegen", "uhr", "auch", "wir", "ich",
        "er", "sie", "uns", "mich", "muss", "müssen", "soll", "sollen", "geht", "gehen", "fährt", "zu", "nach", "da", "dort",
        "sowie", "plus", "aber", "oder", "kalender", "eintragen", "einplanen", "planen", "speichern", "notieren", "merken",
        "mal", "doch", "ja", "nein", "neu", "neue", "wird", "werden", "kommt", "kommen", "will", "möchte", "möchten",
    )

    /** Ortswörter am Anfang eines Satzteils hinter dem Titel: „in der Turnhalle“, „bei Oma“. */
    private val ORTSWOERTER = setOf("in", "im", "bei", "beim", "auf", "an", "ins")
    private val ARTIKEL = setOf("der", "die", "das", "dem", "den")

    // ---------------- Lesen ----------------

    private class Wort(val text: String, val norm: String, val von: Int, val bis: Int)

    private val ZERLEGEN = Regex(
        "\\d{1,2}\\.\\d{1,2}\\.(?:\\d{4}|\\d{2})?" + // 24.12. oder 24.12.2026
            "|\\d{1,2}[:.]\\d{2}(?!\\d)" + // 15:30 oder 15.30
            "|\\d+(?:,\\d+)?\\.?" + // 15, 1,5 oder 3.
            "|[-–]" +
            "|[\\p{L}][\\p{L}\\p{N}'’]*(?:-[\\p{L}\\p{N}]+)*" +
            "|[^\\s\\p{L}\\p{N},;!?.:\\-–\"„“()]+", // Emoji und andere Zeichen bleiben im Titel
    )

    private class Leser(
        val satz: String,
        val personen: List<Person>,
        val vorlagen: List<Vorlage>,
        val jetzt: LocalDateTime,
    ) {
        val heute: LocalDate = jetzt.toLocalDate()
        val w: List<Wort> = ZERLEGEN.findAll(satz).map { m ->
            val text = m.value
            var norm = text.lowercase().replace('’', '\'')
            // Punkt am Ende weg, außer bei Datum (24.12.) und Ordnungszahl (3.)
            if (norm.endsWith(".") && !Regex("\\d{1,2}\\.(\\d{1,2}\\.(\\d{2,4})?)?").matches(norm)) norm = norm.dropLast(1)
            Wort(text, norm, m.range.first, m.range.last + 1)
        }.toList()
        val belegt = BooleanArray(w.size)
        val teile = mutableListOf<Teil>()

        var tag: LocalDate? = null
        var bisTag: LocalDate? = null
        var tagAusWiederholung = false
        var von: Pair<Int, Int>? = null
        var bis: Pair<Int, Int>? = null
        var vonSicher = false // Stunde eindeutig (z. B. 15 Uhr, 8:00 morgens)
        var bisSicher = false
        var tageszeit: Tageszeit? = null
        var dauer: Duration? = null
        var ganztags = false
        var wiederholung: Wiederholung? = null
        val wer = mutableListOf<String>()
        var bringt: String? = null
        var holtAb: String? = null
        var erinnerungen: List<Int>? = null
        var ort: String? = null

        fun n(i: Int): String = if (i in w.indices && !belegt[i]) w[i].norm else ""
        fun frei(i: Int) = i in w.indices && !belegt[i]

        fun belegen(i: Int, anzahl: Int, art: Art) {
            if (anzahl <= 0) return
            for (k in i until i + anzahl) belegt[k] = true
            teile += Teil(art, w[i].von, w[i + anzahl - 1].bis)
        }

        fun lesen(): Ergebnis {
            var i = 0
            while (i < w.size) {
                if (belegt[i]) { i++; continue }
                val schritt = listOf(this::ganztaegig, this::wiederholen, this::erinnern, this::datum, this::tageszeitLesen, this::zeit, this::laenge, this::person, this::verbVorPerson)
                    .firstNotNullOfOrNull { m -> m(i).takeIf { it > 0 } }
                i += schritt ?: 1
            }
            return zusammenbauen()
        }

        // ---------- Zahlen ----------

        fun zahl(i: Int, auchEin: Boolean = false): Int? {
            val s = n(i).removeSuffix(".")
            if (s.isEmpty()) return null
            s.toIntOrNull()?.let { return it }
            if (!auchEin && s == "ein") return null
            if (auchEin && s in setOf("eine", "einen", "einer", "einem", "ein")) return 1
            return ZAHLWOERTER[s]
        }

        // ---------- ganztägig ----------

        fun ganztaegig(i: Int): Int {
            val s = n(i)
            val anzahl = when {
                s.startsWith("ganztä") || s.startsWith("ganzta") -> 1
                s == "den" && n(i + 1).startsWith("ganze") && n(i + 2) == "tag" -> 3
                (s == "ganzen" || s == "ganzer" || s == "ganze") && n(i + 1) == "tag" -> 2
                else -> 0
            }
            if (anzahl > 0) { ganztags = true; belegen(i, anzahl, Art.GANZTAGS) }
            return anzahl
        }

        // ---------- Wiederholung ----------

        fun wiederholen(i: Int): Int {
            val s = n(i)
            fun setze(r: Wiederholung, anzahl: Int, wochentag: DayOfWeek? = null): Int {
                wiederholung = r
                if (wochentag != null && tag == null) {
                    tag = heute.with(TemporalAdjusters.nextOrSame(wochentag))
                    tagAusWiederholung = true
                }
                belegen(i, anzahl, Art.WIEDERHOLUNG)
                return anzahl
            }
            when (s) {
                "täglich", "taeglich" -> return setze(Wiederholung.TAEGLICH, 1)
                "wöchentlich", "woechentlich" -> return setze(Wiederholung.WOECHENTLICH, 1)
                "zweiwöchentlich", "vierzehntägig", "14-tägig" -> return setze(Wiederholung.ZWEIWOECHENTLICH, 1)
                "monatlich" -> return setze(Wiederholung.MONATLICH, 1)
                "jährlich", "jaehrlich" -> return setze(Wiederholung.JAEHRLICH, 1)
            }
            // montags, dienstags …
            WOCHENTAGE.entries.firstOrNull { s == it.key + "s" }?.let { return setze(Wiederholung.WOECHENTLICH, 1, it.value) }
            val jede = s in setOf("jeden", "jede", "jedes", "jeder", "immer")
            if (jede) {
                var j = i + 1
                if (s == "immer" && n(j) == "am") j++
                val t = n(j)
                when {
                    t == "tag" -> return setze(Wiederholung.TAEGLICH, j - i + 1)
                    t == "woche" -> return setze(Wiederholung.WOECHENTLICH, j - i + 1)
                    t == "monat" -> return setze(Wiederholung.MONATLICH, j - i + 1)
                    t == "jahr" -> return setze(Wiederholung.JAEHRLICH, j - i + 1)
                    (t == "zweite" || t == "zweiten") && n(j + 1) == "woche" -> return setze(Wiederholung.ZWEIWOECHENTLICH, j - i + 2)
                    (t == "zweite" || t == "zweiten") && WOCHENTAGE.containsKey(n(j + 1)) ->
                        return setze(Wiederholung.ZWEIWOECHENTLICH, j - i + 2, WOCHENTAGE[n(j + 1)])
                    WOCHENTAGE.containsKey(t) -> return setze(Wiederholung.WOECHENTLICH, j - i + 1, WOCHENTAGE[t])
                    t.endsWith("s") && WOCHENTAGE.containsKey(t.dropLast(1)) -> return setze(Wiederholung.WOECHENTLICH, j - i + 1, WOCHENTAGE[t.dropLast(1)])
                }
            }
            if (s == "alle" || s == "aller") {
                val z = zahl(i + 1)
                val einheit = n(i + 2)
                if (z == 2 && einheit.startsWith("woche")) return setze(Wiederholung.ZWEIWOECHENTLICH, 3)
                if (z == 14 && einheit.startsWith("tag")) return setze(Wiederholung.ZWEIWOECHENTLICH, 3)
                if (z == 1 && einheit.startsWith("woche")) return setze(Wiederholung.WOECHENTLICH, 3)
            }
            return 0
        }

        // ---------- Erinnerung ----------

        fun erinnern(i: Int): Int {
            val s = n(i)
            if ((s == "ohne" || s == "keine") && n(i + 1).startsWith("erinner")) {
                erinnerungen = emptyList()
                belegen(i, 2, Art.ERINNERUNG)
                return 2
            }
            var j = i
            if (s == "mit" && n(i + 1).startsWith("erinner")) j++
            if (!n(j).startsWith("erinner")) return 0
            j++
            while (n(j) in setOf("mich", "uns", "bitte", "mit", "an", "es")) j++
            val vorher = vorherLesen(j)
            if (vorher != null) {
                erinnerungen = listOf(vorher.first)
                j += vorher.second
            }
            belegen(i, j - i, Art.ERINNERUNG)
            return j - i
        }

        /** „eine Stunde vorher“, „10 Minuten davor“, „am Vortag“, „einen Tag vorher“: (Minuten, Wörter). */
        fun vorherLesen(i: Int): Pair<Int, Int>? {
            if ((n(i) == "am" && n(i + 1) == "vortag")) return 1440 to 2
            if (n(i) == "vortag" || n(i) == "vorabend") return 1440 to 1
            val m = mengeLesen(i, mitTagen = true) ?: return null
            var k = m.second
            if (n(i + k) in setOf("vorher", "davor", "früher", "frueher", "zuvor")) k++
            return m.first.toMinutes().toInt() to k
        }

        // ---------- Länge ----------

        /** „2 Stunden“, „eineinhalb Stunden“, „90 Minuten“, „eine halbe Stunde“: (Dauer, Wörter). */
        fun mengeLesen(i: Int, mitTagen: Boolean = false): Pair<Duration, Int>? {
            val s = n(i)
            var menge: Double? = null
            var k = 1
            when {
                s in setOf("eineinhalb", "anderthalb", "einhalb") -> menge = 1.5
                s.endsWith("einhalb") && ZAHLWOERTER.containsKey(s.removeSuffix("einhalb")) -> menge = ZAHLWOERTER[s.removeSuffix("einhalb")]!! + 0.5
                s == "dreiviertel" -> menge = 0.75
                s.replace(',', '.').toDoubleOrNull() != null -> menge = s.replace(',', '.').toDouble()
                zahl(i, auchEin = true) != null -> menge = zahl(i, auchEin = true)!!.toDouble()
            }
            if (menge == null) return null
            // „eine halbe Stunde“, „1 1/2“ nicht nötig
            if (n(i + k) == "halbe" || n(i + k) == "halben") { menge = 0.5; k++ }
            else if (n(i + k) == "viertel" && menge == 1.0) { menge = 0.25; k++ }
            val einheit = n(i + k)
            val min = when {
                einheit.startsWith("stunde") || einheit == "std" || einheit == "h" -> menge * 60
                einheit.startsWith("minute") || einheit == "min" || einheit == "minuten" -> menge
                einheit == "viertelstunde" -> menge * 15
                mitTagen && (einheit == "tag" || einheit == "tage" || einheit == "tagen") -> menge * 1440
                mitTagen && einheit.startsWith("woche") -> menge * 10080
                else -> return null
            }
            if (min <= 0 || min > 60 * 24 * 14) return null
            return Duration.ofMinutes(Math.round(min)) to k + 1
        }

        fun laenge(i: Int): Int {
            var j = i
            if (n(i) == "für" || n(i) == "fuer" || n(i) == "dauert" || n(i) == "dauer") j++
            val m = mengeLesen(j) ?: return 0
            var k = j - i + m.second
            // „eine Stunde vorher (erinnern)“ ist eine Erinnerung
            if (n(i + k) in setOf("vorher", "davor", "zuvor")) {
                erinnerungen = listOf(m.first.toMinutes().toInt())
                k++
                while (n(i + k).startsWith("erinner") || n(i + k) in setOf("bescheid", "sagen", "werden")) k++
                belegen(i, k, Art.ERINNERUNG)
                return k
            }
            if (m.first.toMinutes() > 24 * 60) return 0
            dauer = m.first
            belegen(i, k, Art.DAUER)
            return k
        }

        // ---------- Datum ----------

        fun datum(i: Int): Int {
            val erstes = tagLesen(i) ?: return 0
            var k = erstes.second
            var anfang = i
            // „vom 24.12. bis 28.12.“, „Montag bis Mittwoch“
            if (n(i + k) == "bis" || n(i + k) == "-" || n(i + k) == "–") {
                val zweites = tagLesen(i + k + 1, nachher = erstes.first)
                if (zweites != null && !zweites.first.isBefore(erstes.first)) {
                    bisTag = zweites.first
                    k += 1 + zweites.second
                }
            }
            if (tag == null || tagAusWiederholung) {
                tag = erstes.first
                tagAusWiederholung = false
            }
            if (anfang > 0 && (n(anfang - 1) == "vom" || n(anfang - 1) == "ab")) { anfang--; k++ }
            belegen(anfang, k, Art.DATUM)
            return k - (i - anfang)
        }

        /** Ein Tag ab Wort [i]: (Tag, Wörter). [nachher]: für „bis“, dann liegt der Tag nach diesem. */
        fun tagLesen(i: Int, nachher: LocalDate? = null): Pair<LocalDate, Int>? {
            val s = n(i)
            if (s.isEmpty()) return null
            val bezug = nachher ?: heute
            when (s) {
                "heute" -> return mitTageszeit(heute, i, 1)
                "morgen" -> return mitTageszeit(heute.plusDays(1), i, 1)
                "übermorgen", "uebermorgen" -> return mitTageszeit(heute.plusDays(2), i, 1)
                "wochenende" -> return heute.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)) to 1
            }
            // am, den, vom, zum … davor
            if (s in setOf("am", "den", "vom", "zum", "ab", "an")) {
                if (s == "am" && TAGESZEIT_NOMEN.containsKey(n(i + 1))) return null // „am Abend“
                if (s == "am" && n(i + 1) == "wochenende") return heute.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)) to 2
                val r = tagLesen(i + 1, nachher) ?: return null
                return r.first to r.second + 1
            }
            // nächste Woche (Dienstag), diese Woche Freitag, übernächste Woche
            if (s in setOf("nächste", "naechste", "kommende", "übernächste", "uebernaechste", "diese") && n(i + 1) == "woche") {
                val wochen = when (s) { "diese" -> 0L; "übernächste", "uebernaechste" -> 2L; else -> 1L }
                val montag = heute.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(wochen)
                var k = 2
                if (n(i + k) == "am") k++
                val wt = WOCHENTAGE[n(i + k)]
                return if (wt != null) montag.plusDays((wt.value - 1).toLong()) to k + 1 else montag to 2
            }
            // Wochentag mit nächsten/kommenden/diesen
            var k = 0
            var heuteErlaubt = false
            var extraWoche = false
            if (s in setOf("nächsten", "naechsten", "nächster", "kommenden", "kommender")) k = 1
            if (s in setOf("diesen", "dieser", "diese")) { k = 1; heuteErlaubt = true }
            if (s in setOf("übernächsten", "uebernaechsten")) { k = 1; extraWoche = true }
            WOCHENTAGE[n(i + k)]?.let { wt ->
                var t = if (heuteErlaubt) bezug.with(TemporalAdjusters.nextOrSame(wt)) else bezug.with(TemporalAdjusters.next(wt))
                if (extraWoche) t = t.plusWeeks(1)
                return mitTageszeit(t, i, k + 1)
            }
            if (k > 0) return null
            // in 3 Tagen, in einer Woche, in zwei Monaten
            if (s == "in") {
                val z = zahl(i + 1, auchEin = true) ?: return null
                val e = n(i + 2)
                val t = when {
                    e == "tag" || e == "tagen" -> heute.plusDays(z.toLong())
                    e.startsWith("woche") -> heute.plusWeeks(z.toLong())
                    e.startsWith("monat") -> heute.plusMonths(z.toLong())
                    e.startsWith("jahr") -> heute.plusYears(z.toLong())
                    else -> return null
                }
                return t to 3
            }
            return festesDatum(i, bezug)
        }

        /** „morgen früh“, „heute Abend“: Tageszeit gleich mitnehmen. */
        fun mitTageszeit(t: LocalDate, i: Int, k: Int): Pair<LocalDate, Int> {
            val z = TAGESZEIT_NOMEN[n(i + k)] ?: TAGESZEITEN[n(i + k)]
            if (z != null) {
                tageszeit = z
                return t to k + 1
            }
            return t to k
        }

        /** 24.12., 24.12.2026, 24. Dezember, vierundzwanzigster Dezember 2027, am 24. */
        fun festesDatum(i: Int, bezug: LocalDate): Pair<LocalDate, Int>? {
            val s = n(i)
            Regex("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4})?").matchEntire(s)?.let { m ->
                val jahr = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
                return datumAus(m.groupValues[1].toInt(), m.groupValues[2].toInt(), jahr, bezug)?.let { it to 1 }
            }
            // 24.12 ohne Punkt am Ende: nur nach am/vom/bis/den, sonst ist es eine Uhrzeit
            Regex("(\\d{1,2})\\.(\\d{1,2})").matchEntire(s)?.let { m ->
                val davor = if (i > 0) w[i - 1].norm else ""
                if (davor in setOf("am", "vom", "bis", "den", "zum", "ab")) {
                    return datumAus(m.groupValues[1].toInt(), m.groupValues[2].toInt(), null, bezug)?.let { it to 1 }
                }
                return null
            }
            val tagZahl = Regex("(\\d{1,2})\\.?").matchEntire(s)?.groupValues?.get(1)?.toInt()
                ?: ORDNUNGSWOERTER[s]
                ?: ZAHLWOERTER[s]
                ?: return null
            val monat = MONATE[n(i + 1)]
            if (monat != null) {
                val jahr = n(i + 2).toIntOrNull()?.takeIf { it in 2000..2100 }
                val d = datumAus(tagZahl, monat, jahr, bezug) ?: return null
                return d to if (jahr != null) 3 else 2
            }
            // „am 24.“ / „am vierundzwanzigsten“: Tag im Monat
            val davor = if (i > 0) w[i - 1].norm else ""
            if ((s.endsWith(".") || ORDNUNGSWOERTER.containsKey(s)) && davor in setOf("am", "den", "vom", "bis", "zum")) {
                var d = runCatching { bezug.withDayOfMonth(tagZahl) }.getOrNull() ?: return null
                if (d.isBefore(bezug)) d = runCatching { bezug.plusMonths(1).withDayOfMonth(tagZahl) }.getOrNull() ?: return null
                return d to 1
            }
            return null
        }

        fun datumAus(t: Int, m: Int, jahr: Int?, bezug: LocalDate): LocalDate? {
            if (m !in 1..12 || t !in 1..31) return null
            if (jahr != null) return runCatching { LocalDate.of(jahr, m, t) }.getOrNull()
            val d = runCatching { LocalDate.of(bezug.year, m, minOf(t, java.time.YearMonth.of(bezug.year, m).lengthOfMonth())) }.getOrNull() ?: return null
            return if (d.isBefore(bezug)) runCatching { LocalDate.of(bezug.year + 1, m, t) }.getOrNull() else d
        }

        // ---------- Tageszeit ----------

        fun tageszeitLesen(i: Int): Int {
            val s = n(i)
            TAGESZEITEN[s]?.let { tageszeit = it; belegen(i, 1, Art.ZEIT); return 1 }
            if ((s == "am" || s == "zum" || s == "gegen") && TAGESZEIT_NOMEN.containsKey(n(i + 1))) {
                tageszeit = TAGESZEIT_NOMEN[n(i + 1)]
                belegen(i, 2, Art.ZEIT)
                return 2
            }
            if (s == "in" && n(i + 1) == "der" && (n(i + 2) == "früh" || n(i + 2) == "frueh")) {
                tageszeit = Tageszeit.MORGENS
                belegen(i, 3, Art.ZEIT)
                return 3
            }
            return 0
        }

        // ---------- Uhrzeit ----------

        /** Uhrzeit ab [i]: (Stunde, Minute, Wörter, eindeutig). [nackt]: auch eine bloße Zahl. */
        fun uhrLesen(i: Int, nackt: Boolean): Uhr? {
            val s = n(i)
            if (s.isEmpty()) return null
            fun mitUhr(k: Int) = if (n(i + k) == "uhr") k + 1 else k
            // 15:30, 15.30 (Uhr)
            Regex("(\\d{1,2})[:.](\\d{2})").matchEntire(s)?.let { m ->
                val h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt()
                if (h > 23 || min > 59) return null
                return Uhr(h, min, mitUhr(1), true)
            }
            // halb vier, viertel nach drei, viertel vor vier, dreiviertel vier, viertel vier
            if (s == "halb" || s == "dreiviertel" || s == "viertel") {
                if (s == "viertel" && (n(i + 1) == "nach" || n(i + 1) == "vor")) {
                    val h = zahl(i + 2)?.takeIf { it in 0..24 } ?: return null
                    return if (n(i + 1) == "nach") Uhr(h % 24, 15, mitUhr(3), h > 12)
                    else Uhr((h + 23) % 24, 45, mitUhr(3), h > 12)
                }
                val h = zahl(i + 1)?.takeIf { it in 1..24 } ?: return null
                val min = when (s) { "halb" -> 30; "dreiviertel" -> 45; else -> 15 }
                return Uhr((h + 23) % 24, min, mitUhr(2), h > 12)
            }
            val h = zahl(i) ?: return null
            // zehn nach drei, fünf vor vier
            if ((n(i + 1) == "nach" || n(i + 1) == "vor") && h in 1..29) {
                val stunde = zahl(i + 2)?.takeIf { it in 0..24 }
                if (stunde != null) {
                    return if (n(i + 1) == "nach") Uhr(stunde % 24, h, mitUhr(3), stunde > 12)
                    else Uhr((stunde + 23) % 24, 60 - h, mitUhr(3), stunde > 12)
                }
            }
            if (h > 24) return null
            // 15 Uhr (30)
            if (n(i + 1) == "uhr") {
                val min = zahl(i + 2)?.takeIf { it in 0..59 }
                return Uhr(h % 24, min ?: 0, if (min != null) 3 else 2, h > 12 || h == 0)
            }
            if (nackt && h in 0..24) return Uhr(h % 24, 0, 1, h > 12 || h == 0)
            return null
        }

        fun zeit(i: Int): Int {
            val s = n(i)
            var j = i
            var nurBis = false
            when (s) {
                "um", "ab", "gegen", "von", "zwischen", "so" -> {
                    j++
                    if (s == "so" && n(j) == "gegen") j++
                }
                "bis" -> { j++; nurBis = true }
            }
            val vorwort = j > i
            val start = uhrLesen(j, nackt = vorwort) ?: run {
                // „15 bis 16 Uhr“, „15-16 Uhr“: bloße Zahl, wenn danach eine eindeutige Uhrzeit kommt
                if (zahl(j) == null || !(n(j + 1) == "bis" || n(j + 1) == "-" || n(j + 1) == "und")) return 0
                val danach = uhrLesen(j + 2, nackt = false) ?: return 0
                if (danach.woerter < 1) return 0
                uhrLesen(j, nackt = true)
            } ?: return 0
            var k = j - i + start.woerter
            if (nurBis) {
                bis = start.h to start.min
                bisSicher = start.sicher
                belegen(i, k, Art.ZEIT)
                return k
            }
            von = start.h to start.min
            vonSicher = start.sicher
            // bis …
            val trenner = n(i + k)
            if (trenner == "bis" || trenner == "-" || trenner == "–" || (s == "zwischen" && trenner == "und")) {
                val ende = uhrLesen(i + k + 1, nackt = true)
                if (ende != null) {
                    bis = ende.h to ende.min
                    bisSicher = ende.sicher
                    k += 1 + ende.woerter
                }
            }
            // „15 Uhr nachmittags“
            TAGESZEITEN[n(i + k)]?.let { tageszeit = it; k++ }
            belegen(i, k, Art.ZEIT)
            return k
        }

        // ---------- Personen ----------

        private val namen: List<Pair<List<String>, Person>> = personen
            .map { p -> p.name.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() } to p }
            .filter { it.first.isNotEmpty() }
            .sortedByDescending { it.first.size }

        /** Person ab Wort [i]: (Person, Wörter). Auch „Lenas“ und „Lena's“. */
        fun personLesen(i: Int): Pair<Person, Int>? {
            for ((teile, p) in namen) {
                var passt = true
                for ((k, t) in teile.withIndex()) {
                    val s = n(i + k)
                    val letztes = k == teile.lastIndex
                    if (s != t && !(letztes && (s == t + "s" || s == "$t's" || s == t + "'"))) { passt = false; break }
                }
                if (passt) return p to teile.size
            }
            return null
        }

        fun person(i: Int): Int {
            val s = n(i)
            // alle, die ganze Familie
            var alle = 0
            if (s == "alle" || s == "allen") alle = 1
            else {
                var j = i
                if (n(j) in ARTIKEL) j++
                val ganze = n(j).startsWith("ganze")
                if (ganze) j++
                if (n(j) == "familie" && (ganze || j > i || (i > 0 && w[i - 1].norm in setOf("mit", "für", "fuer")))) alle = j - i + 1
            }
            if (alle > 0 && personen.isNotEmpty()) {
                if (n(i + alle) == "zusammen") alle++
                personen.forEach { if (it.id !in wer) wer += it.id }
                belegen(i, alle, Art.PERSON)
                return alle
            }
            val (p, k) = personLesen(i) ?: return 0
            val verb = n(i + k)
            when {
                verb.startsWith("bring") || verb == "fährt" || verb == "faehrt" -> {
                    bringt = p.id
                    var m = k + 1
                    if (n(i + m) == "hin") m++
                    belegen(i, m, Art.BRINGEN)
                    return m
                }
                verb == "holt" || verb == "abholen" || verb == "abholt" -> {
                    holtAb = p.id
                    var m = k + 1
                    if (verb == "holt" && n(i + m) == "ab") m++
                    belegen(i, m, Art.BRINGEN)
                    // „Mama holt Lena ab“: das „ab“ nach Lena fällt beim Titel als Füllwort weg
                    return m
                }
            }
            if (p.id !in wer) wer += p.id
            belegen(i, k, Art.PERSON)
            return k
        }

        /** „holt Papa ab“, „bringt Mama“ (Verb vor dem Namen). */
        fun verbVorPerson(i: Int): Int {
            val s = n(i)
            val bringen = s == "bringt" || s == "bringen"
            if (!bringen && s != "holt") return 0
            val (p, k) = personLesen(i + 1) ?: return 0
            var m = 1 + k
            if (bringen) bringt = p.id else {
                holtAb = p.id
                if (n(i + m) == "ab") m++
            }
            belegen(i, m, Art.BRINGEN)
            return m
        }

        // ---------- Zusammenbauen ----------

        fun stunde(roh: Pair<Int, Int>, sicher: Boolean): LocalTime {
            var (h, m) = roh
            val z = tageszeit
            if (!sicher) {
                when {
                    (z == Tageszeit.NACHMITTAGS || z == Tageszeit.ABENDS) && h < 12 -> h += 12
                    z == Tageszeit.NACHTS && h in 6..11 -> h += 12
                    z == Tageszeit.MITTAGS && h in 1..5 -> h += 12
                    z == null && h in 1..6 -> h += 12 // „um 3“ ist bei Familienterminen fast immer nachmittags
                }
            }
            return LocalTime.of(h % 24, m)
        }

        fun titelUndOrt(): String {
            // Freie Wörter in zusammenhängende Stücke teilen
            val stuecke = mutableListOf<List<Wort>>()
            var akt = mutableListOf<Wort>()
            for ((i, wort) in w.withIndex()) {
                if (belegt[i]) {
                    if (akt.isNotEmpty()) { stuecke += akt; akt = mutableListOf() }
                } else {
                    akt += wort
                }
            }
            if (akt.isNotEmpty()) stuecke += akt

            fun ohneRand(s: List<Wort>): List<Wort> {
                var a = 0
                var b = s.size
                while (a < b && (s[a].norm in FUELLWOERTER || s[a].norm == "-" || s[a].norm == "–")) a++
                while (b > a && (s[b - 1].norm in FUELLWOERTER || s[b - 1].norm == "-" || s[b - 1].norm == "–")) b--
                return s.subList(a, b)
            }

            val titel = mutableListOf<Wort>()
            for (s in stuecke) {
                val rest = if (titel.isEmpty()) ohneRand(s) else s
                // „Turnen in der Turnhalle“, „Geburtstag bei Oma“: der Teil ab dem Ortswort ist der Ort
                val p = if (ort != null) -1 else rest.indices.firstOrNull { k ->
                    rest[k].norm in ORTSWOERTER && (titel.isNotEmpty() || rest.subList(0, k).any { it.norm !in FUELLWOERTER })
                } ?: -1
                if (p >= 0) {
                    var o = rest.drop(p + 1)
                    if (o.firstOrNull()?.norm in ARTIKEL) o = o.drop(1)
                    o = ohneRand(o)
                    if (o.isNotEmpty()) {
                        ort = satz.substring(o.first().von, o.last().bis)
                        teile += Teil(Art.ORT, rest[p].von, o.last().bis)
                        titel += ohneRand(rest.subList(0, p))
                        continue
                    }
                }
                titel += ohneRand(rest)
            }
            val text = titel.joinToString(" ") { it.text }.trim()
            return text.replaceFirstChar { it.uppercase() }
        }

        fun zusammenbauen(): Ergebnis {
            val titel = titelUndOrt()
            val vorlage = Vorlagen.passend(titel, vorlagen)
            val tagGesagt = tag != null
            val start = tag ?: heute
            var t = Entwurf.neu(start, jetzt)
            if (vorlage != null) t = vorlage.aufTermin(t)
            t = t.copy(
                titel = when {
                    vorlage != null && (titel.isBlank() || Vorlagen.schluessel(titel) == Vorlagen.schluessel(vorlage.titel)) -> vorlage.titel
                    else -> titel
                },
            )

            var vonZeit = von?.let { stunde(it, vonSicher) }
            var bisZeit = bis?.let { stunde(it, bisSicher) }
            // „bis 17“ nach „von 3“: Ende nach dem Beginn
            if (vonZeit != null && bisZeit != null && !bisZeit.isAfter(vonZeit) && !bisSicher && bisZeit.hour < 12) {
                bisZeit = bisZeit.plusHours(12).takeIf { it.isAfter(vonZeit) } ?: bisZeit
            }
            if (vonZeit == null && bisZeit == null && tageszeit != null && !ganztags) vonZeit = tageszeit!!.start

            val mitUhrzeit = !ganztags && (vonZeit != null || bisZeit != null || dauer != null || (vorlage != null && !vorlage.ganztaegig))
            if (!mitUhrzeit) {
                t = Entwurf.ganztaegig(t, true)
            } else {
                val beginn = vonZeit ?: t.von ?: LocalTime.of(10, 0)
                t = Entwurf.ganztaegig(t, false, beginn)
                t = Entwurf.beginnZeit(t, beginn)
                if (vonZeit == null && bisZeit != null) {
                    // nur „bis 17 Uhr“: eine Stunde davor beginnen
                    t = Entwurf.beginnZeit(t, bisZeit.minusHours(1))
                }
                when {
                    bisZeit != null -> t = Entwurf.endeZeit(t, bisZeit)
                    dauer != null -> t = Entwurf.laenge(t, dauer!!)
                }
                // Ohne Tag und die Uhrzeit ist heute schon vorbei: morgen
                if (!tagGesagt && t.von != null && t.beginn == heute && t.beginn.atTime(t.von).isBefore(jetzt)) {
                    t = Entwurf.beginnTag(t, heute.plusDays(1))
                }
            }
            bisTag?.let { b -> if (b.isAfter(t.beginn)) t = Entwurf.endeTag(t, b) }

            t = t.copy(
                personen = if (wer.isNotEmpty()) wer.toList() else t.personen,
                bringt = bringt ?: t.bringt,
                holtAb = holtAb ?: t.holtAb,
                ort = ort ?: t.ort,
                wiederholung = wiederholung ?: t.wiederholung,
                erinnerungen = erinnerungen ?: t.erinnerungen,
            )
            return Ergebnis(t, teile.sortedBy { it.von }, vorlage, hatTitel = t.titel.isNotBlank())
        }
    }

    private class Uhr(val h: Int, val min: Int, val woerter: Int, val sicher: Boolean)
}
