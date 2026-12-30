package de.gamingdoodz.familienzeit.ui.hilfe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/**
 * Ein kurzer Satz beim ersten Öffnen einer Seite, bis „Verstanden“. Nur dort, wo man die Bedienung nicht von selbst sieht.
 * [fuerAlle]: die Seite ist neu oder anders als früher, sonst sehen ihn nur neue Nutzer.
 */
enum class Seitentipp(val text: String, val fuerAlle: Boolean = false) {
    HEUTE("Lange drücken, dann verschiebst du etwas, machst es größer oder nimmst es weg.", fuerAlle = true),
    EINKAUF("Der Kreis hakt ab. Zum Ändern tippst du auf den Namen.", fuerAlle = true),
    AUFGABEN("Der Kreis hakt ab. Zum Ändern tippst du auf den Namen.", fuerAlle = true),
}

class Seitentipps(val zeigt: (Seitentipp) -> Boolean, val onVerstanden: (Seitentipp) -> Unit)

/** null (Vorschau, Bildertests einzelner Seiten) = keine Tipps. */
val LocalSeitentipps = staticCompositionLocalOf<Seitentipps?> { null }

@Composable
fun TippKarte(tipp: Seitentipp) {
    val tipps = LocalSeitentipps.current ?: return
    val haptik = rememberHaptik()
    AnimatedVisibility(visible = tipps.zeigt(tipp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), MaterialTheme.shapes.large)
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(tipp.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            TextButton(onClick = { haptik.tippen(); tipps.onVerstanden(tipp) }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Verstanden") }
        }
    }
}
