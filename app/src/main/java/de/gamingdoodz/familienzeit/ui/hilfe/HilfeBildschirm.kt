package de.gamingdoodz.familienzeit.ui.hilfe

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.einstellungen.BundeslandWaehlen
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel
import de.gamingdoodz.familienzeit.ui.sprache.SprachBlatt
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Meldung
import de.gamingdoodz.familienzeit.ui.termin.gleichEintragen
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.KartenSpalten
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.widget.WocheEmpfaenger
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Stelle, Suche und aufgeklapptes Thema. Bleibt von außen erhalten, damit man nach einem Abstecher dort weiterliest. */
@Stable
class HilfeStand(val scroll: ScrollState, frage: MutableState<String>, offen: MutableState<String?>) {
    var frage by frage

    /** Name des aufgeklappten Themas, null = alles zu. */
    var offen by offen

    /** Neu aus dem Menü geöffnet: von vorn. */
    suspend fun vonVorn() {
        frage = ""
        offen = null
        scroll.scrollTo(0)
    }
}

@Composable
fun rememberHilfeStand(): HilfeStand {
    val scroll = rememberScrollState()
    val frage = rememberSaveable { mutableStateOf("") }
    val offen = rememberSaveable { mutableStateOf<String?>(null) }
    return remember(scroll) { HilfeStand(scroll, frage, offen) }
}

/**
 * „Hilfe“: oben das Tutorial zum Wiederholen, darunter alles, was die App kann. Antippen klappt die Erklärung auf,
 * farbige Wörter darin führen gleich an die richtige Stelle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HilfeBildschirm(
    einstellungen: Einstellungen,
    konto: Konto,
    kalender: Kalender,
    stand: HilfeStand,
    /** Öffnet den Bildschirm dazu. Bundesland, Sprache und Widget erledigt die Seite selbst. */
    onWeg: (Weg) -> Unit,
    onTermin: (Auftrag) -> Unit,
    onZurueck: () -> Unit,
    meldung: Meldung? = null,
    onMeldung: (Meldung?) -> Unit = {},
) {
    val context = LocalContext.current
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    var bundesland by rememberSaveable { mutableStateOf(false) }
    var sprechen by rememberSaveable { mutableStateOf(false) }
    val lage = Lage(
        mitFamilie = konto.hatFamilie,
        ersteller = konto.istErsteller,
        schreiben = konto.darfSchreiben,
        funktionen = einstellungen.funktionen,
        widget = remember { widgetMoeglich(context) },
    )
    val gehe: (Weg) -> Unit = { w ->
        haptik.tippen()
        when (w) {
            Weg.FERIEN -> bundesland = true
            Weg.SPRACHE -> sprechen = true
            Weg.WIDGET -> widgetAnbieten(context)
            else -> onWeg(w)
        }
    }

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
                title = { Text(HILFE_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(stand.scroll)) {
            Suchfeld(stand.frage) { stand.frage = it }
            val zeile: @Composable (Thema) -> Unit = { t ->
                ThemaZeile(t, offen = stand.offen == t.name, lage = lage, onWeg = gehe) {
                    haptik.tippen()
                    stand.offen = if (stand.offen == t.name) null else t.name
                }
            }
            if (stand.frage.isNotBlank()) {
                val treffer = Hilfe.suchen(stand.frage, Hilfe.themen(lage))
                Gruppe {
                    if (treffer.isEmpty()) {
                        Text(
                            "Nichts gefunden. Versuch es mit einem anderen Wort.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    treffer.forEach { zeile(it) }
                }
            } else {
                Gruppe {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Tutorial starten", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Zeigt dir in einer Minute, wo was ist") },
                        leadingContent = { Kachel(Symbole.Stern) },
                        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                        modifier = Modifier.clickable(role = Role.Button) { gehe(Weg.TUTORIAL) }.padding(top = 6.dp),
                    )
                }
                // Foldable und Tablet quer: Abschnitte in zwei Spalten
                KartenSpalten {
                    Hilfe.themen(lage).groupBy { it.abschnitt }.forEach { (abschnitt, themen) ->
                        Column {
                            Text(
                                abschnitt.titel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp).semantics { heading() },
                            )
                            Gruppe { themen.forEach { zeile(it) } }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (bundesland) {
        BundeslandWaehlen(
            aktuell = if (konto.hatFamilie) konto.bundesland else einstellungen.bundesland,
            konto = konto,
            einstellungen = einstellungen,
            onSchliessen = { bundesland = false },
        )
    }
    if (sprechen) {
        SprachBlatt(
            daten = kalender.daten,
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

@Composable
private fun Suchfeld(frage: String, onFrage: (String) -> Unit) {
    OutlinedTextField(
        value = frage,
        onValueChange = onFrage,
        placeholder = { Text("Was suchst du?") },
        leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
        trailingIcon = {
            if (frage.isNotEmpty()) IconButton(onClick = { onFrage("") }) { Icon(Symbole.Schliessen, contentDescription = "Suche leeren") }
        },
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = kartenFarbe(),
            focusedContainerColor = kartenFarbe(),
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/** Ein Thema: Symbol und Name, beim Antippen klappt darunter die Erklärung auf. */
@Composable
private fun ThemaZeile(t: Thema, offen: Boolean, lage: Lage, onWeg: (Weg) -> Unit, onKlappen: () -> Unit) {
    val drehung by animateFloatAsState(if (offen) 90f else 0f, Bewegung.weich(), label = "Pfeil")
    val wege = Hilfe.stuecke(t.text).filter { it.weg != null && Hilfe.geht(it.weg, lage) }
    Column {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { KnopfText(t.titel, style = LocalTextStyle.current, textAlign = TextAlign.Start, fontWeight = if (offen) FontWeight.SemiBold else null) },
            leadingContent = { Kachel(t.symbol) },
            trailingContent = { Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.rotate(drehung)) },
            modifier = Modifier
                .clickable(role = Role.Button, onClickLabel = if (offen) "Zuklappen" else "Erklären", onClick = onKlappen)
                .semantics { stateDescription = if (offen) "Aufgeklappt" else "Zugeklappt" },
        )
        AnimatedVisibility(offen) {
            Text(
                erklaerung(t.text, lage, onWeg),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Bündig mit dem Titel (Rand 16, Symbol 40, Abstand 16)
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 72.dp, end = 20.dp, bottom = 14.dp)
                    // Für TalkBack zusätzlich als Aktionen, dann muss niemand ein einzelnes Wort treffen
                    .semantics { customActions = wege.map { s -> CustomAccessibilityAction("Öffnen: ${s.text}") { onWeg(s.weg!!); true } } },
            )
        }
    }
}

/** Hilfetext mit farbigen, unterstrichenen Wörtern zum Antippen. */
@Composable
private fun erklaerung(text: String, lage: Lage, onWeg: (Weg) -> Unit): AnnotatedString {
    val stil = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
    )
    return buildAnnotatedString {
        Hilfe.stuecke(text).forEach { s ->
            if (s.weg != null && Hilfe.geht(s.weg, lage)) {
                withLink(LinkAnnotation.Clickable(s.weg.name, stil) { onWeg(s.weg) }) { append(s.text) }
            } else {
                append(s.text)
            }
        }
    }
}

private fun widgetMoeglich(context: Context): Boolean =
    runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }.getOrDefault(false)

/** Android fragt selbst nach („Zum Startbildschirm hinzufügen“). */
private fun widgetAnbieten(context: Context) {
    runCatching { AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, WocheEmpfaenger::class.java), null, null) }
}
