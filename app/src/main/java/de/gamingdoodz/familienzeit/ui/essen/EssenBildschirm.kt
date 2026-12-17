package de.gamingdoodz.familienzeit.ui.essen

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Mahlzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.IsoFields

private val WOCHENTAG = listOf("MO", "DI", "MI", "DO", "FR", "SA", "SO")
private val WOCHENTAG_LANG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")

/** Essensplan der Woche: was gibt es wann, Zutaten mit einem Tipp auf die Einkaufsliste. */
@Composable
fun EssenBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: (() -> Unit)?, einkauf: Boolean = true, onZurEinkaufsliste: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    val haptik = rememberHaptik()
    val heute = remember { LocalDate.now() }
    var montag by rememberSaveable { mutableStateOf(Aufgaben.wochenbeginn(heute)) }

    fun melden(text: String, aktion: String? = null, tun: (suspend () -> Unit)? = null) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            val r = leiste.showSnackbar(
                message = text,
                actionLabel = aktion,
                withDismissAction = aktion != null,
                duration = if (aktion != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) tun?.let { runCatching { it() } }
        }
    }

    fun versuchen(block: suspend () -> Unit) {
        scope.launch { runCatching { block() }.onFailure { melden(it.message ?: "Das hat nicht geklappt.") } }
    }

    EssenInhalt(
        gerichte = kalender.essen,
        montag = montag,
        heute = heute,
        darfSchreiben = darfSchreiben,
        leiste = leiste,
        onWoche = { haptik.tippen(); montag = it },
        onZurueck = onZurueck,
        onSpeichern = { g -> haptik.fertig(); versuchen { kalender.gerichtSpeichern(g) } },
        onLoeschen = { g ->
            haptik.deutlich()
            versuchen {
                val weg = kalender.gerichtLoeschen(g.id) ?: return@versuchen
                melden("„${Essen.titelOhneBild(weg)}“ gelöscht", "Rückgängig") { kalender.gerichtZurueck(weg) }
            }
        },
        onEinkaufen = if (!einkauf) null else { liste ->
            val text = Essen.einkaufText(liste)
            if (text.isBlank()) return@EssenInhalt
            haptik.fertig()
            versuchen {
                val e = kalender.einkaufEintragen(text)
                val neu = e.neu.size + e.wieder.size
                melden(
                    when {
                        neu == 0 -> "Steht schon alles auf der Einkaufsliste"
                        neu == 1 -> "1 Zutat auf der Einkaufsliste"
                        else -> "$neu Zutaten auf der Einkaufsliste"
                    },
                    "Ansehen",
                ) { onZurEinkaufsliste() }
            }
        },
    )
}

/** Der sichtbare Teil, ohne Kalender (auch für die Bilder der App). */
@Composable
fun EssenInhalt(
    gerichte: List<Gericht>,
    montag: LocalDate,
    heute: LocalDate,
    darfSchreiben: Boolean,
    onWoche: (LocalDate) -> Unit,
    onZurueck: (() -> Unit)?,
    onSpeichern: (Gericht) -> Unit,
    onLoeschen: (Gericht) -> Unit,
    /** Null, wenn die Einkaufsliste ausgeschaltet ist: dann keine Einkaufen-Knöpfe. */
    onEinkaufen: ((List<Gericht>) -> Unit)?,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
) {
    val woche = remember(gerichte, montag) { Essen.woche(gerichte, montag) }
    val alleDerWoche = woche.flatMap { it.second }
    val mitZutaten = alleDerWoche.filter { it.zutaten.isNotBlank() && it.tag >= heute }
    var bearbeiten by remember { mutableStateOf<Gericht?>(null) }
    // Plus in der Leiste: Gericht eintragen, in dieser Woche für heute, sonst für den ersten Tag der Woche
    plusInLeiste("Gericht eintragen", aktiv = darfSchreiben) {
        val tag = if (heute >= montag && heute < montag.plusDays(7)) heute else montag
        val schon = woche.firstOrNull { it.first == tag }?.second.orEmpty()
        bearbeiten = Gericht("", tag, if (schon.any { it.mahlzeit == Mahlzeit.ABEND }) Mahlzeit.MITTAG else Mahlzeit.ABEND, "")
    }

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = { Kopf(montag, heute, onWoche, onZurueck) },
    ) { innen ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(innen).fillMaxSize(),
        ) {
            items(woche, key = { it.first.toString() }) { (tag, liste) ->
                TagKarte(
                    tag = tag,
                    heute = heute,
                    gerichte = liste,
                    darfSchreiben = darfSchreiben,
                    onNeu = { bearbeiten = Gericht("", tag, if (liste.any { it.mahlzeit == Mahlzeit.ABEND }) Mahlzeit.MITTAG else Mahlzeit.ABEND, "") },
                    onGericht = { if (darfSchreiben) bearbeiten = it },
                    onEinkaufen = onEinkaufen?.let { e -> { g: Gericht -> e(listOf(g)) } },
                )
            }
            if (darfSchreiben && mitZutaten.isNotEmpty() && onEinkaufen != null) {
                item(key = "einkaufen") {
                    FilledTonalButton(
                        onClick = { onEinkaufen(mitZutaten) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 6.dp),
                    ) {
                        Icon(Symbole.Einkauf, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (montag == Aufgaben.wochenbeginn(heute)) "Zutaten der Woche einkaufen" else "Zutaten dieser Woche einkaufen",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    bearbeiten?.let { g ->
        GerichtBearbeiten(
            gericht = g,
            montag = montag,
            alle = gerichte,
            onSpeichern = { onSpeichern(it); bearbeiten = null },
            onLoeschen = if (g.id.isNotBlank()) ({ onLoeschen(g); bearbeiten = null }) else null,
            onAbbrechen = { bearbeiten = null },
        )
    }
}

/** Monat kurz: „Dez.“, kurze Namen bleiben ganz („Mai“, „Juni“, „März“). */
private fun kurz(tag: LocalDate): String = MONATE[tag.monthValue - 1].let { if (it.length > 4) it.take(3) + "." else it }

@Composable
private fun Kopf(montag: LocalDate, heute: LocalDate, onWoche: (LocalDate) -> Unit, onZurueck: (() -> Unit)?) {
    val sonntag = montag.plusDays(6)
    val diese = Aufgaben.wochenbeginn(heute)
    val zeitraum = if (montag.month == sonntag.month) {
        // Kurz („14.–20. Dez.“), damit die Zeile auf schmalen Handys mit großer Schrift nicht abgeschnitten wird
        "${montag.dayOfMonth}.–${sonntag.dayOfMonth}. ${kurz(montag)}"
    } else {
        "${montag.dayOfMonth}. ${kurz(montag)} – ${sonntag.dayOfMonth}. ${kurz(sonntag)}"
    }
    Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 8.dp, bottom = 4.dp)) {
            // Ohne Zurück-Pfeil, wenn die Liste ein Bereich der unteren Leiste ist
            if (onZurueck != null) {
                IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                Text(
                    when (montag) {
                        diese -> "Diese Woche"
                        diese.plusWeeks(1) -> "Nächste Woche"
                        diese.minusWeeks(1) -> "Letzte Woche"
                        else -> "KW ${montag.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
                    } + " · " + zeitraum,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("Essensplan", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { onWoche(montag.minusWeeks(1)) }) {
                Icon(Symbole.Weiter, contentDescription = "Woche davor", modifier = Modifier.rotate(180f))
            }
            IconButton(onClick = { onWoche(montag.plusWeeks(1)) }) {
                Icon(Symbole.Weiter, contentDescription = "Nächste Woche")
            }
        }
        if (montag != diese) {
            TextButton(onClick = { onWoche(diese) }, modifier = Modifier.padding(start = 56.dp)) { Text("Zurück zu dieser Woche") }
        }
    }
}

/** Ein Tag: Datum links (heute farbig), rechts die Gerichte und „Was gibt es?“. */
@Composable
private fun TagKarte(
    tag: LocalDate,
    heute: LocalDate,
    gerichte: List<Gericht>,
    darfSchreiben: Boolean,
    onNeu: () -> Unit,
    onGericht: (Gericht) -> Unit,
    onEinkaufen: ((Gericht) -> Unit)?,
) {
    val schema = MaterialTheme.colorScheme
    val form = RoundedCornerShape(24.dp)
    val istHeute = tag == heute
    val vorbei = tag < heute
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weicherSchatten(form, if (vorbei) 0.dp else 4.dp)
            .background(if (vorbei) kartenFarbe().copy(alpha = 0.6f) else kartenFarbe(), form)
            .then(if (istHeute) Modifier.border(2.dp, schema.primary.copy(alpha = 0.6f), form) else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(min = 60.dp)
                .background(if (istHeute) schema.primary else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp, horizontal = 6.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = (if (istHeute) "Heute, " else "") + "${WOCHENTAG_LANG[tag.dayOfWeek.value - 1]}, ${tag.dayOfMonth}. ${MONATE[tag.monthValue - 1]}"
                },
        ) {
            Text(
                if (istHeute) "Heute" else WOCHENTAG[tag.dayOfWeek.value - 1],
                style = MaterialTheme.typography.labelLarge,
                color = if (istHeute) schema.onPrimary else schema.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                "${tag.dayOfMonth}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (istHeute) schema.onPrimary else if (vorbei) schema.onSurfaceVariant else schema.onSurface,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            gerichte.forEach { g -> GerichtZeile(g, darfSchreiben, { onGericht(g) }, onEinkaufen?.let { e -> { e(g) } }) }
            if (darfSchreiben) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = "Gericht eintragen") { onNeu() }
                        .padding(horizontal = 8.dp),
                ) {
                    Icon(Symbole.Plus, contentDescription = null, tint = schema.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (gerichte.isEmpty()) "Was gibt es?" else "Noch etwas",
                        style = MaterialTheme.typography.titleSmall,
                        color = schema.primary,
                    )
                }
            } else if (gerichte.isEmpty()) {
                Text(
                    "Noch nichts geplant",
                    style = MaterialTheme.typography.bodyLarge,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun GerichtZeile(g: Gericht, darfSchreiben: Boolean, onClick: () -> Unit, onEinkaufen: (() -> Unit)?) {
    val schema = MaterialTheme.colorScheme
    val n = Essen.anzahlZutaten(g)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(schema.secondaryContainer.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .heightIn(min = 56.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clickable(enabled = darfSchreiben, role = Role.Button, onClickLabel = "Ändern", onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${g.mahlzeit.text}: ${Essen.titelOhneBild(g)}" + if (n > 0) ", $n Zutaten" else ""
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Bildsymbol(Essen.bild(g), groesse = 28.dp, farbe = schema.tertiary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(g.mahlzeit.text, style = MaterialTheme.typography.labelMedium, color = schema.onSurfaceVariant, maxLines = 1)
                Text(
                    Essen.titelOhneBild(g),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (darfSchreiben && n > 0 && onEinkaufen != null) {
            IconButton(onClick = onEinkaufen) {
                Icon(Symbole.Einkauf, contentDescription = "Zutaten für ${Essen.titelOhneBild(g)} einkaufen", tint = schema.primary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Gericht eintragen oder ändern: Tag, Mahlzeit, was, Zutaten. Lieblingsgerichte füllen mit einem Tipp aus. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GerichtBearbeiten(
    gericht: Gericht,
    montag: LocalDate,
    alle: List<Gericht>,
    onSpeichern: (Gericht) -> Unit,
    onLoeschen: (() -> Unit)?,
    onAbbrechen: () -> Unit,
) {
    var titel by remember { mutableStateOf(gericht.titel) }
    var zutaten by remember { mutableStateOf(gericht.zutaten) }
    var mahlzeit by remember { mutableStateOf(gericht.mahlzeit) }
    var tag by remember { mutableStateOf(gericht.tag) }
    val neu = gericht.id.isBlank()
    val schonDa = remember(alle, montag) { Essen.woche(alle, montag).flatMap { it.second }.map { it.titel } }
    val lieblinge = remember(alle, schonDa) { Essen.lieblinge(alle, schonDa, 8) }

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (neu) "Was gibt es?" else "Gericht ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0L until 7L).map { montag.plusDays(it) }.forEach { t ->
                        FilterChip(
                            selected = tag == t,
                            onClick = { tag = t },
                            label = { Text(WOCHENTAG[t.dayOfWeek.value - 1].lowercase().replaceFirstChar { it.uppercase() }) },
                            shape = CircleShape,
                            modifier = Modifier.semantics { contentDescription = WOCHENTAG_LANG[t.dayOfWeek.value - 1] },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Mahlzeit.entries.forEach { m ->
                        FilterChip(selected = mahlzeit == m, onClick = { mahlzeit = m }, label = { Text(m.text, maxLines = 1) }, leadingIcon = { Bildsymbol(m.bild, groesse = 18.dp) }, shape = CircleShape)
                    }
                }
                OutlinedTextField(
                    value = titel,
                    onValueChange = { neuTitel ->
                        titel = neuTitel.take(120)
                        // Schon mal gekocht? Zutaten von damals vorschlagen
                        if (zutaten.isBlank()) Essen.zutatenVon(alle, titel).takeIf { it.isNotBlank() }?.let { zutaten = it }
                    },
                    label = { Text("Gericht") },
                    placeholder = { Text("z. B. Spaghetti Bolognese", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (titel.isBlank() && lieblinge.isNotEmpty()) {
                    Text("Schon mal gekocht", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        lieblinge.forEach { l ->
                            SuggestionChip(
                                onClick = { titel = l.titel; if (l.zutaten.isNotBlank()) zutaten = l.zutaten },
                                label = { Text(l.titel, maxLines = 1) },
                                icon = { Bildsymbol(Essen.bild(Gericht("", tag, mahlzeit, l.titel)), groesse = 18.dp) },
                                shape = CircleShape,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = zutaten,
                    onValueChange = { zutaten = it.take(1000) },
                    label = { Text("Zutaten (freiwillig)") },
                    placeholder = { Text("z. B. Nudeln, 500 g Hackfleisch, Tomaten") },
                    minLines = 2,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Mit Komma trennen. Ein Tipp auf den Einkaufswagen schreibt sie auf die Einkaufsliste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSpeichern(gericht.copy(titel = titel.trim(), zutaten = zutaten.trim(), mahlzeit = mahlzeit, tag = tag)) },
                enabled = titel.isNotBlank(),
            ) { Text("Speichern") }
        },
        dismissButton = {
            Row {
                if (onLoeschen != null) {
                    TextButton(onClick = onLoeschen, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text("Löschen")
                    }
                }
                TextButton(onClick = onAbbrechen) { Text("Abbrechen") }
            }
        },
    )
}
