package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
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

/** Kinderansicht und Countdown: gelten nur für dieses Handy. */
@Composable
fun KinderEinstellungen(einstellungen: Einstellungen, onKinder: () -> Unit, onWand: () -> Unit = {}, ueberschrift: @Composable (String) -> Unit) {
    ueberschrift("Kinderansicht und Countdown")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Kinderansicht") },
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
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Wandmodus") },
        supportingContent = { Text("Für ein altes Tablet an der Wand: große Uhr, heute, Aufgaben, Essen und die nächsten Tage") },
        leadingContent = { Kachel(Symbole.Heute) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onWand),
    )
    Schalter(
        "Mit Wandmodus starten",
        "Das Tablet zeigt nach dem Öffnen gleich den Wandmodus",
        einstellungen.wandStart,
        einstellungen::setzeWandStart,
    )
    Schalter(
        "Countdown im Kalender",
        "Oben in Woche und Liste: wie lange noch bis zum Urlaub und Co.",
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
