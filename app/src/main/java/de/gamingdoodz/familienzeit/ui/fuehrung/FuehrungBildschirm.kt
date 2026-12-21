package de.gamingdoodz.familienzeit.ui.fuehrung

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.einstellungen.BundeslandWaehlen
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel
import de.gamingdoodz.familienzeit.ui.konto.GrosserKnopf
import de.gamingdoodz.familienzeit.ui.listen.Liste
import de.gamingdoodz.familienzeit.ui.sprache.SprachBlatt
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Meldung
import de.gamingdoodz.familienzeit.ui.termin.gleichEintragen
import de.gamingdoodz.familienzeit.ui.theme.fenster
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.widget.WocheEmpfaenger
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * „Das kann die App“: alle Funktionen, die man sonst leicht übersieht, zum direkten Antippen.
 * Beim ersten Start ([ersterStart]) kommt die Seite nach dem Gründen oder Beitreten von selbst, unten mit
 * „Zum Kalender“. Später steht sie oben in den Einstellungen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuehrungBildschirm(
    einstellungen: Einstellungen,
    konto: Konto,
    kalender: Kalender,
    ersterStart: Boolean,
    /** Öffnet den Bildschirm dazu. Bundesland, Sprache und Widget erledigt die Seite selbst. */
    onOeffnen: (Punkt) -> Unit,
    onTermin: (Auftrag) -> Unit,
    onZurueck: () -> Unit,
    meldung: Meldung? = null,
    onMeldung: (Meldung?) -> Unit = {},
    /** Von außen, damit man nach einem Abstecher an derselben Stelle weitermacht. */
    scroll: ScrollState = rememberScrollState(),
) {
    val context = LocalContext.current
    val haptik = rememberHaptik()
    // Bleibt beim Ausblenden stehen (sonst verschwände der Knopf unten schon vor der Seite)
    val erster = remember { ersterStart }
    val scope = rememberCoroutineScope()
    var bundesland by rememberSaveable { mutableStateOf(false) }
    var sprechen by rememberSaveable { mutableStateOf(false) }
    val punkte = Fuehrung.punkte(
        Fuehrung.Lage(
            mitFamilie = konto.hatFamilie,
            ersteller = konto.istErsteller,
            schreiben = konto.darfSchreiben,
            infos = einstellungen.an(Funktion.INFOS),
            widget = remember { widgetMoeglich(context) },
        ),
    )
    val daten = kalender.daten
    val land = if (konto.hatFamilie) konto.bundesland else einstellungen.bundesland
    val muell = remember(daten) { !daten.beispiel && daten.termine.any { Muell.ist(it) && !it.imPapierkorb } }
    val erledigt = { p: Punkt ->
        when (p) {
            Punkt.EINLADEN -> konto.mitglieder.size > 1
            Punkt.PERSONEN -> !daten.beispiel && daten.personen.size > 1
            Punkt.MUELL -> muell
            Punkt.FERIEN -> land != null
            else -> false
        }
    }
    BackHandler(enabled = erster, onBack = onZurueck)

    val leiste = remember { SnackbarHostState() }
    LaunchedEffect(meldung) {
        val m = meldung ?: return@LaunchedEffect
        val ergebnis = leiste.showSnackbar(
            message = m.text,
            actionLabel = if (m.rueckgaengig != null) "Rückgängig" else null,
            duration = if (m.rueckgaengig != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (ergebnis == SnackbarResult.ActionPerformed) m.rueckgaengig?.let { r -> scope.launch { runCatching { r() } } }
        onMeldung(null)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text(FUEHRUNG_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    if (!erster) IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                },
            )
        },
        bottomBar = {
            // Fest unter der Liste (nichts wird verdeckt)
            if (erster) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) { GrosserKnopf("Zum Kalender", onClick = onZurueck) }
            }
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(scroll)) {
            Text(
                einleitung(Liste.an(einstellungen.funktionen).map { it.titel }, seitlich = fenster().gross),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            punkte.groupBy { it.bereich }.forEach { (bereich, liste) ->
                Text(
                    bereich.titel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp).semantics { heading() },
                )
                Gruppe {
                    liste.forEach { p ->
                        Zeile(p, erledigt(p)) {
                            haptik.tippen()
                            when (p) {
                                Punkt.FERIEN -> bundesland = true
                                Punkt.SPRACHE -> sprechen = true
                                Punkt.WIDGET -> widgetAnbieten(context)
                                else -> onOeffnen(p)
                            }
                        }
                    }
                }
            }
            if (erster) {
                Text(
                    "Diese Seite findest du später oben in den Einstellungen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (bundesland) {
        BundeslandWaehlen(aktuell = land, konto = konto, einstellungen = einstellungen, onSchliessen = { bundesland = false })
    }
    if (sprechen) {
        SprachBlatt(
            daten = daten,
            onWeg = { sprechen = false },
            onEintragen = { t ->
                sprechen = false
                scope.launch {
                    onMeldung(
                        try {
                            gleichEintragen(kalender, t)
                        } catch (e: Exception) {
                            Meldung(e.message ?: "Eintragen hat nicht geklappt.")
                        },
                    )
                }
            },
            onAnpassen = { satz ->
                sprechen = false
                onTermin(Auftrag(null, LocalDate.now(), satz = satz))
            },
        )
    }
}

/** Eine Funktion: Symbol, Name, ein kurzer Satz. Rechts ein Haken, wenn sie schon eingerichtet ist. */
@Composable
private fun Zeile(p: Punkt, erledigt: Boolean, onClick: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(p.titel) },
        supportingContent = { Text(p.text) },
        leadingContent = { Kachel(p.symbol) },
        trailingContent = {
            if (erledigt) {
                Box(
                    Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Symbole.Haken,
                        contentDescription = "Schon eingerichtet",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Icon(Symbole.Weiter, contentDescription = null)
            }
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

/** Was ohnehin in der Leiste steht, wird nur kurz genannt. */
internal fun einleitung(listen: List<String>, seitlich: Boolean): String {
    val tippen = "Tippe an, was du nutzen möchtest."
    if (listen.isEmpty()) return tippen
    val namen = (listOf("Kalender") + listen).let { it.dropLast(1).joinToString(", ") + " und " + it.last() }
    return "$namen findest du ${if (seitlich) "links" else "unten"} in der Leiste. Hier ist der Rest: $tippen"
}

private fun widgetMoeglich(context: Context): Boolean =
    runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }.getOrDefault(false)

/** Android fragt selbst nach („Zum Startbildschirm hinzufügen“). */
private fun widgetAnbieten(context: Context) {
    runCatching { AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, WocheEmpfaenger::class.java), null, null) }
}
