package de.gamingdoodz.familienzeit.ui.papierkorb

import de.gamingdoodz.familienzeit.ui.theme.paarweise
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Papierkorb
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.FarbStreifen
import de.gamingdoodz.familienzeit.ui.kalender.PersonenStapel
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.farbenVon
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.versteck.geheimTipp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val datum = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)
private val datumJahr = DateTimeFormatter.ofPattern("EE d. MMM yyyy", Zeitraum.DEUTSCH)

/** Papierkorb: gelöschte Termine 30 Tage zurückholen oder endgültig löschen. */
@Composable
fun PapierkorbBildschirm(kalender: Kalender, darfSchreiben: Boolean, onZurueck: () -> Unit) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    // Nachfragen vor dem endgültigen Löschen: ein Termin oder alle (Leeren)
    var fragen by remember { mutableStateOf<Termin?>(null) }
    var leerenFragen by remember { mutableStateOf(false) }
    val haptik = rememberHaptik()

    fun melden(text: String, rueckgaengig: (suspend () -> Unit)? = null) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            val r = leiste.showSnackbar(
                message = text,
                actionLabel = if (rueckgaengig != null) "Rückgängig" else null,
                withDismissAction = rueckgaengig != null,
                duration = if (rueckgaengig != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) rueckgaengig?.let { runCatching { it() } }
        }
    }

    PapierkorbInhalt(
        daten = kalender.daten,
        darfSchreiben = darfSchreiben && !kalender.daten.beispiel,
        leiste = leiste,
        onZurueck = onZurueck,
        onZurueckholen = { t ->
            scope.launch {
                runCatching { kalender.ausPapierkorb(t.id) }
                    .onSuccess {
                        haptik.fertig()
                        melden("„${t.titel}“ ist wieder im Kalender") { kalender.inPapierkorb(t.id) } }
                    .onFailure { melden(it.message ?: "Das hat nicht geklappt.") }
            }
        },
        onLoeschen = { fragen = it },
        onLeeren = { leerenFragen = true },
    )

    fragen?.let { t ->
        val a = rememberAktion()
        Bestaetigen(
            titel = "Endgültig löschen?",
            text = "„${t.titel}“ wird für die ganze Familie gelöscht. Das lässt sich nicht rückgängig machen.",
            knopf = "Endgültig löschen",
            aktion = a,
            symbol = Symbole.Loeschen,
            onJa = {
                haptik.deutlich()
                a.starte({
                    fragen = null
                    melden("„${t.titel}“ ist endgültig gelöscht")
                }) { kalender.endgueltigLoeschen(t.id) }
            },
            onAbbrechen = { fragen = null },
        )
    }
    if (leerenFragen) {
        val a = rememberAktion()
        val n = kalender.daten.papierkorb.size
        Bestaetigen(
            titel = "Papierkorb leeren?",
            text = (if (n == 1) "Ein Termin wird" else "$n Termine werden") +
                " für die ganze Familie endgültig gelöscht. Das lässt sich nicht rückgängig machen.",
            knopf = "Alle löschen",
            aktion = a,
            symbol = Symbole.Loeschen,
            onJa = {
                haptik.deutlich()
                a.starte({
                    leerenFragen = false
                    melden("Der Papierkorb ist leer")
                }) { kalender.papierkorbLeeren() }
            },
            onAbbrechen = { leerenFragen = false },
        )
    }
}

/** Der sichtbare Teil, ohne Kalender (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapierkorbInhalt(
    daten: Kalenderdaten,
    darfSchreiben: Boolean,
    onZurueck: () -> Unit,
    onZurueckholen: (Termin) -> Unit,
    onLoeschen: (Termin) -> Unit,
    onLeeren: () -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
    jetzt: Instant = remember { Instant.now() },
) {
    val liste = daten.papierkorb
    val heute = remember(jetzt) { jetzt.atZone(ZoneId.systemDefault()).toLocalDate() }
    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text("Papierkorb", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                },
                actions = {
                    AnimatedVisibility(
                        visible = darfSchreiben && liste.isNotEmpty(),
                        enter = fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich()),
                        exit = fadeOut(Bewegung.weich()) + scaleOut(Bewegung.weich()),
                    ) {
                        TextButton(
                            onClick = onLeeren,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.padding(end = 4.dp),
                        ) { KnopfText("Leeren") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        AnimatedContent(
            targetState = liste.isEmpty(),
            transitionSpec = {
                (fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich(), initialScale = 0.96f))
                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            modifier = Modifier
                .padding(innen)
                .fillMaxSize(),
            label = "Papierkorb",
        ) { leer ->
            if (leer) {
                Leer()
            } else {
                val zwei = doppelt()
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "hinweis") { Hinweis(darfSchreiben, Modifier.animateItem()) }
                    Papierkorb.gruppen(liste, heute).forEach { (ueberschrift, termine) ->
                        item(key = "u_$ueberschrift") {
                            Text(
                                ueberschrift,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .animateItem()
                                    .padding(start = 4.dp, top = 14.dp, bottom = 2.dp)
                                    .semantics { heading() },
                            )
                        }
                        paarweise(termine, zwei, key = { it.id }) { t, m ->
                            GeloeschterTermin(
                                termin = t,
                                daten = daten,
                                heute = heute,
                                jetzt = jetzt,
                                darfSchreiben = darfSchreiben,
                                onZurueckholen = { onZurueckholen(t) },
                                onLoeschen = { onLoeschen(t) },
                                modifier = m,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Kurze Erklärung oben: wie lange Gelöschtes bleibt. */
@Composable
private fun Hinweis(darfSchreiben: Boolean, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Symbole.Uhr, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                if (darfSchreiben) {
                    "Gelöschte Termine bleiben 30 Tage hier. Danach verschwinden sie von selbst, auf allen Handys der Familie."
                } else {
                    "Gelöschte Termine bleiben 30 Tage hier. Zurückholen können sie die Erwachsenen der Familie."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/** Ein gelöschter Termin: wann er war, wie lange er noch bleibt, Zurückholen und Löschen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeloeschterTermin(
    termin: Termin,
    daten: Kalenderdaten,
    heute: LocalDate,
    jetzt: Instant,
    darfSchreiben: Boolean,
    onZurueckholen: () -> Unit,
    onLoeschen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val personen = daten.personenVon(termin)
    val farben = farbenVon(personen)
    val schema = MaterialTheme.colorScheme
    val wann = wannText(termin, heute)
    val rest = Papierkorb.restText(termin, jetzt)
    val bald = Papierkorb.restTage(termin, jetzt) <= 3
    val satz = buildList {
        add(termin.titel)
        add(wann)
        if (personen.isNotEmpty()) add("mit " + personen.joinToString { it.name })
        add(rest.replace("Noch", "noch") + " im Papierkorb")
    }.joinToString(", ")

    Surface(
        shape = MaterialTheme.shapes.large,
        color = farben.first().copy(alpha = 0.07f).compositeOver(schema.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (darfSchreiben) {
                    customActions = listOf(
                        CustomAccessibilityAction("Zurückholen") { onZurueckholen(); true },
                        CustomAccessibilityAction("Endgültig löschen") { onLoeschen(); true },
                    )
                }
            },
    ) {
        Column(Modifier.padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = if (darfSchreiben) 4.dp else 12.dp)) {
            Row(
                Modifier
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 56.dp)
                    .padding(end = 4.dp)
                    .clearAndSetSemantics { contentDescription = satz },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Blasser Streifen: der Termin ist nicht mehr im Kalender
                FarbStreifen(farben.map { it.copy(alpha = 0.55f) }, Modifier.fillMaxHeight())
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(wann, style = MaterialTheme.typography.labelLarge, color = schema.onSurfaceVariant)
                    Text(
                        termin.titel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (personen.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.graphicsLayer { alpha = 0.85f }) { PersonenStapel(personen, groesse = 32.dp) }
                }
            }
            // Bei großer Schrift rutschen die Knöpfe in die nächste Zeile, statt die Frist zu quetschen.
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, top = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = if (darfSchreiben) 48.dp else 0.dp)
                        .padding(end = 8.dp)
                        .clearAndSetSemantics {},
                ) {
                    FristRing(Papierkorb.verbraucht(termin, jetzt), bald)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        rest,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (bald) schema.error else schema.onSurfaceVariant,
                    )
                }
                if (darfSchreiben) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                        IconButton(onClick = onLoeschen) {
                            Icon(Symbole.Loeschen, contentDescription = "„${termin.titel}“ endgültig löschen", tint = schema.onSurfaceVariant)
                        }
                        FilledTonalButton(onClick = onZurueckholen, contentPadding = PaddingValues(start = 14.dp, end = 18.dp)) {
                            Icon(Symbole.Zurueckholen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            KnopfText("Zurückholen")
                        }
                    }
                }
            }
        }
    }
}

/** Kleiner Ring: wie viel der 30 Tage noch übrig ist. Kurz vor Schluss in Warnfarbe. */
@Composable
private fun FristRing(verbraucht: Float, bald: Boolean, modifier: Modifier = Modifier) {
    val farbe by animateColorAsState(
        if (bald) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        Bewegung.weich(),
        label = "Frist",
    )
    val spur = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.size(18.dp)) {
        val dicke = 2.5.dp.toPx()
        val r = Size(size.width - dicke, size.height - dicke)
        val o = Offset(dicke / 2, dicke / 2)
        drawArc(spur, 0f, 360f, false, o, r, style = Stroke(dicke))
        drawArc(farbe, -90f, 360f * (1f - verbraucht).coerceAtLeast(0.03f), false, o, r, style = Stroke(dicke, cap = StrokeCap.Round))
    }
}

/** Leerer Papierkorb: ruhiges Bild statt leerer Fläche. Dreimal angetippt fliegt eine Papierkugel hinein. */
@Composable
private fun Leer() {
    val zeit = rememberInfiniteTransition(label = "schweben")
    val welle by zeit.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "welle",
    )
    val schema = MaterialTheme.colorScheme
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val wurf = remember { Animatable(0f) }
    val huepfer = remember { Animatable(1f) }
    var treffer by remember { mutableStateOf(false) }
    val werfen = Modifier.geheimTipp(3) {
        if (wurf.isRunning) return@geheimTipp
        scope.launch {
            treffer = false
            wurf.snapTo(0f)
            wurf.animateTo(1f, tween(1100, easing = LinearEasing))
            wurf.snapTo(0f)
            haptik.fertig()
            treffer = true
            huepfer.snapTo(1.16f)
            huepfer.animateTo(1f, Bewegung.weich(500))
            delay(1800)
            treffer = false
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(190.dp)
                    .background(Brush.radialGradient(listOf(schema.primary.copy(alpha = 0.14f), Color.Transparent)), CircleShape),
            )
            Box(
                Modifier
                    .offset(y = ((welle - 0.5f) * 8f).dp)
                    .graphicsLayer {
                        scaleX = huepfer.value
                        scaleY = huepfer.value
                    }
                    .size(104.dp)
                    .background(schema.primaryContainer, CircleShape)
                    .then(werfen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Symbole.Loeschen, contentDescription = null, tint = schema.onPrimaryContainer, modifier = Modifier.size(48.dp))
            }
            // Kleine Funkel-Punkte: alles sauber
            listOf(Triple(-62, -44, 10), Triple(66, -30, 7), Triple(54, 50, 9), Triple(-58, 46, 6)).forEachIndexed { i, (x, y, g) ->
                val w = if (i % 2 == 0) welle else 1f - welle
                Box(
                    Modifier
                        .offset(x.dp, (y + (w - 0.5f) * 10f).dp)
                        .size(g.dp)
                        .graphicsLayer { alpha = 0.45f + 0.55f * w }
                        .background(schema.tertiary, CircleShape),
                )
            }
            Canvas(Modifier.fillMaxSize()) { if (wurf.value > 0f) papierkugel(wurf.value, schema.onSurfaceVariant, schema.surfaceContainerLowest) }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            if (treffer) "Treffer!" else "Der Papierkorb ist leer",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Gelöschte Termine landen hier. 30 Tage lang holst du sie mit einem Tipp zurück.",
            style = MaterialTheme.typography.bodyLarge,
            color = schema.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Wann der Termin war, zum Beispiel "Di. 15. Dez. · 15:00 – 16:00" oder "Wöchentlich ab Di. 15. Dez.". */
fun wannText(t: Termin, heute: LocalDate): String {
    val f = if (t.beginn.year == heute.year) datum else datumJahr
    val tag = f.format(t.beginn)
    val zeit = when {
        t.mehrtaegig -> "bis " + f.format(t.ende)
        t.ganztaegig -> "ganztägig"
        t.bis != null -> "${uhrzeit.format(t.von)} – ${uhrzeit.format(t.bis)}"
        else -> uhrzeit.format(t.von)
    }
    return if (t.wiederholung != null) "${t.wiederholung.titel} ab $tag · $zeit" else "$tag · $zeit"
}

/** Zerknülltes Papier im Bogen von rechts unten in den Papierkorb ([zeit] 0..1). */
private fun DrawScope.papierkugel(zeit: Float, strich: Color, papier: Color) {
    val x = size.width * (1.15f - 0.65f * zeit)
    // Wurfbogen: Start unten rechts, höchster Punkt über dem Korb, Ende in der Mitte
    val y = size.height * (0.95f - 0.45f * zeit) - size.height * 1.9f * zeit * (1f - zeit)
    val r = 13.dp.toPx() * (1f - 0.35f * zeit)
    val ecken = listOf(1f, 0.82f, 1.02f, 0.86f, 0.98f, 0.8f, 1.04f, 0.88f)
    fun ecke(i: Int, weit: Float = 1f): Offset {
        val w = i * 2.0 * Math.PI / ecken.size
        return Offset(x + r * ecken[i] * weit * kotlin.math.cos(w).toFloat(), y + r * ecken[i] * weit * kotlin.math.sin(w).toFloat())
    }
    rotate(zeit * 540f, Offset(x, y)) {
        val form = Path().apply {
            ecken.indices.forEach { i -> ecke(i).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
            close()
        }
        drawPath(form, papier)
        drawPath(form, strich, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        // Knicke
        listOf(0 to 3, 2 to 6, 5 to 7).forEach { (a, b) ->
            drawLine(strich.copy(alpha = 0.6f), ecke(a, 0.75f), ecke(b, 0.35f), 1.2.dp.toPx(), StrokeCap.Round)
        }
    }
}
