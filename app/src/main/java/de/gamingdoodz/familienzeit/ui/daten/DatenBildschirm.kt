package de.gamingdoodz.familienzeit.ui.daten

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.ui.text.style.TextAlign
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicherung
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Import, Export und Sicherung: Termine aus anderen Kalendern holen, als Datei mitnehmen,
 * tägliche Sicherung ansehen und mit einem Tipp zurückholen.
 */
@Composable
fun DatenBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: () -> Unit, onImport: (ImportQuelle) -> Unit, onImportieren: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FamilienZeit
    val sicherung = app.sicherung
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    var exportOffen by remember { mutableStateOf(false) }
    // Sicherung, die zurückgeholt werden soll (mit Vorschau)
    var zurueckholen by remember { mutableStateOf<Pair<Sicherung.Inhalt, Sicherung.Vorschau>?>(null) }
    var laeuft by remember { mutableStateOf(false) }

    fun melden(text: String) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            leiste.showSnackbar(text)
        }
    }

    LaunchedEffect(Unit) { sicherung.laden() }

    val sicherungWaehlen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val inhalt = Dateien.lesen(context, uri)?.let(sicherung::lesen)
            when {
                inhalt != null -> zurueckholen = inhalt to sicherung.vorschau(inhalt)
                // Doch eine Kalenderdatei? Dann einfach übernehmen.
                else -> onImport(ImportQuelle.Datei(uri))
            }
        }
    }
    val sicherungSpeichern = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            melden(if (Dateien.schreiben(context, uri, sicherung.text())) "Sicherung gespeichert" else "Speichern hat nicht geklappt")
        }
    }

    DatenInhalt(
        daten = kalender.daten,
        darfSchreiben = darfSchreiben,
        staende = sicherung.staende,
        leiste = leiste,
        onZurueck = onZurueck,
        onImportieren = onImportieren,
        onExport = { exportOffen = true },
        onZurueckholen = { stand ->
            scope.launch {
                val inhalt = sicherung.lesen(stand.datei)
                if (inhalt == null) melden("Diese Sicherung ist beschädigt.") else zurueckholen = inhalt to sicherung.vorschau(inhalt)
            }
        },
        onJetztSichern = {
            scope.launch { melden(if (sicherung.sichern() != null) "Gesichert" else "Noch nichts zu sichern") }
        },
        onAlsDatei = { sicherungSpeichern.launch("FamilienZeit-Sicherung-${LocalDate.now()}.json") },
        onAusDatei = { sicherungWaehlen.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "text/calendar")) },
    )

    if (exportOffen) {
        ExportBlatt(kalender.daten, app.konto.familienName, onSchliessen = { exportOffen = false }, onMeldung = ::melden)
    }

    zurueckholen?.let { (inhalt, v) ->
        val text = when {
            v.nichts -> "Alles ist schon auf diesem Stand. Es gibt nichts zurückzuholen."
            else -> buildList {
                if (v.zurueck > 0) add(if (v.zurueck == 1) "1 Termin kommt zurück" else "${v.zurueck} Termine kommen zurück")
                if (v.geaendert > 0) add(if (v.geaendert == 1) "1 geänderter Termin bekommt den alten Stand" else "${v.geaendert} geänderte Termine bekommen den alten Stand")
                if (v.personen > 0) add(if (v.personen == 1) "1 Person kommt zurück" else "${v.personen} Personen kommen zurück")
                if (v.vorlagen > 0) add(if (v.vorlagen == 1) "1 Vorlage kommt zurück" else "${v.vorlagen} Vorlagen kommen zurück")
                if (v.listen > 0) add(if (v.listen == 1) "1 Eintrag aus Aufgaben, Essen oder Infos kommt zurück" else "${v.listen} Einträge aus Aufgaben, Essen und Infos kommen zurück")
            }.joinToString(".\n", postfix = ".") + "\n\nWas seitdem neu dazukam, bleibt. Der jetzige Stand wird vorher gesichert."
        }
        AlertDialog(
            onDismissRequest = { if (!laeuft) zurueckholen = null },
            icon = { Icon(Symbole.Zurueckholen, contentDescription = null) },
            title = { Text("Stand vom ${wann(inhalt.erstellt)}") },
            text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                if (v.nichts) {
                    TextButton(onClick = { zurueckholen = null }) { KnopfText("Gut") }
                } else {
                    TextButton(
                        enabled = !laeuft,
                        onClick = {
                            laeuft = true
                            scope.launch {
                                runCatching { sicherung.wiederherstellen(inhalt) }
                                    .onSuccess { melden("Zurückgeholt") }
                                    .onFailure { melden(it.message ?: "Das hat nicht geklappt.") }
                                laeuft = false
                                zurueckholen = null
                            }
                        },
                    ) { KnopfText("Zurückholen") }
                }
            },
            dismissButton = {
                if (!v.nichts) TextButton(onClick = { zurueckholen = null }, enabled = !laeuft) { KnopfText("Abbrechen") }
            },
        )
    }
}

/** Der sichtbare Teil, ohne Kalender (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatenInhalt(
    daten: Kalenderdaten,
    darfSchreiben: Boolean,
    staende: List<Sicherung.Stand>,
    onZurueck: () -> Unit,
    onImportieren: () -> Unit,
    onExport: () -> Unit,
    onZurueckholen: (Sicherung.Stand) -> Unit,
    onJetztSichern: () -> Unit,
    onAlsDatei: () -> Unit,
    onAusDatei: () -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text("Sichern und Umziehen", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Kopf()
            if (darfSchreiben) {
                ImportKnopf(onImportieren)
            }
            Ueberschrift("Termine weitergeben")
            Eintrag(
                KontoSymbole.Teilen,
                "Als Kalenderdatei exportieren",
                "Ganze Familie oder einzelne Personen, für jeden anderen Kalender",
                onExport,
            )
            Ueberschrift("Sicherung")
            SicherungsKarte(staende.firstOrNull())
            staende.take(Sicherung.BEHALTEN).forEach { s -> StandZeile(s, darfSchreiben) { onZurueckholen(s) } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onJetztSichern, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { KnopfText("Jetzt sichern", textAlign = TextAlign.Center) }
                OutlinedButton(onClick = onAlsDatei, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { KnopfText("Als Datei", textAlign = TextAlign.Center) }
            }
            if (darfSchreiben) {
                TextButton(onClick = onAusDatei, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
                    KnopfText("Sicherung aus Datei zurückholen")
                }
            }
        }
    }
}

@Composable
private fun Kopf() {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.primaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Box(Modifier.background(Brush.linearGradient(listOf(schema.primaryContainer, schema.tertiaryContainer.copy(alpha = 0.75f))))) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(schema.surface.copy(alpha = 0.65f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Symbole.Wiederholen, contentDescription = null, tint = schema.primary, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Wechseln ganz einfach", style = MaterialTheme.typography.titleLarge, color = schema.onPrimaryContainer)
                    Text(
                        "Hol deine Termine aus jedem Kalender und nimm sie jederzeit wieder mit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = schema.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/** Der eine Knopf zum Importieren: führt Schritt für Schritt durch den Umzug aus einer anderen App. */
@Composable
private fun ImportKnopf(onClick: () -> Unit) {
    val form = MaterialTheme.shapes.extraLarge
    Surface(onClick = onClick, shape = form, color = kartenFarbe(), modifier = Modifier.fillMaxWidth().padding(top = 6.dp).weicherSchatten(form)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Symbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Importieren", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Termine, Einkaufsliste und Aufgaben aus FamilyWall, Cozi, Google, Bring! und anderen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp).semantics { heading() },
    )
}

@Composable
private fun Eintrag(symbol: ImageVector, titel: String, text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Symbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SicherungsKarte(letzte: Sicherung.Stand?) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbole.Haken, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Automatisch jeden Tag", style = MaterialTheme.typography.titleMedium)
                Text(
                    (letzte?.let { "Zuletzt ${wann(it.erstellt)}. " } ?: "") +
                        "Das Handy hebt die letzten ${Sicherung.BEHALTEN} Stände auf. Zusätzlich sichert der Server jede Nacht alles.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun StandZeile(s: Sicherung.Stand, darfSchreiben: Boolean, onZurueckholen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(wann(s.erstellt).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleSmall)
            Text(
                (if (s.termine == 1) "1 Termin" else "${s.termine} Termine") + " · " + s.anlass,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (darfSchreiben) {
            TextButton(onClick = onZurueckholen, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Zurückholen") }
        }
    }
}

private val uhr = DateTimeFormatter.ofPattern("H:mm", Zeitraum.DEUTSCH)
private val tag = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)

/** "heute 8:12", "gestern 21:03", "Fr 11. Dez 8:00". */
internal fun wann(i: Instant): String {
    val z = i.atZone(ZoneId.systemDefault())
    val heute = LocalDate.now()
    val d = z.toLocalDate()
    return when (d) {
        heute -> "heute ${uhr.format(z)}"
        heute.minusDays(1) -> "gestern ${uhr.format(z)}"
        else -> "${tag.format(z)} ${uhr.format(z)}"
    }
}

// ---------------- Export ----------------

/** Welche Termine in den Export kommen. */
internal fun exportTermine(daten: Kalenderdaten, personen: List<String>, mitVergangenen: Boolean, heute: LocalDate = LocalDate.now()): List<Termin> =
    daten.termine.filter { t ->
        (personen.isEmpty() || t.personen.any { it in personen }) &&
            (mitVergangenen || if (t.wiederholung == null) !t.ende.isBefore(heute) else t.wiederholenBis?.isBefore(heute) != true)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportBlatt(daten: Kalenderdaten, familienName: String, onSchliessen: () -> Unit, onMeldung: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var personen by remember { mutableStateOf<List<String>>(emptyList()) }
    var mitVergangenen by remember { mutableStateOf(true) }
    var mitGeburtstagen by remember { mutableStateOf(true) }
    val termine = remember(daten, personen, mitVergangenen) { exportTermine(daten, personen, mitVergangenen) }
    val geburtstage: List<Person> = if (!mitGeburtstagen) emptyList() else daten.personen.filter { it.geburtstag != null && (personen.isEmpty() || it.id in personen) }
    val wer = when {
        personen.isEmpty() -> familienName.ifBlank { "Familie" }
        else -> personen.mapNotNull { daten.person(it)?.name }.joinToString(", ")
    }
    val dateiname = Dateien.dateiname("FamilienZeit $wer ${LocalDate.now()}.ics")
    fun inhalt() = Ics.schreiben(termine, daten, "FamilienZeit – $wer", geburtstage)

    val speichern = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Ics.MIME)) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = Dateien.schreiben(context, uri, inhalt())
            onMeldung(if (ok) "Kalenderdatei gespeichert" else "Speichern hat nicht geklappt")
            if (ok) onSchliessen()
        }
    }

    ModalBottomSheet(onDismissRequest = onSchliessen, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Als Kalenderdatei exportieren", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text("Wessen Termine?", style = MaterialTheme.typography.titleMedium)
            if (daten.personen.isNotEmpty()) {
                PersonenWahl(daten.personen, personen) { personen = it }
                Text(
                    if (personen.isEmpty()) "Nichts gewählt: die ganze Familie." else "Nur Termine dieser Personen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Schalter("Vergangene Termine mitnehmen", "Für einen kompletten Umzug", mitVergangenen) { mitVergangenen = it }
            Schalter("Geburtstage mitnehmen", "Jährlich wiederkehrend", mitGeburtstagen) { mitGeburtstagen = it }
            val n = termine.size + geburtstage.size
            Text(
                if (n == 1) "1 Eintrag" else "$n Einträge",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { speichern.launch(dateiname) },
                    enabled = n > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) { KnopfText("Speichern", maxLines = 1) }
                Button(
                    onClick = {
                        scope.launch {
                            runCatching { Dateien.dateiTeilen(context, dateiname, inhalt(), Ics.MIME, betreff = "Termine: $wer") }
                                .onFailure { onMeldung("Teilen hat nicht geklappt") }
                        }
                    },
                    enabled = n > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) {
                    Icon(KontoSymbole.Teilen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    KnopfText("Teilen", maxLines = 1)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun Schalter(titel: String, text: String, an: Boolean, onAendern: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = an, role = Role.Switch, onValueChange = rememberHaptik().schalterMit(onAendern)),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = an, onCheckedChange = null)
    }
}
