package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

/**
 * Bundesland für Feiertage und Schulferien. Mit Familie gilt es für alle und nur der Ersteller ändert es,
 * ohne Familie nur für dieses Handy.
 */
@Composable
fun FeiertagsEinstellungen(einstellungen: Einstellungen, konto: Konto, ueberschrift: @Composable (String) -> Unit) {
    var waehlen by rememberSaveable { mutableStateOf(false) }
    val land = if (konto.hatFamilie) konto.bundesland else einstellungen.bundesland
    val darfAendern = !konto.hatFamilie || konto.istErsteller
    val ersteller = konto.mitglieder.firstOrNull { it.rolle == Rolle.ERSTELLER }?.name?.ifBlank { null }

    ueberschrift("Feiertage und Ferien")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Bundesland") },
        supportingContent = {
            Text(
                when {
                    land != null && konto.hatFamilie -> "${land.titel} · gilt für die ganze Familie"
                    land != null -> land.titel
                    darfAendern -> "Noch keins gewählt. Dann gibt es nur die bundesweiten Feiertage und keine Ferien."
                    else -> "Noch keins gewählt"
                },
            )
        },
        leadingContent = { Kachel(Symbole.Ort) },
        trailingContent = { if (darfAendern) Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(enabled = darfAendern, role = Role.Button) { waehlen = true },
    )
    if (!darfAendern) {
        Text(
            "Das Bundesland legt ${ersteller ?: "der Ersteller"} für die Familie fest.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
    }
    Zeile("Feiertage zeigen", "Gesetzliche Feiertage im Kalender", einstellungen.feiertageZeigen, einstellungen::setzeFeiertageZeigen)
    Zeile(
        "Schulferien zeigen",
        if (land == null) "Dafür bitte ein Bundesland wählen" else "Ferien als Band im Monat und als Hinweis am Tag",
        einstellungen.ferienZeigen,
        einstellungen::setzeFerienZeigen,
    )
    Text(
        "Schulferien: OpenHolidays API (openholidaysapi.org), Lizenz ODbL 1.0. Angaben ohne Gewähr.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )

    if (waehlen) {
        BundeslandWaehlen(
            aktuell = land,
            konto = konto,
            einstellungen = einstellungen,
            onSchliessen = { waehlen = false },
        )
    }
}

@Composable
private fun Zeile(titel: String, text: String, an: Boolean, onAendern: (Boolean) -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        trailingContent = { Switch(checked = an, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = an, role = Role.Switch, onValueChange = rememberHaptik().let { h -> { an: Boolean -> h.schalter(an); onAendern(an) } }),
    )
}

@Composable
internal fun BundeslandWaehlen(aktuell: Bundesland?, konto: Konto, einstellungen: Einstellungen, onSchliessen: () -> Unit) {
    val a = rememberAktion()
    fun nehmen(neu: Bundesland?) {
        if (neu == aktuell) return onSchliessen()
        if (konto.hatFamilie) {
            a.starte(onSchliessen) { konto.bundeslandAendern(neu) }
        } else {
            einstellungen.setzeBundesland(neu)
            onSchliessen()
        }
    }
    AlertDialog(
        onDismissRequest = onSchliessen,
        title = { Text("Bundesland") },
        text = {
            Column {
                if (konto.hatFamilie) {
                    Text(
                        "Gilt für die ganze Familie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                a.fehler?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
                ) {
                    (Bundesland.entries + listOf(null)).forEach { land ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = land == aktuell,
                                    enabled = !a.laeuft,
                                    role = Role.RadioButton,
                                    onClick = { nehmen(land) },
                                ),
                        ) {
                            RadioButton(selected = land == aktuell, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(land?.titel ?: "Keins", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSchliessen) { Text("Abbrechen") } },
    )
}
