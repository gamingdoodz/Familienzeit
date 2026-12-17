package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/** Was die Familie nicht braucht, lässt sich ausschalten. Gilt nur für dieses Handy, Einträge bleiben erhalten. */
@Composable
fun FunktionsEinstellungen(einstellungen: Einstellungen, ueberschrift: @Composable (String) -> Unit) {
    ueberschrift("Funktionen")
    Text(
        "Was ihr nicht braucht, schaltet ihr aus. Es verschwindet dann aus der App, Eingetragenes bleibt erhalten.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
    )
    FUNKTIONEN.forEach { (f, bild, titel, text) ->
        val an = einstellungen.an(f)
        val haptik = rememberHaptik()
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(titel) },
            supportingContent = { Text(text) },
            leadingContent = { EmojiKachel(bild) },
            trailingContent = { Switch(checked = an, onCheckedChange = null) },
            modifier = Modifier.toggleable(value = an, role = Role.Switch) { neu ->
                haptik.schalter(neu)
                einstellungen.setzeFunktion(f, neu)
            },
        )
    }
}

private data class Eintrag(val funktion: Funktion, val bild: String, val titel: String, val text: String)

private val FUNKTIONEN = listOf(
    Eintrag(Funktion.EINKAUF, "🛒", "Einkaufsliste", "Gemeinsam einkaufen, abhaken"),
    Eintrag(Funktion.AUFGABEN, "✅", "Aufgaben und Ämtchen", "Mit Sternen, auch in Kinderansicht und Wandmodus"),
    Eintrag(Funktion.ESSEN, "🍽️", "Essensplan", "Was es diese Woche gibt"),
    Eintrag(Funktion.INFOS, "📌", "Wichtige Infos", "Kinderarzt, Kita, WLAN und Co."),
)

@Composable
private fun EmojiKachel(bild: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), MaterialTheme.shapes.small),
    ) {
        Bildsymbol(bild, groesse = 24.dp, farbe = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

