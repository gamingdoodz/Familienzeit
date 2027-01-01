package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import java.time.DayOfWeek
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/** Hier darf man Termine ändern: lange drücken führt dann gleich zum Bearbeiten. Null, wo man nur ansieht (Wand, Kinder). */
val LocalTerminBearbeiten = staticCompositionLocalOf<((Auftrag) -> Unit)?> { null }

/** Was langes Drücken auf [termin] tut. Serien gehen auf wie beim Antippen: dort steht die Wahl „Nur diesen“ oder „Alle“. */
@Composable
fun langeAuf(termin: Termin, onClick: () -> Unit): (() -> Unit)? {
    val bearbeiten = LocalTerminBearbeiten.current ?: return null
    // Termine anderer Familien, geteilte und errechnete Geburtstage lassen sich hier nicht ändern
    if (termin.familie != null || termin.kopie || termin.geburtstagVon != null) return null
    return if (termin.wiederholung != null) onClick else ({ bearbeiten(Auftrag(termin.id, termin.beginn)) })
}

/**
 * Gleiche Bedienung in der ganzen App: Antippen öffnet, lange drücken bearbeitet (der Kreis hakt ab).
 * [onLange] null, wenn man den Eintrag nur ansehen darf.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.oeffnen(onLange: (() -> Unit)?, text: String? = null, onClick: () -> Unit): Modifier {
    val haptik = rememberHaptik()
    return combinedClickable(
        role = Role.Button,
        onClickLabel = text,
        onLongClickLabel = if (onLange != null) "Bearbeiten" else null,
        onLongClick = onLange?.let { { haptik.deutlich(); it() } },
        onClick = onClick,
    )
}

/** Leere Seite: Bild, ein Satz und ein Knopf ([knopf] null, wenn man nichts anlegen darf). */
@Composable
fun LeereSeite(titel: String, text: String, knopf: String?, onKnopf: () -> Unit, modifier: Modifier = Modifier, bild: @Composable () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val flach = niedrig() // Handy quer: der Knopf soll ohne Scrollen zu sehen sein
    val haptik = rememberHaptik()
    val grund = schema.background
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            // Hintergrundbilder (Feuerwerk, Schnee) treten hinter dem Text zurück
            .drawBehind { drawRect(Brush.radialGradient(0f to grund, 0.7f to grund.copy(alpha = 0.92f), 1f to grund.copy(alpha = 0f), radius = size.maxDimension * 0.62f)) }
            .padding(horizontal = 24.dp, vertical = if (flach) 8.dp else 32.dp),
    ) {
        if (!flach) {
            bild()
            Spacer(Modifier.size(12.dp))
        }
        Text(titel, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.size(6.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = schema.onSurfaceVariant, textAlign = TextAlign.Center)
        if (knopf != null) {
            Spacer(Modifier.size(if (flach) 8.dp else 20.dp))
            Button(onClick = { haptik.tippen(); onKnopf() }, modifier = Modifier.heightIn(min = 52.dp)) {
                KnopfText(knopf, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private val TAG_KURZ = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
private val TAG_LANG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

/** Die sieben Wochentage, immer alle in einer Reihe. [tage] in der Reihenfolge, in der sie stehen sollen. */
@Composable
fun WochentagWahl(tage: List<DayOfWeek> = DayOfWeek.entries, gewaehlt: DayOfWeek?, modifier: Modifier = Modifier, onWahl: (DayOfWeek) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val haptik = rememberHaptik()
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        tage.forEach { d ->
            val an = d == gewaehlt
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (an) schema.primary else schema.surfaceVariant.copy(alpha = 0.6f))
                    .selectable(an, role = Role.RadioButton) { haptik.tippen(); onWahl(d) }
                    .semantics(mergeDescendants = true) { contentDescription = TAG_LANG[d.value - 1] },
            ) {
                KnopfText(TAG_KURZ[d.value - 1], style = MaterialTheme.typography.labelLarge, color = if (an) schema.onPrimary else schema.onSurface)
            }
        }
    }
}
