package de.gamingdoodz.familienzeit.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.einstellungen.EinstellungenBildschirm
import de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.KalenderBildschirm
import de.gamingdoodz.familienzeit.ui.termin.NeuerTerminBildschirm
import de.gamingdoodz.familienzeit.ui.theme.Bewegung

@Composable
fun FamilienZeitApp(einstellungen: Einstellungen) {
    val navigator = rememberNavigator()
    BackHandler(enabled = navigator.kannZurueck) { navigator.zurueck() }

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
            Ziel.FAMILIE -> FamilieBildschirm(onZurueck = navigator::zurueck)
            Ziel.EINSTELLUNGEN -> EinstellungenBildschirm(einstellungen, onZurueck = navigator::zurueck)
        }
    }
}
