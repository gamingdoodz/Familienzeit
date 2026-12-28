package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import de.gamingdoodz.familienzeit.ui.theme.Fredoka
import de.gamingdoodz.familienzeit.ui.theme.Inter
import de.gamingdoodz.familienzeit.ui.theme.Jahreszeit
import de.gamingdoodz.familienzeit.ui.theme.Pacifico
import java.time.LocalDate

/** Aussehen der gedruckten Blätter, für jede Vorlage wählbar. Alle Bilder sind für die App gezeichnet. */
enum class Druckdesign(val titel: String) {
    JAHRESZEIT("Jahreszeiten"),
    TIERE("Tierfreunde"),
    BLUMEN("Blumen"),
    AQUARELL("Aquarell"),
    MEER("Unter Wasser"),
    WELTALL("Weltall"),
    EDEL("Edel"),
    MODERN("Modern"),

    /** Ohne Bild, spart Tinte. */
    SCHLICHT("Schlicht"),
}

/** Freie Streifen um die Tabelle: [oben] endet die Kopfzeile, [unten] ist die Höhe unter der Tabelle. */
internal class Flaeche(val blatt: Size, val oben: Float, val unten: Float, val monat: LocalDate) {
    val boden: Float get() = blatt.height
    /** Maß für alles, was unten steht: füllt den freien Streifen, auch wenn er schmal ist. */
    val u: Float get() = (unten / 62f).coerceIn(0.5f, 1.25f)
}

/** Farbe für Überschrift, Linien und Köpfe der Tabelle. */
internal fun Druckdesign.akzent(monat: LocalDate): Color = when (this) {
    Druckdesign.JAHRESZEIT, Druckdesign.SCHLICHT -> akzent(jahreszeitFuer(monat))
    Druckdesign.TIERE -> listOf(0xFF3F5E7A, 0xFF3F5E7A, 0xFF4E6B32, 0xFF4E6B32, 0xFF4E6B32, 0xFF9A4F1E, 0xFF9A4F1E, 0xFF9A4F1E, 0xFF7A4425, 0xFF7A4425, 0xFF7A4425, 0xFF3F5E7A)[monat.monthValue - 1].let { Color(it) }
    Druckdesign.BLUMEN -> Color(0xFF8E3558)
    Druckdesign.AQUARELL -> Color(AQUARELL_FARBEN[monat.monthValue - 1][2])
    Druckdesign.MEER -> Color(0xFF0B5A73)
    Druckdesign.WELTALL -> Color(0xFF3B2F7E)
    Druckdesign.EDEL -> Color(0xFF4A4436)
    Druckdesign.MODERN -> Color(0xFF1F2A44)
}

internal class Titelstil(val schrift: FontFamily, val dicke: FontWeight, val farbe: Color, val schein: Color?, val gross: Float = 0.6f, val gesperrt: Boolean = false)

internal fun Druckdesign.titelstil(akzent: Color): Titelstil = when (this) {
    Druckdesign.JAHRESZEIT, Druckdesign.BLUMEN, Druckdesign.AQUARELL -> Titelstil(Pacifico, FontWeight.Normal, akzent, Color.White)
    Druckdesign.TIERE -> Titelstil(Fredoka, FontWeight.SemiBold, akzent, Color(0xFFFFFAF0), 0.66f)
    Druckdesign.MEER -> Titelstil(Fredoka, FontWeight.SemiBold, akzent, Color.White, 0.66f)
    Druckdesign.WELTALL -> Titelstil(Fredoka, FontWeight.SemiBold, Color.White, null, 0.66f)
    Druckdesign.EDEL -> Titelstil(Inter, FontWeight.Normal, akzent, null, 0.44f, gesperrt = true)
    Druckdesign.MODERN -> Titelstil(Inter, FontWeight.ExtraBold, akzent, null, 0.58f)
    Druckdesign.SCHLICHT -> Titelstil(Pacifico, FontWeight.Normal, akzent, null)
}

/** Wie stark die weißen Felder das Bild dahinter verdecken. */
internal val Druckdesign.deckung: Float
    get() = when (this) {
        Druckdesign.JAHRESZEIT -> 0.93f
        Druckdesign.WELTALL, Druckdesign.MODERN, Druckdesign.TIERE, Druckdesign.BLUMEN -> 1f
        else -> 0.96f
    }

/** Bild hinter Tabelle und Überschrift. */
internal fun DrawScope.hintergrund(design: Druckdesign, f: Flaeche, j: Jahreszeit) = when (design) {
    Druckdesign.JAHRESZEIT -> landschaftsBild(j, f.blatt, f.oben)
    Druckdesign.TIERE -> tierwiese(f)
    Druckdesign.BLUMEN -> blumen(f)
    Druckdesign.AQUARELL -> aquarell(f)
    Druckdesign.MEER -> meer(f)
    Druckdesign.WELTALL -> weltall(f)
    Druckdesign.EDEL -> edel(f)
    Druckdesign.MODERN -> modern(f)
    Druckdesign.SCHLICHT -> Unit
}

/** Was über den Rand der Tabelle greift, nach ihr gezeichnet. */
internal fun DrawScope.vordergrund(design: Druckdesign, f: Flaeche, tabelle: Rect) {
    if (design == Druckdesign.TIERE) tierPfoten(f, tabelle)
}

/** Mitte der beiden Tiere, die über die Tabelle schauen. */
internal fun Flaeche.gucker(links: Boolean) = Offset(blatt.width * if (links) 0.13f else 0.87f, oben)
