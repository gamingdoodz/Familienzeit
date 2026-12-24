package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.ui.kalender.GEBURTSTAGE_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/** Was die Symbole oben rechts öffnen, in allen Hauptbereichen gleich. */
class Werkzeuge(
    val onSuche: () -> Unit,
    val onEinstellungen: () -> Unit,
    val onGeburtstage: () -> Unit,
    /** Wichtige Infos, null = unter „Funktionen“ ausgeschaltet. */
    val onInfos: (() -> Unit)?,
)

/** Vom [Hauptrahmen] gesetzt; null (eigene Seiten, Bilder ohne Rahmen) = keine Symbole. */
val LocalWerkzeuge = staticCompositionLocalOf<Werkzeuge?> { null }

/**
 * Runde Leiste oben rechts: Geburtstagskalender, Wichtige Infos, Suche und Einstellungen (Kevs Wahl vom 24.12.).
 * Mit vier Symbolen ist sie auf dem Handy voll: ein fünftes schneidet Monat und Titel ab.
 */
@Composable
fun WerkzeugPille(werkzeuge: Werkzeuge, modifier: Modifier = Modifier) {
    val farbe = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .weicherSchatten(CircleShape, 4.dp)
            .background(kartenFarbe(), CircleShape)
            .padding(horizontal = 2.dp),
    ) {
        IconButton(onClick = werkzeuge.onGeburtstage) {
            Icon(Symbole.Torte, contentDescription = GEBURTSTAGE_TITEL, tint = farbe)
        }
        werkzeuge.onInfos?.let { onInfos ->
            IconButton(onClick = onInfos) {
                Icon(Symbole.Info, contentDescription = "Wichtige Infos", tint = farbe)
            }
        }
        IconButton(onClick = werkzeuge.onSuche) {
            Icon(Symbole.Lupe, contentDescription = "Suchen", tint = farbe)
        }
        IconButton(onClick = werkzeuge.onEinstellungen) {
            Icon(Symbole.Einstellungen, contentDescription = "Einstellungen", tint = farbe)
        }
    }
}

/**
 * Kopf von Einkauf, Aufgaben und Essen: kleine Zeile, großer Titel, rechts die [WerkzeugPille].
 * Abstände wie in der Kopfzeile des Kalenders, damit die Symbole beim Wechseln an derselben Stelle bleiben.
 * Wird es eng (große Schrift, vier Symbole), werden die Texte kleiner statt abgeschnitten.
 */
@Composable
fun ListenKopf(oben: String, titel: String, onZurueck: (() -> Unit)?) {
    val quer = niedrig()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (onZurueck != null) 4.dp else 20.dp,
                end = 12.dp,
                top = if (quer) 4.dp else 12.dp,
                bottom = if (quer) 4.dp else 8.dp,
            ),
    ) {
        // Ohne Zurück-Pfeil, wenn die Liste ein Bereich der unteren Leiste ist
        if (onZurueck != null) {
            IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            BegrenzteSchrift(1.5f) {
                val klein = MaterialTheme.typography.labelLarge
                val gross = if (quer) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium
                Text(
                    oben,
                    style = klein,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = klein.fontSize),
                )
                Text(
                    titel,
                    style = gross,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = gross.fontSize),
                )
            }
        }
        LocalWerkzeuge.current?.let {
            Spacer(Modifier.width(8.dp))
            WerkzeugPille(it)
        }
    }
}
