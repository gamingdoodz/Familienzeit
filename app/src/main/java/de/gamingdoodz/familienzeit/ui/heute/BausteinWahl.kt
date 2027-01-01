package de.gamingdoodz.familienzeit.ui.heute

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.Kachelgitter
import de.gamingdoodz.familienzeit.ui.gestalten.WahlKachel
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UEBERSCHRIFT_LAENGE = 40
private const val TEXT_LAENGE = 300
private const val KNOEPFE_HOECHSTENS = 8

/** Alle Bausteine zum Dazunehmen, jeder gleich so, wie er mit den eigenen Daten aussieht. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BausteinDazu(d: HeuteDaten, lage: Lage, versteckt: Set<Kachel>, seite: Startseite, onZurueck: () -> Unit, onDazu: (Bausteinart) -> Unit) {
    val da = seite.bausteine.map { it.art }.toSet()
    // Was schon auf der Seite steht, kommt nach hinten; Eigenes geht beliebig oft
    val arten = Bausteinart.entries.filter { it.geht(lage, versteckt) }.sortedBy { it in da && !it.eigener && it != Bausteinart.KNOEPFE }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { KnopfText("Baustein dazu", maxLines = 1, textAlign = TextAlign.Start, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        LazyColumn(Modifier.padding(innen).fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            items(arten, key = { it.name }) { art ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(art.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (art in da && !art.eigener && art != Bausteinart.KNOEPFE) "Steht schon auf der Seite" else art.wozu,
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = { onDazu(art) }, modifier = Modifier.semantics { contentDescription = "${art.titel} hinzufügen" }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                            Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            KnopfText("Dazu")
                        }
                    }
                    val b = Baustein(
                        0, art, breit = true,
                        text = when (art) { Bausteinart.UEBERSCHRIFT -> "Für zu Hause"; Bausteinart.TEXT -> "Alles wird gut."; else -> "" },
                        kacheln = Startseite.KNOEPFE.filter { it.geht(lage) && it !in versteckt },
                    )
                    BausteinKarte(b, d, ziele = null, abgehakt = emptySet(), onAbhaken = {}, halb = false, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Einstellungen eines Bausteins. Jede Änderung ist sofort auf der Seite dahinter zu sehen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BausteinBlatt(b: Baustein, d: HeuteDaten, lage: Lage, versteckt: Set<Kachel>, onAendern: (Baustein) -> Unit, onWeg: () -> Unit) {
    val haptik = rememberHaptik()
    ModalBottomSheet(onDismissRequest = onWeg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(b.art.titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            when (b.art) {
                Bausteinart.UEBERSCHRIFT, Bausteinart.TEXT -> {
                    // Eigener Stand, damit beim schnellen Tippen kein Buchstabe verloren geht
                    var text by rememberSaveable(b.nr) { mutableStateOf(b.text) }
                    val kurz = b.art == Bausteinart.UEBERSCHRIFT
                    OutlinedTextField(
                        value = text,
                        onValueChange = { neu -> text = neu.take(if (kurz) UEBERSCHRIFT_LAENGE else TEXT_LAENGE); onAendern(b.copy(text = text)) },
                        placeholder = { Text(if (kurz) "Zum Beispiel „Für zu Hause“" else "Was soll hier stehen?") },
                        singleLine = kurz,
                        minLines = if (kurz) 1 else 3,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Text des Bausteins" },
                    )
                }
                Bausteinart.BILD -> BildWahl(b, onAendern)
                Bausteinart.KNOEPFE -> {
                    Text("Welche Funktionen möchtest du hier haben?", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Kachelgitter(Kachel.waehlbar.filter { it != Kachel.HEUTE && it.geht(lage) && it !in versteckt }) { k, m ->
                        val an = k in b.kacheln
                        WahlKachel(k, an, m) {
                            haptik.tippen()
                            if (an) onAendern(b.copy(kacheln = b.kacheln - k)) else if (b.kacheln.size < KNOEPFE_HOECHSTENS) onAendern(b.copy(kacheln = b.kacheln + k))
                        }
                    }
                }
                else -> Unit
            }
            if (b.art.halbMoeglich) {
                Frage("Breite")
                Umschalter(listOf(false, true), b.breit, { if (it) "Ganz" else "Halb" }, { haptik.tippen(); onAendern(b.copy(breit = it)) })
            }
            if (b.art.groessen) {
                Frage(if (b.art == Bausteinart.UEBERSCHRIFT || b.art == Bausteinart.TEXT) "Schrift" else "Größe")
                Umschalter(Groesse.entries, b.groesse, { it.titel }, { haptik.tippen(); onAendern(b.copy(groesse = it)) })
                if (!b.art.eigener) {
                    Text(
                        if (b.groesse.zeilen == 1) "Zeigt den nächsten Eintrag." else "Zeigt bis zu ${b.groesse.zeilen} Einträge.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (b.art.mitIch && d.ich != null) {
                Frage("Für wen?")
                Umschalter(listOf(false, true), b.nurIch, { if (it) "Nur für mich" else "Für alle" }, { haptik.tippen(); onAendern(b.copy(nurIch = it)) })
            }
            if (b.art.mitMorgen) {
                Frage("Welche Tage?")
                Umschalter(listOf(false, true), b.morgen, { if (it) "Auch morgen" else "Nur heute" }, { haptik.tippen(); onAendern(b.copy(morgen = it)) })
            }
            Button(onClick = onWeg, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp)) { KnopfText("Fertig") }
        }
    }
}

@Composable
private fun Frage(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun BildWahl(b: Baustein, onAendern: (Baustein) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var laedt by remember { mutableStateOf(false) }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        laedt = true
        scope.launch {
            val name = withContext(Dispatchers.IO) { Startbilder.speichern(context, uri) }
            laedt = false
            if (name == null) Toast.makeText(context, "Das Bild ließ sich nicht öffnen.", Toast.LENGTH_LONG).show()
            else onAendern(b.copy(text = name))
        }
    }
    Text("Das Foto bleibt auf diesem Handy. Niemand sonst sieht es.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (b.text.isNotBlank()) BausteinKarte(b, HeuteDaten(de.gamingdoodz.familienzeit.daten.Kalenderdaten.LEER), null, emptySet(), {}, halb = false, modifier = Modifier.fillMaxWidth())
    FilledTonalButton(
        onClick = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        enabled = !laedt,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Icon(Symbole.Galerie, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        KnopfText(if (b.text.isBlank()) "Foto wählen" else "Anderes Foto wählen", style = MaterialTheme.typography.titleMedium)
    }
}
