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
fun lesbarUnter(farbe: Color, text: Color, min: Float = 4.5f): Color {
    val ziel = if (text.luminance() > 0.5f) Color.Black else Color.White
    var f = farbe
    var i = 0
    while (kontrast(f, text) < min && i < 30) { f = lerp(f, ziel, 0.08f); i++ }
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
fun terminFarben(farbe: Color, kraeftig: Boolean = false, grund: Color = kartenFarbe(), vorbei: Boolean = false): TerminFarben =
    terminFarbenFuer(LocalDesign.current.stil, istDunkel(), MaterialTheme.colorScheme, farbe, kraeftig, grund, vorbei)

/** Wie [terminFarben], ohne Compose (für Tests: alle Designs und Personenfarben prüfen). */
fun terminFarbenFuer(
    stil: TerminStil,
    dunkel: Boolean,
    schema: androidx.compose.material3.ColorScheme,
    farbe: Color,
    kraeftig: Boolean = false,
    grund: Color,
    /**
     * Vergangene Termine werden etwas durchsichtig gezeichnet (VORBEI_ALPHA). Damit sie trotzdem
     * gut lesbar bleiben, bekommen sie vorher etwas mehr Kontrast.
     */
    vorbei: Boolean = false,
): TerminFarben {
    val min = if (vorbei) VORBEI_KONTRAST else 4.5f
    return when (stil) {
        TerminStil.SANFT -> {
            val flaeche = farbe.copy(alpha = if (kraeftig) 0.26f else 0.16f).compositeOver(grund)
            TerminFarben(flaeche, lesbarAuf(schema.onSurface, flaeche, min), lesbarAuf(schema.onSurfaceVariant, flaeche, min), true)
        }
        TerminStil.LINIE -> {
            val flaeche = if (kraeftig) farbe.copy(alpha = 0.12f).compositeOver(grund) else Color.Transparent
            val unten = flaeche.compositeOver(grund)
            TerminFarben(flaeche, lesbarAuf(schema.onSurface, unten, min), lesbarAuf(schema.onSurfaceVariant, unten, min), true, bildRand = grund)
        }
        TerminStil.KRAEFTIG -> {
            val roh = farbe.copy(alpha = if (dunkel) (if (kraeftig) 0.42f else 0.32f) else (if (kraeftig) 0.36f else 0.26f)).compositeOver(grund)
            // Dunkel: helle Personenfarben (Gelb) nur so kräftig, dass die helle Schrift lesbar bleibt
            val flaeche = if (dunkel) lesbarUnter(roh, schema.onSurface, min) else roh
            val text = lesbarAuf(if (dunkel) schema.onSurface else lerp(farbe, Color.Black, 0.5f), flaeche, maxOf(min, 4.5f))
            // Leiser Text (Uhrzeit, Ort) mit etwas Transparenz, aber weiterhin gut lesbar
            TerminFarben(flaeche, text, leiserText(text, flaeche, 0.85f, min), false)
        }
        TerminStil.VOLL -> {
            // Voll gefüllt: hell kräftige Farbe mit weißer Schrift, dunkel sanfte Farbe mit dunkler Schrift
            val text = if (dunkel) Color(0xFF14102A) else Color.White
            // Vorbei: die volle Fläche wird beim Durchsichtigmachen deutlich heller, darum noch etwas mehr Abstand
            val flaeche = lesbarUnter(if (dunkel) lerp(grund, farbe, 0.8f) else farbe, text, if (vorbei) min + 1.5f else min)
            TerminFarben(flaeche, text, leiserText(text, flaeche, 0.9f, min), false, bildRand = text)
        }
    }
}

/** Kontrast, den vergangene Termine vor dem Durchsichtigmachen brauchen, damit danach noch 4,5 : 1 bleiben. */
const val VORBEI_KONTRAST = 7.5f

/** [text] mit Transparenz [alpha] auf [flaeche], aber nie unter 4,5 : 1 (sonst weniger durchsichtig). */
private fun leiserText(text: Color, flaeche: Color, alpha: Float, min: Float = 4.5f): Color {
    // Vergangene Termine werden schon als Ganzes blasser: dort keine zusätzliche Transparenz
    if (min > 4.5f) return text
    var a = alpha
    while (a < 1f && kontrast(text.copy(alpha = a).compositeOver(flaeche), flaeche) < min) a += 0.05f
    return text.copy(alpha = a.coerceAtMost(1f))
}

/** Textfarbe [text] so anpassen, dass sie auf [flaeche] mindestens 4,5 : 1 erreicht. */
fun lesbarAuf(text: Color, flaeche: Color, min: Float = 4.5f): Color {
    if (kontrast(text, flaeche) >= min) return text
    // Erst in die eigene Richtung (heller Text heller, dunkler dunkler), so bleibt der Farbton erhalten
    val eigene = if (text.luminance() > flaeche.luminance()) Color.White else Color.Black
    var t = text
    var i = 0
    while (kontrast(t, flaeche) < min && i < 30) { t = lerp(t, eigene, 0.15f); i++ }
    if (kontrast(t, flaeche) >= min) return t
    // Reicht das nicht, die andere Richtung (z. B. dunkle Schrift auf heller Fläche)
    val andere = if (eigene == Color.White) Color.Black else Color.White
    return if (kontrast(andere, flaeche) > kontrast(t, flaeche)) andere else t
}
