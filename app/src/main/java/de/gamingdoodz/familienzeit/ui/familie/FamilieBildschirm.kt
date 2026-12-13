package de.gamingdoodz.familienzeit.ui.familie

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

// Platzhalter. Inhalt kommt in den Chats "Konto und Familie" und "Personen".
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilieBildschirm(onZurueck: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Familie") },
                navigationIcon = {
                    IconButton(onClick = onZurueck) {
                        Icon(Symbole.Zurueck, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).padding(20.dp)) {
            Text(
                "Hier siehst du bald alle Personen deiner Familie.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
