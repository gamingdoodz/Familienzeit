package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import java.time.format.DateTimeFormatter

private val datumLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Zeitraum.DEUTSCH)
private val datumGeburt = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)
private val datumKurz = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)

/** Termin ansehen. Bearbeiten kommt mit "Termin anlegen und bearbeiten". */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TerminDetails(termin: Termin, daten: Kalenderdaten, onSchliessen: () -> Unit) {
    val personen = daten.personenVon(termin)
    val farben = farbenVon(personen)
    ModalBottomSheet(
        onDismissRequest = onSchliessen,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                FarbStreifen(farben, Modifier.fillMaxHeight(), breite = 8.dp)
                Spacer(Modifier.width(16.dp))
                Text(termin.titel, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            }
            val wann = when {
                termin.mehrtaegig -> "${datumKurz.format(termin.beginn)} bis ${datumKurz.format(termin.ende)}"
                else -> datumLang.format(termin.beginn)
            }
            val uhr = when {
                termin.geburtstagVon != null -> personen.firstOrNull()?.geburtstag
                    ?.let { "Geboren am ${datumGeburt.format(it)}" } ?: "Geburtstag"
                termin.ganztaegig -> "Ganztägig"
                termin.bis != null -> "${uhrzeit.format(termin.von)} bis ${uhrzeit.format(termin.bis)} Uhr"
                else -> "${uhrzeit.format(termin.von)} Uhr"
            }
            Zeile(Symbole.Heute, wann, uhr)
            termin.ort?.let { Zeile(Symbole.Ort, it) }
            termin.notiz?.let { Zeile(Symbole.Notiz, it) }
            if (personen.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    personen.forEach { p ->
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = farbeVon(p).copy(alpha = 0.16f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                            ) {
                                PersonBild(p, groesse = 36.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Zeile(symbol: ImageVector, text: String, unten: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(symbol, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            unten?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
