package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.benachrichtigung.Sofort
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

/** Darf die App Benachrichtigungen zeigen? Wird beim Zurückkehren in die App neu geprüft. */
class Erlaubnis(val erlaubt: Boolean, val anfragen: () -> Unit)

private const val GEFRAGT = "erlaubnis_gefragt"

private fun benachrichtigungenErlaubt(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

@Composable
fun rememberErlaubnis(): Erlaubnis {
    val context = LocalContext.current
    var erlaubt by remember { mutableStateOf(benachrichtigungenErlaubt(context)) }
    LifecycleResumeEffect(Unit) {
        erlaubt = benachrichtigungenErlaubt(context)
        onPauseOrDispose { }
    }
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        erlaubt = benachrichtigungenErlaubt(context)
    }
    val speicher = context.getSharedPreferences("benachrichtigungen", Context.MODE_PRIVATE)
    return Erlaubnis(erlaubt) {
        if (Build.VERSION.SDK_INT >= 33 && !speicher.getBoolean(GEFRAGT, false)) {
            speicher.edit().putBoolean(GEFRAGT, true).apply()
            starter.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Schon einmal gefragt oder ältere Android-Version: direkt zu den Einstellungen der App
            val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(i) }
        }
    }
}

/**
 * Einmal von selbst nach der Erlaubnis fragen, sobald es eine Familie gibt
 * (vorher gibt es nichts, woran erinnert werden könnte).
 */
@Composable
fun ErlaubnisEinmalAnfragen(aktiv: Boolean) {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val erlaubnis = rememberErlaubnis()
    LaunchedEffect(aktiv) {
        val speicher = context.getSharedPreferences("benachrichtigungen", Context.MODE_PRIVATE)
        if (aktiv && !erlaubnis.erlaubt && !speicher.getBoolean(GEFRAGT, false)) erlaubnis.anfragen()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BenachrichtigungsEinstellungen(einstellungen: Einstellungen, ueberschrift: @Composable (String) -> Unit) {
    val erlaubnis = rememberErlaubnis()
    // Welche Uhrzeit gerade gewählt wird: MORGEN, ABEND oder keine
    var uhrzeitWaehlen by rememberSaveable { mutableStateOf<String?>(null) }

    ueberschrift("Benachrichtigungen")
    AnimatedVisibility(
        visible = !erlaubnis.erlaubt,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Symbole.GlockeAus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(32.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Benachrichtigungen sind aus",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        "Damit Erinnerungen ankommen, erlaube FamilienZeit Benachrichtigungen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Button(onClick = erlaubnis.anfragen) { Text("Erlauben") }
                }
            }
        }
    }
    Schalter(
        titel = "Erinnerungen an Termine",
        text = "Zur Zeit, die beim Termin eingestellt ist",
        an = einstellungen.erinnerungen,
        onAendern = einstellungen::setzeErinnerungen,
    )
    AnimatedVisibility(
        visible = einstellungen.erinnerungen,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Schalter(
            titel = "Nur meine Termine",
            text = "Bei denen du dabei bist, bringst oder abholst, und die für alle",
            an = einstellungen.nurMeine,
            onAendern = einstellungen::setzeNurMeine,
            eingerueckt = true,
        )
    }
    Schalter(
        titel = "Wenn jemand etwas ändert",
        text = "Hinweis, wenn jemand aus der Familie einen Termin einträgt, ändert oder löscht",
        an = einstellungen.aenderungen,
        onAendern = einstellungen::setzeAenderungen,
    )
    AnimatedVisibility(
        visible = einstellungen.aenderungen,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        SofortZeile()
    }
    Schalter(
        titel = "Geburtstage",
        text = "Am Geburtstag um 9 Uhr, mit Knopf „Gruß senden“ für eine schöne Karte",
        an = einstellungen.geburtstage,
        onAendern = einstellungen::setzeGeburtstage,
    )
    Schalter(
        titel = "Abends: was morgen ansteht",
        text = "Um ${uhrzeit(einstellungen.abendZeit)} Uhr kurz Bescheid: Termine von morgen (z. B. Mülltonne), Geburtstage, offene Aufgaben, Essen",
        an = einstellungen.abend,
        onAendern = einstellungen::setzeAbend,
    )
    AnimatedVisibility(
        visible = einstellungen.abend,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        UhrzeitZeile(Symbole.Mond, einstellungen.abendZeit) { uhrzeitWaehlen = ABEND }
    }
    Schalter(
        titel = "Morgenübersicht",
        text = if (einstellungen.morgen) "Jeden Morgen um ${uhrzeit(einstellungen.morgenZeit)} Uhr, was heute ansteht" else "Jeden Morgen kurz, was heute ansteht",
        an = einstellungen.morgen,
        onAendern = einstellungen::setzeMorgen,
    )
    AnimatedVisibility(
        visible = einstellungen.morgen,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        UhrzeitZeile(Symbole.Sonne, einstellungen.morgenZeit) { uhrzeitWaehlen = MORGEN }
    }
    Schalter(
        titel = "Ruhezeit",
        text = if (einstellungen.ruhe) {
            "Von ${uhrzeit(einstellungen.ruheVon)} bis ${uhrzeit(einstellungen.ruheBis)} Uhr kommt alles still, ohne Ton und Vibration"
        } else {
            "Zum Beispiel nachts: Benachrichtigungen kommen still, ohne Ton und Vibration"
        },
        an = einstellungen.ruhe,
        onAendern = einstellungen::setzeRuhe,
    )
    AnimatedVisibility(
        visible = einstellungen.ruhe,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Column {
            UhrzeitZeile(Symbole.Mond, einstellungen.ruheVon, titel = "Ab") { uhrzeitWaehlen = RUHE_VON }
            UhrzeitZeile(Symbole.Sonne, einstellungen.ruheBis, titel = "Bis") { uhrzeitWaehlen = RUHE_BIS }
        }
    }

    uhrzeitWaehlen?.let { welche ->
        val minuten = when (welche) {
            ABEND -> einstellungen.abendZeit
            RUHE_VON -> einstellungen.ruheVon
            RUHE_BIS -> einstellungen.ruheBis
            else -> einstellungen.morgenZeit
        }
        val zustand = rememberTimePickerState(
            initialHour = minuten / 60,
            initialMinute = minuten % 60,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { uhrzeitWaehlen = null },
            title = {
                Text(
                    when (welche) {
                        ABEND -> "Abend-Hinweis um"
                        RUHE_VON -> "Ruhezeit ab"
                        RUHE_BIS -> "Ruhezeit bis"
                        else -> "Morgenübersicht um"
                    },
                )
            },
            text = { TimePicker(state = zustand) },
            confirmButton = {
                TextButton(onClick = {
                    val neu = zustand.hour * 60 + zustand.minute
                    when (welche) {
                        ABEND -> einstellungen.setzeAbendZeit(neu)
                        RUHE_VON -> einstellungen.setzeRuheVon(neu)
                        RUHE_BIS -> einstellungen.setzeRuheBis(neu)
                        else -> einstellungen.setzeMorgenZeit(neu)
                    }
                    uhrzeitWaehlen = null
                }) { Text("Fertig") }
            },
            dismissButton = { TextButton(onClick = { uhrzeitWaehlen = null }) { Text("Abbrechen") } },
        )
    }
}

/** Eingerückte Zeile „Uhrzeit“ unter einem Schalter, Tippen öffnet die Uhr. */
@Composable
private fun UhrzeitZeile(symbol: androidx.compose.ui.graphics.vector.ImageVector, minuten: Int, titel: String = "Uhrzeit", onClick: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        leadingContent = { Kachel(symbol) },
        trailingContent = {
            Text(
                "${uhrzeit(minuten)} Uhr",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        modifier = Modifier
            .clickable(onClickLabel = "Uhrzeit ändern", onClick = onClick)
            .padding(start = 16.dp),
    )
}

/** Kommen Hinweise sofort (ntfy) oder etwa alle 15 Minuten? Mit Knopf, ntfy zu holen. */
@Composable
private fun SofortZeile() {
    val context = LocalContext.current
    val sofort = (context.applicationContext as? FamilienZeit)?.sofort ?: return
    // Zurück aus dem Play Store: ist ntfy jetzt da?
    LifecycleResumeEffect(Unit) {
        runCatching { sofort.nochmal() }
        onPauseOrDispose { }
    }
    val stand = sofort.stand
    val (titel, text) = when (stand) {
        Sofort.Stand.AN -> "Kommt sofort" to "Über die App ntfy, in wenigen Sekunden. Dabei geht nur ein leeres Signal ohne Inhalt raus."
        Sofort.Stand.VERBINDET -> "Wird verbunden …" to "ntfy ist da, die Verbindung wird eingerichtet."
        else -> "Kommt nach etwa 15 Minuten" to "Damit es sofort kommt: die kostenlose App ntfy installieren. Mehr ist nicht nötig, FamilienZeit findet sie von selbst."
    }
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Kachel(if (stand == Sofort.Stand.AN) Symbole.Glocke else Symbole.Sanduhr) },
        headlineContent = { Text(titel) },
        supportingContent = {
            Column {
                Text(text)
                if (stand == Sofort.Stand.KEIN_BOTE) {
                    TextButton(onClick = { Sofort.ntfyHolen(context) }, modifier = Modifier.padding(top = 4.dp)) {
                        Text("ntfy im Play Store")
                    }
                }
            }
        },
        modifier = Modifier.padding(start = 16.dp),
    )
}

private const val MORGEN = "morgen"
private const val ABEND = "abend"
private const val RUHE_VON = "ruhe_von"
private const val RUHE_BIS = "ruhe_bis"

private fun uhrzeit(minuten: Int): String = "%d:%02d".format(minuten / 60, minuten % 60)

@Composable
private fun Schalter(titel: String, text: String, an: Boolean, onAendern: (Boolean) -> Unit, eingerueckt: Boolean = false) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        trailingContent = { Switch(checked = an, onCheckedChange = null) },
        // Ganze Zeile ist ein Schalter: großes Tippziel, Bildschirmleser sagt "Schalter, an/aus"
        modifier = Modifier
            .toggleable(value = an, role = Role.Switch, onValueChange = rememberHaptik().let { h -> { an: Boolean -> h.schalter(an); onAendern(an) } })
            .padding(start = if (eingerueckt) 16.dp else 0.dp),
    )
}
