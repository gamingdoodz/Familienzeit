package de.gamingdoodz.familienzeit.daten

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.time.DateTimeException
import java.time.LocalDate
import java.time.MonthDay

/**
 * Geburtstage aus Kontakten. Entweder die Auswahl von Android ([ausEreignissen]) oder eine Kontaktdatei ([lesen]:
 * vCard 2.1 bis 4.0, wie sie beim Teilen und Exportieren entsteht). Gemerkt werden nur Name und Geburtstag. Das
 * Ergebnis geht wie ein [Stammbaum] weiter: Auswahl, Vorschau, ergänzen.
 */
object Kontakte {
    /** Ein Datum an einem Kontakt, so wie es im Adressbuch steht. */
    data class Ereignis(val kontakt: String, val name: String?, val datum: String?, val geburtstag: Boolean)

    // ---------------- Auswahl von Android ----------------

    fun ausEreignissen(ereignisse: List<Ereignis>, heute: LocalDate = LocalDate.now()): Stammbaum.Datei =
        zusammen(
            ereignisse.groupBy { it.kontakt }.values.map { liste ->
                liste.firstNotNullOfOrNull { it.name } to liste.filter { it.geburtstag }.mapNotNull { it.datum }
            },
            heute,
        )

    // ---------------- Kontaktdatei ----------------

    /** Null, wenn es keine Kontaktdatei ist. Schließt [ein] nicht. */
    fun lesen(ein: InputStream, heute: LocalDate = LocalDate.now()): Stammbaum.Datei? {
        val kontakte = mutableListOf<Pair<String?, List<String>>>()
        var erste = true
        var name: String? = null
        var teile: String? = null
        val daten = mutableListOf<String>()
        for (f in felder(Stammbaum.byteZeilen(BufferedInputStream(ein, 64 * 1024)))) {
            val anfang = f.name == "BEGIN" && f.wert.trim().equals("VCARD", ignoreCase = true)
            if (erste && !anfang) return null
            erste = false
            when (f.name) {
                "BEGIN" -> {
                    name = null
                    teile = null
                    daten.clear()
                }
                "FN" -> name = name ?: f.text().ifBlank { null }
                // Nachname;Vorname;weitere Vornamen
                "N" -> teile = f.wert().split(Regex("(?<!\\\\);")).let { t -> listOfNotNull(t.getOrNull(1), t.getOrNull(2), t[0]) }
                    .joinToString(" ") { ohneMaske(it) }.trim().ifBlank { null }
                "BDAY" -> daten += f.text()
                "END" -> if (kontakte.size < HOECHSTENS) kontakte += (name ?: teile) to daten.toList()
            }
        }
        return if (erste) null else zusammen(kontakte, heute)
    }

    private class Feld(val name: String, val angaben: String, val wert: String) {
        val qp = angaben.contains("QUOTED-PRINTABLE", ignoreCase = true)

        fun wert(): String = if (qp) entschluesselt(wert, angaben) else wert
        fun text(): String = ohneMaske(wert()).trim()
    }

    /** Umgebrochene Zeilen zusammensetzen: Leerzeichen am Anfang, bei Quoted-Printable ein „=“ am Ende. */
    private fun felder(zeilen: Sequence<String>): Sequence<Feld> = sequence {
        var bisher: StringBuilder? = null
        var weich = false
        for (z in zeilen) {
            val b = bisher
            if (b != null && weich) {
                b.setLength(b.length - 1)
                b.append(z)
                weich = z.endsWith("=")
                continue
            }
            if (b != null && (z.startsWith(" ") || z.startsWith("\t"))) {
                // Fotos sind lang und werden nicht gebraucht
                if (b.length < 4000) b.append(z, 1, z.length)
                continue
            }
            if (b != null) feld(b)?.let { yield(it) }
            bisher = StringBuilder(z)
            weich = z.endsWith("=") && z.substringBefore(':').contains("QUOTED-PRINTABLE", ignoreCase = true)
        }
        bisher?.let(::feld)?.let { yield(it) }
    }

    /** „item1.BDAY;VALUE=date:1992-03-05“: Name ohne Gruppe, Angaben, Wert. */
    private fun feld(zeile: CharSequence): Feld? {
        var anfuehrung = false
        val trenner = zeile.indexOfFirst { c ->
            if (c == '"') anfuehrung = !anfuehrung
            c == ':' && !anfuehrung
        }
        if (trenner <= 0) return null
        val kopf = zeile.substring(0, trenner)
        return Feld(
            name = kopf.substringBefore(';').substringAfterLast('.').trim().uppercase(),
            angaben = kopf.substringAfter(';', ""),
            wert = zeile.substring(trenner + 1),
        )
    }

    private fun entschluesselt(s: String, angaben: String): String {
        val aus = ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val zahl = if (s[i] == '=' && i + 2 < s.length) s.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (zahl != null) {
                aus.write(zahl)
                i += 3
            } else {
                aus.write(s[i].toString().toByteArray())
                i++
            }
        }
        val satz = Regex("(?i)CHARSET=\"?([\\w-]+)").find(angaben)?.groupValues?.get(1)
        return String(aus.toByteArray(), runCatching { Charset.forName(satz ?: "UTF-8") }.getOrDefault(Charsets.UTF_8))
    }

    private fun ohneMaske(s: String): String = s.replace(Regex("\\\\[nN]"), " ").replace(Regex("\\\\(.)"), "$1")

    // ---------------- Gemeinsam ----------------

    /** Mehr hat kein Adressbuch (Schutz vor kaputten Dateien). */
    private const val HOECHSTENS = 20_000

    /** Je Kontakt Name und Geburtstage. Aus mehreren Konten steht er oft doppelt da, einmal ohne Jahr: das mit Jahr zählt. */
    private fun zusammen(kontakte: List<Pair<String?, List<String>>>, heute: LocalDate): Stammbaum.Datei {
        var unvollstaendig = 0
        val menschen = kontakte.mapNotNull { (roh, daten) ->
            val tag = daten.mapNotNull { datum(it, heute) }.let { d -> d.firstOrNull { it.second } ?: d.firstOrNull() }
            val name = roh?.let(Geburtstage::kontaktname)
            if (tag == null || name == null) {
                unvollstaendig++
                null
            } else {
                Stammbaum.Mensch(vornamen = roh.trim(), geburt = tag.first, jahrBekannt = tag.second, anzeige = name)
            }
        }
        return Stammbaum.Datei(
            menschen.sortedByDescending { it.jahrBekannt }.distinctBy { it.anzeige!!.lowercase() to MonthDay.from(it.geburt) },
            unvollstaendig,
        )
    }

    private val GANZ = Regex("^(\\d{4})-?(\\d{2})-?(\\d{2})(?:[T ].*)?$")
    private val OHNE_JAHR = Regex("^--(\\d{2})-?(\\d{2})(?:[T ].*)?$")

    /**
     * Tag und ob das Jahr stimmt. Adressbücher schreiben „1992-03-05“, „19920305“, ohne Jahr „--03-05“ oder wie Apple
     * mit 1604, manche auch „5. März 1992“. Unmögliche Jahre zählen wie keins.
     */
    internal fun datum(text: String, heute: LocalDate): Pair<LocalDate, Boolean>? {
        val s = text.trim()
        OHNE_JAHR.find(s)?.let { m -> return ohneJahr(m.groupValues[1].toInt(), m.groupValues[2].toInt(), heute)?.let { it to false } }
        val g = GANZ.find(s)?.destructured
        val (jahr, monat, tag) = if (g != null) {
            g.toList().map { it.toInt() }
        } else {
            Stammbaum.datum(s)?.let { listOf(it.year, it.monthValue, it.dayOfMonth) } ?: return null
        }
        val ganz = try {
            LocalDate.of(jahr, monat, tag)
        } catch (_: DateTimeException) {
            null
        }
        if (ganz != null && jahr >= 1900 && !ganz.isAfter(heute)) return ganz to true
        return ohneJahr(monat, tag, heute)?.let { it to false }
    }

    /**
     * Platzhalter für einen Geburtstag ohne Jahr: der Tag in diesem Jahr, der 29. Februar im letzten Schaltjahr. So
     * jung hält ihn [Geburtstage.jahr] nicht für das Geburtsjahr.
     */
    private fun ohneJahr(monat: Int, tag: Int, heute: LocalDate): LocalDate? = try {
        val m = MonthDay.of(monat, tag)
        (heute.year downTo heute.year - 8).firstOrNull { m.isValidYear(it) }?.let(m::atYear)
    } catch (_: DateTimeException) {
        null
    }
}
