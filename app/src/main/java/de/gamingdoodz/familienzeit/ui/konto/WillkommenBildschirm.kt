package de.gamingdoodz.familienzeit.ui.konto

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import android.net.Uri
import de.gamingdoodz.familienzeit.ui.scanner.QrErgebnis
import de.gamingdoodz.familienzeit.ui.scanner.SCANNER_FEHLT
import de.gamingdoodz.familienzeit.ui.scanner.rememberQrScanner
import de.gamingdoodz.familienzeit.konto.EinladungsCode
import de.gamingdoodz.familienzeit.konto.GeraetVerbinden
import de.gamingdoodz.familienzeit.konto.EinladungsVorschau
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Wiederherstellungscode
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung

/** WARTEN: Einladung eingelöst, der Ersteller muss noch zustimmen. DOPPELT: nach dem Beitreten gibt es den eigenen Namen schon in der Familie (vielleicht man selbst auf einem anderen Gerät). */
enum class Schritt { START, GRUENDEN, BEITRETEN, WIEDERHERSTELLEN, WARTEN, DOPPELT, FERTIG }

/**
 * Begrüßung ohne Anmeldung: Familie gründen, mit Code beitreten oder Konto von einem anderen Gerät holen
 * (neues Handy oder zweites Gerät derselben Person, z. B. Tablet).
 * [onAbbrechen] null heißt erster Start: dann gibt es „Erst mal umsehen“.
 */
@Composable
fun WillkommenBildschirm(
    konto: Konto,
    start: Schritt = Schritt.START,
    onFertig: () -> Unit,
    onAbbrechen: (() -> Unit)? = null,
    /** Weitere Familie auf diesem Handy (z. B. die von Freunden): ohne „Konto holen“ und „Umsehen“. */
    weitere: Boolean = false,
    /** Neu gegründet oder beigetreten, vor [onFertig]: danach folgt die Führung „Das kann die App“. */
    onNeu: (() -> Unit)? = null,
    /** Wer lädt ein? Von außen nur für die Bilder ohne Server. */
    vorschauLaden: suspend (String) -> EinladungsVorschau? = konto::einladungsVorschau,
) {
    // Gleicher Name schon in der Familie? Vielleicht dieselbe Person auf einem anderen Gerät.
    // Nicht bei einer weiteren Familie: dort würde „Konto holen“ die erste ersetzen.
    fun nachBeitritt(): Schritt {
        val doppelt = !weitere && GeraetVerbinden.namensgleiche(konto.mitglieder, konto.nutzerId, konto.name).isNotEmpty()
        return if (doppelt) Schritt.DOPPELT else Schritt.FERTIG
    }
    var schritt by rememberSaveable {
        mutableStateOf(
            when {
                start != Schritt.START -> start
                konto.wartetAuf != null -> Schritt.WARTEN
                // Beim Warten geschlossen und inzwischen bestätigt
                konto.hatFamilie && !konto.willkommenErledigt -> nachBeitritt()
                else -> start
            },
        )
    }
    // Nach „Ja, das bin ich“: Das eben beigetretene Konto wird durch das eigene ersetzt (niemand doppelt).
    var ersetzen by rememberSaveable { mutableStateOf(false) }
    val quer = niedrig()
    val context = LocalContext.current
    var vorwaerts by remember { mutableStateOf(true) }
    fun geheZu(neu: Schritt) {
        vorwaerts = neu.ordinal > schritt.ordinal
        schritt = neu
    }
    val zurueck: (() -> Unit)? = when {
        schritt == Schritt.FERTIG || schritt == Schritt.DOPPELT -> null
        schritt == Schritt.WARTEN -> onAbbrechen
        schritt == Schritt.WIEDERHERSTELLEN && ersetzen -> ({ ersetzen = false; geheZu(Schritt.DOPPELT) })
        schritt != start -> ({ geheZu(Schritt.START) })
        else -> onAbbrechen
    }
    val fertig = { onNeu?.invoke(); konto.willkommenFertig(); onFertig() }
    // Der Ersteller hat geantwortet (oder die Anfrage ist zurückgezogen)
    LaunchedEffect(schritt, konto.mitglieder.isEmpty(), konto.wartetAuf) {
        if (schritt == Schritt.WARTEN) {
            if (konto.hatFamilie) { if (konto.mitglieder.isNotEmpty()) geheZu(nachBeitritt()) } else if (konto.wartetAuf == null) geheZu(Schritt.START)
        }
    }
    // Einladungslink kommt herein, während die Begrüßung offen ist
    LaunchedEffect(konto.offeneEinladung) {
        if (konto.offeneEinladung != null && schritt != Schritt.BEITRETEN && schritt != Schritt.FERTIG && !konto.hatFamilie) {
            geheZu(Schritt.BEITRETEN)
        }
    }
    // Nach dem Gründen führt Zurück zum Kalender, nicht zurück ins Formular.
    BackHandler(enabled = zurueck != null || schritt == Schritt.FERTIG || schritt == Schritt.DOPPELT) { (zurueck ?: fertig).invoke() }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .imePadding(),
    ) {
        AnimatedContent(
            targetState = schritt,
            transitionSpec = {
                val d = Bewegung.DAUER
                if (vorwaerts) {
                    (slideInHorizontally(Bewegung.weich(d)) { it / 4 } + fadeIn(Bewegung.weich(d)))
                        .togetherWith(slideOutHorizontally(Bewegung.weich(d)) { -it / 4 } + fadeOut(Bewegung.weich(d / 2)))
                } else {
                    (slideInHorizontally(Bewegung.weich(d)) { -it / 4 } + fadeIn(Bewegung.weich(d)))
                        .togetherWith(slideOutHorizontally(Bewegung.weich(d)) { it / 4 } + fadeOut(Bewegung.weich(d / 2)))
                }
            },
            label = "Willkommen",
        ) { s ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(48.dp)) {
                    if (zurueck != null) {
                        IconButton(onClick = zurueck, modifier = Modifier.align(Alignment.CenterStart)) {
                            Icon(Symbole.Zurueck, contentDescription = "Zurück")
                        }
                    }
                }
                // Handy quer: Bild links, Begrüßung und Knöpfe rechts (untereinander passt es nicht in die Höhe)
                if (quer && s == Schritt.START) {
                    Row(Modifier.widthIn(max = 900.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        FamilienBild(Modifier.weight(1f))
                        Spacer(Modifier.width(24.dp))
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Start(
                                ersterStart = onAbbrechen == null,
                                weitere = weitere,
                                mitBild = false,
                                onGruenden = { geheZu(Schritt.GRUENDEN) },
                                onBeitreten = { geheZu(Schritt.BEITRETEN) },
                                onWiederherstellen = { geheZu(Schritt.WIEDERHERSTELLEN) },
                                onUmsehen = { konto.willkommenFertig(); onFertig() },
                                hinweis = (konto.sperrText ?: konto.hinweis).takeIf { !weitere },
                            )
                        }
                    }
                } else
                Column(Modifier.widthIn(max = 480.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (s) {
                        Schritt.START -> Start(
                            ersterStart = onAbbrechen == null,
                            weitere = weitere,
                            onGruenden = { geheZu(Schritt.GRUENDEN) },
                            onBeitreten = { geheZu(Schritt.BEITRETEN) },
                            onWiederherstellen = { geheZu(Schritt.WIEDERHERSTELLEN) },
                            onUmsehen = { konto.willkommenFertig(); onFertig() },
                            hinweis = (konto.sperrText ?: konto.hinweis).takeIf { !weitere },
                        )
                        Schritt.GRUENDEN -> Gruenden(konto) { geheZu(Schritt.FERTIG) }
                        Schritt.BEITRETEN -> Beitreten(konto, vorschauLaden) { geheZu(if (konto.hatFamilie) nachBeitritt() else Schritt.WARTEN) }
                        Schritt.WARTEN -> WartenAufBestaetigung(
                            konto,
                            weiter = when {
                                onAbbrechen != null -> "Zurück zum Kalender" to onAbbrechen
                                else -> "Erst mal umsehen" to { konto.willkommenFertig(); onFertig() }
                            },
                        )
                        Schritt.DOPPELT -> Doppelt(
                            konto,
                            onIchBins = { ersetzen = true; geheZu(Schritt.WIEDERHERSTELLEN) },
                            onJemandAnderes = { geheZu(Schritt.FERTIG) },
                        )
                        Schritt.WIEDERHERSTELLEN -> Wiederherstellen(konto, ersetzen) {
                            konto.willkommenFertig()
                            // Weitere Familien mit demselben Code gefunden: App neu starten, damit alle da sind
                            val familien = (context.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).familien
                            if (familien.neustart) familien.wechseln(familien.aktiv, activity = context as? android.app.Activity)
                            onFertig()
                        }
                        Schritt.FERTIG -> Fertig(konto, weiter = onNeu != null, onWeiter = fertig)
                    }
                }
            }
        }
    }
}

// ---------------- Start ----------------

@Composable
private fun ColumnScope.Start(
    ersterStart: Boolean,
    weitere: Boolean,
    mitBild: Boolean = true,
    onGruenden: () -> Unit,
    onBeitreten: () -> Unit,
    onWiederherstellen: () -> Unit,
    onUmsehen: () -> Unit,
    hinweis: String? = null,
) {
    if (mitBild) {
        FamilienBild()
        Spacer(Modifier.height(8.dp))
    }
    Text(
        when {
            weitere -> "Weitere Familie"
            ersterStart -> "Willkommen bei\nFamilienZeit"
            else -> "Deine Familie"
        },
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(12.dp))
    Text(
        if (weitere) {
            "Zum Beispiel die Familie von Freunden.\nDu wechselst dann einfach zwischen euren Kalendern."
        } else {
            "Ein Kalender für die ganze Familie.\nOhne Anmeldung, ohne Kosten."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    // Z. B. „Dieses Handy wurde auf einem anderen Handy abgemeldet“
    hinweis?.let {
        Spacer(Modifier.height(16.dp))
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(36.dp))
    GrosserKnopf("Familie gründen", onClick = onGruenden)
    Spacer(Modifier.height(12.dp))
    FilledTonalButton(
        onClick = onBeitreten,
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
    ) {
        Icon(Symbole.QrCode, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(10.dp))
        KnopfText("Ich habe eine Einladung", style = MaterialTheme.typography.titleSmall)
    }
    Spacer(Modifier.height(20.dp))
    if (!weitere) {
        TextButton(onClick = onWiederherstellen) {
            Icon(Symbole.Handy, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            KnopfText("Ich nutze FamilienZeit schon")
        }
    }
    if (ersterStart && !weitere) {
        TextButton(onClick = onUmsehen) {
            KnopfText("Erst mal umsehen", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(Modifier.height(12.dp))
}

// ---------------- Gründen ----------------

@Composable
private fun ColumnScope.Gruenden(konto: Konto, onErfolg: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(konto.name) }
    var familie by rememberSaveable { mutableStateOf("") }
    val aktion = rememberAktion()
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    // Der Name der Familie ist kein Muss: er lässt sich später ändern
    val bereit = name.isNotBlank()
    val los = { if (bereit) aktion.starte(onErfolg) { konto.familieGruenden(familie.ifBlank { FAMILIE_OHNE_NAMEN }, name) } }

    Kopf("Familie gründen", "Du bist dann Ersteller und kannst die anderen einladen.")
    Feld(name, { name = it }, "Wie heißt du?", "z. B. Kev", Modifier.focusRequester(fokus))
    Spacer(Modifier.height(16.dp))
    Feld(familie, { familie = it }, "Wie heißt eure Familie?", "z. B. Familie Sonnenschein", fertig = los, zusatz = "Kann leer bleiben, später änderbar")
    AnimatedVisibility(familie.isNotBlank()) {
        Vorschau(familie.trim(), name.trim())
    }
    FehlerText(aktion.fehler)
    Spacer(Modifier.height(24.dp))
    GrosserKnopf("Familie gründen", aktiv = bereit, laeuft = aktion.laeuft, onClick = los)
}

/** So heißt die Familie, wenn beim Gründen kein Name eingetragen ist. */
internal const val FAMILIE_OHNE_NAMEN = "Unsere Familie"

/** Kleine Vorschau, wie die Familie gleich aussieht. */
@Composable
private fun Vorschau(familie: String, name: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Bild(name.ifBlank { "?" }, "ich", 44.dp)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(familie, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    if (name.isBlank()) "Ersteller" else "$name · Ersteller",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------- Beitreten ----------------

@Composable
private fun ColumnScope.Beitreten(konto: Konto, vorschauLaden: suspend (String) -> EinladungsVorschau?, onErfolg: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(konto.name) }
    var code by rememberSaveable { mutableStateOf(konto.offeneEinladung.orEmpty()) }
    val aktion = rememberAktion()
    val context = LocalContext.current
    // Code aus dem Link übernehmen (auch wenn er später hereinkommt)
    LaunchedEffect(konto.offeneEinladung) {
        konto.offeneEinladung?.let { code = it; aktion.fehler = null; konto.offeneEinladung = null }
    }
    // Vorschau: wer lädt ein, in welche Familie. Ungültige Codes fallen sofort auf.
    var vorschau by remember { mutableStateOf<EinladungsVorschau?>(null) }
    var ungueltig by remember { mutableStateOf(false) }
    LaunchedEffect(code) {
        vorschau = null
        ungueltig = false
        if (code.length != EinladungsCode.LAENGE) return@LaunchedEffect
        delay(200)
        runCatching { vorschauLaden(code) }
            .onSuccess { vorschau = it; ungueltig = it == null }
    }
    val bereit = name.isNotBlank() && code.length == EinladungsCode.LAENGE && !ungueltig
    val los = { if (bereit) aktion.starte(onErfolg) { konto.beitreten(code, name) } }

    // Eigener QR-Scanner (Kamera + ZXing, ohne Google)
    val scannen = rememberQrScanner { e ->
        when (e) {
            is QrErgebnis.Gelesen -> {
                val gelesen = EinladungsCode.ausLink(runCatching { Uri.parse(e.text.trim()) }.getOrNull())
                if (gelesen != null) { code = gelesen; aktion.fehler = null } else aktion.fehler = "Das ist kein Einladungs-QR-Code von FamilienZeit."
            }
            QrErgebnis.NichtVerfuegbar -> aktion.fehler = SCANNER_FEHLT
            QrErgebnis.Abgebrochen -> Unit
        }
    }

    // Einladung erkannt (Link, QR-Code oder eingetippt): der Code ist erledigt, es fehlt höchstens noch der Name
    val erkannt = vorschau != null
    val nameFokus = remember { FocusRequester() }
    LaunchedEffect(erkannt) { if (erkannt && name.isBlank()) runCatching { nameFokus.requestFocus() } }

    Kopf(
        vorschau?.let { "${it.familie} beitreten" } ?: "Familie beitreten",
        when {
            !erkannt -> "Scanne den QR-Code oder gib den Code ein, den du bekommen hast."
            konto.name.isBlank() -> "Sag nur noch, wie du heißt."
            vorschau?.bestaetigen == true -> "Tippe auf „Beitreten“. Danach wirst du noch bestätigt."
            else -> "Tippe nur noch auf „Beitreten“."
        },
    )
    AnimatedVisibility(code.isEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        FilledTonalButton(onClick = scannen, modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth().heightIn(min = 60.dp)) {
            Icon(KontoSymbole.Scannen, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(10.dp))
            KnopfText("QR-Code scannen", style = MaterialTheme.typography.titleSmall)
        }
    }
    AnimatedVisibility(!erkannt, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        CodeKaestchen(code, { code = it; aktion.fehler = null }, onFertig = los, modifier = Modifier.fillMaxWidth())
    }
    AnimatedVisibility(code.isEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        TextButton(onClick = { einfuegen(context)?.let { code = EinladungsCode.aus(it) } }, modifier = Modifier.padding(top = 8.dp)) {
            Icon(KontoSymbole.Einfuegen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            KnopfText("Code oder Link einfügen")
        }
    }
    AnimatedVisibility(
        vorschau != null || ungueltig,
        enter = expandVertically(Bewegung.weich()) + fadeIn(Bewegung.weich()),
        exit = shrinkVertically(Bewegung.weich()) + fadeOut(Bewegung.weich()),
    ) {
        val v = vorschau
        if (v != null) EinladungsVorschauKarte(v) else if (ungueltig) FehlerText("Diese Einladung ist abgelaufen oder wurde schon benutzt. Bitte um eine neue.")
    }
    Spacer(Modifier.height(24.dp))
    Feld(name, { name = it }, "Wie heißt du?", "So sehen dich die anderen", Modifier.focusRequester(nameFokus), fertig = los)
    FehlerText(aktion.fehler)
    Spacer(Modifier.height(24.dp))
    GrosserKnopf("Beitreten", aktiv = bereit, laeuft = aktion.laeuft, onClick = los)
    AnimatedVisibility(erkannt && !aktion.laeuft, enter = fadeIn(), exit = fadeOut()) {
        TextButton(onClick = { code = ""; aktion.fehler = null }, modifier = Modifier.padding(top = 8.dp)) { KnopfText("Anderer Code") }
    }
}

/** „Kev lädt dich ein“: Familie, Rolle und wie viele schon dabei sind. */
@Composable
private fun EinladungsVorschauKarte(v: EinladungsVorschau) {
    val farben = MaterialTheme.colorScheme
    Surface(
        color = farben.primaryContainer,
        contentColor = farben.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Bild(v.von.ifBlank { "?" }, "von" + v.von, 52.dp)
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${v.von.ifBlank { "Jemand" }} lädt dich ein",
                    style = MaterialTheme.typography.bodyMedium,
                    color = farben.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Text(v.familie, style = MaterialTheme.typography.titleLarge, maxLines = 2)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RollenSchild(v.rolle)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (v.mitglieder == 1) "1 Mitglied" else "${v.mitglieder} Mitglieder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = farben.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

// ---------------- Wiederherstellen (auch zweites Gerät) ----------------

/** Titel wie der Eintrag in Einstellungen → Konto und Geräte. */
const val KONTO_HOLEN = "Konto von einem anderen Gerät holen"

@Composable
private fun ColumnScope.Wiederherstellen(konto: Konto, ersetzen: Boolean, onErfolg: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    val aktion = rememberAktion()
    val bereit = code.length == Wiederherstellungscode.LAENGE
    val holen = { c: String -> aktion.starte(onErfolg) { konto.wiederherstellen(c, ersetzen) } }
    val los = { if (bereit) holen(code) }
    val scannen = rememberQrScanner { e ->
        when (e) {
            is QrErgebnis.Gelesen -> {
                val gelesen = GeraetVerbinden.codeAus(e.text)
                when {
                    gelesen != null -> { code = gelesen; holen(gelesen) }
                    EinladungsCode.ausLink(runCatching { Uri.parse(e.text.trim()) }.getOrNull()) != null ->
                        aktion.fehler = "Das ist eine Einladung. Hier brauchst du den QR-Code von deinem anderen Gerät."
                    else -> aktion.fehler = "Das ist kein Konto-QR-Code von FamilienZeit."
                }
            }
            QrErgebnis.NichtVerfuegbar -> aktion.fehler = SCANNER_FEHLT
            QrErgebnis.Abgebrochen -> Unit
        }
    }

    Kopf(
        KONTO_HOLEN,
        "Für ein neues Handy oder ein zweites Gerät wie ein Tablet. Du bist dann auf allen Geräten dieselbe Person.",
    )
    // So kommt man an den QR-Code
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbole.Handy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.size(14.dp))
            Text(
                "Auf dem anderen Gerät: Einstellungen → Konto und Geräte → Weiteres Gerät verbinden. Dort steht der QR-Code.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
    }
    AnimatedVisibility(code.isEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        FilledTonalButton(onClick = scannen, modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth().heightIn(min = 60.dp)) {
            Icon(KontoSymbole.Scannen, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(10.dp))
            KnopfText("QR-Code scannen", style = MaterialTheme.typography.titleSmall)
        }
    }
    OutlinedTextField(
        value = code,
        onValueChange = { code = Wiederherstellungscode.bereinigen(it).take(Wiederherstellungscode.LAENGE); aktion.fehler = null },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Wiederherstellungscode") },
        placeholder = { Text("XXXX-XXXX-XXXX-XXXX-XXXX-XXXX", fontFamily = FontFamily.Monospace) },
        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
        singleLine = true,
        visualTransformation = Vierergruppen,
        supportingText = { Text("${code.length} von ${Wiederherstellungscode.LAENGE} Zeichen") },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { los() }),
        shape = MaterialTheme.shapes.medium,
    )
    FehlerText(aktion.fehler)
    Spacer(Modifier.height(24.dp))
    GrosserKnopf("Konto holen", aktiv = bereit, laeuft = aktion.laeuft, onClick = los)
}

// ---------------- Doppelt: gleicher Name schon in der Familie ----------------

@Composable
private fun ColumnScope.Doppelt(konto: Konto, onIchBins: () -> Unit, onJemandAnderes: () -> Unit) {
    val gleiche = GeraetVerbinden.namensgleiche(konto.mitglieder, konto.nutzerId, konto.name)
    val name = gleiche.firstOrNull()?.name ?: konto.name
    Kopf(
        "Bist du schon dabei?",
        "In ${konto.familienName.ifBlank { "der Familie" }} gibt es schon jemanden namens $name.",
    )
    gleiche.firstOrNull()?.let { m ->
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Bild(m.name.ifBlank { "?" }, m.id, 44.dp)
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                    m.rolle?.let {
                        Text(it.titel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    Text(
        "Bist du das auf einem anderen Handy oder Tablet? Dann hol dein Konto hierher. So stehst du nur einmal in der Familie und siehst überall dasselbe.",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(28.dp))
    GrosserKnopf("Ja, das bin ich", onClick = onIchBins)
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = onJemandAnderes, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        KnopfText("Nein, das ist jemand anderes", style = MaterialTheme.typography.titleSmall)
    }
}

/** Zeigt den Code in Vierergruppen mit Strich, ohne die Eingabe selbst zu ändern. */
private val Vierergruppen = VisualTransformation { text ->
    val roh = text.text
    val aus = roh.chunked(4).joinToString("-")
    TransformedText(
        AnnotatedString(aus),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = if (offset <= 0) 0 else offset + (offset - 1) / 4
            override fun transformedToOriginal(offset: Int) = (offset - offset / 5).coerceIn(0, roh.length)
        },
    )
}

// ---------------- Fertig ----------------

@Composable
private fun ColumnScope.Fertig(konto: Konto, weiter: Boolean, onWeiter: () -> Unit) {
    val groesse = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        groesse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val context = LocalContext.current
    Spacer(Modifier.height(24.dp))
    Box(
        Modifier
            .size(112.dp)
            .scale(groesse.value)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            KontoSymbole.Haken,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(56.dp),
        )
    }
    Spacer(Modifier.height(24.dp))
    Text(
        if (konto.familienName.isNotBlank()) "Willkommen in\n${konto.familienName}!" else "Geschafft!",
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        when {
            !konto.istErsteller -> "Ab jetzt seht ihr alle denselben Kalender."
            weiter -> "Gleich kannst du deine Familie einladen."
            else -> "Lade jetzt deine Familie ein. Das geht unter Einstellungen → Familie."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    konto.code?.let { code ->
        Spacer(Modifier.height(28.dp))
        CodeKarte(code, onKopieren = { kopieren(context, code, geheim = true) })
    }
    Spacer(Modifier.height(28.dp))
    GrosserKnopf(if (weiter) "Weiter" else "Zum Kalender", onClick = onWeiter)
    Spacer(Modifier.height(12.dp))
}

/** Wiederherstellungscode groß und gut lesbar, mit Kopieren. */
@Composable
fun CodeKarte(code: String, onKopieren: () -> Unit) {
    var kopiert by remember { mutableStateOf(false) }
    LaunchedEffect(kopiert) { if (kopiert) { kotlinx.coroutines.delay(2000); kopiert = false } }
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(KontoSymbole.Schluessel, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Dein Wiederherstellungscode", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                code.replace("-", " "),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Damit holst du dein Konto auf ein neues Handy. Schreib ihn dir auf und gib ihn niemandem.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = { onKopieren(); kopiert = true },
                modifier = Modifier.align(Alignment.End),
            ) {
                AnimatedContent(kopiert, label = "kopiert") { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (k) KontoSymbole.Haken else KontoSymbole.Kopieren, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        KnopfText(if (k) "Kopiert" else "Kopieren")
                    }
                }
            }
        }
    }
}

// ---------------- Kleine Teile ----------------

@Composable
private fun Kopf(titel: String, text: String) {
    Text(titel, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth().semantics { heading() })
    Spacer(Modifier.height(8.dp))
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(28.dp))
}

@Composable
fun Feld(
    wert: String,
    onWert: (String) -> Unit,
    titel: String,
    hinweis: String,
    modifier: Modifier = Modifier,
    fertig: (() -> Unit)? = null,
    /** Kleine Zeile unter dem Feld. */
    zusatz: String? = null,
) {
    OutlinedTextField(
        value = wert,
        onValueChange = { onWert(it.take(60)) },
        modifier = modifier.fillMaxWidth(),
        label = { Text(titel) },
        placeholder = { Text(hinweis) },
        supportingText = zusatz?.let { { Text(it) } },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = if (fertig != null) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { fertig?.invoke() }),
    )
}

@Composable
fun FehlerText(fehler: String?) {
    AnimatedVisibility(fehler != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) {
            Text(fehler.orEmpty(), Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun GrosserKnopf(text: String, aktiv: Boolean = true, laeuft: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = aktiv && !laeuft,
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
    ) {
        AnimatedContent(laeuft, label = "laeuft") { l ->
            if (l) KleinerLader(MaterialTheme.colorScheme.onSurface) else KnopfText(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}
