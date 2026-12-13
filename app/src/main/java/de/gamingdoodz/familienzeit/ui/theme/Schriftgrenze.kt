package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Begrenzt die Schriftvergrößerung des Handys für enge Stellen (Monatsraster, Datumsspalte),
 * damit dort nichts abgeschnitten wird. Überall sonst wächst die Schrift voll mit.
 */
@Composable
fun BegrenzteSchrift(max: Float = 1.3f, inhalt: @Composable () -> Unit) {
    val dichte = LocalDensity.current
    if (dichte.fontScale <= max) {
        inhalt()
    } else {
        CompositionLocalProvider(LocalDensity provides Density(dichte.density, max), content = inhalt)
    }
}
