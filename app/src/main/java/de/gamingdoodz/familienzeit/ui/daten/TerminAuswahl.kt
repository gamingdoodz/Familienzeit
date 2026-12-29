package de.gamingdoodz.familienzeit.ui.daten

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.NormalText
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Heißt überall gleich: im Menü, unter „Teilen“ und auf der Seite selbst. */
const val TERMINE_TEILEN_TITEL = "Mehrere Termine teilen"

/** Mehrere Termine ankreuzen und zusammen als Kalenderdatei (ICS) schicken. */
object TerminAuswahl {
    /** Gesetzt, wenn die Seite geöffnet werden soll: id des schon angekreuzten Termins oder leer. */
    var auftrag by mutableStateOf<String?>(null)

    fun oeffnen(terminId: String = "") {
        auftrag = terminId
    }

    /**
     * Was zur Wahl steht: jeder kommende Termin einmal, Serien mit dem nächsten Mal, nach Datum.
     * [vorn] (der geöffnete Termin) steht zuerst, auch wenn er schon vorbei ist.
     */
    fun liste(daten: Kalenderdaten, vorn: String, heute: LocalDate = LocalDate.now()): List<Termin> {
        val erster = daten.termin(vorn)
        val rest = daten.termine
            .filter { it.id != vorn && !it.imPapierkorb }
            .mapNotNull { Countdown.naechstes(it, heute) }
            .sortedWith(compareBy({ it.beginn }, { it.von }, { it.titel }))
        return listOfNotNull(erster?.let { Countdown.naechstes(it, heute) ?: it }) + rest
    }

    /** Alle Wörter der [frage] kommen in Titel, Ort oder bei den Personen vor. */
    fun passt(t: Termin, daten: Kalenderdaten, frage: String): Boolean {
        val woerter = frage.split(Regex("\\s+")).map { NormalText(it).normal }.filter { it.isNotEmpty() }
        if (woerter.isEmpty()) return true
        val text = NormalText((listOf(t.titel, t.ort.orEmpty()) + daten.personenVon(t).map { it.name }).joinToString(" ")).normal
        return woerter.all { it in text }
    }

    /** Die gewählten Termine, wie sie gespeichert sind (Serien als ganze Serie). */
    fun gewaehlte(daten: Kalenderdaten, ids: Collection<String>): List<Termin> = ids.mapNotNull(daten::termin).sortedBy { it.beginn }

    /** Name für Datei und Betreff: der gemeinsame Titel („Fußballspiel“), sonst „Termine“. */
    fun name(termine: List<Termin>): String = termine.map { it.titel }.distinct().singleOrNull() ?: "Termine"
}

private val tag = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)
private val tagJahr = DateTimeFormatter.ofPattern("EE d. MMM yyyy", Zeitraum.DEUTSCH)

private fun wann(t: Termin, heute: LocalDate): String {
    val f = if (t.beginn.year == heute.year) tag else tagJahr
    val zeit = when {
        t.mehrtaegig -> "bis ${f.format(t.ende)}"
        t.ganztaegig -> "ganztägig"
        else -> "${uhrzeit.format(t.von)} Uhr"
    }
    return listOfNotNull(f.format(t.beginn), zeit, t.wiederholung?.titel).joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminAuswahlBildschirm(daten: Kalenderdaten, vorn: String, onZurueck: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptik = rememberHaptik()
    val heute = LocalDate.now()
    var ids by rememberSaveable(vorn) { mutableStateOf(listOf(vorn).filter { it.isNotEmpty() }) }
    var frage by rememberSaveable(vorn) { mutableStateOf("") }
    var fehler by remember { mutableStateOf(false) }
    val alle = remember(daten, vorn, heute) { TerminAuswahl.liste(daten, vorn, heute) }
    val gezeigt = remember(alle, frage) { alle.filter { TerminAuswahl.passt(it, daten, frage) } }
    val gewaehlt = remember(daten, ids) { TerminAuswahl.gewaehlte(daten, ids) }
    val alleAn = gezeigt.isNotEmpty() && gezeigt.all { it.id in ids }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(TERMINE_TEILEN_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Unterleiste {
                Button(
                    onClick = {
                        val name = TerminAuswahl.name(gewaehlt)
                        scope.launch {
                            fehler = runCatching {
                                Dateien.dateiTeilen(context, name.take(40) + ".ics", Ics.schreiben(gewaehlt, daten, name), Ics.MIME, betreff = name)
                            }.isFailure
                        }
                    },
                    enabled = gewaehlt.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(Symbole.Teilen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    KnopfText(
                        when (gewaehlt.size) {
                            0 -> "Termine ankreuzen"
                            1 -> "1 Termin teilen"
                            else -> "${gewaehlt.size} Termine teilen"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        },
    ) { innen ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = innen.calculateTopPadding() + 4.dp, bottom = innen.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "kopf") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Kreuze an, was mit soll. Alles kommt als eine Datei an, die Google, Apple, Outlook und andere Kalender öffnen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    OutlinedTextField(
                        value = frage,
                        onValueChange = { frage = it.take(80) },
                        placeholder = { Text("Suchen, z. B. Fußball", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Erst mit einer Suche sinnvoll: „Fußball“ eintippen, alle auf einmal ankreuzen
                    if (frage.isNotBlank() && gezeigt.size > 1) {
                        TextButton(
                            onClick = {
                                haptik.tippen()
                                val sichtbar = gezeigt.map { it.id }
                                ids = if (alleAn) ids - sichtbar.toSet() else (ids + sichtbar).distinct()
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { KnopfText(if (alleAn) "Keinen davon" else "Alle ${gezeigt.size} ankreuzen") }
                    }
                }
            }
            if (gezeigt.isEmpty()) {
                item(key = "nichts") {
                    Text(
                        if (frage.isBlank()) "Es stehen keine Termine an." else "Kein kommender Termin passt dazu.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
                    )
                }
            }
            items(gezeigt, key = { it.id }) { t ->
                AuswahlZeile(t.titel, wann(t, heute), an = t.id in ids) { an -> ids = if (an) ids + t.id else ids - t.id }
            }
            if (fehler) {
                item(key = "fehler") {
                    Text("Das Teilen hat nicht geklappt. Bitte versuch es noch einmal.", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(4.dp))
                }
            }
        }
    }
}

@Composable
private fun AuswahlZeile(titel: String, wann: String, an: Boolean, onAn: (Boolean) -> Unit) {
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.fillMaxWidth().weicherSchatten(form, 3.dp).clip(form)) {
        Row(
            Modifier
                .toggleable(value = an, role = Role.Checkbox, onValueChange = rememberHaptik().schalterMit(onAn))
                .heightIn(min = 64.dp)
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(wann, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Checkbox(checked = an, onCheckedChange = null)
        }
    }
}
