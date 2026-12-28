package de.gamingdoodz.familienzeit.ui.foto

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.FotoVorschlag
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.PaketZustand
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Planerfoto
import de.gamingdoodz.familienzeit.daten.Sicherung
import de.gamingdoodz.familienzeit.ui.daten.Mitte
import de.gamingdoodz.familienzeit.ui.daten.Unterleiste
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.personen.bildLaden
import de.gamingdoodz.familienzeit.ui.sprache.PaketAnzeige
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.termin.WannTeil
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ein Bild, das an FamilienZeit geteilt wurde (z. B. eine Einladung aus WhatsApp): Termine daraus übernehmen. */
object FotoUebergabe {
    var bild by mutableStateOf<Uri?>(null)
}

enum class FotoSchritt { WAHL, LESEN, PAKET, VORSCHAU, NICHTS, FERTIG, FEHLER }

/** Eine Familie, in die eingetragen werden kann. */
data class FotoFamilie(val platz: Int, val name: String, val personen: List<Person>)

/** Ein erkannter Familienplaner: Monat, Spalten und wem sie gehören (Personen-Id, null = noch offen). */
data class FotoPlaner(
    val monat: YearMonth,
    val spalten: List<String>,
    val zuordnung: Map<String, String?>,
    /** Uhrzeiten ohne Text je Spalte: Nummern der Vorschläge und der Titel, den sie zusammen bekommen. */
    val ohneText: Map<String, Set<Int>>,
    val titel: Map<String, String> = emptyMap(),
) {
    companion object {
        fun aus(e: Planerfoto.Ergebnis, vorschlaege: List<FotoVorschlag>, zuordnung: Map<String, String?>) = FotoPlaner(
            e.monat,
            e.spalten.filter { s -> vorschlaege.any { s in it.spalten } }.distinct() +
                vorschlaege.flatMap { it.spalten }.distinct().filter { it !in e.spalten },
            zuordnung,
            vorschlaege.filter { it.ohneTitel && it.termin.titel == "Termin" }.groupBy { it.spalten.first() }.mapValues { (_, l) -> l.map { it.nr }.toSet() },
        )
    }
}

/** Welche Person zu welcher Spaltenüberschrift gehört („Mama“), damit man es nur einmal sagen muss. Nur auf dem Handy. */
private class Spaltenspeicher(context: android.content.Context, platz: Int) {
    private val speicher = context.getSharedPreferences("fotospalten_$platz", android.content.Context.MODE_PRIVATE)
    fun alle(): Map<String, String> = speicher.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
    fun merken(spalte: String, person: String?) = speicher.edit().putString(spalte.trim().lowercase(), person).apply()
}

/** Alles, was der Bildschirm zeigt (auch für die Bilder-Tests ohne Kamera und Texterkennung). */
class FotoZustand {
    var schritt by mutableStateOf(FotoSchritt.WAHL)
    var bild by mutableStateOf<ImageBitmap?>(null)
    var vorschlaege by mutableStateOf<List<FotoVorschlag>>(emptyList())
    var art by mutableStateOf(Fototext.Art.KEINE)
    var text by mutableStateOf("")
    var fehler by mutableStateOf("")
    var laeuft by mutableStateOf(false)
    var eingetragen by mutableStateOf(0)
    var fuerAlle by mutableStateOf<List<String>>(emptyList())
    var familien by mutableStateOf<List<FotoFamilie>>(emptyList())
    var familie by mutableStateOf(0)
    /** Nur bei einem Familienplaner (Tage als Zeilen, Personen als Spalten). */
    var planer by mutableStateOf<FotoPlaner?>(null)
    /** Ein Planer wurde erkannt und wird noch einmal genau gelesen (dauert etwas). */
    var genau by mutableStateOf(false)

    val personen: List<Person> get() = familien.firstOrNull { it.platz == familie }?.personen.orEmpty()
    val anzahl: Int get() = vorschlaege.count { it.an }
}

/**
 * Termine vom Foto: Terminkarte, Elternbrief, Einladung oder gedruckter Kalender. Texterkennung auf dem Handy,
 * Vorschau mit allen gefundenen Terminen (anhaken, ändern, Personen und Familie), dann eintragen mit Rückgängig.
 */
@Composable
fun FotoBildschirm(kalender: Kalender, darfSchreiben: Boolean, start: Uri?, onFertig: () -> Unit, onSelbst: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FamilienZeit
    val scope = rememberCoroutineScope()
    val haptik = rememberHaptik()
    val z = remember { FotoZustand() }
    var eingetrageneIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var eingetragenIn by remember { mutableStateOf<Kalender?>(null) }

    // Familien, in die man schreiben darf (die angezeigte zuerst)
    val ziele = remember {
        (listOf(kalender) + app.weitere.filter { it.konto.hatFamilie && it.konto.darfSchreiben })
    }
    fun familienAktualisieren() {
        z.familien = ziele.map { k ->
            FotoFamilie(k.konto.platz, k.konto.familienName.ifBlank { "Familie" }, k.daten.personen.takeIf { !k.daten.beispiel }.orEmpty())
        }
        if (z.familien.none { it.platz == z.familie }) z.familie = kalender.konto.platz
    }
    LaunchedEffect(Unit) { familienAktualisieren() }
    fun ziel(): Kalender = ziele.firstOrNull { it.konto.platz == z.familie } ?: kalender

    // Foto, das auf die Texterkennung wartet (wird beim ersten Mal erst geladen)
    var wartet by remember { mutableStateOf<Bitmap?>(null) }

    // Dasselbe Foto in voller Größe, falls es ein Familienplaner mit kleiner Schrift ist
    var quelle by remember { mutableStateOf<Uri?>(null) }

    fun erkennen(bitmap: Bitmap) {
        z.schritt = FotoSchritt.LESEN
        z.genau = false
        z.planer = null
        wartet = null
        scope.launch {
            val zeilen = runCatching { Texterkennung.zeilen(context, bitmap) }.getOrElse {
                z.fehler = "Die Texterkennung hat nicht geklappt. Bitte versuch es noch einmal."
                z.schritt = FotoSchritt.FEHLER
                return@launch
            }
            z.genau = Planerfoto.vermutet(zeilen)
            // Klappt das genaue Lesen nicht, bleibt der normale Weg
            val planer = if (!z.genau) null else {
                try {
                    Texterkennung.planer(context, zeilen, bitmap, LocalDate.now()) { quelle?.let { bildLaden(context, it, Texterkennung.PLANER_SEITE) } }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } catch (_: OutOfMemoryError) {
                    null
                }
            }?.takeIf { it.funde.isNotEmpty() }
            if (planer != null) {
                val daten = ziel().daten
                val zuordnung = FotoVorschlag.zuordnen(planer.spalten, z.personen, Spaltenspeicher(context, z.familie).alle())
                z.text = planer.text
                z.art = Fototext.Art.LISTE
                z.vorschlaege = FotoVorschlag.aus(planer.funde, daten, zuordnung = zuordnung)
                z.planer = FotoPlaner.aus(planer, z.vorschlaege, zuordnung)
                haptik.fertig()
                z.schritt = FotoSchritt.VORSCHAU
                return@launch
            }
            val e = withContext(Dispatchers.Default) { Fototext.lesen(zeilen) }
            z.text = e.text
            z.art = e.art
            z.vorschlaege = FotoVorschlag.aus(e.funde, ziel().daten)
            // Kurz zeigen, dass gelesen wurde (sonst blitzt die Animation nur auf)
            kotlinx.coroutines.delay(500)
            z.schritt = if (z.vorschlaege.isEmpty()) FotoSchritt.NICHTS else FotoSchritt.VORSCHAU
            if (z.vorschlaege.isNotEmpty()) haptik.fertig()
        }
    }

    fun lesen(uri: Uri) {
        z.schritt = FotoSchritt.LESEN
        z.fuerAlle = emptyList()
        z.genau = false
        quelle = uri
        scope.launch {
            val bitmap: Bitmap? = withContext(Dispatchers.IO) { bildLaden(context, uri, Texterkennung.MAX_SEITE) }
            if (bitmap == null) {
                z.fehler = "Das Bild ließ sich nicht öffnen."
                z.schritt = FotoSchritt.FEHLER
                return@launch
            }
            z.bild = bitmap.asImageBitmap()
            if (Texterkennung.bereit(context)) {
                erkennen(bitmap)
            } else {
                wartet = bitmap
                Textmodell.pruefen(context)
                z.schritt = FotoSchritt.PAKET
            }
        }
    }

    // Kamera: Foto in den Cache (keine Kamera-Berechtigung nötig, die Kamera-App macht das Foto)
    val kameraDatei = remember { File(context.cacheDir, "kamera").apply { mkdirs() }.let { File(it, "termine.jpg") } }
    var kameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val kamera = rememberKameraFoto(onFehler = { z.fehler = it; z.schritt = FotoSchritt.FEHLER }) { ok -> if (ok) kameraUri?.let(::lesen) }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::lesen) }

    LaunchedEffect(start) { start?.let(::lesen) }

    BackHandler(enabled = z.schritt == FotoSchritt.VORSCHAU || z.schritt == FotoSchritt.NICHTS || z.schritt == FotoSchritt.PAKET) {
        if (z.schritt == FotoSchritt.PAKET) Textmodell.abbrechen()
        z.schritt = FotoSchritt.WAHL
    }

    FotoInhalt(
        z = z,
        darfSchreiben = darfSchreiben,
        paket = PaketAnzeige(Textmodell.zustand, Textmodell.fortschritt, Textmodell.fehler),
        onPaketLaden = { Textmodell.laden(context) { wartet?.let(::erkennen) } },
        onPaketAbbrechen = {
            Textmodell.abbrechen()
            z.schritt = FotoSchritt.WAHL
        },
        onZurueck = onFertig,
        onKamera = {
            try {
                val uri = FileProvider.getUriForFile(context, context.packageName + ".dateien", kameraDatei)
                kameraUri = uri
                kamera(uri)
            } catch (_: ActivityNotFoundException) {
                z.fehler = "Auf diesem Handy gibt es keine Kamera-App. Du kannst ein Bild aus der Galerie wählen."
                z.schritt = FotoSchritt.FEHLER
            } catch (_: IllegalArgumentException) {
                z.fehler = "Die Kamera ließ sich nicht öffnen."
                z.schritt = FotoSchritt.FEHLER
            }
        },
        onGalerie = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onFamilie = { platz ->
            z.familie = platz
            val daten = ziel().daten
            val personen = daten.personen.takeIf { !daten.beispiel }.orEmpty()
            z.fuerAlle = emptyList()
            val planer = z.planer
            if (planer != null) {
                val neu = FotoVorschlag.zuordnen(planer.spalten, personen, Spaltenspeicher(context, platz).alle())
                z.planer = planer.copy(zuordnung = neu)
                z.vorschlaege = z.vorschlaege.map { v -> v.copy(termin = v.termin.copy(personen = v.spalten.mapNotNull { neu[it] }.distinct())) }
            } else {
                z.vorschlaege = z.vorschlaege.map { v -> v.copy(termin = v.termin.copy(personen = FotoVorschlag.personenIn(v.termin.titel, personen))) }
            }
        },
        onMonat = { monat ->
            z.planer = z.planer?.copy(monat = monat)
            z.vorschlaege = FotoVorschlag.imMonat(z.vorschlaege, monat, ziel().daten)
        },
        onSpalte = { spalte, person ->
            z.planer?.let { p ->
                z.vorschlaege = FotoVorschlag.spalteFuer(z.vorschlaege, spalte, p.zuordnung[spalte], person)
                z.planer = p.copy(zuordnung = p.zuordnung + (spalte to person))
                Spaltenspeicher(context, z.familie).merken(spalte, person)
            }
        },
        onEintragen = {
            val ziel = ziel()
            val termine = FotoVorschlag.zumSpeichern(z.vorschlaege)
            if (termine.isEmpty()) return@FotoInhalt
            z.laeuft = true
            scope.launch {
                runCatching {
                    if (termine.size >= 20 && ziel === kalender) app.sicherung.sichern(Sicherung.VOR_IMPORT)
                    ziel.mehrereSpeichern(emptyList(), termine)
                }.onSuccess { neu ->
                    eingetrageneIds = neu.map { it.id }
                    eingetragenIn = ziel
                    z.eingetragen = neu.size
                    haptik.fertig()
                    z.schritt = FotoSchritt.FERTIG
                }.onFailure {
                    z.fehler = it.message ?: "Das hat nicht geklappt."
                    z.schritt = FotoSchritt.FEHLER
                }
                z.laeuft = false
            }
        },
        onRueckgaengig = {
            val k = eingetragenIn ?: return@FotoInhalt
            z.laeuft = true
            scope.launch {
                runCatching { k.mehrereLoeschen(eingetrageneIds) }
                z.laeuft = false
                onFertig()
            }
        },
        onSelbst = onSelbst,
    )
}

// ---------------- Sichtbarer Teil ----------------

private val tagZahl = DateTimeFormatter.ofPattern("d", Zeitraum.DEUTSCH)
private val monatKurz = DateTimeFormatter.ofPattern("MMM", Zeitraum.DEUTSCH)
private val wochentagKurz = DateTimeFormatter.ofPattern("EEEE", Zeitraum.DEUTSCH)
private val bisTag = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)
private val jahrForm = DateTimeFormatter.ofPattern("yyyy", Zeitraum.DEUTSCH)

/** Der sichtbare Teil, ohne Kamera und Kalender (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FotoInhalt(
    z: FotoZustand,
    darfSchreiben: Boolean,
    paket: PaketAnzeige,
    onPaketLaden: () -> Unit,
    onPaketAbbrechen: () -> Unit,
    onZurueck: () -> Unit,
    onKamera: () -> Unit,
    onGalerie: () -> Unit,
    onFamilie: (Int) -> Unit,
    onEintragen: () -> Unit,
    onRueckgaengig: () -> Unit,
    onSelbst: () -> Unit,
    onMonat: (YearMonth) -> Unit = {},
    onSpalte: (String, String?) -> Unit = { _, _ -> },
) {
    var textZeigen by remember { mutableStateOf(false) }
    var bildZeigen by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Termine vom Foto", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    if (z.schritt != FotoSchritt.FERTIG) {
                        IconButton(onClick = {
                            if (z.schritt == FotoSchritt.VORSCHAU || z.schritt == FotoSchritt.NICHTS) z.schritt = FotoSchritt.WAHL else if (z.schritt == FotoSchritt.PAKET) onPaketAbbrechen() else onZurueck()
                        }) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        AnimatedContent(
            targetState = if (darfSchreiben) z.schritt else null,
            transitionSpec = {
                (fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich(), initialScale = 0.97f))
                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            modifier = Modifier.padding(innen).fillMaxSize(),
            label = "Foto",
        ) { s ->
            when (s) {
                null -> Mitte(Symbole.Warnung, "Nur ansehen", "Kinder können keine Termine eintragen. Frag einen Erwachsenen aus deiner Familie.") {
                    Button(onClick = onZurueck, modifier = Modifier.heightIn(min = 52.dp)) { KnopfText("Zurück") }
                }
                FotoSchritt.WAHL -> Wahl(onKamera, onGalerie)
                FotoSchritt.LESEN -> Lesen(z.bild, z.genau)
                FotoSchritt.PAKET -> PaketLaden(paket, onPaketLaden, onPaketAbbrechen)
                FotoSchritt.VORSCHAU -> Vorschau(z, onFamilie, onMonat, onSpalte, onEintragen, onBild = { bildZeigen = true }, onText = { textZeigen = true })
                FotoSchritt.NICHTS -> Mitte(
                    Symbole.Lupe,
                    "Kein Datum gefunden",
                    if (z.text.isBlank()) {
                        "Auf dem Foto war kein Text zu lesen. Halte das Handy gerade darüber, mit gutem Licht und nicht zu weit weg."
                    } else {
                        "Text war da, aber kein Datum, das FamilienZeit sicher lesen kann. Versuch es gerader und näher, oder trag den Termin selbst ein."
                    },
                ) {
                    Button(onClick = onKamera, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Icon(Symbole.Kamera, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Neues Foto", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(onClick = onSelbst, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { KnopfText("Selbst eintragen") }
                    if (z.text.isNotBlank()) {
                        TextButton(onClick = { textZeigen = true }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Gelesenen Text zeigen") }
                    }
                }
                FotoSchritt.FERTIG -> Fertig(z.eingetragen, z.laeuft, onRueckgaengig, onZurueck)
                FotoSchritt.FEHLER -> Mitte(Symbole.Warnung, "Das hat nicht geklappt", z.fehler.ifBlank { "Bitte versuch es noch einmal." }) {
                    Button(onClick = { z.schritt = FotoSchritt.WAHL }, modifier = Modifier.heightIn(min = 52.dp)) { KnopfText("Noch einmal") }
                }
            }
        }
    }
    if (textZeigen) {
        AlertDialog(
            onDismissRequest = { textZeigen = false },
            title = { Text("Gelesener Text") },
            text = {
                Text(
                    z.text.ifBlank { "Kein Text erkannt." },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { textZeigen = false }) { KnopfText("Schließen") } },
        )
    }
    val b = z.bild
    if (bildZeigen && b != null) {
        AlertDialog(
            onDismissRequest = { bildZeigen = false },
            text = {
                Image(
                    b,
                    contentDescription = "Dein Foto",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(MaterialTheme.shapes.medium),
                )
            },
            confirmButton = { TextButton(onClick = { bildZeigen = false }) { KnopfText("Schließen") } },
        )
    }
}

// ---------------- Wahl ----------------

@Composable
private fun Wahl(onKamera: () -> Unit, onGalerie: () -> Unit) {
    val haptik = rememberHaptik()
    val schema = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Bild: Blatt mit Terminzeilen und Kamera
            Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(168.dp).background(Brush.radialGradient(listOf(schema.primary.copy(alpha = 0.16f), Color.Transparent)), CircleShape))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = kartenFarbe(),
                    modifier = Modifier.size(width = 104.dp, height = 132.dp).weicherSchatten(MaterialTheme.shapes.medium),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        listOf(0.9f, 0.6f, 0.8f, 0.5f, 0.7f).forEachIndexed { i, breite ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(if (i == 1) schema.tertiary else schema.primary.copy(alpha = 0.7f), CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Box(Modifier.fillMaxWidth(breite).height(7.dp).background(schema.outlineVariant, CircleShape))
                            }
                        }
                    }
                }
                Box(
                    Modifier.offset(x = 52.dp, y = 44.dp).size(56.dp).background(schema.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Symbole.Kamera, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(28.dp))
                }
            }
            Text(
                "Termine abfotografieren",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { heading() },
            )
            Text(
                "Terminkarte, Elternbrief, Schulkalender oder euer Familienplaner an der Wand. Du siehst alles vor dem Speichern und kannst es ändern.",
                style = MaterialTheme.typography.bodyLarge,
                color = schema.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(shape = MaterialTheme.shapes.large, color = kartenFarbe(), modifier = Modifier.fillMaxWidth().weicherSchatten(MaterialTheme.shapes.large, 3.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("So klappt es am besten", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Tipp(Symbole.Heute, "Gerade von oben, ganze Seite im Bild")
                    Tipp(Symbole.Sonne, "Gutes Licht, nicht verwackeln")
                    Tipp(Symbole.Stift, "Gedrucktes klappt am besten, gut lesbare Handschrift meistens auch")
                    Tipp(Symbole.Schloss, "Das Foto bleibt auf deinem Handy, gelesen wird ohne Internet")
                }
            }
        }
        Unterleiste {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { haptik.tippen(); onKamera() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Symbole.Kamera, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    KnopfText("Foto machen", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(onClick = { haptik.tippen(); onGalerie() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Symbole.Galerie, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    KnopfText("Bild aus der Galerie", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun Tipp(symbol: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------- Texterkennung laden ----------------

/** Beim ersten Foto: die Texterkennung einmal laden, danach geht es mit dem Foto von selbst weiter. */
@Composable
private fun PaketLaden(paket: PaketAnzeige, onLaden: () -> Unit, onAbbrechen: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Mitte(
        Symbole.Wolke,
        "Texterkennung einmal laden",
        "Damit FamilienZeit dein Foto lesen kann, braucht sie einmal die Texterkennung (${Textmodell.GROESSE_MB} MB). " +
            "Danach liest dein Handy Fotos ganz allein, ohne Internet und ohne Google.",
    ) {
        when (paket.zustand) {
            PaketZustand.LAEDT, PaketZustand.DA -> {
                val prozent = (paket.fortschritt * 100).toInt()
                LinearProgressIndicator(
                    progress = { paket.fortschritt },
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().height(8.dp),
                )
                Text(
                    if (prozent >= 97) "Wird eingerichtet …" else "Wird geladen … $prozent %",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(onClick = onAbbrechen, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Abbrechen") }
            }
            else -> {
                paket.fehler?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = schema.error, textAlign = TextAlign.Center) }
                Button(onClick = onLaden, modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Symbole.Wolke, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    KnopfText(
                        if (paket.zustand == PaketZustand.FEHLER) "Noch mal versuchen" else "Jetzt laden",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextButton(onClick = onAbbrechen, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Später") }
            }
        }
    }
}

// ---------------- Lesen ----------------

@Composable
private fun Lesen(bild: ImageBitmap?, genau: Boolean) {
    val schema = MaterialTheme.colorScheme
    val lauf = rememberInfiniteTransition(label = "Lesen")
    val linie by lauf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse), label = "Linie")
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .height(340.dp)
                .clip(MaterialTheme.shapes.large)
                .background(schema.surfaceContainerHigh)
                .drawWithContent {
                    drawContent()
                    // Leuchtende Linie, die über das Foto wandert
                    val y = size.height * linie
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Transparent, schema.primary.copy(alpha = 0.35f), Color.Transparent), startY = y - 60f, endY = y + 60f),
                        topLeft = Offset(0f, y - 60f),
                        size = Size(size.width, 120f),
                    )
                    drawRect(schema.primary, topLeft = Offset(0f, y - 2f), size = Size(size.width, 4f))
                }
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            if (bild != null) {
                Image(bild, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                CircularProgressIndicator()
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            if (genau) "Familienplaner erkannt" else "Termine werden gesucht …",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (genau) "Jede Spalte wird genau gelesen, das dauert einen Moment." else "Alles passiert auf deinem Handy.",
            style = MaterialTheme.typography.bodyMedium,
            color = schema.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------- Vorschau ----------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun Vorschau(
    z: FotoZustand,
    onFamilie: (Int) -> Unit,
    onMonat: (YearMonth) -> Unit,
    onSpalte: (String, String?) -> Unit,
    onEintragen: () -> Unit,
    onBild: () -> Unit,
    onText: () -> Unit,
) {
    val haptik = rememberHaptik()
    val schema = MaterialTheme.colorScheme
    var bearbeiten by remember { mutableStateOf<Int?>(null) }
    val gesamt = z.vorschlaege.size
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            item(key = "kopf") {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .background(Brush.linearGradient(listOf(schema.primaryContainer, schema.tertiaryContainer.copy(alpha = 0.7f))))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        z.bild?.let { b ->
                            Image(
                                b,
                                contentDescription = "Foto ansehen",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 64.dp, height = 84.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(onClick = onBild),
                            )
                            Spacer(Modifier.width(14.dp))
                        }
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                            Text(
                                if (gesamt == 1) "1 Termin gefunden" else "$gesamt Termine gefunden",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = schema.onPrimaryContainer,
                            )
                            Text(
                                "Antippen zum Ändern. Nur Angehakte werden eingetragen.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = schema.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
            if (z.familien.size > 1) {
                item(key = "familie") {
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("In welche Familie?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            z.familien.forEach { f ->
                                val an = f.platz == z.familie
                                val hinter by animateColorAsState(if (an) schema.primaryContainer else Color.Transparent, Bewegung.weich(), label = "Familie")
                                Surface(
                                    onClick = { haptik.tippen(); onFamilie(f.platz) },
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = hinter,
                                    border = BorderStroke(if (an) 2.dp else 1.dp, if (an) schema.primary else schema.outlineVariant),
                                    modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                                ) {
                                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Symbole.Familie, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val planer = z.planer
            if (planer != null) {
                item(key = "planer") {
                    PlanerKarte(
                        planer,
                        z.personen,
                        onMonat = { haptik.tippen(); onMonat(it) },
                        onSpalte = { s, p -> haptik.tippen(); onSpalte(s, p) },
                        onTitel = { s, t ->
                            z.planer = planer.copy(titel = planer.titel + (s to t))
                            z.vorschlaege = FotoVorschlag.titelFuer(z.vorschlaege, planer.ohneText[s].orEmpty(), t)
                        },
                    )
                }
            } else if (z.personen.isNotEmpty()) {
                item(key = "fuer") {
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Für wen?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        PersonenWahl(z.personen, z.fuerAlle) { ids ->
                            z.fuerAlle = ids
                            z.vorschlaege = FotoVorschlag.personenFuerAlle(z.vorschlaege, ids)
                        }
                        Text(
                            "Gilt für alle angehakten. Einzeln änderst du es beim Antippen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = schema.onSurfaceVariant,
                        )
                    }
                }
            }
            item(key = "u") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Gefunden",
                        style = MaterialTheme.typography.titleSmall,
                        color = schema.primary,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (gesamt > 2) {
                        val alle = z.vorschlaege.all { it.an }
                        TextButton(onClick = { z.vorschlaege = z.vorschlaege.map { it.copy(an = !alle) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                            KnopfText(if (alle) "Keine" else "Alle anhaken")
                        }
                    }
                }
            }
            items(z.vorschlaege, key = { it.nr }) { v ->
                VorschlagKarte(
                    v,
                    z.personen,
                    zeigeJahr = z.vorschlaege.any { it.termin.beginn.year != LocalDate.now().year },
                    onAn = { an -> haptik.tippen(); z.vorschlaege = z.vorschlaege.map { if (it.nr == v.nr) it.copy(an = an) else it } },
                    onOeffnen = { bearbeiten = v.nr },
                )
            }
            item(key = "text") {
                TextButton(onClick = onText, modifier = Modifier.heightIn(min = 48.dp)) {
                    KnopfText("Gelesenen Text zeigen")
                }
            }
        }
        Unterleiste {
            Button(
                onClick = onEintragen,
                enabled = z.anzahl > 0 && !z.laeuft,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                if (z.laeuft) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = schema.onPrimary, strokeWidth = 2.5.dp)
                } else {
                    KnopfText(
                        when (z.anzahl) {
                            0 -> "Nichts angehakt"
                            1 -> "1 Termin eintragen"
                            else -> "${z.anzahl} Termine eintragen"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }

    val nr = bearbeiten
    val v = z.vorschlaege.firstOrNull { it.nr == nr }
    if (v != null) {
        BearbeitenBlatt(
            v,
            z.personen,
            onAendern = { neu -> z.vorschlaege = z.vorschlaege.map { if (it.nr == neu.nr) neu else it } },
            onWeg = { bearbeiten = null },
        )
    }
}

private val monatLang = DateTimeFormatter.ofPattern("LLLL yyyy", Zeitraum.DEUTSCH)

/** Familienplaner: welcher Monat, wem gehört welche Spalte und was die Uhrzeiten ohne Text bedeuten. */
@Composable
private fun PlanerKarte(
    planer: FotoPlaner,
    personen: List<Person>,
    onMonat: (YearMonth) -> Unit,
    onSpalte: (String, String?) -> Unit,
    onTitel: (String, String) -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = kartenFarbe(), modifier = Modifier.fillMaxWidth().weicherSchatten(MaterialTheme.shapes.large, 3.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    monatLang.format(planer.monat),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading(); liveRegion = LiveRegionMode.Polite },
                )
                IconButton(onClick = { onMonat(planer.monat.minusMonths(1)) }) { Icon(Symbole.Weiter, contentDescription = "Einen Monat früher", modifier = Modifier.rotate(180f)) }
                IconButton(onClick = { onMonat(planer.monat.plusMonths(1)) }) { Icon(Symbole.Weiter, contentDescription = "Einen Monat später") }
            }
            if (personen.isNotEmpty()) {
                Text("Wem gehört welche Spalte?", style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
            }
            planer.spalten.forEach { s ->
                if (personen.isNotEmpty()) SpalteZeile(s, personen.firstOrNull { it.id == planer.zuordnung[s] }, personen) { onSpalte(s, it) }
                val zahl = planer.ohneText[s].orEmpty().size
                if (zahl > 0) {
                    val frage = if (zahl == 1) "1 Uhrzeit ohne Text. Was ist das?" else "$zahl Uhrzeiten ohne Text. Was ist das?"
                    Text(frage, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
                    OutlinedTextField(
                        value = planer.titel[s].orEmpty(),
                        onValueChange = { onTitel(s, it.take(120)) },
                        placeholder = { Text("Zum Beispiel Arbeit", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 6.dp).semantics { contentDescription = "$s: $frage" },
                    )
                }
            }
        }
    }
}

/** Eine Spalte des Planers mit der Person, der sie gehört. */
@Composable
private fun SpalteZeile(spalte: String, person: Person?, personen: List<Person>, onPerson: (String?) -> Unit) {
    val schema = MaterialTheme.colorScheme
    var offen by remember { mutableStateOf(false) }
    val alle = person == null && spalte.trim().lowercase() in setOf("alle", "familie", "gemeinsam", "wir")
    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(spalte, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Box {
            Surface(
                onClick = { offen = true },
                shape = MaterialTheme.shapes.extraLarge,
                color = if (person == null && !alle) schema.tertiaryContainer else schema.surfaceContainerHigh,
                modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 230.dp).semantics { role = Role.DropdownList },
            ) {
                Row(Modifier.heightIn(min = 48.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (person != null) {
                        PersonBild(person, groesse = 28.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        person?.name ?: if (alle) "Ganze Familie" else "Wer ist das?",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = if (person == null) 6.dp else 0.dp).weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.size(16.dp).rotate(90f))
                }
            }
            DropdownMenu(
                expanded = offen,
                onDismissRequest = { offen = false },
                shape = MaterialTheme.shapes.large,
                containerColor = kartenFarbe(),
                border = BorderStroke(1.dp, schema.outlineVariant),
            ) {
                personen.forEach { p ->
                    DropdownMenuItem(
                        text = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { PersonBild(p, groesse = 28.dp) },
                        onClick = { offen = false; onPerson(p.id) },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Niemand bestimmtes") },
                    leadingIcon = { Icon(Symbole.Familie, contentDescription = null) },
                    onClick = { offen = false; onPerson(null) },
                )
            }
        }
    }
}

@Composable
private fun VorschlagKarte(v: FotoVorschlag, personen: List<Person>, zeigeJahr: Boolean, onAn: (Boolean) -> Unit, onOeffnen: () -> Unit) {
    val t = v.termin
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    val wann = when {
        t.mehrtaegig && t.von != null && t.bis != null -> "${uhrzeit.format(t.von)} bis ${bisTag.format(t.ende)}, ${uhrzeit.format(t.bis)} Uhr"
        t.mehrtaegig -> "bis " + bisTag.format(t.ende)
        t.ganztaegig -> "Ganztägig"
        t.bis != null -> "${uhrzeit.format(t.von)} – ${uhrzeit.format(t.bis)} Uhr"
        else -> "${uhrzeit.format(t.von)} Uhr"
    } + (t.wiederholung?.let { " · " + it.titel } ?: "")
    val wer = t.personen.mapNotNull { id -> personen.firstOrNull { it.id == id } }
    val hinweis = when {
        v.schonDa -> "Schon im Kalender"
        v.vielleicht != null -> "Vielleicht schon da: " + v.vielleicht.titel
        v.vorbei -> "Schon vorbei"
        v.ohneTitel -> "Titel prüfen"
        else -> null
    }
    val hinter by animateColorAsState(if (v.an) kartenFarbe() else schema.surfaceContainer.copy(alpha = 0.6f), Bewegung.weich(), label = "Karte")
    Surface(
        onClick = onOeffnen,
        shape = form,
        color = hinter,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (v.an) Modifier.weicherSchatten(form, 3.dp) else Modifier)
            .semantics {
                contentDescription = "${t.titel}, ${wochentagKurz.format(t.beginn)} ${t.beginn.dayOfMonth}. ${monatKurz.format(t.beginn)}, $wann" +
                    (if (wer.isNotEmpty()) ", für " + wer.joinToString(", ") { it.name } else "") +
                    (hinweis?.let { ", $it" } ?: "") + if (v.an) ", wird eingetragen" else ", wird nicht eingetragen"
            },
    ) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .toggleable(value = v.an, role = Role.Checkbox, onValueChange = onAn)
                    .semantics { contentDescription = "${t.titel} eintragen" },
                contentAlignment = Alignment.Center,
            ) {
                Checkbox(checked = v.an, onCheckedChange = null)
            }
            Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tagZahl.format(t.beginn), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (v.an) schema.primary else schema.onSurfaceVariant)
                Text(monatKurz.format(t.beginn), style = MaterialTheme.typography.labelMedium, color = schema.onSurfaceVariant)
                if (zeigeJahr) Text(jahrForm.format(t.beginn), style = MaterialTheme.typography.labelSmall, color = schema.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.titel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (v.an) schema.onSurface else schema.onSurfaceVariant,
                )
                Text(
                    wochentagKurz.format(t.beginn).replaceFirstChar { it.uppercase() } + " · " + wann,
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hinweis != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(shape = CircleShape, color = if (v.ohneTitel && !v.schonDa && !v.vorbei) schema.tertiaryContainer else schema.surfaceContainerHighest) {
                        Text(hinweis, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                }
            }
            if (wer.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                    wer.take(3).forEach { PersonBild(it, groesse = 28.dp) }
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(Symbole.Stift, contentDescription = null, tint = schema.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

/** Einen gefundenen Termin ändern: Titel, Wann (auch Wiederholung), Ort, Für wen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BearbeitenBlatt(v: FotoVorschlag, personen: List<Person>, onAendern: (FotoVorschlag) -> Unit, onWeg: () -> Unit) {
    val zustand = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun schliessen() {
        scope.launch { zustand.hide() }.invokeOnCompletion { onWeg() }
    }
    ModalBottomSheet(onDismissRequest = onWeg, sheetState = zustand, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Termin prüfen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            if (v.quelle.isNotBlank()) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        "Aus dem Foto: „${v.quelle.take(160)}“",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            OutlinedTextField(
                value = v.termin.titel,
                onValueChange = { onAendern(v.copy(termin = v.termin.copy(titel = it.take(120)), ohneTitel = false)) },
                label = { Text("Was?") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            WannTeil(v.termin, ohneWiederholung = false) { neu -> onAendern(v.copy(termin = neu, vorbei = neu.ende.isBefore(LocalDate.now()))) }
            OutlinedTextField(
                value = v.termin.ort.orEmpty(),
                onValueChange = { onAendern(v.copy(termin = v.termin.copy(ort = it.take(200).ifBlank { null }))) },
                label = { Text("Wo? (freiwillig)") },
                leadingIcon = { Icon(Symbole.Ort, contentDescription = null, modifier = Modifier.size(20.dp)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (personen.isNotEmpty()) {
                Text("Für wen?", style = MaterialTheme.typography.titleMedium)
                PersonenWahl(personen, v.termin.personen) { onAendern(v.copy(termin = v.termin.copy(personen = it))) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onAendern(v.copy(an = !v.an)); schliessen() },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) { KnopfText(if (v.an) "Nicht eintragen" else "Doch eintragen", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Button(
                    onClick = { onAendern(v.copy(an = true)); schliessen() },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) { KnopfText("Fertig") }
            }
        }
    }
}

// ---------------- Fertig ----------------

@Composable
private fun Fertig(anzahl: Int, laeuft: Boolean, onRueckgaengig: () -> Unit, onFertig: () -> Unit) {
    val groesse = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { groesse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    Mitte(
        Symbole.Haken,
        if (anzahl == 1) "1 Termin ist im Kalender" else "$anzahl Termine sind im Kalender",
        "Deine Familie sieht sie gleich auch.",
        symbolGroesse = groesse.value,
    ) {
        Button(onClick = onFertig, enabled = !laeuft, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            KnopfText("Fertig", style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = onRueckgaengig, enabled = !laeuft, modifier = Modifier.heightIn(min = 48.dp)) {
            if (laeuft) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else KnopfText("Rückgängig machen")
        }
    }
}
