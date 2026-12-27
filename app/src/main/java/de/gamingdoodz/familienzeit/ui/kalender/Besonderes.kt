package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import de.gamingdoodz.familienzeit.daten.Besonderes
import de.gamingdoodz.familienzeit.daten.Ferien
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val kurzDatum = DateTimeFormatter.ofPattern("d. MMM", Zeitraum.DEUTSCH)

/** Farbe der Ferien im Kalender (sanftes Orange, passt zum Akzent). */
@Composable
fun ferienFarbe(): Color = MaterialTheme.colorScheme.tertiaryContainer

/** Kleines Schild für einen Feiertag oder Ferien. */
@Composable
private fun Schild(text: String, beschreibung: String, feiertag: Boolean) {
    val farben = MaterialTheme.colorScheme
    val hinten = if (feiertag) farben.tertiary else farben.tertiaryContainer
    val vorne = if (feiertag) farben.onTertiary else farben.onTertiaryContainer
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clearAndSetSemantics { contentDescription = beschreibung }
            .background(hinten, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        if (!feiertag) {
            Box(Modifier.size(6.dp).background(farben.tertiary, CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = vorne,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Feiertag und Ferien eines Tages als kleine Schilder nebeneinander. [ferienBis] hängt "bis …" an. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BesondereSchilder(b: Besonderes, modifier: Modifier = Modifier, ferienBis: LocalDate? = null) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        b.feiertag?.let { Schild(it, "Feiertag: $it", feiertag = true) }
        b.ferien?.let {
            val text = if (ferienBis != null) "$it bis ${kurzDatum.format(ferienBis)}" else it
            Schild(text, "Schulferien: $text", feiertag = false)
        }
    }
}

/** Schulferien einer Woche als schmales Band: „Weihnachtsferien · 23. Dez. – 6. Jan.“ */
@Composable
fun FerienBand(ferien: List<Ferien>, modifier: Modifier = Modifier) {
    val farben = MaterialTheme.colorScheme
    val text = ferien.joinToString("   ") { f ->
        f.name + " · " + if (f.von == f.bis) kurzDatum.format(f.von) else "${kurzDatum.format(f.von)} – ${kurzDatum.format(f.bis)}"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Schulferien: $text" }
            .background(ferienFarbe(), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 3.dp),
    ) {
        Box(Modifier.size(6.dp).background(farben.tertiary, CircleShape))
        Spacer(Modifier.width(8.dp))
        BegrenzteSchrift(1.5f) {
            KnopfText(text, style = MaterialTheme.typography.labelLarge, color = farben.onTertiaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Erklärung unter dem Monat: was die Farben bedeuten. */
@Composable
fun MonatsLegende(ferien: Boolean, feiertag: Boolean, modifier: Modifier = Modifier) {
    if (!ferien && !feiertag) return
    val farben = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(start = 6.dp, top = 6.dp),
    ) {
        if (ferien) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp, 10.dp).background(ferienFarbe(), RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(6.dp))
                Text("Schulferien", style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
            }
        }
        if (feiertag) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).border(1.5.dp, farben.tertiary, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("Feiertag", style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
            }
        }
    }
}
