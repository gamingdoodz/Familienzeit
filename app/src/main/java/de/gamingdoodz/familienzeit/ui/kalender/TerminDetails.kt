package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import de.gamingdoodz.familienzeit.ui.gruss.Grusskarte
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import de.gamingdoodz.familienzeit.benachrichtigung.Texte
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Vorfreude
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val datumLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Zeitraum.DEUTSCH)
private val datumGeburt = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)
/** Weniger Rand als sonst: zwei Knöpfe nebeneinander, auch bei großer Schrift einzeilig. */
private val KNOPF_RAND = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private val datumKurz = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)

/**
 * Termin ansehen. [termin] ist das angetippte Vorkommen (bei Serien mit dessen Datum).
 * [onBearbeiten] null: nur ansehen (Kinder, Beispielfamilie).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TerminDetails(
    termin: Termin,
    daten: Kalenderdaten,
    onSchliessen: () -> Unit,
    onBearbeiten: ((Auftrag) -> Unit)? = null,
    /** Ganze Seiten anbieten (Grußkarte, Kalenderdatei …); nicht in Kinderansicht und Wandmodus. */
    seiten: Boolean = true,
) {
    ModalBottomSheet(
        onDismissRequest = onSchliessen,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        TerminDetailsInhalt(
            termin, daten, onBearbeiten, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp), onEntfernt = onSchliessen,
            onSeite = if (seiten) { { onSchliessen() } } else null,
        )
    }
}

/** Inhalt der Termin-Details: im Blatt von unten (Handy) oder in der Spalte neben dem Kalender (Tablet). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TerminDetailsInhalt(
    termin: Termin,
    daten: Kalenderdaten,
    onBearbeiten: ((Auftrag) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Wird aufgerufen, wenn von hier eine ganze Seite aufgeht (Grußkarte, Kalenderdatei …): Blatt schließen. null = keine Seiten anbieten. */
    onSeite: (() -> Unit)? = {},
    /** Ein geteilter Termin wurde aus diesem Kalender entfernt (Details schließen). */
    onEntfernt: () -> Unit = {},
) {
    val context = LocalContext.current
    // Termin einer anderen Familie (gemeinsame Ansicht): nur ansehen, ändern geht dort
    val fremd = termin.familie
    val darfEntfernen = termin.kopie && fremd == null && onBearbeiten != null
    val darfFragen = onBearbeiten != null
    @Suppress("NAME_SHADOWING")
    val onBearbeiten = if (fremd != null || termin.kopie) null else onBearbeiten
    // Neuer Termin in der Spalte: Frage nach der Serie zurücksetzen
    var serieFragen by remember(termin.id, termin.beginn) { mutableStateOf(false) }
    var teilen by remember(termin.id, termin.beginn) { mutableStateOf(false) }
    if (teilen) TeilenBlatt(termin, daten, onSeite, onSchliessen = { teilen = false })
    // Geburtstag: Änderungen gelten für alle Jahre ab dem Geburtsjahr, nicht erst ab dem angetippten
    val alleJahre = daten.termin(termin.id)?.let(Geburtstage::alleJahre) == true
    val serienStart = daten.termin(termin.id)?.beginn ?: termin.beginn
    val personen = daten.personenVon(termin)
    val farben = farbenVon(termin, personen)
    run {
        Column(
            modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                FarbStreifen(farben, Modifier.fillMaxHeight(), breite = 8.dp)
                Spacer(Modifier.width(16.dp))
                Text(termin.titel, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            }
            val wann = when {
                termin.mehrtaegig -> "${datumKurz.format(termin.beginn)} bis ${datumKurz.format(termin.ende)}"
                else -> datumLang.format(termin.beginn)
            }
            val uhr = when {
                termin.geburtstagVon != null -> personen.firstOrNull()?.geburtstag
                    ?.let { "Geboren am ${datumGeburt.format(it)}" } ?: "Geburtstag"
                termin.geburtstagName != null -> termin.alter?.let { "Geboren ${termin.beginn.year - it}" }
                    ?: if (onBearbeiten != null) "Geburtsjahr fehlt, unter „Bearbeiten“ eintragen" else "Geburtstag"
                termin.ganztaegig -> "Ganztägig"
                termin.bis != null -> "${uhrzeit.format(termin.von)} bis ${uhrzeit.format(termin.bis)} Uhr"
                else -> "${uhrzeit.format(termin.von)} Uhr"
            }
            Zeile(Symbole.Heute, wann, uhr)
            // Wer sieht das? (nur bei privaten Terminen)
            de.gamingdoodz.familienzeit.ui.termin.sichtKurz(termin, daten.personen)?.let {
                Zeile(Symbole.Schloss, it, if (termin.sicht == de.gamingdoodz.familienzeit.daten.Sicht.NUR_FUER && termin.nurFuer.isNotEmpty()) "und wer ihn eingetragen hat" else null)
            }
            // Countdown: wie lange noch (bei Geburtstagen immer)
            val heute = LocalDate.now()
            if ((termin.countdown || termin.istGeburtstag) && !termin.ende.isBefore(heute)) {
                val v = Vorfreude(termin, Countdown.schlafen(heute, termin.beginn), laeuft = termin.beginn.isBefore(heute))
                Zeile(
                    Symbole.Sanduhr,
                    Countdown.text(v),
                    if (v.tage >= 1 && !v.laeuft) "${v.tage} × schlafen" else null,
                )
            }
            termin.wiederholung?.let { w ->
                Zeile(Symbole.Wiederholen, w.titel, termin.wiederholenBis?.let { "bis ${datumKurz.format(it)}" })
            }
            // Ort antippen öffnet die Karte
            termin.ort?.let { ort ->
                Zeile(Symbole.Ort, ort, "Antippen für die Karte", onClick = { karteOeffnen(context, ort) })
            }
            Texte.bringtHolt(termin, daten)?.let { Zeile(Symbole.Auto, it) }
            // Erscheint auch in anderen Gruppen (deren Namen kennt nur, wer selbst dabei ist)
            if (termin.geteiltIn.isNotEmpty() && fremd == null && !termin.privat) {
                val app = context.applicationContext as? de.gamingdoodz.familienzeit.FamilienZeit
                val namen = app?.weitere.orEmpty().filter { it.konto.familieId in termin.geteiltIn && app!!.gruppen.zeigt(termin, it) }
                    .map { it.konto.familienName.ifBlank { "Familie" } }
                val unbekannt = termin.geteiltIn.keys.any { g -> app?.weitere.orEmpty().none { it.konto.familieId == g } }
                if (namen.isNotEmpty() || unbekannt) {
                    Zeile(Symbole.Teilen, "Auch in " + (namen + listOfNotNull("einer anderen Gruppe".takeIf { unbekannt })).joinToString(" und "))
                }
            }
            // Das Geburtsjahr steht schon oben beim Tag
            (if (termin.geburtstagName != null) Geburtstage.ohneJahr(termin.notiz).ifBlank { null } else termin.notiz)?.let { Zeile(Symbole.Notiz, it) }
            if (personen.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    personen.forEach { p ->
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = farbeVon(p).copy(alpha = 0.16f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                            ) {
                                PersonBild(p, groesse = 36.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
            // Geburtstag: schöne Grußkarte statt Termin weitergeben
            val geburtstagskind = if (termin.geburtstagVon != null) personen.firstOrNull()?.name else termin.geburtstagName
            val mitGruss = termin.istGeburtstag && onSeite != null && geburtstagskind != null
            if (termin.istGeburtstag && onSeite != null && geburtstagskind != null) {
                Button(
                    onClick = {
                        Grusskarte.oeffnen(geburtstagskind, termin.alter)
                        onSeite()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(Symbole.Geschenk, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    KnopfText("Gruß senden", style = MaterialTheme.typography.titleMedium)
                }
            }
            if (termin.kopie && fremd == null) GeteiltHinweis(termin, darfEntfernen, onEntfernt)
            if (fremd != null) {
                val familien = (context.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).familien
                val name = daten.person(de.gamingdoodz.familienzeit.daten.Gemeinsam.personId(fremd))?.name ?: "der anderen Familie"
                Text(
                    "Aus $name. Ändern geht nur dort.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { de.gamingdoodz.familienzeit.ui.familie.Wechsel.starten(familien, fremd, termin.id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { KnopfText("Zu $name wechseln") }
            }
            // „Wer kommt?“ mit dem Zwischenstand. Nur eigene Termine: bei anderen Familien gehören die Antworten dorthin
            if (onSeite != null && !daten.beispiel && fremd == null && termin.geburtstagVon == null) {
                val stand = WerKommt.kurz(LocalUmfragen.current, termin)
                if (stand != null || darfFragen) TeilenZeile(Symbole.Haken, WER_KOMMT_TITEL, stand ?: "Familie und Gäste fragen") {
                    WerKommt.oeffnen(termin)
                    onSeite()
                }
            }
            // Zwei Knöpfe nebeneinander: Teilen (alles Weitere im Blatt dahinter) und Bearbeiten
            val bearbeitbar = onBearbeiten != null && termin.geburtstagVon == null
            AnimatedContent(targetState = serieFragen && bearbeitbar, label = "Bearbeiten") { fragen ->
                if (!fragen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { teilen = true },
                            // Bei Geburtstagen ist „Gruß senden“ der wichtigste Knopf, sonst „Bearbeiten“, wenn man darf
                            colors = if (mitGruss || bearbeitbar) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                            contentPadding = KNOPF_RAND,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        ) {
                            Icon(Symbole.Teilen, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText("Teilen", style = MaterialTheme.typography.titleMedium)
                        }
                        if (bearbeitbar) Button(
                            onClick = {
                                when {
                                    termin.wiederholung == null -> onBearbeiten?.invoke(Auftrag(termin.id, termin.beginn))
                                    alleJahre && termin.ganztaegig -> onBearbeiten?.invoke(Auftrag(termin.id, serienStart))
                                    else -> serieFragen = true
                                }
                            },
                            colors = if (mitGruss) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                            contentPadding = KNOPF_RAND,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        ) {
                            Icon(Symbole.Stift, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText("Bearbeiten", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    // Serie: nur dieses Mal oder ab hier alle
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Was möchtest du ändern?", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(
                            onClick = { onBearbeiten?.invoke(Auftrag(termin.id, termin.beginn, nurDieses = true)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { KnopfText(if (alleJahre) "Nur dieses Jahr" else "Nur diesen Termin") }
                        FilledTonalButton(
                            onClick = { onBearbeiten?.invoke(Auftrag(termin.id, if (alleJahre) serienStart else termin.beginn, nurDieses = false)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            KnopfText(
                                when {
                                    alleJahre -> "Alle Jahre"
                                    termin.beginn.isAfter(serienStart) -> "Diesen und alle folgenden"
                                    else -> "Alle Termine"
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Aus einer anderen Gruppe geteilt: geändert wird das Original. Wer dort auch dabei ist, kommt direkt hin. */
@Composable
private fun GeteiltHinweis(termin: Termin, darfEntfernen: Boolean, onEntfernt: () -> Unit) {
    val app = LocalContext.current.applicationContext as? de.gamingdoodz.familienzeit.FamilienZeit
    // Den Namen der anderen Gruppe sieht nur, wer selbst in ihr ist
    val quelle = app?.weitere?.firstOrNull { k -> k.daten.termine.any { termin.id in it.geteiltIn.values } }
    val original = quelle?.daten?.termine?.firstOrNull { termin.id in it.geteiltIn.values }
    val name = quelle?.konto?.familienName?.ifBlank { "Familie" }
    var fragen by remember(termin.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Text(
        if (name != null) "Geteilt aus $name. Ändern geht nur dort." else "Aus einer anderen Gruppe geteilt. Ändern geht nur dort.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (app != null && quelle != null && original != null) {
        OutlinedButton(
            onClick = { de.gamingdoodz.familienzeit.ui.familie.Wechsel.starten(app.familien, quelle.konto.platz, original.id) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { KnopfText("Zu $name wechseln") }
    }
    if (app != null && darfEntfernen) {
        TextButton(onClick = { fragen = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            KnopfText("Hier entfernen", color = MaterialTheme.colorScheme.error)
        }
    }
    if (fragen && app != null) {
        AlertDialog(
            onDismissRequest = { fragen = false },
            title = { Text("„${termin.titel}“ hier entfernen?") },
            text = { Text("Er verschwindet bei allen in dieser Gruppe und liegt 30 Tage im Papierkorb. In der anderen Gruppe bleibt er stehen.") },
            confirmButton = {
                TextButton(onClick = {
                    fragen = false
                    scope.launch { if (runCatching { app.kalender.inPapierkorb(termin.id) }.isSuccess) onEntfernt() }
                }) { KnopfText("Entfernen", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { fragen = false }) { KnopfText("Abbrechen") } },
        )
    }
}

@Composable
private fun Zeile(symbol: ImageVector, text: String, unten: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
    ) {
        Icon(symbol, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            unten?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
