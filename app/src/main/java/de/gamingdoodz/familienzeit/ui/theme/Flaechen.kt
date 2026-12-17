package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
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
 * Im Dunkeln ohne Schatten, dort trägt die hellere Fläche. Flache Designs („Klar“) zeigen statt Schatten einen feinen Rand.
 */
@Composable
fun Modifier.weicherSchatten(form: Shape, hoehe: Dp = 6.dp): Modifier {
    val schatten = LocalDesign.current.schatten
    return when {
        schatten == null -> border(1.dp, MaterialTheme.colorScheme.outlineVariant, form)
        istDunkel() -> this
        else -> shadow(
            elevation = hoehe,
            shape = form,
            clip = false,
            ambientColor = schatten.copy(alpha = 0.10f),
            spotColor = schatten.copy(alpha = 0.14f),
        )
    }
}

/** Kontrast zweier Farben nach WCAG (1 bis 21). */
fun kontrast(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return if (la > lb) la / lb else lb / la
}

/** Farbe so weit abdunkeln (hell) oder aufhellen (dunkel), bis Text in [text] darauf gut lesbar ist (mind. 4,5 : 1). */
fun lesbarUnter(farbe: Color, text: Color): Color {
    val ziel = if (text.luminance() > 0.5f) Color.Black else Color.White
    var f = farbe
    var i = 0
    while (kontrast(f, text) < 4.5f && i < 20) { f = lerp(f, ziel, 0.08f); i++ }
    return f
}

/**
 * Wie ein Termin in der Personenfarbe aussieht: Fläche, Text darauf, ob ein Farbstreifen dazu gehört
 * und welcher Rand um Personenbilder darauf passt.
 */
class TerminFarben(val flaeche: Color, val text: Color, val leise: Color, val streifen: Boolean, val bildRand: Color = flaeche)

/**
 * Farben eines Termins je nach Design. [kraeftig] für ganztägige Termine (etwas mehr Farbe).
 * Alle Kombinationen halten mindestens 4,5 : 1 Kontrast für den Text.
 */
@Composable
@ReadOnlyComposable
fun terminFarben(farbe: Color, kraeftig: Boolean = false, grund: Color = kartenFarbe()): TerminFarben {
    val dunkel = istDunkel()
    val schema = MaterialTheme.colorScheme
    return when (LocalDesign.current.stil) {
        TerminStil.SANFT -> TerminFarben(
            farbe.copy(alpha = if (kraeftig) 0.26f else 0.16f).compositeOver(grund),
            schema.onSurface, schema.onSurfaceVariant, true,
        )
        TerminStil.LINIE -> TerminFarben(
            if (kraeftig) farbe.copy(alpha = 0.12f).compositeOver(grund) else Color.Transparent,
            schema.onSurface, schema.onSurfaceVariant, true, bildRand = grund,
        )
        TerminStil.KRAEFTIG -> {
            val flaeche = farbe.copy(alpha = if (dunkel) (if (kraeftig) 0.42f else 0.32f) else (if (kraeftig) 0.36f else 0.26f)).compositeOver(grund)
            val text = if (dunkel) schema.onSurface else lesbarAuf(lerp(farbe, Color.Black, 0.5f), flaeche)
            TerminFarben(flaeche, text, text.copy(alpha = 0.85f), false)
        }
        TerminStil.VOLL -> {
            // Voll gefüllt: hell kräftige Farbe mit weißer Schrift, dunkel sanfte Farbe mit dunkler Schrift
            val text = if (dunkel) Color(0xFF14102A) else Color.White
            val flaeche = lesbarUnter(if (dunkel) lerp(grund, farbe, 0.8f) else farbe, text)
            TerminFarben(flaeche, text, text.copy(alpha = 0.9f), false, bildRand = text)
        }
    }
}

/** Textfarbe [text] so anpassen, dass sie auf [flaeche] mindestens 4,5 : 1 erreicht. */
private fun lesbarAuf(text: Color, flaeche: Color): Color {
    var t = text
    var i = 0
    while (kontrast(t, flaeche) < 4.5f && i < 20) { t = lerp(t, Color.Black, 0.1f); i++ }
    return t
}
