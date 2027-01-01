package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.DropdownMenu
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/** Die Karte groß, genau so, wie sie verschickt wird. */
@Composable
internal fun Kartenvorschau(karte: Karte, messer: TextMeasurer, beschreibung: String, zeit: () -> Float) {
    val form = RoundedCornerShape(20.dp)
    Box(
        Modifier
            // Handy quer: nur so groß, dass die ganze Karte über dem Knopf zu sehen ist
            .widthIn(max = if (niedrig()) ((LocalConfiguration.current.screenHeightDp - 180) * 0.8f).dp.coerceAtLeast(140.dp) else 360.dp)
            .fillMaxWidth(0.92f)
            .aspectRatio(Grusskarte.BREITE / Grusskarte.HOEHE.toFloat())
            .weicherSchatten(form, 10.dp)
            .clip(form)
            .semantics { contentDescription = beschreibung },
    ) {
        Canvas(Modifier.fillMaxSize()) { grusskarteZeichnen(karte, messer, zeit()) }
    }
}

/** Alle Designs auf einen Blick, kein Wischen nötig. */
@Composable
internal fun DesignReihen(designs: List<Design>, gewaehlt: Design, karte: Karte, messer: TextMeasurer, onWahl: (Design) -> Unit) {
    val haptik = rememberHaptik()
    designs.chunked(DESIGNS_JE_REIHE).forEach { reihe ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            reihe.forEach { d ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    DesignKnopf(d, karte.copy(design = d), gewaehlt = d == gewaehlt, messer = messer) {
                        haptik.tippen()
                        onWahl(d)
                    }
                }
            }
            // Letzte Reihe: Karten bleiben so breit wie darüber
            repeat(DESIGNS_JE_REIHE - reihe.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Der große Knopf und daneben das Drucken, stehen immer sichtbar unten; nichts verdeckt die Karte. [onDrucken]: false, wenn das Gerät nicht drucken kann. */
@Composable
internal fun SendeLeiste(titel: String, sendet: Boolean, fertig: Float, onDrucken: (Kartenblatt) -> Boolean, onSenden: () -> Unit) {
    val haptik = rememberHaptik()
    var offen by remember { mutableStateOf(false) }
    var kannDrucken by remember { mutableStateOf(true) }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
            if (!kannDrucken) Text(
                "Dieses Gerät kann nicht direkt drucken. Verschick die Karte als Bild.",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    FilledTonalButton(onClick = { haptik.tippen(); offen = true }, enabled = !sendet, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        KnopfText("Drucken", style = MaterialTheme.typography.titleMedium)
                    }
                    DropdownMenu(expanded = offen, onDismissRequest = { offen = false }, shape = RoundedCornerShape(20.dp), containerColor = kartenFarbe()) {
                        Kartenblatt.entries.forEach { b ->
                            DropdownMenuItem(
                                text = {
                                    Column(Modifier.padding(vertical = 6.dp)) {
                                        Text(b.titel, style = MaterialTheme.typography.bodyLarge)
                                        Text(b.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                onClick = { offen = false; kannDrucken = onDrucken(b) },
                            )
                        }
                    }
                }
                Button(onClick = onSenden, enabled = !sendet, modifier = Modifier.weight(1.4f).heightIn(min = 56.dp)) {
                    if (sendet) CircularProgressIndicator(
                        progress = { fertig },
                        strokeWidth = 3.dp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    ) else Icon(Symbole.Teilen, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    KnopfText(if (sendet) "Karte entsteht …" else titel, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

internal const val DESIGNS_JE_REIHE = 5

/** Wo die Bewegung der Karte gerade steht (0 bis 1). Sind die Animationen aus, bleibt sie auf dem Standbild. */
@Composable
internal fun kartenZeit(laeuft: Boolean): MutableFloatState {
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
