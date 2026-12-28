package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.LocalDate
import java.time.LocalTime

/**
 * Zweite Spalte neben dem Kalender (Tablet quer, große Bildschirme).
 * Angetippter Termin: seine Details, ohne dass ein Blatt den Kalender verdeckt.
 * Sonst „Agenda“: die nächsten Termine (in der Ansicht „Alle“ ein kurzer Hinweis, die Liste steht ja schon links).
 */
@Composable
fun Seitenspalte(
    termin: Termin?,
    daten: Kalenderdaten,
    heute: LocalDate,
    jetzt: LocalTime,
    zeigtAlle: Boolean,
    onTermin: (Termin) -> Unit,
    onSchliessen: () -> Unit,
    onBearbeiten: ((Auftrag) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Erster Tag der Liste. Später als heute heißt sie „Danach“ (neben der Tagesansicht, damit nichts doppelt steht). */
    ab: LocalDate = heute,
    /** Abstand zu den Systemleisten halten (nicht nötig, wenn die Spalte unter der Kopfzeile sitzt). */
    mitRand: Boolean = true,
) {
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.extraLarge
    val grund = schema.surfaceContainer
    Box(
        modifier
            .width(400.dp)
            .fillMaxHeight()
            .then(
                if (mitRand) Modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom))
                else Modifier,
            )
            .padding(top = if (mitRand) 12.dp else 4.dp, end = 16.dp, bottom = 16.dp)
            .clip(form)
            .background(grund),
    ) {
        AnimatedContent(
            targetState = termin,
            contentKey = { it?.let { t -> t.id + t.beginn } },
            transitionSpec = {
                (fadeIn(Bewegung.weich()) + slideInHorizontally(Bewegung.weich()) { it / 8 })
                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            label = "Seitenspalte",
        ) { t ->
            if (t != null) {
                Column(Modifier.fillMaxSize()) {
                    Kopf("Termin") {
                        IconButton(onClick = onSchliessen) {
                            Icon(Symbole.Schliessen, contentDescription = "Schließen", tint = schema.onSurfaceVariant)
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    ) {
                        TerminDetailsInhalt(
                            t,
                            daten,
                            onBearbeiten,
                            Modifier
                                .weicherSchatten(form, 4.dp)
                                .clip(form)
                                .background(kartenFarbe())
                                .padding(20.dp),
                            onEntfernt = onSchliessen,
                        )
                    }
                }
            } else if (zeigtAlle) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Symbole.Zurueck, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "Tippe links auf einen Termin, dann steht er hier.",
                        style = MaterialTheme.typography.titleMedium,
                        color = schema.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Kopf(if (ab.isAfter(heute)) "Danach" else "Als Nächstes") {}
                    ListenSeite(heute = heute, jetzt = jetzt, daten = daten, onTermin = onTermin, unten = 24.dp, grund = grund, ab = ab)
                }
            }
        }
    }
}

@Composable
private fun Kopf(titel: String, rechts: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Text(
            titel,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        rechts()
    }
}
