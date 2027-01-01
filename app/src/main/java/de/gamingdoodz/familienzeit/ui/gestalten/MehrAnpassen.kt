package de.gamingdoodz.familienzeit.ui.gestalten

import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.familie.QrCode
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.scanner.QrErgebnis
import de.gamingdoodz.familienzeit.ui.scanner.rememberQrScanner
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel as SymbolKreis

/** Was man außer Leiste und Kacheln noch anpassen kann, je eine eigene kleine Seite. */
enum class AnpassSeite(val titel: String, symbol: () -> ImageVector) {
    FERTIG("Fertige Ansicht", { Symbole.Vorlage }),
    ANSICHTEN("Ansichten im Kalender", { Symbole.Woche }),
    WEITERGEBEN("Auf ein anderes Handy", { Symbole.Handy }),
    ;

    val symbol: ImageVector by lazy(symbol)

    fun stand(g: Gestaltung): String = when (this) {
        FERTIG -> FertigeAnsicht.wie(g)?.titel ?: "Vier Vorschläge mit Bild"
        ANSICHTEN -> g.ansichten.joinToString(", ") { it.titel }
        WEITERGEBEN -> "Diese Einrichtung als QR-Code"
    }
}

/** Zeilen zu den übrigen Seiten, unter den Kacheln. */
@Composable
internal fun MehrAnpassen(g: Gestaltung, onSeite: (AnpassSeite) -> Unit) {
    // Ohne Rand der Gruppe: die Seite hält schon Abstand
    // Die fertigen Ansichten haben oben einen eigenen Knopf
    (AnpassSeite.entries - AnpassSeite.FERTIG).forEach { s ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .clickable(role = Role.Button) { onSeite(s) }
                .heightIn(min = 60.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            SymbolKreis(s.symbol)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.titel, style = MaterialTheme.typography.titleMedium)
                Text(s.stand(g), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnpassUnterseite(
    seite: AnpassSeite,
    g: Gestaltung,
    lage: Lage,
    onAendern: (Gestaltung) -> Unit,
    onFertigeAnsicht: (FertigeAnsicht) -> Unit,
    grossRuhig: Boolean,
    onGrossRuhig: (Boolean) -> Unit,
    onZurueck: () -> Unit,
) {
    // „Fertige Ansicht“ beginnt mit den zwei Fragen vom ersten Öffnen, danach kommt der passende Vorschlag
    var wer by rememberSaveable { mutableStateOf<Wer?>(null) }
    var was by rememberSaveable { mutableStateOf<Was?>(null) }
    var fragen by rememberSaveable { mutableStateOf(seite == AnpassSeite.FERTIG) }
    val zurueck = { if (seite == AnpassSeite.FERTIG && !fragen) fragen = true else onZurueck() }
    BackHandler(onBack = zurueck)
    val haptik = rememberHaptik()
    val setze: (Gestaltung) -> Unit = { haptik.tippen(); onAendern(it) }
    var gewaehlt by rememberSaveable { mutableStateOf(FertigeAnsicht.wie(g) ?: FertigeAnsicht.KINDER) }
    Scaffold(
        bottomBar = {
            if (seite == AnpassSeite.FERTIG) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationsRand(), contentAlignment = Alignment.Center) {
                    if (fragen) {
                        Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val knopf = Modifier.weight(1f).heightIn(min = 52.dp)
                            FilledTonalButton(onClick = { haptik.tippen(); fragen = false }, modifier = knopf) { KnopfText("Überspringen") }
                            Button(
                                onClick = { haptik.tippen(); gewaehlt = FertigeAnsicht.passend(wer!!, was!!); fragen = false },
                                enabled = wer != null && was != null,
                                modifier = knopf,
                            ) { KnopfText("Weiter") }
                        }
                    } else {
                        Button(
                            onClick = { haptik.fertig(); onFertigeAnsicht(gewaehlt); onZurueck() },
                            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 52.dp),
                        ) { KnopfText("Übernehmen") }
                    }
                }
            }
        },
        topBar = {
            TopAppBar(
                title = { KnopfText(seite.titel, maxLines = 1, textAlign = TextAlign.Start, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = zurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(key(fragen) { rememberScrollState() }).padding(bottom = 24.dp)) {
            when (seite) {
                AnpassSeite.FERTIG -> if (fragen) {
                    Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 560.dp).padding(horizontal = 16.dp)) {
                        ZweiFragen(wer, was, { haptik.tippen(); wer = it }, { haptik.tippen(); was = it })
                    }
                } else {
                    Erklaerung("So sieht es danach aus. Weiter ändern kannst du es jederzeit.")
                    AnsichtWahl(gewaehlt, lage, onWahl = { haptik.tippen(); gewaehlt = it }, grossRuhig, { haptik.tippen(); onGrossRuhig(it) }, Modifier.padding(horizontal = 16.dp))
                }
                AnpassSeite.ANSICHTEN -> AnsichtenTeil(g, setze)
                AnpassSeite.WEITERGEBEN -> WeitergebenTeil(g, setze, onZurueck)
            }
        }
    }
}

@Composable
private fun Erklaerung(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
)

@Composable
private fun AnsichtenTeil(g: Gestaltung, setze: (Gestaltung) -> Unit) {
    Erklaerung("Was oben im Kalender steht und in welcher Reihenfolge.")
    Gruppe {
        val alle = g.ansichten + (Ansicht.entries - g.ansichten.toSet())
        alle.forEach { a ->
            val i = g.ansichten.indexOf(a)
            val an = i >= 0
            fun mit(j: Int) = setze(g.copy(ansichten = g.ansichten.toMutableList().apply { add(j, removeAt(i)) }))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
                SymbolKreis(a.symbol)
                Spacer(Modifier.width(12.dp))
                Text(a.titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { mit(i - 1) }, enabled = i > 0) { Icon(Symbole.Hoch, contentDescription = "${a.titel} nach vorn") }
                IconButton(onClick = { mit(i + 1) }, enabled = an && i < g.ansichten.lastIndex) { Icon(Symbole.Runter, contentDescription = "${a.titel} nach hinten") }
                Switch(
                    checked = an,
                    // Die letzte bleibt, sonst wäre der Kalender leer
                    enabled = !an || g.ansichten.size > 1,
                    onCheckedChange = { setze(g.copy(ansichten = if (it) g.ansichten + a else g.ansichten - a)) },
                    modifier = Modifier.semantics { contentDescription = "${a.titel} zeigen" },
                )
            }
        }
    }
}

/** QR-Code zeigen oder den von einem anderen Handy lesen. Nur die Einrichtung, keine Termine und keine Namen. */
@Composable
private fun ColumnScope.WeitergebenTeil(g: Gestaltung, setze: (Gestaltung) -> Unit, onFertig: () -> Unit) {
    val context = LocalContext.current
    val sage = { t: String -> Toast.makeText(context, t, Toast.LENGTH_LONG).show() }
    val scannen = rememberQrScanner(eintippen = false) { e ->
        when (e) {
            is QrErgebnis.Gelesen -> {
                val neu = Gestaltung.ausCode(e.text)
                if (neu == null) sage("Das ist kein QR-Code aus „$ANPASSEN_TITEL“.")
                else {
                    setze(neu)
                    onFertig()
                    sage("Übernommen. Zum Behalten oben „Speichern“ tippen.")
                }
            }
            QrErgebnis.NichtVerfuegbar -> sage("Scannen geht auf diesem Gerät nicht.")
            QrErgebnis.Abgebrochen -> Unit
        }
    }
    Erklaerung("Zeig diesen Code dem anderen Handy. Dort: $ALLE_FUNKTIONEN_TITEL, $ANPASSEN_TITEL, „${AnpassSeite.WEITERGEBEN.titel}“ und dann „Code scannen“.")
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .padding(16.dp)
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color.White, MaterialTheme.shapes.large)
            .padding(20.dp),
    ) {
        QrCode(g.code(), Modifier.fillMaxSize().semantics { contentDescription = "QR-Code mit deiner Einrichtung" })
    }
    Erklaerung("Im Code steht nur, wie die App aufgeteilt ist. Termine und Namen sind nicht dabei.")
    FilledTonalButton(onClick = scannen, modifier = Modifier.align(Alignment.CenterHorizontally).padding(8.dp).heightIn(min = 52.dp)) {
        Icon(Symbole.Kamera, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        KnopfText("Code scannen", style = MaterialTheme.typography.titleMedium)
    }
}
