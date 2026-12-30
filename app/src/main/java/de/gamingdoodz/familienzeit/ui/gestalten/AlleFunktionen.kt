package de.gamingdoodz.familienzeit.ui.gestalten

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.hilfe.HILFE_TITEL
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.listen.ListenKopf
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

private const val ZULETZT = 4

/**
 * „Alle Funktionen“ (drei Striche oben rechts): alles, was nicht unten in der Leiste steht, als Kacheln in Gruppen.
 * Oben, was man zuletzt benutzt hat, unten Anpassen und Hilfe.
 */
@Composable
fun AlleFunktionenBildschirm(
    gestaltung: Gestaltung,
    lage: Lage,
    benutzt: Map<Kachel, Long>,
    onKachel: (Kachel) -> Unit,
    onAnpassen: () -> Unit,
    onHilfe: () -> Unit,
    /** Lange nicht Benutztes, einmal zum Ausblenden angeboten (leer = nichts). */
    aufraeumen: List<Kachel> = emptyList(),
    /** Antwort darauf: true = ausblenden. */
    onAufraeumen: (Boolean) -> Unit = {},
) {
    val haptik = rememberHaptik()
    val tippe: (Kachel) -> Unit = { haptik.tippen(); onKachel(it) }
    val quer = niedrig()
    val fuss = @Composable {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fussknopf(Symbole.Stift, ANPASSEN_TITEL, Modifier.weight(1f)) { haptik.tippen(); onAnpassen() }
            Fussknopf(Symbole.Frage, HILFE_TITEL, Modifier.weight(1f)) { haptik.tippen(); onHilfe() }
        }
    }
    Scaffold(
        // Anpassen und Hilfe bleiben beim Scrollen stehen; quer ist dafür zu wenig Höhe, da stehen sie am Ende
        bottomBar = { if (!quer) Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { fuss() } },
        contentWindowInsets = WindowInsets(0),
        containerColor = de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund(),
        topBar = { Column(Modifier.statusBarsPadding()) { ListenKopf("Was möchtest du tun?", ALLE_FUNKTIONEN_TITEL, onZurueck = null) } },
    ) { innen ->
        Column(
            Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        ) {
            val gruppen = KachelGruppe.entries.map { it to gestaltung.kacheln(it, lage) }.filter { it.second.isNotEmpty() }
            val da = gruppen.flatMap { it.second }.toSet()
            val zuletzt = benutzt.entries.filter { it.key in da }.sortedByDescending { it.value }.take(ZULETZT).map { it.key }
            if (aufraeumen.isNotEmpty()) AufraeumKarte(aufraeumen, { haptik.fertig(); onAufraeumen(true) }, { haptik.tippen(); onAufraeumen(false) })
            if (zuletzt.isNotEmpty()) {
                GruppenTitel("Zuletzt benutzt")
                Row(Modifier.fillMaxWidth()) {
                    zuletzt.forEach { k -> ZuletztKnopf(k, Modifier.weight(1f)) { tippe(k) } }
                    repeat(ZULETZT - zuletzt.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (gruppen.isEmpty()) {
                Text(
                    "Alles, was du brauchst, steht unten in der Leiste. Was ausgeblendet ist, holst du mit „$ANPASSEN_TITEL“ zurück.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp),
                )
            }
            gruppen.forEach { (gruppe, kacheln) ->
                GruppenTitel(gruppe.titel)
                Kachelgitter(kacheln) { k, m -> FunktionsKachel(k, m) { tippe(k) } }
            }
            if (quer) {
                Spacer(Modifier.height(20.dp))
                fuss()
            }
        }
    }
}

@Composable
private fun Fussknopf(symbol: ImageVector, titel: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Icon(symbol, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        BegrenzteSchrift(1.4f) { KnopfText(titel, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
internal fun GruppenTitel(titel: String) {
    Text(
        titel,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** Kacheln nebeneinander, so viele wie gut hineinpassen (bei großer Schrift weniger), alle einer Reihe gleich hoch. */
@Composable
internal fun Kachelgitter(kacheln: List<Kachel>, kachel: @Composable (Kachel, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spalten = (maxWidth / (125.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f))).toInt().coerceIn(2, 6)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            kacheln.chunked(spalten).forEach { reihe ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    reihe.forEach { kachel(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(spalten - reihe.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Kachel mit Symbol im Kreis und Namen darunter. [mehr] für Rand und Zustand beim Anpassen. */
@Composable
internal fun FunktionsKachel(
    k: Kachel,
    modifier: Modifier = Modifier,
    mehr: Modifier = Modifier,
    /** false, solange die Kachel gezogen wird. */
    antippbar: Boolean = true,
    onClick: () -> Unit,
) {
    val form = MaterialTheme.shapes.large
    val schema = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .weicherSchatten(form, 3.dp)
            .clip(form)
            .background(kartenFarbe())
            .then(mehr)
            .clickable(enabled = antippbar, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = k.titel }
            .heightIn(min = 96.dp)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(42.dp).background(schema.primaryContainer.copy(alpha = 0.8f), CircleShape),
        ) { Icon(k.symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(8.dp))
        BegrenzteSchrift(1.5f) {
            // Mehrere Wörter dürfen umbrechen, ein einzelnes langes Wort wird stattdessen etwas kleiner
            val stil = MaterialTheme.typography.labelLarge
            if (' ' in k.titel) {
                Text(k.titel, style = stil, color = schema.onSurface, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics {})
            } else {
                KnopfText(k.titel, style = stil, color = schema.onSurface, modifier = Modifier.clearAndSetSemantics {})
            }
        }
        k.unter?.let {
            BegrenzteSchrift(1.2f) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = schema.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
private fun ZuletztKnopf(k: Kachel, modifier: Modifier, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "${k.titel}, zuletzt benutzt"
                onClick { onClick(); true }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp).background(schema.secondaryContainer, CircleShape),
        ) { Icon(k.symbol, contentDescription = null, tint = schema.onSecondaryContainer, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(6.dp))
        BegrenzteSchrift(1.2f) {
            KnopfText(k.kurz, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** Kachel zum Ankreuzen: gewählt ist sie farbig und hat einen Haken. */
@Composable
internal fun WahlKachel(k: Kachel, an: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    Box(
        modifier
            .weicherSchatten(form, 3.dp)
            .clip(form)
            .background(if (an) schema.primaryContainer else kartenFarbe())
            .toggleable(an, role = Role.Checkbox) { onClick() }
            .padding(horizontal = 8.dp, vertical = 14.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(k.symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(8.dp))
            BegrenzteSchrift(1.5f) { KnopfText(k.titel, style = MaterialTheme.typography.labelLarge) }
        }
        if (an) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.align(Alignment.TopEnd).size(24.dp).background(schema.primary, CircleShape)) {
                Icon(Symbole.Haken, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun Modifier.navigationsRand(): Modifier = navigationBarsPadding()

/** Was seit Wochen niemand auf diesem Handy geöffnet hat: einmal fragen, ob es weg kann. */
@Composable
private fun AufraeumKarte(kacheln: List<Kachel>, onAusblenden: () -> Unit, onBehalten: () -> Unit) {
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Text("Aufräumen?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Das hast du seit Wochen nicht geöffnet: " + kacheln.joinToString(", ") { it.titel } + ". Ausgeblendetes holst du unter „$ANPASSEN_TITEL“ zurück.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onAusblenden, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp)) { KnopfText("Ausblenden") }
            FilledTonalButton(onClick = onBehalten, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp)) { KnopfText("Behalten") }
        }
    }
}
