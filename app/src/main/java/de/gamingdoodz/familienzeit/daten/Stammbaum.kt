package de.gamingdoodz.familienzeit.daten

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer
import java.time.DateTimeException
import java.time.LocalDate
import java.time.MonthDay
import java.util.zip.ZipInputStream

/**
 * Geburtstage aus einer Stammbaum-Datei (GEDCOM, .ged, auch als .zip oder .gdz). So geben MyHeritage, Ancestry,
 * Findmypast, WikiTree und fast alle Ahnenprogramme einen Stammbaum heraus. Gelesen wird nur auf dem Handy, Zeile für
 * Zeile, damit auch sehr große Bäume gehen; gemerkt werden nur Name, Geburtstag und ob jemand verstorben ist.
 */
object Stammbaum {
    data class Mensch(
        /** Alle Vornamen wie im Stammbaum. */
        val vornamen: String,
        /** Rufname, falls die Datei ihn nennt. */
        val rufname: String? = null,
        /** Nachname heute (nach einer Heirat der neue, wenn er in der Datei steht). */
        val nachname: String = "",
        /** Nachname bei der Geburt, nur wenn er anders ist. */
        val geburtsname: String? = null,
        val geburt: LocalDate,
        val verstorben: Boolean = false,
        /** Sonst fehlt das Jahr und [geburt] steht nur für Tag und Monat (Kontakte, siehe [Kontakte.ohneJahr]). */
        val jahrBekannt: Boolean = true,
        /** Name genau so in den Kalender (Kontakte), sonst wird er aus Vor- und Nachnamen gebaut. */
        val anzeige: String? = null,
    )

    data class Datei(
        val menschen: List<Mensch>,
        /** So viele haben keinen vollständigen Geburtstag (nur ein Jahr, „um 1850“, gar keinen) oder keinen Vornamen. */
        val unvollstaendig: Int,
    )

    enum class Stand {
        NEU,

        /** Schon im Kalender, bekommt aber noch das Geburtsjahr. */
        ERGAENZT,

        /** Ähnlicher Name am selben Tag: danach fragt die Vorschau. */
        VIELLEICHT,

        /** Schon im Kalender, nichts zu tun. */
        DA,

        /** Hat den Geburtstag schon als Person der Familie. */
        FAMILIE,
    }

    /** Eine Zeile zum Ankreuzen. */
    data class Eintrag(
        val mensch: Mensch,
        /** So heißt der Geburtstag im Kalender. */
        val name: String,
        val stand: Stand,
        /** Verstorben oder über [HOECHSTALTER] Jahre alt: erst einmal nicht angehakt. */
        val verstorben: Boolean,
    ) {
        val waehlbar: Boolean get() = stand != Stand.DA && stand != Stand.FAMILIE
        val vorgewaehlt: Boolean get() = waehlbar && !verstorben
    }

    /** Viele Stammbäume lassen offen, ob jemand gestorben ist. Darüber lebt so gut wie niemand mehr. */
    const val HOECHSTALTER = 105L

    /** Mehr entpackt oder liest die App nicht (Schutz vor kaputten Dateien). */
    private const val HOECHSTENS_BYTES = 300L * 1024 * 1024
    private const val HOECHSTENS_MENSCHEN = 100_000
    private const val HOECHSTENS_ZEILE = 64 * 1024

    // ---------------- Lesen ----------------

    /** Null, wenn es keine Stammbaum-Datei ist. Schließt [ein] nicht. */
    fun lesen(ein: InputStream, heute: LocalDate = LocalDate.now()): Datei? {
        val b = BufferedInputStream(ein, 64 * 1024)
        val kopf = anfang(b, 4)
        if (kopf.size >= 4 && kopf[0] == 'P'.code.toByte() && kopf[1] == 'K'.code.toByte() && kopf[2].toInt() == 3) {
            val zip = ZipInputStream(b)
            // Fotos und Verzeichnisse überspringen; mehr als ein paar tausend Einträge hat kein Stammbaum
            repeat(20_000) {
                val e = zip.nextEntry ?: return null
                if (!e.isDirectory && e.name.lowercase().let { it.endsWith(".ged") || it.endsWith(".gedcom") }) {
                    return ausText(BufferedInputStream(zip, 64 * 1024), heute)
                }
            }
            return null
        }
        return ausText(b, heute)
    }

    private fun anfang(b: BufferedInputStream, n: Int): ByteArray {
        b.mark(n)
        val aus = ByteArray(n)
        var da = 0
        while (da < n) {
            val k = b.read(aus, da, n - da)
            if (k < 0) break
            da += k
        }
        b.reset()
        return aus.copyOf(da)
    }

    private fun ausText(b: BufferedInputStream, heute: LocalDate): Datei? {
        val k = anfang(b, 4).map { it.toInt() and 0xFF }
        fun ist(i: Int, wert: Int) = k.getOrNull(i) == wert
        val utf16 = when {
            ist(0, 0xFF) && ist(1, 0xFE) || (k.size == 4 && k[0] != 0 && k[1] == 0) -> Charsets.UTF_16LE
            ist(0, 0xFE) && ist(1, 0xFF) || (k.size == 4 && k[0] == 0 && k[1] != 0) -> Charsets.UTF_16BE
            else -> null
        }
        return auswerten(if (utf16 != null) zeichenZeilen(b, utf16) else byteZeilen(b), heute)
    }

    private fun zeichenZeilen(b: InputStream, zeichensatz: Charset): Sequence<String> = sequence {
        val leser = InputStreamReader(b, zeichensatz)
        val zeile = StringBuilder()
        var gelesen = 0L
        while (gelesen < HOECHSTENS_BYTES) {
            val c = leser.read()
            if (c < 0) break
            gelesen += 2
            if (c == 10 || c == 13) {
                if (zeile.isNotEmpty()) yield(zeile.toString())
                zeile.clear()
            } else if (zeile.length < HOECHSTENS_ZEILE) {
                zeile.append(c.toChar())
            }
        }
        if (zeile.isNotEmpty()) yield(zeile.toString())
    }.map { it.removePrefix("\uFEFF") }

    /**
     * Der angegebene Zeichensatz stimmt in der Praxis oft nicht. Darum je Zeile: gültiges UTF-8 ist UTF-8 (Umlaute in
     * ANSEL und Windows sind das nie), sonst ANSEL, wenn die Datei es sagt, sonst Windows.
     */
    internal fun byteZeilen(b: InputStream): Sequence<String> = sequence {
        val zeile = ByteArrayOutputStream()
        val puffer = ByteArray(64 * 1024)
        var gelesen = 0L
        var ansel = false
        fun text(): String {
            val bytes = zeile.toByteArray()
            zeile.reset()
            val s = utf8(bytes) ?: if (ansel) ansel(bytes) else String(bytes, WINDOWS)
            if (s.startsWith("1 CHAR ANSEL")) ansel = true
            return s.removePrefix("\uFEFF")
        }
        while (gelesen < HOECHSTENS_BYTES) {
            val n = b.read(puffer)
            if (n < 0) break
            gelesen += n
            for (i in 0 until n) {
                val c = puffer[i].toInt()
                if (c == 10 || c == 13) {
                    if (zeile.size() > 0) yield(text())
                } else if (zeile.size() < HOECHSTENS_ZEILE) {
                    zeile.write(c)
                }
            }
        }
        if (zeile.size() > 0) yield(text())
    }

    private val WINDOWS: Charset = Charset.forName("windows-1252")

    private fun utf8(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    /** ANSEL (ältere Programme): Akzente stehen vor dem Buchstaben. */
    private fun ansel(bytes: ByteArray): String {
        val aus = StringBuilder()
        val akzente = StringBuilder()
        for (x in bytes) {
            val c = x.toInt() and 0xFF
            val akzent = ANSEL_AKZENTE[c]
            if (akzent != null) {
                akzente.append(akzent)
                continue
            }
            aus.append(if (c < 0x80) c.toChar() else ANSEL_ZEICHEN[c] ?: '?').append(akzente)
            akzente.clear()
        }
        return Normalizer.normalize(aus, Normalizer.Form.NFC)
    }

    private val ANSEL_AKZENTE = mapOf(
        0xE0 to '\u0309', 0xE1 to '\u0300', 0xE2 to '\u0301', 0xE3 to '\u0302', 0xE4 to '\u0303', 0xE5 to '\u0304',
        0xE6 to '\u0306', 0xE7 to '\u0307', 0xE8 to '\u0308', 0xE9 to '\u030C', 0xEA to '\u030A', 0xEE to '\u030B',
        0xF0 to '\u0327', 0xF1 to '\u0328', 0xF2 to '\u0323',
    )
    private val ANSEL_ZEICHEN = mapOf(
        0xA1 to 'Ł', 0xA2 to 'Ø', 0xA3 to 'Đ', 0xA5 to 'Æ', 0xA6 to 'Œ', 0xAE to '’', 0xB1 to 'ł', 0xB2 to 'ø',
        0xB3 to 'đ', 0xB5 to 'æ', 0xB6 to 'œ', 0xB8 to 'ı', 0xC7 to 'ß', 0xCF to 'ß',
    )

    // ---------------- Auswerten ----------------

    /** „1 @I1@ INDI“, „2 DATE 5 MAR 1992“: Stufe, Kennung, Wort, Wert. */
    private val ZEILE = Regex("^\\s*(\\d{1,2})\\s+(?:@[^@]+@\\s+)?(\\w+)(?: (.*))?$")

    /** Eine Person, während ihre Zeilen gelesen werden. */
    private class Roh {
        var name: String? = null
        var vornamen: String? = null
        var nachname: String? = null
        var verheiratet: String? = null
        var rufname: String? = null
        var geburt: LocalDate? = null
        var verstorben = false
    }

    private fun auswerten(zeilen: Sequence<String>, heute: LocalDate): Datei? {
        val menschen = mutableListOf<Mensch>()
        var unvollstaendig = 0
        var erste = true
        var roh: Roh? = null
        var eins = ""
        var namen = 0
        var ehename = false

        fun fertig() {
            val r = roh ?: return
            roh = null
            val m = mensch(r)
            if (m == null || m.geburt.isAfter(heute)) unvollstaendig++ else menschen += m
        }
        for (z in zeilen) {
            if (z.isBlank()) continue
            val t = ZEILE.find(z)
            if (erste) {
                if (t == null || t.groupValues[1] != "0" || t.groupValues[2] != "HEAD") return null
                erste = false
                continue
            }
            // Umgebrochener Text ohne Stufe: gehört zu einer Notiz, die hier niemand braucht
            val (stufe, wort, roherWert) = (t ?: continue).destructured
            val wert = roherWert.trim()
            if (stufe == "0") {
                fertig()
                if (menschen.size >= HOECHSTENS_MENSCHEN) break
                if (wort == "INDI") roh = Roh()
                eins = ""
                namen = 0
                continue
            }
            val r = roh ?: continue
            if (stufe == "1") {
                eins = wort
                when (wort) {
                    "NAME" -> {
                        namen++
                        ehename = false
                        if (namen == 1) r.name = wert
                    }
                    "DEAT", "BURI", "CREM" -> if (!wert.equals("N", ignoreCase = true)) r.verstorben = true
                }
                continue
            }
            // Tiefere Stufen gehören zu Quellen und Notizen, dort stehen auch andere Daten
            if (stufe != "2") continue
            when (eins) {
                "BIRT" -> if (wort == "DATE" && r.geburt == null) r.geburt = datum(wert)
                "NAME" -> when (wort) {
                    "GIVN" -> if (namen == 1) r.vornamen = wert
                    "SURN" -> if (namen == 1) r.nachname = wert else if (ehename) r.verheiratet = r.verheiratet ?: wert
                    "_MARNM", "_MARN", "_MARNAME" -> r.verheiratet = r.verheiratet ?: wert
                    "_RUFNAME", "_RUFN", "_RUFNAM" -> r.rufname = r.rufname ?: wert
                    "TYPE" -> ehename = namen > 1 && wert.lowercase().let { it == "married" || it == "marr" }
                }
            }
        }
        if (erste) return null
        fertig()
        return Datei(menschen.distinctBy { Triple(it.vornamen.lowercase(), it.nachname.lowercase(), it.geburt) }, unvollstaendig)
    }

    private fun mensch(r: Roh): Mensch? {
        val geburt = r.geburt ?: return null
        // „Nora Maria /Berger/“: zwischen den Strichen steht der Nachname
        val ganz = r.name.orEmpty()
        val imNamen = Regex("/([^/]*)/?").find(ganz)?.groupValues?.get(1)
        val vorn = sauber(r.vornamen?.ifBlank { null } ?: ganz.substringBefore('/'))
        val nach = sauber(imNamen?.ifBlank { null } ?: r.nachname.orEmpty()).takeIf { !unbekannt(it) }.orEmpty()
        if (vorn.isEmpty() || unbekannt(vorn)) return null
        // Ältere Programme markieren den Rufnamen mit * oder Anführungszeichen
        val roheVornamen = (r.vornamen ?: "") + " " + ganz.substringBefore('/')
        val ruf = r.rufname?.ifBlank { null }
            ?: Regex("(\\p{L}[\\p{L}\\p{M}-]*)\\*").find(roheVornamen)?.groupValues?.get(1)
        // Manche schreiben bei der Heirat den ganzen Namen hin: „Nora /Herbst/“
        val ehe = r.verheiratet?.let { v -> sauber(Regex("/([^/]+)/?").find(v)?.groupValues?.get(1) ?: v) }
            ?.takeIf { it.isNotEmpty() && !unbekannt(it) && !it.equals(nach, ignoreCase = true) }
        return Mensch(
            vornamen = vorn,
            rufname = ruf?.let(::sauber)?.takeIf { it.isNotEmpty() && !it.equals(vorn, ignoreCase = true) },
            nachname = ehe ?: nach,
            geburtsname = nach.takeIf { ehe != null && it.isNotEmpty() },
            geburt = geburt,
            verstorben = r.verstorben,
        )
    }

    private fun sauber(s: String): String =
        s.replace(Regex("\\([^)]*\\)|[\"„“”][^\"„“”]*[\"„“”]"), " ").replace(Regex("[*/,<>]"), " ").replace(Regex("\\s+"), " ").trim()

    /** Platzhalter der Stammbäume für Unbekannte und für Lebende, deren Name verborgen ist. */
    private fun unbekannt(s: String): Boolean =
        s.none { it.isLetter() } || s.lowercase().trim('.', '?', ' ', '[', ']') in
            setOf("nn", "n.n", "n. n", "n n", "unbekannt", "unknown", "private", "privat", "living", "lebend", "lebt", "name")

    private val MONATE = mapOf(
        "JAN" to 1, "FEB" to 2, "MAR" to 3, "MÄR" to 3, "MRZ" to 3, "APR" to 4, "MAY" to 5, "MAI" to 5, "JUN" to 6,
        "JUL" to 7, "AUG" to 8, "SEP" to 9, "OCT" to 10, "OKT" to 10, "NOV" to 11, "DEC" to 12, "DEZ" to 12,
    )
    private val DATUM = Regex("^(\\d{1,2})\\.? ([A-Za-zÄä]{3,9})\\.? (\\d{4})$")
    private val DATUM_ZAHLEN = Regex("^(\\d{1,2})\\.\\s?(\\d{1,2})\\.\\s?(\\d{4})$")

    /** Nur ein ganzes, sicheres Datum. „ABT 1850“, „MAR 1992“ oder andere Kalender geben keinen Geburtstag. */
    internal fun datum(text: String): LocalDate? {
        val s = text.trim().replace(Regex("^(@#DGREGORIAN@|GREGORIAN)\\s*"), "").replace(Regex("\\s+"), " ")
        val (tag, monat, jahr) = DATUM.find(s)?.let { m ->
            Triple(m.groupValues[1], MONATE[m.groupValues[2].uppercase().take(3)] ?: return null, m.groupValues[3])
        } ?: DATUM_ZAHLEN.find(s)?.let { m -> Triple(m.groupValues[1], m.groupValues[2].toInt(), m.groupValues[3]) } ?: return null
        return try {
            LocalDate.of(jahr.toInt(), monat, tag.toInt())
        } catch (_: DateTimeException) {
            null
        }
    }

    // ---------------- Auswahl ----------------

    /** Alle mit Geburtstag, erst die Lebenden, jeweils nach Nachname. */
    fun eintraege(datei: Datei, daten: Kalenderdaten, heute: LocalDate = LocalDate.now()): List<Eintrag> {
        val da = if (daten.beispiel) Kalenderdaten.LEER else daten
        val liste = Ergaenzen.Geburtstagsliste(da.termine)
        val familie = da.personen.filter { it.geburtstag != null }.groupBy { MonthDay.from(it.geburtstag!!) }
        return datei.menschen.map { m ->
            val verstorben = m.verstorben || m.geburt.plusYears(HOECHSTALTER).isBefore(heute)
            val woerter = woerter("${m.vornamen} ${m.rufname.orEmpty()} ${m.nachname} ${m.geburtsname.orEmpty()}")
            val person = familie[MonthDay.from(m.geburt)].orEmpty()
                .any { p -> (p.geburtstag == m.geburt || p.geburtstag!!.year < 1900 || !m.jahrBekannt) && woerter(p.name).let { it.isNotEmpty() && woerter.containsAll(it) } }
            // Steht jemand noch mit Geburtsnamen im Kalender, ist es trotzdem derselbe
            val namen = namen(m)
            fun termin(name: String) = Termin("", Geburtstage.titel(name), m.geburt, notiz = jahrNotiz(m), wiederholung = Wiederholung.JAEHRLICH)
            val gleicher = namen.firstNotNullOfOrNull { n -> liste.gleicher(termin(n))?.let { n to it } }
            val aehnlicher = if (gleicher != null) null else namen.firstNotNullOfOrNull { n -> liste.aehnlicher(termin(n))?.let { n to it } }
            val name = gleicher?.first ?: aehnlicher?.first ?: namen.first()
            val stand = when {
                person -> Stand.FAMILIE
                gleicher != null -> if (Ergaenzen.ergaenzung(gleicher.second, termin(name)) != null) Stand.ERGAENZT else Stand.DA
                aehnlicher != null -> Stand.VIELLEICHT
                else -> Stand.NEU
            }
            Eintrag(m, name, stand, verstorben)
        }.sortedWith(
            compareBy<Eintrag> { it.verstorben }.thenBy(DEUTSCH) { it.mensch.nachname }.thenBy(DEUTSCH) { it.name }.thenBy { it.mensch.geburt },
        )
    }

    private val DEUTSCH: Comparator<String> = java.text.Collator.getInstance(java.util.Locale.GERMAN).let { c -> Comparator { a, b -> c.compare(a, b) } }

    /**
     * Mögliche Namen für den Kalender, der beste zuerst: Rufname oder bis zu zwei Vornamen („Anna Lena“ ist einer) mit
     * dem heutigen Nachnamen. Mehr als vier Wörter erkennt [Geburtstage.erkennen] nicht als Geburtstag.
     */
    private fun namen(m: Mensch): List<String> {
        if (m.anzeige != null) return listOf(m.anzeige)
        val vornamen = m.vornamen.split(" ")
        val vorn = buildList {
            m.rufname?.let(::add)
            add(vornamen.take(2).joinToString(" "))
            add(vornamen.first())
        }
        return listOfNotNull(m.nachname, m.geburtsname)
            .flatMap { n -> vorn.map { v -> "$v $n".trim() } }
            .distinct()
            .filter { it.length <= 40 && it.split(" ").size <= 4 }
            .ifEmpty { listOf(vornamen.first().take(40)) }
    }

    private fun woerter(name: String) = name.lowercase().split(Regex("[^\\p{L}\\p{M}]+")).filter { it.isNotEmpty() }.toSet()

    private fun jahrNotiz(m: Mensch): String? = if (m.jahrBekannt) "Geboren ${m.geburt.year}" else null

    /** Für [Uebernahme.umwandeln]: jährlich ab dem Tag der Geburt, das Jahr steht für das Alter in der Notiz. */
    fun fremde(gewaehlt: List<Eintrag>): List<FremderTermin> = gewaehlt.map { e ->
        FremderTermin(
            titel = Geburtstage.titel(e.name),
            start = FremdeZeit(e.mensch.geburt),
            notiz = jahrNotiz(e.mensch),
            regel = "FREQ=YEARLY",
        )
    }
}
