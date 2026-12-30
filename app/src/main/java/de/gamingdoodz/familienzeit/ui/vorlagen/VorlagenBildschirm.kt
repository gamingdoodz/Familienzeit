package de.gamingdoodz.familienzeit.ui.vorlagen

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import de.gamingdoodz.familienzeit.ui.theme.paarweise
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.daten.Vorlage
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.kalender.erscheinen
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Abschnitt
import de.gamingdoodz.familienzeit.ui.termin.BringtHoltTeil
import de.gamingdoodz.familienzeit.ui.termin.ErinnerungsWahl
import de.gamingdoodz.familienzeit.ui.termin.HinweisKarte
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.termin.Pille
import de.gamingdoodz.familienzeit.ui.termin.ZeitDialog
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** Gerade gelöschte Vorlage: Die Liste zeigt danach kurz „Rückgängig“. */
private var geloescht by mutableStateOf<Vorlage?>(null)

/** Vorlagen der Familie: ansehen, Vorschläge übernehmen, bearbeiten. */
@Composable
fun VorlagenBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: () -> Unit, onBearbeiten: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    LaunchedEffect(geloescht) {
        val v = geloescht ?: return@LaunchedEffect
        val r = leiste.showSnackbar("„${v.titel}“ gelöscht", actionLabel = "Rückgängig", withDismissAction = true, duration = SnackbarDuration.Long)
        // Als neue Vorlage: Die alte Nummer ist auf den anderen Handys schon gelöscht
        if (r == SnackbarResult.ActionPerformed) scope.launch { runCatching { kalender.vorlageSpeichern(v.copy(id = "")) } }
        geloescht = null
    }
    VorlagenInhalt(
        leiste = leiste,
        daten = kalender.daten,
        darfSchreiben = darfSchreiben,
        onZurueck = onZurueck,
        onBearbeiten = onBearbeiten,
        onUebernehmen = { v -> scope.launch { runCatching { kalender.vorlageSpeichern(v) } } },
    )
}

/** Inhalt ohne Kalender (auch für die Bilder im Workflow). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VorlagenInhalt(
    daten: Kalenderdaten,
    darfSchreiben: Boolean,
    onZurueck: () -> Unit,
    onBearbeiten: (String) -> Unit,
    onUebernehmen: (Vorlage) -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
) {
    // In der Beispielfamilie nur ansehen: sonst wäre die Beispielfamilie gleich weg
    val aendern = darfSchreiben && !daten.beispiel
    val schema = MaterialTheme.colorScheme
    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text("Vorlagen", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        val zwei = doppelt()
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = innen.calculateTopPadding() + 4.dp, bottom = innen.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { Einleitung(daten.vorlagen.isEmpty()) }
            // Fester Knopf statt schwebendem: verdeckt keine Vorlage und keinen Vorschlag
            if (aendern) {
                item {
                    FilledTonalButton(onClick = { onBearbeiten("") }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Neue Vorlage", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (daten.beispiel) {
                item {
                    HinweisKarte(Symbole.Familie, "Das sind Beispiel-Vorlagen. Eigene legst du an, sobald du eine Familie hast. Ausprobieren kannst du sie schon beim neuen Termin.")
                }
            }
            paarweise(daten.vorlagen, zwei, key = { it.id }) { v, _ ->
                VorlagenKarte(v, daten, onClick = if (aendern) ({ onBearbeiten(v.id) }) else null, modifier = Modifier.erscheinen(daten.vorlagen.indexOf(v)))
            }
            if (aendern && daten.vorschlaege.isNotEmpty()) {
                item {
                    Text(
                        "Steht oft in eurem Kalender",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp).semantics { heading() },
                    )
                }
                paarweise(daten.vorschlaege, zwei, key = { it.id }) { v, _ ->
                    VorschlagKarte(v, daten) { onUebernehmen(v) }
                }
            }
        }
    }
}

@Composable
private fun Einleitung(leer: Boolean) {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .background(Brush.linearGradient(listOf(schema.primaryContainer, schema.tertiaryContainer)))
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (leer) "Häufige Termine mit einem Tipp" else "Mit einem Tipp eingetragen",
                        style = MaterialTheme.typography.titleLarge,
                        color = schema.onPrimaryContainer,
                    )
                    Text(
                        "Wähle beim neuen Termin oben eine Vorlage. Oder sag einfach „Morgen Turnen“: die Vorlage füllt Uhrzeit, Personen und Ort aus.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = schema.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.clearAndSetSemantics {}) {
                    Bildsymbol("🤸", groesse = 44.dp, farbe = schema.onPrimaryContainer)
                    Bildsymbol("⚽", groesse = 30.dp, farbe = schema.tertiary, modifier = Modifier.padding(start = 34.dp, top = 30.dp))
                }
            }
        }
    }
}

@Composable
private fun VorlagenKarte(v: Vorlage, daten: Kalenderdaten, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val inhalt: @Composable () -> Unit = {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            VorlagenSymbol(v, daten.personen, 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(v.titel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    zusammenfassung(v, daten.personen),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClick != null) Icon(Symbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val beschreibung = "${v.titel}: ${zusammenfassung(v, daten.personen)}"
    val tippen = onClick
    if (tippen != null) {
        Surface(
            onClick = tippen,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = modifier.fillMaxWidth().clearAndSetSemantics {
                contentDescription = "$beschreibung. Bearbeiten"
                role = Role.Button
                onClick { tippen(); true }
            },
        ) { inhalt() }
    } else {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = beschreibung },
        ) { inhalt() }
    }
}

@Composable
private fun VorschlagKarte(v: Vorlage, daten: Kalenderdaten, onUebernehmen: () -> Unit) {
    var uebernommen by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            VorlagenSymbol(v, daten.personen, 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(v.titel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    zusammenfassung(v, daten.personen),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = { uebernommen = true; onUebernehmen() },
                enabled = !uebernommen,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "${v.titel} als Vorlage übernehmen" },
            ) { KnopfText("Übernehmen") }
        }
    }
}

// ---------------- Bearbeiten ----------------

private val VorlageSaver = Saver<Vorlage, String>(
    save = { v -> Umwandlung.felder(v).put("id", v.id.ifBlank { "_neu_" }).toString() },
    restore = { s -> Umwandlung.vorlage(JSONObject(s)).let { if (it.id == "_neu_") it.copy(id = "") else it } },
)

private val LAENGEN = listOf(30 to "30 Min.", 45 to "45 Min.", 60 to "1 Std.", 90 to "1½ Std.", 120 to "2 Std.", 180 to "3 Std.")

/** Vorlage anlegen ([id] leer) oder bearbeiten. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VorlageBearbeitenBildschirm(kalender: Kalender, id: String, onZurueck: () -> Unit) {
    val daten = kalender.daten
    val start = remember(id) { daten.vorlage(id) ?: Vorlage("", "") }
    var v by rememberSaveable(id, stateSaver = VorlageSaver) { mutableStateOf(start) }
    var symbolOffen by remember { mutableStateOf(false) }
    var zeitWahl by remember { mutableStateOf(false) }
    var frage by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    var speichert by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val neu = start.id.isBlank()
    val geaendert = v != start
    val abbrechen = { if (geaendert) frage = true else onZurueck() }
    BackHandler(onBack = abbrechen)
    val probe = v.alsTermin(LocalDate.now())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (neu) "Neue Vorlage" else "Vorlage bearbeiten", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = abbrechen) { Icon(Symbole.Schliessen, contentDescription = "Schließen") } },
                actions = {
                    Button(
                        onClick = {
                            speichert = true
                            scope.launch {
                                try {
                                    kalender.vorlageSpeichern(v)
                                    onZurueck()
                                } catch (e: Exception) {
                                    fehler = e.message ?: "Speichern hat nicht geklappt."
                                    speichert = false
                                }
                            }
                        },
                        enabled = v.titel.isNotBlank() && !speichert,
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(Symbole.Haken, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Speichern", style = MaterialTheme.typography.titleSmall)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Surface(
                    onClick = { symbolOffen = !symbolOffen },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier.size(56.dp).semantics { contentDescription = "Symbol wählen, gerade ${v.zeichen}" },
                ) {
                    Box(contentAlignment = Alignment.Center) { VorlagenSymbol(v, daten.personen, 56.dp) }
                }
                TextField(
                    value = v.titel,
                    onValueChange = { v = v.copy(titel = it.take(120)) },
                    placeholder = { Text("Zum Beispiel Turnen", style = MaterialTheme.typography.headlineSmall) },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
            AnimatedVisibility(
                visible = symbolOffen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Abschnitt(Symbole.Stift, "Symbol") {
                    SymbolWahl(v.zeichen) { v = v.copy(symbol = it); symbolOffen = false }
                }
            }

            Zweispaltig(abstand = 14.dp, links = {
            Abschnitt(Symbole.Familie, "Für wen?") {
                PersonenWahl(daten.personen, v.personen) { v = v.copy(personen = it) }
            }

            Abschnitt(Symbole.Uhr, "Wann?") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().schalterZeile(v.ganztaegig) { an ->
                        v = v.copy(
                            ganztaegig = an,
                            erinnerungen = when {
                                an && v.erinnerungen == listOf(15) -> listOf(0)
                                !an && v.erinnerungen == listOf(0) -> listOf(15)
                                an -> v.erinnerungen.filter { it % 1440 == 0 }
                                else -> v.erinnerungen
                            },
                        )
                    },
                ) {
                    Text("Ganztägig", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = v.ganztaegig, onCheckedChange = null)
                }
                AnimatedVisibility(visible = !v.ganztaegig) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("Feste Uhrzeit", style = MaterialTheme.typography.bodyLarge)
                                if (v.von == null) {
                                    Text("Sonst bleibt die Uhrzeit vom Termin", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            AnimatedVisibility(visible = v.von != null) {
                                Row {
                                    Pille(v.von?.let { uhrzeit.format(it) } ?: "", { zeitWahl = true }, betont = true)
                                    Spacer(Modifier.width(8.dp))
                                }
                            }
                            Switch(
                                checked = v.von != null,
                                modifier = Modifier.semantics { contentDescription = "Feste Uhrzeit" },
                                onCheckedChange = rememberHaptik().schalterMit { an -> v = v.copy(von = if (an) LocalTime.of(15, 0) else null); if (an) zeitWahl = true },
                            )
                        }
                        Text("Dauer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LAENGEN.forEach { (min, name) ->
                                FilterChip(
                                    selected = v.dauerMin == min,
                                    onClick = { v = v.copy(dauerMin = min) },
                                    label = { KnopfText(name) },
                                    shape = MaterialTheme.shapes.extraLarge,
                                )
                            }
                        }
                    }
                }
                Text("Wiederholen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = v.wiederholung == null, onClick = { v = v.copy(wiederholung = null) }, label = { KnopfText("Nie") }, shape = MaterialTheme.shapes.extraLarge)
                    Wiederholung.entries.forEach { w ->
                        FilterChip(selected = v.wiederholung == w, onClick = { v = v.copy(wiederholung = w) }, label = { KnopfText(w.titel) }, shape = MaterialTheme.shapes.extraLarge)
                    }
                }
            }

            }, rechts = {
            if (daten.personen.isNotEmpty()) {
                BringtHoltTeil(probe, daten.personen) { t -> v = v.copy(bringt = t.bringt, holtAb = t.holtAb) }
            }

            Abschnitt(Symbole.Ort, "Wo?") {
                OutlinedTextField(
                    value = v.ort.orEmpty(),
                    onValueChange = { v = v.copy(ort = it.take(200).ifEmpty { null }) },
                    placeholder = { Text("Ort oder Adresse") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Abschnitt(Symbole.Notiz, "Notiz") {
                OutlinedTextField(
                    value = v.notiz.orEmpty(),
                    onValueChange = { v = v.copy(notiz = it.take(1000).ifEmpty { null }) },
                    placeholder = { Text("Zum Beispiel: Turnbeutel mitnehmen") },
                    minLines = 2,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Abschnitt(Symbole.Glocke, "Erinnern") {
                ErinnerungsWahl(probe) { v = v.copy(erinnerungen = it) }
            }
            })

            if (!neu) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = {
                    scope.launch {
                        try {
                            kalender.vorlageLoeschen(start.id)
                            geloescht = start
                            onZurueck()
                        } catch (e: Exception) {
                            fehler = e.message ?: "Löschen hat nicht geklappt."
                        }
                    }
                }, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
                    Icon(Symbole.Loeschen, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    KnopfText("Vorlage löschen", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }

    if (zeitWahl) {
        ZeitDialog(v.von ?: LocalTime.of(15, 0), "Uhrzeit", onWeg = { zeitWahl = false }) { v = v.copy(von = it) }
    }
    if (frage) {
        AlertDialog(
            onDismissRequest = { frage = false },
            title = { Text(if (neu) "Vorlage verwerfen?" else "Änderungen verwerfen?") },
            text = { Text("Was du eingegeben hast, geht verloren.") },
            confirmButton = { TextButton(onClick = { frage = false; onZurueck() }) { KnopfText("Verwerfen") } },
            dismissButton = { TextButton(onClick = { frage = false }) { KnopfText("Weiter bearbeiten") } },
        )
    }
    fehler?.let {
        AlertDialog(
            onDismissRequest = { fehler = null },
            title = { Text("Das hat nicht geklappt") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { fehler = null }) { KnopfText("OK") } },
        )
    }
}
