package de.gamingdoodz.familienzeit.ui.gestalten

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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
    val widgets = remember {
        val namen = AppWidgetManager.getInstance(context).installedProviders.associate { it.provider.className to it.loadLabel(context.packageManager) }
        Widgets.ALLE.mapNotNull { a -> a.empfaenger.java.let { k -> namen[k.name]?.let { it to ComponentName(context, k) } } }
    }
    AlertDialog(
        onDismissRequest = onWeg,
        title = { Text("Welches Widget?", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn {
                items(widgets) { (name, wo) ->
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(name) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) {
                            onWeg()
                            runCatching { AppWidgetManager.getInstance(context).requestPinAppWidget(wo, null, null) }
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onWeg) { KnopfText("Abbrechen") } },
    )
}
