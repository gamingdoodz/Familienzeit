package de.gamingdoodz.familienzeit.ui.theme

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

/** Kleiner wird das Design nie, sonst sind Knöpfe kaum noch zu treffen (48 dp werden so groß wie 38). */
const val KLEINSTES_DESIGN = 0.8f

/**
 * Wie groß Abstände, Karten, Symbole und Knöpfe sind (1 = wie immer): Ist die Schrift in der App oder am Handy klein
 * gestellt, schrumpft alles mit, damit mehr auf den Bildschirm passt. „Klein“ in der App wirkt auch, wenn die
 * Handyschrift groß ist. Bei großer Schrift bleibt das Design, wie es ist.
 */
fun designFaktor(handy: Float, app: Float): Float = (minOf(handy, 1f) * minOf(app, 1f)).coerceAtLeast(KLEINSTES_DESIGN)

@Immutable
private data class Kleiner(val dichte: Density, val fenster: Configuration)

private val LocalKleiner = staticCompositionLocalOf<Kleiner?> { null }

/**
 * Alles in [inhalt] um [faktor] kleiner, auch der Text (1 = wie immer); [schrift] ist die Vergrößerung, die zusätzlich
 * nur für Text gilt. Der Platz zählt dann als entsprechend größer ([Kleiner.fenster]).
 * [inhalt] steht immer an derselben Stelle, ohne Verzweigung: sonst finge die App beim Umstellen der Schrift von vorn an.
 */
@Composable
internal fun Designgroesse(faktor: Float, schrift: Float, inhalt: @Composable () -> Unit) {
    val dichte = LocalDensity.current
    val fenster = LocalConfiguration.current
    val neu = remember(dichte, fenster, faktor, schrift) {
        Kleiner(
            if (faktor == 1f && schrift == dichte.fontScale) dichte else Density(dichte.density * faktor, schrift),
            if (faktor == 1f) fenster else Configuration(fenster).apply {
                screenWidthDp = (fenster.screenWidthDp / faktor).roundToInt()
                screenHeightDp = (fenster.screenHeightDp / faktor).roundToInt()
                smallestScreenWidthDp = (fenster.smallestScreenWidthDp / faktor).roundToInt()
            },
        )
    }
    CompositionLocalProvider(
        LocalKleiner provides neu.takeIf { faktor < 1f },
        LocalDensity provides neu.dichte,
        LocalConfiguration provides neu.fenster,
        content = inhalt,
    )
}

/**
 * Für eigene Fenster (Dialoge, Blätter, Menüs): Compose setzt dort die Größe des Handys wieder ein.
 * Die Bausteine in Fensterteile.kt machen das schon. Ab „Normal“ bleibt es bei der Größe des Handys.
 */
@Composable
internal fun Mitschrumpfen(inhalt: @Composable () -> Unit) {
    val kleiner = LocalKleiner.current
    CompositionLocalProvider(
        LocalDensity provides (kleiner?.dichte ?: LocalDensity.current),
        LocalConfiguration provides (kleiner?.fenster ?: LocalConfiguration.current),
        content = inhalt,
    )
}
