package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

// Platzhalter. Das Formular kommt im Chat "Termin anlegen und bearbeiten".
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeuerTerminBildschirm(onSchliessen: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Neuer Termin") },
                navigationIcon = {
                    IconButton(onClick = onSchliessen) {
                        Icon(Symbole.Schliessen, contentDescription = "Schließen")
                    }
                },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).padding(20.dp)) {
            Text(
                "Hier legst du bald neue Termine an.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
