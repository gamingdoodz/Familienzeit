package de.gamingdoodz.familienzeit.ui.einkauf

import de.gamingdoodz.familienzeit.ui.listen.oeffnen
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import de.gamingdoodz.familienzeit.ui.versteck.Spass
import de.gamingdoodz.familienzeit.ui.theme.AbhakKreis
import androidx.compose.foundation.lazy.LazyListScope
import de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund
import de.gamingdoodz.familienzeit.ui.theme.ZweiListen
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.niedrig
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import de.gamingdoodz.familienzeit.ui.hilfe.Seitentipp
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
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay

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

    BildschirmBleibtAn(kalender.einkauf)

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
        offline = de.gamingdoodz.familienzeit.ui.kalender.offlineText(kalender),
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
            // Der ganze Einkauf ist geschafft: kurz feiern (nicht schon bei ein, zwei Sachen)
            val alles = an && kalender.einkauf.size >= FEIERN_AB && kalender.einkauf.all { it.erledigt || it.id == a.id }
            versuchen {
                kalender.einkaufAbhaken(a.id, an)
                if (alles) Versteck.zeigen(Spass.KONFETTI)
            }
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

private const val FEIERN_AB = 4

/** So lange bleibt der Bildschirm nach der letzten Änderung an der Liste an, danach gilt wieder die Einstellung des Handys. */
private const val AN_BLEIBEN_MS = 10 * 60_000L

/** Im Laden soll das Handy nicht ständig ausgehen: Bildschirm bleibt an, solange noch etwas fehlt. */
@Composable
private fun BildschirmBleibtAn(liste: List<Artikel>) {
    val view = LocalView.current
    LaunchedEffect(view, liste) {
        try {
            view.keepScreenOn = liste.any { !it.erledigt }
            delay(AN_BLEIBEN_MS)
        } finally {
            view.keepScreenOn = false
        }
    }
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
    /** Hinweis, solange die Verbindung fehlt. */
    offline: String? = null,
) {
    val gruppen = remember(liste) { Einkauf.nachAbteilung(liste) }
    val erledigt = remember(liste) { Einkauf.erledigte(liste) }
    val offen = gruppen.sumOf { it.second.size }
    val ideen = vorschlaege ?: remember(liste) { Gewohnheiten.vorschlaege(Gedaechtnis.LEER, liste, LocalDate.now()) }
    var bearbeiten by remember { mutableStateOf<Artikel?>(null) }
    var ideenOffen by rememberSaveable { mutableStateOf(false) }
    val mitIdeen = darfSchreiben && !ideen.leer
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
                    offline,
                    Seitentipp.EINKAUF.takeIf { offen > 0 && darfSchreiben },
                )
                if (darfSchreiben) Eingabe(onEintragen, ergaenzen, fokus)
            }
        },
    ) { innen ->
        Box(Modifier.padding(innen).imePadding().fillMaxSize()) {
            val rollen = rememberLazyListState()
            val rechts = rememberLazyListState()
            // Foldable und Tablet quer: links, was fehlt, rechts Vorschläge und was schon im Wagen ist
            val zwei = doppelt() && offen > 0 && (mitIdeen || erledigt.isNotEmpty())
            val hell = hinspringen(zeige, onGezeigt) { id ->
                // Gleiche Reihenfolge wie unten in den Listen, eine Karte je Abteilung
                val karte = gruppen.indexOfFirst { (_, sachen) -> sachen.any { it.id == id } }
                val davor = (if (mitIdeen) 1 else 0) + (if (offen == 0) 1 else 0)
                val fertig = erledigt.any { it.id == id }
                when {
                    karte >= 0 -> rollen to karte + (if (zwei) 0 else davor)
                    !fertig -> rollen to -1
                    zwei -> rechts to (if (mitIdeen) 1 else 0)
                    else -> rollen to davor + gruppen.size
                }
            }
            val zeile: @Composable (Artikel) -> Unit = { a ->
                Zeile(a, darfSchreiben, darfAbhaken, onAbhaken, onBearbeiten = { bearbeiten = a }, modifier = Modifier.gesucht(a.id == hell, MaterialTheme.shapes.medium, seitlich = 10.dp))
            }
            val offenTeil: LazyListScope.() -> Unit = {
                if (offen == 0 && liste.isNotEmpty()) {
                    item(key = "geschafft") { Geschafft(Modifier.animateItem()) }
                }
                items(gruppen, key = { "a_${it.first.schluessel}" }) { (abteilung, sachen) ->
                    Karte(Modifier.animateItem()) {
                        KartenKopf(abteilung.name, abteilung.zeichen)
                        sachen.forEachIndexed { i, a -> key(a.id) { if (i > 0) Linie(); zeile(a) } }
                    }
                }
            }
            val erledigtTeil: LazyListScope.() -> Unit = {
                if (erledigt.isNotEmpty()) {
                    item(key = "erledigt") {
                        Karte(Modifier.animateItem()) {
                            KartenKopf("Im Wagen · ${erledigt.size}", "✅") {
                                if (darfSchreiben) TextButton(onClick = onAufraeumen) { KnopfText("Aufräumen") }
                            }
                            erledigt.forEachIndexed { i, a -> key(a.id) { if (i > 0) Linie(); zeile(a) } }
                        }
                    }
                }
            }
            val raender = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf)
            if (zwei) {
                // Platz genug: Vorschläge stehen rechts neben der Liste statt hinter dem Knopf
                ZweiListen(
                    rollen, rechts, raender, 12.dp, links = offenTeil,
                    rechts = {
                        if (mitIdeen) item(key = "vorschlaege") { Karte(Modifier.animateItem()) { VorschlagListe(ideen, onEintragen) } }
                        erledigtTeil()
                    },
                )
            } else {
                LazyColumn(
                    state = rollen,
                    contentPadding = raender,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (liste.isEmpty()) {
                        item(key = "leer") { Leer(darfSchreiben, onVorschlaege = if (mitIdeen) ({ ideenOffen = true }) else null, Modifier.animateItem()) }
                    } else if (mitIdeen) {
                        item(key = "vorschlaege") {
                            TextButton(onClick = { ideenOffen = true }, modifier = Modifier.animateItem()) {
                                Icon(Symbole.Idee, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(8.dp))
                                KnopfText("Vorschläge", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    offenTeil()
                    erledigtTeil()
                }
            }
        }
    }

    if (ideenOffen) {
        if (mitIdeen) VorschlaegeBlatt(ideen, onEintragen, onSchliessen = { ideenOffen = false })
        else LaunchedEffect(Unit) { ideenOffen = false }
    }

    bearbeiten?.let { a ->
        Bearbeiten(
            artikel = a,
            von = a.von?.let { v -> personen.firstOrNull { it.nutzer == v } },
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
    var text by rememberSaveable { mutableStateOf("") }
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
            placeholder = { Text("Was fehlt? z. B. 2 l Milch", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            textStyle = MaterialTheme.typography.titleMedium,
            trailingIcon = {
                // Kräftig erst beim Schreiben, sonst stünden zwei rote Plus auf der Seite (Kev 31.12.). Immer deckend
                val schreibt = text.isNotBlank()
                FilledIconButton(
                    onClick = { if (text.isBlank()) runCatching { fokus.requestFocus() } else los() },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (schreibt) schema.primary else schema.secondaryContainer,
                        contentColor = if (schreibt) schema.onPrimary else schema.onSecondaryContainer,
                    ),
                    modifier = Modifier.padding(end = 4.dp).size(48.dp),
                ) {
                    Icon(Symbole.PlusRund, contentDescription = "Eintragen", modifier = Modifier.size(26.dp))
                }
            },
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
    }
    // Beim Tippen: passende Sachen aus den eigenen Einkäufen, ein Tipp trägt sie ein
    AnimatedVisibility(visible = passend.isNotEmpty(), enter = fadeIn(Bewegung.weich()) + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
        ) {
            passend.forEach { v ->
                VorschlagKnopf(v, onClick = {
                    haptik.tippen()
                    onEintragen(Gewohnheiten.mitVorschlag(text, v))
                    text = ""
                })
            }
        }
    }
    }
}

/** Vorschläge, erst auf Wunsch: das Blatt bleibt offen, damit man mehrere Sachen nacheinander eintragen kann. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VorschlaegeBlatt(ideen: Einkaufsvorschlaege, onEintragen: (String) -> Unit, onSchliessen: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onSchliessen, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Vorschläge", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = onSchliessen) { KnopfText("Fertig") }
            }
            VorschlagListe(ideen, onEintragen)
        }
    }
}

/**
 * Was bald wieder fällig ist, Zutaten aus dem Essensplan, oft Gekauftes: eine Zeile je Sache.
 * Alles nur aus den eigenen Einkäufen gelernt, auf dem Handy.
 */
@Composable
internal fun VorschlagListe(ideen: Einkaufsvorschlaege, onEintragen: (String) -> Unit) {
    val haptik = rememberHaptik()
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        @Composable
        fun Gruppe(titel: String, liste: List<Vorschlag>, mitGrund: Boolean, alle: (() -> Unit)? = null) {
            if (liste.isEmpty()) return
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
                Text(
                    titel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (alle != null) TextButton(onClick = alle) { KnopfText("Alle eintragen") }
            }
            liste.forEachIndexed { i, v ->
                if (i > 0) Linie()
                VorschlagZeile(v, mitGrund, onClick = { haptik.tippen(); onEintragen(v.eingabe) })
            }
        }
        Gruppe("Bald wieder fällig", ideen.faellig.take(6), mitGrund = true)
        Gruppe(
            "Für den Essensplan", ideen.essen, mitGrund = true,
            alle = if (ideen.essen.size > 1) {
                { haptik.fertig(); onEintragen(ideen.essen.joinToString(", ") { it.eingabe }) }
            } else null,
        )
        Gruppe("Oft gekauft", ideen.oft.take(6), mitGrund = false)
    }
}

/** Eine vorgeschlagene Sache: Name, darunter klein der Grund, rechts Menge und Plus. Die ganze Zeile trägt ein. */
@Composable
private fun VorschlagZeile(v: Vorschlag, mitGrund: Boolean, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val grund = v.grund.takeIf { mitGrund && it.isNotBlank() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(v.titel, v.menge.ifBlank { null }, grund).joinToString(", ") + ", eintragen"
            }
            .padding(vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(v.titel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (grund != null) Text(grund, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Menge(v.menge)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(34.dp).background(schema.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onSecondaryContainer, modifier = Modifier.size(18.dp))
        }
    }
}

/** Runde Pille mit Plus, erscheint beim Tippen unter dem Feld. */
@Composable
private fun VorschlagKnopf(v: Vorschlag, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(max = 260.dp)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(schema.secondaryContainer.copy(alpha = 0.7f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(v.titel, v.menge.ifBlank { null }).joinToString(", ") + ", eintragen"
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
        }
    }
}

/** Eine ruhige Karte für alles, was zusammengehört. */
@Composable
private fun Karte(modifier: Modifier = Modifier, inhalt: @Composable ColumnScope.() -> Unit) {
    val form = MaterialTheme.shapes.large
    Column(
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, 3.dp)
            .background(kartenFarbe(), form)
            // Vor dem Innenabstand: schneidet beim Wachsen ab, der Rahmen nach der Suche steht aber etwas über
            .animateContentSize()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        content = inhalt,
    )
}

/** Kleine Überschrift in der Karte: Abteilung oder „Im Wagen“, rechts auf Wunsch ein Knopf. */
@Composable
private fun KartenKopf(titel: String, zeichen: String, knopf: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp)) {
        Bildsymbol(zeichen, groesse = 20.dp, farbe = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(8.dp))
        Text(
            titel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        knopf()
    }
}

@Composable
private fun Linie() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

@Composable
private fun Menge(menge: String, modifier: Modifier = Modifier) {
    if (menge.isBlank()) return
    Text(
        menge,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.End,
        modifier = modifier.padding(start = 12.dp).widthIn(max = 110.dp),
    )
}

/**
 * Eine Sache: links der Kreis zum Abhaken, daneben Name, Notiz und Menge. Antippen des Namens öffnet das Ändern.
 * Wer nur abhaken darf, kann dafür die ganze Zeile antippen.
 */
@Composable
private fun Zeile(
    a: Artikel,
    darfSchreiben: Boolean,
    darfAbhaken: Boolean,
    onAbhaken: (Artikel, Boolean) -> Unit,
    onBearbeiten: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schema = MaterialTheme.colorScheme
    val name = listOf(a.titel, a.menge, a.notiz).filter { it.isNotBlank() }.joinToString(", ")
    val abhaken = Modifier.toggleable(value = a.erledigt, enabled = darfAbhaken, role = Role.Checkbox) { onAbhaken(a, it) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 52.dp)
            .then(if (darfSchreiben) Modifier else abhaken.semantics(mergeDescendants = true) { contentDescription = name }),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxHeight()
                .width(52.dp)
                .then(if (darfSchreiben) abhaken.semantics { contentDescription = "${a.titel} abhaken" } else Modifier),
        ) { AbhakKreis(a.erledigt, 28.dp) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (darfSchreiben) {
                        Modifier
                            .oeffnen(onBearbeiten, "Bearbeiten", onBearbeiten)
                            .semantics(mergeDescendants = true) { contentDescription = name }
                    } else Modifier,
                )
                .padding(vertical = 8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    a.titel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (a.erledigt) FontWeight.Normal else FontWeight.Bold),
                    textDecoration = if (a.erledigt) TextDecoration.LineThrough else null,
                    color = if (a.erledigt) schema.onSurfaceVariant else schema.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (a.notiz.isNotBlank()) {
                    Text(a.notiz, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Menge(a.menge)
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
private fun Leer(darfSchreiben: Boolean, onVorschlaege: (() -> Unit)?, modifier: Modifier = Modifier) {
    val grund = MaterialTheme.colorScheme.background
    val flach = niedrig() // Handy quer: der Knopf soll ohne Scrollen zu sehen sein
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            // Hintergrundbilder (Feuerwerk, Schnee) treten hinter dem Text zurück
            .drawBehind { drawRect(Brush.radialGradient(0f to grund, 0.7f to grund.copy(alpha = 0.92f), 1f to grund.copy(alpha = 0f), radius = size.maxDimension * 0.62f)) }
            .padding(horizontal = 24.dp, vertical = if (flach) 0.dp else 48.dp),
    ) {
        Bildsymbol("🛒", groesse = if (flach) 36.dp else 64.dp, farbe = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(if (flach) 4.dp else 12.dp))
        Text("Die Liste ist leer", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Text(
            if (darfSchreiben) {
                "Schreib oben, was fehlt."
            } else {
                "Hier steht, was die Familie einkaufen will."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onVorschlaege != null) {
            Spacer(Modifier.size(if (flach) 8.dp else 24.dp))
            Button(onClick = onVorschlaege, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Symbole.Idee, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                KnopfText("Vorschläge ansehen", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Name, Menge, Notiz und Abteilung ändern oder die Sache löschen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Bearbeiten(artikel: Artikel, von: Person?, onSpeichern: (Artikel) -> Unit, onLoeschen: () -> Unit, onAbbrechen: () -> Unit) {
    var titel by remember { mutableStateOf(artikel.titel) }
    var menge by remember { mutableStateOf(artikel.menge) }
    var notiz by remember { mutableStateOf(artikel.notiz) }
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
                OutlinedTextField(
                    value = notiz,
                    onValueChange = { notiz = it.take(Einkauf.MAX_NOTIZ) },
                    label = { Text("Notiz (freiwillig)") },
                    placeholder = { Text("z. B. die blaue Packung") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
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
                if (von != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PersonBild(von, groesse = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Eingetragen von ${von.name}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSpeichern(artikel.copy(titel = titel.trim(), menge = menge.trim(), notiz = notiz.trim(), abteilung = abteilung)) },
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
