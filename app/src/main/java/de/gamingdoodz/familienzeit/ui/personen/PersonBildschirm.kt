package de.gamingdoodz.familienzeit.ui.personen

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.DatePickerDialog
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.ui.semantics.heading
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Zusammenlegen
import de.gamingdoodz.familienzeit.konto.GeraetVerbinden
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Mitglied
import de.gamingdoodz.familienzeit.ui.familie.MitgliedBlatt
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.FehlerText
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.konto.RollenSchild
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Was das runde Bild zeigt. */
private enum class BildArt(val titel: String) { SYMBOL("Symbol"), BUCHSTABE("Buchstabe"), FOTO("Foto") }

/**
 * Person anlegen oder bearbeiten: Name, eigene Farbe, Foto oder Symbol, Geburtstag.
 * [personId] leer = neue Person ohne Handy (z. B. kleines Kind).
 * Gespeichert wird auf dem Handy und dann abgeglichen, geht also auch offline.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonBildschirm(
    kalender: Kalender,
    konto: Konto,
    personId: String,
    onZurueck: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alt = remember(personId) { kalender.daten.person(personId) }
    val neu = alt == null
    val andere = kalender.daten.personen.filter { it.id != personId }
    val darf = konto.darfSchreiben

    var name by rememberSaveable { mutableStateOf(alt?.name.orEmpty()) }
    var farbe by rememberSaveable {
        mutableStateOf(alt?.farbe ?: PersonFarben.indices.firstOrNull { i -> andere.none { it.farbe == i } } ?: 0)
    }
    var symbol by rememberSaveable { mutableStateOf(alt?.symbol?.takeIf { Bildsymbole.kennt(it) } ?: "⭐") }
    var geburtstag by rememberSaveable { mutableStateOf(alt?.geburtstag?.toEpochDay()) }
    // Foto: neues JPEG, oder altes entfernen
    var neuesFoto by remember { mutableStateOf<ByteArray?>(null) }
    var fotoWeg by rememberSaveable { mutableStateOf(false) }
    val altesFoto = alt?.let { fotoVon(it) }
    val neuesBild = remember(neuesFoto) {
        neuesFoto?.let { b -> BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() }
    }
    val foto: ImageBitmap? = neuesBild ?: altesFoto.takeIf { !fotoWeg }
    var art by rememberSaveable {
        mutableStateOf(
            when {
                alt?.foto != null -> BildArt.FOTO
                alt != null && alt.istBuchstabe -> BildArt.BUCHSTABE
                else -> BildArt.SYMBOL
            },
        )
    }

    var zuschneiden by remember { mutableStateOf<Bitmap?>(null) }
    var bildFehler by remember { mutableStateOf<String?>(null) }
    var datumWaehlen by remember { mutableStateOf(false) }
    var loeschen by remember { mutableStateOf(false) }
    // Zusammenlegen: erst die andere Person wählen, dann bestätigen
    var zusammenWaehlen by remember { mutableStateOf(false) }
    var zusammenMit by remember { mutableStateOf<Person?>(null) }
    var verwerfen by remember { mutableStateOf(false) }
    var mitglied by remember { mutableStateOf<Mitglied?>(null) }
    val speichern = rememberAktion()

    fun laden(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val bild = withContext(Dispatchers.IO) { bildLaden(context, uri) }
            if (bild == null) bildFehler = "Das Bild ließ sich nicht öffnen." else zuschneiden = bild
        }
    }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { laden(it) }
    val kameraDatei = remember {
        File(context.cacheDir, "kamera").apply { mkdirs() }.let { File(it, "foto.jpg") }
    }
    var kameraUri by remember { mutableStateOf<Uri?>(null) }
    val kamera = de.gamingdoodz.familienzeit.ui.foto.rememberKameraFoto(onFehler = { bildFehler = it }) { ok -> if (ok) laden(kameraUri) }

    val geaendert = neu && name.isNotBlank() || alt != null && (
        name.trim() != alt.name || farbe != alt.farbe || symbolFuer(art, symbol) != alt.symbol ||
            geburtstag != alt.geburtstag?.toEpochDay() || neuesFoto != null || fotoWeg
        )
    val kannSpeichern = darf && name.isNotBlank() && geaendert && !speichern.laeuft

    val haptik = rememberHaptik()
    fun sichern() {
        if (!kannSpeichern) return
        val basis = alt ?: Person(
            id = "",
            name = "",
            farbe = farbe,
            sortierung = (kalender.daten.personen.maxOfOrNull { it.sortierung } ?: -1) + 1,
        )
        val p = basis.copy(
            name = name.trim().take(40),
            farbe = farbe,
            symbol = symbolFuer(art, symbol),
            geburtstag = geburtstag?.let(LocalDate::ofEpochDay),
        )
        val fotoNeu = if (art == BildArt.FOTO) neuesFoto else null
        val entfernen = art != BildArt.FOTO && alt?.foto != null || fotoWeg
        haptik.fertig()
        speichern.starte(onZurueck) { kalender.personSpeichern(p, fotoNeu, entfernen) }
    }

    fun zurueck() {
        if (geaendert && darf) verwerfen = true else onZurueck()
    }
    BackHandler(onBack = ::zurueck)

    val dunkel = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val personFarbe by animateColorAsState(
        PersonFarben[farbe.mod(PersonFarben.size)].let { if (dunkel) it.dunkel else it.hell },
        Bewegung.weich(),
        label = "Farbe",
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (neu) "Neue Person" else if (darf) "Person bearbeiten" else "Person", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = ::zurueck) { Icon(Symbole.Schliessen, contentDescription = "Schließen") }
                },
                actions = {
                    if (darf) {
                        FilledTonalButton(
                            onClick = ::sichern,
                            enabled = kannSpeichern,
                            modifier = Modifier.padding(end = 8.dp),
                        ) { KnopfText("Speichern") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innen ->
        Box(Modifier.fillMaxSize()) {
            // Sanfter Schein in der Personenfarbe hinter dem Bild
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .background(Brush.verticalGradient(listOf(personFarbe.copy(alpha = 0.28f), Color.Transparent))),
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(innen)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Zweispaltig(waagerecht = Alignment.CenterHorizontally, links = {
                Spacer(Modifier.height(8.dp))
                Box {
                    GrossesBild(name, art, symbol, foto, personFarbe, 136.dp)
                    if (darf) {
                        Surface(
                            onClick = { art = BildArt.FOTO; galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shadowElevation = 4.dp,
                            border = BorderStroke(3.dp, MaterialTheme.colorScheme.surface),
                            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(PersonenSymbole.Kamera, contentDescription = "Foto wählen", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    name.trim().ifBlank { "Name" },
                    transitionSpec = { fadeIn(Bewegung.weich(150)).togetherWith(fadeOut(Bewegung.weich(150))) },
                    label = "Name",
                ) { n ->
                    Text(
                        n,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (name.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val unterzeile = geburtstag?.let { g ->
                    geburtstagText(Person("", name, farbe, geburtstag = LocalDate.ofEpochDay(g)), LocalDate.now())
                } ?: if (alt?.nutzer != null) "Nutzt FamilienZeit selbst" else "Ohne eigenes Handy"
                Text(
                    unterzeile,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (!darf) {
                    Spacer(Modifier.height(16.dp))
                    Hinweis("Kinder können Personen nur ansehen.")
                }
                Spacer(Modifier.height(24.dp))

                // ---------- Name ----------
                Karte {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Name") },
                        placeholder = { Text("Zum Beispiel Lena oder Oma") },
                        singleLine = true,
                        enabled = darf,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // ---------- Farbe ----------
                Karte {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Farbe", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(
                            PersonFarben[farbe.mod(PersonFarben.size)].name,
                            style = MaterialTheme.typography.labelLarge,
                            color = personFarbe,
                        )
                    }
                    Text(
                        "Daran erkennt man die Termine dieser Person.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        maxItemsInEachRow = 5,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PersonFarben.forEachIndexed { i, f ->
                            val vergeben = andere.filter { it.farbe == i }
                            FarbKreis(
                                farbe = if (dunkel) f.dunkel else f.hell,
                                name = f.name,
                                gewaehlt = i == farbe,
                                vergebenAn = vergeben.firstOrNull()?.name,
                                aktiv = darf,
                                onClick = { farbe = i },
                            )
                        }
                    }
                }

                }, rechts = {
                // ---------- Bild ----------
                Karte {
                    Text("Bild", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Umschalter(BildArt.entries, art, titel = { it.titel }, onWahl = { art = it }, enabled = darf)
                    Spacer(Modifier.height(16.dp))
                    AnimatedContent(
                        art,
                        transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(150))) },
                        label = "Bildart",
                    ) { a ->
                        when (a) {
                            BildArt.SYMBOL -> SymbolAuswahl(symbol, personFarbe, darf) { symbol = it }
                            BildArt.BUCHSTABE -> Text(
                                "Zeigt groß den ersten Buchstaben des Namens in der Personenfarbe.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            BildArt.FOTO -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FotoKnopf("Galerie", PersonenSymbole.Galerie, darf, Modifier.weight(1f)) {
                                        galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    FotoKnopf("Kamera", PersonenSymbole.Kamera, darf, Modifier.weight(1f)) {
                                        try {
                                            val uri = FileProvider.getUriForFile(context, context.packageName + ".dateien", kameraDatei)
                                            kameraUri = uri
                                            kamera(uri)
                                        } catch (e: ActivityNotFoundException) {
                                            bildFehler = "Auf diesem Handy gibt es keine Kamera-App."
                                        } catch (e: IllegalArgumentException) {
                                            bildFehler = "Die Kamera ließ sich nicht öffnen."
                                        }
                                    }
                                }
                                if (foto != null && darf) {
                                    TextButton(
                                        onClick = { neuesFoto = null; fotoWeg = true },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { KnopfText("Foto entfernen") }
                                }
                                Text(
                                    "Das Foto sieht nur deine Familie.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    FehlerText(bildFehler)
                }

                // ---------- Geburtstag ----------
                Karte(onClick = if (darf) ({ datumWaehlen = true }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).background(personFarbe.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(PersonenSymbole.Torte, contentDescription = null, tint = personFarbe, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Geburtstag", style = MaterialTheme.typography.titleMedium)
                            Text(
                                geburtstag?.let { datumGeburtstag.format(LocalDate.ofEpochDay(it)) } ?: "Antippen zum Eintragen",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (geburtstag != null && darf) {
                            IconButton(onClick = { geburtstag = null }) {
                                Icon(Symbole.Schliessen, contentDescription = "Geburtstag entfernen", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    if (geburtstag != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Steht jedes Jahr von selbst im Kalender, mit Alter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // ---------- Handy ----------
                val verknuepft = alt?.nutzer?.let { id -> konto.mitglieder.firstOrNull { it.id == id } ?: Mitglied(id, alt.name, null) }
                val gesperrt = alt != null && verknuepft == null && konto.gesperrte.any { it.person == alt.id }
                Karte(onClick = verknuepft?.takeIf { konto.istErsteller && it.id != konto.nutzerId }?.let { m -> { mitglied = m } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (verknuepft != null) PersonenSymbole.Handy else PersonenSymbole.Kind,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    gesperrt -> "Gerade gesperrt"
                                    verknuepft == null -> "Ohne eigenes Handy"
                                    verknuepft.id == konto.nutzerId -> "Das bist du"
                                    else -> "Nutzt FamilienZeit auf dem eigenen Handy"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (gesperrt) {
                                    "Sieht nichts von eurer Familie. Entsperren: zurück zur Seite Familie."
                                } else if (verknuepft == null) {
                                    "Termine für diese Person tragen die anderen ein. Gut für kleine Kinder."
                                } else {
                                    verknuepft.rolle?.erklaerung ?: "Mitglied der Familie"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (konto.istErsteller && verknuepft != null && verknuepft.id != konto.nutzerId) {
                                Text(
                                    "Rolle ändern, sperren oder entfernen",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (verknuepft != null) {
                            Spacer(Modifier.width(8.dp))
                            RollenSchild(verknuepft.rolle)
                        }
                    }
                }

                FehlerText(speichern.fehler)

                // Doppelt da (z. B. einmal ohne Handy angelegt, einmal beim Beitreten entstanden): zu einer machen
                val zumZusammenlegen = if (alt == null || kalender.daten.beispiel) emptyList() else kandidatenZumZusammenlegen(alt, andere, konto.nutzerId)
                if (!neu && darf && zumZusammenlegen.isNotEmpty()) {
                    val gleich = zumZusammenlegen.firstOrNull { GeraetVerbinden.gleicherName(it.name, alt!!.name) }
                    if (gleich != null) {
                        Hinweis("${alt!!.name} steht zweimal in der Familie. Leg beide zu einer Person zusammen, dann bleiben alle Termine erhalten.")
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = { if (gleich != null && zumZusammenlegen.size == 1) zusammenMit = gleich else zusammenWaehlen = true },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
                    ) {
                        Icon(PersonenSymbole.Zusammenlegen, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Mit anderer Person zusammenlegen")
                    }
                }

                if (!neu && darf && alt?.nutzer == null) {
                    OutlinedButton(
                        onClick = { loeschen = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(56.dp),
                    ) {
                        Icon(KontoSymbole.Loeschen, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Person löschen")
                    }
                }
                })
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // ---------- Fenster ----------
    zuschneiden?.let { bild ->
        FotoZuschnitt(
            bild = bild,
            onFertig = { jpeg ->
                neuesFoto = jpeg
                fotoWeg = false
                art = BildArt.FOTO
                bildFehler = null
                zuschneiden = null
            },
            onAbbrechen = { zuschneiden = null },
        )
    }

    if (datumWaehlen) {
        val heute = LocalDate.now()
        val zustand = rememberDatePickerState(
            initialSelectedDateMillis = geburtstag?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() },
            initialDisplayedMonthMillis = (geburtstag?.let(LocalDate::ofEpochDay) ?: heute.minusYears(5))
                .withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 1900..heute.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(heute)

                override fun isSelectableYear(year: Int): Boolean = year <= heute.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { datumWaehlen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        zustand.selectedDateMillis?.let {
                            geburtstag = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        }
                        datumWaehlen = false
                    },
                    enabled = zustand.selectedDateMillis != null,
                ) { KnopfText("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { datumWaehlen = false }) { KnopfText("Abbrechen") } },
        ) {
            DatePicker(zustand, title = { Text("Geburtstag", Modifier.padding(start = 24.dp, top = 16.dp)) })
        }
    }

    if (loeschen && alt != null) {
        val a = rememberAktion()
        Bestaetigen(
            titel = "${alt.name} löschen?",
            text = "Die Termine bleiben erhalten, ${alt.name} wird nur aus ihnen entfernt.",
            knopf = "Löschen",
            aktion = a,
            symbol = KontoSymbole.Loeschen,
            onJa = { a.starte({ loeschen = false; onZurueck() }) { kalender.personLoeschen(alt.id) } },
            onAbbrechen = { loeschen = false },
        )
    }

    if (zusammenWaehlen && alt != null) {
        AlertDialog(
            onDismissRequest = { zusammenWaehlen = false },
            title = { Text("Mit wem zusammenlegen?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Wähle die Person, die dieselbe ist wie ${alt.name}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    kandidatenZumZusammenlegen(alt, andere, konto.nutzerId).forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
                                .clickable { zusammenWaehlen = false; zusammenMit = p }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PersonBild(p, 40.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (p.nutzer != null) "Mit eigenem Handy" else "Ohne eigenes Handy",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { zusammenWaehlen = false }) { KnopfText("Abbrechen") } },
        )
    }

    zusammenMit?.let { mit ->
        val a = rememberAktion()
        val plan = alt?.let { Zusammenlegen.wasBleibt(it, mit) }
        if (plan != null) {
            val (bleibt, weg) = plan
            Bestaetigen(
                titel = "Zu einer Person machen?",
                text = "Alle Termine, Aufgaben und Vorlagen von ${weg.name} (ohne Handy) gehen an ${bleibt.name}" +
                    (if (bleibt.nutzer != null) " (mit Handy)" else "") +
                    ". Danach gibt es ${bleibt.name} nur noch einmal. Nichts wird gelöscht außer dem doppelten Eintrag.",
                knopf = "Zusammenlegen",
                aktion = a,
                symbol = PersonenSymbole.Zusammenlegen,
                gefaehrlich = false,
                onJa = { a.starte({ zusammenMit = null; onZurueck() }) { kalender.personenZusammenlegen(weg, bleibt) } },
                onAbbrechen = { zusammenMit = null },
            )
        }
    }

    if (verwerfen) {
        AlertDialog(
            onDismissRequest = { verwerfen = false },
            title = { Text("Änderungen verwerfen?") },
            text = { Text("Was du hier geändert hast, wird nicht gespeichert.") },
            confirmButton = {
                TextButton(onClick = { verwerfen = false; onZurueck() }) { KnopfText("Verwerfen") }
            },
            dismissButton = {
                TextButton(onClick = { verwerfen = false; sichern() }, enabled = kannSpeichern) { KnopfText("Speichern") }
            },
        )
    }

    mitglied?.let { m ->
        MitgliedBlatt(
            konto = konto,
            mitglied = konto.mitglieder.firstOrNull { it.id == m.id } ?: m,
            onSchliessen = { mitglied = null },
            onWeg = { mitglied = null },
        )
    }
}

private fun symbolFuer(art: BildArt, symbol: String): String = if (art == BildArt.BUCHSTABE) "" else symbol

// ---------------- Bausteine ----------------

/** Großes rundes Bild mit Ring in der Personenfarbe; wechselt weich zwischen Foto, Symbol und Buchstabe. */
@Composable
private fun GrossesBild(name: String, art: BildArt, symbol: String, foto: ImageBitmap?, farbe: Color, groesse: Dp) {
    val flaeche = MaterialTheme.colorScheme.surface
    val inhalt: Any = when {
        foto != null && art == BildArt.FOTO -> foto
        art == BildArt.SYMBOL -> symbol
        else -> "#" + (name.trim().take(1).uppercase().ifBlank { "?" })
    }
    Box(
        Modifier
            .size(groesse)
            .shadow(12.dp, CircleShape, ambientColor = farbe, spotColor = farbe)
            .background(flaeche, CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .background(farbe.copy(alpha = 0.2f).compositeOver(flaeche))
            .border(4.dp, farbe, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            inhalt,
            transitionSpec = {
                (fadeIn(Bewegung.weich()) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.6f))
                    .togetherWith(fadeOut(Bewegung.weich(150)) + scaleOut(targetScale = 0.8f))
            },
            contentKey = { if (it is ImageBitmap) "foto" + it.hashCode() else it },
            label = "Bild",
        ) { i ->
            when (i) {
                is ImageBitmap -> Image(
                    i,
                    contentDescription = "Foto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
                is String -> if (i.startsWith("#")) {
                    Text(i.drop(1), color = farbe, fontWeight = FontWeight.Bold, fontSize = (groesse.value * 0.42f).sp)
                } else {
                    Bildsymbol(i, groesse = groesse * 0.5f, farbe = farbe)
                }
            }
        }
        // Ring über dem Foto
        Box(Modifier.fillMaxSize().border(4.dp, farbe, CircleShape))
    }
}

@Composable
private fun FarbKreis(farbe: Color, name: String, gewaehlt: Boolean, vergebenAn: String?, aktiv: Boolean, onClick: () -> Unit) {
    val groesse by animateFloatAsState(
        if (gewaehlt) 1.12f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "Farbkreis",
    )
    val beschreibung = name + (if (gewaehlt) ", gewählt" else "") + (vergebenAn?.let { ", hat schon $it" } ?: "")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .graphicsLayer { scaleX = groesse; scaleY = groesse }
            .clip(CircleShape)
            .clickable(enabled = aktiv, onClick = onClick)
            .semantics {
                contentDescription = beschreibung
                selected = gewaehlt
            },
    ) {
        if (gewaehlt) Box(Modifier.size(52.dp).border(3.dp, farbe, CircleShape))
        Box(
            Modifier
                .size(if (gewaehlt) 40.dp else 44.dp)
                .background(farbe, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val vorne = if (farbe.luminance() > 0.5f) Color(0xFF10201C) else Color.White
            when {
                gewaehlt -> Icon(KontoSymbole.Haken, contentDescription = null, tint = vorne, modifier = Modifier.size(22.dp))
                // Schon vergeben: kleiner Punkt, wählen geht trotzdem
                vergebenAn != null -> Box(Modifier.size(8.dp).background(vorne.copy(alpha = 0.75f), CircleShape))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymbolAuswahl(gewaehlt: String, farbe: Color, aktiv: Boolean, onWahl: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SymbolGruppen.forEach { (gruppe, symbole) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(gruppe, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    maxItemsInEachRow = 8,
                ) {
                    symbole.forEach { s ->
                        val an = s == gewaehlt
                        val hinten by animateColorAsState(
                            if (an) farbe.copy(alpha = 0.25f) else Color.Transparent,
                            Bewegung.weich(200),
                            label = "Symbol",
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(hinten)
                                .then(if (an) Modifier.border(2.dp, farbe, CircleShape) else Modifier)
                                .clickable(enabled = aktiv) { onWahl(s) }
                                .semantics {
                                    contentDescription = SymbolNamen[s] ?: "Symbol"
                                    selected = an
                                },
                        ) { Bildsymbol(s, groesse = 26.dp, farbe = if (an) farbe else MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FotoKnopf(text: String, symbol: androidx.compose.ui.graphics.vector.ImageVector, aktiv: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = aktiv,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.height(84.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(symbol, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun Karte(onClick: (() -> Unit)? = null, inhalt: @Composable () -> Unit) {
    val modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    val form = MaterialTheme.shapes.extraLarge
    val farbe = MaterialTheme.colorScheme.surfaceContainerLow
    if (onClick != null) {
        Surface(onClick = onClick, shape = form, color = farbe, modifier = modifier) {
            Column(Modifier.padding(20.dp)) { inhalt() }
        }
    } else {
        Surface(shape = form, color = farbe, modifier = modifier) {
            Column(Modifier.padding(20.dp)) { inhalt() }
        }
    }
}

@Composable
private fun Hinweis(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Text(text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Mit wem [person] zusammengelegt werden kann ([Zusammenlegen.darf]): mit jemandem mit Handy nur auf
 * dessen eigenem Handy. Gleicher Name zuerst.
 */
internal fun kandidatenZumZusammenlegen(person: Person, andere: List<Person>, ichId: String?): List<Person> =
    andere.filter { it.id != person.id && !it.id.startsWith("familie-") && Zusammenlegen.darf(person, it, ichId) }
        .sortedByDescending { GeraetVerbinden.gleicherName(it.name, person.name) }
