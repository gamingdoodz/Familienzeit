package de.gamingdoodz.familienzeit.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.einstellungen.EinstellungenBildschirm
import de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.KalenderBildschirm
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.WillkommenBildschirm
import de.gamingdoodz.familienzeit.ui.termin.NeuerTerminBildschirm
import de.gamingdoodz.familienzeit.ui.theme.Bewegung

@Composable
fun FamilienZeitApp(einstellungen: Einstellungen, konto: Konto) {
    // Erster Start: Begrüßung statt Kalender. Danach nie wieder von selbst.
    AnimatedContent(
        targetState = konto.willkommenErledigt,
        transitionSpec = {
            (fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich(), initialScale = 0.96f))
                .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
        },
        label = "Start",
    ) { erledigt ->
        if (erledigt) {
            Hauptteil(einstellungen, konto)
        } else {
            WillkommenBildschirm(konto, onFertig = {})
        }
    }
}

@Composable
private fun Hauptteil(einstellungen: Einstellungen, konto: Konto) {
    val navigator = rememberNavigator()
    var willkommenStart by rememberSaveable { mutableStateOf(Schritt.START) }
    val zeigeWillkommen = { s: Schritt ->
        willkommenStart = s
        navigator.geheZu(Ziel.WILLKOMMEN)
    }
    BackHandler(enabled = navigator.kannZurueck && navigator.aktuell != Ziel.WILLKOMMEN) { navigator.zurueck() }

    AnimatedContent(
        targetState = navigator.aktuell,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        transitionSpec = {
            val dauer = Bewegung.DAUER
            when {
                // Neuer Termin fährt von unten herein, wie ein Blatt Papier.
                targetState == Ziel.NEUER_TERMIN ->
                    (slideInVertically(Bewegung.weich(dauer)) { it / 3 } + fadeIn(Bewegung.weich(dauer)))
                        .togetherWith(fadeOut(Bewegung.weich(dauer / 2)))
                initialState == Ziel.NEUER_TERMIN ->
                    fadeIn(Bewegung.weich(dauer / 2))
                        .togetherWith(slideOutVertically(Bewegung.weich(dauer)) { it / 3 } + fadeOut(Bewegung.weich(dauer)))
                navigator.vorwaerts ->
                    (slideInHorizontally(Bewegung.weich(dauer)) { it / 4 } + fadeIn(Bewegung.weich(dauer)))
                        .togetherWith(slideOutHorizontally(Bewegung.weich(dauer)) { -it / 4 } + fadeOut(Bewegung.weich(dauer)))
                else ->
                    (slideInHorizontally(Bewegung.weich(dauer)) { -it / 4 } + fadeIn(Bewegung.weich(dauer)))
                        .togetherWith(slideOutHorizontally(Bewegung.weich(dauer)) { it / 4 } + fadeOut(Bewegung.weich(dauer)))
            }
        },
        label = "Bildschirm",
    ) { ziel ->
        when (ziel) {
            Ziel.KALENDER -> KalenderBildschirm(
                onNeuerTermin = { navigator.geheZu(Ziel.NEUER_TERMIN) },
                onFamilie = { navigator.geheZu(Ziel.FAMILIE) },
                onEinstellungen = { navigator.geheZu(Ziel.EINSTELLUNGEN) },
            )
            Ziel.NEUER_TERMIN -> NeuerTerminBildschirm(onSchliessen = navigator::zurueck)
            Ziel.FAMILIE -> FamilieBildschirm(konto, onZurueck = navigator::zurueck, onWillkommen = zeigeWillkommen)
            Ziel.EINSTELLUNGEN -> EinstellungenBildschirm(
                einstellungen,
                konto,
                onZurueck = navigator::zurueck,
                onWillkommen = zeigeWillkommen,
            )
            Ziel.WILLKOMMEN -> WillkommenBildschirm(
                konto,
                start = willkommenStart,
                onFertig = navigator::zurueck,
                onAbbrechen = navigator::zurueck,
            )
        }
    }
}
