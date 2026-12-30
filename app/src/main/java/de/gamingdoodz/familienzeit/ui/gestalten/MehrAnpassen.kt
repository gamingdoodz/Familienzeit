package de.gamingdoodz.familienzeit.ui.gestalten

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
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
    VORLAGEN("Fertige Vorlagen", { Symbole.Vorlage }),
    ANSICHTEN("Ansichten im Kalender", { Symbole.Woche }),
    FELDER("Zeilen im Termin", { Symbole.Liste }),
    PLUS("Lange aufs Plus drücken", { Symbole.PlusKreis }),
    WEITERGEBEN("Auf ein anderes Handy", { Symbole.Handy }),
    ;

    val symbol: ImageVector by lazy(symbol)

    fun stand(g: Gestaltung): String = when (this) {
        VORLAGEN -> "Einfach, mit Kindern oder alles"
        ANSICHTEN -> g.ansichten.joinToString(", ") { it.titel }
        FELDER -> if (g.felderAus.isEmpty()) "Alle sichtbar" else "${g.felderAus.size} ausgeblendet"
        PLUS -> g.plusLang.titel
        WEITERGEBEN -> "Diese Einrichtung als QR-Code"
    }
}

/** Zeilen zu den übrigen Seiten, unter den Kacheln. */
@Composable
internal fun MehrAnpassen(g: Gestaltung, lage: Lage, onSeite: (AnpassSeite) -> Unit) {
    // Ohne Rand der Gruppe: die Seite hält schon Abstand
    AnpassSeite.entries.filter { lage.schreiben || (it != AnpassSeite.FELDER && it != AnpassSeite.PLUS) }.forEach { s ->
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
internal fun AnpassUnterseite(seite: AnpassSeite, g: Gestaltung, onAendern: (Gestaltung) -> Unit, onZurueck: () -> Unit) {
    BackHandler(onBack = onZurueck)
    val haptik = rememberHaptik()
    val setze: (Gestaltung) -> Unit = { haptik.tippen(); onAendern(it) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { KnopfText(seite.titel, maxLines = 1, textAlign = TextAlign.Start, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            when (seite) {
                AnpassSeite.VORLAGEN -> VorlagenTeil(g, setze, onZurueck)
                AnpassSeite.ANSICHTEN -> AnsichtenTeil(g, setze)
                AnpassSeite.FELDER -> FelderTeil(g, setze)
                AnpassSeite.PLUS -> PlusTeil(g, setze)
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
private fun ColumnScope.VorlagenTeil(g: Gestaltung, setze: (Gestaltung) -> Unit, onFertig: () -> Unit) {
    Erklaerung("Ein Tipp richtet alles ein. Danach kannst du weiter ändern oder es rückgängig machen.")
    FertigeVorlage.entries.forEach { v ->
        Gruppe {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    // Eigene Startseite und Plus bleiben, eine Vorlage ordnet nur, was man sieht
                    .clickable(role = Role.Button) { setze(v.gestaltung.copy(plusLang = g.plusLang)); onFertig() }
                    .padding(16.dp),
            ) {
                SymbolKreis(v.symbol)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(v.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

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

@Composable
private fun FelderTeil(g: Gestaltung, setze: (Gestaltung) -> Unit) {
    Erklaerung("Was du nie brauchst, blendest du hier aus. Im Termin holst du es mit „Mehr anzeigen“ jederzeit dazu.")
    Gruppe {
        TerminFeld.entries.forEach { f ->
            val an = f !in g.felderAus
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(an, role = Role.Switch) { setze(g.copy(felderAus = if (it) g.felderAus - f else g.felderAus + f)) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                SymbolKreis(f.symbol)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.titel, style = MaterialTheme.typography.titleMedium)
                    Text(f.wozu, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                Switch(checked = an, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun PlusTeil(g: Gestaltung, setze: (Gestaltung) -> Unit) {
    Erklaerung("Antippen trägt immer etwas ein, passend zur Seite. Was soll passieren, wenn du lange drückst?")
    Gruppe {
        PlusLang.entries.filter { it.bereich == null || it.bereich !in g.versteckt }.forEach { p ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(g.plusLang == p, role = Role.RadioButton) { setze(g.copy(plusLang = p)) }
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                SymbolKreis(p.symbol)
                Spacer(Modifier.width(12.dp))
                Text(p.titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                RadioButton(selected = g.plusLang == p, onClick = null)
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
                    sage("Übernommen. Alles sieht jetzt aus wie auf dem anderen Handy.")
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

/** Was am Anfang gefragt wird. Müll ist keine Funktion der Leiste, sondern führt zum Einrichten. */
internal val ANFANGSFRAGE = listOf(Kachel.EINKAUF, Kachel.AUFGABEN, Kachel.ESSEN, Kachel.GEBURTSTAGE, Kachel.INFOS, Kachel.KARTEN)

/**
 * Einmal beim ersten Öffnen: „Wofür nutzt du die App?“. [onFertig] bekommt das Gewählte (leer = nichts ändern).
 * Überspringen geht immer, und alles lässt sich später ändern.
 */
@Composable
fun AnfangsAuswahl(gewaehlt: Set<Kachel>, onAendern: (Set<Kachel>) -> Unit, onFertig: (Set<Kachel>) -> Unit) {
    val haptik = rememberHaptik()
    BackHandler { onFertig(emptySet()) }
    Scaffold(
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationsRand(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(onClick = { onFertig(emptySet()) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { KnopfText("Überspringen") }
                Button(onClick = { onFertig(gewaehlt) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { KnopfText("Weiter") }
            }
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp)) {
            Text(
                "Wofür nutzt du die App?",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            )
            Text(
                "Der Kalender ist immer dabei. Was du nicht antippst, blenden wir aus. Ändern kannst du das jederzeit.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 16.dp),
            )
            Kachelgitter(ANFANGSFRAGE + Kachel.MUELL) { k, m ->
                val an = k in gewaehlt
                WahlKachel(k, an, m) { haptik.tippen(); onAendern(if (an) gewaehlt - k else gewaehlt + k) }
            }
        }
    }
}
