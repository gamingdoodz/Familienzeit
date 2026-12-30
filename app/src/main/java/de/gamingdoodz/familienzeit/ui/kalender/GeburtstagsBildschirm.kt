package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import de.gamingdoodz.familienzeit.ui.listen.ListenKopf
import de.gamingdoodz.familienzeit.ui.listen.LocalWerkzeuge
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorfreude
import de.gamingdoodz.familienzeit.ui.daten.KONTAKTE_TITEL
import de.gamingdoodz.familienzeit.ui.daten.STAMMBAUM_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Meldung
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.paarweise
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Titel der Seite, der Kachel unter „Alle Funktionen“ und des Punkts in der Hilfe. */
const val GEBURTSTAGE_TITEL = "Geburtstagskalender"

private val monatJahr = DateTimeFormatter.ofPattern("LLLL yyyy", Zeitraum.DEUTSCH)
private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)
private val tagKurz = DateTimeFormatter.ofPattern("EE", Zeitraum.DEUTSCH)

/**
 * Alle Geburtstage der nächsten zwölf Monate, nach Monaten wie die Agenda: Personen der Familie
 * und Geburtstage, die als Termin eingetragen oder übernommen sind. Jeder steht genau einmal da.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeburtstagsBildschirm(
    daten: Kalenderdaten,
    darfSchreiben: Boolean,
    /** null = Bereich der Leiste, dann ohne Pfeil. */
    onZurueck: (() -> Unit)?,
    /** Neuen Geburtstag eintragen oder einen eingetragenen bearbeiten. */
    onTermin: (Auftrag) -> Unit,
    meldung: Meldung? = null,
    onMeldungWeg: () -> Unit = {},
    stand: LazyListState = rememberLazyListState(),
    heute: LocalDate = LocalDate.now(),
    /** Geburtstage aus einem Stammbaum holen. */
    onStammbaum: (() -> Unit)? = null,
    /** Geburtstage aus den Kontakten holen. */
    onKontakte: (() -> Unit)? = null,
) {
    val monate = remember(daten, heute) { Geburtstage.alle(daten, heute).groupBy { YearMonth.from(it.beginn) } }
    var offen by remember { mutableStateOf<Termin?>(null) }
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
                Column(Modifier.statusBarsPadding()) { ListenKopf("Die nächsten zwölf Monate", GEBURTSTAGE_TITEL, onZurueck) }
            } else {
                TopAppBar(
                    title = { Text(GEBURTSTAGE_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    navigationIcon = { if (onZurueck != null) IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                )
            }
        },
    ) { innen ->
        val zwei = doppelt()
        LazyColumn(
            state = stand,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = innen.calculateTopPadding() + 4.dp, bottom = innen.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (monate.isEmpty()) item(key = "leer") { KeineGeburtstage() }
            // Fester Knopf statt schwebendem: verdeckt nichts
            if (darfSchreiben) {
                item(key = "neu") {
                    FilledTonalButton(
                        onClick = { onTermin(Auftrag(null, heute, geburtstag = true)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Neuer Geburtstag", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (onKontakte != null) {
                    item(key = "kontakte") {
                        TextButton(onClick = onKontakte, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Symbole.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText(KONTAKTE_TITEL)
                        }
                    }
                }
                if (onStammbaum != null) {
                    item(key = "stammbaum") {
                        TextButton(onClick = onStammbaum, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Symbole.Importieren, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText(STAMMBAUM_TITEL)
                        }
                    }
                }
            }
            // Foldable und Tablet quer: je zwei Monate nebeneinander
            paarweise(monate.entries.toList(), zwei, key = { "m${it.key}" }, abstand = 16.dp) { (monat, liste), m ->
                Column(m.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        monatJahr.format(monat),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp).semantics { heading() },
                    )
                    liste.forEach { t -> GeburtstagsKarte(t, heute, daten, onClick = { offen = t }) }
                }
            }
        }
    }

    offen?.let { t ->
        TerminDetails(
            t,
            daten,
            onSchliessen = { offen = null },
            onBearbeiten = if (darfSchreiben && !daten.beispiel) {
                { a ->
                    offen = null
                    onTermin(a)
                }
            } else {
                null
            },
        )
    }
}

/** Links der Tag, dann „Lena wird 7“ und wie lange noch, rechts immer eine Torte, bei Personen der Familie davor ihr Bild. */
@Composable
private fun GeburtstagsKarte(t: Termin, heute: LocalDate, daten: Kalenderdaten, onClick: () -> Unit) {
    val personen = daten.personenVon(t)
    val farben = farbenVon(t, personen)
    val tf = terminFarben(farben.first(), kraeftig = true)
    val nochText = Countdown.text(Vorfreude(t, Countdown.schlafen(heute, t.beginn)))
    val form = MaterialTheme.shapes.large
    Surface(
        onClick = onClick,
        shape = form,
        color = tf.flaeche,
        contentColor = tf.text,
        modifier = Modifier
            .weicherSchatten(form, 3.dp)
            .fillMaxWidth()
            .semantics {
                contentDescription = listOfNotNull(t.titel, tagLang.format(t.beginn), nochText, "privat, nicht alle sehen ihn".takeIf { t.privat }).joinToString(", ")
            },
    ) {
        Row(
            Modifier
                .clearAndSetSemantics {}
                .height(IntrinsicSize.Min)
                .heightIn(min = 72.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (tf.streifen) {
                FarbStreifen(farben, Modifier.fillMaxHeight())
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.widthIn(min = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${t.beginn.dayOfMonth}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1)
                Text(tagKurz.format(t.beginn).removeSuffix("."), style = MaterialTheme.typography.labelLarge, color = tf.leise, maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (t.privat) {
                        Icon(Symbole.Schloss, contentDescription = null, tint = tf.leise, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(t.titel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, hyphens = Hyphens.Auto))
                }
                Text(nochText, style = MaterialTheme.typography.labelLarge, color = tf.leise)
            }
            Spacer(Modifier.width(8.dp))
            val person = personen.firstOrNull().takeIf { t.geburtstagVon != null }
            if (person != null) {
                PersonBild(person, groesse = 36.dp, rand = tf.bildRand)
                Spacer(Modifier.width(6.dp))
            }
            Icon(Symbole.Torte, contentDescription = null, modifier = Modifier.padding(6.dp).size(28.dp))
        }
    }
}

@Composable
private fun KeineGeburtstage() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Symbole.Torte, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(56.dp))
        Text("Noch keine Geburtstage", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "Wer unter Einstellungen → Familie einen Geburtstag hat, steht hier von selbst.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
