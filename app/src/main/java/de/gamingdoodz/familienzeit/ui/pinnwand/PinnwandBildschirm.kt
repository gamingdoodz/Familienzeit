package de.gamingdoodz.familienzeit.ui.pinnwand

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Haengedauer
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Pinnwand
import de.gamingdoodz.familienzeit.daten.Zettel
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf
import de.gamingdoodz.familienzeit.ui.kalender.farbeVon
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate

const val PINNWAND_TITEL = "Pinnwand"

/** Pinnwand der Familie: kurze Zettel, die nach ein paar Tagen von selbst verschwinden. */
@Composable
fun PinnwandBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: (() -> Unit)?) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    val haptik = rememberHaptik()

    fun melden(text: String, rueckgaengig: (suspend () -> Unit)? = null) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            val r = leiste.showSnackbar(
                message = text,
                actionLabel = if (rueckgaengig != null) "Rückgängig" else null,
                withDismissAction = rueckgaengig != null,
                duration = if (rueckgaengig != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) rueckgaengig?.let { runCatching { it() } }
        }
    }

    fun versuchen(block: suspend () -> Unit) {
        scope.launch { runCatching { block() }.onFailure { melden(it.message ?: "Das hat nicht geklappt.") } }
    }

    PinnwandInhalt(
        zettel = kalender.zettel,
        personen = kalender.daten.personen,
        heute = LocalDate.now(),
        darfSchreiben = darfSchreiben,
        leiste = leiste,
        onZurueck = onZurueck,
        onSpeichern = { z -> haptik.fertig(); versuchen { kalender.zettelSpeichern(z) } },
        onAbnehmen = { z ->
            haptik.deutlich()
            versuchen {
                val weg = kalender.zettelLoeschen(z.id) ?: return@versuchen
                melden("Zettel abgenommen") { kalender.zettelZurueck(weg) }
            }
        },
    )
}

/** Der sichtbare Teil, ohne Kalender (auch für die Bilder der App). */
@Composable
fun PinnwandInhalt(
    zettel: List<Zettel>,
    personen: List<Person>,
    heute: LocalDate,
    darfSchreiben: Boolean,
    onZurueck: (() -> Unit)?,
    onSpeichern: (Zettel) -> Unit,
    onAbnehmen: (Zettel) -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
) {
    // Kennung des offenen Zettels, "" = neuer; so bleibt er beim Drehen offen
    var offen by rememberSaveable { mutableStateOf<String?>(null) }
    val liste = remember(zettel, heute) { Pinnwand.haengend(zettel, heute) }
    val haptik = rememberHaptik()

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.statusBarsPadding().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            ) {
                if (onZurueck != null) {
                    IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                    Spacer(Modifier.width(4.dp))
                } else {
                    Spacer(Modifier.width(16.dp))
                }
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                    Text(
                        "Für die ganze Familie",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(PINNWAND_TITEL, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
    ) { innen ->
        BoxWithConstraints(Modifier.padding(innen).fillMaxSize()) {
            // Je größer die Schrift, desto breiter die Zettel: lange Wörter sollen nicht mitten im Wort umbrechen
            val breite = 156.dp * LocalDensity.current.fontScale
            val spalten = ((maxWidth - 32.dp + 12.dp) / (breite + 12.dp)).toInt().coerceIn(1, 4)
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(if (liste.size == 1) 1 else spalten),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = PlatzFuerKnopf),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (liste.isEmpty()) item(key = "leer", span = StaggeredGridItemSpan.FullLine) { Leer(darfSchreiben) }
                if (darfSchreiben) {
                    item(key = "neu", span = StaggeredGridItemSpan.FullLine) {
                        FilledTonalButton(
                            onClick = { haptik.tippen(); offen = "" },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText("Neuer Zettel", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                items(liste, key = { it.id }) { z ->
                    ZettelKarte(
                        z, personen, heute,
                        onClick = if (darfSchreiben) ({ haptik.tippen(); offen = z.id }) else null,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    offen?.let { id ->
        val z = if (id.isEmpty()) null else zettel.firstOrNull { it.id == id }
        // Inzwischen von jemand anderem abgenommen
        if (id.isNotEmpty() && z == null) {
            LaunchedEffect(id) { offen = null }
        } else {
            ZettelBearbeiten(
                zettel = z,
                heute = heute,
                onSpeichern = { onSpeichern(it); offen = null },
                onAbnehmen = z?.let { { onAbnehmen(it); offen = null } },
                onAbbrechen = { offen = null },
            )
        }
    }
}

/** Ein Zettel in der Farbe der Person, die ihn geschrieben hat. [onClick] null = nur lesen. */
@Composable
fun ZettelKarte(z: Zettel, personen: List<Person>, heute: LocalDate, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val person = Pinnwand.person(z, personen)
    val farben = terminFarben(farbeVon(person), kraeftig = true)
    val form = RoundedCornerShape(20.dp)
    val bis = z.bis?.let { Pinnwand.bisText(it, heute) }
    val gelesen = listOfNotNull("Zettel" + (person?.let { " von ${it.name}" } ?: ""), z.text, bis).joinToString(", ")
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, 4.dp)
            .clip(form)
            .background(kartenFarbe())
            .background(farben.flaeche)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = "Ändern oder abnehmen", role = Role.Button, onClick = onClick) else Modifier)
            .clearAndSetSemantics { contentDescription = gelesen }
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                z.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = farben.text,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Icon(Symbole.Pin, contentDescription = null, tint = farben.leise, modifier = Modifier.size(20.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (person != null) {
                PersonBild(person, groesse = 28.dp)
                Spacer(Modifier.width(8.dp))
            }
            Column {
                if (person != null) {
                    Text(person.name, style = MaterialTheme.typography.labelLarge, color = farben.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (bis != null) Text(bis, style = MaterialTheme.typography.bodySmall, color = farben.leise)
            }
        }
    }
}

/**
 * Baustein für die Startseite: die neuesten Zettel, Antippen öffnet die Pinnwand.
 * Ohne Zettel nur eine Zeile zum Schreiben, für Kinder dann gar nichts.
 */
@Composable
fun PinnwandKarte(
    zettel: List<Zettel>,
    personen: List<Person>,
    heute: LocalDate,
    darfSchreiben: Boolean,
    onOeffnen: () -> Unit,
    modifier: Modifier = Modifier,
    hoechstens: Int = 3,
) {
    val liste = remember(zettel, heute) { Pinnwand.haengend(zettel, heute) }
    if (liste.isEmpty() && !darfSchreiben) return
    val schema = MaterialTheme.colorScheme
    val form = RoundedCornerShape(24.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, 4.dp)
            .clip(form)
            .background(kartenFarbe())
            .clickable(onClickLabel = "Pinnwand öffnen", role = Role.Button, onClick = onOeffnen)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbole.Pin, contentDescription = null, tint = schema.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            // Halbe Breite: Schrift schrumpft etwas, statt mitten im Wort umzubrechen
            KnopfText(PINNWAND_TITEL, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start, modifier = Modifier.weight(1f).semantics { heading() })
            Icon(Symbole.Weiter, contentDescription = null, tint = schema.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        liste.take(hoechstens).forEach { z ->
            val person = Pinnwand.person(z, personen)
            val farben = terminFarben(farbeVon(person))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(farben.flaeche, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (person != null) {
                    PersonBild(person, groesse = 26.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    z.text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = farben.text,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val mehr = liste.size - hoechstens
        if (liste.isEmpty() || mehr > 0) {
            Text(
                if (liste.isEmpty()) "Kein Zettel da. Antippen und einen schreiben." else if (mehr == 1) "und 1 weiterer Zettel" else "und $mehr weitere Zettel",
                style = MaterialTheme.typography.bodyMedium,
                color = schema.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Leer(darfSchreiben: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Icon(Symbole.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Spacer(Modifier.size(10.dp))
        Text("Noch kein Zettel", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Text(
            if (darfSchreiben) "„Schlüssel liegt bei Oma“: Alle in der Familie sehen den Zettel, nach ein paar Tagen verschwindet er von selbst." else "Hier hängen kurze Zettel für die Familie.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Zettel schreiben oder ändern: Text und wie lange er hängt. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZettelBearbeiten(zettel: Zettel?, heute: LocalDate, onSpeichern: (Zettel) -> Unit, onAbnehmen: (() -> Unit)?, onAbbrechen: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(zettel?.text.orEmpty()) }
    // Beim Ändern bleibt der Tag, solange man keine andere Dauer antippt
    var dauer by rememberSaveable { mutableStateOf(if (zettel?.bis == null) Haengedauer.DREI_TAGE else null) }
    val bis = dauer?.bis(heute) ?: zettel?.bis
    val haptik = rememberHaptik()
    val eingabe = remember { FocusRequester() }
    if (zettel == null) LaunchedEffect(Unit) { runCatching { eingabe.requestFocus() } }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (zettel == null) "Neuer Zettel" else "Zettel ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(Pinnwand.LAENGE) },
                    label = { Text("Was sollen alle wissen?") },
                    placeholder = { Text("z. B. Schlüssel liegt bei Oma") },
                    minLines = 3,
                    maxLines = 8,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().focusRequester(eingabe),
                )
                Text("Wie lange hängt er?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp).semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Haengedauer.entries.forEach { d ->
                        FilterChip(
                            selected = dauer == d,
                            onClick = { haptik.tippen(); dauer = d },
                            label = { KnopfText(d.titel, maxLines = 1) },
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                if (bis != null) {
                    Text(
                        "Hängt " + Pinnwand.bisText(bis, heute) + ", dann verschwindet er von selbst.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onAbnehmen != null) {
                    TextButton(
                        onClick = onAbnehmen,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { KnopfText("Zettel abnehmen") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSpeichern((zettel ?: Zettel("", "", null)).copy(text = text.trim(), bis = bis)) },
                enabled = text.isNotBlank(),
            ) { KnopfText(if (zettel == null) "Anpinnen" else "Speichern") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") } },
    )
}
