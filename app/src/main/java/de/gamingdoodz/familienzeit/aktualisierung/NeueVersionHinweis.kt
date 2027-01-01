package de.gamingdoodz.familienzeit.aktualisierung

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog

/** „Neue Version da“. `onFertig` kommt immer, `onOeffnen` nur, wenn jemand aktualisieren möchte. */
@Composable
fun NeueVersionHinweis(quelle: NeueVersion.Quelle, onOeffnen: () -> Unit, onFertig: () -> Unit) {
    val play = quelle == NeueVersion.Quelle.PLAY
    AlertDialog(
        onDismissRequest = onFertig,
        title = { Text("Neue Version da") },
        text = {
            Text(
                if (play) {
                    "Es gibt eine neuere FamilienZeit im Play Store. Tippe dort auf „Aktualisieren“. " +
                        "Deine Termine bleiben erhalten."
                } else {
                    "Es gibt eine neuere FamilienZeit. Tippe auf „Herunterladen“, öffne danach die Datei " +
                        "und tippe auf „Aktualisieren“. Deine Termine bleiben erhalten."
                },
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onFertig()
                onOeffnen()
            }) { Text(if (play) "Zum Play Store" else "Herunterladen") }
        },
        dismissButton = { TextButton(onClick = onFertig) { Text("Später") } },
    )
}
