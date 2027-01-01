package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.ui.graphics.compositeOver
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.semantics
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorfreude
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import java.time.format.DateTimeFormatter

private val datumVorfreude = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)

/** Farbe des Countdowns: die Person, wenn es genau eine ist, sonst der warme Akzent. */
@Composable
fun vorfreudeFarbe(termin: Termin, daten: Kalenderdaten): Color {
    val personen = daten.personenVon(termin)
    return if (personen.size == 1) farbeVon(personen[0]) else MaterialTheme.colorScheme.tertiary
}

/** Satz für den Bildschirmleser. */
fun vorfreudeBeschreibung(v: Vorfreude, daten: Kalenderdaten): String =
    "Countdown: ${Bildwahl.titel(v.termin, daten)}, ${Countdown.text(v).replaceFirstChar { it.lowercase() }}" +
        if (v.laeuft || v.tage == 0) "" else ", am ${datumVorfreude.format(v.tag)}"

/**
 * Countdowns oben im Kalender: Urlaub, Geburtstage und alles mit Countdown, nächste zuerst.
 * Antippen zeigt den Termin.
 */
@Composable
fun VorfreudeLeiste(liste: List<Vorfreude>, daten: Kalenderdaten, onTermin: (Termin) -> Unit, modifier: Modifier = Modifier) {
    BegrenzteSchrift(1.5f) {
        if (liste.size == 1) {
            val v = liste[0]
            VorfreudeKarte(
                v,
                daten,
                onClick = { onTermin(v.termin) },
                modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().erscheinen(0),
            )
            return@BegrenzteSchrift
        }
        // Der nächste ganz lesbar, die übrigen auf Wunsch darunter: kein seitliches Schieben, nichts abgeschnitten
        var alle by rememberSaveable { mutableStateOf(false) }
        val haptik = rememberHaptik()
        Column(
            modifier.fillMaxWidth().animateContentSize().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VorfreudeKarte(liste[0], daten, onClick = { onTermin(liste[0].termin) }, modifier = Modifier.weight(1f))
                FilledTonalButton(
                    onClick = { haptik.tippen(); alle = !alle },
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = if (alle) "Weniger Countdowns" else "Alle ${liste.size} Countdowns" },
                ) { KnopfText(if (alle) "Weniger" else "Alle ${liste.size}") }
            }
            if (alle) {
                // Viele Countdowns auf kleinem Bildschirm: scrollen, damit der Kalender sichtbar bleibt
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    liste.drop(1).forEach { v -> VorfreudeKarte(v, daten, onClick = { onTermin(v.termin) }, modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@Composable
private fun VorfreudeKarte(v: Vorfreude, daten: Kalenderdaten, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val farbe = vorfreudeFarbe(v.termin, daten)
    val beschreibung = vorfreudeBeschreibung(v, daten)
    val bald = v.tage <= 1
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = farbe.copy(alpha = if (bald) 0.16f else 0.07f).compositeOver(kartenFarbe()),
        modifier = modifier
            .weicherSchatten(MaterialTheme.shapes.large, 3.dp)
            .heightIn(min = 56.dp)
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        ) {
            VorfreudeRing(Bildwahl.fuer(v.termin, daten.vorlagen), v.fortschritt, farbe, 40.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    Bildwahl.titel(v.termin, daten),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    Countdown.text(v),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (MaterialTheme.colorScheme.surface.luminanz() > 0.5f) farbe.abgedunkelt() else farbe,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Bild im Ring, der sich füllt, je näher der Tag kommt. */
@Composable
fun VorfreudeRing(bild: String, fortschritt: Float, farbe: Color, groesse: Dp, staerke: Dp = 3.5.dp) {
    val wert = remember { Animatable(0f) }
    LaunchedEffect(fortschritt) { wert.animateTo(fortschritt, Bewegung.weich(Bewegung.DAUER * 3)) }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(groesse)) {
        Canvas(Modifier.size(groesse)) {
            val s = staerke.toPx()
            val stift = Stroke(width = s, cap = StrokeCap.Round)
            val innen = androidx.compose.ui.geometry.Size(size.width - s, size.height - s)
            val ecke = androidx.compose.ui.geometry.Offset(s / 2, s / 2)
            drawArc(farbe.copy(alpha = 0.18f), 0f, 360f, false, ecke, innen, style = stift)
            drawArc(farbe, -90f, 360f * wert.value, false, ecke, innen, style = stift)
        }
        Bildsymbol(bild, groesse = groesse * 0.5f, farbe = farbe)
    }
}

private fun Color.luminanz(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Personenfarben sind für Schrift auf hellem Grund manchmal zu blass (Gelb): etwas dunkler. */
internal fun Color.abgedunkelt(): Color = Color(red * 0.82f, green * 0.82f, blue * 0.82f, alpha)
