package de.gamingdoodz.familienzeit.ui.einkauf

import androidx.compose.foundation.lazy.LazyListScope
import de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund
import de.gamingdoodz.familienzeit.ui.theme.ZweiListen
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.listen.hinspringen
import de.gamingdoodz.familienzeit.ui.listen.gesucht
import androidx.compose.foundation.lazy.rememberLazyListState
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import de.gamingdoodz.familienzeit.daten.Einkaufsvorschlaege
import de.gamingdoodz.familienzeit.daten.Gedaechtnis
import de.gamingdoodz.familienzeit.daten.Gewohnheiten
import de.gamingdoodz.familienzeit.daten.Vorschlag
import java.time.LocalDate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.gamingdoodz.familienzeit.ui.listen.ListenKopf
import de.gamingdoodz.familienzeit.ui.listen.plusInLeiste
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Abteilung
import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Einkauf
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch

/** Gemeinsame Einkaufsliste: eintragen, abhaken, aufräumen. Alle in der Familie sehen dieselbe Liste. */
@Composable
fun EinkaufBildschirm(
    kalender: Kalender,
    darfSchreiben: Boolean,
    onZurueck: (() -> Unit)?,
    darfAbhaken: Boolean = darfSchreiben,
    /** Zutaten aus dem Essensplan vorschlagen (aus, wenn der Essensplan ausgeschaltet ist). */
    essen: Boolean = true,
    /** Aus der Suche: diesen Eintrag zeigen (id), danach [onGezeigt]. */
    zeige: String? = null,
    onGezeigt: () -> Unit = {},
) {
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

    val vorschlaege = remember(kalender.einkauf, kalender.einkaufGedaechtnis, kalender.essen, essen) {
        kalender.einkaufVorschlaege(mitEssen = essen)
    }

    EinkaufInhalt(
        liste = kalender.einkauf,
        personen = kalender.daten.personen,
        vorschlaege = vorschlaege,
        ergaenzen = kalender::einkaufErgaenzen,
        darfSchreiben = darfSchreiben,
        darfAbhaken = darfAbhaken,
        leiste = leiste,
        onZurueck = onZurueck,
        zeige = zeige,
        onGezeigt = onGezeigt,
        onEintragen = { text ->
            versuchen {
                val e = kalender.einkaufEintragen(text)
                haptik.fertig()
                when {
                    e.schonDa.isNotEmpty() && e.neu.isEmpty() && e.wieder.isEmpty() ->
                        melden(namen(e.schonDa) + (if (e.schonDa.size == 1) " steht" else " stehen") + " schon auf der Liste")
                    e.wieder.isNotEmpty() && e.neu.isEmpty() ->
                        melden(namen(e.wieder) + (if (e.wieder.size == 1) " ist" else " sind") + " wieder auf der Liste")
                }
            }
        },
        onAbhaken = { a, an ->
            haptik.schalter(an)
            versuchen { kalender.einkaufAbhaken(a.id, an) }
        },
        onAendern = { a -> versuchen { kalender.einkaufAendern(a) } },
        onLoeschen = { a ->
            haptik.deutlich()
            versuchen {
                kalender.einkaufLoeschen(a.id)
                melden("„${a.titel}“ ist von der Liste") { kalender.einkaufZurueck(listOf(a)) }
            }
        },
        onAufraeumen = {
            haptik.deutlich()
            versuchen {
                val weg = kalender.einkaufAufraeumen()
                if (weg.isNotEmpty()) {
                    melden(if (weg.size == 1) "Eine Sache weggeräumt" else "${weg.size} Sachen weggeräumt") { kalender.einkaufZurueck(weg) }
                }
            }
        },
    )
}

private fun namen(l: List<String>): String = when (l.size) {
    1 -> "„${l[0]}“"
    2 -> "„${l[0]}“ und „${l[1]}“"
    else -> "${l.size} Sachen"
}

/** Der sichtbare Teil, ohne Kalender (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EinkaufInhalt(
    liste: List<Artikel>,
    personen: List<Person>,
    darfSchreiben: Boolean,
    onZurueck: (() -> Unit)?,
    onEintragen: (String) -> Unit,
    onAbhaken: (Artikel, Boolean) -> Unit,
    onAendern: (Artikel) -> Unit,
    onLoeschen: (Artikel) -> Unit,
    onAufraeumen: () -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
    /** Abhaken geht auch mit Kinderschutz. */
    darfAbhaken: Boolean = darfSchreiben,
    /** Kluge Vorschläge; ohne Angabe nur aus der Liste selbst (zuletzt gekauft, Grundvorrat). */
    vorschlaege: Einkaufsvorschlaege? = null,
    /** Ergänzen beim Tippen. */
    ergaenzen: (String) -> List<Vorschlag> = { Gewohnheiten.ergaenzen(Gedaechtnis.LEER, liste, it) },
    /** Aus der Suche: diesen Eintrag zeigen (id), danach [onGezeigt]. */
    zeige: String? = null,
    onGezeigt: () -> Unit = {},
) {
    val gruppen = remember(liste) { Einkauf.nachAbteilung(liste) }
    val erledigt = remember(liste) { Einkauf.erledigte(liste) }
    val offen = gruppen.sumOf { it.second.size }
    val ideen = vorschlaege ?: remember(liste) { Gewohnheiten.vorschlaege(Gedaechtnis.LEER, liste, LocalDate.now()) }
    var bearbeiten by remember { mutableStateOf<Artikel?>(null) }
    // Plus in der Leiste: ins Feld oben springen, Tastatur kommt
    val fokus = remember { FocusRequester() }
    plusInLeiste("Etwas eintragen", aktiv = darfSchreiben) { runCatching { fokus.requestFocus() } }

    Scaffold(
        containerColor = seitenGrund(),
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                ListenKopf(
                    when {
                        offen == 0 && erledigt.isEmpty() -> "Noch nichts drauf"
                        offen == 0 -> "Alles im Wagen"
                        offen == 1 -> "1 Sache fehlt"
                        else -> "$offen Sachen fehlen"
                    },
                    "Einkaufsliste",
                    onZurueck,
                )
                if (darfSchreiben) Eingabe(onEintragen, ergaenzen, fokus)
            }
        },
    ) { innen ->
        Box(Modifier.padding(innen).imePadding().fillMaxSize()) {
            val rollen = rememberLazyListState()
            val rechts = rememberLazyListState()
            // Foldable und Tablet quer: links, was fehlt, rechts Vorschläge und was schon im Wagen ist
            val zwei = doppelt() && offen > 0 && ((darfSchreiben && !ideen.leer) || erledigt.isNotEmpty())
            val hell = hinspringen(zeige, onGezeigt) { id ->
                // Gleiche Reihenfolge wie unten in den Listen
                val ideenPlatz = if (darfSchreiben && !ideen.leer) listOf("vorschlaege") else emptyList()
                val offene = gruppen.flatMap { (abteilung, sachen) -> listOf("a_${abteilung.schluessel}") + sachen.map { it.id } }
                val fertige = listOf("erledigt") + erledigt.map { it.id }
                when {
                    !zwei -> rollen to (ideenPlatz + (if (offen == 0 && liste.isNotEmpty()) listOf("geschafft") else emptyList()) + offene + fertige).indexOf(id)
                    id in offene -> rollen to offene.indexOf(id)
                    else -> rechts to (ideenPlatz + fertige).indexOf(id)
                }
            }
            val vorschlaegeTeil: LazyListScope.() -> Unit = {
                if (darfSchreiben && !ideen.leer) {
                    item(key = "vorschlaege") {
                        VorschlaegeKarte(ideen, onEintragen, kompakt = offen > 0 && !zwei, modifier = Modifier.animateItem())
                    }
                }
            }
            val offenTeil: LazyListScope.() -> Unit = {
                if (offen == 0 && liste.isNotEmpty()) {
                    item(key = "geschafft") { Geschafft(Modifier.animateItem()) }
                }
                gruppen.forEach { (abteilung, sachen) ->
                    item(key = "a_${abteilung.schluessel}") { AbteilungKopf(abteilung, sachen.size, Modifier.animateItem()) }
                    items(sachen, key = { it.id }) { a ->
                        Zeile(a, personen, darfSchreiben, darfAbhaken, onAbhaken, onBearbeiten = { bearbeiten = a }, modifier = Modifier.animateItem().gesucht(a.id == hell, MaterialTheme.shapes.large))
                    }
                }
            }
            val erledigtTeil: LazyListScope.() -> Unit = {
                if (erledigt.isNotEmpty()) {
                    item(key = "erledigt") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.animateItem().fillMaxWidth().padding(start = 4.dp, top = 18.dp),
                        ) {
                            Bildsymbol("✅", groesse = 22.dp, farbe = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Im Wagen · ${erledigt.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).semantics { heading() },
                            )
                            if (darfSchreiben) {
                                TextButton(onClick = onAufraeumen) { KnopfText("Aufräumen") }
                            }
                        }
                    }
                    items(erledigt, key = { it.id }) { a ->
                        Zeile(a, personen, darfSchreiben, darfAbhaken, onAbhaken, onBearbeiten = { bearbeiten = a }, modifier = Modifier.animateItem().gesucht(a.id == hell, MaterialTheme.shapes.large))
                    }
                }
            }
            val raender = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf)
            if (zwei) {
                ZweiListen(rollen, rechts, raender, 8.dp, links = offenTeil, rechts = { vorschlaegeTeil(); erledigtTeil() })
            } else {
                LazyColumn(
                    state = rollen,
                    contentPadding = raender,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (liste.isEmpty()) {
                        item(key = "leer") { Leer(darfSchreiben, Modifier.animateItem()) }
                    }
                    vorschlaegeTeil()
                    offenTeil()
                    erledigtTeil()
                }
            }
        }
    }

    bearbeiten?.let { a ->
        Bearbeiten(
            artikel = a,
            onSpeichern = { onAendern(it); bearbeiten = null },
            onLoeschen = { onLoeschen(a); bearbeiten = null },
            onAbbrechen = { bearbeiten = null },
        )
    }
}

/** Großes Feld oben: tippen, Enter oder Plus. Mehrere Sachen mit Komma. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Eingabe(
    onEintragen: (String) -> Unit,
    ergaenzen: (String) -> List<Vorschlag>,
    fokus: FocusRequester = remember { FocusRequester() },
) {
    var text by remember { mutableStateOf("") }
    val schema = MaterialTheme.colorScheme
    val haptik = rememberHaptik()
    val passend = remember(text, ergaenzen) { if (text.isBlank()) emptyList() else ergaenzen(text) }
    fun los() {
        if (text.isNotBlank()) onEintragen(text)
        text = ""
    }
    Column {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
        TextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            placeholder = { Text("Was fehlt? z. B. 2 l Milch, Brot", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            textStyle = MaterialTheme.typography.titleMedium,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = kartenFarbe(),
                unfocusedContainerColor = kartenFarbe(),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { los() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(fokus)
                .heightIn(min = 56.dp)
                .weicherSchatten(CircleShape, 4.dp)
                .semantics { contentDescription = "Was fehlt?" },
        )
        Spacer(Modifier.width(10.dp))
        FilledIconButton(
            onClick = { los() },
            enabled = text.isNotBlank(),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = schema.primary, contentColor = schema.onPrimary),
            modifier = Modifier.size(56.dp),
        ) {
            Icon(Symbole.PlusRund, contentDescription = "Eintragen", modifier = Modifier.size(28.dp))
        }
    }
    // Beim Tippen: passende Sachen aus den eigenen Einkäufen, ein Tipp trägt sie ein
    AnimatedVisibility(visible = passend.isNotEmpty(), enter = fadeIn(Bewegung.weich()) + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
        ) {
            passend.forEach { v ->
                VorschlagKnopf(v, mitGrund = false, onClick = {
                    haptik.tippen()
                    onEintragen(Gewohnheiten.mitVorschlag(text, v))
                    text = ""
                })
            }
        }
    }
    }
}

/**
 * Karte über der Liste: was bald wieder fällig ist, Zutaten aus dem Essensplan, oft Gekauftes.
 * Alles nur aus den eigenen Einkäufen gelernt, auf dem Handy.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VorschlaegeKarte(ideen: Einkaufsvorschlaege, onEintragen: (String) -> Unit, kompakt: Boolean, modifier: Modifier = Modifier) {
    // Steht schon etwas auf der Liste, bleibt die Karte klein (höchstens 8 Vorschläge), damit die Liste sichtbar bleibt
    val faellig = ideen.faellig.take(if (kompakt) 4 else 6)
    val essen = ideen.essen.take(if (kompakt) 4 else 6)
    val oft = ideen.oft.take(if (kompakt) (8 - faellig.size - essen.size).coerceAtLeast(0) else 6)
    val gerichte = essen.map { it.grund.removePrefix("für ").trim() }.filter { it.isNotBlank() }.distinct()
    val form = MaterialTheme.shapes.large
    val haptik = rememberHaptik()
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, 3.dp)
            .background(kartenFarbe(), form)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
    ) {
        @Composable
        fun Gruppe(titel: String, liste: List<Vorschlag>, mitGrund: Boolean, unter: String = "", alle: (() -> Unit)? = null) {
            if (liste.isEmpty()) return
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp)) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                    Text(
                        titel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (unter.isNotBlank()) {
                        Text(
                            unter,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (alle != null) {
                    TextButton(onClick = alle, modifier = Modifier.heightIn(min = 48.dp)) {
                        KnopfText("Alle eintragen", maxLines = 1)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                liste.forEach { v -> VorschlagKnopf(v, mitGrund, onClick = { haptik.tippen(); onEintragen(v.eingabe) }) }
            }
        }
        Gruppe("Bald wieder fällig", faellig, mitGrund = true)
        // Gerichte stehen einmal unter der Überschrift statt an jeder Zutat
        Gruppe(
            "Für den Essensplan", essen, mitGrund = false, unter = gerichte.joinToString(", "),
            alle = if (ideen.essen.size > 1) {
                { haptik.fertig(); onEintragen(ideen.essen.joinToString(", ") { it.eingabe }) }
            } else null,
        )
        Gruppe(if (faellig.isEmpty() && essen.isEmpty()) "Schnell dazu" else "Oft gekauft", oft, mitGrund = false)
    }
}

/** Runde Pille mit Plus: Name fett, darunter klein der Grund („jede Woche“, „für Lasagne“). */
@Composable
private fun VorschlagKnopf(v: Vorschlag, mitGrund: Boolean, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val grund = v.grund.takeIf { mitGrund && it.isNotBlank() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(max = 260.dp)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(schema.secondaryContainer.copy(alpha = 0.7f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(v.titel, v.menge.ifBlank { null }, grund).joinToString(", ") + ", eintragen"
            }
            .padding(start = 10.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(Modifier.size(26.dp).background(schema.primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    v.titel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = schema.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (v.menge.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(v.menge, style = MaterialTheme.typography.labelMedium, color = schema.onSecondaryContainer.copy(alpha = 0.75f), maxLines = 1)
                }
            }
            if (grund != null) {
                Text(grund, style = MaterialTheme.typography.labelSmall, color = schema.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AbteilungKopf(a: Abteilung, anzahl: Int, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp)) {
        Bildsymbol(a.zeichen, groesse = 22.dp, farbe = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(10.dp))
        Text(
            a.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.width(8.dp))
        Text("$anzahl", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Eine Sache: großer runder Haken zum Antippen, Name fett, Menge als kleine Pille, wer es eingetragen hat. */
@Composable
private fun Zeile(
    a: Artikel,
    personen: List<Person>,
    darfSchreiben: Boolean,
    darfAbhaken: Boolean,
    onAbhaken: (Artikel, Boolean) -> Unit,
    onBearbeiten: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    val von = remember(a.von, personen) { a.von?.let { v -> personen.firstOrNull { it.nutzer == v } } }
    val kreis by animateColorAsState(if (a.erledigt) schema.primary else Color.Transparent, Bewegung.weich(), label = "Haken")
    val groesse by animateFloatAsState(if (a.erledigt) 1f else 0.4f, Bewegung.weich(), label = "Haken")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, if (a.erledigt) 0.dp else 3.dp)
            .background(if (a.erledigt) kartenFarbe().copy(alpha = 0.55f) else kartenFarbe(), form)
            .heightIn(min = 60.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .toggleable(value = a.erledigt, enabled = darfAbhaken, role = Role.Checkbox) { onAbhaken(a, it) }
                .semantics(mergeDescendants = true) {
                    contentDescription = buildList {
                        add(a.titel)
                        if (a.menge.isNotBlank()) add(a.menge)
                        von?.let { add("von ${it.name}") }
                    }.joinToString(", ")
                }
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .background(kreis, CircleShape)
                    .border(2.dp, if (a.erledigt) schema.primary else schema.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (a.erledigt) {
                    Icon(Symbole.Haken, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(20.dp).scale(groesse))
                }
            }
            Spacer(Modifier.width(14.dp))
            Text(
                a.titel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (a.erledigt) FontWeight.Normal else FontWeight.Bold),
                textDecoration = if (a.erledigt) TextDecoration.LineThrough else null,
                color = if (a.erledigt) schema.onSurfaceVariant else schema.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (a.menge.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    a.menge,
                    style = MaterialTheme.typography.labelLarge,
                    color = schema.onSecondaryContainer,
                    maxLines = 1,
                    modifier = Modifier
                        .alpha(if (a.erledigt) 0.6f else 1f)
                        .background(schema.secondaryContainer, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.weight(0.001f))
            if (von != null && !a.erledigt) {
                Spacer(Modifier.width(8.dp))
                PersonBild(von, groesse = 28.dp)
            }
        }
        if (darfSchreiben) {
            IconButton(onClick = onBearbeiten) {
                Icon(Symbole.Stift, contentDescription = "${a.titel} ändern", tint = schema.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
private fun Geschafft(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), MaterialTheme.shapes.large)
            .padding(20.dp),
    ) {
        Bildsymbol("🎉", groesse = 48.dp, farbe = MaterialTheme.colorScheme.tertiary)
        Text("Alles im Wagen!", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Leer(darfSchreiben: Boolean, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Bildsymbol("🛒", groesse = 64.dp, farbe = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(12.dp))
        Text("Die Liste ist leer", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Text(
            if (darfSchreiben) {
                "Schreib oben, was fehlt, oder tipp einen Vorschlag an. Alle in der Familie sehen es sofort."
            } else {
                "Hier steht, was die Familie einkaufen will."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Name, Menge und Abteilung ändern oder die Sache löschen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Bearbeiten(artikel: Artikel, onSpeichern: (Artikel) -> Unit, onLoeschen: () -> Unit, onAbbrechen: () -> Unit) {
    var titel by remember { mutableStateOf(artikel.titel) }
    var menge by remember { mutableStateOf(artikel.menge) }
    var abteilung by remember { mutableStateOf(artikel.abteilung) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = titel,
                    onValueChange = { titel = it.take(120) },
                    label = { Text("Was") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = menge,
                    onValueChange = { menge = it.take(40) },
                    label = { Text("Wie viel (freiwillig)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Wo im Laden", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Einkauf.ABTEILUNGEN.forEach { ab ->
                        FilterChip(
                            selected = ab.schluessel == abteilung,
                            onClick = { abteilung = ab.schluessel },
                            label = { KnopfText(ab.name, maxLines = 1) },
                            leadingIcon = { Bildsymbol(ab.zeichen, groesse = 18.dp) },
                            shape = CircleShape,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSpeichern(artikel.copy(titel = titel.trim(), menge = menge.trim(), abteilung = abteilung)) },
                enabled = titel.isNotBlank(),
            ) { KnopfText("Speichern") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onLoeschen, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    KnopfText("Löschen")
                }
                TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") }
            }
        },
    )
}
