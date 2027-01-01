package de.gamingdoodz.familienzeit.ui.gestalten

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.widget.Widgets

/** Nimmt der Startbildschirm Widgets direkt aus der App an? */
fun widgetMoeglich(context: Context): Boolean =
    runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }.getOrDefault(false)

/** Welches Widget soll auf den Startbildschirm? Namen wie in der Widget-Auswahl des Handys. Android fragt dann selbst nach. */
@Composable
fun WidgetWahl(onWeg: () -> Unit) {
    val context = LocalContext.current
    if (!remember { widgetMoeglich(context) }) {
        AlertDialog(
            onDismissRequest = onWeg,
            title = { Text("Widget hinzufügen", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Drücke lange auf eine freie Stelle deines Startbildschirms, tippe auf „Widgets“ und suche FamilienZeit.") },
            confirmButton = { TextButton(onClick = onWeg) { KnopfText("Verstanden") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onWeg,
        title = { Text("Welches Widget?", style = MaterialTheme.typography.titleLarge) },
        text = {
            WidgetListe { art ->
                onWeg()
                widgetAnlegen(context, art)
            }
        },
        confirmButton = { TextButton(onClick = onWeg) { KnopfText("Abbrechen") } },
    )
}

/** Android fragt danach selbst nach, wohin es soll. */
fun widgetAnlegen(context: Context, art: Widgets.Art) {
    runCatching { AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, art.empfaenger.java), null, null) }
}

/** Alle Widgets mit Bild und einem Satz, damit man sie auch ohne Ausprobieren findet. */
@Composable
fun WidgetListe(onWahl: (Widgets.Art) -> Unit) {
    LazyColumn {
        items(Widgets.ALLE) { art ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) { onWahl(art) }
                    .semantics(mergeDescendants = true) {}.heightIn(min = 72.dp).padding(vertical = 8.dp),
            ) {
                Image(painterResource(art.bild), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(64.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(art.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(art.beschreibung), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
