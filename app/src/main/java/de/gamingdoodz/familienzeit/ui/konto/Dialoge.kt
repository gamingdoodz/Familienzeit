package de.gamingdoodz.familienzeit.ui.konto

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector

/** Rückfrage vor etwas, das sich nicht rückgängig machen lässt. Fehler erscheinen direkt im Dialog. */
@Composable
fun Bestaetigen(
    titel: String,
    text: String,
    knopf: String,
    aktion: Aktion,
    symbol: ImageVector? = null,
    gefaehrlich: Boolean = true,
    onJa: () -> Unit,
    onAbbrechen: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!aktion.laeuft) onAbbrechen() },
        icon = if (symbol != null) { { Icon(symbol, contentDescription = null) } } else null,
        title = { Text(titel) },
        text = {
            Column {
                Text(text, style = MaterialTheme.typography.bodyLarge)
                FehlerText(aktion.fehler)
            }
        },
        confirmButton = {
            TextButton(
                onClick = onJa,
                enabled = !aktion.laeuft,
                colors = if (gefaehrlich) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors(),
            ) {
                if (aktion.laeuft) KleinerLader(MaterialTheme.colorScheme.error) else KnopfText(knopf)
            }
        },
        dismissButton = {
            TextButton(onClick = onAbbrechen, enabled = !aktion.laeuft) { KnopfText("Abbrechen") }
        },
    )
}

/** Einen Namen ändern (eigener Name oder Familienname). */
@Composable
fun NameAendern(
    titel: String,
    alt: String,
    aktion: Aktion,
    onSpeichern: (String) -> Unit,
    onAbbrechen: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(alt) }
    AlertDialog(
        onDismissRequest = { if (!aktion.laeuft) onAbbrechen() },
        title = { Text(titel) },
        text = {
            Column {
                Feld(name, { name = it }, "Name", "", fertig = { if (name.isNotBlank()) onSpeichern(name) })
                FehlerText(aktion.fehler)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSpeichern(name) }, enabled = name.isNotBlank() && !aktion.laeuft) {
                if (aktion.laeuft) KleinerLader(MaterialTheme.colorScheme.primary) else KnopfText("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onAbbrechen, enabled = !aktion.laeuft) { KnopfText("Abbrechen") }
        },
    )
}
