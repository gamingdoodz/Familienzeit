package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.ui.druck.DRUCKEN_TITEL
import de.gamingdoodz.familienzeit.ui.gruss.KARTEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.ABSTIMMUNGEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.FREIE_ZEIT_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.GEBURTSTAGE_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.WerKommt
import de.gamingdoodz.familienzeit.ui.hilfe.HILFE_TITEL
import de.gamingdoodz.familienzeit.ui.hilfe.Stelle
import de.gamingdoodz.familienzeit.ui.hilfe.tutorialStelle
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.daten.TERMINE_TEILEN_TITEL
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahl
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/** Was Suche und Menü oben rechts öffnen, in allen Hauptbereichen gleich. */
class Werkzeuge(
    val onSuche: () -> Unit,
    val onEinstellungen: () -> Unit,
    val onGeburtstage: () -> Unit,
    val onFreieZeit: () -> Unit,
    val onDrucken: () -> Unit,
    val onKarten: () -> Unit,
    /** Wichtige Infos, null = unter „Funktionen“ ausgeschaltet. */
    val onInfos: (() -> Unit)?,
    val onHilfe: () -> Unit,
)

/** Vom [Hauptrahmen] gesetzt; null (eigene Seiten, Bilder ohne Rahmen) = keine Symbole. */
val LocalWerkzeuge = staticCompositionLocalOf<Werkzeuge?> { null }

/**
 * Runde Leiste oben rechts: Suche und Menü (Kevs Wahl vom 25.12.). Im Menü steht mit Namen, was sonst
 * versteckt wäre; Neues kommt dort hinein, nicht als weiteres Symbol in die Leiste.
 */
@Composable
fun WerkzeugPille(werkzeuge: Werkzeuge, modifier: Modifier = Modifier) {
    val farbe = MaterialTheme.colorScheme.onSurfaceVariant
    var offen by remember { mutableStateOf(false) }
    Row(
        modifier
            .tutorialStelle(Stelle.MENUE)
            .weicherSchatten(CircleShape, 4.dp)
            .background(kartenFarbe(), CircleShape)
            .padding(horizontal = 2.dp),
    ) {
        IconButton(onClick = werkzeuge.onSuche) {
            Icon(Symbole.Lupe, contentDescription = "Suchen", tint = farbe)
        }
        Box {
            IconButton(onClick = { offen = true }) {
                Icon(Symbole.Menue, contentDescription = "Menü", tint = farbe)
            }
            DropdownMenu(
                expanded = offen,
                onDismissRequest = { offen = false },
                offset = DpOffset(0.dp, 6.dp),
                shape = RoundedCornerShape(20.dp),
                containerColor = kartenFarbe(),
                // Unter dem Menü liegen oft gleichfarbige Karten: der Rand hebt es ab
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                @Composable
                fun Punkt(symbol: ImageVector, titel: String, onOeffnen: () -> Unit) = DropdownMenuItem(
                    text = { KnopfText(titel, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start) },
                    leadingIcon = { Icon(symbol, contentDescription = null) },
                    onClick = {
                        offen = false
                        onOeffnen()
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
                Punkt(Symbole.Torte, GEBURTSTAGE_TITEL, werkzeuge.onGeburtstage)
                Punkt(Symbole.Uhr, FREIE_ZEIT_TITEL, werkzeuge.onFreieZeit)
                Punkt(Symbole.Drucker, DRUCKEN_TITEL, werkzeuge.onDrucken)
                Punkt(Symbole.Post, KARTEN_TITEL, werkzeuge.onKarten)
                Punkt(Symbole.Aufgaben, ABSTIMMUNGEN_TITEL, WerKommt::oeffnenAbstimmungen)
                Punkt(Symbole.Teilen, TERMINE_TEILEN_TITEL) { TerminAuswahl.oeffnen() }
                werkzeuge.onInfos?.let { Punkt(Symbole.Info, "Wichtige Infos", it) }
                Punkt(Symbole.Frage, HILFE_TITEL, werkzeuge.onHilfe)
                Punkt(Symbole.Einstellungen, "Einstellungen", werkzeuge.onEinstellungen)
            }
        }
    }
}

/**
 * Kopf von Einkauf, Aufgaben und Essen: kleine Zeile, großer Titel, rechts die [WerkzeugPille].
 * Abstände wie in der Kopfzeile des Kalenders, damit die Symbole beim Wechseln an derselben Stelle bleiben.
 * Wird es eng (große Schrift), werden die Texte kleiner statt abgeschnitten.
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
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = klein.fontSize),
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
