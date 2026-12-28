package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.ui.gruss.Anlass
import de.gamingdoodz.familienzeit.ui.gruss.Design
import de.gamingdoodz.familienzeit.ui.gruss.Karte
import de.gamingdoodz.familienzeit.ui.gruss.festbild
import de.gamingdoodz.familienzeit.ui.jahreszeit.Zart
import de.gamingdoodz.familienzeit.ui.jahreszeit.landschaft
import de.gamingdoodz.familienzeit.ui.theme.HellesSchema
import de.gamingdoodz.familienzeit.ui.theme.Jahreszeit
import java.time.LocalDate
import kotlin.math.max

// Bilder der Druckvorlagen: die gezeichneten Landschaften der App und die Zeichnungen der Grußkarten, alles eigene Bilder.

/** Passend zum Monat. Ostern und Fasching liegen jedes Jahr anders, ihr Monat richtet sich danach. */
internal fun jahreszeitFuer(monat: LocalDate): Jahreszeit {
    val ostern = Feiertage.ostern(monat.year)
    return when {
        monat.month == ostern.month -> Jahreszeit.OSTERN
        monat.month == ostern.minusDays(48).month -> Jahreszeit.KARNEVAL
        else -> when (monat.monthValue) {
            1, 2 -> Jahreszeit.WINTER
            3, 4, 5 -> Jahreszeit.FRUEHLING
            6, 7, 8 -> Jahreszeit.SOMMER
            10 -> Jahreszeit.HALLOWEEN
            12 -> Jahreszeit.WEIHNACHTEN
            else -> Jahreszeit.HERBST
        }
    }
}

/** Kräftige Farbe für Überschriften und Linien, passend zum Bild. */
internal fun akzent(j: Jahreszeit): Color = when (j) {
    Jahreszeit.FRUEHLING -> Color(0xFF9C2F63)
    Jahreszeit.SOMMER -> Color(0xFF125E85)
    Jahreszeit.HERBST -> Color(0xFF8A4310)
    Jahreszeit.WINTER -> Color(0xFF24477E)
    Jahreszeit.GEBURTSTAG -> Color(0xFF156B63)
    Jahreszeit.KARNEVAL -> Color(0xFF5B2C8F)
    Jahreszeit.VALENTINSTAG -> Color(0xFFA8234F)
    Jahreszeit.OSTERN -> Color(0xFF54368F)
    Jahreszeit.HALLOWEEN -> Color(0xFF6A3208)
    Jahreszeit.WEIHNACHTEN -> Color(0xFF1C5C3A)
    Jahreszeit.SILVESTER -> Color(0xFF2C3A86)
}

/** In der App müssen die Bilder hinter Text zurücktreten, auf Papier steht der Text auf weißen Feldern: dort volle Farben. */
private val KRAEFTIG = HellesSchema.copy(surface = Color.White, onSurface = Color.White, onSurfaceVariant = Color.White, primary = Color.White)

/** Landschaft über das ganze Blatt, [oben] ist die Höhe der Kopfzeile. */
internal fun DrawScope.landschaftsBild(j: Jahreszeit, blatt: Size, oben: Float) {
    val canvas: Canvas = drawContext.canvas
    // Eigene Dichte, damit Hügel und Bäume zum Blatt passen und nicht zum Bildschirm
    CanvasDrawScope().draw(Density(blatt.width / if (blatt.width > blatt.height) 700f else 480f), layoutDirection, canvas, blatt) {
        val farben = Zart(KRAEFTIG)
        landschaft(j, farben, oben)
    }
    // Im Winter ist der Himmel sonst leer: ein paar Flocken neben der Überschrift
    if (j == Jahreszeit.WINTER || j == Jahreszeit.WEIHNACHTEN) {
        val r = oben * 0.13f
        flocke(Offset(blatt.width * 0.17f, oben * 0.24f), r * 0.8f)
        flocke(Offset(blatt.width * 0.86f, oben * 0.34f), r)
        flocke(Offset(blatt.width * 0.95f, oben * 0.68f), r * 0.65f)
        listOf(0.05f to 0.2f, 0.24f to 0.7f, 0.79f to 0.72f, 0.92f to 0.14f).forEach { (x, y) ->
            drawCircle(FLOCKE, r * 0.2f, Offset(blatt.width * x, oben * y))
        }
    }
}

private val FLOCKE = Color(0xFF86B4E0)

private fun DrawScope.flocke(mitte: Offset, r: Float) {
    val dick = r * 0.14f
    for (i in 0 until 6) rotate(i * 60f + 12f, mitte) {
        drawLine(FLOCKE, mitte, Offset(mitte.x, mitte.y - r), dick, StrokeCap.Round)
        for (seite in listOf(-1, 1)) drawLine(FLOCKE, Offset(mitte.x, mitte.y - r * 0.55f), Offset(mitte.x + seite * r * 0.27f, mitte.y - r * 0.82f), dick, StrokeCap.Round)
    }
}

/** Zeichnungen der Monate im Jahreskalender. */
private val MONATSBILDER = listOf(
    Design.PINGUINE, Design.KATER, Design.VOEGEL, Design.OSTERHASE, Design.STRAUSS, Design.BALLONFAHRT,
    Design.WAL, Design.STRAND, Design.BERGE, Design.KUERBIS, Design.EULE, Design.WINTERDORF,
)

/** Bei diesen Karten steht der Text oben und das Bild unten, bei allen anderen umgekehrt. */
private val BILD_UNTEN = setOf(Design.STRAND, Design.KUERBIS, Design.WINTERDORF)

/** Bild des Monats (1 bis 12), 0 = Deckblatt. Die Zeichnung füllt [feld], abgeschnitten wird der Teil für den Kartentext. */
internal fun DrawScope.monatsZeichnung(monat: Int, feld: Rect) {
    val design = if (monat == 0) Design.REGENBOGEN else MONATSBILDER[monat - 1]
    val karte = Karte(design, "", "", "", anlass = Anlass.DANKE)
    val s = max(feld.width / 400f, feld.height / 500f)
    val y = if (design in BILD_UNTEN) feld.bottom - 500f * s else feld.top
    clipRect(feld.left, feld.top, feld.right, feld.bottom) {
        withTransform({ translate(feld.left + (feld.width - 400f * s) / 2, y); scale(s, s, Offset.Zero); clipRect(0f, 0f, 400f, 500f) }) { festbild(karte, 0f) }
    }
}

/** Foto füllt [feld]; was übersteht, fällt weg, bei hohen Fotos eher unten (oben sind meist die Gesichter). */
internal fun DrawScope.fotoFuellen(bild: ImageBitmap, feld: Rect) {
    val s = max(feld.width / bild.width, feld.height / bild.height)
    val b = (feld.width / s).toInt().coerceIn(1, bild.width)
    val h = (feld.height / s).toInt().coerceIn(1, bild.height)
    withTransform({ translate(feld.left, feld.top); scale(feld.width / b, feld.height / h, Offset.Zero) }) {
        drawImage(
            bild, IntOffset((bild.width - b) / 2, ((bild.height - h) * 0.3f).toInt()), IntSize(b, h),
            IntOffset.Zero, IntSize(b, h), filterQuality = FilterQuality.High,
        )
    }
}

/** Kleine Torte vor Geburtstagen, [b] breit, [x]/[y] links oben. */
internal fun DrawScope.kleineTorte(x: Float, y: Float, b: Float) {
    drawRoundRect(Color(0xFFF2B27C), Offset(x, y + b * 0.52f), Size(b, b * 0.46f), CornerRadius(b * 0.1f))
    drawRoundRect(Color(0xFFE5658F), Offset(x, y + b * 0.4f), Size(b, b * 0.26f), CornerRadius(b * 0.12f))
    drawLine(Color(0xFF4C86D9), Offset(x + b / 2, y + b * 0.4f), Offset(x + b / 2, y + b * 0.2f), b * 0.1f, StrokeCap.Round)
    drawOval(Color(0xFFF4A62A), Offset(x + b * 0.42f, y - b * 0.04f), Size(b * 0.16f, b * 0.22f))
}
