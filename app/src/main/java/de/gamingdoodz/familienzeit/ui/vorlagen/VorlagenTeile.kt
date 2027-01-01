package de.gamingdoodz.familienzeit.ui.vorlagen

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorlage
import de.gamingdoodz.familienzeit.daten.Vorlagen
import de.gamingdoodz.familienzeit.ui.kalender.farbeVon
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung

/** Länge als kurzer Text: „30 Min.“, „1 Std.“, „1½ Std.“, „2 Std. 15 Min.“. */
fun laengeText(min: Int): String = when {
    min < 60 -> "$min Min."
    min % 60 == 0 -> "${min / 60} Std."
    min % 60 == 30 -> "${min / 60}½ Std."
    else -> "${min / 60} Std. ${min % 60} Min."
}

/** Kurze Beschreibung einer Vorlage: „15:00 · 1 Std. · Lena · wöchentlich“. */
fun zusammenfassung(v: Vorlage, personen: List<Person>): String = listOfNotNull(
    when {
        v.ganztaegig -> "Ganztägig"
        v.von != null -> "${uhrzeit.format(v.von)} Uhr, ${laengeText(v.dauerMin)}"
        else -> laengeText(v.dauerMin)
    },
    v.personen.mapNotNull { id -> personen.firstOrNull { it.id == id }?.name }.takeIf { it.isNotEmpty() }?.joinToString(", "),
    v.holtAb?.let { id -> personen.firstOrNull { it.id == id } }?.let { "${it.name} holt ab" },
    v.wiederholung?.titel,
    v.ort,
).joinToString(" · ")

/** Rundes Symbol der Vorlage auf zarter Farbe der ersten Person. */
@Composable
fun VorlagenSymbol(v: Vorlage, personen: List<Person>, groesse: Dp = 40.dp) {
    val person = v.personen.firstNotNullOfOrNull { id -> personen.firstOrNull { it.id == id } }
    val farbe = if (person != null) farbeVon(person) else MaterialTheme.colorScheme.primary
    val grund = MaterialTheme.colorScheme.surface
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clearAndSetSemantics {}
            .size(groesse)
            .background(farbe.copy(alpha = 0.2f).compositeOver(grund), CircleShape)
            .border(1.5.dp, farbe.copy(alpha = 0.6f), CircleShape),
    ) {
        Bildsymbol(v.zeichen, groesse = groesse * 0.55f, farbe = farbe)
    }
}

/**
 * Oben im neuen Termin: zwei Vorlagen oder Vorschläge zum Antippen (der Rest hinter „Mehr“), darunter immer sichtbar „Sprechen“, „Vom Foto“ und „QR-Code“.
 * Antippen einer Vorlage füllt alles aus, nur der Tag bleibt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VorlagenLeiste(
    vorlagen: List<Vorlage>,
    personen: List<Person>,
    gewaehlt: String?,
    alsVorlageMoeglich: Boolean,
    onWahl: (Vorlage) -> Unit,
    onAlsVorlage: () -> Unit,
    /** Oben rechts: Vorlagen anlegen und ändern. */
    onVorlagen: (() -> Unit)? = null,
    /** Den Termin einfach sagen. */
    onSprechen: (() -> Unit)? = null,
    /** Termine vom Foto übernehmen. */
    onFoto: (() -> Unit)? = null,
    /** Einen Termin als QR-Code scannen. */
    onQr: (() -> Unit)? = null,
) {
    val wege = listOfNotNull(
        onSprechen?.let { Triple(Symbole.Mikrofon, "Sprechen", it) },
        onFoto?.let { Triple(Symbole.Kamera, "Vom Foto", it) },
        onQr?.let { Triple(Symbole.Scannen, "QR-Code", it) },
    )
    if (vorlagen.isEmpty() && !alsVorlageMoeglich && wege.isEmpty()) return
    val mitVorlagen = vorlagen.isNotEmpty()
    // Ist schon eine weiter hinten gewählt, stehen gleich alle da
    var alle by rememberSaveable { mutableStateOf(vorlagen.indexOfFirst { it.id == gewaehlt } >= ZUERST) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Die Knöpfe rund um Vorlagen stehen oben, so sind sie ohne Wischen zu sehen und nichts rutscht beim Tippen
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (mitVorlagen || wege.isEmpty()) "Vorlagen" else "Schnell ausfüllen",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            if (alsVorlageMoeglich) KopfKnopf("Als Vorlage", "Als Vorlage speichern", onAlsVorlage)
            if (onVorlagen != null) KopfKnopf(if (mitVorlagen) "Bearbeiten" else "Vorlagen", "Vorlagen bearbeiten", onVorlagen)
        }
        if (mitVorlagen) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                // Für eine einzige weitere lohnt sich „Mehr“ nicht
                val gezeigt = if (alle || vorlagen.size <= ZUERST + 1) vorlagen else vorlagen.take(ZUERST)
                gezeigt.forEach { v -> VorlagenChip(v, personen, an = v.id == gewaehlt) { onWahl(v) } }
                if (gezeigt.size < vorlagen.size) {
                    Surface(
                        onClick = { alle = true },
                        shape = MaterialTheme.shapes.extraLarge,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Mehr Vorlagen" },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 11.dp)) {
                            KnopfText("Mehr", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
        if (wege.isNotEmpty()) {
            if (LocalDensity.current.fontScale <= 1.35f) {
                Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    wege.forEach { (symbol, text, onClick) -> WegChip(symbol, text, onClick, Modifier.weight(1f), rand = 6.dp, abstand = 4.dp) }
                }
            } else {
                // Sehr große Schrift: lieber umbrechen als den Text abschneiden
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    wege.forEach { (symbol, text, onClick) -> WegChip(symbol, text, onClick) }
                }
            }
        }
    }
}

/** So viele Vorlagen stehen gleich da, der Rest hinter „Mehr“. */
private const val ZUERST = 2

@Composable
private fun KopfKnopf(text: String, ansage: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = ansage },
    ) { KnopfText(text, maxLines = 1) }
}

/** Ein Weg zum Eintragen („Sprechen“, „Vom Foto“, „QR-Code“). */
@Composable
private fun WegChip(
    symbol: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rand: Dp = 14.dp,
    abstand: Dp = 6.dp,
) {
    val schema = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = schema.secondaryContainer,
        contentColor = schema.onSecondaryContainer,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = rand),
        ) {
            Icon(symbol, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(abstand))
            KnopfText(text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

@Composable
private fun VorlagenChip(v: Vorlage, personen: List<Person>, an: Boolean, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val hinter by animateColorAsState(
        when {
            an -> schema.primaryContainer
            v.vorschlag -> schema.surfaceContainerLow
            else -> schema.surfaceContainerHigh
        },
        Bewegung.weich(),
        label = "Vorlage",
    )
    val groesse by animateFloatAsState(if (an) 1f else 0.97f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "Größe")
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = hinter,
        border = if (v.vorschlag && !an) BorderStroke(1.dp, schema.outlineVariant) else null,
        modifier = Modifier
            .scale(groesse)
            // Lange Titel (z. B. Geburtstage mit vollem Namen) nicht über den Rand laufen lassen
            .widthIn(max = 260.dp)
            .heightIn(min = 48.dp)
            .semantics {
                selected = an
                role = Role.Button
                contentDescription = buildString {
                    append(if (v.vorschlag) "Vorschlag " else "Vorlage ")
                    append(v.titel)
                    append(": ")
                    append(zusammenfassung(v, personen))
                }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Box {
                VorlagenSymbol(v, personen, 38.dp)
                androidx.compose.animation.AnimatedVisibility(
                    visible = an,
                    enter = scaleIn(spring(dampingRatio = 0.45f)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(18.dp).background(schema.primary, CircleShape),
                    ) {
                        Icon(Symbole.Haken, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(12.dp))
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(v.titel, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val zeit = when {
                    v.ganztaegig -> "Ganztägig"
                    v.von != null -> uhrzeit.format(v.von) + " Uhr"
                    else -> laengeText(v.dauerMin)
                }
                Text(
                    if (v.vorschlag) "$zeit · oft" else zeit,
                    style = MaterialTheme.typography.labelMedium,
                    color = schema.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Emojis zum Antippen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymbolWahl(gewaehlt: String, onWahl: (String) -> Unit) {
    val schema = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Vorlagen.SYMBOLE.forEach { s ->
            val an = s == gewaehlt
            val hinter by animateColorAsState(if (an) schema.primaryContainer else Color.Transparent, Bewegung.weich(), label = "Symbol")
            Surface(
                onClick = { onWahl(s) },
                shape = CircleShape,
                color = hinter,
                border = if (an) BorderStroke(2.dp, schema.primary) else null,
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        selected = an
                        contentDescription = "Symbol $s"
                    },
            ) {
                Box(contentAlignment = Alignment.Center) { Bildsymbol(s, groesse = 26.dp, farbe = if (an) schema.primary else schema.onSurfaceVariant) }
            }
        }
    }
}

/** Aktuellen Entwurf als Vorlage speichern: Symbol wählen, Uhrzeit merken oder nicht. */
@Composable
fun AlsVorlageDialog(entwurf: Termin, onWeg: () -> Unit, onSpeichern: (symbol: String, mitUhrzeit: Boolean) -> Unit) {
    var symbol by remember { mutableStateOf(Vorlagen.symbolFuer(entwurf.titel)) }
    var mitUhrzeit by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onWeg,
        icon = { Bildsymbol(symbol, groesse = 40.dp, farbe = MaterialTheme.colorScheme.primary) },
        title = { Text("„${entwurf.titel.trim()}“ als Vorlage") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Beim nächsten Mal reicht ein Tipp. Und wenn du „${entwurf.titel.trim()}“ sagst, füllt die Vorlage den Rest aus. Sie gilt für die ganze Familie.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!entwurf.ganztaegig && entwurf.von != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().schalterZeile(mitUhrzeit) { mitUhrzeit = it }) {
                        Text("Immer um ${uhrzeit.format(entwurf.von)} Uhr", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = mitUhrzeit, onCheckedChange = null)
                    }
                }
                Text("Symbol", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    SymbolWahl(symbol) { symbol = it }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSpeichern(symbol, mitUhrzeit) }) { KnopfText("Speichern") } },
        dismissButton = { TextButton(onClick = onWeg) { KnopfText("Abbrechen") } },
    )
}
