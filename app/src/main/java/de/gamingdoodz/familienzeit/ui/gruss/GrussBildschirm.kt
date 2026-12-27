package de.gamingdoodz.familienzeit.ui.gruss

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import de.gamingdoodz.familienzeit.ui.personen.bildLaden
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalFontFamilyResolver
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Grußkarte für einen Anlass: Design antippen, Text steht schon da (änderbar), dann „Gruß senden“:
 * die Karte geht bewegt (GIF) oder als Bild über das Android-Teilen-Menü raus (WhatsApp, Signal, Mail …).
 * Auf Wunsch mit eigenem Foto. Alles auf dem Handy, ohne Netz, auch das Foto bleibt hier.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrussBildschirm(
    auftrag: GrussAuftrag,
    von: String,
    onZurueck: () -> Unit,
    /** Schon gewähltes Foto (für die Bilder in den Tests). */
    startFoto: ImageBitmap? = null,
) {
    val context = LocalContext.current
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val messer = rememberTextMeasurer(cacheSize = 24)
    val schriften = LocalFontFamilyResolver.current
    val anlass = auftrag.anlass
    var gewaehlt by rememberSaveable { mutableStateOf(if (startFoto != null) Design.FOTO else anlass.designs.first()) }
    var fotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var foto by remember { mutableStateOf(startFoto) }
    var lage by rememberSaveable { mutableFloatStateOf(0.5f) }
    var fotoFehler by remember { mutableStateOf(false) }
    // Ohne Foto (z. B. seit dem Wählen gelöscht) gibt es auch die Fotokarten nicht
    val design = if (gewaehlt.mitFoto && foto == null) anlass.designs.first() else gewaehlt
    var name by rememberSaveable { mutableStateOf(auftrag.name) }
    var textNr by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf(anlass.texte[0]) }
    var absender by rememberSaveable { mutableStateOf(von) }
    var alterZeigen by rememberSaveable { mutableStateOf(auftrag.alter != null) }
    var bewegt by rememberSaveable { mutableStateOf(true) }
    var sendet by remember { mutableStateOf(false) }
    var fertig by remember { mutableFloatStateOf(0f) }
    var fehler by remember { mutableStateOf(false) }
    val karte = Karte(design, name.trim(), text.trim(), absender.trim(), auftrag.alter?.takeIf { alterZeigen }, anlass, foto?.let { Kartenfoto(it, lage) })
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
                title = { Text(if (auftrag.name.isBlank()) anlass.titel else "Gruß an ${auftrag.name}", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            // Senden steht immer sichtbar unten, nichts verdeckt die Karte
            Surface(color = MaterialTheme.colorScheme.surface) {
                Button(
                    onClick = {
                        haptik.fertig()
                        sendet = true
                        fertig = 0f
                        fehler = false
                        scope.launch {
                            try {
                                grusskarteTeilen(context, karte, schriften, bewegt) { fertig = it }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                fehler = true
                            } finally {
                                sendet = false
                            }
                        }
                    },
                    enabled = !sendet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .heightIn(min = 56.dp),
                ) {
                    if (sendet) CircularProgressIndicator(
                        progress = { if (bewegt) fertig else 0.5f },
                        strokeWidth = 3.dp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    ) else Icon(Symbole.Teilen, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    KnopfText(if (sendet) "Karte entsteht …" else "Gruß senden", style = MaterialTheme.typography.titleMedium)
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
                // Die Karte groß, genau so, wie sie verschickt wird
                val form = RoundedCornerShape(20.dp)
                Box(
                    Modifier
                        // Handy quer: nur so groß, dass die ganze Karte über dem Knopf zu sehen ist
                        .widthIn(max = if (niedrig()) ((LocalConfiguration.current.screenHeightDp - 180) * 0.8f).dp.coerceAtLeast(140.dp) else 360.dp)
                        .fillMaxWidth(0.92f)
                        .aspectRatio(Grusskarte.BREITE / Grusskarte.HOEHE.toFloat())
                        .weicherSchatten(form, 10.dp)
                        .clip(form)
                        .semantics { contentDescription = "Vorschau der Karte: ${karte.ueberschrift.replace("\n", " ")}. ${karte.name} ${karte.text}" },
                ) {
                    Canvas(Modifier.fillMaxSize()) { grusskarteZeichnen(karte, messer, zeit.floatValue) }
                }

                // Designs: alle auf einen Blick, kein Wischen nötig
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
                    Text("Design", style = MaterialTheme.typography.titleSmall)
                    val designs = (if (foto != null) listOf(Design.FOTO, Design.FOTO_GROSS) else emptyList()) + anlass.designs
                    designs.chunked(DESIGNS_JE_REIHE).forEach { reihe ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            reihe.forEach { d ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    DesignKnopf(d, karte.copy(design = d), gewaehlt = d == design, messer = messer) {
                                        haptik.tippen()
                                        gewaehlt = d
                                    }
                                }
                            }
                            // Letzte Reihe: Karten bleiben so breit wie darüber
                            repeat(DESIGNS_JE_REIHE - reihe.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().schalterZeile(bewegt) { bewegt = it }) {
                    Column(Modifier.weight(1f)) {
                        Text("Bewegt verschicken", style = MaterialTheme.typography.bodyLarge)
                        Text(if (bewegt) "Als GIF" else "Als Bild", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = bewegt, onCheckedChange = null)
                }
                if (fehler) Text("Das hat nicht geklappt. Versuch es noch einmal.", color = MaterialTheme.colorScheme.error)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Für (freiwillig)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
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
                            textNr = (textNr + 1) % anlass.texte.size
                            text = anlass.texte[textNr]
                        }) { Icon(Symbole.Wuerfel, contentDescription = "Anderer Text") }
                    },
                    supportingText = { Text("Würfel antippen für einen anderen Text") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = absender,
                    onValueChange = { absender = it.take(40) },
                    label = { Text("Von") },
                    placeholder = { Text("Zum Beispiel Oma und Opa") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                auftrag.alter?.let { alter ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().schalterZeile(alterZeigen) { alterZeigen = it }) {
                        Column(Modifier.weight(1f)) {
                            Text("Alter auf der Karte", style = MaterialTheme.typography.bodyLarge)
                            Text("Wird heute $alter", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = alterZeigen, onCheckedChange = null)
                    }
                }
            })
        }
    }
}

private const val DESIGNS_JE_REIHE = 5

/** Wo die Bewegung der Karte gerade steht (0 bis 1). Sind die Animationen aus, bleibt sie auf dem Standbild. */
@Composable
private fun kartenZeit(laeuft: Boolean): MutableFloatState {
    val zeit = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(laeuft) {
        if (!laeuft || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            zeit.floatValue = 0f
            return@LaunchedEffect
        }
        var start = -1L
        while (true) withInfiniteAnimationFrameMillis { ms ->
            if (start < 0) start = ms
            // 25 Bilder pro Sekunde sehen weich aus und schonen den Akku
            zeit.floatValue = (ms - start) / 40L * 40L % Grusskarte.DAUER / Grusskarte.DAUER.toFloat()
        }
    }
    return zeit
}

/** Kleine Karte zum Antippen, zeigt das Design mit dem echten Namen. */
@Composable
private fun DesignKnopf(d: Design, karte: Karte, gewaehlt: Boolean, messer: TextMeasurer, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val groesse by animateFloatAsState(if (gewaehlt) 1f else 0.94f, label = "Design")
    val form = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = form,
        border = if (gewaehlt) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (istDunkel()) 0.6f else 1f)),
        modifier = modifier
            .widthIn(max = 72.dp)
            .aspectRatio(0.8f)
            .scale(groesse)
            .semantics {
                role = Role.RadioButton
                selected = gewaehlt
                contentDescription = "Design ${d.titel}"
            },
    ) {
        Canvas(Modifier.fillMaxSize()) { grusskarteZeichnen(karte, messer) }
    }
}
