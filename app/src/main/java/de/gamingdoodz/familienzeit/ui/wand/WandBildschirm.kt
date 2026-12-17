package de.gamingdoodz.familienzeit.ui.wand

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabeZeile
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetails
import de.gamingdoodz.familienzeit.ui.kalender.TerminKarte
import de.gamingdoodz.familienzeit.ui.kalender.TerminZeile
import de.gamingdoodz.familienzeit.ui.kalender.istVorbei
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private val WOCHENTAG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")

/**
 * Wandmodus für ein altes Tablet an der Wand: große Uhr, heute mit Terminen, Aufgaben und Essen,
 * daneben die nächsten Tage. Bildschirm bleibt an, nachts gedimmt. Aufgaben lassen sich abhaken.
 */
@Composable
fun WandBildschirm(kalender: Kalender, funktionen: Set<Funktion> = Funktion.entries.toSet(), onZurueck: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptik = rememberHaptik()
    // Bildschirm an lassen, solange der Wandmodus offen ist
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val jetzt by produceState(LocalDateTime.now()) {
        while (true) {
            delay(20_000)
            value = LocalDateTime.now()
        }
    }
    WandInhalt(
        daten = remember(kalender.daten) { kalender.daten.ohnePrivate() }, // private Termine nie an der Wand
        // Ausgeschaltete Funktionen zeigt die Wand nicht
        aufgaben = if (Funktion.AUFGABEN in funktionen) kalender.aufgaben else emptyList(),
        haken = kalender.haken,
        essen = if (Funktion.ESSEN in funktionen) kalender.essen else emptyList(),
        jetzt = jetzt,
        onZurueck = onZurueck,
        onAbhaken = { p, an ->
            if (an) haptik.fertig() else haptik.schalter(false)
            scope.launch { runCatching { kalender.aufgabeAbhaken(p, an) } }
        },
    )
}

/** Inhalt ohne Kalender (auch für die Bilder der App). */
@Composable
fun WandInhalt(
    daten: Kalenderdaten,
    aufgaben: List<Aufgabe>,
    haken: List<Haken>,
    essen: List<Gericht>,
    jetzt: LocalDateTime,
    onZurueck: () -> Unit,
    onAbhaken: (Pflicht, Boolean) -> Unit,
) {
    val heute = jetzt.toLocalDate()
    val uhr = jetzt.toLocalTime()
    var offen by remember { mutableStateOf<Pair<Termin, LocalDate>?>(null) }
    // Nachts (22 bis 6 Uhr) gedimmt, damit es im Flur nicht blendet
    val nacht = uhr.hour >= 22 || uhr.hour < 6
    val hell by animateFloatAsState(if (nacht) 0.45f else 1f, label = "Nacht")
    val schema = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().background(schema.surface)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().alpha(hell)) {
            val breit = maxWidth > 700.dp
            if (breit) {
                Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item(key = "kopf") { Kopf(heute, uhr, onZurueck) }
                        heuteTeil(daten, aufgaben, haken, essen, heute, uhr, onAbhaken) { t, tag -> offen = t to tag }
                    }
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        naechsteTage(daten, essen, heute) { t, tag -> offen = t to tag }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "kopf") { Kopf(heute, uhr, onZurueck) }
                    heuteTeil(daten, aufgaben, haken, essen, heute, uhr, onAbhaken) { t, tag -> offen = t to tag }
                    naechsteTage(daten, essen, heute) { t, tag -> offen = t to tag }
                }
            }
        }
    }

    offen?.let { (t, _) -> TerminDetails(t, daten, onSchliessen = { offen = null }, onBearbeiten = null) }
}

@Composable
private fun Kopf(heute: LocalDate, uhr: LocalTime, onZurueck: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(
                "%d:%02d".format(uhr.hour, uhr.minute),
                fontSize = 72.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 76.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "${WOCHENTAG[heute.dayOfWeek.value - 1]}, ${heute.dayOfMonth}. ${MONATE[heute.monthValue - 1]}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(onClick = onZurueck, modifier = Modifier.semantics { contentDescription = "Wandmodus beenden" }) {
            Icon(Symbole.Schliessen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Titel(bild: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Bildsymbol(bild, groesse = 28.dp, farbe = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
    }
}

private fun LazyListScope.heuteTeil(
    daten: Kalenderdaten,
    aufgaben: List<Aufgabe>,
    haken: List<Haken>,
    essen: List<Gericht>,
    heute: LocalDate,
    uhr: LocalTime,
    onAbhaken: (Pflicht, Boolean) -> Unit,
    onTermin: (Termin, LocalDate) -> Unit,
) {
    val termine = daten.am(heute)
    val ids = daten.personen.map { it.id }.toSet()
    val liste = Aufgaben.liste(aufgaben, haken, heute, personen = ids)
    val dran = liste.ueberfaellig + liste.heute
    val gerichte = essen.filter { it.tag == heute }.sortedBy { it.mahlzeit.ordinal }

    item(key = "h_titel") { Titel("☀️", "Heute") }
    if (termine.isEmpty()) {
        item(key = "h_leer") { Leer("Heute ist nichts eingetragen.") }
    }
    termine.forEach { t ->
        item(key = "h_" + t.id) { TerminKarte(t, heute, daten, istVorbei(t, heute, heute, uhr), onClick = { onTermin(t, heute) }) }
    }
    if (gerichte.isNotEmpty()) {
        item(key = "h_essen") { EssenZeile(gerichte, gross = true) }
    }
    if (dran.isNotEmpty()) {
        item(key = "a_titel") { Titel("✅", "Aufgaben") }
        dran.forEach { p ->
            item(key = "a_" + p.schluessel) {
                AufgabeZeile(p, daten.personen, heute, zeigePerson = true, onAbhaken = { onAbhaken(p, it) }, onBearbeiten = null)
            }
        }
    }
}

private fun LazyListScope.naechsteTage(daten: Kalenderdaten, essen: List<Gericht>, heute: LocalDate, onTermin: (Termin, LocalDate) -> Unit) {
    item(key = "n_titel") { Titel("📅", "Die nächsten Tage") }
    for (d in 1L..6L) {
        val tag = heute.plusDays(d)
        val termine = daten.am(tag)
        val gerichte = essen.filter { it.tag == tag }.sortedBy { it.mahlzeit.ordinal }
        item(key = "n_$tag") {
            val form = RoundedCornerShape(24.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .weicherSchatten(form, 3.dp)
                    .background(kartenFarbe(), form)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    (if (d == 1L) "Morgen · " else "") + "${WOCHENTAG[tag.dayOfWeek.value - 1]}, ${tag.dayOfMonth}.${tag.monthValue}.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
                daten.besondereAm(tag)?.let { b ->
                    (b.feiertag ?: b.ferien)?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary) }
                }
                if (termine.isEmpty() && gerichte.isEmpty()) {
                    Text("Frei", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                termine.forEach { t -> TerminZeile(t, tag, daten, vorbei = false, onClick = { onTermin(t, tag) }) }
                if (gerichte.isNotEmpty()) EssenZeile(gerichte, gross = false)
            }
        }
    }
}

@Composable
private fun EssenZeile(gerichte: List<Gericht>, gross: Boolean) {
    val text = gerichte.joinToString(" · ") { Essen.titelOhneBild(it) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = if (gross) 12.dp else 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Essen: $text" },
    ) {
        Bildsymbol(Essen.bild(gerichte.first()), groesse = if (gross) 30.dp else 24.dp, farbe = MaterialTheme.colorScheme.onSecondaryContainer)
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = if (gross) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Leer(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .background(kartenFarbe(), RoundedCornerShape(24.dp))
            .padding(20.dp),
    )
}
