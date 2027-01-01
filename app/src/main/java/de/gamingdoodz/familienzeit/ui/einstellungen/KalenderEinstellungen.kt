package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Schriftgroesse
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import java.time.DayOfWeek

/** Schriftgröße in der App: vier „A“ von klein nach groß, darunter, wie es aussieht. */
@Composable
fun SchriftEinstellung(einstellungen: Einstellungen) {
    val haptik = rememberHaptik()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Schriftgröße", style = MaterialTheme.typography.bodyLarge)
        Text(
            einstellungen.schrift.titel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(8.dp))
        // Alle vier gleich hoch, auch wenn das große „A“ mehr Platz braucht
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
            val alle = Schriftgroesse.entries
            alle.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = einstellungen.schrift == s,
                    onClick = { haptik.tippen(); einstellungen.setzeSchrift(s) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = alle.size),
                    icon = {},
                    modifier = Modifier.fillMaxHeight().heightIn(min = 52.dp).semantics { contentDescription = "Schrift ${s.titel}" },
                ) {
                    // Feste Größe, damit die vier „A“ immer gleich zueinander stehen
                    Text("A", fontSize = (14 + i * 4).sp, maxLines = 1)
                }
            }
        }
    }
}

/** Startansicht und Wochenbeginn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KalenderEinstellungen(einstellungen: Einstellungen, ueberschrift: @Composable (String) -> Unit) {
    val haptik = rememberHaptik()

    // Nicht „Kalender“: so heißt schon die Seite
    ueberschrift("Ansicht")
    Text(
        "Beim Öffnen zeigen",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).selectableGroup(),
    ) {
        val ansichten = einstellungen.gestaltung.ansichten
        val start = ansichten.firstOrNull { it.name == einstellungen.startAnsicht } ?: ansichten.first()
        ansichten.forEach { a ->
            val gewaehlt = start == a
            FilterChip(
                selected = gewaehlt,
                onClick = { haptik.tippen(); einstellungen.setzeStartAnsicht(a.name) },
                label = { KnopfText(a.titel, maxLines = 1) },
                leadingIcon = { Icon(a.symbol, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Text("Woche beginnt am", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        SingleChoiceSegmentedButtonRow(Modifier.width(200.dp)) {
            listOf(DayOfWeek.MONDAY to "Montag", DayOfWeek.SUNDAY to "Sonntag").forEachIndexed { i, (tag, name) ->
                SegmentedButton(
                    selected = einstellungen.wochenstart == tag,
                    onClick = { haptik.tippen(); einstellungen.setzeWochenstart(tag) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = 2),
                    icon = {},
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(name.take(2), maxLines = 1, softWrap = false, modifier = Modifier.semantics { contentDescription = name }) }
            }
        }
    }
}

/**
 * Vorschlag für die Erinnerung neuer Termine. Steht unter Erinnerungen (vorher unter Kalender,
 * wo man sie neben der Kachel „Erinnerungen“ nicht vermutet hat).
 */
@Composable
fun ErinnerungVorschlagEinstellungen(einstellungen: Einstellungen, ueberschrift: @Composable (String) -> Unit) {
    var waehlen by rememberSaveable { mutableStateOf<String?>(null) }

    ueberschrift("Erinnerung für neue Termine")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Mit Uhrzeit") },
        supportingContent = { Text(uhrzeitText(einstellungen.erinnerungUhrzeit)) },
        leadingContent = { Kachel(Symbole.Glocke) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(onClickLabel = "Ändern") { waehlen = UHRZEIT },
    )
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Ganztägig") },
        supportingContent = { Text(ganztagsText(einstellungen.erinnerungGanztags)) },
        leadingContent = { Kachel(Symbole.Sonne) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(onClickLabel = "Ändern") { waehlen = GANZTAGS },
    )

    when (waehlen) {
        UHRZEIT -> Auswahl(
            titel = "Termine mit Uhrzeit",
            werte = UHRZEIT_WERTE,
            text = ::uhrzeitText,
            aktuell = einstellungen.erinnerungUhrzeit,
            onWahl = { einstellungen.setzeErinnerungUhrzeit(it); waehlen = null },
            onSchliessen = { waehlen = null },
        )
        GANZTAGS -> Auswahl(
            titel = "Ganztägige Termine",
            werte = GANZTAGS_WERTE,
            text = ::ganztagsText,
            aktuell = einstellungen.erinnerungGanztags,
            onWahl = { einstellungen.setzeErinnerungGanztags(it); waehlen = null },
            onSchliessen = { waehlen = null },
        )
    }
}

/** Kurze Liste zum Antippen, ein Tipp wählt und schließt. */
@Composable
private fun Auswahl(titel: String, werte: List<Int>, text: (Int) -> String, aktuell: Int, onWahl: (Int) -> Unit, onSchliessen: () -> Unit) {
    val haptik = rememberHaptik()
    AlertDialog(
        onDismissRequest = onSchliessen,
        title = { Text(titel) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                werte.forEach { w ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = w == aktuell, role = Role.RadioButton) { haptik.tippen(); onWahl(w) },
                    ) {
                        RadioButton(selected = w == aktuell, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(text(w), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSchliessen) { KnopfText("Abbrechen") } },
    )
}

private const val UHRZEIT = "uhrzeit"
private const val GANZTAGS = "ganztags"

private val UHRZEIT_WERTE = listOf(-1, 0, 5, 10, 15, 30, 60, 120, 1440)
private val GANZTAGS_WERTE = listOf(-1, 0, 1440, 2880)

internal fun uhrzeitText(m: Int): String = when {
    m < 0 -> "Keine Erinnerung"
    m == 0 -> "Wenn der Termin beginnt"
    m < 60 -> "$m Minuten vorher"
    m == 60 -> "1 Stunde vorher"
    m < 1440 -> "${m / 60} Stunden vorher"
    m == 1440 -> "1 Tag vorher"
    else -> "${m / 1440} Tage vorher"
}

internal fun ganztagsText(m: Int): String = when {
    m < 0 -> "Keine Erinnerung"
    m == 0 -> "Am Tag um 9 Uhr"
    m == 1440 -> "Am Tag davor um 9 Uhr"
    else -> "${m / 1440} Tage vorher um 9 Uhr"
}
