package de.gamingdoodz.familienzeit.ui.gestalten

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import de.gamingdoodz.familienzeit.ui.einstellungen.DESIGN_TITEL
import androidx.compose.material3.rememberModalBottomSheetState
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import org.json.JSONObject
import androidx.compose.ui.text.style.TextAlign

/** Was gerade angepasst, aber noch nicht gespeichert ist. */
private data class Entwurf(val gestaltung: Gestaltung, val grossRuhig: Boolean, val ansicht: FertigeAnsicht? = null) {
    fun json(): String = JSONObject().put("g", gestaltung.json()).put("gross", grossRuhig).put("ansicht", ansicht?.name ?: "").toString()

    companion object {
        fun aus(text: String): Entwurf? = runCatching {
            val o = JSONObject(text)
            Entwurf(Gestaltung.aus(o.getString("g"))!!, o.getBoolean("gross"), FertigeAnsicht.entries.firstOrNull { it.name == o.getString("ansicht") })
        }.getOrNull()
    }
}

/** Übersteht auch, dass Android die App im Hintergrund beendet. */
private val ENTWUERFE = listSaver<List<Entwurf>, String>(save = { l -> l.map { it.json() } }, restore = { l -> l.mapNotNull { Entwurf.aus(it) } })

/** Was gerade ausgewählt ist oder gezogen wird: ein Platz der Leiste (auch ein leerer) oder eine Kachel. */
private sealed interface Teil {
    data class Leistenplatz(val an: Int) : Teil
    data class Funktion(val kachel: Kachel) : Teil
}

/** Merkt, wo Plätze und Kacheln liegen, und was gerade am Finger hängt. */
@Stable
private class Ziehen {
    val orte = mutableStateMapOf<Teil, Rect>()
    var gezogen by mutableStateOf<Teil?>(null)
    var finger by mutableStateOf(Offset.Zero)

    /** Teil unter dem Finger, nicht das gezogene selbst. */
    val ueber: Teil? get() = if (gezogen == null) null else orte.entries.firstOrNull { it.key != gezogen && it.value.contains(finger) }?.key
}

/**
 * Leiste, Ordner und Kacheln selbst einrichten. Alles geht mit sichtbaren Knöpfen (antippen, dann wählen) und
 * zusätzlich durch Ziehen. Es gilt erst mit „Speichern“ und nur auf diesem Handy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnpassenBildschirm(
    gespeichert: Gestaltung,
    lage: Lage,
    /** null = zurücksetzen. */
    onAendern: (Gestaltung?) -> Unit,
    onZurueck: () -> Unit,
    /** Dorthin führt „Zurücksetzen“. */
    uebliche: Gestaltung = Gestaltung.standard(),
    /** Zu einer fertigen Ansicht gehört auch die Seite „Heute“. */
    onSeiteDazu: (FertigeAnsicht) -> Unit = {},
    /** Große Schrift und ruhige Farben, gleich hier umschaltbar. */
    grossRuhig: Boolean = false,
    onGrossRuhig: (Boolean) -> Unit = {},
    /** Die Seite „Design“, mit eigenem „Speichern“. Bekommt, wie es zurückgeht. */
    design: (@Composable (() -> Unit) -> Unit)? = null,
    /** Für die Bilder: diese Kachel ist schon ausgewählt oder dieser Ordner offen. */
    startKachel: Kachel? = null,
    startOrdner: Int? = null,
    startSeite: AnpassSeite? = null,
) {
    // Angepasst wird ein Entwurf: hinten der jetzige Stand, davor die Schritte für „Rückgängig“. Leer = nichts geändert
    var entwuerfe by rememberSaveable(stateSaver = ENTWUERFE) { mutableStateOf(emptyList<Entwurf>()) }
    var ordnerNr by rememberSaveable { mutableStateOf(startOrdner) }
    var seite by rememberSaveable { mutableStateOf(startSeite) }
    var imDesign by rememberSaveable { mutableStateOf(false) }
    // „Design“ gilt sofort nach dem Speichern. Der Entwurf hier darf „Groß und ruhig“ dann nicht wieder umstellen
    var bekannt by rememberSaveable { mutableStateOf(grossRuhig) }
    if (bekannt != grossRuhig) {
        entwuerfe = entwuerfe.map { it.copy(grossRuhig = grossRuhig) }
        bekannt = grossRuhig
    }
    val anfang = Entwurf(gespeichert, grossRuhig)
    val stand = entwuerfe.lastOrNull() ?: anfang
    val gestaltung = stand.gestaltung
    val beenden = {
        entwuerfe = emptyList()
        ordnerNr = null
        seite = null
    }
    val speichern = {
        if (gestaltung != gespeichert) onAendern(gestaltung.takeIf { it != uebliche })
        stand.ansicht?.let(onSeiteDazu)
        if (stand.grossRuhig != grossRuhig) onGrossRuhig(stand.grossRuhig)
        beenden()
    }
    val verlassen = speicherfrage(
        aktiv = true,
        geaendert = stand != anfang,
        onSpeichern = speichern,
        onVerwerfen = beenden,
    )
    BackHandler { verlassen(onZurueck) }
    // Was auf diesem Handy nicht geht (zum Beispiel für Kinder), würde hier unsichtbar Plätze belegen
    val g = remember(gestaltung, lage) {
        gestaltung.copy(leiste = gestaltung.leiste.mapNotNull { p ->
            when (p) {
                is Einzeln -> p.takeIf { it.kachel.geht(lage) }
                is Ordner -> p.copy(inhalt = p.inhalt.filter { it.geht(lage) })
            }
        })
    }
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val meldung = remember { SnackbarHostState() }
    var wahl by remember { mutableStateOf<Teil?>(startKachel?.let { Teil.Funktion(it) }) }
    var liste by remember { mutableStateOf<Auswahl?>(null) }
    var blatt: Pair<String, List<Aktion>>? = null
    // Jede Änderung lässt sich zurücknehmen, solange die Seite offen ist
    val merke: (Entwurf) -> Unit = { neu -> if (neu != stand) entwuerfe = (entwuerfe.ifEmpty { listOf(anfang) } + neu).takeLast(30) }
    val aendern: (Gestaltung) -> Unit = { merke(stand.copy(gestaltung = it)) }
    val setze: (Gestaltung) -> Unit = { haptik.tippen(); aendern(it) }
    val sage: (String) -> Unit = { t -> scope.launch { meldung.currentSnackbarData?.dismiss(); meldung.showSnackbar(t) } }

    val ordner = ordnerNr?.let { g.ordner(it) }
    if (imDesign && design != null) {
        design { imDesign = false }
    } else if (ordner != null) {
        BackHandler { ordnerNr = null }
        OrdnerSeite(
            ordner,
            onAendern = { neu -> aendern(g.aendern(ordner.nr) { neu }) },
            onDazu = {
                liste = kachelWahl("Was soll in den Ordner?", Kachel.waehlbar.filter { it.geht(lage) && it !in ordner.inhalt }) { k ->
                    setze(g.inOrdner(k, ordner.nr))
                }
            },
            onAufloesen = {
                ordnerNr = null
                wahl = null
                setze(g.ohneOrdner(ordner.nr))
            },
            onFertig = { ordnerNr = null },
        )
    } else if (seite != null) {
        AnpassUnterseite(
            seite!!, g, lage,
            onAendern = { wahl = null; aendern(it) },
            onFertigeAnsicht = { wahl = null; merke(stand.copy(gestaltung = it.auf(g), ansicht = it)); sage("Zum Behalten oben „Speichern“ tippen.") },
            stand.grossRuhig, { merke(stand.copy(grossRuhig = it)) },
            onZurueck = { seite = null },
        )
    } else {
        val neuerOrdner = {
            val neu = g.mitOrdner()
            if (neu == null) sage("Die Leiste ist voll. Tippe einen Platz an und wähle „Ordner daraus machen“.")
            else {
                setze(neu.first)
                wahl = null
                ordnerNr = neu.second
            }
        }
        val aktionen: List<Aktion> = when (val w = wahl) {
            null -> emptyList()
            is Teil.Leistenplatz -> {
                val p = g.leiste.getOrNull(w.an)
                buildList {
                    if (p != null && g.leiste.size > 1) {
                        if (w.an > 0) add(Aktion(Symbole.Zurueck, "Weiter nach links") { setze(g.tauschen(w.an, w.an - 1)); wahl = Teil.Leistenplatz(w.an - 1) })
                        if (w.an < g.leiste.lastIndex) add(Aktion(Symbole.Rechts, "Weiter nach rechts") { setze(g.tauschen(w.an, w.an + 1)); wahl = Teil.Leistenplatz(w.an + 1) })
                    }
                    when (p) {
                        is Einzeln -> {
                            add(Aktion(Symbole.OrdnerPlus, "Ordner daraus machen", "Für mehrere Funktionen auf einem Platz") {
                                g.zuOrdner(w.an)?.let { (neu, nr) -> setze(neu); wahl = null; ordnerNr = nr }
                            })
                            add(Aktion(Symbole.MinusKreis, "Aus der Leiste nehmen", "Steht dann wieder bei den Kacheln") { setze(g.heraus(p.kachel)); wahl = null })
                        }
                        is Ordner -> add(Aktion(Symbole.Stift, "Ordner bearbeiten", "Name, Symbol und Inhalt") { wahl = null; ordnerNr = p.nr })
                        null -> Unit
                    }
                }
            }
            is Teil.Funktion -> buildList {
                val k = w.kachel
                if (k in g.versteckt) {
                    add(Aktion(Symbole.Auge, "Einblenden", "Steht wieder in „$ALLE_FUNKTIONEN_TITEL“") { setze(g.zeigen(k)); wahl = null })
                    return@buildList
                }
                add(Aktion(Symbole.PlusKreis, "Unten in die Leiste legen", "Immer mit einem Tipp da") {
                    if (!g.voll) {
                        setze(g.inLeiste(k))
                        wahl = null
                    } else {
                        wahl = null
                        liste = platzWahl("Die Leiste ist voll. Mit welchem Platz tauschen?", g.leiste) { an -> setze(g.aufPlatz(k, an)) }
                    }
                })
                val reihe = k.gruppe?.let { g.kacheln(it, lage) }.orEmpty()
                val i = reihe.indexOf(k)
                if (i > 0) add(Aktion(Symbole.Zurueck, "Weiter nach vorn", "Vor „${reihe[i - 1].titel}“") { setze(g.kachelNeben(k, reihe[i - 1], false, lage)) })
                if (i in 0 until reihe.lastIndex) add(Aktion(Symbole.Rechts, "Weiter nach hinten", "Hinter „${reihe[i + 1].titel}“") { setze(g.kachelNeben(k, reihe[i + 1], true, lage)) })
                if (k != Kachel.KALENDER) add(Aktion(Symbole.AugeZu, "Ausblenden", "Kommt jederzeit zurück") { setze(g.verstecken(k)); wahl = null })
            }
        }
        val titel = when (val w = wahl) {
            is Teil.Leistenplatz -> g.leiste.getOrNull(w.an)?.let { if (it is Ordner) "Ordner „${it.titel}“" else it.inhalt.first().titel }
            is Teil.Funktion -> w.kachel.titel
            null -> null
        }
        if (titel != null && aktionen.isNotEmpty()) blatt = titel to aktionen
        val ziehen = remember { Ziehen() }
        val fallen: (Teil, Teil?) -> Unit = { was, ziel ->
            val quelle = (was as? Teil.Leistenplatz)?.let { g.leiste.getOrNull(it.an) }
            val k = (was as? Teil.Funktion)?.kachel ?: (quelle as? Einzeln)?.kachel
            val neu = when (ziel) {
                is Teil.Leistenplatz -> when {
                    ziel.an >= g.leiste.size -> if (k != null) g.inLeiste(k) else (was as Teil.Leistenplatz).let { g.copy(leiste = g.leiste.toMutableList().apply { add(removeAt(it.an)) }) }
                    k != null -> g.aufPlatz(k, ziel.an)
                    else -> g.tauschen((was as Teil.Leistenplatz).an, ziel.an)
                }
                is Teil.Funktion -> when {
                    k == null -> g
                    quelle != null -> g.heraus(k)
                    k in g.versteckt -> g.zeigen(k)
                    else -> {
                        val reihe = k.gruppe?.let { g.kacheln(it, lage) }.orEmpty()
                        g.kachelNeben(k, ziel.kachel, dahinter = reihe.indexOf(k) < reihe.indexOf(ziel.kachel), lage)
                    }
                }
                null -> g
            }
            if (neu != g) {
                setze(neu)
                wahl = null
            } else if (ziel is Teil.Leistenplatz && g.leiste.getOrNull(ziel.an) is Ordner && k != null) {
                sage("In einen Ordner passen $IM_ORDNER Funktionen.")
            }
        }
        val jetztFallen by rememberUpdatedState(fallen)
        var ecke by remember { mutableStateOf(Offset.Zero) }

        Box(Modifier.fillMaxSize().onGloballyPositioned { ecke = it.positionInWindow() }) {
        val leiste: @Composable (Modifier) -> Unit = { m ->
            LeisteBearbeiten(g, (wahl as? Teil.Leistenplatz)?.an, ziehen, { a, b -> jetztFallen(a, b) }, m) { an ->
                haptik.tippen()
                if (an < g.leiste.size) {
                    wahl = Teil.Leistenplatz(an)
                } else {
                    wahl = null
                    liste = kachelWahl("Was soll in die Leiste?", Kachel.waehlbar.filter { it.geht(lage) && it !in g.inDerLeiste }, onOrdner = neuerOrdner) { k -> setze(g.inLeiste(k)) }
                }
            }
        }
        Scaffold(
            snackbarHost = { SnackbarHost(meldung) },
            // Wie im Kalender unten; quer und auf Tablets steht sie links neben den Kacheln
            bottomBar = {
                if (!niedrig() && !doppelt()) leiste(Modifier.weicherSchatten(RectangleShape, 12.dp).background(kartenFarbe()).navigationsRand())
            },
            topBar = {
                TopAppBar(
                    title = { BegrenzteSchrift(1.1f) { KnopfText(ANPASSEN_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start, modifier = Modifier.semantics { heading() }) } },
                    navigationIcon = { IconButton(onClick = { verlassen(onZurueck) }) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                    actions = {
                        IconButton(
                            onClick = {
                                haptik.tippen()
                                wahl = null
                                entwuerfe = entwuerfe.dropLast(1)
                            },
                            enabled = entwuerfe.size > 1,
                        ) { Icon(Symbole.Zurueckholen, contentDescription = "Rückgängig") }
                        BegrenzteSchrift(1.4f) {
                            Button(onClick = { haptik.fertig(); speichern(); onZurueck() }, modifier = Modifier.padding(end = 12.dp)) { KnopfText("Speichern") }
                        }
                    },
                )
            },
        ) { innen ->
            val quer = niedrig() || doppelt()
            // Design und fertige Ansichten zuerst: das wollen die meisten ändern
            val kopf: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (design != null) Kopfknopf(Symbole.Sonne, DESIGN_TITEL, Modifier.weight(1f)) { haptik.tippen(); wahl = null; imDesign = true }
                        Kopfknopf(Symbole.Vorlage, AnpassSeite.FERTIG.titel, Modifier.weight(1f)) { haptik.tippen(); wahl = null; seite = AnpassSeite.FERTIG }
                    }
                    Text(
                        "Tippe an, was du ändern möchtest. Oder drücke lange und zieh es an seinen Platz.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
                    )
                }
            }
            val kacheln: @Composable (Modifier) -> Unit = { m ->
                Column(m.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                    if (!quer) kopf(Modifier)
                    @Composable
                    fun Teilkachel(k: Kachel, mm: Modifier, blass: Boolean) {
                        val t = Teil.Funktion(k)
                        val an = wahl == t || ziehen.ueber == t
                        FunktionsKachel(
                            k,
                            modifier = mm.ziehbar(t, ziehen) { a, b -> jetztFallen(a, b) }
                                .alpha(if (ziehen.gezogen == t) 0.3f else if (blass) 0.6f else 1f),
                            mehr = (if (an) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
                                .semantics { selected = wahl == t },
                            antippbar = ziehen.gezogen != t,
                        ) { haptik.tippen(); wahl = t }
                    }
                    KachelGruppe.entries.forEach { gruppe ->
                        val da = g.kacheln(gruppe, lage)
                        if (da.isNotEmpty()) {
                            GruppenTitel(gruppe.titel)
                            Kachelgitter(da) { k, mm -> Teilkachel(k, mm, blass = false) }
                        }
                    }
                    val weg = g.ausgeblendet(lage)
                    if (weg.isNotEmpty()) {
                        GruppenTitel("Ausgeblendet")
                        Kachelgitter(weg) { k, mm -> Teilkachel(k, mm, blass = true) }
                    }
                    Spacer(Modifier.height(20.dp))
                    Knopfreihe(
                        listOf(
                            Aktion(Symbole.OrdnerPlus, "Neuer Ordner") { neuerOrdner() },
                            Aktion(Symbole.Wiederholen, "Zurücksetzen") {
                                haptik.tippen()
                                wahl = null
                                merke(stand.copy(gestaltung = uebliche, ansicht = null))
                                sage("Zurückgesetzt. Zum Behalten oben „Speichern“ tippen.")
                            },
                        ),
                    )
                    GruppenTitel("Noch mehr anpassen")
                    MehrAnpassen(g) { haptik.tippen(); seite = it }
                }
            }
            if (quer) {
                Row(Modifier.padding(innen).fillMaxSize()) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                        leiste(Modifier.weicherSchatten(MaterialTheme.shapes.large, 6.dp).background(kartenFarbe(), MaterialTheme.shapes.large))
                        Spacer(Modifier.height(12.dp))
                        kopf(Modifier)
                    }
                    kacheln(Modifier.weight(1f))
                }
            } else {
                kacheln(Modifier.padding(innen).fillMaxSize())
            }
        }
        ziehen.gezogen?.let { t ->
            val symbol = when (t) {
                is Teil.Funktion -> t.kachel.symbol
                is Teil.Leistenplatz -> when (val p = g.leiste.getOrNull(t.an)) {
                    is Einzeln -> p.kachel.symbol
                    is Ordner -> p.symbol.symbol
                    null -> null
                }
            } ?: return@let
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        val halb = 32.dp.toPx()
                        // Etwas über dem Finger, sonst verdeckt er es
                        IntOffset((ziehen.finger.x - ecke.x - halb).roundToInt(), (ziehen.finger.y - ecke.y - halb * 1.6f).roundToInt())
                    }
                    .size(64.dp)
                    .weicherSchatten(CircleShape, 12.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .clearAndSetSemantics {},
            ) { Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp)) }
        }
        }
    }

    blatt?.let { (titel, aktionen) -> AktionenBlatt(titel, aktionen) { wahl = null } }
    liste?.let { a ->
        AuswahlDialog(a) { liste = null }
    }
}

/** Lange drücken und ziehen; meldet dabei, wo der Teil liegt. Antippen bleibt daneben möglich. */
private fun Modifier.ziehbar(teil: Teil, stand: Ziehen, an: Boolean = true, onFallen: (Teil, Teil?) -> Unit): Modifier = composed {
    val haptik = rememberHaptik()
    val fallen by rememberUpdatedState(onFallen)
    androidx.compose.runtime.DisposableEffect(teil) { onDispose { stand.orte.remove(teil) } }
    this
        .onGloballyPositioned { stand.orte[teil] = it.boundsInWindow() }
        .then(
            if (!an) Modifier else Modifier.pointerInput(teil) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { o ->
                        haptik.deutlich()
                        stand.finger = (stand.orte[teil]?.topLeft ?: Offset.Zero) + o
                        stand.gezogen = teil
                    },
                    onDrag = { e, weg -> e.consume(); stand.finger += weg },
                    onDragEnd = {
                        val ziel = stand.ueber
                        stand.gezogen = null
                        fallen(teil, ziel)
                    },
                    onDragCancel = { stand.gezogen = null },
                )
            },
        )
}

/** Die Leiste zum Einrichten: vier gleich breite Plätze, leere gestrichelt, in der Mitte der feste Plus. */
@Composable
private fun LeisteBearbeiten(g: Gestaltung, gewaehlt: Int?, ziehen: Ziehen, onFallen: (Teil, Teil?) -> Unit, modifier: Modifier, onPlatz: (Int) -> Unit) {
    val schema = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        repeat(PLAETZE) { an ->
            if (an == PLAETZE / 2) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp).size(48.dp).alpha(0.45f).background(schema.primary, CircleShape)
                        .clearAndSetSemantics { contentDescription = "Plus, bleibt fest in der Mitte" },
                ) { Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(22.dp)) }
            }
            val p = g.leiste.getOrNull(an)
            val teil = Teil.Leistenplatz(an)
            val hell = gewaehlt == an || ziehen.ueber == teil
            val titel = when (p) {
                is Einzeln -> p.kachel.kurz
                is Ordner -> p.titel
                null -> "Frei"
            }
            val sagt = when (p) {
                is Einzeln -> "Platz ${an + 1}: ${p.kachel.titel}"
                is Ordner -> "Platz ${an + 1}: Ordner ${p.titel}, ${p.inhalt.size} Funktionen"
                null -> "Platz ${an + 1} ist frei, antippen zum Belegen"
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .ziehbar(teil, ziehen, an = p != null, onFallen = onFallen)
                    .alpha(if (ziehen.gezogen == teil) 0.3f else 1f)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(enabled = ziehen.gezogen != teil, role = Role.Button) { onPlatz(an) }
                    .clearAndSetSemantics {
                        role = Role.Button
                        contentDescription = sagt
                        selected = gewaehlt == an
                        onClick { onPlatz(an); true }
                    }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
            ) {
                val strich = schema.primary
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(width = 52.dp, height = 36.dp)
                        .background(if (hell) schema.primary else if (p != null) schema.secondaryContainer else kartenFarbe(), CircleShape)
                        .drawBehind {
                            if (p == null && !hell) drawRoundRect(
                                strich, cornerRadius = CornerRadius(size.height / 2),
                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))),
                            )
                        },
                ) {
                    Icon(
                        when (p) { is Einzeln -> p.kachel.symbol; is Ordner -> p.symbol.symbol; null -> Symbole.Plus },
                        contentDescription = null,
                        tint = if (hell) schema.onPrimary else if (p != null) schema.onSecondaryContainer else schema.primary,
                        modifier = Modifier.size(if (p == null) 18.dp else 24.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                BegrenzteSchrift(1.1f) { KnopfText(titel, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

private class Aktion(val symbol: ImageVector, val titel: String, val text: String? = null, val tun: () -> Unit)

/** Blatt von unten: was ausgewählt ist und was man damit machen kann, jeweils mit einem Satz dazu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AktionenBlatt(titel: String, aktionen: List<Aktion>, onWeg: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onWeg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(
                titel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, bottom = 6.dp).semantics { heading() },
            )
            aktionen.forEach { a ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable(role = Role.Button, onClick = a.tun)
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    de.gamingdoodz.familienzeit.ui.einstellungen.Kachel(a.symbol)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.titel, style = MaterialTheme.typography.titleMedium)
                        a.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Kopfknopf(symbol: ImageVector, titel: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Icon(symbol, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        BegrenzteSchrift(1.1f) { KnopfText(titel, style = MaterialTheme.typography.titleMedium) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Knopfreihe(aktionen: List<Aktion>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        aktionen.forEach { a ->
            FilledTonalButton(
                onClick = a.tun,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(a.symbol, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                KnopfText(a.titel)
            }
        }
    }
}

/** Name, Symbol und Inhalt eines Ordners. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OrdnerSeite(ordner: Ordner, onAendern: (Ordner) -> Unit, onDazu: () -> Unit, onAufloesen: () -> Unit, onFertig: () -> Unit) {
    val haptik = rememberHaptik()
    val schema = MaterialTheme.colorScheme
    // Eigener Stand, damit beim schnellen Tippen kein Buchstabe verloren geht
    var name by rememberSaveable(ordner.nr) { mutableStateOf(ordner.name) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ordner", modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onFertig) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                actions = { Button(onClick = onFertig, modifier = Modifier.padding(end = 12.dp)) { KnopfText("Fertig") } },
            )
        },
    ) { innen ->
        LazyColumn(Modifier.padding(innen).fillMaxSize()) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    GruppenTitel("Name")
                    OutlinedTextField(
                        value = name,
                        onValueChange = { neu -> name = neu.take(ORDNER_NAME_LAENGE); onAendern(ordner.copy(name = name.trim())) },
                        placeholder = { Text("Zum Beispiel „Zu Hause“") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Name des Ordners" },
                    )
                    GruppenTitel("Symbol")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrdnerSymbol.entries.forEach { s ->
                            val an = s == ordner.symbol
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(if (an) schema.primary else schema.primaryContainer.copy(alpha = 0.8f))
                                    .clickable(role = Role.RadioButton) { haptik.tippen(); onAendern(ordner.copy(symbol = s)) }
                                    .semantics { contentDescription = "Symbol ${s.titel}"; selected = an },
                            ) { Icon(s.symbol, contentDescription = null, tint = if (an) schema.onPrimary else schema.primary, modifier = Modifier.size(26.dp)) }
                        }
                    }
                    GruppenTitel("Im Ordner")
                }
            }
            item {
                Gruppe {
                    if (ordner.inhalt.isEmpty()) {
                        Text(
                            "Noch leer. Erst wenn etwas darin ist, steht der Ordner in der Leiste.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = schema.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    ordner.inhalt.forEachIndexed { i, k ->
                        fun mit(j: Int) = onAendern(ordner.copy(inhalt = ordner.inhalt.toMutableList().apply { add(j, removeAt(i)) }))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp)) {
                            de.gamingdoodz.familienzeit.ui.einstellungen.Kachel(k.symbol)
                            Spacer(Modifier.width(12.dp))
                            Text(k.titel, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { haptik.tippen(); mit(i - 1) }, enabled = i > 0) { Icon(Symbole.Hoch, contentDescription = "${k.titel} nach oben") }
                            IconButton(onClick = { haptik.tippen(); mit(i + 1) }, enabled = i < ordner.inhalt.lastIndex) { Icon(Symbole.Runter, contentDescription = "${k.titel} nach unten") }
                            IconButton(onClick = { haptik.tippen(); onAendern(ordner.copy(inhalt = ordner.inhalt - k)) }) {
                                Icon(Symbole.MinusKreis, contentDescription = "${k.titel} herausnehmen", tint = schema.primary)
                            }
                        }
                    }
                    if (ordner.inhalt.size < IM_ORDNER) {
                        TextButton(onClick = onDazu, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 52.dp)) {
                            Icon(Symbole.PlusKreis, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            KnopfText("Funktion dazu", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            item {
                TextButton(onClick = onAufloesen, modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp)) {
                    KnopfText("Ordner auflösen", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Was der Auswahl-Dialog anbietet: Funktionen oder Plätze der Leiste. */
private class Auswahl(val titel: String, val eintraege: List<Aktion>)

private fun kachelWahl(titel: String, kacheln: List<Kachel>, onOrdner: (() -> Unit)? = null, onKachel: (Kachel) -> Unit) = Auswahl(
    titel,
    listOfNotNull(onOrdner?.let { Aktion(Symbole.OrdnerPlus, "Neuer Ordner", tun = it) }) + kacheln.map { k -> Aktion(k.symbol, k.titel) { onKachel(k) } },
)

private fun platzWahl(titel: String, plaetze: List<Platz>, onPlatz: (Int) -> Unit) = Auswahl(
    titel,
    plaetze.mapIndexed { i, p ->
        when (p) {
            is Einzeln -> Aktion(p.kachel.symbol, p.kachel.titel) { onPlatz(i) }
            is Ordner -> Aktion(p.symbol.symbol, "In den Ordner „${p.titel}“") { onPlatz(i) }
        }
    },
)

@Composable
private fun AuswahlDialog(a: Auswahl, onWeg: () -> Unit) {
    AlertDialog(
        onDismissRequest = onWeg,
        title = { Text(a.titel, style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn {
                items(a.eintraege) { e ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button) { onWeg(); e.tun() }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    ) {
                        de.gamingdoodz.familienzeit.ui.einstellungen.Kachel(e.symbol)
                        Spacer(Modifier.width(14.dp))
                        Text(e.titel, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onWeg) { KnopfText("Abbrechen") } },
    )
}
