package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import de.gamingdoodz.familienzeit.ui.listen.ListenKopf
import de.gamingdoodz.familienzeit.ui.listen.LocalWerkzeuge
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Freiraum
import de.gamingdoodz.familienzeit.ui.termin.Meldung
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.termin.Pille
import de.gamingdoodz.familienzeit.ui.termin.ZeitDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.paarweise
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Titel der Seite, der Kachel unter „Alle Funktionen“ und des Punkts in der Hilfe. */
const val FREIE_ZEIT_TITEL = "Freie Zeit"

/** So viele Wochen zeigt die Seite zuerst, und so viele kommen mit „Weitere Wochen“ dazu. */
const val FREIE_ZEIT_WOCHEN = 4
private const val HOECHSTENS_WOCHEN = 52

private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)
private val tagMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)
private val tagKurz = DateTimeFormatter.ofPattern("EE", Zeitraum.DEUTSCH)

/** Wann alle gewählten Personen Zeit haben, nach Wochen. Antippen trägt dort gleich etwas ein. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreieZeitBildschirm(
    daten: Kalenderdaten,
    einstellungen: Einstellungen,
    darfSchreiben: Boolean,
    /** null = Bereich der Leiste, dann ohne Pfeil. */
    onZurueck: (() -> Unit)?,
    onTermin: (Auftrag) -> Unit,
    wochen: Int,
    onMehrWochen: () -> Unit,
    meldung: Meldung? = null,
    onMeldungWeg: () -> Unit = {},
    stand: LazyListState = rememberLazyListState(),
    ab: LocalDateTime = FreieZeit.naechsteHalbe(LocalDateTime.now()),
) {
    val heute = LocalDate.now()
    val wer = daten.personen.map { it.id }.filter { it !in einstellungen.freieZeitOhne }
    val dauer = einstellungen.freieZeitDauer
    val nurFrei = einstellungen.freieZeitWochenende
    val werktagsAb = LocalTime.ofSecondOfDay(einstellungen.freieZeitWerktags * 60L)
    // Volle Wochen: die letzte hört nicht mitten in der Woche auf
    val bis = Zeitraum.montag(heute).plusWeeks(wochen.toLong()).minusDays(1)
    val tage = remember(daten, wer, ab, bis, dauer, nurFrei, werktagsAb) {
        FreieZeit.finden(daten, wer.toSet(), ab, bis, dauer, nurFrei, werktagsAb).groupBy { Zeitraum.montag(it.tag) }
    }
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    LaunchedEffect(meldung) {
        val m = meldung ?: return@LaunchedEffect
        val ergebnis = leiste.showSnackbar(
            message = m.text,
            actionLabel = if (m.rueckgaengig != null) "Rückgängig" else null,
            withDismissAction = m.rueckgaengig != null,
            duration = if (m.rueckgaengig != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (ergebnis == SnackbarResult.ActionPerformed) m.rueckgaengig?.let { r -> scope.launch { runCatching { r() } } }
        onMeldungWeg()
    }

    Scaffold(
        containerColor = de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund(),
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            // In der Leiste derselbe Kopf wie bei den Listen, als eigene Seite die übliche Zeile
            if (LocalWerkzeuge.current != null) {
                Column(Modifier.statusBarsPadding()) { ListenKopf("Wann alle können", FREIE_ZEIT_TITEL, onZurueck) }
            } else {
                TopAppBar(
                    title = { Text(FREIE_ZEIT_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    navigationIcon = { if (onZurueck != null) IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                )
            }
        },
    ) { innen ->
        val zwei = doppelt()
        LazyColumn(
            state = stand,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = innen.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            // Unter dem Kopf abschneiden: er ist durchsichtig, sonst liefe die Liste durch den Titel
            modifier = Modifier.padding(top = innen.calculateTopPadding()).fillMaxSize(),
        ) {
            if (daten.personen.isEmpty()) {
                item(key = "leer") { Hinweis("Noch keine Personen", "Lege sie unter Einstellungen → Familie an, dann findet die App eure gemeinsame Zeit.") }
                return@LazyColumn
            }
            item(key = "suche") { Suche(daten, wer, einstellungen, werktagsAb) }
            if (wer.isEmpty()) {
                item(key = "niemand") { Hinweis("Wer soll Zeit haben?", "Tippe oben mindestens eine Person an.") }
                return@LazyColumn
            }
            if (tage.isEmpty()) {
                item(key = "nichts") {
                    Hinweis("Nichts gefunden", "Bis ${tagMonat.format(bis)} habt ihr keine gemeinsame Zeit. Versuch es kürzer oder mit weniger Personen.")
                }
            }
            paarweise(tage.entries.toList(), zwei, key = { "w${it.key}" }, abstand = 16.dp) { (montag, liste), m ->
                Column(m.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        Zeitraum.wocheName(montag, heute),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp).semantics { heading() },
                    )
                    liste.forEach { t ->
                        TagKarte(t, heute, daten, alle = wer, onFenster = if (darfSchreiben) {
                            { f -> onTermin(Auftrag(null, t.tag, freiraum = Freiraum(f, dauer, wer))) }
                        } else {
                            null
                        })
                    }
                }
            }
            if (wochen < HOECHSTENS_WOCHEN) {
                item(key = "mehr") {
                    FilledTonalButton(onClick = onMehrWochen, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp)) {
                        KnopfText("Weitere Wochen", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** Wer, wie lange und an welchen Tagen. */
@Composable
private fun Suche(daten: Kalenderdaten, wer: List<String>, einstellungen: Einstellungen, werktagsAb: LocalTime) {
    var zeitDialog by remember { mutableStateOf(false) }
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Zweispaltig(
                abstand = 10.dp,
                auchQuer = true,
                links = {
                    Ueberschrift("Wer soll Zeit haben?")
                    PersonenWahl(daten.personen, wer) { neu ->
                        einstellungen.setzeFreieZeitOhne(daten.personen.map { it.id }.toSet() - neu.toSet())
                    }
                },
                rechts = {
                    Ueberschrift("Wie lange mindestens?")
                    Umschalter(FreieZeit.Dauer.entries, einstellungen.freieZeitDauer, { it.titel }, einstellungen::setzeFreieZeitDauer)
                    Row(
                        Modifier.fillMaxWidth().schalterZeile(einstellungen.freieZeitWochenende, einstellungen::setzeFreieZeitWochenende),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Nur am Wochenende", style = MaterialTheme.typography.bodyLarge)
                            Text("Und an Feiertagen", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = einstellungen.freieZeitWochenende, onCheckedChange = null)
                    }
                    if (!einstellungen.freieZeitWochenende) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Montag bis Freitag ab", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Weil Arbeit und Schule oft nicht im Kalender stehen",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Pille(uhrzeit.format(werktagsAb), onClick = { zeitDialog = true }, betont = true)
                        }
                    }
                },
            )
        }
    }
    if (zeitDialog) {
        ZeitDialog(werktagsAb, "Montag bis Freitag ab", onWeg = { zeitDialog = false }) { einstellungen.setzeFreieZeitWerktags(it.hour * 60 + it.minute) }
    }
}

@Composable
private fun Ueberschrift(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })

/** Links der Tag, rechts jede freie Zeit als eigene Zeile zum Antippen, darunter was an dem Tag ganztägig ansteht. */
@Composable
private fun TagKarte(t: FreieZeit.Tag, heute: LocalDate, daten: Kalenderdaten, alle: List<String>, onFenster: ((FreieZeit.Fenster) -> Unit)?) {
    val leise = MaterialTheme.colorScheme.onSurfaceVariant
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
        Row(Modifier.padding(12.dp)) {
            Column(
                Modifier.widthIn(min = 56.dp).clearAndSetSemantics { contentDescription = tagLang.format(t.tag) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("${t.tag.dayOfMonth}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1)
                Text(
                    if (t.tag == heute) "Heute" else tagKurz.format(t.tag).removeSuffix("."),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (t.tag == heute) MaterialTheme.colorScheme.primary else leise,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                t.fenster.forEach { f -> FensterZeile(t.tag, f, onFenster?.let { { it(f) } }) }
                val zeilen = listOfNotNull(t.feiertag) + t.hinweise.map { h ->
                    // Betrifft es nur manche, steht dabei, wen
                    val namen = daten.personenVon(h).filter { it.id in alle }
                    if (h.istGeburtstag || namen.size == alle.size) h.titel else namen.joinToString(", ") { it.name } + ": " + h.titel
                }
                if (zeilen.isNotEmpty()) {
                    Text(zeilen.distinct().joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = leise, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun FensterZeile(tag: LocalDate, f: FreieZeit.Fenster, onClick: (() -> Unit)?) {
    val zeit = if (f.ganzerTag) "Ganzer Tag" else spanne(f)
    val vorlesen = tagLang.format(tag) + ", " + (if (f.ganzerTag) "ganzer Tag" else "${uhrzeit.format(f.von)} bis ${uhrzeit.format(f.bis)} Uhr") + " frei"
    val farbe = MaterialTheme.colorScheme.primaryContainer
    val inhalt: @Composable () -> Unit = {
        Row(
            Modifier.clearAndSetSemantics {}.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KnopfText(zeit, textAlign = TextAlign.Start, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
            if (!f.ganzerTag) {
                Spacer(Modifier.width(8.dp))
                Text(stunden(f.minuten), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            if (onClick != null) {
                Spacer(Modifier.width(8.dp))
                Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            color = farbe,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$vorlesen, Termin eintragen" },
        ) { inhalt() }
    } else {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = farbe,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = vorlesen },
        ) { inhalt() }
    }
}

/** „16–21 Uhr“, mit Minuten „16:30–21:00“: passt auch mit großer Schrift in eine Zeile. */
private fun spanne(f: FreieZeit.Fenster): String =
    if (f.von.minute == 0 && f.bis.minute == 0) "${f.von.hour}–${f.bis.hour} Uhr" else "${uhrzeit.format(f.von)}–${uhrzeit.format(f.bis)}"

/** „5 Std.“ oder „2:30 Std.“. */
private fun stunden(minuten: Long): String =
    if (minuten % 60 == 0L) "${minuten / 60} Std." else "${minuten / 60}:${(minuten % 60).toString().padStart(2, '0')} Std."

@Composable
private fun Hinweis(titel: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Symbole.Uhr, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(56.dp))
        Text(titel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
