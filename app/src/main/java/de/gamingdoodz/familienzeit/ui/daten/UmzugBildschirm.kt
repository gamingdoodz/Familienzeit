package de.gamingdoodz.familienzeit.ui.daten

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.KalenderLink
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Textliste
import de.gamingdoodz.familienzeit.daten.Umzug
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch

/**
 * Stand des Umzugs-Assistenten. Liegt außerhalb des Bildschirms, damit er erhalten bleibt,
 * während die Termine im Import-Bildschirm übernommen werden.
 */
object UmzugStand {
    enum class Phase { WOHER, WAS, TEIL, ENDE }

    var phase by mutableStateOf(Phase.WOHER)
    var app by mutableStateOf<Umzug.App?>(null)
    var auswahl by mutableStateOf<Set<Umzug.Teil>>(emptySet())
    var teile by mutableStateOf<List<Umzug.Teil>>(emptyList())
    var index by mutableStateOf(0)
    var text by mutableStateOf("")
    var link by mutableStateOf("")
    /** Text wurde an FamilienZeit geteilt: Einkauf/Aufgaben wählbar. */
    var zielWahl by mutableStateOf(false)
    /** Ohne App gewählt: nur einen Kalender-Link einfügen. */
    var direkt by mutableStateOf(false)
    var termine by mutableStateOf(0)
    var einkaufIds by mutableStateOf<List<String>>(emptyList())
    var aufgabenIds by mutableStateOf<List<String>>(emptyList())

    val teil: Umzug.Teil? get() = teile.getOrNull(index)

    fun neu() {
        phase = Phase.WOHER
        app = null
        auswahl = emptySet()
        teile = emptyList()
        index = 0
        text = ""
        link = ""
        zielWahl = false
        direkt = false
        termine = 0
        einkaufIds = emptyList()
        aufgabenIds = emptyList()
    }

    /** Text aus einer anderen App wurde an FamilienZeit geteilt: gleich beim Einfügen starten. */
    fun mitText(geteilt: String) {
        neu()
        app = Umzug.app(Umzug.ANDERE)
        teile = listOf(Umzug.Teil.EINKAUF)
        auswahl = teile.toSet()
        text = geteilt
        zielWahl = true
        phase = Phase.TEIL
    }

    /** Kalender-Link einfügen, ohne vorher eine App zu wählen. */
    fun linkEinfuegen() {
        neu()
        app = Umzug.app(Umzug.ANDERE)
        teile = listOf(Umzug.Teil.TERMINE)
        auswahl = teile.toSet()
        direkt = true
        phase = Phase.TEIL
    }

    /** Termine kamen direkt (Datei, Link, Handy) statt über eine App: nach dem Übernehmen ist alles erledigt. */
    val direktFertig: Boolean get() = termine > 0 && (direkt || phase == Phase.WOHER)

    fun appWaehlen(a: Umzug.App) {
        if (app != a) {
            app = a
            auswahl = a.teile.filter { a.anleitungen[it]?.weg != Umzug.Weg.KEINER }.toSet()
        }
        phase = Phase.WAS
    }

    fun los() {
        teile = Umzug.Teil.entries.filter { it in auswahl }
        index = 0
        termine = 0
        text = ""
        link = ""
        phase = if (teile.isEmpty()) Phase.ENDE else Phase.TEIL
    }

    fun weiter() {
        text = ""
        link = ""
        if (index + 1 < teile.size) index++ else phase = Phase.ENDE
    }

    /** Termine sind übernommen (vom Import-Bildschirm). */
    fun termineFertig(anzahl: Int) {
        if (direkt || phase != Phase.TEIL || teil != Umzug.Teil.TERMINE) {
            termine = anzahl
            return
        }
        termine = anzahl
        if (anzahl > 0) weiter()
    }

    /** Einen Schritt zurück. False, wenn der Assistent verlassen werden soll. */
    fun zurueck(): Boolean {
        when (phase) {
            Phase.WOHER -> return false
            Phase.WAS -> phase = Phase.WOHER
            Phase.TEIL -> when {
                zielWahl -> return false
                direkt -> neu()
                index > 0 -> { index--; text = ""; link = "" }
                else -> phase = Phase.WAS
            }
            Phase.ENDE -> return false
        }
        return true
    }

    /** Schritt-Nummer und Gesamtzahl für die Fortschrittsleiste. */
    val fortschritt: Float get() {
        val gesamt = 2 + teile.size.coerceAtLeast(1) + 1
        val jetzt = when (phase) {
            Phase.WOHER -> 1
            Phase.WAS -> 2
            Phase.TEIL -> 3 + index
            Phase.ENDE -> gesamt
        }
        return jetzt.toFloat() / gesamt
    }
}

/** Ein Knopf „Importieren“: Woher? → Was? → Schritt für Schritt übernehmen. */
@Composable
fun UmzugBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: () -> Unit, onImport: (ImportQuelle) -> Unit, onFoto: () -> Unit = {}, onQr: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptik = rememberHaptik()
    var laeuft by remember { mutableStateOf(false) }
    var personen by remember { mutableStateOf<List<String>>(emptyList()) }

    fun starten(quelle: ImportQuelle) {
        if (UmzugStand.direktFertig) UmzugStand.termine = 0
        onImport(quelle)
    }
    val dateiWaehlen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) starten(ImportQuelle.Datei(uri))
    }
    fun verlassen() {
        UmzugStand.neu()
        onZurueck()
    }
    BackHandler { if (!UmzugStand.zurueck()) verlassen() }

    UmzugInhalt(
        daten = kalender.daten,
        darfSchreiben = darfSchreiben,
        laeuft = laeuft,
        personen = personen,
        onPersonen = { personen = it },
        onZurueck = { if (!UmzugStand.zurueck()) verlassen() },
        onEinfuegen = { zwischenablage(context) },
        onTermineLink = { url -> starten(ImportQuelle.Link(url, UmzugStand.app?.takeIf { !UmzugStand.direkt }?.let { "Aus ${it.name}" })) },
        onTermineHandy = { starten(ImportQuelle.Handy) },
        onStammbaum = { starten(ImportQuelle.Stammbaum) },
        onKontakte = { starten(ImportQuelle.Kontakte) },
        onFoto = onFoto,
        onQr = onQr,
        onTermineDatei = { dateiWaehlen.launch(arrayOf("text/calendar", "text/x-vcalendar", "application/ics", "application/octet-stream", "text/plain")) },
        onListeUebernehmen = { teil, eintraege ->
            laeuft = true
            scope.launch {
                runCatching {
                    if (teil == Umzug.Teil.EINKAUF) {
                        UmzugStand.einkaufIds += kalender.einkaufUebernehmen(eintraege.map(Textliste::artikel))
                    } else {
                        UmzugStand.aufgabenIds += kalender.aufgabenUebernehmen(eintraege, personen)
                    }
                }
                haptik.fertig()
                laeuft = false
                UmzugStand.weiter()
            }
        },
        onRueckgaengig = {
            laeuft = true
            scope.launch {
                runCatching { kalender.uebernommeneEntfernen(UmzugStand.einkaufIds, UmzugStand.aufgabenIds) }
                UmzugStand.einkaufIds = emptyList()
                UmzugStand.aufgabenIds = emptyList()
                laeuft = false
            }
        },
        onFertig = ::verlassen,
    )
}

/** Text aus der Zwischenablage (nur auf Knopfdruck, damit Android nicht ungefragt „eingefügt“ meldet). */
private fun zwischenablage(context: Context): String? = runCatching {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}.getOrNull()?.takeIf { it.isNotBlank() }

/** Der sichtbare Teil (ohne Kalender, für die Bilder). Liest [UmzugStand]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UmzugInhalt(
    daten: Kalenderdaten,
    darfSchreiben: Boolean,
    laeuft: Boolean,
    personen: List<String>,
    onPersonen: (List<String>) -> Unit,
    onZurueck: () -> Unit,
    onEinfuegen: () -> String?,
    onTermineLink: (String) -> Unit,
    onTermineHandy: () -> Unit,
    onTermineDatei: () -> Unit,
    onListeUebernehmen: (Umzug.Teil, List<String>) -> Unit,
    onRueckgaengig: () -> Unit,
    onFertig: () -> Unit,
    onFoto: () -> Unit = {},
    onQr: () -> Unit = {},
    onStammbaum: () -> Unit = {},
    onKontakte: () -> Unit = {},
) {
    val s = UmzugStand
    val fortschritt by animateFloatAsState(s.fortschritt, label = "Fortschritt")
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Importieren", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    navigationIcon = {
                        if (s.phase != UmzugStand.Phase.ENDE) {
                            IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                // Schritte gibt es erst, wenn eine App gewählt ist
                if (s.phase != UmzugStand.Phase.WOHER && !s.direkt) {
                    LinearProgressIndicator(
                        progress = { fortschritt },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(6.dp),
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                        drawStopIndicator = {},
                    )
                }
            }
        },
    ) { innen ->
        if (!darfSchreiben) {
            Box(Modifier.padding(innen).fillMaxSize()) {
                Mitte(Symbole.Warnung, "Nur ansehen", "Kinder können nichts übernehmen. Frag einen Erwachsenen aus deiner Familie.") {
                    Button(onClick = onFertig, modifier = Modifier.heightIn(min = 52.dp)) { KnopfText("Zurück") }
                }
            }
            return@Scaffold
        }
        val schluessel = s.phase.ordinal * 100 + s.index
        AnimatedContent(
            targetState = schluessel,
            transitionSpec = {
                val vor = initialState < targetState
                (slideInHorizontally { w -> if (vor) w / 5 else -w / 5 } + fadeIn())
                    .togetherWith(slideOutHorizontally { w -> if (vor) -w / 5 else w / 5 } + fadeOut())
            },
            modifier = Modifier.padding(innen).fillMaxSize(),
            label = "Umzug",
        ) { _ ->
            when (s.phase) {
                UmzugStand.Phase.WOHER -> Woher(s.app, onTermineDatei, { UmzugStand.linkEinfuegen() }, onTermineHandy, onFoto, onQr, onStammbaum, onKontakte) { UmzugStand.appWaehlen(it) }
                UmzugStand.Phase.WAS -> s.app?.let { Was(it, s.auswahl, { a -> s.auswahl = a }, s::los) }
                UmzugStand.Phase.TEIL -> {
                    val app = s.app
                    val teil = s.teil
                    if (app != null && teil != null) {
                        Teil(
                            app, teil, daten, laeuft, personen, onPersonen, onEinfuegen,
                            onTermineLink, onTermineHandy, onListeUebernehmen,
                        )
                    }
                }
                UmzugStand.Phase.ENDE -> Ende(laeuft, onRueckgaengig, onFertig)
            }
        }
    }
}

// ---------------- Woher? ----------------

/** Erst die direkten Wege (Datei, Link, Handy, Foto), darunter die Apps mit Anleitung. */
@Composable
private fun Woher(
    gewaehlt: Umzug.App?,
    onDatei: () -> Unit,
    onLink: () -> Unit,
    onHandy: () -> Unit,
    onFoto: () -> Unit,
    onQr: () -> Unit,
    onStammbaum: () -> Unit,
    onKontakte: () -> Unit,
    onWaehlen: (Umzug.App) -> Unit,
) {
    val haptik = rememberHaptik()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Abschnitt("Termine holen")
        WegKarte(Symbole.Datei, "ICS-Datei", "Kalenderdatei auswählen", onDatei)
        WegKarte(Symbole.Link, "Kalender-Link", "Link aus einem anderen Kalender einfügen", onLink)
        WegKarte(Symbole.Handy, "Kalender auf diesem Handy", "Google, Samsung, Outlook und andere", onHandy)
        WegKarte(Symbole.Kamera, "Foto", "Elternbrief, Terminkarte, Wandkalender", onFoto)
        WegKarte(Symbole.Scannen, "QR-Code", "Termin von einem anderen Handy scannen", onQr)
        WegKarte(Symbole.Person, KONTAKTE_TITEL, "Geburtstage, nur von denen, die du auswählst", onKontakte)
        WegKarte(Symbole.Torte, STAMMBAUM_TITEL, "Geburtstage aus MyHeritage, Ancestry und anderen", onStammbaum)
        Abschnitt("Aus einer anderen App umziehen")
        Text(
            "Mit Anleitung, auch für Einkaufsliste und Aufgaben.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        Umzug.KACHELN.chunked(2).forEach { reihe ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                reihe.forEach { a ->
                    AppKachel(a, a == gewaehlt, Modifier.weight(1f).fillMaxHeight()) { haptik.tippen(); onWaehlen(a) }
                }
            }
        }
    }
}

@Composable
private fun AppKachel(a: Umzug.App, gewaehlt: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val form = MaterialTheme.shapes.large
    Surface(
        onClick = onClick,
        shape = form,
        color = if (gewaehlt) MaterialTheme.colorScheme.secondaryContainer else kartenFarbe(),
        modifier = modifier.weicherSchatten(form).heightIn(min = 112.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppZeichen(a, 40)
            Text(a.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(a.unter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AppZeichen(a: Umzug.App, groesse: Int) {
    Box(
        Modifier.size(groesse.dp).background(Color(a.farbe), CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (a.zeichen.isEmpty()) {
            Icon(Symbole.Heute, contentDescription = null, tint = Color.White, modifier = Modifier.size((groesse * 0.5f).dp))
        } else if (Bildsymbole.istBild(a.zeichen)) {
            Bildsymbol(a.zeichen, groesse = (groesse * 0.55f).dp, farbe = Color.White)
        } else {
            Text(
                a.zeichen,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                style = if (groesse >= 48) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            )
        }
    }
}

// ---------------- Was? ----------------

@Composable
private fun Was(app: Umzug.App, auswahl: Set<Umzug.Teil>, onAuswahl: (Set<Umzug.Teil>) -> Unit, onLos: () -> Unit) {
    val haptik = rememberHaptik()
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppZeichen(app, 48)
                Spacer(Modifier.width(14.dp))
                Text(app.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Frage("Was soll mit?", "Hak an, was du übernehmen möchtest.")
            app.teile.forEach { t ->
                val an = t in auswahl
                val weg = app.anleitungen.getValue(t).weg
                val form = MaterialTheme.shapes.large
                Surface(
                    shape = form,
                    color = if (an) MaterialTheme.colorScheme.secondaryContainer else kartenFarbe(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weicherSchatten(form, 3.dp)
                        .toggleable(value = an, role = Role.Checkbox, onValueChange = haptik.schalterMit { onAuswahl(if (it) auswahl + t else auswahl - t) }),
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Bildsymbol(t.zeichen, groesse = 30.dp, farbe = MaterialTheme.colorScheme.primary, modifier = Modifier.clearAndSetSemantics {})
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                when (weg) {
                                    Umzug.Weg.LINK -> "Mit einem Link aus ${app.name}"
                                    Umzug.Weg.HANDY -> "Direkt aus dem Kalender auf dem Handy"
                                    Umzug.Weg.TEXT -> "Teilen oder kopieren und einfügen"
                                    Umzug.Weg.KEINER -> "Geht leider nicht automatisch, Tipps dazu"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (weg == Umzug.Weg.KEINER) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Checkbox(checked = an, onCheckedChange = null)
                    }
                }
            }
        }
        Unterleiste {
            Button(onClick = { haptik.tippen(); onLos() }, enabled = auswahl.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                KnopfText(if (auswahl.isEmpty()) "Etwas anhaken" else "Los geht's", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------- Ein Teil: Anleitung und Übernehmen ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Teil(
    app: Umzug.App,
    teil: Umzug.Teil,
    daten: Kalenderdaten,
    laeuft: Boolean,
    personen: List<String>,
    onPersonen: (List<String>) -> Unit,
    onEinfuegen: () -> String?,
    onTermineLink: (String) -> Unit,
    onTermineHandy: () -> Unit,
    onListeUebernehmen: (Umzug.Teil, List<String>) -> Unit,
) {
    val s = UmzugStand
    val anleitung = app.anleitungen[teil] ?: return
    val haptik = rememberHaptik()
    val istListe = teil != Umzug.Teil.TERMINE
    val ergebnis = remember(s.text) { if (istListe) Textliste.lesen(s.text) else null }
    var weg by remember(s.text) { mutableStateOf<Set<String>>(emptySet()) }
    val eintraege = ergebnis?.eintraege.orEmpty().filter { it !in weg }
    val url = KalenderLink.normalisieren(s.link)

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Kopf: „Einkaufsliste aus Cozi“ mit Symbol und welcher Schritt
            Column {
                if (s.teile.size > 1) {
                    Text(
                        "Schritt ${s.index + 1} von ${s.teile.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Bildsymbol(teil.zeichen, groesse = 30.dp, farbe = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when {
                            s.direkt -> "Kalender-Link"
                            s.zielWahl -> teil.titel
                            else -> "${teil.titel} aus ${app.name}"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            if (s.zielWahl) {
                // Geteilter Text: wohin damit?
                Text("Wohin damit?", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Umzug.Teil.EINKAUF, Umzug.Teil.AUFGABEN).forEach { z ->
                        FilterChip(
                            selected = teil == z,
                            onClick = { haptik.tippen(); s.teile = listOf(z) },
                            label = { KnopfText(z.titel, style = MaterialTheme.typography.titleSmall) },
                            leadingIcon = { Bildsymbol(z.zeichen, groesse = 20.dp) },
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            } else {
                Anleitung(anleitung)
            }

            when {
                istListe -> {
                    OutlinedTextField(
                        value = s.text,
                        onValueChange = { s.text = it },
                        label = { Text(if (teil == Umzug.Teil.EINKAUF) "Einkaufsliste hier einfügen" else "Aufgaben hier einfügen") },
                        placeholder = { Text(if (teil == Umzug.Teil.EINKAUF) "Milch\nBrot\n6 Eier" else "Zimmer aufräumen\nMüll rausbringen") },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (s.text.isBlank()) {
                        OutlinedButton(
                            onClick = { onEinfuegen()?.let { s.text = it } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { KnopfText("Aus der Zwischenablage einfügen") }
                    }
                    if (ergebnis != null && s.text.isNotBlank()) {
                        Vorschau(ergebnis, eintraege) { e -> haptik.tippen(); weg = weg + e }
                    }
                    if (teil == Umzug.Teil.AUFGABEN && daten.personen.isNotEmpty() && !daten.beispiel && eintraege.isNotEmpty()) {
                        Text("Für wen? (geht auch später)", style = MaterialTheme.typography.titleMedium)
                        PersonenWahl(daten.personen, personen, onPersonen)
                    }
                }
                anleitung.weg == Umzug.Weg.LINK -> {
                    OutlinedTextField(
                        value = s.link,
                        onValueChange = { s.link = it },
                        label = { Text("Kalender-Link hier einfügen") },
                        placeholder = { Text("https://… oder webcal://…") },
                        singleLine = true,
                        isError = s.link.isNotBlank() && url == null,
                        supportingText = if (s.link.isNotBlank() && url == null) {
                            { Text("Das sieht nicht nach einem Link aus.") }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (s.link.isBlank()) {
                        OutlinedButton(
                            onClick = { onEinfuegen()?.let { t -> s.link = KalenderLink.finden(t) ?: KalenderLink.finden(t, jeder = true) ?: t.trim() } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { KnopfText("Aus der Zwischenablage einfügen") }
                    }
                    Hinweis("Die Termine kommen einmal herüber. Später noch einmal holen ist kein Problem: Doppelte lässt FamilienZeit weg.")
                }
            }
            anleitung.hinweis?.let { Hinweis(it) }
        }

        Unterleiste {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                when {
                    istListe -> Button(
                        onClick = { onListeUebernehmen(teil, eintraege) },
                        enabled = eintraege.isNotEmpty() && !laeuft,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        if (laeuft) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                        } else {
                            KnopfText(
                                when (eintraege.size) {
                                    0 -> "Erst einfügen"
                                    1 -> "1 übernehmen"
                                    else -> "${eintraege.size} übernehmen"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    anleitung.weg == Umzug.Weg.HANDY -> Button(onClick = onTermineHandy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        KnopfText("Kalender auswählen", style = MaterialTheme.typography.titleMedium)
                    }
                    anleitung.weg == Umzug.Weg.KEINER -> Button(onClick = { s.weiter() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        KnopfText("Verstanden, weiter", style = MaterialTheme.typography.titleMedium)
                    }
                    else -> Button(
                        onClick = { url?.let(onTermineLink) },
                        enabled = url != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { KnopfText("Termine holen", style = MaterialTheme.typography.titleMedium) }
                }
                if (anleitung.weg != Umzug.Weg.KEINER && !s.direkt) {
                    TextButton(onClick = { s.weiter() }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Überspringen") }
                }
            }
        }
    }
}

@Composable
internal fun Anleitung(a: Umzug.Anleitung) {
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.fillMaxWidth().weicherSchatten(form, 3.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("So geht's", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            a.schritte.forEachIndexed { i, schritt ->
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Box(
                        Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(schritt, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(top = 2.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Vorschau(ergebnis: Textliste.Ergebnis, eintraege: List<String>, onWeg: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            when (eintraege.size) {
                0 -> "Nichts erkannt. Steht jede Sache in einer eigenen Zeile?"
                1 -> "1 Eintrag erkannt"
                else -> "${eintraege.size} Einträge erkannt"
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (eintraege.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        val notizen = buildList {
            ergebnis.titel?.let { add("Liste „$it“") }
            if (ergebnis.abgehakt > 0) add(if (ergebnis.abgehakt == 1) "1 abgehakter bleibt weg" else "${ergebnis.abgehakt} abgehakte bleiben weg")
        }
        if (notizen.isNotEmpty()) {
            Text(notizen.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            eintraege.take(40).forEach { e ->
                Surface(
                    onClick = { onWeg(e) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$e, antippen zum Weglassen" },
                ) {
                    Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
                        Spacer(Modifier.width(4.dp))
                        Icon(Symbole.Schliessen, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (eintraege.size > 40) {
            Text("… und ${eintraege.size - 40} weitere", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------- Ende ----------------

@Composable
private fun Ende(laeuft: Boolean, onRueckgaengig: () -> Unit, onFertig: () -> Unit) {
    val s = UmzugStand
    val groesse = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { groesse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    val zeilen = buildList {
        if (s.termine > 0) add(if (s.termine == 1) "1 Termin" else "${s.termine} Termine")
        if (s.einkaufIds.isNotEmpty()) add(if (s.einkaufIds.size == 1) "1 Sache auf der Einkaufsliste" else "${s.einkaufIds.size} Sachen auf der Einkaufsliste")
        if (s.aufgabenIds.isNotEmpty()) add(if (s.aufgabenIds.size == 1) "1 Aufgabe" else "${s.aufgabenIds.size} Aufgaben")
    }
    Mitte(
        Symbole.Haken,
        if (zeilen.isEmpty()) "Nichts übernommen" else "Geschafft!",
        if (zeilen.isEmpty()) "Du kannst es jederzeit noch einmal versuchen." else zeilen.joinToString("\n"),
        symbolGroesse = groesse.value,
    ) {
        Button(onClick = onFertig, enabled = !laeuft, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            KnopfText("Fertig", style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = { s.neu() }, enabled = !laeuft, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Noch etwas importieren") }
        if (s.einkaufIds.isNotEmpty() || s.aufgabenIds.isNotEmpty()) {
            TextButton(onClick = onRueckgaengig, enabled = !laeuft, modifier = Modifier.heightIn(min = 48.dp)) {
                KnopfText("Listen rückgängig machen", textAlign = TextAlign.Center)
            }
        }
    }
}

// ---------------- Bausteine ----------------

@Composable
private fun Frage(titel: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun Hinweis(text: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
    }
}
