package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Aufraeumen
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import java.time.LocalDate

/** Wie lange vergangene Termine bleiben ([Aufraeumen]). Gilt für die ganze Familie, Erwachsene ändern es. */
@Composable
internal fun AlteTermineEinstellungen(konto: Konto, kalender: Kalender, ueberschrift: @Composable (String) -> Unit) {
    var waehlen by rememberSaveable { mutableStateOf(false) }
    ueberschrift("Alte Termine")
    AlteTermineZeile(konto.behalten, darfAendern = konto.darfSchreiben) { waehlen = true }
    if (waehlen) {
        val a = rememberAktion()
        AlteTermineWaehlen(
            aktuell = konto.behalten,
            daten = kalender.daten,
            laeuft = a.laeuft,
            fehler = a.fehler,
            onUebernehmen = { jahre ->
                a.starte({
                    waehlen = false
                    kalender.aktualisieren() // räumt gleich auf
                }) { konto.behaltenAendern(jahre) }
            },
            onSchliessen = { waehlen = false },
        )
    }
}

@Composable
internal fun AlteTermineZeile(jahre: Int, darfAendern: Boolean, onAendern: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Vergangene Termine") },
        supportingContent = {
            val stand = if (jahre == 0) "Alles behalten" else "${Aufraeumen.titel(jahre)} behalten"
            Text(stand + if (darfAendern) " · gilt für die ganze Familie" else " · stellen Erwachsene ein")
        },
        leadingContent = { Kachel(Symbole.Uhr) },
        trailingContent = { if (darfAendern) Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(enabled = darfAendern, role = Role.Button, onClick = onAendern),
    )
}

/** Auswahl mit Vorschau: was mit der gewählten Dauer in den Papierkorb kommt oder von dort zurück. */
@Composable
internal fun AlteTermineWaehlen(
    aktuell: Int,
    daten: Kalenderdaten,
    laeuft: Boolean,
    fehler: String?,
    onUebernehmen: (Int) -> Unit,
    onSchliessen: () -> Unit,
    vorgewaehlt: Int = aktuell,
    heute: LocalDate = remember { LocalDate.now() },
) {
    val haptik = rememberHaptik()
    var wahl by rememberSaveable { mutableStateOf(vorgewaehlt) }
    AlertDialog(
        onDismissRequest = onSchliessen,
        title = { Text("Vergangene Termine behalten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Column(Modifier.selectableGroup()) {
                    Aufraeumen.JAHRE.forEach { jahre ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(selected = jahre == wahl, enabled = !laeuft, role = Role.RadioButton) { haptik.tippen(); wahl = jahre },
                        ) {
                            RadioButton(selected = jahre == wahl, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(Aufraeumen.titel(jahre), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Text(
                    remember(wahl, daten, heute) { folgeText(daten, wahl, heute) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (wahl != 0) {
                    Text(
                        "Geburtstage und laufende Serien bleiben immer. Gilt für die ganze Familie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                fehler?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !laeuft && wahl != aktuell, onClick = { haptik.fertig(); onUebernehmen(wahl) }) { KnopfText("Übernehmen") }
        },
        dismissButton = { TextButton(onClick = onSchliessen) { KnopfText("Abbrechen") } },
    )
}

/** Was die gewählte Dauer jetzt bewirkt. */
internal fun folgeText(daten: Kalenderdaten, jahre: Int, heute: LocalDate): String {
    val weg = Aufraeumen.weg(daten.termine, jahre, heute).size
    val zurueck = Aufraeumen.zurueck(daten.papierkorb, jahre, heute).size
    return buildList {
        when {
            jahre == 0 -> add("Vergangene Termine bleiben, bis ihr sie selbst löscht.")
            weg == 0 -> add("Im Moment ist kein Termin so alt. Später kommen sie von selbst in den Papierkorb.")
            weg == 1 -> add("Ein Termin ist älter. Er kommt in den Papierkorb und wird nach 30 Tagen endgültig gelöscht.")
            else -> add("$weg Termine sind älter. Sie kommen in den Papierkorb und werden nach 30 Tagen endgültig gelöscht.")
        }
        if (zurueck == 1) add("Ein aufgeräumter Termin kommt aus dem Papierkorb zurück.")
        if (zurueck > 1) add("$zurueck aufgeräumte Termine kommen aus dem Papierkorb zurück.")
    }.joinToString(" ")
}
