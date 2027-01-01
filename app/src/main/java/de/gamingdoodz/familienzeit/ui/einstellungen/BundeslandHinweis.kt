package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.material3.FilledTonalButton
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/** Soll der Hinweis „Bundesland wählen“ im Kalender stehen? Nur beim Ersteller einer Familie ohne Bundesland, bis er wählt oder wegtippt. */
fun zeigeBundeslandHinweis(hatFamilie: Boolean, istErsteller: Boolean, hatBundesland: Boolean, weggetippt: Boolean): Boolean =
    hatFamilie && istErsteller && !hatBundesland && !weggetippt

/**
 * Einmalige Karte oben im Kalender: Feiertage und Schulferien kommen erst mit einem Bundesland.
 * [frei] false: gerade steht schon ein anderer Hinweis da. Gibt zurück, ob dieser hier an der Reihe ist oder wartet.
 * „Bundesland wählen“ öffnet gleich die Auswahl, „Nicht nötig“ blendet die Karte für immer aus (geht weiter in den Einstellungen).
 */
@Composable
fun BundeslandHinweis(einstellungen: Einstellungen, konto: Konto, frei: Boolean = true): Boolean {
    var waehlen by rememberSaveable { mutableStateOf(false) }
    val haptik = rememberHaptik()
    val sichtbar = zeigeBundeslandHinweis(konto.hatFamilie, konto.istErsteller, konto.bundesland != null, einstellungen.bundeslandHinweisWeg)
    AnimatedVisibility(
        visible = sichtbar && frei,
        enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
        exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
    ) {
        val form = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .weicherSchatten(form, 3.dp)
                .background(kartenFarbe(), form)
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Kachel(Symbole.Sonne)
                Column(Modifier.weight(1f)) {
                    Text(
                        "Feiertage und Ferien zeigen?",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        "Einmal das Bundesland wählen, gilt für alle.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { haptik.tippen(); einstellungen.setzeBundeslandHinweisWeg() }) { KnopfText("Nicht nötig") }
                FilledTonalButton(onClick = { haptik.tippen(); waehlen = true }) { KnopfText("Wählen") }
            }
        }
    }
    if (waehlen) {
        BundeslandWaehlen(aktuell = konto.bundesland, konto = konto, einstellungen = einstellungen, onSchliessen = { waehlen = false })
    }
    return sichtbar
}
