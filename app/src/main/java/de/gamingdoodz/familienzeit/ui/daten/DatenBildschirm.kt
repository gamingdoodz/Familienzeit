package de.gamingdoodz.familienzeit.ui.daten

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel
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
    /** Gleich die Seite „Sicherung“ zeigen (für die Bilder). */
    startSicherung: Boolean = false,
) {
    var sicherung by rememberSaveable { mutableStateOf(startSicherung) }
    BackHandler(enabled = sicherung) { sicherung = false }
    var alleStaende by remember { mutableStateOf(false) }
    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text(if (sicherung) "Sicherung" else "Sichern und Umziehen", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = { if (sicherung) sicherung = false else onZurueck() }) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .fillMaxSize()
                // Jede Seite fängt oben an
                .verticalScroll(key(sicherung) { rememberScrollState() })
                .padding(bottom = 32.dp),
        ) {
            if (sicherung) {
                SicherungsSeite(
                    staende, darfSchreiben, alleStaende, { alleStaende = true },
                    onZurueckholen, onJetztSichern, onAlsDatei, onAusDatei,
                )
            } else {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (darfSchreiben) {
                        WegKarte(Symbole.Importieren, "Importieren", "Aus Kalenderdatei, Link, Foto oder anderer App", onImportieren)
                    }
                    WegKarte(Symbole.Exportieren, "Exportieren", "Termine als Kalenderdatei weitergeben", onExport)
                    WegKarte(
                        Symbole.Sicherung,
                        "Sicherung",
                        staende.firstOrNull()?.let { "Automatisch, zuletzt ${wann(it.erstellt)}" } ?: "Jeden Tag von selbst",
                    ) { sicherung = true }
                }
            }
        }
    }
}

private const val WENIGE = 3

/** Eine Karte zum Antippen: Symbol, Name, eine Zeile Erklärung. Alle Wege hier und beim Importieren sehen so aus. */
@Composable
internal fun WegKarte(symbol: ImageVector, titel: String, text: String, onClick: () -> Unit) {
    val form = MaterialTheme.shapes.large
    val haptik = rememberHaptik()
    Surface(
        onClick = { haptik.tippen(); onClick() },
        shape = form,
        color = kartenFarbe(),
        modifier = Modifier.fillMaxWidth().weicherSchatten(form, 3.dp),
    ) {
        Row(Modifier.heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Kachel(symbol)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Symbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Stand der täglichen Sicherung, frühere Stände und die Sicherung als Datei. */
@Composable
private fun SicherungsSeite(
    staende: List<Sicherung.Stand>,
    darfSchreiben: Boolean,
    alle: Boolean,
    onAlle: () -> Unit,
    onZurueckholen: (Sicherung.Stand) -> Unit,
    onJetztSichern: () -> Unit,
    onAlsDatei: () -> Unit,
    onAusDatei: () -> Unit,
) {
    Gruppe {
        Zeile(
            Symbole.Haken,
            "Jeden Tag von selbst",
            staende.firstOrNull()?.let { "Zuletzt ${wann(it.erstellt)}" } ?: "Noch keine Sicherung",
            Modifier.padding(top = 6.dp),
        )
        Zeile(Symbole.Sicherung, "Jetzt sichern", "Zusätzlich, auf diesem Handy", onClick = onJetztSichern)
    }
    if (staende.isNotEmpty()) {
        Gruppe {
            Ueberschrift(if (darfSchreiben) "Früheren Stand zurückholen" else "Frühere Stände")
            // Erst nur die neuesten: zehn Zeilen drängen sonst den Rest weg
            staende.take(if (alle) Sicherung.BEHALTEN else WENIGE).forEach { s ->
                Zeile(
                    null,
                    wann(s.erstellt).replaceFirstChar { it.uppercase() },
                    (if (s.termine == 1) "1 Termin" else "${s.termine} Termine") + " · " + s.anlass,
                    onClick = if (darfSchreiben) ({ onZurueckholen(s) }) else null,
                )
            }
            if (!alle && staende.size > WENIGE) {
                TextButton(onClick = onAlle, modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp)) { KnopfText("Ältere zeigen") }
            }
        }
    }
    Gruppe {
        Ueberschrift("Als Datei")
        Zeile(Symbole.Exportieren, "In Datei speichern", "Zum Aufheben oder für ein neues Handy", onClick = onAlsDatei)
        if (darfSchreiben) Zeile(Symbole.Importieren, "Aus Datei zurückholen", "Gespeicherte Sicherung auswählen", onClick = onAusDatei)
    }
}

@Composable
private fun Zeile(symbol: ImageVector?, titel: String, text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        leadingContent = symbol?.let { { Kachel(it) } },
        trailingContent = onClick?.let { { Icon(Symbole.Weiter, contentDescription = null) } },
        modifier = (if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).then(modifier),
    )
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp).semantics { heading() },
    )
}

/** Überschrift über einer Reihe von [WegKarte]n. */
@Composable
internal fun Abschnitt(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
    )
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
            Text("Exportieren", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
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
            TextButton(
                onClick = {
                    onSchliessen()
                    TerminAuswahl.oeffnen()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { KnopfText("Einzelne Termine auswählen") }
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
