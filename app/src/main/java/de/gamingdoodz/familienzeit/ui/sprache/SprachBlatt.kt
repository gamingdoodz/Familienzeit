package de.gamingdoodz.familienzeit.ui.sprache

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.PaketZustand
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sprachsatz
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.termin.gleicheText
import de.gamingdoodz.familienzeit.ui.kalender.FarbStreifen
import de.gamingdoodz.familienzeit.ui.kalender.PersonenStapel
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.farbenVon
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Termin per Sprache: unten aufklappendes Blatt mit großem Mikrofon. Gesagtes erscheint als Text
 * (änderbar), erkannte Teile sind farbig markiert, darunter die Vorschau des Termins.
 * „Eintragen“ speichert sofort (mit Rückgängig), „Anpassen“ öffnet das normale Formular.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SprachBlatt(
    daten: Kalenderdaten,
    onWeg: () -> Unit,
    onEintragen: (Termin) -> Unit,
    onAnpassen: (String) -> Unit,
) {
    val context = LocalContext.current
    val erkennung = remember { Spracherkennung(context) }
    var text by rememberSaveable { mutableStateOf("") }
    var erlaubt by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var abgelehnt by rememberSaveable { mutableStateOf(false) }
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        erlaubt = ok
        abgelehnt = !ok
        if (ok) erkennung.starten()
    }
    val zuhoeren = {
        when {
            erkennung.zustand == SprachZustand.HOERT -> erkennung.stoppen()
            erlaubt -> erkennung.starten()
            else -> erlaubnis.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    // Gleich beim Öffnen zuhören (oder einmal um Erlaubnis bitten)
    LaunchedEffect(Unit) { if (text.isBlank()) zuhoeren() }
    val offen = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    DisposableEffect(Unit) { onDispose { offen.set(false); erkennung.beenden() } }

    val vorlagen = remember(daten) { daten.vorlagen + daten.vorschlaege }
    // Von mehreren Möglichkeiten die nehmen, aus der am meisten verstanden wird
    LaunchedEffect(erkennung.ergebnis) {
        val liste = erkennung.ergebnis
        if (liste.isNotEmpty()) {
            text = liste.maxBy { s ->
                val r = Sprachsatz.verstehen(s, daten.personen, vorlagen)
                r.teile.size * 2 + (if (r.hatTitel) 1 else 0) + (if (r.vorlage != null) 2 else 0)
            }
        }
    }
    val ergebnis = remember(text, daten) { text.takeIf { it.isNotBlank() }?.let { Sprachsatz.verstehen(it, daten.personen, vorlagen) } }
    val zustand = when {
        !erkennung.verfuegbar -> SprachZustand.OHNE
        abgelehnt && !erlaubt -> SprachZustand.FEHLER
        else -> erkennung.zustand
    }
    val fehler = if (abgelehnt && !erlaubt) "Ohne Erlaubnis für das Mikrofon geht es nicht. Tippe den Satz einfach, das geht genauso." else erkennung.fehler

    val blatt = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onWeg, sheetState = blatt) {
        SprachInhalt(
            zustand = zustand,
            pegel = erkennung.pegel,
            teilText = erkennung.teilText,
            text = text,
            onText = { text = it; if (erkennung.zustand == SprachZustand.HOERT) erkennung.beenden() },
            fehler = fehler,
            ergebnis = ergebnis,
            daten = daten,
            onMikro = zuhoeren,
            onEintragen = { ergebnis?.let { onEintragen(it.termin) } },
            onAnpassen = { onAnpassen(text) },
            paket = if (erkennung.paketHilft || Sprachmodell.zustand == PaketZustand.LAEDT) {
                PaketAnzeige(Sprachmodell.zustand, Sprachmodell.fortschritt, Sprachmodell.fehler)
            } else {
                null
            },
            onPaketLaden = { Sprachmodell.laden(context) { if (offen.get()) zuhoeren() } },
            onPaketAbbrechen = { Sprachmodell.abbrechen() },
        )
    }
}

/** Was die Karte zum Sprachpaket zeigt. */
data class PaketAnzeige(val zustand: PaketZustand, val fortschritt: Float = 0f, val fehler: String? = null)

private val tagFormat = DateTimeFormatter.ofPattern("EE, d. MMMM", Zeitraum.DEUTSCH)
private val tagMitJahr = DateTimeFormatter.ofPattern("EE, d. MMMM yyyy", Zeitraum.DEUTSCH)

private fun tagText(tag: LocalDate, heute: LocalDate): String {
    val name = if (tag.year == heute.year) tagFormat.format(tag) else tagMitJahr.format(tag)
    return when (tag) {
        heute -> "Heute, $name"
        heute.plusDays(1) -> "Morgen, $name"
        heute.plusDays(2) -> "Übermorgen, $name"
        else -> name
    }
}

/** Wann als Satz: „Morgen, Di., 15. Dezember · 15:00–16:00 Uhr“. */
fun wannText(t: Termin, heute: LocalDate = LocalDate.now()): String = buildString {
    append(tagText(t.beginn, heute))
    if (t.mehrtaegig) append(" bis ").append(tagText(t.ende, heute))
    val von = t.von
    if (von == null) {
        append(" · ganztägig")
    } else {
        append(" · ").append(uhrzeit.format(von)).append("–").append(uhrzeit.format(t.bis ?: von)).append(" Uhr")
    }
}

/** Inhalt des Blatts ohne Spracherkennung (auch für die Bilder im Workflow). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SprachInhalt(
    zustand: SprachZustand,
    pegel: Float,
    teilText: String,
    text: String,
    onText: (String) -> Unit,
    fehler: String?,
    ergebnis: Sprachsatz.Ergebnis?,
    daten: Kalenderdaten,
    onMikro: () -> Unit,
    onEintragen: () -> Unit,
    onAnpassen: () -> Unit,
    heute: LocalDate = LocalDate.now(),
    paket: PaketAnzeige? = null,
    onPaketLaden: () -> Unit = {},
    onPaketAbbrechen: () -> Unit = {},
) {
    val schema = MaterialTheme.colorScheme
    val hoert = zustand == SprachZustand.HOERT
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Was steht an?",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Mikrofon(zustand, pegel, onMikro)
        val hinweis = when (zustand) {
            SprachZustand.HOERT -> teilText.ifBlank { "Ich höre zu …" }
            SprachZustand.DENKT -> teilText.ifBlank { "Einen Moment …" }
            SprachZustand.FEHLER -> fehler ?: ""
            SprachZustand.OHNE -> if (paket != null) "Dein Handy hat keine eigene Spracherkennung. Tippe den Satz einfach oder lade unten das Sprachpaket."
                else "Spracheingabe gibt es auf diesem Handy nicht. Tippe den Satz einfach, auch das Mikrofon der Tastatur geht."
            SprachZustand.BEREIT -> if (text.isBlank()) "Tippe aufs Mikrofon und sag zum Beispiel, was, wann und für wen." else ""
        }
        AnimatedContent(
            targetState = hinweis,
            transitionSpec = { fadeIn(Bewegung.weich()) togetherWith fadeOut(Bewegung.weich()) },
            label = "Hinweis",
        ) { h ->
            if (h.isNotBlank()) {
                Text(
                    h,
                    style = if (hoert && teilText.isNotBlank()) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    color = if (zustand == SprachZustand.FEHLER) schema.error else schema.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        AnimatedVisibility(
            visible = paket != null,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            if (paket != null) PaketKarte(paket, onPaketLaden, onPaketAbbrechen)
        }

        val farben = teilFarben()
        OutlinedTextField(
            value = text,
            onValueChange = { onText(it.take(300)) },
            label = { Text("Gesagt oder getippt") },
            placeholder = { Text("Morgen 15 Uhr Turnen Lena") },
            textStyle = MaterialTheme.typography.titleMedium,
            visualTransformation = Markierung(ergebnis?.teile.orEmpty(), farben),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (ergebnis?.hatTitel == true) onEintragen() }),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedVisibility(
            visible = ergebnis == null && !hoert,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Zum Beispiel", style = MaterialTheme.typography.labelLarge, color = schema.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    beispiele(daten).forEach { b ->
                        Surface(
                            onClick = { onText(b) },
                            shape = MaterialTheme.shapes.extraLarge,
                            color = schema.surfaceContainerHigh,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp)) {
                                Text("„$b“", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = ergebnis != null,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            if (ergebnis != null) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Vorschau(ergebnis, daten, heute)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onAnpassen, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                            Icon(Symbole.Stift, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText("Anpassen", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = onEintragen,
                            enabled = ergebnis.hatTitel,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) {
                            Icon(Symbole.Haken, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            KnopfText("Eintragen", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

/** Angebot, das deutsche Sprachpaket zu laden, damit die Spracheingabe auch ohne Google-Dienste klappt. */
@Composable
private fun PaketKarte(paket: PaketAnzeige, laden: () -> Unit, abbrechen: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = schema.secondaryContainer,
        contentColor = schema.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Symbole.Mikrofon, contentDescription = null, modifier = Modifier.size(28.dp))
                Text(
                    "Spracheingabe auf dem Handy",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                "Einmal das deutsche Sprachpaket laden (${Sprachmodell.GROESSE_MB} MB). Danach versteht dich die App " +
                    "direkt auf dem Handy, auch ohne Internet. Deine Stimme verlässt das Handy nicht.",
                style = MaterialTheme.typography.bodyMedium,
            )
            when (paket.zustand) {
                PaketZustand.LAEDT -> {
                    val prozent = (paket.fortschritt * 100).toInt()
                    LinearProgressIndicator(
                        progress = { paket.fortschritt },
                        trackColor = schema.onSecondaryContainer.copy(alpha = 0.15f),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (prozent >= 97) "Wird eingerichtet …" else "Wird geladen … $prozent %",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        TextButton(onClick = abbrechen, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Abbrechen") }
                    }
                }
                PaketZustand.DA -> Text("Fertig. Tippe aufs Mikrofon.", style = MaterialTheme.typography.bodyMedium)
                else -> {
                    paket.fehler?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = schema.error) }
                    Button(onClick = laden, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Icon(Symbole.Wolke, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText(
                            if (paket.zustand == PaketZustand.FEHLER) "Noch mal versuchen" else "Sprachpaket laden",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

/** Großes rundes Mikrofon, das beim Zuhören mit der Stimme atmet. */
@Composable
private fun Mikrofon(zustand: SprachZustand, pegel: Float, antippen: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val hoert = zustand == SprachZustand.HOERT
    val aus = zustand == SprachZustand.OHNE
    val laut by animateFloatAsState(if (hoert) pegel else 0f, spring(dampingRatio = 0.6f, stiffness = 300f), label = "Pegel")
    val atem = rememberInfiniteTransition(label = "Atem")
    val welle by atem.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "Welle")
    val kern by animateColorAsState(
        when {
            aus -> schema.surfaceContainerHighest
            hoert -> schema.primary
            else -> schema.primaryContainer
        },
        Bewegung.weich(),
        label = "Kern",
    )
    val zeichen = if (aus) schema.onSurfaceVariant else if (hoert) schema.onPrimary else schema.onPrimaryContainer
    val name = when (zustand) {
        SprachZustand.HOERT -> "Fertig gesprochen"
        SprachZustand.OHNE -> "Spracheingabe nicht verfügbar"
        else -> "Sprechen"
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(168.dp)
            .clearAndSetSemantics {
                contentDescription = name
                role = Role.Button
                if (!aus) onClick { antippen(); true }
            },
    ) {
        if (hoert) {
            // Zwei Wellen laufen nach außen, die innere wächst mit der Lautstärke
            for (versatz in listOf(0f, 0.5f)) {
                val w = (welle + versatz) % 1f
                Box(
                    Modifier
                        .size(168.dp)
                        .graphicsLayer {
                            scaleX = 0.55f + w * 0.45f
                            scaleY = 0.55f + w * 0.45f
                            alpha = (1f - w) * 0.35f
                        }
                        .background(schema.primary, CircleShape),
                )
            }
            Box(
                Modifier
                    .size(120.dp)
                    .scale(0.8f + laut * 0.3f)
                    .background(schema.primary.copy(alpha = 0.25f), CircleShape),
            )
        }
        Surface(
            onClick = antippen,
            enabled = !aus,
            shape = CircleShape,
            color = kern,
            shadowElevation = if (hoert) 8.dp else 2.dp,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (zustand == SprachZustand.DENKT) {
                    Punkte(zeichen)
                } else {
                    Icon(if (hoert) Symbole.Stopp else Symbole.Mikrofon, contentDescription = null, tint = zeichen, modifier = Modifier.size(44.dp))
                }
            }
        }
    }
}

/** Drei hüpfende Punkte, während das Handy auswertet. */
@Composable
private fun Punkte(farbe: Color) {
    val t = rememberInfiniteTransition(label = "Punkte")
    val phase by t.animateFloat(0f, 3f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "Phase")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val nah = 1f - minOf(1f, kotlin.math.abs(phase - i - 0.5f))
            Box(
                Modifier
                    .size(10.dp)
                    .graphicsLayer { translationY = -nah * 8.dp.toPx() }
                    .background(farbe, CircleShape),
            )
        }
    }
}

/** Farben für erkannte Teile (zart hinterlegt, gut lesbar in Hell und Dunkel). */
@Composable
private fun teilFarben(): Map<Sprachsatz.Art, Color> {
    val s = MaterialTheme.colorScheme
    return mapOf(
        Sprachsatz.Art.DATUM to s.primaryContainer,
        Sprachsatz.Art.ZEIT to s.primaryContainer,
        Sprachsatz.Art.DAUER to s.primaryContainer,
        Sprachsatz.Art.GANZTAGS to s.primaryContainer,
        Sprachsatz.Art.WIEDERHOLUNG to s.secondaryContainer,
        Sprachsatz.Art.PERSON to s.tertiaryContainer,
        Sprachsatz.Art.BRINGEN to s.tertiaryContainer,
        Sprachsatz.Art.ERINNERUNG to s.secondaryContainer,
        Sprachsatz.Art.ORT to s.secondaryContainer,
    )
}

/** Markiert erkannte Teile im Textfeld, ohne den Text zu ändern. */
private class Markierung(val teile: List<Sprachsatz.Teil>, val farben: Map<Sprachsatz.Art, Color>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (teile.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val b = AnnotatedString.Builder(text)
        for (t in teile) {
            if (t.von < 0 || t.bis > text.length || t.von >= t.bis) continue
            b.addStyle(SpanStyle(background = farben[t.art] ?: Color.Transparent, fontWeight = FontWeight.SemiBold), t.von, t.bis)
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }

    override fun equals(other: Any?) = other is Markierung && other.teile == teile && other.farben == farben
    override fun hashCode() = teile.hashCode() * 31 + farben.hashCode()
}

/** Beispielsätze mit Namen und Vorlagen der eigenen Familie. */
private fun beispiele(daten: Kalenderdaten): List<String> {
    val p = daten.personen
    val kind = p.lastOrNull()?.name ?: "Lena"
    val anderes = p.getOrNull(p.size - 2)?.name ?: "Max"
    val erwachsen = p.firstOrNull()?.name ?: "Papa"
    val v = daten.vorlagen.firstOrNull()?.titel ?: "Turnen"
    return listOf(
        "Morgen 15 Uhr $v $kind",
        "Freitag ganztägig Ausflug alle",
        "Jeden Dienstag halb fünf Schwimmen $anderes, $erwachsen holt ab",
    )
}

/** Vorschau des verstandenen Termins. */
@Composable
private fun Vorschau(r: Sprachsatz.Ergebnis, daten: Kalenderdaten, heute: LocalDate) {
    val t = r.termin
    val schema = MaterialTheme.colorScheme
    val personen = daten.personenVon(t)
    val farben = farbenVon(personen)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = schema.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.height(IntrinsicSize.Min).padding(16.dp)) {
            FarbStreifen(farben, Modifier.fillMaxHeight(), breite = 6.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (r.hatTitel) t.titel else "Worum geht es?",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (r.hatTitel) schema.onSurface else schema.error,
                        modifier = Modifier.weight(1f),
                    )
                    if (personen.isNotEmpty()) PersonenStapel(personen, 34.dp, rand = schema.surfaceContainerLow)
                }
                r.vorlage?.let { v ->
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.secondaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Bildsymbol(v.zeichen, groesse = 18.dp, farbe = schema.onSecondaryContainer)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Vorlage „${v.titel}“",
                                style = MaterialTheme.typography.labelLarge,
                                color = schema.onSecondaryContainer,
                            )
                        }
                    }
                }
                VorschauZeile(Symbole.Uhr, wannText(t, heute))
                t.wiederholung?.let { VorschauZeile(Symbole.Wiederholen, it.titel) }
                if (personen.isNotEmpty()) VorschauZeile(Symbole.Familie, personen.joinToString(", ") { it.name })
                val fahrt = listOfNotNull(
                    t.bringt?.let(daten::person)?.let { "${it.name} bringt" },
                    t.holtAb?.let(daten::person)?.let { "${it.name} holt ab" },
                ).joinToString(", ")
                if (fahrt.isNotEmpty()) VorschauZeile(Symbole.Auto, fahrt)
                t.ort?.let { VorschauZeile(Symbole.Ort, it) }
                VorschauZeile(
                    if (t.erinnerungen.isEmpty()) Symbole.GlockeAus else Symbole.Glocke,
                    erinnerungText(t),
                )
                val gleiche = remember(t.titel, t.beginn, t.von, daten) { if (r.hatTitel) Teilen.gleiche(t, daten) else emptyList() }
                if (gleiche.isNotEmpty()) VorschauZeile(Symbole.Info, gleicheText(gleiche))
            }
        }
    }
}

private fun erinnerungText(t: Termin): String {
    if (t.erinnerungen.isEmpty()) return "Keine Erinnerung"
    return t.erinnerungen.sorted().joinToString(", ") { m ->
        when {
            t.ganztaegig && m == 0 -> "Am Tag um 9 Uhr"
            t.ganztaegig && m == 1440 -> "Am Vortag um 9 Uhr"
            m == 0 -> "Pünktlich"
            m % 1440 == 0 -> if (m == 1440) "1 Tag vorher" else "${m / 1440} Tage vorher"
            m % 60 == 0 -> "${m / 60} Std. vorher"
            else -> "$m Min. vorher"
        }
    }.let { if (t.erinnerungen.size == 1 && !it.startsWith("Am") && it != "Pünktlich") "Erinnerung $it" else it }
}

@Composable
private fun VorschauZeile(symbol: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
