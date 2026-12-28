package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.benachrichtigung.Texte
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import java.time.format.DateTimeFormatter

private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)
private val tagKurz = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)

/** Termin als kurze, gut lesbare Nachricht, z. B. für WhatsApp. [termin] ist das angetippte Vorkommen. */
fun teilText(termin: Termin, daten: Kalenderdaten): String = buildString {
    append("📅 ").append(termin.titel).append('\n')
    val wann = when {
        termin.mehrtaegig -> "${tagKurz.format(termin.beginn)} bis ${tagKurz.format(termin.ende)}"
        else -> tagLang.format(termin.beginn)
    }
    append(wann)
    when {
        termin.istGeburtstag || termin.ganztaegig -> if (!termin.mehrtaegig) append(", ganztägig")
        termin.bis != null && !termin.mehrtaegig -> append(", ${uhrzeit.format(termin.von)} bis ${uhrzeit.format(termin.bis)} Uhr")
        termin.bis != null -> append(" (${uhrzeit.format(termin.von)} bis ${uhrzeit.format(termin.bis)} Uhr)")
        else -> append(", ${uhrzeit.format(termin.von)} Uhr")
    }
    append('\n')
    termin.wiederholung?.let { w ->
        append("🔁 ").append(
            when (w) {
                Wiederholung.TAEGLICH -> "Jeden Tag"
                Wiederholung.WOECHENTLICH -> "Jede Woche"
                Wiederholung.ZWEIWOECHENTLICH -> "Alle 2 Wochen"
                Wiederholung.MONATLICH -> "Jeden Monat"
                Wiederholung.JAEHRLICH -> "Jedes Jahr"
            },
        )
        termin.wiederholenBis?.let { append(" bis ").append(tagKurz.format(it)) }
        append('\n')
    }
    termin.ort?.let { append("📍 ").append(it).append('\n') }
    if (termin.geburtstagVon == null) {
        val namen = daten.personenVon(termin).map { it.name }
        if (namen.isNotEmpty()) append("👥 ").append(namen.joinToString(", ")).append('\n')
    }
    Texte.bringtHolt(termin, daten)?.let { append("🚗 ").append(it).append('\n') }
    termin.notiz?.let { append("📝 ").append(it).append('\n') }
}.trimEnd()
