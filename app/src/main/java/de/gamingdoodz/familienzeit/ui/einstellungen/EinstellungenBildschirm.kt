package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.hintergrundFarbenMoeglich

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EinstellungenBildschirm(einstellungen: Einstellungen, onZurueck: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen") },
                navigationIcon = {
                    IconButton(onClick = onZurueck) {
                        Icon(Symbole.Zurueck, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .verticalScroll(rememberScrollState()),
        ) {
            Ueberschrift("Darstellung")
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                val alle = Darstellung.entries
                alle.forEachIndexed { index, wert ->
                    SegmentedButton(
                        selected = einstellungen.darstellung == wert,
                        onClick = { einstellungen.setzeDarstellung(wert) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = alle.size),
                    ) {
                        Text(wert.titel)
                    }
                }
            }
            if (hintergrundFarbenMoeglich) {
                ListItem(
                    headlineContent = { Text("Farben vom Hintergrundbild") },
                    supportingContent = { Text("Die App übernimmt die Farben deines Handys.") },
                    trailingContent = {
                        Switch(
                            checked = einstellungen.hintergrundFarben,
                            onCheckedChange = einstellungen::setzeHintergrundFarben,
                        )
                    },
                )
            }
            Ueberschrift("Über")
            ListItem(
                headlineContent = { Text("FamilienZeit") },
                supportingContent = { Text("Der Familienkalender von gamingdoodz") },
            )
        }
    }
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp),
    )
}
