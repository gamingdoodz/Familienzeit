package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Ein freier Baustein der App oder eine Datenquelle mit Lizenz.
 * [datei] liegt in assets/lizenzen und wird beim Antippen ganz angezeigt (Pflicht bei Apache, MIT, OFL, BSD).
 * Neue Bibliothek, Schrift, Symbolsammlung oder Datenquelle: hier eintragen und den Lizenztext nach assets/lizenzen
 * legen. Die Lizenz-Wache (.github/workflows/lizenzwache.yml, werkzeuge/lizenzwache.json) beobachtet die Quellen.
 */
internal data class Baustein(val name: String, val wofuer: String, val lizenz: String, val datei: String)

internal val BAUSTEINE: List<Pair<String, List<Baustein>>> = listOf(
    "In der App" to listOf(
        Baustein("Android Jetpack und Compose", "Oberfläche, Widgets, Hintergrund, Kamera · Google LLC", "Apache 2.0", "Apache-2.0.txt"),
        Baustein("Kotlin", "Programmiersprache · JetBrains s.r.o.", "Apache 2.0", "Apache-2.0.txt"),
        Baustein("ZXing", "QR-Codes für Einladungen · ZXing-Autoren", "Apache 2.0", "Apache-2.0.txt"),
        Baustein("Vosk und deutsches Sprachmodell", "Spracheingabe ohne Google · Alpha Cephei Inc., mit Kaldi und OpenFst", "Apache 2.0", "vosk-Apache-2.0.txt"),
        Baustein("OpenBLAS", "Rechenteil der Spracheingabe · OpenBLAS-Projekt", "BSD 3-Clause", "OpenBLAS-BSD-3.txt"),
        Baustein("JNA", "Verbindung zur Spracheingabe · JNA-Autoren", "Apache 2.0", "Apache-2.0.txt"),
        Baustein("PaddleOCR", "Termine vom Foto: Texterkennung auf dem Handy · PaddlePaddle-Autoren", "Apache 2.0", "paddleocr-Apache-2.0.txt"),
        Baustein("ONNX Runtime", "Rechenteil der Texterkennung · Microsoft", "MIT", "onnxruntime-MIT.txt"),
        Baustein("Phosphor Icons", "Symbole · Phosphor Icons", "MIT", "phosphor-MIT.txt"),
        Baustein("Nunito", "Schrift · Nunito-Autoren", "SIL OFL 1.1", "nunito-OFL.txt"),
        Baustein("Fredoka", "Schrift im Design Bunt · Fredoka-Autoren", "SIL OFL 1.1", "fredoka-OFL.txt"),
        Baustein("Inter", "Schrift im Design Klar · Inter-Autoren", "SIL OFL 1.1", "inter-OFL.txt"),
        Baustein("Pacifico", "Schrift auf den Grußkarten · Pacifico-Autoren", "SIL OFL 1.1", "pacifico-OFL.txt"),
    ),
    "Daten" to listOf(
        Baustein("Schulferien", "OpenHolidays API (openholidaysapi.org)", "ODbL 1.0", "ODbL-Hinweis.txt"),
        Baustein("Orte und Ortsteile", "© OpenStreetMap-Mitwirkende, über OpenPLZ API", "ODbL 1.0", "ODbL-Hinweis.txt"),
        Baustein("Rezeptvorschläge", "Wikibooks-Kochbuch · Wikibooks-Mitwirkende, Zutaten vereinfacht", "CC BY-SA 4.0", "Wikibooks-CC-BY-SA.txt"),
        Baustein("Abfallbetriebe", "Waste Collection Schedule · Steffen Zimmermann", "MIT", "waste-collection-schedule-MIT.txt"),
    ),
)

/** Unterseite „Lizenzen und Quellen“: alle freien Bausteine, Antippen zeigt den ganzen Lizenztext. */
@Composable
internal fun LizenzenSeite(gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit, ueberschrift: @Composable (String) -> Unit) {
    var offen by rememberSaveable { mutableStateOf<String?>(null) }
    gruppe {
        Text(
            "FamilienZeit ist kostenlos und nutzt diese freien Bausteine und Daten. Danke an alle, die sie teilen! Tippe auf einen Eintrag für den ganzen Lizenztext.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
    BAUSTEINE.forEach { (titel, liste) ->
        gruppe {
            ueberschrift(titel)
            liste.forEach { b ->
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(b.name) },
                    supportingContent = { Text("${b.wofuer}\nLizenz: ${b.lizenz}") },
                    modifier = Modifier.heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = "Lizenztext zeigen") { offen = b.name },
                )
            }
        }
    }
    val baustein = BAUSTEINE.flatMap { it.second }.firstOrNull { it.name == offen } ?: return
    val context = LocalContext.current
    val text = remember(baustein.datei) {
        runCatching { context.assets.open("lizenzen/${baustein.datei}").bufferedReader().use { it.readText() } }
            .getOrDefault("Lizenz: ${baustein.lizenz}")
    }
    AlertDialog(
        onDismissRequest = { offen = null },
        title = { Text(baustein.name) },
        text = {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = { offen = null }) { KnopfText("Schließen") } },
    )
}
