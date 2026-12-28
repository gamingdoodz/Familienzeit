package de.gamingdoodz.familienzeit.benachrichtigung

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.UmfrageAntwort
import de.gamingdoodz.familienzeit.daten.Zusage
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Kurze, freundliche Texte für Benachrichtigungen. */
object Texte {
    private val DEUTSCH = Locale.GERMANY
    private val UHR = DateTimeFormatter.ofPattern("H:mm", DEUTSCH)
    private val DATUM = DateTimeFormatter.ofPattern("EEE, d. MMM", DEUTSCH)
    private val DATUM_LANG = DateTimeFormatter.ofPattern("EEEE, d. MMM", DEUTSCH)

    /** Titel und Text zu neuen [antworten], ohne Antworten: jemand hat eine Abstimmung angelegt. */
    fun umfrage(u: Umfrage, antworten: List<UmfrageAntwort>, daten: Kalenderdaten): Pair<String, String> {
        val i = u.inhalt
        val worum = i.titel.ifEmpty { i.frage }
        if (antworten.isEmpty()) return "${i.von.ifEmpty { "Jemand" }} fragt: ${i.frage}" to (if (i.titel.isEmpty()) "Antippen zum Abstimmen" else "${i.titel}. Antippen zum Abstimmen")
        fun name(a: UmfrageAntwort) = daten.personen.firstOrNull { !a.gast && it.nutzer == a.user }?.name ?: a.name.ifEmpty { "Ein Gast" }
        if (!i.zusage) {
            val wer = antworten.joinToString(", ", transform = ::name)
            return "$wer ${if (antworten.size == 1) "hat" else "haben"} abgestimmt" to i.frage
        }
        val a = antworten.singleOrNull() ?: return "$worum: ${antworten.size} neue Antworten" to u.ergebnis()
        val was = when (a.zusage) {
            Zusage.JA -> if (a.anzahl > 1) "kommt (${a.anzahl} Personen)" else "kommt"
            Zusage.VIELLEICHT -> "kommt vielleicht"
            else -> "kommt nicht"
        }
        return "${name(a)} $was" to listOf(worum, a.nachricht.takeIf { it.isNotEmpty() }?.let { "„$it“" }).filterNotNull().joinToString(": ")
    }

    fun uhrzeit(t: Termin): String = when {
        t.ganztaegig && t.mehrtaegig -> "bis ${t.ende.format(DATUM)}"
        t.ganztaegig -> "ganztägig"
        t.bis != null && t.bis != t.von -> "${t.von!!.format(UHR)}–${t.bis.format(UHR)} Uhr"
        else -> "${t.von!!.format(UHR)} Uhr"
    }

    /** "heute", "morgen" oder "Mi., 17. Dez." */
    fun tag(tag: LocalDate, heute: LocalDate): String = when (tag) {
        heute -> "heute"
        heute.plusDays(1) -> "morgen"
        heute.minusDays(1) -> "gestern"
        else -> tag.format(DATUM)
    }

    /** "heute", "morgen" oder "Freitag, 19. Dez." (für Hinweise, wo Platz ist) */
    fun tagLang(tag: LocalDate, heute: LocalDate): String = when (tag) {
        heute, heute.plusDays(1), heute.minusDays(1) -> tag(tag, heute)
        else -> tag.format(DATUM_LANG)
    }

    /** Wann der Termin ist, aus Sicht von [jetzt]: "in 15 Minuten", "jetzt", "morgen um 9:00 Uhr". */
    fun wann(t: Termin, jetzt: Instant, zone: ZoneId): String {
        val heute = jetzt.atZone(zone).toLocalDate()
        if (t.ganztaegig) {
            val wort = tag(t.beginn, heute)
            return if (t.mehrtaegig) "${wort.gross()} bis ${t.ende.format(DATUM)}" else "${wort.gross()}, ganztägig"
        }
        val minuten = Duration.between(jetzt, Erinnerungsplan.beginn(t, zone)).toMinutes()
        return when {
            minuten <= 0 -> "Jetzt · ${uhrzeit(t)}"
            minuten == 1L -> "In 1 Minute · ${uhrzeit(t)}"
            minuten < 60 -> "In $minuten Minuten · ${uhrzeit(t)}"
            else -> "${tag(t.beginn, heute).gross()} · ${uhrzeit(t)}"
        }
    }

    /** "Lena und Papa" */
    fun personen(t: Termin, daten: Kalenderdaten): String? {
        val namen = daten.personenVon(t).map { it.name }
        return when (namen.size) {
            0 -> null
            1 -> namen[0]
            else -> namen.dropLast(1).joinToString(", ") + " und " + namen.last()
        }
    }

    /** "Papa bringt, Mama holt ab" */
    fun bringtHolt(t: Termin, daten: Kalenderdaten): String? {
        val bringt = t.bringt?.let(daten::person)?.name
        val holt = t.holtAb?.let(daten::person)?.name
        return when {
            bringt != null && holt != null && bringt == holt -> "$bringt bringt und holt ab"
            bringt != null && holt != null -> "$bringt bringt, $holt holt ab"
            bringt != null -> "$bringt bringt"
            holt != null -> "$holt holt ab"
            else -> null
        }
    }

    private fun String.gross(): String = replaceFirstChar { it.titlecase(DEUTSCH) }
}
