package de.gamingdoodz.familienzeit.ui.suche

import de.gamingdoodz.familienzeit.ui.theme.paarweise
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.daten.namenListe
import de.gamingdoodz.familienzeit.daten.FundArt
import de.gamingdoodz.familienzeit.daten.Listendaten
import de.gamingdoodz.familienzeit.daten.Listensuche
import de.gamingdoodz.familienzeit.daten.ListenTreffer
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Fundstelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Markiert
import de.gamingdoodz.familienzeit.daten.Suche
import de.gamingdoodz.familienzeit.daten.Suchergebnis
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Treffer
import de.gamingdoodz.familienzeit.ui.kalender.FarbStreifen
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.kalender.PersonenStapel
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetails
import de.gamingdoodz.familienzeit.ui.kalender.VORBEI_ALPHA
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.farbenVon
import de.gamingdoodz.familienzeit.ui.kalender.tagName
import de.gamingdoodz.familienzeit.ui.kalender.terminBeschreibung
import de.gamingdoodz.familienzeit.ui.kalender.zeitText
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val monatKurz = DateTimeFormatter.ofPattern("MMM", Zeitraum.DEUTSCH)

/** Was gesucht wird. Liegt in der Navigation, damit es nach dem Bearbeiten eines Treffers noch da ist. */
data class Suchfrage(val text: String = "", val personen: Set<String> = emptySet()) {
    val leer: Boolean get() = text.isBlank() && personen.isEmpty()
}

/** Suche nach Terminen, Aufgaben, Gerichten und Einkäufen: tippen, sofort Treffer (auch offline). */
@Composable
fun SucheBildschirm(
    kalender: Kalender,
    darfSchreiben: Boolean,
    frage: Suchfrage,
    onFrage: (Suchfrage) -> Unit,
    onZurueck: () -> Unit,
    onBearbeiten: (Auftrag) -> Unit,
    /** Eingeschaltete Listen, die mit durchsucht werden. */
    arten: Set<FundArt> = emptySet(),
    /** Bereich, aus dem die Suche geöffnet wurde: seine Treffer stehen oben. */
    zuerst: FundArt? = null,
    /** Treffer in einer Liste angetippt: dorthin springen. */
    onListe: (ListenTreffer) -> Unit = {},
    /** Funktionen der App, die zur Frage passen, und was beim Antippen passiert. */
    funktionen: (String) -> List<Kachel> = { emptyList() },
    onFunktion: (Kachel) -> Unit = {},
) {
    val context = LocalContext.current
    val verlauf = remember { Suchverlauf(context) }
    var offen by remember { mutableStateOf<Termin?>(null) }
    val daten = kalender.daten
    SucheInhalt(
        daten = daten,
        listen = Listendaten(kalender.aufgaben, kalender.haken, kalender.essen, kalender.einkauf, arten),
        zuerst = zuerst,
        funktionen = funktionen,
        onFunktion = { k ->
            verlauf.merken(frage.text)
            onFunktion(k)
        },
        onListe = { t ->
            verlauf.merken(frage.text)
            onListe(t)
        },
        frage = frage,
        onFrage = { neu ->
            // Manche Wörter können mehr als suchen (nur beim Eintippen, nicht beim Zurückkommen)
            if (neu.text.trim() != frage.text.trim()) Versteck.zumWort(neu.text)?.let(Versteck::zeigen)
            onFrage(neu)
        },
        verlauf = verlauf.liste,
        onVerlaufLeeren = { verlauf.leeren() },
        onZurueck = onZurueck,
        onSuchen = { verlauf.merken(it) },
        onTreffer = { t ->
            verlauf.merken(frage.text)
            offen = t
        },
    )
    offen?.let { termin ->
        TerminDetails(
            termin,
            daten,
            onSchliessen = { offen = null },
            onBearbeiten = if (darfSchreiben && !daten.beispiel) {
                { a ->
                    offen = null
                    onBearbeiten(a)
                }
            } else {
                null
            },
        )
    }
}

/** Der sichtbare Teil, ohne Kalender (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SucheInhalt(
    daten: Kalenderdaten,
    frage: Suchfrage,
    onFrage: (Suchfrage) -> Unit,
    verlauf: List<String>,
    onVerlaufLeeren: () -> Unit,
    onZurueck: () -> Unit,
    onSuchen: (String) -> Unit,
    onTreffer: (Termin) -> Unit,
    heute: LocalDate = remember { LocalDate.now() },
    tastaturZeigen: Boolean = true,
    /** Für die Bilder: sofort rechnen statt im Hintergrund. */
    imHintergrund: Boolean = true,
    listen: Listendaten = Listendaten(arten = emptySet()),
    zuerst: FundArt? = null,
    onListe: (ListenTreffer) -> Unit = {},
    /** Funktionen der App, die zur Frage passen, und was beim Antippen passiert. */
    funktionen: (String) -> List<Kachel> = { emptyList() },
    onFunktion: (Kachel) -> Unit = {},
) {
    val fokus = remember { FocusRequester() }
    val tastatur = LocalSoftwareKeyboardController.current
    val fokusManager = LocalFocusManager.current
    if (tastaturZeigen) LaunchedEffect(Unit) { runCatching { fokus.requestFocus() } }

    // Rechnen im Hintergrund, kurz nach dem letzten Tippen, damit das Tippen immer flüssig bleibt.
    val ergebnis by produceState<Funde?>(null, daten, listen, frage, heute) {
        fun suchen() = Funde(
            Suche.suchen(daten, frage.text, frage.personen, heute),
            Listensuche.suchen(listen, daten.personen, frage.text, frage.personen, heute),
            // Wer nach Personen filtert, sucht Einträge
            if (frage.personen.isEmpty()) funktionen(frage.text).take(HOECHSTENS_FUNKTIONEN) else emptyList(),
        )
        if (frage.leer) {
            value = null
            return@produceState
        }
        if (!imHintergrund) {
            value = suchen()
            return@produceState
        }
        if (value != null) delay(120)
        value = withContext(Dispatchers.Default) { suchen() }
    }

    Scaffold(
        topBar = {
            Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
                Suchfeld(
                    text = frage.text,
                    onText = { onFrage(frage.copy(text = it)) },
                    onZurueck = onZurueck,
                    onSuchen = {
                        onSuchen(frage.text)
                        tastatur?.hide()
                        fokusManager.clearFocus()
                    },
                    modifier = Modifier.focusRequester(fokus),
                )
                if (daten.personen.isNotEmpty()) {
                    PersonenFilter(daten, frage.personen) { onFrage(frage.copy(personen = it)) }
                }
            }
        },
    ) { innen ->
        val zustand = when {
            frage.leer -> 0
            ergebnis == null -> -1
            ergebnis!!.leer -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = zustand,
            transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
            modifier = Modifier.padding(innen).imePadding().fillMaxSize(),
            label = "Suche",
        ) { z ->
            when (z) {
                0 -> Anfang(verlauf, listen.arten, onVerlauf = { onFrage(frage.copy(text = it)) }, onVerlaufLeeren = onVerlaufLeeren)
                1 -> NichtsGefunden(frage, daten, onPersonenWeg = { onFrage(frage.copy(personen = emptySet())) })
                2 -> ergebnis?.let { Ergebnisse(it, daten, heute, zuerst, onTreffer, onListe, onFunktion) }
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun Suchfeld(text: String, onText: (String) -> Unit, onZurueck: () -> Unit, onSuchen: () -> Unit, modifier: Modifier = Modifier) {
    val schema = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 16.dp)) {
        IconButton(onClick = onZurueck) {
            Icon(Symbole.Zurueck, contentDescription = "Zurück")
        }
        TextField(
            value = text,
            onValueChange = onText,
            singleLine = true,
            placeholder = { Text("Suchen", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
            trailingIcon = {
                AnimatedVisibility(
                    visible = text.isNotEmpty(),
                    enter = fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich()),
                    exit = fadeOut(Bewegung.weich()) + scaleOut(Bewegung.weich()),
                ) {
                    IconButton(onClick = { onText("") }) {
                        Icon(Symbole.Schliessen, contentDescription = "Suche leeren")
                    }
                }
            },
            textStyle = MaterialTheme.typography.titleMedium,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = schema.surfaceContainerHigh,
                unfocusedContainerColor = schema.surfaceContainerHigh,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSuchen() }),
            modifier = modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .semantics { contentDescription = "Suchfeld" },
        )
    }
}

/** Personen zum Eingrenzen, mit Bild. Mehrere gehen: dann reicht eine davon. */
@Composable
private fun PersonenFilter(daten: Kalenderdaten, gewaehlt: Set<String>, onGewaehlt: (Set<String>) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(daten.personen, key = { it.id }) { p ->
            val an = p.id in gewaehlt
            FilterChip(
                selected = an,
                onClick = { onGewaehlt(if (an) gewaehlt - p.id else gewaehlt + p.id) },
                label = { KnopfText(p.name, style = MaterialTheme.typography.labelLarge) },
                leadingIcon = { PersonBild(p, groesse = 26.dp) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = farbenVon(listOf(p)).first().copy(alpha = 0.28f)
                        .compositeOver(MaterialTheme.colorScheme.surface),
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/** Noch nichts eingegeben: was man finden kann und die letzten Suchen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Anfang(verlauf: List<String>, arten: Set<FundArt>, onVerlauf: (String) -> Unit, onVerlaufLeeren: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        if (verlauf.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    "Zuletzt gesucht",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(onClick = onVerlaufLeeren, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Leeren") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                verlauf.forEach { s ->
                    AssistChip(
                        onClick = { onVerlauf(s) },
                        label = { KnopfText(s) },
                        leadingIcon = { Icon(Symbole.Uhr, null, Modifier.size(AssistChipDefaults.IconSize)) },
                        shape = CircleShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Hinweis(
            bild = "🔎",
            titel = "Was suchst du?",
            text = if (arten.isEmpty()) {
                "Titel, Ort, Notiz oder Name – auch ohne Internet.\nZum Beispiel „Turnen“, „Kita“ oder „Oma“."
            } else {
                val was = listOf("Termine") + listOfNotNull(
                    "Aufgaben".takeIf { FundArt.AUFGABE in arten },
                    "Gerichte".takeIf { FundArt.GERICHT in arten },
                    "Einkäufe".takeIf { FundArt.EINKAUF in arten },
                )
                "${namenListe(was)} – auch ohne Internet.\nZum Beispiel „Turnen“, „Lasagne“ oder „Oma“. Funktionen der App findest du hier auch, etwa „Papierkorb“."
            },
        )
        Spacer(Modifier.weight(1.4f))
    }
}

@Composable
private fun NichtsGefunden(frage: Suchfrage, daten: Kalenderdaten, onPersonenWeg: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        val namen = frage.personen.mapNotNull { daten.person(it)?.name }
        Hinweis(
            bild = "🤷",
            titel = if (frage.text.isNotBlank()) "Nichts gefunden zu „${frage.text.trim()}“" else "Nichts gefunden",
            text = if (namen.isNotEmpty()) "Gesucht nur bei ${namen.joinToString(", ")}." else "Vielleicht anders geschrieben? Ein Teil des Wortes reicht auch.",
        )
        if (namen.isNotEmpty()) {
            TextButton(onClick = onPersonenWeg, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Bei allen suchen") }
        }
        Spacer(Modifier.weight(1.4f))
    }
}

@Composable
private fun Hinweis(bild: String, titel: String, text: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(88.dp).clearAndSetSemantics {}) {
            Box(contentAlignment = Alignment.Center) { Bildsymbol(bild, groesse = 44.dp, farbe = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
        Spacer(Modifier.height(16.dp))
        Text(titel, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Ergebnisse(
    ergebnis: Funde,
    daten: Kalenderdaten,
    heute: LocalDate,
    zuerst: FundArt?,
    onTreffer: (Termin) -> Unit,
    onListe: (ListenTreffer) -> Unit,
    onFunktion: (Kachel) -> Unit,
) {
    val liste = rememberLazyListState()
    // Neue Suche: wieder oben anfangen
    LaunchedEffect(ergebnis) { liste.scrollToItem(0) }
    val zwei = doppelt()
    LazyColumn(
        state = liste,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "anzahl") {
            Text(
                "${ergebnis.anzahl} gefunden",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (ergebnis.funktionen.isNotEmpty()) {
            item(key = "kopf-funktionen") { AbschnittTitel("Funktionen", Modifier.animateItem()) }
            paarweise(ergebnis.funktionen, zwei, key = { "f-${it.name}" }) { k, m -> FunktionsKarte(k, { onFunktion(k) }, m) }
        }
        // Der Bereich, aus dem man kommt, steht oben; frühere Termine (oft viele) ganz unten
        val gruppen = ergebnis.listen.groupBy { it.art }
        // null = Termine. Wo das Gesuchte nur mitten im Wort steckt („Oma“ in „Tomaten“), kommt der Abschnitt später
        val folge = listOfNotNull(zuerst) + null + FundArt.entries.filter { it != zuerst }
        folge.sortedBy { a -> if (a == null) ergebnis.termine.kommend.none { it.amAnfang } else gruppen[a].orEmpty().none { it.amAnfang } }.forEach { a ->
            if (a == null) abschnitt("Termine", ergebnis.termine.kommend, daten, heute, zwei, onTreffer)
            else listenAbschnitt(a, gruppen[a].orEmpty(), daten, zwei, onListe)
        }
        abschnitt("Frühere Termine", ergebnis.termine.vorbei, daten, heute, zwei, onTreffer)
    }
}

/** Alles, was die Suche gefunden hat. */
private const val HOECHSTENS_FUNKTIONEN = 4

private data class Funde(val termine: Suchergebnis, val listen: List<ListenTreffer>, val funktionen: List<Kachel>) {
    val anzahl: Int get() = termine.anzahl + listen.size + funktionen.size
    val leer: Boolean get() = anzahl == 0
}

private fun androidx.compose.foundation.lazy.LazyListScope.listenAbschnitt(
    art: FundArt,
    treffer: List<ListenTreffer>,
    daten: Kalenderdaten,
    zwei: Boolean,
    onListe: (ListenTreffer) -> Unit,
) {
    if (treffer.isEmpty()) return
    item(key = "kopf-${art.name}") { AbschnittTitel(art.titel, Modifier.animateItem()) }
    paarweise(treffer, zwei, key = { "${art.name}-${it.id}" }) { t, m ->
        ListenKarte(t, daten, onClick = { onListe(t) }, modifier = m)
    }
}

@Composable
private fun AbschnittTitel(titel: String, modifier: Modifier = Modifier) {
    Text(
        titel,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() },
    )
}

/** Funktion der App: Symbol, Name, Pfeil. Tippen öffnet sie. */
@Composable
private fun FunktionsKarte(k: Kachel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = schema.primaryContainer.copy(alpha = 0.55f), modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.heightIn(min = 60.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                Icon(k.symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(k.titel, style = MaterialTheme.typography.titleMedium)
                k.unter?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant) }
            }
            Icon(Symbole.Weiter, contentDescription = null, tint = schema.onSurfaceVariant)
        }
    }
}

/** Aufgabe, Gericht oder Einkauf: Bild, Titel, kleine Zeile, Personen. Tippen springt in die Liste. */
@Composable
private fun ListenKarte(t: ListenTreffer, daten: Kalenderdaten, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val schema = MaterialTheme.colorScheme
    val personen = t.personen.mapNotNull { daten.person(it) }
    val beschreibung = buildList {
        add(t.titel.text)
        if (t.zusatz.isNotBlank()) add(t.zusatz)
        if (personen.isNotEmpty()) add("für ${namenListe(personen.map { it.name })}")
        t.ausschnitt?.let { add("Zutaten: ${it.text}") }
    }.joinToString(", ")
    Surface(
        shape = MaterialTheme.shapes.large,
        color = schema.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick(label = "In der Liste zeigen") { onClick(); true }
            }
            .graphicsLayer { alpha = if (t.vorbei) VORBEI_ALPHA else 1f },
        onClick = onClick,
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                Bildsymbol(t.bild, groesse = 28.dp, farbe = schema.tertiary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (t.zusatz.isNotBlank()) {
                    Text(t.zusatz, style = MaterialTheme.typography.labelLarge, color = schema.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(hervorheben(t.titel), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                t.ausschnitt?.let { Zusatz(Symbole.Einkauf, null, it) }
            }
            if (personen.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                PersonenStapel(personen, groesse = 32.dp, max = 2)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.abschnitt(
    titel: String,
    treffer: List<Treffer>,
    daten: Kalenderdaten,
    heute: LocalDate,
    zwei: Boolean,
    onTreffer: (Termin) -> Unit,
) {
    if (treffer.isEmpty()) return
    item(key = "kopf-$titel") {
        AbschnittTitel(titel, Modifier.animateItem())
    }
    paarweise(treffer, zwei, key = { "$titel-${it.termin.id}-${it.tag}" }) { t, m ->
        TrefferKarte(t, daten, heute, onClick = { onTreffer(t.termin) }, modifier = m)
    }
}

@Composable
private fun TrefferKarte(t: Treffer, daten: Kalenderdaten, heute: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val termin = t.termin
    val personen = daten.personenVon(termin)
    val farben = farbenVon(personen)
    val schema = MaterialTheme.colorScheme
    val vorbei = !t.kommend
    val beschreibung = buildList {
        add(tagName(t.tag, heute))
        add(terminBeschreibung(termin, t.tag, personen, vorbei))
        termin.wiederholung?.let { add(it.titel) }
        t.ausschnitt?.let { (stelle, m) -> add("${stelle.titel}: ${m.text}") }
    }.joinToString(", ")
    Surface(
        shape = MaterialTheme.shapes.large,
        color = farben.first().copy(alpha = 0.10f).compositeOver(schema.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick(label = "Details öffnen") { onClick(); true }
            }
            .graphicsLayer { alpha = if (vorbei) VORBEI_ALPHA else 1f },
        onClick = onClick,
    ) {
        Row(Modifier.height(IntrinsicSize.Min).heightIn(min = 76.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DatumsBlock(t.tag, heute)
            Spacer(Modifier.width(12.dp))
            FarbStreifen(farben, Modifier.fillMaxHeight())
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val zeit = buildString {
                    append(zeitText(termin, t.tag))
                    termin.wiederholung?.let { append(" · ").append(it.titel) }
                }
                Text(zeit, style = MaterialTheme.typography.labelLarge, color = schema.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hervorheben(t.titel), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                t.ort?.let { ort -> Zusatz(Symbole.Ort, null, ort) }
                t.ausschnitt?.let { (stelle, m) ->
                    Zusatz(if (stelle == Fundstelle.NOTIZ) Symbole.Notiz else Symbole.Auto, if (stelle == Fundstelle.NOTIZ) null else stelle.titel, m)
                }
            }
            if (personen.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                PersonenStapel(personen, groesse = 32.dp, max = 2)
            }
        }
    }
}

@Composable
private fun Zusatz(symbol: androidx.compose.ui.graphics.vector.ImageVector, vorne: String?, m: Markiert) {
    val schema = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        Icon(symbol, null, Modifier.padding(top = 2.dp).size(16.dp), tint = schema.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(
            buildAnnotatedString {
                if (vorne != null) append("$vorne: ")
                append(hervorheben(m))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = schema.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Datum links an der Karte: Wochentag, Tag, Monat (Jahr nur, wenn es nicht dieses ist). */
@Composable
private fun DatumsBlock(tag: LocalDate, heute: LocalDate) {
    val schema = MaterialTheme.colorScheme
    val istHeute = tag == heute
    val vorne = if (istHeute) schema.onPrimary else schema.onSurface
    val leise = if (istHeute) schema.onPrimary.copy(alpha = 0.85f) else schema.onSurfaceVariant
    BegrenzteSchrift {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(58.dp)
                .background(if (istHeute) schema.primary else schema.surfaceContainerHighest.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            Text(
                if (istHeute) "Heute" else tag.dayOfWeek.getDisplayName(TextStyle.SHORT, Zeitraum.DEUTSCH).removeSuffix("."),
                style = MaterialTheme.typography.labelMedium,
                color = leise,
            )
            Text(tag.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, color = vorne, fontWeight = FontWeight.SemiBold)
            Text(
                monatKurz.format(tag).removeSuffix(".") + if (tag.year != heute.year) " ${tag.year % 100}" else "",
                style = MaterialTheme.typography.labelMedium,
                color = leise,
            )
        }
    }
}

/** Gefundene Stellen kräftig und mit warmem Hintergrund. */
@Composable
private fun hervorheben(m: Markiert): AnnotatedString {
    val stil = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        fontWeight = FontWeight.Bold,
    )
    return buildAnnotatedString {
        append(m.text)
        m.stellen.forEach { s ->
            val a = s.first.coerceIn(0, m.text.length)
            val e = (s.last + 1).coerceIn(a, m.text.length)
            if (e > a) addStyle(stil, a, e)
        }
    }
}

/** Die letzten Suchen, nur auf diesem Handy. */
class Suchverlauf(context: Context) {
    private val speicher = context.getSharedPreferences("suche", Context.MODE_PRIVATE)
    var liste by mutableStateOf(laden())
        private set

    private fun laden(): List<String> =
        speicher.getString("verlauf", "").orEmpty().split('\n').filter { it.isNotBlank() }

    fun merken(text: String) {
        val s = text.trim()
        if (s.length < 2) return
        liste = (listOf(s) + liste.filterNot { it.equals(s, ignoreCase = true) }).take(MAX)
        speicher.edit().putString("verlauf", liste.joinToString("\n")).apply()
    }

    fun leeren() {
        liste = emptyList()
        speicher.edit().remove("verlauf").apply()
    }

    private companion object {
        const val MAX = 6
    }
}
