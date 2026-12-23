package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.benachrichtigung.Texte
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import kotlinx.coroutines.launch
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

/**
 * Knöpfe zum Weitergeben: per WhatsApp (wenn installiert) und über Android teilen.
 * Darunter klein: als Kalendereintrag (ICS), damit andere ihn in ihren Kalender übernehmen können.
 */
@Composable
fun TerminTeilenKnoepfe(termin: Termin, daten: Kalenderdaten) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val whatsapp = remember { Dateien.whatsApp(context) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (whatsapp != null) {
                OutlinedButton(
                    onClick = { Dateien.textTeilen(context, teilText(termin, daten), paket = whatsapp) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) {
                    Icon(KontoSymbole.WhatsApp, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    KnopfText("WhatsApp", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = { Dateien.textTeilen(context, teilText(termin, daten), titel = termin.titel) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) {
                Icon(KontoSymbole.Teilen, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                KnopfText("Teilen", maxLines = 1)
            }
        }
        if (termin.geburtstagVon == null) {
            TextButton(
                onClick = {
                    scope.launch {
                        // Ganze Serie bzw. der Termin, wie er gespeichert ist
                        val ganz = daten.termin(termin.id)?.takeIf { it.wiederholung != null } ?: termin
                        runCatching {
                            Dateien.dateiTeilen(context, termin.titel.take(40) + ".ics", Ics.einzeln(ganz, daten), Ics.MIME, betreff = termin.titel)
                        }
                    }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
            ) {
                KnopfText("Als Kalendereintrag senden", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
