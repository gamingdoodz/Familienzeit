package de.gamingdoodz.familienzeit.ui.heute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.gestalten.ANPASSEN_TITEL
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.speicherfrage
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.hilfe.Seitentipp
import de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund
import de.gamingdoodz.familienzeit.ui.listen.ListenKopf
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Was auf der Startseite angetippt werden kann. */
class HeuteZiele(
    val onKachel: (Kachel) -> Unit = {},
    val onMonat: () -> Unit = {},
    val onTermin: (Termin, LocalDate) -> Unit = { _, _ -> },
    /** Einkaufssache abhaken oder zurückholen, null = darf nicht. */
    val onEinkauf: ((String, Boolean) -> Unit)? = null,
    val onAufgabe: (Pflicht, Boolean) -> Unit = { _, _ -> },
)

private val DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)

/** Was gerade angepasst, aber noch nicht gespeichert ist: die Bausteine und ob die App hier beginnt. */
private data class Seitenentwurf(val seite: Startseite, val beginnt: Boolean)

/** Übersteht auch, dass Android die App im Hintergrund beendet. */
private val ENTWUERFE = listSaver<List<Seitenentwurf>, String>(
    save = { l -> l.map { (if (it.beginnt) "1" else "0") + it.seite.json() } },
    restore = { l -> l.mapNotNull { t -> Startseite.aus(t.drop(1))?.let { Seitenentwurf(it, t[0] == '1') } } },
)

/**
 * Startseite „Heute“ aus Bausteinen. Bearbeitet wird direkt auf der Seite, wie Widgets auf dem Startbildschirm: lange
 * drücken, dann verschieben oder an den Griffen größer ziehen. Alles geht auch mit Knöpfen. Es gilt erst mit „Speichern“.
 */
@Composable
fun HeuteBildschirm(
    d: HeuteDaten,
    gespeichert: Startseite,
    lage: Lage,
    versteckt: Set<Kachel>,
    ziele: HeuteZiele,
    onAendern: (Startseite) -> Unit,
    onZurueck: (() -> Unit)?,
    /** Fragt mit Kinderschutz erst nach der PIN. */
    mitPin: (() -> Unit) -> Unit = { it() },
    /** Beginnt die App mit dieser Seite? */
    istStart: Boolean = false,
    /** Als Startseite setzen oder nicht mehr; gibt zurück, was dafür aus der Leiste musste. */
    onStart: (Boolean) -> Kachel? = { null },
    /** Diese Seite als Widget auf den Startbildschirm, null = geht hier nicht. */
    onWidget: (() -> Unit)? = null,
    /** Hinweis, solange die Verbindung fehlt. */
    offline: String? = null,
) {
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val meldung = remember { SnackbarHostState() }
    var bearbeiten by rememberSaveable { mutableStateOf(false) }
    var wahl by rememberSaveable { mutableStateOf<Int?>(null) }
    var einstellen by rememberSaveable { mutableStateOf<Int?>(null) }
    var dazu by rememberSaveable { mutableStateOf(false) }
    // Hinten der jetzige Stand, davor die Schritte für „Rückgängig“. Leer = nichts geändert
    var entwuerfe by rememberSaveable(stateSaver = ENTWUERFE) { mutableStateOf(emptyList<Seitenentwurf>()) }
    val anfang = Seitenentwurf(gespeichert, istStart)
    val stand = entwuerfe.lastOrNull() ?: anfang
    val seite = stand.seite
    val merke: (Seitenentwurf) -> Unit = { neu -> if (neu != stand) entwuerfe = (entwuerfe.ifEmpty { listOf(anfang) } + neu).takeLast(30) }
    val setze: (Startseite) -> Unit = { merke(stand.copy(seite = it)) }
    val sage: (String) -> Unit = { t -> scope.launch { meldung.currentSnackbarData?.dismiss(); meldung.showSnackbar(t) } }
    val beenden: (Startseite) -> Unit = { bleibt ->
        bearbeiten = false
        wahl = null
        einstellen = null
        dazu = false
        entwuerfe = emptyList()
        // Erst jetzt: bis hierher konnte „Rückgängig“ ein Bild noch brauchen
        Startbilder.aufraeumen(context, bleibt)
    }
    val speichern = {
        if (seite != gespeichert) onAendern(seite)
        if (stand.beginnt != istStart) onStart(stand.beginnt)?.let { sage("„${it.titel}“ steht jetzt unter „Alle Funktionen“.") }
        beenden(seite)
    }
    val verlassen = speicherfrage(aktiv = bearbeiten, geaendert = bearbeiten && stand != anfang, onSpeichern = speichern, onVerwerfen = { beenden(gespeichert) })
    val geht = seite.bausteine.filter { it.art.geht(lage, versteckt) }
        .map { b -> if (b.kacheln.isEmpty()) b else b.copy(kacheln = b.kacheln.filter { it.geht(lage) && it !in versteckt }) }
    val scroll = rememberScrollState()

    if (dazu) {
        BackHandler { dazu = false }
        BausteinDazu(d, lage, versteckt, seite, onZurueck = { dazu = false }) { art ->
            haptik.fertig()
            val (neu, nr) = seite.mit(art, kacheln = if (art == Bausteinart.KNOEPFE) Startseite.KNOEPFE.filter { it.geht(lage) && it !in versteckt } else emptyList())
            setze(neu)
            dazu = false
            wahl = nr
            // Eigenes braucht gleich einen Inhalt
            if (art.eigener) einstellen = nr
            scope.launch {
                delay(300)
                scroll.animateScrollTo(scroll.maxValue)
            }
        }
        return
    }
    if (bearbeiten) BackHandler { if (wahl != null) wahl = null else verlassen {} }
    seite.finde(einstellen)?.let { b ->
        BausteinBlatt(b, d, lage, versteckt, onAendern = { neu -> setze(seite.aendern(b.nr) { neu }) }, onWeg = { einstellen = null })
    }

    // Gerade Abgehaktes bleibt kurz mit Haken stehen, dann verschwindet es
    val abgehakt = remember { mutableStateMapOf<String, Boolean>() }
    val abhaken: (Zeile) -> Unit = abhaken@{ z ->
        val id = z.haken ?: return@abhaken
        if (id in abgehakt) return@abhaken
        abgehakt[id] = true
        haptik.fertig()
        fun tun(an: Boolean) = if (z.pflicht != null) ziele.onAufgabe(z.pflicht, an) else ziele.onEinkauf?.invoke(id, an)
        scope.launch {
            delay(500)
            tun(true)
            meldung.currentSnackbarData?.dismiss()
            launch { delay(400); abgehakt.remove(id) }
            if (meldung.showSnackbar("„${z.titel}“ ist erledigt.", actionLabel = "Rückgängig") == SnackbarResult.ActionPerformed) tun(false)
        }
    }

    // Verschieben: der Finger gehört der ganzen Seite, dann reißt der Zug nicht ab, wenn sich etwas ändert
    val orte = remember { mutableStateMapOf<Int, Rect>() }
    var flaeche by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var gezogen by remember { mutableStateOf<Int?>(null) }
    var gedrueckt by remember { mutableStateOf(false) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    // Erst nach einer Bewegung mitrollen, sonst liefe die Seite schon beim Drücken am Rand los
    var bewegt by remember { mutableStateOf(false) }
    val ziel = if (gezogen == null) null else orte.entries.firstOrNull { it.key != gezogen && it.value.contains(finger) }?.key
    val beginnen by rememberUpdatedState { o: Offset ->
        val nr = orte.entries.firstOrNull { it.value.contains(o) }?.key
        if (nr != null) {
            gedrueckt = true
            bewegt = false
            haptik.deutlich()
            if (bearbeiten) {
                wahl = nr
                finger = o
                gezogen = nr
            } else {
                mitPin {
                    bearbeiten = true
                    wahl = nr
                    if (gedrueckt) {
                        finger = o
                        gezogen = nr
                    }
                }
            }
        }
    }
    val loslassen by rememberUpdatedState { ab: Boolean ->
        val von = gezogen
        if (!ab && von != null && ziel != null) {
            haptik.tippen()
            setze(seite.ziehen(von, ziel))
        }
        gezogen = null
        gedrueckt = false
    }
    // Der Gewählte bleibt im Blick, auch wenn er gerade verschoben oder größer wurde
    val luft = with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(wahl, seite) {
        delay(80)
        val r = orte[wahl ?: return@LaunchedEffect] ?: return@LaunchedEffect
        if (gezogen != null || r.top >= scroll.value && r.bottom <= scroll.value + scroll.viewportSize) return@LaunchedEffect
        scroll.animateScrollTo((r.top - luft).toInt().coerceAtLeast(0))
    }
    val rand = with(LocalDensity.current) { 90.dp.toPx() }
    LaunchedEffect(gezogen != null) {
        // Am oberen und unteren Rand rollt die Seite mit
        while (gezogen != null) {
            delay(16)
            val y = finger.y - scroll.value
            val um = when {
                !bewegt -> 0f
                y < rand -> -14f
                y > scroll.viewportSize - rand -> 14f
                else -> 0f
            }
            if (um != 0f) finger += Offset(0f, scroll.scrollBy(um))
        }
    }

    val grosseSchrift = LocalDensity.current.fontScale > 1.6f
    val platz = if (doppelt()) 4 else 2
    val quer = niedrig()
    val panel: @Composable (Modifier) -> Unit = { m ->
        Bearbeitungsleiste(
            seite.finde(wahl), geht, m,
            onSchieben = { um ->
                // Über das hinweg, was hier gerade nicht geht und darum fehlt
                val i = geht.indexOfFirst { it.nr == wahl }
                geht.getOrNull(i + um)?.let { setze(seite.ziehen(geht[i].nr, it.nr)); haptik.tippen() }
            },
            onAendern = { haptik.tippen(); einstellen = wahl },
            onWeg = {
                val b = seite.finde(wahl)
                if (b != null) {
                    haptik.tippen()
                    setze(seite.ohne(b.nr))
                    wahl = null
                    sage("„${b.art.titel}“ ist weg. Mit dem Pfeil oben holst du ihn zurück.")
                }
            },
            onDazu = { haptik.tippen(); dazu = true },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = seitenGrund(),
        snackbarHost = { SnackbarHost(meldung) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                if (bearbeiten) {
                    BearbeitenKopf(
                        zurueckMoeglich = entwuerfe.size > 1,
                        onRueckgaengig = {
                            haptik.tippen()
                            entwuerfe = entwuerfe.dropLast(1)
                            wahl = null
                        },
                        onSpeichern = { haptik.fertig(); speichern() },
                        onZurueck = { haptik.tippen(); verlassen {} },
                    )
                } else {
                    ListenKopf(DATUM.format(d.heute), HEUTE_TITEL, onZurueck, offline, Seitentipp.HEUTE.takeIf { Startseite.sichtbar(geht, d::leer).isNotEmpty() })
                }
            }
        },
        bottomBar = { if (bearbeiten && !quer) panel(Modifier.fillMaxWidth()) },
    ) { innen ->
        Row(Modifier.padding(innen).fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { flaeche = it }
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { beginnen(it) },
                                onDrag = { e, weg -> e.consume(); finger += weg; bewegt = true },
                                onDragEnd = { loslassen(false) },
                                onDragCancel = { loslassen(true) },
                            )
                        },
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val zeigen = if (bearbeiten) geht else Startseite.sichtbar(geht, d::leer)
                        if (zeigen.isEmpty() && !bearbeiten) NichtsLos(geht.isEmpty())
                        Startseite.reihen(zeigen, platz, halb = !grosseSchrift).forEach { reihe ->
                            key(reihe.first().nr) {
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    reihe.forEach { b ->
                                        key(b.nr) {
                                            androidx.compose.runtime.DisposableEffect(b.nr) { onDispose { orte.remove(b.nr) } }
                                            val gewicht = if (b.breit && platz == 4 && reihe.size > 1) 2f else 1f
                                            Box(
                                                Modifier.weight(gewicht).fillMaxHeight()
                                                    .onGloballyPositioned { o -> flaeche?.takeIf { it.isAttached }?.let { orte[b.nr] = it.localBoundingBoxOf(o) } }
                                                    .alpha(if (gezogen == b.nr) 0.35f else 1f),
                                            ) {
                                                BausteinKarte(
                                                    b, d, ziele.takeIf { !bearbeiten && !gedrueckt }, abgehakt.keys, abhaken,
                                                    halb = !b.breit && (reihe.size > 1 || bearbeiten && !grosseSchrift),
                                                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                                    bearbeiten = bearbeiten,
                                                )
                                                if (bearbeiten) {
                                                    Rahmen(
                                                        b, gewaehlt = wahl == b.nr, ziel = ziel == b.nr,
                                                        onWahl = { haptik.tippen(); wahl = b.nr.takeIf { it != wahl } },
                                                        onBreit = { an -> haptik.deutlich(); setze(seite.aendern(b.nr) { it.copy(breit = an) }) },
                                                        onGroesse = { um ->
                                                            val neu = Groesse.entries.getOrNull(b.groesse.ordinal + um)
                                                            if (neu != null) { haptik.deutlich(); setze(seite.aendern(b.nr) { it.copy(groesse = neu) }) }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    // Beim Bearbeiten sieht man, dass neben einem halben Baustein noch Platz ist
                                    if (bearbeiten && !grosseSchrift && reihe.size == 1 && !reihe[0].breit) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        if (bearbeiten) {
                            StartSchalter(stand.beginnt) { an -> haptik.tippen(); merke(stand.copy(beginnt = an)) }
                            if (onWidget != null) {
                                Fussknopf(Symbole.Widget, "Als Widget ablegen", Modifier.fillMaxWidth().padding(top = 4.dp)) { haptik.tippen(); onWidget() }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Fussknopf(Symbole.Stift, "Anpassen", Modifier.weight(1f)) { haptik.tippen(); mitPin { bearbeiten = true } }
                                if (!istStart) {
                                    Fussknopf(Symbole.Haus, "Als Startseite", Modifier.weight(1f)) {
                                        haptik.tippen()
                                        mitPin {
                                            val weg = onStart(true)
                                            sage("Die App beginnt jetzt mit dieser Seite." + if (weg != null) " „${weg.titel}“ steht unter „Alle Funktionen“." else "")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val b = seite.finde(gezogen)
                    if (b != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset {
                                    val halb = 32.dp.toPx()
                                    IntOffset((finger.x - halb).roundToInt(), (finger.y - halb * 2.6f).roundToInt())
                                }
                                .size(64.dp)
                                .weicherSchatten(CircleShape, 12.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .clearAndSetSemantics {},
                        ) { Icon(b.art.symbol, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp)) }
                    }
                }
            }
            // Quer ist wenig Höhe: die Knöpfe stehen daneben
            if (bearbeiten && quer) panel(Modifier.width(260.dp).fillMaxHeight().verticalScroll(rememberScrollState()))
        }
    }
}

@Composable
private fun BearbeitenKopf(zurueckMoeglich: Boolean, onRueckgaengig: () -> Unit, onSpeichern: () -> Unit, onZurueck: () -> Unit) {
    val quer = niedrig()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = if (quer) 4.dp else 12.dp, bottom = if (quer) 4.dp else 8.dp).heightIn(min = 56.dp),
    ) {
        IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
        BegrenzteSchrift(1.4f) {
            KnopfText(
                ANPASSEN_TITEL, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Start, maxLines = 1,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        IconButton(onClick = onRueckgaengig, enabled = zurueckMoeglich) { Icon(Symbole.Zurueckholen, contentDescription = "Rückgängig") }
        BegrenzteSchrift(1.4f) { Button(onClick = onSpeichern, contentPadding = PaddingValues(horizontal = 16.dp)) { KnopfText("Speichern") } }
    }
}

/** Rahmen beim Bearbeiten: Antippen wählt aus, am gewählten sitzen rechts und unten Griffe zum Ziehen. */
@Composable
private fun BoxScope.Rahmen(b: Baustein, gewaehlt: Boolean, ziel: Boolean, onWahl: () -> Unit, onBreit: (Boolean) -> Unit, onGroesse: (Int) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.extraLarge
    Box(
        Modifier
            .matchParentSize()
            .clip(form)
            .then(if (ziel) Modifier.background(schema.primary.copy(alpha = 0.18f)) else Modifier)
            .border(if (gewaehlt || ziel) 3.dp else 1.dp, if (gewaehlt || ziel) schema.primary else schema.outlineVariant, form)
            .clickable(role = Role.Button, onClickLabel = "auswählen", onClick = onWahl)
            .semantics { contentDescription = b.name; selected = gewaehlt },
    )
    if (!gewaehlt) return
    val breitJetzt by rememberUpdatedState(b.breit)
    val breit by rememberUpdatedState(onBreit)
    val groesse by rememberUpdatedState(onGroesse)
    if (b.art.halbMoeglich) {
        Griff(
            Modifier.align(Alignment.CenterEnd).offset(x = 14.dp).pointerInput(b.nr) {
                var weg = 0f
                detectDragGestures(onDragStart = { weg = 0f }) { e, um ->
                    e.consume()
                    weg += um.x
                    if (abs(weg) > 36.dp.toPx() && weg > 0 != breitJetzt) {
                        breit(weg > 0)
                        weg = 0f
                    }
                }
            },
        )
    }
    if (b.art.groessen) {
        Griff(
            Modifier.align(Alignment.BottomCenter).offset(y = 14.dp).pointerInput(b.nr) {
                var weg = 0f
                detectDragGestures(onDragStart = { weg = 0f }) { e, um ->
                    e.consume()
                    weg += um.y
                    if (abs(weg) > 40.dp.toPx()) {
                        groesse(if (weg > 0) 1 else -1)
                        weg = 0f
                    }
                }
            },
        )
    }
}

/** Runder Griff mit großer Fläche für den Finger. Für den Bildschirmleser stumm: „Ändern“ kann dasselbe. */
@Composable
private fun Griff(modifier: Modifier) {
    val schema = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(44.dp).clearAndSetSemantics {}) {
        Box(Modifier.size(20.dp).background(schema.primary, CircleShape).border(3.dp, kartenFarbe(), CircleShape))
    }
}

/** Unten beim Bearbeiten: was man mit dem Gewählten machen kann, sonst kurz, wie es geht. */
@Composable
private fun Bearbeitungsleiste(
    b: Baustein?,
    alle: List<Baustein>,
    modifier: Modifier,
    onSchieben: (Int) -> Unit,
    onAendern: () -> Unit,
    onWeg: () -> Unit,
    onDazu: () -> Unit,
) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (b == null) {
            Text(
                "Antippen und ändern. Zum Verschieben lange drücken und ziehen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            Text(
                b.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            val i = alle.indexOfFirst { it.nr == b.nr }
            BegrenzteSchrift(1.3f) {
                Row(Modifier.fillMaxWidth()) {
                    Tun(Symbole.Hoch, "Nach oben", i > 0) { onSchieben(-1) }
                    Tun(Symbole.Runter, "Nach unten", i in 0 until alle.lastIndex) { onSchieben(1) }
                    Tun(Symbole.Stift, "Ändern", true, onAendern)
                    Tun(Symbole.Loeschen, "Entfernen", true, onWeg)
                }
            }
        }
        FilledTonalButton(onClick = onDazu, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
            Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            KnopfText("Baustein dazu", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Tun(symbol: ImageVector, titel: String, an: Boolean, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = an, role = Role.Button, onClick = onClick)
            .alpha(if (an) 1f else 0.38f)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp, horizontal = 2.dp),
    ) {
        Icon(symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        KnopfText(titel, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StartSchalter(an: Boolean, onAendern: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .toggleable(an, role = Role.Switch, onValueChange = onAendern)
            .heightIn(min = 60.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Mit dieser Seite beginnen", style = MaterialTheme.typography.titleMedium)
            Text("Sie steht dann unten ganz links.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = an, onCheckedChange = null)
    }
}

@Composable
internal fun Fussknopf(symbol: ImageVector, titel: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        Icon(symbol, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        BegrenzteSchrift(1.4f) { KnopfText(titel, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun NichtsLos(leereSeite: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 40.dp),
    ) {
        Icon(Symbole.Sonne, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(12.dp))
        Text(if (leereSeite) "Noch nichts auf der Seite" else "Heute steht nichts an", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            if (leereSeite) "Unter „Anpassen“ suchst du aus, was hier stehen soll." else "Sobald es Termine, Aufgaben oder Einkäufe gibt, siehst du sie hier.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
