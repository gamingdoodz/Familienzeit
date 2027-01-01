package de.gamingdoodz.familienzeit.ui.kalender

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Moeglichkeit
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.UmfrageInhalt
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.KlappZeile
import de.gamingdoodz.familienzeit.ui.termin.MehrKarte
import de.gamingdoodz.familienzeit.ui.termin.Pille
import de.gamingdoodz.familienzeit.ui.termin.TagDialog
import de.gamingdoodz.familienzeit.ui.termin.ZeitDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal enum class AntwortArt(val titel: String) { TEXT("Text"), TAG("Tag"), ORT("Ort") }

/** Fragen zum Antippen, damit man nicht vor einem leeren Feld sitzt. */
private val IDEEN = listOf(
    "Welcher Tag passt?" to AntwortArt.TAG,
    "Was essen wir?" to AntwortArt.TEXT,
    "Wo treffen wir uns?" to AntwortArt.ORT,
)

private class Eingabe(text: String = "", tag: LocalDate? = null, zeit: LocalTime? = null) {
    var text by mutableStateOf(text)
    var tag by mutableStateOf(tag)
    var zeit by mutableStateOf(zeit)
}

private val tagKurz = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)

/** Neue Abstimmung: erst nur Frage und Antworten, alles andere klappt man bei Bedarf auf. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AbstimmungNeu(
    termin: Termin?,
    beschaeftigt: Boolean,
    leiste: SnackbarHostState,
    onZurueck: () -> Unit,
    onStart: (UmfrageInhalt, zeigen: Boolean) -> Unit,
    heute: LocalDate = LocalDate.now(),
) {
    BackHandler(onBack = onZurueck)
    var frage by remember { mutableStateOf("") }
    var art by remember { mutableStateOf(AntwortArt.TEXT) }
    val texte = remember { mutableStateListOf(Eingabe(), Eingabe()) }
    val tage = remember { mutableStateListOf<Eingabe>() }
    // null = noch nicht selbst eingestellt: Bei Tagen passt oft mehr als einer
    var mehrere by remember { mutableStateOf<Boolean?>(null) }
    var schluss by remember { mutableStateOf<LocalDate?>(null) }
    var anonym by remember { mutableStateOf(false) }
    var zeigen by remember { mutableStateOf(false) }
    var tagFuer by remember { mutableStateOf<Eingabe?>(null) }
    var tagNeu by remember { mutableStateOf(false) }
    var zeitFuer by remember { mutableStateOf<Eingabe?>(null) }
    var schlussWaehlen by remember { mutableStateOf(false) }

    val mehreres = mehrere ?: (art == AntwortArt.TAG)
    val moeglich = moeglichkeiten(
        art, texte.map { it.text }, tage.map { it.tag!! to it.zeit },
    )
    val fertig = frage.isNotBlank() && moeglich.size >= 2

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text("Neue Abstimmung", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(
            Modifier.padding(innen).imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Zweispaltig(
                abstand = 14.dp,
                auchQuer = true,
                links = {
                    UmfrageKarte {
                        OutlinedTextField(
                            value = frage,
                            onValueChange = { frage = it.take(120) },
                            label = { Text("Frage") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (frage.isBlank()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IDEEN.forEach { (text, a) ->
                                    SuggestionChip(onClick = { frage = text; art = a }, label = { KnopfText(text) }, shape = MaterialTheme.shapes.extraLarge)
                                }
                            }
                        }
                    }
                },
                rechts = {
                    UmfrageKarte {
                        Text("Antworten", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Umschalter(AntwortArt.entries, art, { it.titel }, { art = it })
                        if (art == AntwortArt.TAG) {
                            tage.forEach { z ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Pille(tagKurz.format(z.tag), onClick = { tagFuer = z })
                                        Pille(z.zeit?.let { "${uhrzeit.format(it)} Uhr" } ?: "Uhrzeit", onClick = { zeitFuer = z }, betont = z.zeit != null)
                                    }
                                    Entfernen(tagKurz.format(z.tag)) { tage.remove(z) }
                                }
                            }
                            if (tage.size < Umfrage.HOECHSTENS_MOEGLICH) Dazu("Tag dazu") { tagNeu = true }
                        } else {
                            texte.forEachIndexed { nr, z ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = z.text,
                                        onValueChange = { z.text = it.take(100) },
                                        label = { Text(if (art == AntwortArt.ORT) "Ort ${nr + 1}" else "Antwort ${nr + 1}") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (texte.size > 2) Entfernen("Antwort ${nr + 1}") { texte.remove(z) }
                                }
                            }
                            if (texte.size < Umfrage.HOECHSTENS_MOEGLICH) Dazu(if (art == AntwortArt.ORT) "Ort dazu" else "Antwort dazu") { texte.add(Eingabe()) }
                        }
                    }
                    MehrKarte {
                        KlappZeile(Symbole.Einstellungen, "Mehr", (if (mehreres) "Mehrere Antworten" else "Eine Antwort") + if (anonym) ", anonym" else "") {
                            Schalter("Anonym", "Niemand sieht, wer was gewählt hat. Ergebnis ab ${Umfrage.ANONYM_AB} Stimmen", anonym) { anonym = it }
                            Schalter("Mehrere Antworten", null, mehreres) { mehrere = it }
                            Schalter(if (anonym) "Gäste sehen das Ergebnis" else "Gäste sehen die Antworten", if (anonym) "Sonst sieht es nur die Familie" else "Sonst sieht sie nur die Familie", zeigen) { zeigen = it }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Antworten bis", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Pille(schluss?.let { tagKurz.format(it) } ?: "Ohne Ende", onClick = { schlussWaehlen = true }, betont = schluss != null)
                                if (schluss != null) Entfernen("Enddatum") { schluss = null }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            onStart(
                                UmfrageInhalt(
                                    zusage = false, von = "", frage = UmfrageInhalt.kurz(frage, 120), moeglich = moeglich, mehrere = mehreres, anonym = anonym,
                                    schluss = schluss?.plusDays(1)?.atStartOfDay(ZoneId.systemDefault())?.toInstant(),
                                ),
                                zeigen,
                            )
                        },
                        enabled = fertig && !beschaeftigt,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { KnopfText("Abstimmung starten", style = MaterialTheme.typography.titleMedium) }
                    if (!fertig) Leise("Schreib eine Frage und mindestens zwei Antworten.")
                },
            )
        }
    }

    if (tagNeu) TagDialog(tage.lastOrNull()?.tag?.plusDays(1) ?: termin?.beginn?.takeIf { it >= heute } ?: heute, heute, { tagNeu = false }) { tage.add(Eingabe(tag = it, zeit = tage.lastOrNull()?.zeit)) }
    tagFuer?.let { z -> TagDialog(z.tag!!, heute, { tagFuer = null }) { z.tag = it } }
    zeitFuer?.let { z -> ZeitDialog(z.zeit ?: termin?.von ?: LocalTime.of(18, 0), "Uhrzeit", { zeitFuer = null }) { z.zeit = it } }
    if (schlussWaehlen) TagDialog(schluss ?: heute.plusDays(7), heute, { schlussWaehlen = false }) { schluss = it }
}

/** Aus den Eingaben die Antworten, ohne Leeres und Doppeltes, Tage der Reihe nach. */
internal fun moeglichkeiten(art: AntwortArt, texte: List<String>, tage: List<Pair<LocalDate, LocalTime?>>): List<Moeglichkeit> =
    if (art == AntwortArt.TAG) {
        tage.distinct().sortedWith(compareBy({ it.first }, { it.second ?: LocalTime.MIN }))
            .mapIndexed { i, (tag, zeit) -> Moeglichkeit("${i + 1}", Umfrage.wann(tag, zeit), tag, zeit) }
    } else {
        texte.map { UmfrageInhalt.kurz(it, 100) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            .mapIndexed { i, t -> Moeglichkeit("${i + 1}", t, istOrt = art == AntwortArt.ORT) }
    }

@Composable
private fun Dazu(titel: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        KnopfText(titel)
    }
}

@Composable
private fun Entfernen(was: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Symbole.Schliessen, contentDescription = "$was entfernen") }
}

@Composable
private fun Schalter(titel: String, text: String?, an: Boolean, onAendern: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().schalterZeile(an, onAendern), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.bodyLarge)
            text?.let { Leise(it) }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = an, onCheckedChange = null)
    }
}
