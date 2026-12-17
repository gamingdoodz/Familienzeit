package de.gamingdoodz.familienzeit.ui.theme

import android.os.Build
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Farben vom Hintergrundbild gibt es erst ab Android 12. */
val hintergrundFarbenMoeglich: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun FamilienZeitTheme(
    dunkel: Boolean,
    /** Gewähltes Design (Farben, Schrift, Ecken, Terminstil). */
    design: Design = Design.STANDARD,
    hintergrundFarben: Boolean = false,
    /** Schriftgröße der App zusätzlich zur Handy-Einstellung (1 = wie Handy). */
    schrift: Float = 1f,
    content: @Composable () -> Unit,
) {
    val werte = design.werte
    val farben = if (hintergrundFarben && hintergrundFarbenMoeglich) {
        val context = LocalContext.current
        if (dunkel) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        werte.schema(dunkel)
    }
    MaterialTheme(
        colorScheme = farben,
        typography = werte.schrift,
        shapes = werte.formen,
    ) {
        // Text ohne eigene Farbe soll auch außerhalb von Flächen (z. B. Willkommen) lesbar sein, gerade im Dunkeln.
        val dichte = LocalDensity.current
        CompositionLocalProvider(
            LocalContentColor provides farben.onSurface,
            LocalDesign provides werte,
            LocalDensity provides if (schrift == 1f) dichte else Density(dichte.density, dichte.fontScale * schrift),
            content = content,
        )
    }
}
