package de.gamingdoodz.familienzeit.ui.gruss

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahl
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.personen.bildLaden
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Pille
import de.gamingdoodz.familienzeit.ui.termin.TagDialog
import de.gamingdoodz.familienzeit.ui.termin.ZeitDialog
import de.gamingdoodz.familienzeit.ui.theme.DropdownMenu
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

private val tagKurz = DateTimeFormatter.ofPattern("EE, d. MMM", Zeitraum.DEUTSCH)

private enum class Frage { TAG, VON, ENDE, TERMIN }

/**
 * Einladung als Karte: Design antippen, „Verschicken“. Titel, Tag, Uhrzeit und Ort stehen aus dem Termin schon da
 * und lassen sich für die Karte ändern, der Termin bleibt dabei, wie er ist. Alles auf dem Handy, ohne Netz.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EinladungBildschirm(
    auftrag: EinladungsAuftrag,
    von: String,
    daten: Kalenderdaten,
    onZurueck: () -> Unit,
    /** Schon gewähltes Foto (für die Bilder in den Tests). */
    startFoto: ImageBitmap? = null,
) {
    val context = LocalContext.current
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val messer = rememberTextMeasurer(cacheSize = 48)
    val schriften = LocalFontFamilyResolver.current
    var art by rememberSaveable { mutableStateOf(auftrag.art) }
    var e by rememberSaveable { mutableStateOf(auftrag.einladung) }
    var gewaehlt by rememberSaveable { mutableStateOf(if (startFoto != null) Design.FOTO else art.designs.first()) }
    var textNr by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf(art.texte[0]) }
    var absender by rememberSaveable { mutableStateOf(von) }
    var bewegt by rememberSaveable { mutableStateOf(false) }
    var fotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var foto by remember { mutableStateOf(startFoto) }
    var lage by rememberSaveable { mutableFloatStateOf(0.5f) }
    var fotoFehler by remember { mutableStateOf(false) }
    var sendet by remember { mutableStateOf(false) }
    var fertig by remember { mutableFloatStateOf(0f) }
    var fehler by remember { mutableStateOf(false) }
    var frage by remember { mutableStateOf<Frage?>(null) }
    var anlassOffen by remember { mutableStateOf(false) }

    val design = when {
        gewaehlt.mitFoto && foto != null -> gewaehlt
        gewaehlt in art.designs -> gewaehlt
        else -> art.designs.first()
    }
    val karte = einladungsKarte(art, e, design, text.trim(), absender.trim(), foto?.let { Kartenfoto(it, lage) })

    /** Anderer Anlass: passende Designs, und der Text wechselt mit, solange er nicht selbst geschrieben ist. */
    fun anlass(neu: Einladungsart) {
        if (text in art.texte) {
            text = neu.texte[0]
            textNr = 0
        }
        art = neu
    }
    LaunchedEffect(fotoUri) {
        val uri = fotoUri ?: return@LaunchedEffect
        val bild = withContext(Dispatchers.IO) { bildLaden(context, Uri.parse(uri), 1600) }
        fotoFehler = bild == null
        if (bild != null) foto = bild.asImageBitmap()
    }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            fotoUri = uri.toString()
            lage = 0.5f
            if (!gewaehlt.mitFoto) gewaehlt = Design.FOTO
        }
    }
    val zeit = kartenZeit(laeuft = bewegt && !sendet)
    BackHandler(onBack = onZurueck)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einladungskarte", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            SendeLeiste("Verschicken", sendet, if (bewegt) fertig else 0.5f, onDrucken = { karteDrucken(context, karte, schriften, it) }) {
                haptik.fertig()
                sendet = true
                fertig = 0f
                fehler = false
                scope.launch {
                    try {
                        grusskarteTeilen(context, karte, schriften, bewegt, e.alsText()) { fertig = it }
                    } catch (x: CancellationException) {
                        throw x
                    } catch (_: Exception) {
                        fehler = true
                    } finally {
                        sendet = false
                    }
                }
            }
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Zweispaltig(abstand = 16.dp, auchQuer = true, waagerecht = Alignment.CenterHorizontally, links = {
                Kartenvorschau(karte, messer, "Vorschau der Einladung: ${e.alsText().replace("\n", ". ")}. $text") { zeit.floatValue }
                if (fehler) Text("Das hat nicht geklappt. Versuch es noch einmal.", color = MaterialTheme.colorScheme.error)

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Nur wenn das Foto nicht ganz hineinpasst
                    val bild = foto
                    if (design.mitFoto && bild != null && abs(bild.width / bild.height.toFloat() / fotoFormat(design) - 1f) > 0.03f) {
                        Text("Ausschnitt verschieben", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = lage,
                            onValueChange = { lage = it },
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ausschnitt des Fotos verschieben" },
                        )
                    }
                    // Der Anlass bestimmt, welche Designs zu sehen sind
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Design", style = MaterialTheme.typography.titleSmall)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            TextButton(onClick = { anlassOffen = true }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Anlass ${art.titel}, ändern" }) {
                                KnopfText(art.titel)
                                Spacer(Modifier.width(6.dp))
                                Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.size(18.dp).rotate(90f))
                            }
                            DropdownMenu(expanded = anlassOffen, onDismissRequest = { anlassOffen = false }, shape = RoundedCornerShape(20.dp), containerColor = kartenFarbe()) {
                                Einladungsart.entries.sortedBy { it == Einladungsart.ALLGEMEIN }.forEach { a ->
                                    DropdownMenuItem(
                                        text = { KnopfText(a.titel, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start) },
                                        onClick = {
                                            anlassOffen = false
                                            anlass(a)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    DesignReihen((if (foto != null) listOf(Design.FOTO, Design.FOTO_GROSS) else emptyList()) + art.designs, design, karte, messer) { gewaehlt = it }
                    OutlinedButton(
                        onClick = {
                            haptik.tippen()
                            galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Symbole.Galerie, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText(if (foto == null) "Eigenes Foto" else "Anderes Foto")
                    }
                    if (fotoFehler) Text("Das Foto ließ sich nicht öffnen. Versuch es mit einem anderen.", color = MaterialTheme.colorScheme.error)
                }
            }, rechts = {
                if (!auftrag.ausTermin) {
                    OutlinedButton(onClick = { frage = Frage.TERMIN }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Symbole.Heute, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Aus dem Kalender nehmen")
                    }
                }
                OutlinedTextField(
                    value = e.titel,
                    onValueChange = { e = e.copy(titel = it.take(70)) },
                    label = { Text("Was") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Pille(if (e.mehrtaegig) e.tage else tagKurz.format(e.tag), onClick = { frage = Frage.TAG })
                    Pille(e.von?.let { "ab ${uhrzeit.format(it)}" } ?: "Uhrzeit", onClick = { frage = Frage.VON }, betont = e.von != null)
                    if (e.von != null && !e.mehrtaegig) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pille(e.ende?.let { "bis ${uhrzeit.format(it)}" } ?: "Ende", onClick = { frage = Frage.ENDE }, betont = e.ende != null)
                            if (e.ende != null) IconButton(onClick = { e = e.copy(ende = null) }) { Icon(Symbole.Schliessen, contentDescription = "Ende weglassen", modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
                OutlinedTextField(
                    value = e.ort,
                    onValueChange = { e = e.copy(ort = it.take(120)) },
                    label = { Text("Wo") },
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    label = { Text("Text") },
                    minLines = 2,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptik.tippen()
                            textNr = (textNr + 1) % art.texte.size
                            text = art.texte[textNr]
                        }) { Icon(Symbole.Wuerfel, contentDescription = "Anderer Text") }
                    },
                    supportingText = { Text("Würfel antippen für einen anderen Text") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = absender,
                    onValueChange = { absender = it.take(40) },
                    label = { Text("Von") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().schalterZeile(bewegt) { bewegt = it }) {
                    Column(Modifier.weight(1f)) {
                        Text("Bewegt verschicken", style = MaterialTheme.typography.bodyLarge)
                        Text(if (bewegt) "Als GIF, etwas weniger scharf" else "Als scharfes Bild", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = bewegt, onCheckedChange = null)
                }
            })
        }
    }

    when (frage) {
        // Mehrere Tage behalten ihre Länge
        Frage.TAG -> TagDialog(e.tag, null, { frage = null }) { neu -> e = e.copy(tag = neu, bis = e.bis?.plusDays(ChronoUnit.DAYS.between(e.tag, neu))) }
        Frage.VON -> ZeitDialog(e.von ?: art.ab, "Beginn", { frage = null }) { e = e.copy(von = it) }
        Frage.ENDE -> ZeitDialog(e.ende ?: (e.von ?: LocalTime.NOON).plusHours(3), "Ende", { frage = null }) { e = e.copy(ende = it) }
        Frage.TERMIN -> TerminBlatt(daten, onWeg = { frage = null }) { t ->
            frage = null
            e = Einladungskarte.aus(t)
            Einladungsart.zu(t).let { if (it != Einladungsart.ALLGEMEIN) anlass(it) }
        }
        null -> {}
    }
}

/** Kommende Termine zum Antippen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TerminBlatt(daten: Kalenderdaten, onWeg: () -> Unit, onTermin: (Termin) -> Unit) {
    val termine = remember(daten) { TerminAuswahl.liste(daten, "") }
    ModalBottomSheet(onDismissRequest = onWeg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text("Welcher Termin?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() })
        if (termine.isEmpty()) Text("Es stehen keine Termine an.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(24.dp))
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp, bottom = 16.dp)) {
            items(termine, key = { it.id }) { t ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onTermin(t) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(t.titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(tagKurz.format(t.beginn), t.von?.let { "${uhrzeit.format(it)} Uhr" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
