package de.gamingdoodz.familienzeit.ui.kalender

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahl
import de.gamingdoodz.familienzeit.ui.familie.HellerBildschirm
import de.gamingdoodz.familienzeit.ui.familie.QrCode
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.GruppenInhalt
import de.gamingdoodz.familienzeit.ui.termin.Gruppenwahl
import de.gamingdoodz.familienzeit.ui.termin.gruppenStand
import de.gamingdoodz.familienzeit.ui.termin.gruppenwahl
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.gruss.Einladungskarte
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.format.DateTimeFormatter

private val tag = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)

/**
 * Alles rund ums Weitergeben eines Termins, hinter dem einen Knopf „Teilen“ (Kevs Wunsch 28.12.: sehr übersichtlich).
 * [onSeite]: wird nach dem Öffnen einer ganzen Seite aufgerufen (Termin schließen); null = keine Seiten anbieten
 * (Kinderansicht, Wandmodus).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeilenBlatt(termin: Termin, daten: Kalenderdaten, onSeite: (() -> Unit)?, onSchliessen: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onSchliessen,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        TeilenInhalt(
            termin, daten, onSeite, onSchliessen,
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        )
    }
}

/** Ein Weg zum Weitergeben: eine Kachel mit Symbol und kurzem Namen, ohne Erklärtext. */
private class Weg(val symbol: ImageVector, val titel: String, val onClick: () -> Unit)

/** Was das Blatt gerade zeigt. */
internal enum class TeilenSeite { WEGE, QR, GRUPPEN }

/** Inhalt des Blatts: höchstens sechs Kacheln, darunter volle Zeilen. QR-Code zeigt es gleich selbst. */
@Composable
internal fun TeilenInhalt(
    termin: Termin,
    daten: Kalenderdaten,
    onSeite: (() -> Unit)?,
    onFertig: () -> Unit,
    modifier: Modifier = Modifier,
    gruppen: Gruppenwahl? = if (onSeite != null) gruppenwahl(termin) else null,
) {
    val context = LocalContext.current
    val whatsapp = remember { Dateien.whatsApp(context) }
    var seite by remember(termin.id, termin.beginn) { mutableStateOf(TeilenSeite.WEGE) }

    val wege = buildList {
        if (whatsapp != null) {
            add(Weg(Symbole.WhatsApp, "WhatsApp") {
                Dateien.textTeilen(context, teilText(termin, daten), paket = whatsapp)
                onFertig()
            })
        }
        add(Weg(Symbole.Teilen, if (whatsapp != null) "Andere App" else "Nachricht") {
            Dateien.textTeilen(context, teilText(termin, daten), titel = termin.titel)
            onFertig()
        })
        if (onSeite != null) {
            add(Weg(Symbole.Post, "Einladungskarte") {
                Einladungskarte.oeffnen(termin)
                onFertig()
                onSeite()
            })
        }
        add(Weg(Symbole.QrCode, "QR-Code") { seite = TeilenSeite.QR })
        // Automatische Geburtstage der Personen sind kein eigener Termin
        if (onSeite != null && termin.geburtstagVon == null) {
            add(Weg(Symbole.Datei, "Kalenderdatei") {
                TerminAuswahl.oeffnen(termin.id)
                onFertig()
                onSeite()
            })
        }
        // Nur eigene Termine: bei anderen Familien gehören die Antworten dorthin
        if (onSeite != null && !daten.beispiel && termin.familie == null && termin.geburtstagVon == null) {
            add(Weg(Symbole.Haken, WER_KOMMT_TITEL) {
                WerKommt.oeffnen(termin)
                onFertig()
                onSeite()
            })
        }
    }

    AnimatedContent(
        targetState = seite,
        transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
        label = "Teilen",
        modifier = modifier,
    ) { zeigen ->
        if (zeigen == TeilenSeite.QR) {
            QrSeite(termin, daten, onZurueck = { seite = TeilenSeite.WEGE })
        } else if (zeigen == TeilenSeite.GRUPPEN && gruppen != null) {
            BackHandler { seite = TeilenSeite.WEGE }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Kopf("Auch zeigen in", termin) { seite = TeilenSeite.WEGE }
                GruppenInhalt(gruppen)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Kopf("Teilen", termin)
                // Sehr große Schrift: eine Kachel pro Reihe, sonst passen die Namen nicht
                val spalten = if (LocalDensity.current.fontScale > 1.5f) 1 else 2
                wege.chunked(spalten).forEach { reihe ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        reihe.forEach { TeilenKachel(it.symbol, it.titel, Modifier.weight(1f), it.onClick) }
                        if (reihe.size < spalten) Spacer(Modifier.weight(1f))
                    }
                }
                // Weitere eigene Gruppen auf diesem Handy
                if (gruppen != null) TeilenZeile(Symbole.Familie, "Auch zeigen in", gruppenStand(gruppen.gruppen)) { seite = TeilenSeite.GRUPPEN }
            }
        }
    }
}

@Composable
private fun Kopf(titel: String, termin: Termin, onZurueck: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        if (onZurueck != null) {
            IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(titel, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(
                "${termin.titel} · ${tag.format(termin.beginn)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TeilenKachel(symbol: ImageVector, titel: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val form = MaterialTheme.shapes.large
    val haptik = rememberHaptik()
    Surface(
        onClick = { haptik.tippen(); onClick() },
        shape = form,
        color = kartenFarbe(),
        modifier = modifier.weicherSchatten(form, 3.dp),
    ) {
        Column(
            Modifier.heightIn(min = 96.dp).padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            KnopfText(titel, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Zeile über die ganze Breite unter den Kacheln, mit dem jetzigen [stand] darunter. */
@Composable
internal fun TeilenZeile(symbol: ImageVector, titel: String, stand: String, onClick: () -> Unit) {
    val form = MaterialTheme.shapes.large
    val haptik = rememberHaptik()
    Surface(
        onClick = { haptik.tippen(); onClick() },
        shape = form,
        color = kartenFarbe(),
        modifier = Modifier.fillMaxWidth().weicherSchatten(form, 3.dp),
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleSmall)
                Text(stand, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Symbole.Weiter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Was im QR-Code steht. Geburtstage jedes Jahr und ohne das Alter von diesem Jahr. */
internal fun qrText(termin: Termin, daten: Kalenderdaten): String {
    val name = termin.geburtstagName ?: termin.geburtstagVon?.let { daten.person(it)?.name } ?: return Ics.qr(termin)
    return Ics.qr(termin.copy(titel = "Geburtstag $name", wiederholung = Wiederholung.JAEHRLICH))
}

@Composable
private fun QrSeite(termin: Termin, daten: Kalenderdaten, onZurueck: () -> Unit) {
    BackHandler(onBack = onZurueck)
    HellerBildschirm()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Kopf("Zum Scannen zeigen", termin, onZurueck)
        // Immer Weiß, auch im Dunkeln: das lesen alle Kameras am sichersten
        Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().background(Color.White, MaterialTheme.shapes.large).padding(22.dp)) {
            QrCode(
                remember(termin, daten) { qrText(termin, daten) },
                Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "QR-Code mit dem Termin" },
            )
        }
        Text(
            if (termin.ort != null) "Scannen mit der Handykamera oder in FamilienZeit. Im Code stehen nur Titel, Zeit und Ort."
            else "Scannen mit der Handykamera oder in FamilienZeit. Im Code stehen nur Titel und Zeit.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
