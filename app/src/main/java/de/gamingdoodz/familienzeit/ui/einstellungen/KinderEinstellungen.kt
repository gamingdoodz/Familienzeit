package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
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
        supportingContent = { Text("Bilder statt Text: heute, morgen und wie oft noch schlafen") },
        leadingContent = { Kachel(Symbole.Kinder) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onKinder),
    )
    Schalter(
        "Mit Kinderansicht starten",
        "Gut für das Handy oder Tablet der Kinder",
        einstellungen.kinderStart,
        einstellungen::setzeKinderStart,
    )
}

/** Wandmodus für ein Tablet oder einen großen Bildschirm an der Wand. */
@Composable
fun WandEinstellungen(einstellungen: Einstellungen, onWand: () -> Unit, ueberschrift: @Composable (String) -> Unit) {
    ueberschrift("Wandmodus")
    Text(
        "Für ein Tablet oder einen großen Bildschirm an der Wand: große Uhr, heute, Aufgaben, Essen, " +
            "wichtige Infos und die nächsten Tage. Oben umschaltbar auf die Kinderansicht. " +
            "Der Bildschirm bleibt an und wird nachts gedimmt.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    Button(
        onClick = onWand,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .heightIn(min = 52.dp),
    ) {
        Icon(Symbole.Wand, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text("Wandmodus öffnen")
    }
    Schalter(
        "Mit Wandmodus starten",
        "Das Gerät zeigt nach dem Öffnen gleich den Wandmodus",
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
        "Oben in Woche und Agenda: wie lange noch bis zum Urlaub und Co.",
        einstellungen.countdownZeigen,
        einstellungen::setzeCountdownZeigen,
    )
    Schalter(
        "Geburtstage mitzählen",
        "Geburtstage zählen von selbst, sobald sie näher als 6 Wochen sind",
        einstellungen.geburtstagCountdown,
        einstellungen::setzeGeburtstagCountdown,
    )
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
