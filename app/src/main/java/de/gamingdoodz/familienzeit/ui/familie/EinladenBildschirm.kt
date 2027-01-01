package de.gamingdoodz.familienzeit.ui.familie

import de.gamingdoodz.familienzeit.ui.theme.Dialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.ui.semantics.heading
import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.DialogProperties
import android.content.ContextWrapper
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import de.gamingdoodz.familienzeit.konto.Beitritt
import de.gamingdoodz.familienzeit.konto.Einladung
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.Bild
import de.gamingdoodz.familienzeit.ui.konto.FehlerText
import de.gamingdoodz.familienzeit.ui.konto.KleinerLader
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.konto.istDunkel
import de.gamingdoodz.familienzeit.ui.konto.kopieren
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.konto.teilen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import kotlin.random.Random

/**
 * Jemanden einladen (nur Ersteller): Rolle wählen, dann gleich senden oder den QR-Code zeigen.
 * Eine Einladung gilt einmal und 48 Stunden. Offene Einladungen werden wiederverwendet statt neu angelegt.
 * Solange der Bildschirm offen ist, schaut die App sparsam nach, ob jemand beigetreten ist, und feiert das.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EinladenBildschirm(
    konto: Konto,
    onZurueck: () -> Unit,
    /** Von außen nur für die Bilder ohne Server. */
    einladungenLaden: suspend () -> List<Einladung> = konto::einladungenLaden,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var rolleName by rememberSaveable { mutableStateOf(Rolle.ERWACHSENER.name) }
    val rolle = Rolle.valueOf(rolleName)
    var einladungen by remember { mutableStateOf<List<Einladung>?>(null) }
    val laden = rememberAktion()
    val anlegen = rememberAktion()
    val antworten = rememberAktion()
    var gefeiert by remember { mutableStateOf<String?>(null) }
    var zurueckziehen by remember { mutableStateOf<Einladung?>(null) }
    // Gerade eingelöst: gleich fragen, ob die Person herein darf
    var fragt by remember { mutableStateOf<Beitritt?>(null) }

    val aktuelle = einladungen?.firstOrNull { it.offen && it.rolle == rolle }

    // Erste Liste holen
    LaunchedEffect(Unit) { laden.starte { einladungen = einladungenLaden() } }

    // Keine offene Einladung für diese Rolle? Dann eine anlegen.
    LaunchedEffect(einladungen != null, rolle, aktuelle == null, anlegen.laeuft, anlegen.fehler) {
        val liste = einladungen ?: return@LaunchedEffect
        if (liste.none { it.offen && it.rolle == rolle } && !anlegen.laeuft && anlegen.fehler == null) {
            anlegen.starte { einladungen = listOf(konto.einladen(rolle)) + liste }
        }
    }

    // Sparsam nachsehen, ob jemand beigetreten ist: alle 10 s, höchstens 5 Minuten lang.
    LaunchedEffect(Unit) {
        repeat(30) {
            delay(10_000)
            val vorher = einladungen ?: return@repeat
            if (vorher.none { it.offen }) return@repeat
            val neu = runCatching { einladungenLaden() }.getOrNull() ?: return@repeat
            val angenommen = neu.firstOrNull { n -> n.benutztAm != null && vorher.any { it.id == n.id && it.benutztAm == null } }
            einladungen = neu
            if (angenommen != null) {
                runCatching { konto.mitgliederLaden() }
                val wartet = konto.beitritte.firstOrNull { it.id == angenommen.benutztVon }
                if (wartet != null) {
                    fragt = wartet
                } else {
                    runCatching { konto.neuesMitglied?.invoke() }
                    gefeiert = konto.mitglieder.firstOrNull { it.id == angenommen.benutztVon }?.name?.ifBlank { null } ?: "Jemand"
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Jemanden einladen", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    navigationIcon = {
                        IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                    },
                )
                AnimatedVisibility(laden.laeuft, enter = fadeIn(), exit = fadeOut()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                }
            }
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 32.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp)) {
                konto.beitritte.forEach { b ->
                    Text(
                        "${b.name.ifBlank { "Jemand" }} möchte beitreten",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                    )
                    BeitrittKarte(
                        konto,
                        b,
                        antworten,
                        onBestaetigt = { dabei -> if (dabei) gefeiert = b.name.ifBlank { "Jemand" } else scope.launch { snackbar.showSnackbar(beitrittMeldung(b, false)) } },
                        onAbgelehnt = {},
                        modifier = Modifier.padding(bottom = 18.dp),
                    )
                }
                Text(
                    "Wer soll dazukommen?",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                )
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Rolle.ERWACHSENER, Rolle.KIND).forEach { r ->
                        RollenWahl(r, gewaehlt = r == rolle, modifier = Modifier.weight(1f).fillMaxHeight()) {
                            rolleName = r.name
                            anlegen.fehler = null
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))

                FehlerText(anlegen.fehler ?: laden.fehler?.takeIf { einladungen == null })
                if (aktuelle == null && (anlegen.fehler != null || (laden.fehler != null && einladungen == null))) {
                    TextButton(
                        onClick = {
                            anlegen.fehler = null
                            if (einladungen == null) laden.starte { einladungen = einladungenLaden() }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { KnopfText("Noch mal versuchen") }
                }

                AnimatedVisibility(anlegen.fehler != null || (laden.fehler != null && einladungen == null)) { Spacer(Modifier.height(14.dp)) }
                val bereit = aktuelle != null
                Button(
                    onClick = { aktuelle?.let { teilen(context, nachricht(it, konto.familienName)) } },
                    enabled = bereit,
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                ) {
                    Icon(KontoSymbole.Teilen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(10.dp))
                    KnopfText("Einladung senden", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val whatsapp = remember { whatsAppPaket(context) }
                    if (whatsapp != null) {
                        FilledTonalButton(
                            onClick = { aktuelle?.let { perWhatsApp(context, whatsapp, nachricht(it, konto.familienName)) } },
                            enabled = bereit,
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) {
                            Icon(KontoSymbole.WhatsApp, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(8.dp))
                            KnopfText("WhatsApp")
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            aktuelle?.let {
                                kopieren(context, it.link)
                                scope.launch { snackbar.showSnackbar("Link kopiert") }
                            }
                        },
                        enabled = bereit,
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Icon(KontoSymbole.Link, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(8.dp))
                        KnopfText("Link kopieren")
                    }
                }
                Text(
                    "Wer die App noch nicht hat, bekommt sie über den Link." +
                        if (konto.beitrittFrei == false) " Bevor jemand etwas sieht, fragt dich die App." else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 10.dp),
                )

                Abschnitt("Oder QR-Code zeigen")
                EinladungsKarte(
                    einladung = aktuelle,
                    rolle = rolle,
                    laeuft = aktuelle == null && (laden.laeuft || anlegen.laeuft),
                )
                AnimatedVisibility(bereit) {
                    TextButton(
                        onClick = { aktuelle?.let { zurueckziehen = it } },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    ) {
                        Icon(KontoSymbole.Neu, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        KnopfText("Neuen Code erstellen")
                    }
                }

                val weitere = einladungen.orEmpty().filter { it.offen && it.id != aktuelle?.id }
                if (weitere.isNotEmpty()) {
                    Abschnitt("Weitere offene Einladungen")
                    weitere.forEach { e ->
                        EinladungsZeile(e, onZurueckziehen = { zurueckziehen = e })
                    }
                }
                val angenommen = einladungen.orEmpty().filter {
                    // Nur wer wirklich dabei ist (nicht wartend, abgelehnt oder schon wieder weg)
                    it.benutztAm != null && it.benutztAm.isAfter(Instant.now().minus(Duration.ofDays(7))) &&
                        konto.mitglieder.any { m -> m.id == it.benutztVon }
                }
                if (angenommen.isNotEmpty()) {
                    Abschnitt("Angenommen")
                    angenommen.forEach { e ->
                        val name = konto.mitglieder.firstOrNull { it.id == e.benutztVon }?.name?.ifBlank { null }
                        AngenommenZeile(e, name)
                    }
                }
            }
        }
    }

    zurueckziehen?.let { e ->
        val a = rememberAktion()
        Bestaetigen(
            titel = "Einladung zurückziehen?",
            text = "Der Code ${e.lesbar} und sein Link funktionieren dann nicht mehr. " +
                if (e.id == aktuelle?.id) "Du bekommst gleich einen neuen." else "",
            knopf = "Zurückziehen",
            aktion = a,
            gefaehrlich = false,
            onJa = {
                a.starte({ zurueckziehen = null }) {
                    konto.einladungZurueckziehen(e)
                    einladungen = einladungen.orEmpty().filter { it.id != e.id }
                }
            },
            onAbbrechen = { zurueckziehen = null },
        )
    }

    fragt?.let { b ->
        val a = rememberAktion()
        val name = b.name.ifBlank { "Jemand" }
        Bestaetigen(
            titel = "$name möchte beitreten",
            text = "Kennst du $name? Erst nach dem Bestätigen ist euer Kalender dort zu sehen.",
            knopf = "Bestätigen",
            aktion = a,
            symbol = KontoSymbole.PersonPlus,
            gefaehrlich = false,
            onJa = {
                var dabei = false
                a.starte({
                    fragt = null
                    if (dabei) gefeiert = name else scope.launch { snackbar.showSnackbar(beitrittMeldung(b, false)) }
                }) { dabei = konto.beitrittBestaetigen(b) }
            },
            onAbbrechen = { fragt = null }, // die Karte oben bleibt, dort geht auch Ablehnen
        )
    }

    gefeiert?.let { name ->
        Feier(
            name = name,
            familie = konto.familienName,
            onNochJemand = { gefeiert = null },
            onFertig = { gefeiert = null; onZurueck() },
        )
    }
}

// ---------------- Rolle wählen ----------------

@Composable
private fun RollenWahl(rolle: Rolle, gewaehlt: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    val hinten by animateColorAsState(if (gewaehlt) farben.secondaryContainer else farben.surfaceContainerLow, Bewegung.weich(), label = "hinten")
    val rand by animateColorAsState(if (gewaehlt) farben.primary else farben.outlineVariant, Bewegung.weich(), label = "rand")
    Surface(
        onClick = onClick,
        color = hinten,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (gewaehlt) 2.dp else 1.dp, rand),
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            KnopfText(rolle.titel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
            Spacer(Modifier.height(2.dp))
            Text(
                if (rolle == Rolle.KIND) "Darf ansehen und Aufgaben abhaken" else "Darf Termine ändern",
                style = MaterialTheme.typography.bodyMedium,
                color = farben.onSurfaceVariant,
            )
        }
    }
}

// ---------------- Die Einladung: QR-Code, Code und Frist ----------------

@Composable
internal fun EinladungsKarte(einladung: Einladung?, rolle: Rolle, laeuft: Boolean) {
    val farben = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    listOf(farben.primaryContainer, farben.surfaceContainerHigh, farben.tertiaryContainer.copy(alpha = 0.8f)),
                ),
            )
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        AnimatedContent(
            targetState = einladung?.code,
            transitionSpec = {
                (fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich(), initialScale = 0.94f)).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            label = "Einladung",
        ) { code ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Einladung als ${rolle.titel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = farben.onPrimaryContainer,
                )
                Spacer(Modifier.height(16.dp))
                var gross by remember { mutableStateOf(false) }
                // QR-Code immer schwarz auf weiß, damit jede Kamera ihn liest. Antippen zeigt ihn groß.
                Box(
                    Modifier
                        .size(212.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White)
                        .clickable(enabled = einladung != null, onClickLabel = "QR-Code groß zeigen") { gross = true }
                        .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (code != null && einladung != null) {
                        QrCode(einladung.link, Modifier.fillMaxSize().semantics { contentDescription = "QR-Code der Einladung" })
                    } else if (laeuft) {
                        KleinerLader(farben.primary)
                    }
                }
                if (einladung != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Mit FamilienZeit oder der Handykamera scannen",
                        style = MaterialTheme.typography.labelLarge,
                        color = farben.onPrimaryContainer.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                    )
                    if (gross) QrGross(einladung, rolle) { gross = false }
                }
                Spacer(Modifier.height(18.dp))
                CodeAnzeige(code)
                Spacer(Modifier.height(14.dp))
                if (einladung != null) Frist(einladung.bis) else Text(" ", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Der Code in 8 Kästchen (4 + 4), die nacheinander hereinkippen. */
@Composable
private fun CodeAnzeige(code: String?) {
    val farben = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(8) { i ->
            if (i == 4) Box(Modifier.size(width = 8.dp, height = 2.dp).background(farben.onPrimaryContainer.copy(alpha = 0.4f), CircleShape))
            val sicht = remember(code) { Animatable(if (code == null) 1f else 0f) }
            LaunchedEffect(code) {
                if (code != null) {
                    delay(120L + i * 45L)
                    sicht.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
                }
            }
            Box(
                Modifier
                    .size(width = 31.dp, height = 46.dp)
                    .scale(0.6f + 0.4f * sicht.value)
                    .clip(RoundedCornerShape(12.dp))
                    .background(farben.surface.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    code?.getOrNull(i)?.toString() ?: "",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    color = farben.onSurface.copy(alpha = sicht.value.coerceIn(0f, 1f)),
                )
            }
        }
    }
}

@Composable
private fun Frist(bis: Instant) {
    val rest by produceState(Duration.between(Instant.now(), bis), bis) {
        while (true) {
            value = Duration.between(Instant.now(), bis)
            delay(30_000)
        }
    }
    val farben = MaterialTheme.colorScheme
    Surface(color = farben.surface.copy(alpha = 0.7f), contentColor = farben.onSurface, shape = CircleShape) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(KontoSymbole.Uhr, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("${restText(rest)} · nur einmal", style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun restText(rest: Duration): String {
    val min = rest.toMinutes()
    return when {
        min <= 0 -> "Abgelaufen"
        min < 60 -> "Gilt noch $min Min."
        else -> "Gilt noch ${min / 60} Std."
    }
}

/** Bildschirm ganz hell, solange das hier zu sehen ist (QR-Code zum Scannen), danach wieder wie vorher. */
@Composable
internal fun HellerBildschirm() {
    val context = LocalContext.current
    val fenster = (LocalView.current.parent as? DialogWindowProvider)?.window ?: context.findActivity()?.window
    DisposableEffect(fenster) {
        val vorher = fenster?.attributes?.screenBrightness
        fenster?.let { w -> w.attributes = w.attributes.apply { screenBrightness = 1f } }
        onDispose { fenster?.let { w -> w.attributes = w.attributes.apply { screenBrightness = vorher ?: -1f } } }
    }
}

/** QR-Code bildschirmfüllend und hell, damit ein Handy daneben ihn sofort liest. */
@Composable
internal fun QrGross(einladung: Einladung, rolle: Rolle, onZu: () -> Unit) {
    Dialog(onDismissRequest = onZu, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        HellerBildschirm()
        Surface(
            color = Color.White,
            contentColor = Color.Black,
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.padding(20.dp).fillMaxWidth().widthIn(max = 520.dp).clickable(onClickLabel = "Schließen", onClick = onZu),
        ) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Einladung als ${rolle.titel}", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Mit FamilienZeit oder der Kamera scannen",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Black.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                QrCode(
                    einladung.link,
                    Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "QR-Code der Einladung, groß" },
                )
                Spacer(Modifier.height(20.dp))
                Text(einladung.lesbar, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onZu) { KnopfText("Fertig", color = Color(0xFF0B5F66), style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** QR-Code mit runden Punkten und weichen Ecken, gut lesbar für jede Kamera. */
@Composable
internal fun QrCode(text: String, modifier: Modifier = Modifier) {
    val matrix = remember(text) { qrMatrix(text) }
    val punkt = Color(0xFF0E2A25)
    val auge = Color(0xFF1F6B5E)
    Canvas(modifier) {
        val n = matrix.width
        val z = size.minDimension / n
        // Dichte Codes ohne Lücken zwischen den Punkten
        val luecke = if (n > 41) 0f else 0.06f
        fun istAuge(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix[x, y] && !istAuge(x, y)) {
                drawRoundRect(
                    punkt,
                    topLeft = Offset(x * z + z * luecke, y * z + z * luecke),
                    size = Size(z * (1 - 2 * luecke), z * (1 - 2 * luecke)),
                    cornerRadius = CornerRadius(z * if (luecke == 0f) 0.2f else 0.4f),
                )
            }
        }
        // Die drei Erkennungsecken als runde Rahmen
        for ((ax, ay) in listOf(0 to 0, n - 7 to 0, 0 to n - 7)) {
            drawRoundRect(
                auge,
                topLeft = Offset(ax * z + z * 0.5f, ay * z + z * 0.5f),
                size = Size(z * 6f, z * 6f),
                cornerRadius = CornerRadius(z * 2f),
                style = Stroke(width = z),
            )
            drawRoundRect(
                auge,
                topLeft = Offset((ax + 2) * z, (ay + 2) * z),
                size = Size(z * 3f, z * 3f),
                cornerRadius = CornerRadius(z * 1.1f),
            )
        }
    }
}

internal fun qrMatrix(text: String): BitMatrix = QRCodeWriter().encode(
    text,
    BarcodeFormat.QR_CODE,
    0,
    0,
    buildMap<EncodeHintType, Any> {
        put(EncodeHintType.MARGIN, 0)
        // Viel Text (Termin): weniger Reserve, dafür größere Punkte, das liest eine Kamera vom Bildschirm leichter
        put(EncodeHintType.ERROR_CORRECTION, if (text.length > 120) ErrorCorrectionLevel.L else ErrorCorrectionLevel.M)
        // Umlaute und Emojis (Termine): ohne Angabe schreibt ZXing Latin-1 und macht aus Unbekanntem „?“
        if (text.any { it.code > 127 }) put(EncodeHintType.CHARACTER_SET, "UTF-8")
    },
)

// ---------------- Listen ----------------

@Composable
private fun Abschnitt(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 28.dp, bottom = 10.dp),
    )
}

@Composable
private fun EinladungsZeile(e: Einladung, onZurueckziehen: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.lesbar, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
                Text(
                    "${e.rolle.titel} · ${restText(Duration.between(Instant.now(), e.bis))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onZurueckziehen) {
                Icon(KontoSymbole.Schliessen, contentDescription = "Einladung zurückziehen")
            }
        }
    }
}

@Composable
private fun AngenommenZeile(e: Einladung, name: String?) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Bild(name ?: "?", e.benutztVon ?: e.id, 40.dp)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${name ?: "Jemand"} ist beigetreten",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${e.rolle.titel} · ${vorText(e.benutztAm)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(KontoSymbole.Haken, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun vorText(zeit: Instant?): String {
    zeit ?: return ""
    val min = Duration.between(zeit, Instant.now()).toMinutes()
    return when {
        min < 1 -> "gerade eben"
        min < 60 -> "vor $min Min."
        min < 24 * 60 -> "vor ${min / 60} Std."
        min < 48 * 60 -> "gestern"
        else -> "vor ${min / (24 * 60)} Tagen"
    }
}

// ---------------- Jemand ist beigetreten: kleine Feier ----------------

@Composable
private fun Feier(name: String, familie: String, onNochJemand: () -> Unit, onFertig: () -> Unit) {
    BackHandler(onBack = onNochJemand)
    val groesse = remember { Animatable(0.3f) }
    val hinten = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { hinten.animateTo(1f, tween(300)) }
        groesse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val farben = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(farben.scrim.copy(alpha = 0.5f * hinten.value))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Konfetti(Modifier.fillMaxSize())
        Surface(
            color = farben.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.padding(28.dp).widthIn(max = 420.dp).scale(groesse.value),
        ) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Bild(name, "neu$name", 88.dp)
                Spacer(Modifier.height(20.dp))
                Text("$name ist dabei!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Willkommen in ${familie.ifBlank { "eurer Familie" }}. Ab jetzt seht ihr denselben Kalender.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = farben.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(onClick = onFertig, modifier = Modifier.fillMaxWidth().height(56.dp)) { KnopfText("Fertig") }
                TextButton(onClick = onNochJemand, modifier = Modifier.padding(top = 4.dp)) { KnopfText("Noch jemanden einladen") }
            }
        }
    }
}

private class Schnipsel(val x: Float, val vx: Float, val vy: Float, val dreh: Float, val farbe: Int, val breit: Float, val verzoegerung: Float)

/** Konfetti in den Personenfarben, einmal von oben. */
@Composable
private fun Konfetti(modifier: Modifier = Modifier) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(3200, easing = LinearEasing)) }
    val schnipsel = remember {
        val r = Random(System.nanoTime())
        List(90) {
            Schnipsel(
                x = r.nextFloat(),
                vx = (r.nextFloat() - 0.5f) * 0.5f,
                vy = 0.2f + r.nextFloat() * 0.5f,
                dreh = (r.nextFloat() - 0.5f) * 1440f,
                farbe = r.nextInt(PersonFarben.size),
                breit = 6f + r.nextFloat() * 8f,
                verzoegerung = r.nextFloat() * 0.25f,
            )
        }
    }
    val dunkel = istDunkel()
    Canvas(modifier) {
        val zeit = t.value
        schnipsel.forEach { s ->
            val z = ((zeit - s.verzoegerung) / (1f - s.verzoegerung)).coerceIn(0f, 1f)
            if (z <= 0f || z >= 1f) return@forEach
            val x = (s.x + s.vx * z) * size.width
            val y = (-0.05f + s.vy * z + 1.1f * z * z) * size.height
            val farbe = PersonFarben[s.farbe].let { if (dunkel) it.dunkel else it.hell }.copy(alpha = (1f - z * z).coerceIn(0f, 1f))
            val b = s.breit * density / 2f
            rotate(s.dreh * z, pivot = Offset(x, y)) {
                drawRoundRect(farbe, topLeft = Offset(x - b, y - b * 0.4f), size = Size(b * 2, b * 0.8f), cornerRadius = CornerRadius(b * 0.3f))
            }
        }
    }
}

// ---------------- Senden ----------------

private fun nachricht(e: Einladung, familie: String): String = buildString {
    append("Ich lade dich in unseren Familienkalender ein")
    if (familie.isNotBlank()) append(": $familie")
    append(" 📅\n\n")
    append("Tippe auf den Link, um beizutreten:\n${e.link}\n\n")
    append("Oder öffne FamilienZeit und gib diesen Code ein: ${e.lesbar}\n")
    append("Die Einladung gilt 48 Stunden und nur einmal.")
}

private fun whatsAppPaket(context: Context): String? =
    listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

private fun perWhatsApp(context: Context, paket: String, text: String) {
    val senden = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        setPackage(paket)
    }
    try {
        context.startActivity(senden)
    } catch (_: ActivityNotFoundException) {
        teilen(context, text)
    }
}
