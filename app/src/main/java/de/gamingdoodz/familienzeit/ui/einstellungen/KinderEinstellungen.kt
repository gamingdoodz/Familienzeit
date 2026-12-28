package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

/** Kinderansicht: gilt nur für dieses Handy. */
@Composable
fun KinderEinstellungen(einstellungen: Einstellungen, onKinder: () -> Unit, ueberschrift: @Composable (String) -> Unit) {
    ueberschrift("Kinderansicht")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Kinderansicht öffnen") },
        supportingContent = { Text("Der Tag in Bildern") },
        leadingContent = { Kachel(Symbole.Kinder) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onKinder),
    )
    Schalter(
        "Mit Kinderansicht starten",
        "Für das Gerät der Kinder",
        einstellungen.kinderStart,
        einstellungen::setzeKinderStart,
    )
}

/** Wandmodus für ein Tablet oder einen großen Bildschirm an der Wand. */
@Composable
fun WandEinstellungen(einstellungen: Einstellungen, onWand: () -> Unit, ueberschrift: @Composable (String) -> Unit) {
    ueberschrift("Wandmodus")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Wandmodus öffnen") },
        supportingContent = { Text("Großer Kalender für ein Tablet an der Wand") },
        leadingContent = { Kachel(Symbole.Wand) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onWand),
    )
    Schalter(
        "Mit Wandmodus starten",
        "Für das Wand-Tablet",
        einstellungen.wandStart,
        einstellungen::setzeWandStart,
    )
}

/** Countdown oben im Kalender. */
@Composable
fun CountdownEinstellungen(einstellungen: Einstellungen, ueberschrift: @Composable (String) -> Unit) {
    ueberschrift("Countdown")
    Schalter(
        "Countdown im Kalender",
        "Wie lange noch bis zum Urlaub",
        einstellungen.countdownZeigen,
        einstellungen::setzeCountdownZeigen,
    )
    // Zählt nur, wenn der Countdown überhaupt da ist
    if (einstellungen.countdownZeigen) {
        Schalter(
            "Geburtstage mitzählen",
            "Ab 6 Wochen vorher",
            einstellungen.geburtstagCountdown,
            einstellungen::setzeGeburtstagCountdown,
        )
    }
}

@Composable
private fun Schalter(titel: String, text: String, an: Boolean, onAendern: (Boolean) -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        trailingContent = { Switch(checked = an, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = an, role = Role.Switch, onValueChange = rememberHaptik().let { h -> { an: Boolean -> h.schalter(an); onAendern(an) } }),
    )
}
