package de.gamingdoodz.familienzeit.ui.muell

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Abfuhr
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.KalenderLink
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Muelleinrichtung
import de.gamingdoodz.familienzeit.daten.Muellkalender
import de.gamingdoodz.familienzeit.daten.MuellOrt
import de.gamingdoodz.familienzeit.daten.Muellorte
import de.gamingdoodz.familienzeit.daten.Muellquelle
import de.gamingdoodz.familienzeit.daten.Muellquellen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Tonne
import de.gamingdoodz.familienzeit.daten.Wahl
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private enum class Schritt { UEBERSICHT, ORT, STRASSE, HAUSNUMMER, LINK, AUSWAHL }

/** Farbe einer Tonne, passend zu hell/dunkel. */
@Composable
fun tonnenFarbe(t: Tonne): Color = Color(if (istDunkel()) t.farbeDunkel else t.farbeHell)

/** Rundes Bild einer Tonne: Symbol in der Tonnenfarbe auf hellem Grund. */
@Composable
fun TonnenBild(t: Tonne, groesse: Dp = 40.dp) {
    val f = tonnenFarbe(t)
    Box(
        Modifier.size(groesse).background(f.copy(alpha = if (istDunkel()) 0.22f else 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Bildsymbol(t.symbol, groesse = groesse * 0.6f, farbe = f)
    }
}

private val TAG = DateTimeFormatter.ofPattern("EEE, d. MMM", Locale.GERMAN)

/** „Heute“, „Morgen“, sonst „Di, 13. Jan.“. */
fun tagText(tag: LocalDate, heute: LocalDate = LocalDate.now()): String = when (ChronoUnit.DAYS.between(heute, tag)) {
    0L -> "Heute"
    1L -> "Morgen"
    else -> TAG.format(tag)
}

/**
 * Müllkalender einrichten: Ort und Straße eingeben, die App findet den Abfallbetrieb und trägt die Abholungen ein.
 * Findet sie nichts: Kalender-Link der Gemeinde einfügen oder den Papierkalender abfotografieren.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuellBildschirm(
    muell: Muellkalender,
    kalender: Kalender,
    konto: Konto,
    onZurueck: () -> Unit,
    onFoto: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    val haptik = rememberHaptik()
    val einrichtung = muell.einrichtung
    val kommende = remember(kalender.daten) { Muell.kommende(kalender.daten) }
    val mitFamilie = konto.familieId != null && !kalender.daten.beispiel

    var schritt by rememberSaveable { mutableStateOf(if (einrichtung != null || kommende.isNotEmpty()) Schritt.UEBERSICHT else Schritt.ORT) }
    var orte by remember { mutableStateOf(Muellorte.LEER) }
    var ortEingabe by rememberSaveable { mutableStateOf("") }
    var ort by remember { mutableStateOf<MuellOrt?>(null) }
    var strassen by remember { mutableStateOf<List<Wahl>>(emptyList()) }
    var strasseFilter by rememberSaveable { mutableStateOf("") }
    var strasse by remember { mutableStateOf<Wahl?>(null) }
    var nummern by remember { mutableStateOf<List<Wahl>>(emptyList()) }
    var nummerEingabe by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf("") }
    var quelle by remember { mutableStateOf<Muellquelle?>(null) }
    var abfuhren by remember { mutableStateOf<List<Abfuhr>>(emptyList()) }
    var gewaehlt by remember { mutableStateOf<Set<String>>(emptySet()) }
    var vorabend by remember { mutableStateOf<Int?>(einrichtung?.vorabend ?: 18 * 60) }
    var laedt by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    var entfernenFragen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { orte = muell.orte() }

    // Orte im Hintergrund suchen, kurz nach dem Tippen (sonst ruckelt die Eingabe)
    var ortTreffer by remember { mutableStateOf<List<MuellOrt>>(emptyList()) }
    var ortTrefferFuer by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ortEingabe, orte) {
        val eingabe = ortEingabe
        if (Muell.normal(eingabe).length < 2) { ortTreffer = emptyList(); ortTrefferFuer = eingabe; return@LaunchedEffect }
        if (orte.orte.isEmpty()) return@LaunchedEffect
        kotlinx.coroutines.delay(120)
        ortTreffer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { orte.suchen(eingabe) }
        ortTrefferFuer = eingabe
    }
    // Straßennamen einmal vorbereiten statt bei jedem Buchstaben
    val strassenNormal = remember(strassen) { strassen.map { Muell.normal(it.name) } }

    fun melden(text: String) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            leiste.showSnackbar(text)
        }
    }

    fun satz(x: Throwable) = (x as? Muellquellen.Fehler)?.satz ?: (x as? KalenderLink.Fehler)?.satz ?: "Das hat nicht geklappt. Versuch es noch einmal."

    // Großstädte: Straßen beim Betrieb suchen, kurz nach dem Tippen
    LaunchedEffect(strasseFilter, ort, schritt) {
        val o = ort ?: return@LaunchedEffect
        if (schritt != Schritt.STRASSE || !Muellquellen.sucht(o)) return@LaunchedEffect
        if (strasseFilter.trim().length < 3) { strassen = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(400)
        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Muellquellen.strassenSuchen(o, strasseFilter) } }
            .onSuccess { strassen = it; fehler = null }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it else fehler = satz(it) }
    }

    /** Termine für die Quelle holen und zur Auswahl der Tonnen gehen. */
    fun termineHolen(q: Muellquelle, vorher: Set<String>? = null) {
        laedt = true
        fehler = null
        scope.launch {
            runCatching { muell.abholen(q) }
                .onSuccess { l ->
                    val arten = Muell.arten(l)
                    if (arten.isEmpty()) {
                        fehler = if (q.system == Muellquelle.LINK) "Unter dem Link stehen keine kommenden Abholtermine."
                        else "Für diese Adresse gibt es gerade keine Termine. Versuch es später noch einmal oder nimm den Kalender-Link."
                    } else {
                        quelle = q
                        abfuhren = l
                        val alle = arten.map { it.first }.toSet()
                        gewaehlt = vorher?.intersect(alle)?.takeIf { it.isNotEmpty() } ?: Muell.vorauswahl(alle)
                        schritt = Schritt.AUSWAHL
                    }
                }
                .onFailure { fehler = satz(it) }
            laedt = false
        }
    }

    fun quelleAus(o: MuellOrt, s: Wahl?, h: Wahl?) = Muellquelle(
        system = o.betrieb.system, betrieb = o.betrieb.kennung, basis = o.betrieb.basis, betriebName = o.betrieb.name,
        ort = o.name, ortSchluessel = o.schluessel,
        strasse = s?.name.orEmpty(), strasseSchluessel = s?.schluessel.orEmpty(),
        hausnummer = h?.name.orEmpty(), hausnummerSchluessel = h?.schluessel.orEmpty(),
    )

    fun strasseGewaehlt(o: MuellOrt, s: Wahl) {
        strasse = s
        if (Muellquellen.freieNummer(o)) {
            // Großstadt ohne Liste: Hausnummer eintippen
            nummern = emptyList()
            nummerEingabe = ""
            schritt = Schritt.HAUSNUMMER
            return
        }
        laedt = true
        fehler = null
        scope.launch {
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Muellquellen.hausnummern(o, s) } }
                .onSuccess { l ->
                    laedt = false
                    if (l.isEmpty()) termineHolen(quelleAus(o, s, null)) else {
                        nummern = l
                        schritt = Schritt.HAUSNUMMER
                    }
                }
                .onFailure { fehler = satz(it); laedt = false }
        }
    }

    fun ortGewaehlt(o: MuellOrt) {
        ort = o
        strasseFilter = ""
        if (Muellquellen.sucht(o)) {
            // Großstadt: Straße wird beim Betrieb gesucht
            strassen = emptyList()
            fehler = null
            schritt = Schritt.STRASSE
            return
        }
        laedt = true
        fehler = null
        scope.launch {
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Muellquellen.strassen(o) } }
                .onSuccess { l ->
                    laedt = false
                    strassen = l
                    // Über einen Ortsteil gefunden, und der Betrieb führt genau diesen Ortsteil: gleich nehmen
                    val teil = o.ortsteil?.let { t -> l.firstOrNull { Muell.normal(it.name) == Muell.normal(t) } }
                    when {
                        l.isEmpty() -> termineHolen(quelleAus(o, null, null))
                        teil != null -> strasseGewaehlt(o, teil)
                        l.size == 1 -> strasseGewaehlt(o, l[0])
                        else -> schritt = Schritt.STRASSE
                    }
                }
                .onFailure { fehler = satz(it); laedt = false }
        }
    }

    fun zurueck() {
        fehler = null
        when (schritt) {
            Schritt.UEBERSICHT -> onZurueck()
            Schritt.ORT -> if (einrichtung != null || kommende.isNotEmpty()) schritt = Schritt.UEBERSICHT else onZurueck()
            Schritt.STRASSE, Schritt.LINK -> schritt = Schritt.ORT
            Schritt.HAUSNUMMER -> schritt = Schritt.STRASSE
            Schritt.AUSWAHL -> schritt = when {
                quelle?.system == Muellquelle.LINK -> Schritt.LINK
                einrichtung != null && quelle?.kennung == einrichtung.quelle.kennung -> Schritt.UEBERSICHT
                (nummern.isNotEmpty() || quelle?.system == "stadt") && quelle?.hausnummer?.isNotBlank() == true -> Schritt.HAUSNUMMER
                strassen.size > 1 || quelle?.system == "stadt" -> Schritt.STRASSE
                else -> Schritt.ORT
            }
        }
    }
    BackHandler { zurueck() }

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text("Müllkalender", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = ::zurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        AnimatedContent(
            targetState = schritt,
            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
            label = "Schritt",
            modifier = Modifier.padding(innen),
        ) { s ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
                    .widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    !mitFamilie -> {
                        Kopf()
                        Hinweis("Der Müllkalender geht, sobald du in einer Familie bist. Dann sehen alle die Abholtermine.")
                    }
                    !konto.darfSchreiben -> {
                        Kopf()
                        NaechsteAbholungen(kommende)
                        Hinweis("Einrichten können die Erwachsenen der Familie.")
                    }
                    else -> when (s) {
                        Schritt.UEBERSICHT -> Uebersicht(
                            einrichtung = einrichtung,
                            kommende = kommende,
                            laeuft = muell.laeuft || laedt,
                            fehler = fehler ?: muell.fehler,
                            onAuffrischen = {
                                scope.launch {
                                    runCatching { muell.auffrischen() }
                                        .onSuccess { melden(if (it == 1) "1 Abholung im Kalender" else "$it Abholungen im Kalender") }
                                        .onFailure { fehler = satz(it) }
                                }
                            },
                            onTonnen = { einrichtung?.let { termineHolen(it.quelle, it.arten) } },
                            onNeu = { schritt = Schritt.ORT },
                            onEntfernen = { entfernenFragen = true },
                        )
                        Schritt.ORT -> {
                            Kopf()
                            OrtSchritt(
                                eingabe = ortEingabe,
                                onEingabe = { ortEingabe = it; fehler = null },
                                treffer = ortTreffer,
                                gesucht = ortTrefferFuer == ortEingabe,
                                laedt = laedt,
                                onOrt = ::ortGewaehlt,
                                onLink = { schritt = Schritt.LINK },
                                onFoto = onFoto,
                            )
                        }
                        Schritt.STRASSE -> {
                            val o = ort
                            if (o != null) {
                                // Kleine Orte: der Betrieb führt Ortsteile statt Straßen
                                val nurOrtsteile = remember(strassen) { Muellquellen.sindOrtsteile(strassen) }
                                Schritt(
                                    "${o.name} · ${o.betrieb.name}",
                                    if (nurOrtsteile) "In welchem Ortsteil wohnt ihr?" else "In welcher Straße wohnt ihr?",
                                )
                                OutlinedTextField(
                                    value = strasseFilter,
                                    onValueChange = { strasseFilter = it },
                                    label = { Text(if (nurOrtsteile) "Ortsteil" else "Straße") },
                                    leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (o.ortsteil != null && strasseFilter.isBlank() && !nurOrtsteile) Hinweis("${o.ortsteil} gehört zu ${o.name}. Such hier eure Straße.")
                                val suche = Muellquellen.sucht(o)
                                val f = Muell.normal(strasseFilter)
                                val liste = if (suche) strassen
                                else if (f.isBlank()) strassen
                                else strassen.filterIndexed { i, _ -> strassenNormal.getOrNull(i)?.contains(f) == true }
                                // Ortsteil statt Straße eingetippt („Unterrombach“ bei Aalen)?
                                val teil = if (f.length >= 3 && liste.isEmpty()) {
                                    (listOfNotNull(o.ortsteil) + orte.ortsteileVon(o)).firstOrNull { Muell.normal(it).startsWith(f) || f.startsWith(Muell.normal(it)) }
                                } else null
                                if (suche && strasseFilter.trim().length < 3) {
                                    Hinweis("Tipp die ersten drei Buchstaben eurer Straße.")
                                } else {
                                    liste.take(80).forEach { w ->
                                        Zeile(w.name.ifBlank { o.name }, null, laedt && strasse == w) { strasseGewaehlt(o, w) }
                                    }
                                    if (liste.size > 80) Text("Tipp die ersten Buchstaben, um die Liste zu kürzen.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (liste.isEmpty()) Hinweis(
                                        if (teil != null) "$teil gehört zu ${o.name}. Tipp hier den Namen eurer Straße ein, nicht den Ortsteil."
                                        else "Keine Straße gefunden. Manche Betriebe schreiben „Str.“ statt „Straße“.",
                                    )
                                }
                            }
                        }
                        Schritt.HAUSNUMMER -> {
                            val o = ort
                            val st = strasse
                            if (o != null && st != null) {
                                if (Muellquellen.freieNummer(o)) {
                                    Schritt(st.name, "Welche Hausnummer habt ihr?")
                                    val weiter = {
                                        val n = nummerEingabe.trim()
                                        if (n.isNotEmpty()) termineHolen(quelleAus(o, st, Wahl(n, n)))
                                    }
                                    OutlinedTextField(
                                        value = nummerEingabe,
                                        onValueChange = { nummerEingabe = it.take(10) },
                                        label = { Text("Hausnummer") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { weiter() }),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Button(onClick = { weiter() }, enabled = nummerEingabe.isNotBlank() && !laedt, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                        KnopfText("Weiter")
                                    }
                                } else {
                                    Schritt(st.name, "Die Straße ist in Bezirke geteilt. Welche Hausnummer habt ihr?")
                                    Nummern(nummern) { h -> termineHolen(quelleAus(o, st, h)) }
                                }
                            }
                        }
                        Schritt.LINK -> LinkSchritt(
                            link = link,
                            onLink = { link = it; fehler = null },
                            onEinfuegen = {
                                val t = zwischenablage(context)
                                val l = t?.let { KalenderLink.finden(it, jeder = true) }
                                if (l != null) link = l else melden("In der Zwischenablage ist kein Link.")
                            },
                            laedt = laedt,
                            onHolen = {
                                val n = KalenderLink.normalisieren(link)
                                if (n == null) fehler = "Das ist kein Link. Er beginnt meist mit https:// oder webcal://."
                                else termineHolen(Muellquelle(system = Muellquelle.LINK, link = n))
                            },
                        )
                        Schritt.AUSWAHL -> {
                            val q = quelle
                            if (q != null) {
                                Auswahl(
                                    quelle = q,
                                    arten = Muell.arten(abfuhren),
                                    gewaehlt = gewaehlt,
                                    onWahl = { art, an -> gewaehlt = if (an) gewaehlt + art else gewaehlt - art },
                                    vorabend = vorabend,
                                    onVorabend = { vorabend = it },
                                    laedt = laedt,
                                    anzahl = abfuhren.count { it.art.trim() in gewaehlt && !it.tag.isBefore(LocalDate.now()) },
                                    onEintragen = {
                                        laedt = true
                                        scope.launch {
                                            runCatching {
                                                muell.artenMerken(Muell.arten(abfuhren).map { it.first })
                                                muell.einrichten(Muelleinrichtung(q, gewaehlt, vorabend), abfuhren.map { it.copy(art = it.art.trim()) })
                                            }.onSuccess { n ->
                                                haptik.tippen()
                                                schritt = Schritt.UEBERSICHT
                                                val alt = muell.ersetzt
                                                melden(
                                                    (if (n == 1) "1 Abholung eingetragen" else "$n Abholungen eingetragen") +
                                                        when (alt) { 0 -> ""; 1 -> ", 1 alter Eintrag ersetzt"; else -> ", $alt alte Einträge ersetzt" },
                                                )
                                            }.onFailure { fehler = satz(it) }
                                            laedt = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                fehler?.let { Hinweis(it, fehler = true) }
            }
        }
    }

    if (entfernenFragen) {
        AlertDialog(
            onDismissRequest = { entfernenFragen = false },
            title = { Text("Müllkalender entfernen?") },
            text = { Text("Alle kommenden Abholtermine verschwinden, für die ganze Familie. Vergangene bleiben.") },
            confirmButton = {
                TextButton(onClick = {
                    entfernenFragen = false
                    scope.launch {
                        muell.entfernen()
                        schritt = Schritt.ORT
                        melden("Müllkalender entfernt")
                    }
                }) { KnopfText("Entfernen", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { entfernenFragen = false }) { KnopfText("Abbrechen") } },
        )
    }
}

private fun zwischenablage(context: Context): String? = runCatching {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}.getOrNull()?.takeIf { it.isNotBlank() }

@Composable
internal fun Kopf() {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.primaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Box(Modifier.background(Brush.linearGradient(listOf(schema.primaryContainer, schema.tertiaryContainer.copy(alpha = 0.75f))))) {
            Column(Modifier.padding(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), modifier = Modifier.clearAndSetSemantics {}) {
                    listOf(Tonne.REST, Tonne.BIO, Tonne.PAPIER, Tonne.GELB).forEach { t ->
                        Box(Modifier.size(48.dp).background(schema.surface, CircleShape), contentAlignment = Alignment.Center) { TonnenBild(t, 44.dp) }
                    }
                }
                Spacer(Modifier.size(12.dp))
                Text("Nie mehr die Tonne vergessen", style = MaterialTheme.typography.titleLarge, color = schema.onPrimaryContainer, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.size(6.dp))
                Text(
                    "Die Abholtermine stehen von selbst im Kalender der ganzen Familie, jede Tonne in ihrer Farbe. " +
                        "Am Abend vorher kommt ein Hinweis. Die Termine fürs nächste Jahr kommen von selbst.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun Schritt(titel: String, text: String) {
    Column(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
        Text(titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.size(4.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Hinweis(text: String, fehler: Boolean = false) {
    val schema = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (fehler) schema.errorContainer else schema.surfaceContainerHigh,
        contentColor = if (fehler) schema.onErrorContainer else schema.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (fehler) Symbole.Warnung else Symbole.Info, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Antippbare Karte mit Titel, Untertitel und Pfeil (oder Kreisel beim Laden). */
@Composable
private fun Zeile(titel: String, text: String?, laedt: Boolean = false, vorne: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val form = MaterialTheme.shapes.large
    Surface(
        onClick = onClick,
        shape = form,
        color = kartenFarbe(),
        modifier = Modifier.fillMaxWidth().weicherSchatten(form, 2.dp),
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (vorne != null) {
                vorne()
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            Spacer(Modifier.width(8.dp))
            if (laedt) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
            else Icon(Symbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun OrtSchritt(
    eingabe: String,
    onEingabe: (String) -> Unit,
    treffer: List<MuellOrt>,
    laedt: Boolean,
    onOrt: (MuellOrt) -> Unit,
    gesucht: Boolean = true,
    onLink: () -> Unit,
    onFoto: () -> Unit,
) {
    var gewaehlt by remember { mutableStateOf<MuellOrt?>(null) }
    Schritt("Wo wohnt ihr?", "Gib euren Ort ein. Die App sucht den Abfallbetrieb und holt die Termine dort ab.")
    OutlinedTextField(
        value = eingabe,
        onValueChange = onEingabe,
        label = { Text("Ort oder Gemeinde") },
        leadingIcon = { Icon(Symbole.Ort, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { treffer.firstOrNull()?.let { gewaehlt = it; onOrt(it) } }),
        modifier = Modifier.fillMaxWidth(),
    )
    treffer.forEach { o ->
        Zeile(o.anzeige, o.betrieb.name, laedt && gewaehlt == o) {
            gewaehlt = o
            onOrt(o)
        }
    }
    if (gesucht && Muell.normal(eingabe).length >= 3 && treffer.isEmpty()) {
        Hinweis("Für „${eingabe.trim()}“ kennt die App den Abfallbetrieb noch nicht. Mit dem Kalender-Link der Gemeinde klappt es fast immer.")
    }
    Text(
        "Ort nicht dabei?",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() },
    )
    Zeile("Kalender-Link einfügen", "Fast jede Gemeinde bietet die Abfuhrtermine als iCal-Link an", vorne = { Kreis(Symbole.Link) }, onClick = onLink)
    Zeile("Papier- oder PDF-Kalender", "Abfotografieren oder Bildschirmfoto teilen, die App liest die Termine", vorne = { Kreis(Symbole.Kamera) }, onClick = onFoto)
    Text(
        "Ortsteile: © OpenStreetMap-Mitwirkende (ODbL), GeoNames (CC BY 4.0)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun Kreis(symbol: androidx.compose.ui.graphics.vector.ImageVector) {
    val schema = MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).background(schema.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(symbol, contentDescription = null, tint = schema.onSecondaryContainer, modifier = Modifier.size(22.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Nummern(nummern: List<Wahl>, onWahl: (Wahl) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        nummern.forEach { h ->
            OutlinedButton(onClick = { onWahl(h) }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText(h.name.ifBlank { "ohne" }) }
        }
    }
}

@Composable
private fun LinkSchritt(
    link: String,
    onLink: (String) -> Unit,
    onEinfuegen: () -> Unit,
    laedt: Boolean,
    onHolen: () -> Unit,
) {
    Schritt("Kalender-Link einfügen", "So findest du ihn:")
    val schritte = listOf(
        "Öffne die Abfall-Seite deiner Gemeinde oder des Landkreises (Suche: „Abfuhrkalender“ und euer Ort).",
        "Wähl euren Ort und eure Straße.",
        "Tipp lange auf „iCal“, „ICS“, „Kalender abonnieren“ oder „In Kalender übernehmen“ und kopier den Link.",
        "Hier einfügen. Die App holt die Termine jedes Jahr neu.",
    )
    schritte.forEachIndexed { i, t ->
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Text(t, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
        }
    }
    OutlinedTextField(
        value = link,
        onValueChange = onLink,
        label = { Text("Link (https:// oder webcal://)") },
        leadingIcon = { Icon(Symbole.Link, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onHolen() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onEinfuegen, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Icon(Symbole.Einfuegen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            KnopfText("Einfügen", maxLines = 1)
        }
        Button(onClick = onHolen, enabled = link.isNotBlank() && !laedt, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            if (laedt) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else KnopfText("Termine holen", maxLines = 1)
        }
    }
}

@Composable
internal fun Auswahl(
    quelle: Muellquelle,
    arten: List<Pair<String, LocalDate?>>,
    gewaehlt: Set<String>,
    onWahl: (String, Boolean) -> Unit,
    vorabend: Int?,
    onVorabend: (Int?) -> Unit,
    laedt: Boolean,
    anzahl: Int,
    onEintragen: () -> Unit,
) {
    val haptik = rememberHaptik()
    Schritt(
        "Welche Tonnen habt ihr?",
        "Gefunden für " + quelle.adresse + (quelle.betriebName.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "") + ".",
    )
    Muell.mehrdeutig(arten.map { it.first }).takeIf { it.isNotEmpty() }?.let { l ->
        Hinweis("Bei ${l.joinToString(" und ") { it.titel }} gibt es mehrere Möglichkeiten, wie oft geleert wird. Hak an, was auf eurer Tonne steht oder was ihr bestellt habt.")
    }
    // Container, Sammlungen und Ähnliches erst auf Wunsch zeigen, damit die Liste kurz bleibt
    var alle by remember { mutableStateOf(false) }
    val haupt = arten.filter { (art, _) -> Muell.vorgewaehlt(art) || art in gewaehlt }
    val weitere = arten - haupt.toSet()
    (if (alle || haupt.isEmpty()) arten else haupt).forEach { (art, naechste) ->
        val an = art in gewaehlt
        val form = MaterialTheme.shapes.large
        Surface(
            shape = form,
            color = kartenFarbe(),
            modifier = Modifier.fillMaxWidth().weicherSchatten(form, 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .toggleable(value = an, role = Role.Checkbox, onValueChange = haptik.schalterMit { onWahl(art, it) })
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                TonnenBild(Tonne.erkennen(art), 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(art, style = MaterialTheme.typography.titleMedium)
                    Text(
                        naechste?.let { "Nächste Abholung: ${tagText(it)}" } ?: "Keine kommende Abholung",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Checkbox(checked = an, onCheckedChange = null)
            }
        }
    }
    if (weitere.isNotEmpty() && haupt.isNotEmpty()) {
        TextButton(onClick = { alle = !alle }, modifier = Modifier.heightIn(min = 48.dp)) {
            KnopfText(if (alle) "Weniger zeigen" else "Weitere anzeigen (${weitere.size}): " + weitere.take(3).joinToString(", ") { it.first } + if (weitere.size > 3) " …" else "")
        }
    }
    Text("Erinnerung", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() })
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = vorabend != null, role = Role.Switch, onValueChange = haptik.schalterMit { onVorabend(if (it) 18 * 60 else null) })
            .padding(start = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Am Abend vorher erinnern", style = MaterialTheme.typography.bodyLarge)
            Text("Zum Beispiel „Morgen Restmüll rausstellen“", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = vorabend != null, onCheckedChange = null)
    }
    if (vorabend != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
            listOf(17, 18, 19, 20).forEach { h ->
                FilterChip(
                    selected = vorabend == h * 60,
                    onClick = { haptik.tippen(); onVorabend(h * 60) },
                    label = { KnopfText("$h Uhr", Modifier.fillMaxWidth()) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
            }
        }
    }
    Button(
        onClick = onEintragen,
        enabled = gewaehlt.isNotEmpty() && !laedt,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 8.dp),
    ) {
        if (laedt) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else KnopfText(if (anzahl == 1) "1 Abholung eintragen" else "$anzahl Abholungen eintragen", fontWeight = FontWeight.Bold)
    }
    Text(
        "Gilt für die ganze Familie. Dieses Handy holt neue Termine von selbst, auch fürs nächste Jahr. Die Termine kommen direkt vom Abfallbetrieb, Angaben ohne Gewähr.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun NaechsteAbholungen(kommende: List<Termin>) {
    if (kommende.isEmpty()) return
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.fillMaxWidth().weicherSchatten(form, 3.dp)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "Als Nächstes",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).semantics { heading() },
            )
            kommende.groupBy { it.beginn }.entries.take(6).forEach { (tag, l) ->
                val titel = l.joinToString(", ") { it.titel }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clearAndSetSemantics { contentDescription = "${tagText(tag)}: $titel" },
                ) {
                    Text(tagText(tag), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.width(112.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        l.forEach { TonnenBild(Tonne.erkennen(it.titel), 32.dp) }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(titel, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun Uebersicht(
    einrichtung: Muelleinrichtung?,
    kommende: List<Termin>,
    laeuft: Boolean,
    fehler: String?,
    onAuffrischen: () -> Unit,
    onTonnen: () -> Unit,
    onNeu: () -> Unit,
    onEntfernen: () -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.primaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            TonnenBild(Tonne.REST, 52.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    einrichtung?.quelle?.adresse ?: "Müllkalender ist an",
                    style = MaterialTheme.typography.titleLarge,
                    color = schema.onPrimaryContainer,
                    modifier = Modifier.semantics { heading() },
                )
                val unter = when {
                    einrichtung == null -> "Eingerichtet auf einem anderen Handy der Familie. Dort bleibt er aktuell."
                    else -> listOfNotNull(
                        einrichtung.quelle.betriebName.takeIf { it.isNotBlank() },
                        when (einrichtung.arten.size) { 1 -> "1 Tonne"; else -> "${einrichtung.arten.size} Tonnen" },
                        einrichtung.vorabend?.let { "Erinnerung ${it / 60} Uhr" },
                    ).joinToString(" · ")
                }
                Text(unter, style = MaterialTheme.typography.bodyMedium, color = schema.onPrimaryContainer)
            }
        }
    }
    if (kommende.isEmpty()) Hinweis("Gerade stehen keine kommenden Abholungen im Kalender.") else NaechsteAbholungen(kommende)
    if (einrichtung != null) {
        if (einrichtung.zuletzt > 0) {
            val tage = ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(einrichtung.zuletzt).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), LocalDate.now())
            Text(
                "Zuletzt abgeholt: " + when (tage) { 0L -> "heute"; 1L -> "gestern"; else -> "vor $tage Tagen" } +
                    (einrichtung.bis?.let { " · Termine bis ${DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN).format(it)}" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = schema.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Zeile("Neue Termine holen", "Neue Termine beim Abfallbetrieb abholen", laedt = laeuft, vorne = { Kreis(Symbole.Neu) }, onClick = onAuffrischen)
        Zeile("Tonnen und Erinnerung", "Auswählen, was im Kalender steht", vorne = { Kreis(Symbole.Stift) }, onClick = onTonnen)
        Zeile("Andere Adresse", "Umgezogen oder falsche Straße", vorne = { Kreis(Symbole.Ort) }, onClick = onNeu)
    } else {
        Zeile("Hier neu einrichten", "Dann hält dieses Handy den Müllkalender aktuell", vorne = { Kreis(Symbole.Ort) }, onClick = onNeu)
    }
    TextButton(onClick = onEntfernen, modifier = Modifier.heightIn(min = 48.dp)) {
        KnopfText("Müllkalender entfernen", color = schema.error)
    }
}
