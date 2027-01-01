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
    /** Mehr Kontrast (Einstellung in der App); die Handy-Einstellung „Kontrast“ (Android 14+) zählt auch. */
    mehrKontrast: Boolean = false,
    /** Schriftgröße der App zusätzlich zur Handy-Einstellung (1 = wie Handy). */
    schrift: Float = 1f,
    content: @Composable () -> Unit,
) {
    val werte = design.werte
    val context = LocalContext.current
    val grundFarben = if (hintergrundFarben && hintergrundFarbenMoeglich) {
        if (dunkel) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        werte.schema(dunkel)
    }
    val farben = if (mehrKontrast || handyWillMehrKontrast(context)) mitMehrKontrast(grundFarben) else grundFarben
    MaterialTheme(
        colorScheme = farben,
        typography = werte.schrift,
        shapes = werte.formen,
    ) {
        // Text ohne eigene Farbe soll auch außerhalb von Flächen (z. B. Willkommen) lesbar sein, gerade im Dunkeln.
        val dichte = LocalDensity.current
        val groesse = appSchrift(dichte.fontScale, schrift)
        CompositionLocalProvider(LocalContentColor provides farben.onSurface, LocalDesign provides werte) {
            val design = designFaktor(dichte.fontScale, schrift)
            when {
                // Kleine Schrift: das ganze Design schrumpft mit
                design < 1f -> KleineresDesign(design, groesse / design, content)
                schrift == 1f -> content()
                else -> CompositionLocalProvider(LocalDensity provides Density(dichte.density, groesse), content = content)
            }
        }
    }
}

/**
 * Schriftgröße der App zusätzlich zur Handy-Einstellung, aber zusammen höchstens 200 %
 * (sonst passt bei großer Handyschrift plus „Sehr groß“ kaum noch etwas auf den Bildschirm).
 * Ist die Handyschrift selbst schon größer, bleibt sie, wie sie ist.
 */
fun appSchrift(handy: Float, faktor: Float): Float =
    if (faktor <= 1f) handy * faktor else minOf(handy * faktor, maxOf(handy, 2f))

/** Handy-Einstellung „Kontrast“ (Android 14+) auf mittel oder hoch? */
fun handyWillMehrKontrast(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < 34) return false
    val ui = context.getSystemService(android.app.UiModeManager::class.java) ?: return false
    return ui.contrast >= 0.5f
}

/** Leise Texte so deutlich wie normaler Text, Ränder kräftiger (Schalter, Felder, Karten im Design „Klar“). */
fun mitMehrKontrast(s: androidx.compose.material3.ColorScheme): androidx.compose.material3.ColorScheme = s.copy(
    onSurfaceVariant = s.onSurface,
    outline = s.onSurfaceVariant,
    outlineVariant = s.outline,
)
