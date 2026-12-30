package de.gamingdoodz.familienzeit.ui.familie

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.konto.Beitritt
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.konto.Aktion
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.Bild
import de.gamingdoodz.familienzeit.ui.konto.FehlerText
import de.gamingdoodz.familienzeit.ui.konto.KleinerLader
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile

/** Was nach „Bestätigen“ unten steht. */
internal fun beitrittMeldung(wer: Beitritt, dabei: Boolean): String {
    val name = wer.name.ifBlank { "Die Person" }
    return if (dabei) "$name ist jetzt dabei." else "$name ist inzwischen in einer anderen Familie."
}

/**
 * Jemand hat eine Einladung eingelöst und wartet (sieht nur der Ersteller): hereinlassen oder ablehnen. [aktion] gehört der
 * Seite: die Karte verschwindet, während die Antwort noch läuft.
 */
@Composable
internal fun BeitrittKarte(
    konto: Konto,
    wer: Beitritt,
    aktion: Aktion,
    onBestaetigt: (dabei: Boolean) -> Unit,
    onAbgelehnt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val farben = MaterialTheme.colorScheme
    var ablehnen by remember(wer.id) { mutableStateOf(false) }
    val name = wer.name.ifBlank { "Ohne Namen" }
    Surface(
        color = farben.primaryContainer,
        contentColor = farben.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bild(name, wer.id, 48.dp)
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (wer.rolle == Rolle.KIND) "Als Kind, darf ansehen und Aufgaben abhaken" else "Als Erwachsener, darf Termine ändern",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (!ablehnen) FehlerText(aktion.fehler)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { ablehnen = true }, enabled = !aktion.laeuft, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { KnopfText("Ablehnen") }
                Button(
                    onClick = {
                        var dabei = false
                        aktion.starte({ onBestaetigt(dabei) }) { dabei = konto.beitrittBestaetigen(wer) }
                    },
                    enabled = !aktion.laeuft,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { if (aktion.laeuft) KleinerLader(farben.primary) else KnopfText("Bestätigen") }
            }
        }
    }
    if (ablehnen) {
        Bestaetigen(
            titel = "$name ablehnen?",
            text = "$name kommt nicht in die Familie und sieht nichts. Zum Beitreten braucht es dann eine neue Einladung.",
            knopf = "Ablehnen",
            aktion = aktion,
            onJa = { aktion.starte({ ablehnen = false; onAbgelehnt() }) { konto.beitrittAblehnen(wer) } },
            onAbbrechen = { ablehnen = false },
        )
    }
}

/** Schalter: Muss der Ersteller jeden Beitritt bestätigen? */
@Composable
internal fun BeitrittSchalter(konto: Konto, modifier: Modifier = Modifier) {
    val frei = konto.beitrittFrei ?: return
    val aktion = rememberAktion()
    val farben = MaterialTheme.colorScheme
    Surface(
        color = farben.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .border(1.dp, farben.outlineVariant, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .schalterZeile(!frei) { an -> aktion.starte { konto.beitrittFreiAendern(!an) } },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Beitritte bestätigen", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (frei) "Aus: Wer eine Einladung hat, ist sofort dabei." else "Wer eine Einladung einlöst, sieht den Kalender erst, wenn du zustimmst.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = farben.onSurfaceVariant,
                )
                FehlerText(aktion.fehler)
            }
            Spacer(Modifier.size(12.dp))
            Switch(checked = !frei, onCheckedChange = null)
        }
    }
}
