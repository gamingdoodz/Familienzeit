package de.gamingdoodz.familienzeit.ui.kalender

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.scrollBy
import de.gamingdoodz.familienzeit.ui.theme.seitlich
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import de.gamingdoodz.familienzeit.ui.jahreszeit.ruhigerGrund
import de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import de.gamingdoodz.familienzeit.ui.theme.fenster
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.aufgeklappt
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FloatingActionButtonDefaults
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import de.gamingdoodz.familienzeit.daten.Countdown
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import de.gamingdoodz.familienzeit.ui.listen.plusInLeiste
import de.gamingdoodz.familienzeit.ui.listen.WerkzeugPille
import de.gamingdoodz.familienzeit.ui.listen.Werkzeuge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import de.gamingdoodz.familienzeit.ui.sprache.SprachBlatt
import de.gamingdoodz.familienzeit.ui.termin.gleichEintragen
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Meldung
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Reihenfolge wie oben im Schalter (Kevs Wunsch): erst die Zeiträume, dann Planer und Agenda. */
enum class Ansicht(val titel: String, val symbol: ImageVector, val breite: Float = 1f) {
    TAG("Tag", Symbole.Tag, 0.8f),
    WOCHE("Woche", Symbole.Woche),
    MONAT("Monat", Symbole.Monat),
    PLANER("Planer", Symbole.Planer),
    // „Agenda“ statt „Liste“/„Alle“: alles, was ab heute kommt (nicht mit den Listen verwechseln)
    LISTE("Agenda", Symbole.Liste, 1.4f),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalenderBildschirm(
    kalender: Kalender,
    darfSchreiben: Boolean,
    meldung: Meldung?,
    onMeldungWeg: () -> Unit,
    onNeuerTermin: (LocalDate) -> Unit,
    onBearbeiten: (Auftrag) -> Unit,
    onFamilie: () -> Unit,
    werkzeuge: Werkzeuge = Werkzeuge({}, {}, {}),
    onMeldung: (Meldung) -> Unit = {},
    countdown: Boolean = true,
    geburtstagCountdown: Boolean = true,
    /** Ansicht beim Öffnen (Einstellungen → Kalender, Standard Woche). */
    startAnsicht: Ansicht = Ansicht.WOCHE,
    /** Ansichten oben, so wie man sie angepasst hat. */
    ansichten: List<Ansicht> = Ansicht.entries,
    /** Von außen gewünschte Ansicht (aus der Hilfe), danach [onGezeigt]. */
    zeige: Ansicht? = null,
    onGezeigt: () -> Unit = {},
    /** Name der angezeigten Familie, wenn es auf dem Handy mehrere gibt (sonst null: dann kein Wechsel oben). */
    familie: String? = null,
    onFamilienwahl: () -> Unit = {},
    /** Andere Familien auf dem Handy, deren Termine mit angezeigt werden (gemeinsame Ansicht), sonst leer. */
    fremde: List<de.gamingdoodz.familienzeit.daten.Gemeinsam.Fremd> = emptyList(),
    /** Einmaliger Hinweis unter den Ansichten (zum Beispiel „Bundesland wählen“), zeichnet sich selbst nur bei Bedarf. */
    hinweis: @Composable () -> Unit = {},
) {
    var ansicht by rememberSaveable { mutableStateOf(startAnsicht) }
    // Datum und Uhrzeit (Jetzt-Linie, Vergangenes), jede halbe Minute neu. Bleibt die App über Mitternacht offen,
    // springt „Heute“ mit (sonst zeigte sie am nächsten Morgen noch den Vortag als heute).
    val uhr by produceState(LocalDateTime.now().withSecond(0).withNano(0)) {
        while (true) {
            delay(30_000)
            value = LocalDateTime.now().withSecond(0).withNano(0)
        }
    }
    val heute = uhr.toLocalDate()
    val jetzt = uhr.toLocalTime()
    val eigene = kalender.daten
    val daten = remember(eigene, fremde) { de.gamingdoodz.familienzeit.daten.Gemeinsam.zusammen(eigene, fremde) }
    var zieht by remember { mutableStateOf(false) }
    var offenerTermin by remember { mutableStateOf<Termin?>(null) }
    // Termin per Sprache: Blatt offen
    var sprechen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val tagSeiten = rememberPagerState(initialPage = Zeitraum.START) { Zeitraum.SEITEN }
    val wochenSeiten = rememberPagerState(initialPage = Zeitraum.START) { Zeitraum.SEITEN }
    // Planer läuft fortlaufend nach unten; oben steht die aktuelle Woche (mit dem Vortag im Blick)
    // Mo–Do ab dem Wochenband (die ganze Woche bis heute ist zu sehen), Fr–So ab Mittwoch. Im niedrigen Querformat ab gestern
    val planerStart = heute.dayOfWeek.value.let { if (niedrig()) it - 1 else if (it <= 4) 0 else 3 }
    val planerListe = rememberLazyListState(
        initialFirstVisibleItemIndex = planerIndex(0) + planerStart,
    )
    // Das Wochenband bleibt oben stehen und läge sonst halb über dem ersten Tag
    var planerAusgerichtet by rememberSaveable { mutableStateOf(planerStart == 0) }
    LaunchedEffect(ansicht) {
        if (ansicht != Ansicht.PLANER || planerAusgerichtet) return@LaunchedEffect
        val sichtbar = snapshotFlow { planerListe.layoutInfo.visibleItemsInfo }.first { it.size > 1 }
        planerAusgerichtet = true
        sichtbar.firstOrNull { it.index % PLANER_JE_WOCHE == 0 }?.let { planerListe.scrollBy(-it.size.toFloat()) }
    }
    val planerVersatz by remember { derivedStateOf { planerVersatz(planerListe.firstVisibleItemIndex) } }
    val monatsSeiten = rememberPagerState(initialPage = Zeitraum.START) { Zeitraum.SEITEN }
    val seiten: PagerState? = when (ansicht) {
        Ansicht.TAG -> tagSeiten
        Ansicht.WOCHE -> wochenSeiten
        Ansicht.PLANER -> null
        Ansicht.MONAT -> monatsSeiten
        Ansicht.LISTE -> null
    }
    val versatz = if (ansicht == Ansicht.PLANER) planerVersatz else (seiten?.currentPage ?: Zeitraum.START) - Zeitraum.START
    val zeigtHeute = versatz == 0
    val zurueckZuHeute: () -> Unit = {
        scope.launch {
            if (ansicht == Ansicht.PLANER) planerListe.animateScrollToItem(planerIndex(0)) else seiten?.animateScrollToPage(Zeitraum.START)
        }
    }

    // Tippen auf einen Tag in Woche oder Monat öffnet die Tagesansicht.
    val oeffneTag: (LocalDate) -> Unit = { tag ->
        tagSeiten.requestScrollToPage(Zeitraum.START + ChronoUnit.DAYS.between(heute, tag).toInt())
        ansicht = Ansicht.TAG
    }
    val zeigeTermin: (Termin) -> Unit = { offenerTermin = it }

    // Von einer Benachrichtigung aus geöffnet: Termin zeigen (oder den Tag, wenn es ihn nicht mehr gibt)
    LaunchedEffect(kalender.oeffnen, kalender.geladen) {
        val (id, tag) = kalender.oeffnen ?: return@LaunchedEffect
        if (!kalender.geladen) return@LaunchedEffect
        kalender.oeffnen = null
        offenerTermin = null
        sprechen = false
        val t = kalender.termin(id)?.takeIf { !it.imPapierkorb }
        when {
            t != null -> offenerTermin = de.gamingdoodz.familienzeit.daten.Geburtstage.dekorieren((tag?.let { t.vorkommenAm(it) }) ?: t)
            tag != null -> oeffneTag(tag)
        }
    }

    LaunchedEffect(zeige) {
        ansicht = zeige ?: return@LaunchedEffect
        offenerTermin = null
        onGezeigt()
    }

    // Wochenvorschau angetippt: die Woche zeigen
    LaunchedEffect(kalender.oeffneWoche) {
        val tag = kalender.oeffneWoche ?: return@LaunchedEffect
        kalender.oeffneWoche = null
        offenerTermin = null
        sprechen = false
        val wochen = ChronoUnit.WEEKS.between(Zeitraum.montag(heute), Zeitraum.montag(tag)).toInt()
        wochenSeiten.requestScrollToPage(Zeitraum.START + wochen)
        ansicht = Ansicht.WOCHE
    }

    // Rückmeldung nach Speichern oder Löschen, beim Löschen mit "Rückgängig"
    val leiste = remember { SnackbarHostState() }
    LaunchedEffect(meldung) {
        val m = meldung ?: return@LaunchedEffect
        val ergebnis = leiste.showSnackbar(
            message = m.text,
            actionLabel = if (m.rueckgaengig != null) "Rückgängig" else null,
            withDismissAction = m.rueckgaengig != null,
            duration = if (m.rueckgaengig != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (ergebnis == SnackbarResult.ActionPerformed) {
            m.rueckgaengig?.let { r -> scope.launch { runCatching { r() } } }
        }
        onMeldungWeg()
    }
    // Neuer Termin: am Tag, der gerade zu sehen ist (in Woche und Monat heute oder der erste Tag)
    val neuerTerminTag = {
        when (ansicht) {
            Ansicht.TAG -> heute.plusDays(versatz.toLong())
            Ansicht.WOCHE, Ansicht.PLANER -> if (versatz == 0) heute else Zeitraum.montag(heute).plusWeeks(versatz.toLong())
            Ansicht.MONAT -> if (versatz == 0) heute else Zeitraum.monat(heute).plusMonths(versatz.toLong()).atDay(1)
            Ansicht.LISTE -> heute
        }
    }

    // Lange drücken: Termin per Sprache
    val plusInDerLeiste = plusInLeiste(
        "Neuer Termin",
        aktiv = darfSchreiben,
        langeBeschreibung = "Termin per Sprache",
        onLange = { sprechen = true },
    ) { onNeuerTermin(neuerTerminTag()) }

    // Tablet quer und große Bildschirme: rechts eine zweite Spalte (Termin-Details oder Agenda)
    // Handy quer: wenig Höhe. Dann keine zweite Spalte (beides würde zu eng) und Kopf mit Ansichten in einer Zeile.
    val quer = niedrig()
    // Aufgeklapptes Foldable: Kalender über die ganze Breite, zweite Spalte nur in „Tag“ (siehe aufgeklappt())
    val offen = aufgeklappt()
    val zweiSpalten = fenster().zweiSpalten && !quer && !offen
    val waehlen: (Ansicht) -> Unit = {
        // Offener Termin in der Spalte von „Tag“: beim Wechsel schließen, sonst ginge er in der Woche als Blatt auf
        if (offen) offenerTermin = null
        ansicht = it
    }
    val bearbeiten: ((Auftrag) -> Unit)? = if (darfSchreiben && !daten.beispiel) {
        { a ->
            offenerTermin = null
            onBearbeiten(a)
        }
    } else {
        null
    }
    // Blättern per Knopf (Wischen findet nicht jeder). Hochkant als eigene Zeile über der Seite, quer als Pfeile im Kopf.
    val blaetternNach: ((Int) -> Unit)? = when {
        seiten != null -> { r -> scope.launch { seiten.animateScrollToPage((seiten.currentPage + r).coerceIn(0, seiten.pageCount - 1)) } }
        ansicht == Ansicht.PLANER -> { r -> scope.launch { planerListe.animateScrollToItem(planerIndex(planerVersatz + r).coerceAtLeast(0)) } }
        else -> null
    }
    val (pfeilZurueck, pfeilWeiter) = when (ansicht) {
        Ansicht.TAG -> "Vortag" to "Nächster Tag"
        Ansicht.MONAT -> "Voriger Monat" to "Nächster Monat"
        else -> "Vorige Woche" to "Nächste Woche"
    }
    Row(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.weight(1f),
        containerColor = seitenGrund(),
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            // Bildschirmleser: Titel ist Überschrift, wird beim Blättern angesagt,
            // und Blättern geht auch ohne Wischen über die Aktionen.
            val blaettern = seiten?.let { s ->
                val wort = when (ansicht) {
                    Ansicht.TAG -> "Tag"
                    Ansicht.WOCHE, Ansicht.PLANER -> "Woche"
                    else -> "Monat"
                }
                val woche = ansicht == Ansicht.WOCHE || ansicht == Ansicht.PLANER
                val vorher = if (woche) "Vorherige" else "Vorheriger"
                val nachher = if (woche) "Nächste" else "Nächster"
                listOf(
                    CustomAccessibilityAction("$vorher $wort") {
                        scope.launch { s.animateScrollToPage(s.currentPage - 1) }
                        true
                    },
                    CustomAccessibilityAction("$nachher $wort") {
                        scope.launch { s.animateScrollToPage(s.currentPage + 1) }
                        true
                    },
                )
            }.orEmpty()
            val (oben, titel) = Zeitraum.kopf(ansicht, heute, versatz)
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(seitenGrund())
                    .windowInsetsPadding(TopAppBarDefaults.windowInsets),
            ) {
            // Mehrere Familien auf dem Handy: oben die angezeigte, Tippen wechselt
            if (familie != null) FamilienPille(familie, onFamilienwahl)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (!offen && blaetternNach != null) 4.dp else 20.dp, end = 12.dp, top = if (familie != null || quer) 4.dp else 12.dp, bottom = if (quer) 4.dp else 6.dp),
            ) {
                // Alles außer der Pille teilt sich den Rest: so bleibt sie in jeder Ansicht ganz rechts an derselben Stelle
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                // Pfeile neben dem Titel statt in einer eigenen Zeile: mehr Platz für die Termine
                if (!offen) blaetternNach?.let { BlaetternPfeil(pfeilZurueck, -1, it) }
                Column(
                    Modifier
                        .weight(1f, fill = !quer)
                        .clearAndSetSemantics {
                            heading()
                            contentDescription = if (oben.isBlank()) titel else "$titel, $oben"
                            liveRegion = LiveRegionMode.Polite
                            customActions = blaettern
                        },
                ) {
                    BegrenzteSchrift(1.5f) {
                        AnimatedContent(
                            targetState = oben to titel,
                            transitionSpec = {
                                (fadeIn(Bewegung.weich()) + slideInVertically(Bewegung.weich()) { it / 3 })
                                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
                            },
                            label = "Kopf",
                        ) { (o, t) ->
                            Column {
                                val klein = MaterialTheme.typography.labelLarge
                                val gross = if (quer) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium
                                // Wird es eng (quer, große Schrift), werden die Texte kleiner statt abgeschnitten
                                Text(
                                    o,
                                    style = klein,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = klein.fontSize),
                                )
                                Text(
                                    t,
                                    style = gross,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = gross.fontSize),
                                )
                            }
                        }
                    }
                }
                if (quer) blaetternNach?.let { b ->
                    BlaetternPfeil(pfeilWeiter, 1, b)
                    if (!zeigtHeute) HeuteKnopf(zurueckZuHeute)
                } else if (!offen) blaetternNach?.let { b ->
                    // „Heute“ links vom Pfeil: so bleibt der Pfeil beim Weiterblättern unter dem Finger
                    if (!zeigtHeute) HeuteKnopf(zurueckZuHeute, mitText = LocalConfiguration.current.screenWidthDp >= 400 && LocalDensity.current.fontScale <= 1.1f)
                    BlaetternPfeil(pfeilWeiter, 1, b)
                }
                // Handy quer: Ansichten mit in der Kopfzeile, so bleibt mehr Höhe für den Kalender
                if (quer) {
                    Spacer(Modifier.width(8.dp))
                    Ansichtswahl(ansicht, ansichten, Modifier.weight(if (zeigtHeute) 1.8f else 1.5f), waehlen)
                }
                // Foldable: Blättern mit in der Kopfzeile, spart eine Zeile (Platz für die ganze Woche)
                if (offen) blaetternNach?.let { b ->
                    Blaettern(
                        pfeilZurueck, pfeilWeiter, b, Modifier.width(360.dp),
                        kurzZurueck = pfeilZurueck.substringBefore(' '), kurzWeiter = pfeilWeiter.substringBefore(' '),
                        immerKurz = true, onHeute = zurueckZuHeute.takeIf { !zeigtHeute },
                    )
                }
                }
                Spacer(Modifier.width(8.dp))
                WerkzeugPille(werkzeuge)
            }
            }
        },
        floatingActionButton = {
            // Plus sitzt fest in der unteren Leiste (verdeckt nichts). Nur ohne Leiste (alle Listen aus) schwebt er rechts unten.
            if (!plusInDerLeiste && darfSchreiben) {
                PlusKnopf(
                    onClick = { onNeuerTermin(neuerTerminTag()) },
                    onLange = { sprechen = true },
                )
            }
        },
    ) { innen ->
        Column(Modifier.padding(innen)) {
            AbgleichLeiste(kalender, onFamilie)
            // Ansicht wählen: sichtbare Schalter oben (unten sind die Bereiche Kalender, Einkauf, Aufgaben …)
            if (!quer && (ansichten.size > 1 || ansicht !in ansichten)) Ansichtswahl(ansicht, ansichten, Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = if (offen) 6.dp else 2.dp), waehlen)
            hinweis()
            // Countdowns (Urlaub, Geburtstage …) oben in Woche und Liste
            val vorfreude = remember(daten, heute, geburtstagCountdown) {
                Countdown.kommende(daten, heute, geburtstage = geburtstagCountdown).take(10)
            }
            AnimatedVisibility(
                // Handy quer nur in der Agenda: in der Woche bliebe sonst kaum Höhe für die Tage
                visible = countdown && vorfreude.isNotEmpty() && ((ansicht == Ansicht.WOCHE && !quer) || ansicht == Ansicht.LISTE),
                enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
                exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
            ) {
                VorfreudeLeiste(vorfreude, daten, onTermin = zeigeTermin)
            }
            // Nach unten ziehen: sofort abgleichen
            PullToRefreshBox(
                isRefreshing = zieht,
                onRefresh = {
                    scope.launch {
                        zieht = true
                        kalender.abgleichen(vonHand = true)
                        zieht = false
                    }
                },
            ) {
            AnimatedContent(
                targetState = ansicht,
                transitionSpec = { seitlich { it.ordinal } },
                label = "Ansicht",
            ) { aktuelleAnsicht ->
                when (aktuelleAnsicht) {
                    Ansicht.TAG -> Row(Modifier.fillMaxSize()) {
                    HorizontalPager(state = tagSeiten, beyondViewportPageCount = 1, modifier = Modifier.weight(1f)) { seite ->
                        TagSeite(
                            tag = heute.plusDays((seite - Zeitraum.START).toLong()),
                            heute = heute,
                            jetzt = jetzt,
                            daten = daten,
                            onTermin = zeigeTermin,
                        )
                    }
                    if (offen) {
                        // Rechte Hälfte: was nach dem gezeigten Tag kommt, oder der angetippte Termin
                        val gezeigt = heute.plusDays((tagSeiten.currentPage - Zeitraum.START).toLong())
                        Seitenspalte(
                            termin = offenerTermin,
                            daten = daten,
                            heute = heute,
                            jetzt = jetzt,
                            zeigtAlle = false,
                            onTermin = zeigeTermin,
                            onSchliessen = { offenerTermin = null },
                            onBearbeiten = bearbeiten,
                            modifier = Modifier.weight(1f),
                            ab = maxOf(heute, gezeigt.plusDays(1)),
                            mitRand = false,
                        )
                    }
                    }
                    Ansicht.WOCHE -> HorizontalPager(state = wochenSeiten, beyondViewportPageCount = 1) { seite ->
                        WochenSeite(
                            montag = Zeitraum.montag(heute).plusWeeks((seite - Zeitraum.START).toLong()),
                            heute = heute,
                            jetzt = jetzt,
                            daten = daten,
                            onTag = oeffneTag,
                            onTermin = zeigeTermin,
                            onNaechste = { blaetternNach?.invoke(1) },
                        )
                    }
                    Ansicht.PLANER -> PlanerSeite(
                        liste = planerListe,
                        heute = heute,
                        jetzt = jetzt,
                        daten = daten,
                        onTag = oeffneTag,
                        onTermin = zeigeTermin,
                    )
                    Ansicht.MONAT -> HorizontalPager(state = monatsSeiten, modifier = Modifier.ruhigerGrund()) { seite ->
                        MonatsSeite(
                            monat = Zeitraum.monat(heute).plusMonths((seite - Zeitraum.START).toLong()),
                            heute = heute,
                            jetzt = jetzt,
                            daten = daten,
                            onTag = oeffneTag,
                            onTermin = zeigeTermin,
                        )
                    }
                    Ansicht.LISTE -> ListenSeite(heute = heute, jetzt = jetzt, daten = daten, onTermin = zeigeTermin)
                }
            }
            }
        }
    }

    if (zweiSpalten) {
        Seitenspalte(
            termin = offenerTermin,
            daten = daten,
            heute = heute,
            jetzt = jetzt,
            zeigtAlle = ansicht == Ansicht.LISTE,
            onTermin = zeigeTermin,
            onSchliessen = { offenerTermin = null },
            onBearbeiten = bearbeiten,
        )
    }
    }

    // Handy und kleines Tablet: Details als Blatt von unten
    if (!zweiSpalten && !(offen && ansicht == Ansicht.TAG)) offenerTermin?.let { termin ->
        TerminDetails(termin, daten, onSchliessen = { offenerTermin = null }, onBearbeiten = bearbeiten)
    }

    if (sprechen) {
        SprachBlatt(
            daten = eigene,
            onWeg = { sprechen = false },
            onEintragen = { t ->
                sprechen = false
                scope.launch {
                    try {
                        onMeldung(gleichEintragen(kalender, t))
                    } catch (e: Exception) {
                        onMeldung(Meldung(e.message ?: "Eintragen hat nicht geklappt."))
                    }
                }
            },
            onAnpassen = { satz ->
                sprechen = false
                onBearbeiten(Auftrag(null, heute, satz = satz))
            },
        )
    }
}

/** Runder Knopf „Neuer Termin“: gibt beim Drücken leicht nach und vibriert kurz. */
@OptIn(ExperimentalFoundationApi::class)
/** Kleine Pille mit dem Namen der angezeigten Familie und Pfeil nach unten (nur bei mehreren Familien). */
@Composable
private fun FamilienPille(name: String, onClick: () -> Unit) {
    val haptik = rememberHaptik()
    Surface(
        onClick = { haptik.tippen(); onClick() },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .padding(start = 14.dp, top = 8.dp)
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp)
            .clearAndSetSemantics {
                contentDescription = "$name, Familie wechseln"
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbole.Familie, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            BegrenzteSchrift(1.3f) {
                Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
            }
            Icon(
                Symbole.Weiter,
                contentDescription = null,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = 90f },
            )
        }
    }
}

@Composable
private fun PlusKnopf(onClick: () -> Unit, onLange: () -> Unit) {
    val haptik = rememberHaptik()
    val druck = remember { MutableInteractionSource() }
    val gedrueckt by druck.collectIsPressedAsState()
    val groesse by animateFloatAsState(if (gedrueckt) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "Plus")
    val schema = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer { scaleX = groesse; scaleY = groesse }
            .size(60.dp)
            .weicherSchatten(CircleShape, 10.dp)
            .clip(CircleShape)
            .background(schema.primary)
            .combinedClickable(
                interactionSource = druck,
                indication = ripple(color = schema.onPrimary),
                role = Role.Button,
                onClickLabel = "Neuen Termin anlegen",
                onLongClickLabel = "Termin per Sprache",
                onLongClick = { haptik.deutlich(); onLange() },
                onClick = { haptik.tippen(); onClick() },
            )
            .semantics { contentDescription = "Neuer Termin" },
    ) {
        Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(30.dp))
    }
}

/**
 * Schalter Tag · Woche · Monat · Planer · Agenda: eine runde Leiste, die gewählte Ansicht ist gefüllt.
 * Jeder Platz ist so breit wie sein Wort (plus Rand); reicht die Breite nicht (Handy quer, große Schrift),
 * wird die Schrift kleiner statt dass Wörter abgeschnitten werden oder über die Markierung ragen.
 */
@Composable
private fun Ansichtswahl(ansicht: Ansicht, gewaehlte: List<Ansicht>, modifier: Modifier = Modifier, onAnsicht: (Ansicht) -> Unit) {
    // Über die Suche oder Hilfe geöffnet, obwohl ausgeblendet: solange mit anzeigen, damit man weiß, wo man ist
    val ansichten = if (ansicht in gewaehlte) gewaehlte else gewaehlte + ansicht
    val haptik = rememberHaptik()
    val schema = MaterialTheme.colorScheme
    BegrenzteSchrift(1.1f) {
        val stil = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        val messer = rememberTextMeasurer()
        BoxWithConstraints(
            modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(schema.surfaceContainer)
                .padding(3.dp),
        ) {
            val dichte = LocalDensity.current
            val woerter = ansichten.map { messer.measure(it.titel, stil, softWrap = false, maxLines = 1).size.width.toFloat() }
            val platz = constraints.maxWidth.toFloat()
            // Sehr eng (Handy quer): schmalerer Rand, sonst wird das letzte Wort abgeschnitten
            val breit = with(dichte) { 10.dp.toPx() }
            val rand = if (woerter.sum() * 0.75f + breit * 2 * woerter.size > platz) with(dichte) { 5.dp.toPx() } else breit
            val noetig = woerter.sum() + rand * 2 * woerter.size
            // Zu eng: zuerst die Schrift verkleinern (höchstens auf 70 %), der Rand bleibt
            val faktor = if (noetig <= platz) 1f else ((platz - rand * 2 * woerter.size) / woerter.sum()).coerceIn(0.7f, 1f)
            val schrift = stil.fontSize * faktor
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                ansichten.forEachIndexed { i, eintrag ->
                    val an = eintrag == ansicht
                    val hinten by animateColorAsState(if (an) schema.primary else Color.Transparent, Bewegung.weich(), label = "Ansicht")
                    val vorne by animateColorAsState(if (an) schema.onPrimary else schema.onSurfaceVariant, Bewegung.weich(), label = "Ansicht")
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            // Platz nach Wortlänge: lange Wörter („Agenda“) bekommen mehr, kurze („Tag“) weniger
                            .weight(woerter[i] * faktor + rand * 2)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(hinten)
                            .selectable(selected = an, role = Role.Tab) {
                                if (!an) haptik.tippen()
                                onAnsicht(eintrag)
                            },
                    ) {
                        Text(
                            eintrag.titel,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = schrift,
                            fontWeight = if (an) FontWeight.Bold else FontWeight.SemiBold,
                            color = vorne,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
