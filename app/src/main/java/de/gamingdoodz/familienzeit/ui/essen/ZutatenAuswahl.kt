package de.gamingdoodz.familienzeit.ui.essen

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.ZutatWahl
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/**
 * „Was fehlt noch?“: alle Zutaten der Gerichte zum Abhaken. Angehakt = kommt auf die Einkaufsliste,
 * Haken weg = haben wir schon. Vorrat (Salz, Öl …) ist zuerst nicht angehakt, was schon auf der Liste steht, ist markiert.
 */
@Composable
fun ZutatenAuswahl(
    gerichte: List<Gericht>,
    start: List<ZutatWahl>,
    onFertig: (List<ZutatWahl>) -> Unit,
    onAbbrechen: () -> Unit,
) {
    val haptik = rememberHaptik()
    val liste = remember(start) { mutableStateListOf(*start.toTypedArray()) }
    val anzahl = liste.count { it.fehlt && !it.schonDrauf }
    val mehrere = gerichte.size > 1
    val schema = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = {
            Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                Text("Was fehlt noch?")
                Text(
                    if (mehrere) "${gerichte.size} Gerichte" else gerichte.firstOrNull()?.let { Essen.titelOhneBild(it).trim() }.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = schema.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (liste.isEmpty()) {
                    Text("Noch keine Zutaten eingetragen.", style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text(
                        "Haken weg bei allem, was ihr schon habt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = schema.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                liste.forEachIndexed { i, z ->
                    ZutatZeile(z, mehrere) { an ->
                        haptik.tippen()
                        liste[i] = z.copy(fehlt = an)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onFertig(liste.toList()) }) {
                KnopfText(
                    when (anzahl) {
                        0 -> "Fertig"
                        1 -> "1 auf die Liste"
                        else -> "$anzahl auf die Liste"
                    },
                    maxLines = 1,
                )
            }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen", maxLines = 1) } },
    )
}

@Composable
private fun ZutatZeile(z: ZutatWahl, mehrere: Boolean, onWechsel: (Boolean) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val an = z.fehlt || z.schonDrauf
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (an && !z.schonDrauf) schema.secondaryContainer.copy(alpha = 0.55f) else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(14.dp))
            .toggleable(value = an, enabled = !z.schonDrauf, role = Role.Checkbox, onValueChange = onWechsel)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Checkbox(checked = an, onCheckedChange = null, enabled = !z.schonDrauf)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                z.titel + if (z.menge.isNotBlank()) " · ${z.menge}" else "",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (an && !z.schonDrauf) FontWeight.Bold else FontWeight.Normal),
                color = if (z.schonDrauf) schema.onSurfaceVariant else schema.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val unten = when {
                z.schonDrauf -> "Steht schon auf der Liste"
                !z.fehlt -> "Haben wir"
                mehrere -> "für ${z.fuer}"
                else -> ""
            }
            if (unten.isNotEmpty()) {
                Text(unten, style = MaterialTheme.typography.bodySmall, color = schema.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
