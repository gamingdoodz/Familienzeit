package de.gamingdoodz.familienzeit.ui.familie

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import kotlinx.coroutines.flow.first
import de.gamingdoodz.familienzeit.ui.theme.ZweiListen
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Zusammenlegen
import de.gamingdoodz.familienzeit.konto.GeraetVerbinden
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.kalender.PersonenStapel
import de.gamingdoodz.familienzeit.ui.kalender.farbeVon
import de.gamingdoodz.familienzeit.ui.personen.geburtstagText
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.konto.Gesperrt
import de.gamingdoodz.familienzeit.konto.Mitglied
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.Bild
import de.gamingdoodz.familienzeit.ui.konto.BilderStapel
import de.gamingdoodz.familienzeit.ui.konto.FamilienBild
import de.gamingdoodz.familienzeit.ui.konto.FehlerText
import de.gamingdoodz.familienzeit.ui.konto.GrosserKnopf
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.konto.NameAendern
import de.gamingdoodz.familienzeit.ui.konto.RollenSchild
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.WartenAufBestaetigung
import de.gamingdoodz.familienzeit.ui.konto.WartendeFamilie
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import kotlinx.coroutines.launch

/** Abschnitte unten auf der Seite Familie, zu denen man springen kann. */
enum class FamilienTeil { BILDSCHIRME, FAMILIEN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilieBildschirm(
    konto: Konto,
    kalender: Kalender,
    onZurueck: () -> Unit,
    onWillkommen: (Schritt) -> Unit,
    onEinladen: () -> Unit,
    onPerson: (String) -> Unit,
    onWeitere: () -> Unit = {},
    /** Gleich zu diesem Abschnitt rollen (Kachel „Mehrere Familien“ oder „PC und Fernseher“), danach [onGezeigt]. */
    zeige: FamilienTeil? = null,
    onGezeigt: () -> Unit = {},
) {
    val familien = (androidx.compose.ui.platform.LocalContext.current.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).familien
    val laden = rememberAktion()
    val antworten = rememberAktion()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (konto.nutzerId != null || konto.hatFamilie) laden.starte { konto.mitgliederLaden() } }

    var umbenennen by remember { mutableStateOf(false) }
    var gewaehlt by remember { mutableStateOf<Mitglied?>(null) }
    var entsperren by remember { mutableStateOf<Gesperrt?>(null) }
    var ende by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Familie", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    navigationIcon = {
                        IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                    },
                )
                // Dezenter Ladebalken statt Kreisel: der letzte Stand ist sofort da.
                AnimatedVisibility(laden.laeuft, enter = fadeIn(), exit = fadeOut()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                }
            }
        },
    ) { innen ->
        BildschirmKopplung(konto, kalender)
        AnimatedContent(
            targetState = konto.hatFamilie,
            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
            label = "Familie",
            modifier = Modifier.padding(innen),
        ) { hatFamilie ->
            if (!hatFamilie) {
                if (konto.wartetAuf != null) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).navigationBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { WartenAufBestaetigung(konto) }
                } else {
                    KeineFamilie(konto.sperrText ?: konto.hinweis, gesperrt = konto.gesperrtIn != null, onWillkommen)
                }
            } else {
                    val zwei = doppelt()
                    val personen = kalender.daten.personen
                    val gesperrte = konto.gesperrte.map { it.person }.toSet()
                    val ohnePerson = konto.mitglieder.filter { m -> personen.none { it.nutzer == m.id } }
                    // Foldable und Tablet quer: links die Menschen, rechts Bildschirme und der Rest
                    val menschen: LazyListScope.() -> Unit = {
                    item {
                        FamilienKopf(
                            name = konto.familienName,
                            personen = personen,
                            mitglieder = konto.mitglieder,
                            ohneHandy = personen.count { it.nutzer == null && it.id !in gesperrte },
                            darfBearbeiten = konto.istErsteller,
                            onBearbeiten = { umbenennen = true },
                        )
                    }
                    if (laden.fehler != null) {
                        item {
                            Text(
                                "${laden.fehler} Du siehst den letzten Stand.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    if (konto.istErsteller) {
                        if (konto.beitritte.isNotEmpty()) item(key = "beitritte") { Abschnitt("Möchte beitreten") }
                        items(konto.beitritte, key = { "b" + it.id }) { b ->
                            BeitrittKarte(
                                konto,
                                b,
                                antworten,
                                onBestaetigt = { dabei -> scope.launch { snackbar.showSnackbar(beitrittMeldung(b, dabei)) } },
                                onAbgelehnt = { scope.launch { snackbar.showSnackbar("${b.name.ifBlank { "Die Person" }} wurde abgelehnt.") } },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        item {
                            EinladenKarte(onClick = onEinladen)
                        }
                        item(key = "beitritt_schalter") { BeitrittSchalter(konto) }
                    } else if (konto.darfSchreiben) {
                        // Sonst sucht man den Knopf vergeblich
                        konto.mitglieder.firstOrNull { it.rolle == Rolle.ERSTELLER }?.name?.ifBlank { null }?.let { ersteller ->
                            item {
                                Text(
                                    "Einladen kann $ersteller.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }
                        }
                    }
                    item { Abschnitt("Personen im Kalender") }
                    // Jemand steht doppelt da (z. B. ohne Handy angelegt und beim Beitreten neu entstanden)
                    if (konto.darfSchreiben) {
                        doppeltePersonen(personen.filter { it.id !in gesperrte }).firstOrNull()?.let { (bleibt, weg) ->
                            // Mit Handy: nur auf dem eigenen Handy der Person, die anderen sehen nur den Hinweis
                            val selbst = Zusammenlegen.darf(bleibt, weg, konto.nutzerId)
                            item(key = "doppelt") {
                                DoppeltKarte(bleibt, weg, onClick = if (selbst) ({ onPerson(weg.id) }) else null, modifier = Modifier.animateItem())
                            }
                        }
                    }
                    // Zweimal Mitglied mit eigenem Konto (z. B. mit zwei Handys angemeldet): erst ein Handy umstellen
                    doppelteMitglieder(personen).firstOrNull()?.let { p ->
                        item(key = "doppelt_mitglied") { DoppeltMitgliedKarte(p.name, Modifier.animateItem()) }
                    }
                    items(personen, key = { "p" + it.id }) { p ->
                        PersonZeile(
                            person = p,
                            mitglied = p.nutzer?.let { id -> konto.mitglieder.firstOrNull { it.id == id } },
                            istIch = p.nutzer != null && p.nutzer == konto.nutzerId,
                            gesperrt = p.id in gesperrte,
                            onClick = { onPerson(p.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (konto.darfSchreiben) {
                        item(key = "neu") { PersonHinzufuegen(onClick = { onPerson("") }, modifier = Modifier.animateItem()) }
                    }
                    if (ohnePerson.isNotEmpty()) item { Abschnitt("Mitglieder") }
                    items(ohnePerson, key = { it.id }) { m ->
                        MitgliedZeile(
                            mitglied = m,
                            istIch = m.id == konto.nutzerId,
                            antippbar = konto.istErsteller && m.id != konto.nutzerId,
                            onClick = { gewaehlt = m },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (konto.gesperrte.isNotEmpty()) item(key = "gesperrt") { Abschnitt("Gesperrt") }
                    items(konto.gesperrte, key = { "g" + it.id }) { g ->
                        GesperrtZeile(g, personen.firstOrNull { it.id == g.person }, onEntsperren = { entsperren = g }, modifier = Modifier.animateItem())
                    }
                    }
                    val rest: LazyListScope.() -> Unit = {
                    item(key = "bildschirme") { BildschirmeKarte(konto, Modifier.padding(top = if (zwei) 0.dp else 16.dp)) }
                    // Mehrere Familien auf einem Handy (z. B. die eigene und die von Freunden)
                    if (familien.mehrere) {
                        item { Abschnitt("Deine Familien") }
                        items(familien.liste(), key = { "f" + it.platz }) { e ->
                            FamilienZeile(e, onClick = { Wechsel.starten(familien, e.platz) }, modifier = Modifier.animateItem())
                        }
                        item(key = "zusammen") {
                            val einstellungen = (androidx.compose.ui.platform.LocalContext.current.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).einstellungen
                            ZusammenSchalter(einstellungen.familienZusammen, einstellungen::setzeFamilienZusammen)
                        }
                    }
                    items(familien.wartende, key = { "w" + it.platz }) { w -> WartendeFamilie(w, Modifier.animateItem()) }
                    if (familien.weitereMoeglich) {
                        item(key = "weitere") {
                            WeitereFamilieKarte(onClick = onWeitere, modifier = Modifier.padding(top = if (familien.mehrere) 0.dp else 16.dp))
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { ende = true },
                            modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(56.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(
                                if (konto.istErsteller) KontoSymbole.Loeschen else KontoSymbole.Verlassen,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.size(8.dp))
                            KnopfText(if (konto.istErsteller) "Familie löschen" else "Familie verlassen")
                        }
                    }
                    }
                    val raender = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp)
                    val rollen = rememberLazyListState()
                    LaunchedEffect(zeige) {
                        val teil = zeige ?: return@LaunchedEffect
                        // Von hinten gezählt: erst kommen die Bildschirme, dann die Familien, zuletzt ein Knopf
                        val nachBildschirmen = (if (familien.mehrere) familien.liste().size + 2 else 0) + familien.wartende.size + (if (familien.weitereMoeglich) 1 else 0) + 1
                        val alle = snapshotFlow { rollen.layoutInfo.totalItemsCount }.first { it > nachBildschirmen }
                        rollen.scrollToItem(alle - nachBildschirmen - if (teil == FamilienTeil.BILDSCHIRME) 1 else 0)
                        onGezeigt()
                    }
                    if (zwei) {
                        ZweiListen(rememberLazyListState(), rollen, raender, 10.dp, links = menschen, rechts = rest)
                    } else {
                        LazyColumn(state = rollen, contentPadding = raender, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                            menschen()
                            rest()
                        }
                    }
            }
        }
    }

    // ---------- Dialoge ----------
    if (umbenennen) {
        val a = rememberAktion()
        NameAendern(
            titel = "Familie umbenennen",
            alt = konto.familienName,
            aktion = a,
            onSpeichern = { neu -> a.starte({ umbenennen = false }) { konto.familieUmbenennen(neu) } },
            onAbbrechen = { umbenennen = false },
        )
    }

    gewaehlt?.let { m ->
        MitgliedBlatt(
            konto = konto,
            mitglied = konto.mitglieder.firstOrNull { it.id == m.id } ?: m,
            onSchliessen = { gewaehlt = null },
            onWeg = { gesperrt ->
                gewaehlt = null
                scope.launch { snackbar.showSnackbar("${m.name.ifBlank { "Mitglied" }} ${if (gesperrt) "ist jetzt gesperrt" else "wurde entfernt"}.") }
            },
        )
    }

    entsperren?.let { g ->
        val a = rememberAktion()
        val name = g.name.ifBlank { "Diese Person" }
        var zurueck by remember(g.id) { mutableStateOf(true) }
        Bestaetigen(
            titel = "${g.name.ifBlank { "Person" }} entsperren?",
            text = "$name ist dann wieder in der Familie, mit allen Geräten und ohne neue Einladung. " +
                "Die Termine kommen von selbst, sobald dort die App offen ist.",
            knopf = "Entsperren",
            aktion = a,
            symbol = Symbole.Schloss,
            gefaehrlich = false,
            onJa = {
                a.starte({
                    entsperren = null
                    scope.launch {
                        snackbar.showSnackbar(
                            if (zurueck) "$name ist wieder dabei." else "Sperre aufgehoben. $name ist inzwischen in einer anderen Familie und braucht eine neue Einladung.",
                        )
                    }
                }) { zurueck = konto.entsperren(g) }
            },
            onAbbrechen = { entsperren = null },
        )
    }

    if (ende) {
        val a = rememberAktion()
        if (konto.istErsteller) {
            Bestaetigen(
                titel = "Familie löschen?",
                text = "Alle Termine, Personen und Vorlagen von ${konto.familienName} werden für alle Mitglieder gelöscht. " +
                    "Das lässt sich nicht rückgängig machen.",
                knopf = "Für immer löschen",
                aktion = a,
                symbol = KontoSymbole.Loeschen,
                onJa = { a.starte({ ende = false }) { konto.familieLoeschen() } },
                onAbbrechen = { ende = false },
            )
        } else {
            Bestaetigen(
                titel = "Familie verlassen?",
                text = "Du siehst die Termine von ${konto.familienName} dann nicht mehr. Zurück geht es nur mit einer neuen Einladung.",
                knopf = "Verlassen",
                aktion = a,
                symbol = KontoSymbole.Verlassen,
                onJa = { a.starte({ ende = false }) { konto.verlassen() } },
                onAbbrechen = { ende = false },
            )
        }
    }
}

// ---------------- Kopf mit Familienname ----------------

@Composable
private fun FamilienKopf(
    name: String,
    personen: List<Person>,
    mitglieder: List<Mitglied>,
    ohneHandy: Int,
    darfBearbeiten: Boolean,
    onBearbeiten: () -> Unit,
) {
    val farben = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    listOf(farben.primaryContainer, farben.surfaceContainerHigh, farben.tertiaryContainer.copy(alpha = 0.7f)),
                ),
            )
            .padding(24.dp),
    ) {
        Column(Modifier.animateContentSize()) {
            if (personen.isNotEmpty()) {
                PersonenStapel(personen, groesse = 56.dp, max = 6, rand = farben.surfaceContainerHigh)
            } else {
                BilderStapel(mitglieder, groesse = 52.dp)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                name.ifBlank { "Deine Familie" },
                style = MaterialTheme.typography.headlineMedium,
                color = farben.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append(if (mitglieder.size == 1) "1 Mitglied" else "${mitglieder.size} Mitglieder")
                    if (ohneHandy > 0) append(" · $ohneHandy ohne Handy")
                },
                style = MaterialTheme.typography.bodyLarge,
                color = farben.onPrimaryContainer.copy(alpha = 0.75f),
            )
        }
        if (darfBearbeiten) {
            IconButton(onClick = onBearbeiten, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(KontoSymbole.Bearbeiten, contentDescription = "Familie umbenennen", tint = farben.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun EinladenKarte(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(KontoSymbole.PersonPlus, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) }
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Jemanden einladen", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Per WhatsApp, Link oder QR-Code",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(KontoSymbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Abschnitt(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 2.dp),
    )
}

@Composable
private fun MitgliedZeile(
    mitglied: Mitglied,
    istIch: Boolean,
    antippbar: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .then(if (antippbar) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Bild(mitglied.name, mitglied.id, 48.dp)
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    buildString {
                        append(mitglied.name.ifBlank { "Ohne Namen" })
                        if (istIch) append(" (du)")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                mitglied.rolle?.let {
                    Text(
                        it.erklaerung,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            RollenSchild(mitglied.rolle)
        }
    }
}

@Composable
private fun PersonZeile(
    person: Person,
    mitglied: Mitglied?,
    istIch: Boolean,
    gesperrt: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val farbe = farbeVon(person)
    val heute = LocalDate.now()
    val geburtstag = geburtstagText(person, heute, kurz = true)
    val feiern = person.naechsterGeburtstag(heute) == heute
    Surface(
        onClick = onClick,
        color = if (feiern) farbe.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow) else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Farbstreifen links: die Farbe der Person auf einen Blick
            Box(Modifier.size(width = 5.dp, height = 44.dp).background(farbe, CircleShape))
            Spacer(Modifier.size(12.dp))
            PersonBild(person, 56.dp, rand = MaterialTheme.colorScheme.surfaceContainerLow)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    person.name + if (istIch) " (du)" else "",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        if (gesperrt) "Gesperrt" else if (person.nutzer == null) "Ohne Handy" else null,
                        geburtstag,
                    ).joinToString(" · ").ifBlank { mitglied?.rolle?.erklaerung ?: "Mitglied" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (feiern) farbe else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(8.dp))
            if (mitglied != null) {
                RollenSchild(mitglied.rolle)
            } else {
                Icon(KontoSymbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Gesperrtes Mitglied mit Knopf zum Entsperren (sieht nur der Ersteller). */
@Composable
private fun GesperrtZeile(gesperrt: Gesperrt, person: Person?, onEntsperren: () -> Unit, modifier: Modifier = Modifier) {
    val seit = Umwandlung.zeit(gesperrt.seit)?.atZone(ZoneId.systemDefault())?.format(seitDatum)
    val dazu = when (gesperrt.bildschirme) {
        0 -> null
        1 -> "auch 1 verbundener Bildschirm"
        else -> "auch ${gesperrt.bildschirme} verbundene Bildschirme"
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (person != null) PersonBild(person, 48.dp, rand = MaterialTheme.colorScheme.surfaceContainerLow) else Bild(gesperrt.name, gesperrt.id, 48.dp)
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(gesperrt.name.ifBlank { "Ohne Namen" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(seit?.let { "Seit $it" } ?: "Gesperrt", dazu).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.size(8.dp))
                Icon(Symbole.Schloss, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onEntsperren, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { KnopfText("Entsperren") }
        }
    }
}

private val seitDatum = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)

/** Gestrichelte Karte: neue Person ohne Handy, z. B. ein kleines Kind. */
@Composable
private fun PersonHinzufuegen(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val linie = MaterialTheme.colorScheme.outline
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    color = linie,
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                )
            },
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Symbole.PlusRund, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer) }
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Person ohne Handy hinzufügen", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Zum Beispiel kleine Kinder oder Oma",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------- Ohne Familie ----------------

@Composable
private fun KeineFamilie(hinweis: String?, gesperrt: Boolean, onWillkommen: (Schritt) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FamilienBild()
        Text(if (gesperrt) "Gerade gesperrt" else "Noch keine Familie", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            hinweis ?: "Gründe eine Familie und lade die anderen ein. Oder tritt mit einem Code bei.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        GrosserKnopf("Familie gründen") { onWillkommen(Schritt.GRUENDEN) }
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
            onClick = { onWillkommen(Schritt.BEITRETEN) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        ) {
            Icon(Symbole.QrCode, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(10.dp))
            KnopfText("Ich habe eine Einladung", style = MaterialTheme.typography.titleSmall)
        }
    }
}

// ---------------- Mitglied verwalten (nur Ersteller) ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MitgliedBlatt(konto: Konto, mitglied: Mitglied, onSchliessen: () -> Unit, onWeg: (gesperrt: Boolean) -> Unit) {
    val rolleAktion = rememberAktion()
    var sperren by remember { mutableStateOf(false) }
    var entfernen by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onSchliessen, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bild(mitglied.name, mitglied.id, 56.dp)
                Spacer(Modifier.size(16.dp))
                Text(mitglied.name.ifBlank { "Ohne Namen" }, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(24.dp))
            Text("Rolle", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            listOf(Rolle.ERWACHSENER, Rolle.KIND).forEach { r ->
                val aktiv = mitglied.rolle == r
                Surface(
                    onClick = { if (!aktiv) rolleAktion.starte { konto.rolleAendern(mitglied, r) } },
                    enabled = !rolleAktion.laeuft,
                    shape = MaterialTheme.shapes.large,
                    color = if (aktiv) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = aktiv, onClick = null)
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text(r.titel, style = MaterialTheme.typography.titleMedium)
                            Text(r.erklaerung, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            FehlerText(rolleAktion.fehler)
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = { sperren = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Symbole.Schloss, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                KnopfText("Sperren")
            }
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = { entfernen = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(KontoSymbole.Verlassen, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                KnopfText("Aus der Familie entfernen")
            }
        }
    }
    if (sperren) {
        val a = rememberAktion()
        val name = mitglied.name.ifBlank { "Diese Person" }
        val schirme = konto.bildschirme.filter { it.gekoppeltVon == mitglied.id }.joinToString(" und ") { it.name.ifBlank { "Bildschirm" } }
        Bestaetigen(
            titel = "${mitglied.name.ifBlank { "Mitglied" }} sperren?",
            text = "$name sieht dann auf keinem Gerät mehr etwas von eurer Familie und kommt mit diesem Konto auch per Einladung nicht zurück. " +
                (if (schirme.isNotEmpty()) "Auch gesperrt, weil von $name verbunden: $schirme. " else "") +
                "Entsperren kannst du jederzeit unter Familie.\n\nWas $name schon gesehen hat, lässt sich nicht zurückholen.",
            knopf = "Sperren",
            aktion = a,
            symbol = Symbole.Schloss,
            onJa = { a.starte({ sperren = false; onWeg(true) }) { konto.sperren(mitglied) } },
            onAbbrechen = { sperren = false },
        )
    }
    if (entfernen) {
        val a = rememberAktion()
        val schirme = konto.bildschirme.any { it.gekoppeltVon == mitglied.id }
        Bestaetigen(
            titel = "${mitglied.name.ifBlank { "Mitglied" }} entfernen?",
            text = "Das Handy sieht die Termine der Familie dann nicht mehr. Zurück geht es nur mit einer neuen Einladung." +
                if (schirme) " Bildschirme, die von dort verbunden wurden, werden getrennt." else "",
            knopf = "Entfernen",
            aktion = a,
            onJa = { a.starte({ entfernen = false; onWeg(false) }) { konto.entfernen(mitglied) } },
            onAbbrechen = { entfernen = false },
        )
    }
}

/** Paare (bleibt, weg) gleichnamiger Personen, die sich zusammenlegen lassen. */
internal fun doppeltePersonen(personen: List<Person>): List<Pair<Person, Person>> {
    val paare = mutableListOf<Pair<Person, Person>>()
    val schon = mutableSetOf<String>()
    for (a in personen) for (b in personen) {
        if (a.id >= b.id || a.id in schon || b.id in schon) continue
        if (a.id.startsWith("familie-") || b.id.startsWith("familie-")) continue
        if (!GeraetVerbinden.gleicherName(a.name, b.name)) continue
        Zusammenlegen.wasBleibt(a, b)?.let { paare += it; schon += a.id; schon += b.id }
    }
    return paare
}

/** Hinweis: „Gerda steht zweimal da“, Antippen öffnet die Person ohne Handy zum Zusammenlegen. */
@Composable
private fun DoppeltKarte(bleibt: Person, weg: Person, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val inhalt: @Composable () -> Unit = {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbole.Link, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text("${bleibt.name} steht zweimal da", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (onClick != null) "Antippen und zu einer Person zusammenlegen. Termine und Aufgaben bleiben erhalten."
                    else "Zusammenlegen kann ${bleibt.name} auf dem eigenen Handy (Einstellungen → Familie).",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (onClick != null) {
                Spacer(Modifier.size(8.dp))
                Icon(KontoSymbole.Weiter, contentDescription = null)
            }
        }
    }
    val farbe = MaterialTheme.colorScheme.tertiaryContainer
    val text = MaterialTheme.colorScheme.onTertiaryContainer
    if (onClick != null) {
        Surface(onClick = onClick, color = farbe, contentColor = text, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) { inhalt() }
    } else {
        Surface(color = farbe, contentColor = text, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) { inhalt() }
    }
}

/** Gleichnamige Personen, die beide mit einem eigenen Konto verknüpft sind (je eine pro Name). */
internal fun doppelteMitglieder(personen: List<Person>): List<Person> =
    personen.filter { it.nutzer != null && !it.id.startsWith("familie-") }
        .groupBy { it.name.trim().replace(Regex("\\s+"), " ").lowercase() }
        .filter { (name, liste) -> name.isNotEmpty() && liste.size > 1 }
        .map { it.value.first() }

/** „Gerda ist zweimal Mitglied“: so wird aus zwei Handys eine Person. */
@Composable
private fun DoppeltMitgliedKarte(name: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Symbole.Handy, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text("$name ist zweimal Mitglied", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Das sind wohl zwei Handys. Auf dem einen: Einstellungen → Konto und Geräte → Weiteres Gerät verbinden. " +
                        "Auf dem anderen: Einstellungen → Konto und Geräte → Konto von einem anderen Gerät holen und den QR-Code scannen. " +
                        "Danach ist $name auf beiden Handys dieselbe Person.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
