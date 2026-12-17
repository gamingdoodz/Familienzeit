package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Ein Termin, auf den sich die Familie freut, mit den Tagen bis dahin.
 * [tage] = wie oft noch schlafen (0 = heute oder läuft gerade).
 */
data class Vorfreude(
    /** Das nächste Vorkommen (bei Serien mit dessen Datum). */
    val termin: Termin,
    val tage: Int,
    /** Mehrtägiger Termin, der schon begonnen hat (zum Beispiel mitten im Urlaub). */
    val laeuft: Boolean = false,
    /** Wie weit die Vorfreude schon ist, 0 bis 1 (für den Ring). */
    val fortschritt: Float = 0f,
) {
    val tag: LocalDate get() = termin.beginn
}

/** Countdown für besondere Termine und Bilder statt Text (Kinderansicht). Ohne Oberfläche, getestet in VorfreudeTest. */
object Countdown {
    /** So weit voraus wird nach dem nächsten Vorkommen gesucht. */
    const val HORIZONT = 400

    /** Geburtstage zählen von selbst, sobald sie so nah sind. */
    const val GEBURTSTAG_TAGE = 45

    /** Zum Füllen des Rings: so lange vorher beginnt die Vorfreude, wenn unklar ist, seit wann der Termin feststeht. */
    private const val VORLAUF = 30

    /** Wie oft noch schlafen bis zum [tag]. */
    fun schlafen(heute: LocalDate, tag: LocalDate): Int = ChronoUnit.DAYS.between(heute, tag).toInt().coerceAtLeast(0)

    /**
     * Alle Countdowns ab [heute]: Termine mit Countdown (auch laufende mehrtägige) und nahe Geburtstage.
     * [person] gesetzt: nur was diese Person betrifft (Termine ohne Personen gelten für alle).
     */
    fun kommende(
        daten: Kalenderdaten,
        heute: LocalDate,
        person: String? = null,
        geburtstage: Boolean = true,
    ): List<Vorfreude> {
        val liste = mutableListOf<Vorfreude>()
        for (t in daten.termine) {
            if (!t.countdown) continue
            if (person != null && t.personen.isNotEmpty() && person !in t.personen) continue
            val v = naechstes(t, heute)?.let(Geburtstage::dekorieren) ?: continue
            val laeuft = v.beginn.isBefore(heute)
            val tage = schlafen(heute, v.beginn)
            val seit = t.erstelltAm?.atZone(java.time.ZoneId.systemDefault())?.toLocalDate()
            liste += Vorfreude(v, tage, laeuft, fortschritt(heute, v.beginn, seit))
        }
        if (geburtstage) {
            for (p in daten.personen) {
                if (person != null && p.id != person) continue
                val tag = p.naechsterGeburtstag(heute) ?: continue
                val tage = schlafen(heute, tag)
                if (tage > GEBURTSTAG_TAGE) continue
                val g = daten.geburtstageAm(tag).firstOrNull { it.geburtstagVon == p.id } ?: continue
                liste += Vorfreude(g, tage, fortschritt = fortschritt(heute, tag, tag.minusYears(1)))
            }
        }
        return liste.sortedWith(compareBy({ it.tage }, { it.termin.von }, { it.termin.titel }))
    }

    /** Nächstes Vorkommen, das heute noch läuft oder später beginnt, oder null. */
    fun naechstes(t: Termin, heute: LocalDate): Termin? {
        if (t.wiederholung == null) return if (t.ende.isBefore(heute)) null else t
        // Läuft gerade ein Vorkommen?
        t.vorkommenAm(heute)?.let { return it }
        var tag = maxOf(heute, t.beginn)
        val grenze = heute.plusDays(HORIZONT.toLong())
        while (!tag.isAfter(grenze)) {
            if (t.wiederholenBis != null && tag.isAfter(t.wiederholenBis)) return null
            val v = t.vorkommenAm(tag)
            if (v != null && v.beginn == tag) return v
            tag = tag.plusDays(1)
        }
        return null
    }

    private fun fortschritt(heute: LocalDate, ziel: LocalDate, seit: LocalDate?): Float {
        if (!ziel.isAfter(heute)) return 1f
        val start = seit?.takeIf { it.isBefore(heute) && it.isBefore(ziel) } ?: ziel.minusDays(VORLAUF.toLong())
        val gesamt = ChronoUnit.DAYS.between(start, ziel).toFloat()
        if (gesamt <= 0f) return 1f
        return (ChronoUnit.DAYS.between(start, heute) / gesamt).coerceIn(0.04f, 1f)
    }

    /** Kurz für Kalender und Details: „Heute“, „Morgen“, „Noch 12 Tage“. */
    fun text(v: Vorfreude): String = when {
        v.laeuft -> "Läuft gerade"
        v.tage == 0 -> "Heute"
        v.tage == 1 -> "Morgen"
        else -> "Noch ${v.tage} Tage"
    }

    /** Für Kinder: „Heute!“, „Noch 1 × schlafen“, „Noch 5 × schlafen“. */
    fun schlafenText(tage: Int, laeuft: Boolean = false): String = when {
        laeuft -> "Jetzt gerade!"
        tage == 0 -> "Heute!"
        else -> "Noch $tage × schlafen"
    }

    /** Vorlesen für TalkBack: „noch 5 Mal schlafen“. */
    fun schlafenSatz(tage: Int, laeuft: Boolean = false): String = when {
        laeuft -> "jetzt gerade"
        tage == 0 -> "heute"
        tage == 1 -> "noch einmal schlafen"
        else -> "noch $tage Mal schlafen"
    }
}

/** Bilder statt Text: ein Emoji je Termin und der Titel ohne Emoji. */
object Bildwahl {
    /** Bild für einen Termin: Emoji im Titel, sonst das der passenden Vorlage, sonst nach Stichwort. */
    fun fuer(termin: Termin, vorlagen: List<Vorlage> = emptyList()): String {
        if (termin.istGeburtstag) return "🎂"
        emoji(termin.titel)?.takeIf { Bildsymbole.kennt(it) }?.let { return it }
        val name = ohneEmoji(termin.titel).lowercase()
        vorlagen.firstOrNull { it.titel.trim().lowercase() == name && it.symbol.isNotBlank() }?.let { return it.symbol }
        return Vorlagen.symbolFuer(termin.titel)
    }

    /** Titel ohne Emoji, für große kindgerechte Schrift. Geburtstage: nur der Name. */
    fun titel(termin: Termin, daten: Kalenderdaten): String {
        termin.geburtstagVon?.let { id -> daten.person(id)?.let { return "${it.name} hat Geburtstag" } }
        termin.geburtstagName?.let { return "$it hat Geburtstag" }
        return ohneEmoji(termin.titel).ifBlank { termin.titel }
    }

    /** Erstes Emoji im Text (mit Hautfarbe, Varianten und zusammengesetzten Zeichen), sonst null. */
    fun emoji(text: String): String? {
        val laeufe = laeufe(text)
        return laeufe.firstOrNull()?.let { text.substring(it.first, it.last + 1) }?.takeIf { s ->
            s.codePoints().anyMatch { istBild(it) }
        }
    }

    /** Text ohne Emoji und doppelte Leerzeichen. */
    fun ohneEmoji(text: String): String {
        val sb = StringBuilder()
        var i = 0
        val laeufe = laeufe(text)
        for (r in laeufe) {
            sb.append(text, i, r.first)
            i = r.last + 1
        }
        sb.append(text.substring(i))
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun laeufe(text: String): List<IntRange> {
        val ergebnis = mutableListOf<IntRange>()
        var start = -1
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val n = Character.charCount(cp)
            val teil = istBild(cp) || (start >= 0 && istVerbinder(cp))
            if (teil && start < 0) start = i
            if (!teil && start >= 0) {
                ergebnis += start until i
                start = -1
            }
            i += n
        }
        if (start >= 0) ergebnis += start until text.length
        return ergebnis
    }

    private fun istBild(cp: Int): Boolean =
        cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2B00..0x2BFF || cp in 0x2300..0x23FF

    private fun istVerbinder(cp: Int): Boolean =
        cp == 0x200D || cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 || cp in 0xE0020..0xE007F
}
