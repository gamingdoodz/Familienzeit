package de.gamingdoodz.familienzeit.ui.kalender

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.listen.Liste
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Aufgaben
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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

enum class Ansicht(val titel: String, val symbol: ImageVector) {
    TAG("Tag", Symbole.Tag),
    WOCHE("Woche", Symbole.Woche),
    PLANER("Planer", Symbole.Planer),
    MONAT("Monat", Symbole.Monat),
    LISTE("Liste", Symbole.Liste),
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
    onEinstellungen: () -> Unit,
    onMeldung: (Meldung) -> Unit = {},
    onSuche: () -> Unit = {},
    onKinder: () -> Unit = {},
    onEinkauf: () -> Unit = {},
    funktionen: Set<Funktion> = Funktion.entries.toSet(),
    countdown: Boolean = true,
    geburtstagCountdown: Boolean = true,
    /** Ansicht beim Öffnen (Einstellungen → Kalender, Standard Woche). */
    startAnsicht: Ansicht = Ansicht.WOCHE,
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
    val daten = kalender.daten
    var zieht by remember { mutableStateOf(false) }
    var offenerTermin by remember { mutableStateOf<Termin?>(null) }
    // Termin per Sprache: Blatt offen
    var sprechen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val tagSeiten = rememberPagerState(initialPage = Zeitraum.START) { Zeitraum.SEITEN }
    val wochenSeiten = rememberPagerState(initialPage = Zeitraum.START) { Zeitraum.SEITEN }
    // Planer läuft fortlaufend nach unten; oben steht die aktuelle Woche (mit dem Vortag im Blick)
    val planerListe = rememberLazyListState(
        // Mo–Do ab dem Wochenband (die ganze Woche bis heute ist zu sehen), Fr–So ab Mittwoch
        initialFirstVisibleItemIndex = planerIndex(0) + if (heute.dayOfWeek.value <= 4) 0 else 3,
    )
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
        val t = kalender.termin(id)?.takeIf { !it.imPapierkorb }
        when {
            t != null -> offenerTermin = (tag?.let { t.vorkommenAm(it) }) ?: t
            tag != null -> oeffneTag(tag)
        }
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

    Scaffold(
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            ) {
                Column(
                    Modifier
                        .weight(1f)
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
                                Text(
                                    o,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    t,
                                    style = MaterialTheme.typography.headlineMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // Werkzeuge gesammelt in einer runden Leiste
                val pille = CircleShape
                Row(
                    Modifier
                        .weicherSchatten(pille, 4.dp)
                        .background(kartenFarbe(), pille)
                        .padding(horizontal = 2.dp),
                ) {
                    val farbe = MaterialTheme.colorScheme.onSurfaceVariant
                    IconButton(onClick = onSuche) {
                        Icon(Symbole.Lupe, contentDescription = "Suchen", tint = farbe)
                    }
                    IconButton(onClick = onKinder) {
                        Icon(Symbole.Kinder, contentDescription = "Kinderansicht", tint = farbe)
                    }
                    IconButton(onClick = onFamilie) {
                        Icon(Symbole.Familie, contentDescription = "Familie", tint = farbe)
                    }
                    IconButton(onClick = onEinstellungen) {
                        Icon(Symbole.Einstellungen, contentDescription = "Einstellungen", tint = farbe)
                    }
                }
            }
        },
        bottomBar = {
            val haptik = rememberHaptik()
            NavigationBar(
                containerColor = kartenFarbe(),
                tonalElevation = 0.dp,
                modifier = Modifier.weicherSchatten(androidx.compose.ui.graphics.RectangleShape, 12.dp),
            ) {
                Ansicht.entries.forEach { eintrag ->
                    NavigationBarItem(
                        selected = ansicht == eintrag,
                        onClick = { if (ansicht != eintrag) haptik.tippen(); ansicht = eintrag },
                        icon = { Icon(eintrag.symbol, contentDescription = null) },
                        // Fünf Reiter: Schrift wächst nur begrenzt mit, damit nichts umbricht
                        label = { BegrenzteSchrift(1.3f) { Text(eintrag.titel, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) } },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        },
        floatingActionButton = {
            // Breite Leiste unten: links „Heute“ (nur wenn man weggeblättert hat), rechts Sprache und Neuer Termin.
            // Platz dazwischen lässt Tippen auf die Termine darunter durch.
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth().padding(start = 32.dp, bottom = 4.dp),
            ) {
                AnimatedVisibility(
                    visible = (seiten != null || ansicht == Ansicht.PLANER) && !zeigtHeute,
                    enter = fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich()),
                    exit = fadeOut(Bewegung.weich()) + scaleOut(Bewegung.weich()),
                ) {
                    val haptik = rememberHaptik()
                    ExtendedFloatingActionButton(
                        onClick = { haptik.tippen(); zurueckZuHeute() },
                        modifier = Modifier.padding(bottom = 6.dp).height(48.dp).clearAndSetSemantics {
                            contentDescription = "Heute"
                            role = Role.Button
                            onClick { zurueckZuHeute(); true }
                        },
                        icon = { Icon(Symbole.Heute, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        text = { BegrenzteSchrift(1.4f) { Text("Heute", style = MaterialTheme.typography.labelLarge, maxLines = 1) } },
                        shape = CircleShape,
                        containerColor = kartenFarbe(),
                        contentColor = MaterialTheme.colorScheme.primary,
                        elevation = FloatingActionButtonDefaults.elevation(3.dp, 4.dp, 3.dp, 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Listen (Einkauf, Aufgaben): kleiner runder Knopf über dem Plus, Zahl = was fehlt und was heute dran ist
                    // Nur mit eingeschalteten Listen; die Zahl zählt nur, was an ist.
                    if (funktionen.isNotEmpty()) {
                        val aufgabenHeute = remember(kalender.aufgaben, kalender.haken, kalender.daten.personen, funktionen) {
                            if (Funktion.AUFGABEN !in funktionen) 0
                            else Aufgaben.liste(kalender.aufgaben, kalender.haken, LocalDate.now(), personen = kalender.daten.personen.map { it.id }.toSet()).offenHeute
                        }
                        val einkauf = if (Funktion.EINKAUF in funktionen) kalender.einkauf.count { !it.erledigt } else 0
                        EinkaufKnopf(einkauf + aufgabenHeute, Liste.an(funktionen).joinToString(", ") { it.titel }, onEinkauf)
                    }
                    // Kinder dürfen nur ansehen
                    if (darfSchreiben) {
                        // Runder Plus-Knopf rechts am Rand: klein genug, dass er nichts Wichtiges verdeckt.
                        // Lange drücken: Termin per Sprache.
                        PlusKnopf(
                            onClick = { onNeuerTermin(neuerTerminTag()) },
                            onLange = { sprechen = true },
                        )
                    }
                }
            }
        },
    ) { innen ->
        Column(Modifier.padding(innen)) {
            AbgleichLeiste(kalender, onFamilie)
            // Countdowns (Urlaub, Geburtstage …) oben in Woche und Liste
            val vorfreude = remember(daten, heute, geburtstagCountdown) {
                Countdown.kommende(daten, heute, geburtstage = geburtstagCountdown).take(10)
            }
            AnimatedVisibility(
                visible = countdown && vorfreude.isNotEmpty() && (ansicht == Ansicht.WOCHE || ansicht == Ansicht.LISTE),
                enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
                exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
            ) {
                VorfreudeLeiste(vorfreude, daten, onTermin = zeigeTermin)
            }
            // Blättern per Knopf (Wischen findet nicht jeder): fest über der Seite, nichts verdeckt die Knöpfe
            seiten?.let { s ->
                val (zurueck, weiter) = when (ansicht) {
                    Ansicht.TAG -> "Vortag" to "Nächster Tag"
                    Ansicht.MONAT -> "Voriger Monat" to "Nächster Monat"
                    else -> "Vorige Woche" to "Nächste Woche"
                }
                Blaettern(zurueck, weiter, { r ->
                    scope.launch { s.animateScrollToPage((s.currentPage + r).coerceIn(0, s.pageCount - 1)) }
                })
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
                transitionSpec = {
                    fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
                },
                label = "Ansicht",
            ) { aktuelleAnsicht ->
                when (aktuelleAnsicht) {
                    Ansicht.TAG -> HorizontalPager(state = tagSeiten, beyondViewportPageCount = 1) { seite ->
                        TagSeite(
                            tag = heute.plusDays((seite - Zeitraum.START).toLong()),
                            heute = heute,
                            jetzt = jetzt,
                            daten = daten,
                            onTermin = zeigeTermin,
                        )
                    }
                    Ansicht.WOCHE -> HorizontalPager(state = wochenSeiten, beyondViewportPageCount = 1) { seite ->
                        WochenSeite(
                            montag = Zeitraum.montag(heute).plusWeeks((seite - Zeitraum.START).toLong()),
                            heute = heute,
                            jetzt = jetzt,
                            daten = daten,
                            onTag = oeffneTag,
                            onTermin = zeigeTermin,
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
                    Ansicht.MONAT -> HorizontalPager(state = monatsSeiten) { seite ->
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

    offenerTermin?.let { termin ->
        TerminDetails(
            termin,
            daten,
            onSchliessen = { offenerTermin = null },
            onBearbeiten = if (darfSchreiben && !daten.beispiel) {
                { a ->
                    offenerTermin = null
                    onBearbeiten(a)
                }
            } else {
                null
            },
        )
    }

    if (sprechen) {
        SprachBlatt(
            daten = daten,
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

/** Kleiner runder Knopf zu den Listen (Einkauf, Aufgaben, Essen), mit Zahl der offenen Sachen. */
@Composable
private fun EinkaufKnopf(offen: Int, namen: String, onClick: () -> Unit) {
    val haptik = rememberHaptik()
    val schema = MaterialTheme.colorScheme
    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .weicherSchatten(CircleShape, 6.dp)
                .clip(CircleShape)
                .background(kartenFarbe())
                .clickable(role = Role.Button, onClickLabel = "Listen öffnen") { haptik.tippen(); onClick() }
                .semantics { contentDescription = if (offen > 0) "Listen: $namen, $offen offen" else "Listen: $namen" },
        ) {
            Icon(Symbole.Listen, contentDescription = null, tint = schema.primary, modifier = Modifier.size(24.dp))
        }
        if (offen > 0) {
            Badge(
                containerColor = schema.tertiary,
                contentColor = schema.onTertiary,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp),
            ) { Text(if (offen > 99) "99+" else "$offen", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/** Runder Knopf „Neuer Termin“: gibt beim Drücken leicht nach und vibriert kurz. */
@OptIn(ExperimentalFoundationApi::class)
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
        Icon(Symbole.Plus, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(30.dp))
    }
}
