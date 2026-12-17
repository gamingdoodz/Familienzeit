package de.gamingdoodz.familienzeit.ui.gruss

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as BildCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Grußkarte zum Geburtstag: Design antippen, Name und Text stehen schon da (änderbar),
 * dann „Gruß senden“: die Karte geht als Bild über das Android-Teilen-Menü raus (WhatsApp, Signal, Mail …).
 * Alles auf dem Handy, ohne Netz.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GrussBildschirm(auftrag: GrussAuftrag, von: String, onZurueck: () -> Unit) {
    val context = LocalContext.current
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val messer = rememberTextMeasurer(cacheSize = 24)
    var design by rememberSaveable { mutableStateOf(Design.BALLONS) }
    var name by rememberSaveable { mutableStateOf(auftrag.name) }
    var textNr by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf(Grusskarte.texte[0]) }
    var absender by rememberSaveable { mutableStateOf(von) }
    var alterZeigen by rememberSaveable { mutableStateOf(auftrag.alter != null) }
    var sendet by rememberSaveable { mutableStateOf(false) }
    val karte = Karte(design, name.trim(), text.trim(), absender.trim(), auftrag.alter?.takeIf { alterZeigen })
    BackHandler(onBack = onZurueck)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gruß an ${auftrag.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        scope.launch {
                            runCatching { grusskarteTeilen(context, karte, messer) }
                            sendet = false
                        }
                    },
                    enabled = !sendet && name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .heightIn(min = 56.dp),
                ) {
                    Icon(Symbole.Teilen, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Gruß senden", style = MaterialTheme.typography.titleMedium)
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Die Karte groß, genau so, wie sie verschickt wird
            val form = RoundedCornerShape(20.dp)
            Box(
                Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(0.92f)
                    .aspectRatio(Grusskarte.BREITE / Grusskarte.HOEHE.toFloat())
                    .weicherSchatten(form, 10.dp)
                    .clip(form)
                    .semantics { contentDescription = "Vorschau der Karte: ${karte.ueberschrift}, ${karte.name}. ${karte.text}" },
            ) {
                Canvas(Modifier.fillMaxSize()) { grusskarteZeichnen(karte, messer) }
            }

            // Designs: alle auf einen Blick, kein Wischen nötig
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Design", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Design.entries.forEach { d ->
                        DesignKnopf(d, karte.copy(design = d), gewaehlt = d == design, messer = messer) {
                            haptik.tippen()
                            design = d
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text("Für") },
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
                        textNr = (textNr + 1) % Grusskarte.texte.size
                        text = Grusskarte.texte[textNr]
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Alter auf der Karte", style = MaterialTheme.typography.bodyLarge)
                        Text("Wird heute $alter", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = alterZeigen, onCheckedChange = haptik.schalterMit { alterZeigen = it })
                }
            }
        }
    }
}

/** Kleine Karte zum Antippen, zeigt das Design mit dem echten Namen. */
@Composable
private fun DesignKnopf(d: Design, karte: Karte, gewaehlt: Boolean, messer: TextMeasurer, onClick: () -> Unit) {
    val groesse by animateFloatAsState(if (gewaehlt) 1f else 0.94f, label = "Design")
    val form = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = form,
        border = if (gewaehlt) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (istDunkel()) 0.6f else 1f)),
        modifier = Modifier
            .size(width = 52.dp, height = 65.dp)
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

/** Karte als Bild (1080 x 1350) zeichnen und über das Android-Teilen-Menü schicken. */
suspend fun grusskarteTeilen(context: Context, karte: Karte, messer: TextMeasurer) {
    val bild = grusskarteBild(karte, messer)
    val uri = withContext(Dispatchers.IO) {
        val ordner = File(context.cacheDir, "teilen").apply { mkdirs() }
        ordner.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
        val datei = File(ordner, Dateien.dateiname("Geburtstagsgruss ${karte.name}") + ".png")
        datei.outputStream().use { bild.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, context.packageName + ".dateien", datei)
    }
    val senden = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("Grußkarte", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    // FamilienZeit selbst nicht anbieten (es nimmt geteilte Bilder für „Termine vom Foto“ an)
    context.startActivity(
        Intent.createChooser(senden, "Gruß an ${karte.name} senden")
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java))),
    )
}

/** Die Karte in voller Größe als Bild. */
fun grusskarteBild(karte: Karte, messer: TextMeasurer): ImageBitmap {
    val bild = ImageBitmap(Grusskarte.BREITE, Grusskarte.HOEHE)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, BildCanvas(bild), Size(Grusskarte.BREITE.toFloat(), Grusskarte.HOEHE.toFloat())) {
        grusskarteZeichnen(karte, messer)
    }
    return bild
}
