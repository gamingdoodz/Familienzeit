package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ist gerade der dunkle Modus aktiv? */
@Composable
@ReadOnlyComposable
fun istDunkel(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** Farbe für Karten: hell reines Weiß auf dem warmen Hintergrund, dunkel eine Stufe heller als der Grund. */
@Composable
@ReadOnlyComposable
fun kartenFarbe(): Color =
    if (istDunkel()) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

/**
 * Weicher, kaum sichtbarer Schatten unter Karten (wie Papier auf dem Tisch).
 * Im Dunkeln ohne Schatten, dort trägt die hellere Fläche.
 */
@Composable
fun Modifier.weicherSchatten(form: Shape, hoehe: Dp = 6.dp): Modifier =
    if (istDunkel()) this else shadow(
        elevation = hoehe,
        shape = form,
        clip = false,
        ambientColor = Color(0xFF1F3B35).copy(alpha = 0.10f),
        spotColor = Color(0xFF1F3B35).copy(alpha = 0.14f),
    )
