package de.gamingdoodz.familienzeit.ui.listen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import de.gamingdoodz.familienzeit.ui.gestalten.Einzeln
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.Ordner
import de.gamingdoodz.familienzeit.ui.gestalten.PLAETZE
import de.gamingdoodz.familienzeit.ui.gestalten.Platz
import de.gamingdoodz.familienzeit.ui.theme.seitlich
import de.gamingdoodz.familienzeit.ui.theme.huepfen
import de.gamingdoodz.familienzeit.ui.theme.DoppelBreite
import de.gamingdoodz.familienzeit.ui.theme.LeseBreite
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import de.gamingdoodz.familienzeit.ui.theme.MittigBegrenzt
import de.gamingdoodz.familienzeit.ui.theme.fenster
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ripple
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.hilfe.Stelle
import de.gamingdoodz.familienzeit.ui.hilfe.tutorialStelle
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import de.gamingdoodz.familienzeit.ui.versteck.Tippzaehler
import de.gamingdoodz.familienzeit.ui.jahreszeit.Hintergrund
import de.gamingdoodz.familienzeit.ui.jahreszeit.JahreszeitSchicht
import de.gamingdoodz.familienzeit.ui.jahreszeit.LocalMitHintergrund

/** Die Listen der Familie. */
enum class Liste(val titel: String, val bild: String, val funktion: Funktion) {
    EINKAUF("Einkauf", "🛒", Funktion.EINKAUF),
    AUFGABEN("Aufgaben", "✅", Funktion.AUFGABEN),
    ESSEN("Essen", "🍽️", Funktion.ESSEN),
    INFOS("Infos", "📌", Funktion.INFOS),
    ;

    val kachel: Kachel get() = Kachel.fuer(funktion)

    companion object {
        /** Die eingeschalteten Listen. */
        fun an(funktionen: Set<Funktion>): List<Liste> = entries.filter { it.funktion in funktionen }
    }
}

/**
 * Hauptrahmen der App: oben der gewählte Bereich, unten die Leiste, die sich jeder selbst belegt ([plaetze]).
 * Fest ist nur der Plus in der Mitte. [zahl] ist die offene Anzahl je Funktion (kleine Zahl am Platz, am Ordner die Summe).
 * Ein Ordner klappt über der Leiste auf. Steht nur der Kalender darin, gibt es keine Leiste.
 */
@Composable
fun Hauptrahmen(
    bereich: Kachel,
    /** Funktion in der Leiste oder in einem Ordner angetippt. */
    onKachel: (Kachel) -> Unit,
    zahl: (Kachel) -> Int,
    plaetze: List<Platz> = Gestaltung.standard().leiste,
    /** Suche und Menü oben rechts in den Listen (der Kalender hat dieselben in seiner Kopfzeile). */
    werkzeuge: Werkzeuge? = null,
    /** Plus für Bereiche ohne eigenen, damit er in der Leiste nie fehlt. null = darf nichts eintragen. */
    onNeu: (() -> Unit)? = null,
    /** Langes Drücken auf den Plus, in jedem Bereich gleich, und wie es heißt. null = der Bereich entscheidet selbst. */
    onPlusLang: (() -> Unit)? = null,
    plusLang: String? = null,
    /** Diesen Plus (Name) gleich drücken, sobald der Bereich zu sehen ist. */
    druecke: String? = null,
    onGedrueckt: () -> Unit = {},
    /** Im Kalender fünfmal schnell auf „Kalender“ getippt. */
    onVersteck: () -> Unit = {},
    /** Jahreszeit hinter den Karten: Bild und leise Bewegung. */
    hintergrund: Hintergrund? = null,
    /** Für die Bilder: dieser Ordner ist schon offen. */
    offenerOrdner: Int? = null,
    inhalt: @Composable (Kachel) -> Unit,
) {
    val haptik = rememberHaptik()
    val zaehler = remember { Tippzaehler(5) }
    var ordnerNr by rememberSaveable { mutableStateOf(offenerOrdner) }
    val ordner = plaetze.filterIsInstance<Ordner>().firstOrNull { it.nr == ordnerNr }
    val mitLeiste = plaetze.isNotEmpty() && plaetze != listOf(Einzeln(Kachel.KALENDER))
    val waehlen: (Kachel) -> Unit = { k ->
        if (bereich != k) {
            haptik.tippen()
            zaehler.vergessen()
        } else if (k == Kachel.KALENDER && zaehler.tipp(android.os.SystemClock.uptimeMillis())) {
            haptik.fertig()
            onVersteck()
        }
        ordnerNr = null
        onKachel(k)
    }
    val antippen: (Platz) -> Unit = { p ->
        when (p) {
            is Einzeln -> waehlen(p.kachel)
            is Ordner -> {
                haptik.tippen()
                ordnerNr = if (ordnerNr == p.nr) null else p.nr
            }
        }
    }
    // Plus fest in der Leiste: der sichtbare Bereich trägt ein, was er tut (ohne Leiste zeigt jeder Bereich seinen eigenen)
    val platz = remember { PlusPlatz() }
    val neu by rememberUpdatedState(onNeu)
    val ersatz = remember(onNeu != null) { if (onNeu != null) PlusAktion("Neuer Termin", null, null) { neu?.invoke() } else null }
    val eigener = platz.aktion ?: ersatz.takeIf { bereich in OHNE_PLUS }
    val lang by rememberUpdatedState(onPlusLang)
    val plus = remember(eigener, onPlusLang != null, plusLang) {
        if (eigener == null || onPlusLang == null) eigener else PlusAktion(eigener.beschreibung, plusLang, if (plusLang != null) ({ lang?.invoke() }) else null, eigener.onClick)
    }
    LaunchedEffect(druecke, platz.aktion) {
        val a = platz.aktion ?: return@LaunchedEffect
        if (druecke != null && a.beschreibung == druecke) {
            onGedrueckt()
            a.onClick()
        }
    }
    val reihenfolge = plaetze.flatMap { it.inhalt }
    // Tablet, Foldable, Querformat: Leiste seitlich, damit der Kalender die ganze Höhe hat
    val seitlich = fenster().gross && mitLeiste
    val anzeige: @Composable (Modifier) -> Unit = { m ->
        Box(m) { CompositionLocalProvider(
            LocalPlusPlatz provides (if (mitLeiste) platz else null),
            LocalWerkzeuge provides werkzeuge,
            LocalMitHintergrund provides (hintergrund != null),
        ) {
            hintergrund?.let { JahreszeitSchicht(it, neu = bereich) }
            AnimatedContent(
                targetState = bereich,
                transitionSpec = { seitlich { k -> reihenfolge.indexOf(k).let { if (it < 0) 99 else it } } },
                label = "Bereich",
                modifier = Modifier.fillMaxSize(),
            ) { b ->
                // Listen auf dem Tablet mittig und nicht über die ganze Breite gezogen; der Kalender nutzt alles
                if (b == Kachel.KALENDER) inhalt(b) else MittigBegrenzt(if (doppelt()) DoppelBreite else LeseBreite) { inhalt(b) }
            }
            OrdnerKlappe(ordner, bereich, zahl, seitlich, onWeg = { ordnerNr = null }, onKachel = waehlen)
        } }
    }
    // Beim Drehen oder Aufklappen wechselt nur die Leiste ihren Platz. Der Inhalt steht für beide Lagen an derselben
    // Stelle (nicht in Row und Column getrennt), sonst wären halb Getipptes und offene Fenster weg.
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            if (seitlich) SeitenLeiste(bereich, plaetze, ordnerNr, zahl, plus, antippen)
            anzeige(
                Modifier.layoutId(INHALT).then(
                    when {
                        // Handy quer mit Navigationstasten rechts: nichts darunter legen (galt vorher nur für den Kalender).
                        // Der Abstand wird hier für alle Bereiche verbraucht, darum rechnet ihn keiner doppelt.
                        seitlich -> Modifier
                            .background(MaterialTheme.colorScheme.surface)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                        // Die Leiste unten hält schon Abstand zur Gestenleiste des Handys; darüber nicht noch einmal
                        mitLeiste -> Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                        else -> Modifier
                    },
                ),
            )
            if (!seitlich && mitLeiste) UntereLeiste(bereich, plaetze, ordnerNr, zahl, plus, antippen)
        },
    ) { messbar, grenzen ->
        val breite = grenzen.maxWidth
        val hoehe = grenzen.maxHeight
        val leiste = messbar.firstOrNull { it.layoutId != INHALT }?.measure(Constraints(maxWidth = breite, maxHeight = hoehe))
        val links = if (seitlich) leiste?.width ?: 0 else 0
        val unten = if (seitlich) 0 else leiste?.height ?: 0
        val inhaltTeil = messbar.first { it.layoutId == INHALT }
            .measure(Constraints.fixed((breite - links).coerceAtLeast(0), (hoehe - unten).coerceAtLeast(0)))
        layout(breite, hoehe) {
            // Reihenfolge wie im Aufbau: die Leiste unten wirft ihren Schatten über den Inhalt
            if (seitlich) leiste?.placeRelative(0, 0)
            inhaltTeil.placeRelative(links, 0)
            if (!seitlich) leiste?.placeRelative(0, hoehe - unten)
        }
    }
}

/** Bereiche ohne eigenen Plus: dort trägt der Plus einen Termin ein. */
private val OHNE_PLUS = setOf(Kachel.HEUTE, Kachel.GEBURTSTAGE, Kachel.FREIE_ZEIT, Kachel.ALLE_FUNKTIONEN)

/** Ein Platz der Leiste, fertig zum Zeichnen. */
private class Anzeige(val titel: String, val beschreibung: String, val gewaehlt: Boolean, val symbol: ImageVector, val zahl: Int)

private fun anzeige(p: Platz, bereich: Kachel, offen: Int?, zahl: (Kachel) -> Int): Anzeige {
    val n = p.inhalt.sumOf(zahl)
    val mitZahl = if (n > 0) ", $n offen" else ""
    return when (p) {
        is Einzeln -> Anzeige(p.kachel.kurz, p.kachel.kurz + mitZahl, offen == null && bereich == p.kachel, p.kachel.symbol, n)
        is Ordner -> Anzeige(p.titel, "Ordner ${p.titel}$mitZahl", if (offen != null) offen == p.nr else bereich in p.inhalt, p.symbol.symbol, n)
    }
}

/** Aufgeklappter Ordner: kleine Karte direkt an der Leiste, der Rest wird dunkel. Tippen daneben schließt. */
@Composable
private fun BoxScope.OrdnerKlappe(
    ordner: Ordner?,
    bereich: Kachel,
    zahl: (Kachel) -> Int,
    seitlich: Boolean,
    onWeg: () -> Unit,
    onKachel: (Kachel) -> Unit,
) {
    // Beim Zuklappen steht der alte Inhalt noch da, bis er verschwunden ist
    var letzter by remember { mutableStateOf(ordner) }
    if (ordner != null) letzter = ordner
    BackHandler(enabled = ordner != null, onBack = onWeg)
    AnimatedVisibility(ordner != null, enter = fadeIn(Bewegung.weich()), exit = fadeOut(Bewegung.weich()), modifier = Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                .clickable(interactionSource = null, indication = null, onClick = onWeg)
                .semantics { contentDescription = "Ordner schließen" },
        )
    }
    val ecke = if (seitlich) TransformOrigin(0f, 0.5f) else TransformOrigin(0.5f, 1f)
    AnimatedVisibility(
        ordner != null,
        enter = fadeIn(Bewegung.weich()) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 500f), initialScale = 0.7f, transformOrigin = ecke),
        exit = fadeOut(Bewegung.weich()) + scaleOut(Bewegung.weich(), targetScale = 0.8f, transformOrigin = ecke),
        modifier = Modifier.align(if (seitlich) Alignment.CenterStart else Alignment.BottomCenter),
    ) {
        val o = letzter ?: return@AnimatedVisibility
        val form = MaterialTheme.shapes.extraLarge
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(12.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .weicherSchatten(form, 12.dp)
                .clip(form)
                .background(kartenFarbe())
                // Tipp auf die Karte selbst schließt nicht
                .clickable(interactionSource = null, indication = null) {}
                .semantics { paneTitle = "Ordner ${o.titel}" }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 14.dp),
        ) {
            Text(
                o.titel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
            )
            o.inhalt.chunked(PLAETZE).forEach { reihe ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    reihe.forEach { k -> OrdnerTeil(k, bereich == k, zahl(k), Modifier.weight(1f)) { onKachel(k) } }
                    // Zweite Reihe steht unter der ersten, eine einzelne Reihe mittig
                    if (o.inhalt.size > PLAETZE) repeat(PLAETZE - reihe.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun OrdnerTeil(k: Kachel, gewaehlt: Boolean, n: Int, modifier: Modifier, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 8.dp)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = if (n > 0) "${k.titel}, $n offen" else k.titel
                selected = gewaehlt
                onClick { onClick(); true }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).background(if (gewaehlt) schema.secondaryContainer else schema.primaryContainer.copy(alpha = 0.8f), CircleShape),
        ) { SymbolMitZahl(k.symbol, n, 26.dp, schema.primary) }
        Spacer(Modifier.height(6.dp))
        BegrenzteSchrift(1.15f) {
            Text(
                k.kurz,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                color = schema.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
            )
        }
    }
}

private const val INHALT = "inhalt"

/**
 * Leiste unten auf dem Handy: bis zu vier selbst gewählte Plätze, der Plus in der Mitte.
 * Eigene Leiste statt NavigationBar: die hat zwischen den Reitern feste Abstände, bei sechs Plätzen
 * auf 384 dp wurden „Kalender“ und „Aufgaben“ abgeschnitten.
 */
@Composable
private fun UntereLeiste(bereich: Kachel, plaetze: List<Platz>, offen: Int?, zahl: (Kachel) -> Int, plus: PlusAktion?, antippen: (Platz) -> Unit) {
    // Plus genau in der Mitte; links die erste Hälfte, rechts der Rest. Jede Hälfte verteilt ihre Reiter
    // mit gleichen Abständen nach ihrer echten Breite, so passt „Aufgaben“ ganz und nichts berührt den Plus.
    val links = plaetze.size / 2
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .tutorialStelle(Stelle.LEISTE)
            .weicherSchatten(RectangleShape, 12.dp)
            .background(kartenFarbe())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .height(76.dp)
            .selectableGroup(),
        content = {
            plaetze.forEach { p ->
                val a = anzeige(p, bereich, offen, zahl)
                Reiter(a.gewaehlt, a.titel, a.beschreibung, { antippen(p) }) { SymbolMitZahl(a.symbol, a.zahl) }
            }
            plus?.let { a -> Box(contentAlignment = Alignment.Center) { RunderPlus(a, groesse = 54.dp) } }
        },
    ) { messbar, grenzen ->
        val breite = grenzen.maxWidth
        val hoehe = grenzen.maxHeight
        val anzahl = plaetze.size
        val mitPlus = messbar.size > anzahl
        val plusTeil = if (mitPlus) messbar.last().measure(Constraints(maxWidth = breite, maxHeight = hoehe)) else null
        // Lange Ordnernamen bekommen höchstens ihren Anteil und werden dort gekürzt
        val haelfte = (breite - (plusTeil?.width ?: 0) - 6.dp.roundToPx()) / 2
        val reiter = messbar.take(anzahl).mapIndexed { i, m ->
            val teilen = (if (i < links) links else anzahl - links).coerceAtLeast(1)
            m.measure(Constraints(minHeight = hoehe, maxHeight = hoehe, maxWidth = if (plusTeil == null) breite / anzahl else haelfte / teilen))
        }
        layout(breite, hoehe) {
            // Reiter in [von, bis] mit gleichen Lücken (auch zu den Rändern) verteilen
            fun verteilen(teile: List<Placeable>, von: Int, bis: Int) {
                if (teile.isEmpty()) return
                val luecke = ((bis - von) - teile.sumOf { it.width }).coerceAtLeast(0) / (teile.size + 1)
                var x = von + luecke
                teile.forEach { t -> t.place(x, 0); x += t.width + luecke }
            }
            if (plusTeil == null) {
                verteilen(reiter, 0, breite)
            } else {
                val mitte = breite / 2
                val rand = plusTeil.width / 2 + 3.dp.roundToPx()
                plusTeil.place(mitte - plusTeil.width / 2, (hoehe - plusTeil.height) / 2)
                verteilen(reiter.take(links), 0, mitte - rand)
                verteilen(reiter.drop(links), mitte + rand, breite)
            }
        }
    }
}

/** Ein Platz in der unteren Leiste: Bild in einer runden Markierung, darunter der Name. */
@Composable
private fun Reiter(gewaehlt: Boolean, titel: String, beschreibung: String, onClick: () -> Unit, bild: @Composable () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val markierung by animateColorAsState(if (gewaehlt) schema.secondaryContainer else Color.Transparent, Bewegung.weich(), label = "Reiter")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(min = 44.dp)
            .selectable(
                selected = gewaehlt,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = null,
                indication = ripple(bounded = false, radius = 32.dp),
            )
            .semantics(mergeDescendants = true) { contentDescription = beschreibung },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.huepfen(gewaehlt).size(width = 44.dp, height = 32.dp).background(markierung, CircleShape),
        ) {
            CompositionLocalProvider(LocalContentColor provides if (gewaehlt) schema.primary else schema.onSurfaceVariant) { bild() }
        }
        Spacer(Modifier.height(4.dp))
        // Fünf Reiter und der Plus auf 384 dp: kleine Schrift, die nur wenig mitwächst, damit „Aufgaben“ ganz passt
        BegrenzteSchrift(1.1f) {
            Text(
                titel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                color = if (gewaehlt) schema.primary else schema.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Seitliche Leiste für Tablet und Handy quer: dieselben Bereiche wie unten auf dem Handy, Plus darüber,
 * alles mittig in der Höhe. Eigene Leiste statt NavigationRail: deren Plätze sind fest 80 dp breit,
 * da wurden „Kalender“ und „Aufgaben“ mit großer Schrift abgeschnitten. Ist die Höhe knapp (Handy quer),
 * rücken die Plätze zusammen und die Leiste lässt sich notfalls scrollen.
 */
@Composable
private fun SeitenLeiste(bereich: Kachel, plaetze: List<Platz>, offen: Int?, zahl: (Kachel) -> Int, plus: PlusAktion?, antippen: (Platz) -> Unit) {
    val eng = niedrig()
    BoxWithConstraints(
        Modifier
            .fillMaxHeight()
            .tutorialStelle(Stelle.LEISTE)
            .weicherSchatten(RectangleShape, 12.dp)
            .background(kartenFarbe())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .width(if (eng) 84.dp else 96.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (eng) 2.dp else 12.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = 8.dp)
                .selectableGroup(),
        ) {
            plus?.let {
                RunderPlus(it, groesse = if (eng) 52.dp else 56.dp)
                Spacer(Modifier.height(if (eng) 6.dp else 12.dp))
            }
            plaetze.forEach { p ->
                val a = anzeige(p, bereich, offen, zahl)
                SeitenReiter(a.gewaehlt, a.titel, a.beschreibung, eng, { antippen(p) }) { SymbolMitZahl(a.symbol, a.zahl) }
            }
        }
    }
}

/** Ein Platz in der seitlichen Leiste: Bild in einer runden Markierung, darunter der ganze Name. */
@Composable
private fun SeitenReiter(gewaehlt: Boolean, titel: String, beschreibung: String, eng: Boolean, onClick: () -> Unit, bild: @Composable () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val markierung by animateColorAsState(if (gewaehlt) schema.secondaryContainer else Color.Transparent, Bewegung.weich(), label = "Reiter")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (eng) 58.dp else 64.dp)
            .selectable(
                selected = gewaehlt,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = null,
                indication = ripple(bounded = false, radius = 36.dp),
            )
            .semantics(mergeDescendants = true) { contentDescription = beschreibung },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.huepfen(gewaehlt).size(width = 52.dp, height = 32.dp).background(markierung, CircleShape),
        ) {
            CompositionLocalProvider(LocalContentColor provides if (gewaehlt) schema.primary else schema.onSurfaceVariant) { bild() }
        }
        Spacer(Modifier.height(4.dp))
        BegrenzteSchrift(1.15f) {
            Text(
                titel,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                fontWeight = if (gewaehlt) FontWeight.Bold else FontWeight.SemiBold,
                color = if (gewaehlt) schema.primary else schema.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Symbol mit kleiner Zahl der offenen Sachen. */
@Composable
private fun SymbolMitZahl(symbol: ImageVector, n: Int, groesse: Dp = 24.dp, farbe: Color = LocalContentColor.current) {
    Box {
        Icon(symbol, contentDescription = null, tint = farbe, modifier = Modifier.size(groesse))
        if (n > 0) {
            Badge(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp),
            ) { Text(if (n > 99) "99+" else "$n", style = MaterialTheme.typography.labelSmall) }
        }
    }
}
