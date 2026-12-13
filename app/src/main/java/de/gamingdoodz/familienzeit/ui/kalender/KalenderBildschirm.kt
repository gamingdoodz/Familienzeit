package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.animation.AnimatedContent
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
    countdown: Boolean = true,
    geburtstagCountdown: Boolean = true,
) {
    // Start ist immer die Woche.
    var ansicht by rememberSaveable { mutableStateOf(Ansicht.WOCHE) }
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
    val monatsSeiten = rememberPagerState(initialPage = Zeitraum.START) { Zeitraum.SEITEN }
    val seiten: PagerState? = when (ansicht) {
        Ansicht.TAG -> tagSeiten
        Ansicht.WOCHE -> wochenSeiten
        Ansicht.MONAT -> monatsSeiten
        Ansicht.LISTE -> null
    }
    val versatz = (seiten?.currentPage ?: Zeitraum.START) - Zeitraum.START
    val zeigtHeute = versatz == 0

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
            Ansicht.WOCHE -> if (versatz == 0) heute else Zeitraum.montag(heute).plusWeeks(versatz.toLong())
            Ansicht.MONAT -> if (versatz == 0) heute else Zeitraum.monat(heute).plusMonths(versatz.toLong()).atDay(1)
            Ansicht.LISTE -> heute
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = {
                    // Bildschirmleser: Titel ist Überschrift, wird beim Blättern angesagt,
                    // und Blättern geht auch ohne Wischen über die Aktionen.
                    val blaettern = seiten?.let { s ->
                        val wort = when (ansicht) {
                            Ansicht.TAG -> "Tag"
                            Ansicht.WOCHE -> "Woche"
                            else -> "Monat"
                        }
                        val vorher = if (ansicht == Ansicht.WOCHE) "Vorherige" else "Vorheriger"
                        val nachher = if (ansicht == Ansicht.WOCHE) "Nächste" else "Nächster"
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
                    Text(
                        text = Zeitraum.titel(ansicht, heute, versatz),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                            customActions = blaettern
                        },
                    )
                },
                actions = {
                    AnimatedVisibility(
                        visible = seiten != null && !zeigtHeute,
                        enter = fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich()),
                        exit = fadeOut(Bewegung.weich()) + scaleOut(Bewegung.weich()),
                    ) {
                        // Auf schmalen Handys reicht das Symbol, damit der Titel Platz hat
                        val schmal = LocalConfiguration.current.screenWidthDp < 380
                        FilledTonalButton(
                            onClick = { scope.launch { seiten?.animateScrollToPage(Zeitraum.START) } },
                            modifier = Modifier.padding(end = 4.dp).then(
                                if (schmal) Modifier.semantics { contentDescription = "Heute" } else Modifier,
                            ),
                        ) {
                            Icon(Symbole.Heute, contentDescription = null, modifier = Modifier.size(20.dp))
                            if (!schmal) Text("Heute", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    IconButton(onClick = onSuche) {
                        Icon(Symbole.Lupe, contentDescription = "Suchen")
                    }
                    IconButton(onClick = onKinder) {
                        Icon(Symbole.Kinder, contentDescription = "Kinderansicht")
                    }
                    IconButton(onClick = onFamilie) {
                        Icon(Symbole.Familie, contentDescription = "Familie")
                    }
                    IconButton(onClick = onEinstellungen) {
                        Icon(Symbole.Einstellungen, contentDescription = "Einstellungen")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            NavigationBar {
                Ansicht.entries.forEach { eintrag ->
                    NavigationBarItem(
                        selected = ansicht == eintrag,
                        onClick = { ansicht = eintrag },
                        icon = { Icon(eintrag.symbol, contentDescription = null) },
                        label = { Text(eintrag.titel) },
                    )
                }
            }
        },
        floatingActionButton = {
            // Kinder dürfen nur ansehen
            if (darfSchreiben) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Termin per Sprache: kleiner runder Knopf über dem großen Plus
                FloatingActionButton(
                    onClick = { sprechen = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics {
                        contentDescription = "Termin per Sprache"
                        role = Role.Button
                        onClick { sprechen = true; true }
                    },
                ) {
                    Icon(Symbole.Mikrofon, contentDescription = null, modifier = Modifier.size(26.dp))
                }
                ExtendedFloatingActionButton(
                    onClick = { onNeuerTermin(neuerTerminTag()) },
                    // Name fest setzen: der Text im Knopf kommt beim Bildschirmleser sonst nicht sicher an.
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "Neuer Termin"
                        role = Role.Button
                        onClick { onNeuerTermin(neuerTerminTag()); true }
                    },
                    icon = { Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(28.dp)) },
                    text = { Text("Neuer Termin", style = MaterialTheme.typography.titleMedium) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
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
