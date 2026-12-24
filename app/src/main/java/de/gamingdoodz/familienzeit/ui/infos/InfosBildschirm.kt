package de.gamingdoodz.familienzeit.ui.infos

import androidx.compose.foundation.layout.Box
import de.gamingdoodz.familienzeit.ui.theme.paarweise
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import de.gamingdoodz.familienzeit.ui.listen.plusInLeiste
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Notruf
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch

/** Wichtige Infos der Familie: Telefonnummern (Tippen ruft an), Notizen, Notrufnummern. */
@Composable
fun InfosBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: (() -> Unit)?) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    val haptik = rememberHaptik()
    val context = LocalContext.current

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

    InfosInhalt(
        infos = kalender.infos,
        darfSchreiben = darfSchreiben,
        leiste = leiste,
        onZurueck = onZurueck,
        onAnrufen = { nummer ->
            haptik.tippen()
            // Nur die Telefon-App mit der Nummer öffnen, gewählt wird dort (keine Berechtigung nötig)
            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$nummer"))) }
                .onFailure { melden("Keine Telefon-App gefunden.") }
        },
        onSpeichern = { i -> haptik.fertig(); versuchen { kalender.infoSpeichern(i) } },
        onLoeschen = { i ->
            haptik.deutlich()
            versuchen {
                val weg = kalender.infoLoeschen(i.id) ?: return@versuchen
                melden("„${Infos.titelOhneBild(weg)}“ gelöscht") { kalender.infoZurueck(weg) }
            }
        },
    )
}

/** Der sichtbare Teil, ohne Kalender (auch für die Bilder der App). */
@Composable
fun InfosInhalt(
    infos: List<Info>,
    darfSchreiben: Boolean,
    onZurueck: (() -> Unit)?,
    onAnrufen: (String) -> Unit,
    onSpeichern: (Info) -> Unit,
    onLoeschen: (Info) -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
) {
    var bearbeiten by remember { mutableStateOf<Info?>(null) }
    var frage by rememberSaveable { mutableStateOf("") }
    val liste = remember(infos, frage) { Infos.suchen(Infos.sortiert(infos), frage) }
    val haptik = rememberHaptik()
    val plusInDerLeiste = plusInLeiste("Neue Info", aktiv = darfSchreiben) { bearbeiten = Info("", "") }

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 16.dp, bottom = 8.dp)) {
                    // Ohne Zurück-Pfeil, wenn die Liste ein Bereich der unteren Leiste ist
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
                        Text("Wichtige Infos", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (infos.size > 5) Suchfeld(frage) { frage = it }
            }
        },
    ) { innen ->
        val zwei = doppelt()
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(innen).fillMaxSize(),
        ) {
            // Ohne untere Leiste (oben rechts geöffnet): fester Knopf oben statt schwebendem Plus, der nichts verdeckt
            if (darfSchreiben && !plusInDerLeiste && infos.isNotEmpty()) {
                item(key = "neu") {
                    FilledTonalButton(
                        onClick = { haptik.tippen(); bearbeiten = Info("", "") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Neue Info", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (infos.isEmpty()) {
                item(key = "leer") { Leer(darfSchreiben) { titel -> bearbeiten = Info("", titel) } }
            } else if (liste.isEmpty()) {
                item(key = "nichts") {
                    Text(
                        "Nichts gefunden",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            paarweise(liste, zwei, key = { it.id }) { i, m ->
                InfoKarte(i, darfSchreiben, onAnrufen, onBearbeiten = { bearbeiten = i }, modifier = m)
            }
            if (frage.isBlank()) {
                item(key = "notruf_kopf") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 14.dp)) {
                        Icon(Symbole.Sirene, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Notruf",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                }
                paarweise(Infos.NOTRUFE, zwei, key = { "n_" + it.nummer }) { n, m -> Box(m) { NotrufZeile(n, onAnrufen) } }
            }
        }
    }

    bearbeiten?.let { i ->
        InfoBearbeiten(
            info = i,
            onSpeichern = { onSpeichern(it); bearbeiten = null },
            onLoeschen = if (i.id.isNotBlank()) ({ onLoeschen(i); bearbeiten = null }) else null,
            onAbbrechen = { bearbeiten = null },
        )
    }
}

@Composable
private fun Suchfeld(frage: String, onFrage: (String) -> Unit) {
    TextField(
        value = frage,
        onValueChange = onFrage,
        singleLine = true,
        leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
        placeholder = { Text("Suchen", maxLines = 1) },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = kartenFarbe(),
            unfocusedContainerColor = kartenFarbe(),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 52.dp)
            .weicherSchatten(CircleShape, 3.dp)
            .semantics { contentDescription = "Infos durchsuchen" },
    )
}

/** Eine Info: Bild, Titel, großer Knopf mit der Nummer, darunter die Notiz (lange drücken zum Kopieren). */
@Composable
private fun InfoKarte(i: Info, darfSchreiben: Boolean, onAnrufen: (String) -> Unit, onBearbeiten: () -> Unit, modifier: Modifier = Modifier) {
    val schema = MaterialTheme.colorScheme
    val form = RoundedCornerShape(24.dp)
    val nummer = Infos.waehlbar(i.telefon)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, 4.dp)
            .background(kartenFarbe(), form)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Bildsymbol(Infos.bild(i), groesse = 30.dp, farbe = schema.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                Infos.titelOhneBild(i),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (i.oben) Icon(Symbole.Pin, contentDescription = "Oben angeheftet", tint = schema.tertiary, modifier = Modifier.padding(horizontal = 4.dp).size(18.dp))
            if (darfSchreiben) {
                IconButton(onClick = onBearbeiten) {
                    Icon(Symbole.Stift, contentDescription = "${Infos.titelOhneBild(i)} ändern", tint = schema.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (nummer.isNotBlank()) {
            FilledTonalButton(
                onClick = { onAnrufen(nummer) },
                modifier = Modifier.padding(top = 4.dp, end = 12.dp).heightIn(min = 48.dp).semantics { contentDescription = "${i.telefon} anrufen" },
            ) {
                Icon(Symbole.Telefon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                KnopfText(i.telefon.trim(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }
        if (i.notiz.isNotBlank()) {
            SelectionContainer {
                Text(
                    i.notiz.trim(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, end = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun NotrufZeile(n: Notruf, onAnrufen: (String) -> Unit) {
    val schema = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(schema.errorContainer.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Bildsymbol(n.bild, groesse = 26.dp, farbe = schema.error)
        Spacer(Modifier.width(12.dp))
        Text(n.titel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        TextButton(
            onClick = { onAnrufen(n.nummer) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "${n.titel}, ${n.nummer.toList().joinToString(" ")} anrufen" },
        ) { KnopfText(n.nummer, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = schema.error) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Leer(darfSchreiben: Boolean, onVorschlag: (String) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
    ) {
        Icon(Symbole.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Spacer(Modifier.size(10.dp))
        Text("Noch keine Infos", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Text(
            if (darfSchreiben) {
                "Kinderarzt, Kita, Babysitter, WLAN: einmal eintragen, alle in der Familie haben es dabei. Tippen auf die Nummer ruft an."
            } else {
                "Hier stehen wichtige Nummern und Notizen der Familie."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (darfSchreiben) {
            Spacer(Modifier.size(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Infos.VORSCHLAEGE.forEach { v ->
                    SuggestionChip(
                        onClick = { onVorschlag(v) },
                        label = { KnopfText(v, maxLines = 1) },
                        icon = { Bildsymbol(Infos.bild(Info("", v)), groesse = 18.dp) },
                        shape = CircleShape,
                        // Volle 48 dp Tippfläche, auch wenn die Vorschläge bei großer Schrift mehrzeilig stehen
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

/** Info anlegen oder ändern: Titel, Telefon, Notiz, oben anheften. */
@Composable
private fun InfoBearbeiten(info: Info, onSpeichern: (Info) -> Unit, onLoeschen: (() -> Unit)?, onAbbrechen: () -> Unit) {
    var titel by remember { mutableStateOf(info.titel) }
    var telefon by remember { mutableStateOf(info.telefon) }
    var notiz by remember { mutableStateOf(info.notiz) }
    var oben by remember { mutableStateOf(info.oben) }
    val haptik = rememberHaptik()
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (info.id.isBlank()) "Neue Info" else "Info ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = titel,
                    onValueChange = { titel = it.take(120) },
                    label = { Text("Was") },
                    placeholder = { Text("z. B. Kinderarzt Dr. Sommer", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = telefon,
                    onValueChange = { telefon = it.take(40) },
                    label = { Text("Telefon (freiwillig)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notiz,
                    onValueChange = { notiz = it.take(2000) },
                    label = { Text("Notiz (freiwillig)") },
                    placeholder = { Text("Adresse, Sprechzeiten, Passwort …") },
                    minLines = 3,
                    maxLines = 8,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().schalterZeile(oben) { oben = it }) {
                    Text("Oben anheften", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = oben, onCheckedChange = null)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSpeichern(info.copy(titel = titel.trim(), telefon = telefon.trim(), notiz = notiz.trim(), oben = oben)) },
                enabled = titel.isNotBlank(),
            ) { KnopfText("Speichern") }
        },
        dismissButton = {
            Row {
                if (onLoeschen != null) {
                    TextButton(onClick = onLoeschen, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        KnopfText("Löschen")
                    }
                }
                TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") }
            }
        },
    )
}
