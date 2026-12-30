package de.gamingdoodz.familienzeit.ui.gruss

import android.content.Context
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import de.gamingdoodz.familienzeit.ui.druck.Druckausgabe
import de.gamingdoodz.familienzeit.ui.druck.Papier
import java.io.OutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/** Wie die Karte auf ein Blatt A4 kommt. [quer]: das Blatt liegt quer. */
enum class Kartenblatt(val titel: String, val text: String, val quer: Boolean) {
    FALTEN("Klappkarte", "Blatt in der Mitte falten, innen ist Platz zum Schreiben", true),
    VIER("Vier kleine Karten", "Zum Ausschneiden und Verteilen", false),
    GROSS("Eine große Karte", "Füllt das ganze Blatt", false),
}

/** Druckfenster von Android öffnen. false: dieses Gerät kann nicht drucken. */
fun karteDrucken(context: Context, karte: Karte, schriften: FontFamily.Resolver, blatt: Kartenblatt): Boolean {
    val name = Dateien.dateiname(karte.einladung?.let { "Einladung ${it.titel}".take(60) } ?: "${karte.anlass.titel} ${karte.name}".trim())
    return Druckausgabe.drucken(context, name, Papier.A4, blatt.quer, 1) { aus, _, breite, hoehe ->
        kartePdf(karte, TextMeasurer(schriften, Density(1f), LayoutDirection.Ltr, cacheSize = 24), blatt, aus, breite, hoehe)
    }
}

/** Ein Blatt mit der Karte als PDF, Maße in Punkt. Die Karte liegt als scharfes Bild darin und sieht genau aus wie verschickt. */
fun kartePdf(
    karte: Karte, messer: TextMeasurer, blatt: Kartenblatt, aus: OutputStream,
    breite: Int = if (blatt.quer) Papier.A4.hoehe else Papier.A4.breite, hoehe: Int = if (blatt.quer) Papier.A4.breite else Papier.A4.hoehe,
) {
    val bild = grusskarteBild(karte, messer, mal = 2)
    val dokument = PdfDocument()
    try {
        val seite = dokument.startPage(PdfDocument.PageInfo.Builder(breite, hoehe, 1).create())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(seite.canvas), Size(breite.toFloat(), hoehe.toFloat())) { kartenblatt(bild, blatt) }
        dokument.finishPage(seite)
        dokument.writeTo(aus)
    } finally {
        dokument.close()
    }
}

/** Wo die Karten auf dem Blatt liegen. Am Rand bleibt frei, was viele Drucker nicht erreichen. */
internal fun kartenPlaetze(blatt: Kartenblatt, groesse: Size): List<Rect> {
    val rand = 20f
    fun mitten(feld: Rect, luft: Float): Rect {
        val s = min((feld.width - 2 * luft) / Grusskarte.BREITE, (feld.height - 2 * luft) / Grusskarte.HOEHE)
        val g = Size(Grusskarte.BREITE * s, Grusskarte.HOEHE * s)
        return Rect(Offset(feld.center.x - g.width / 2, feld.center.y - g.height / 2), g)
    }
    val b = groesse.width
    val h = groesse.height
    return when (blatt) {
        // Rechte Hälfte: nach dem Falten vorn, links ist die Rückseite
        Kartenblatt.FALTEN -> listOf(mitten(Rect(b / 2, 0f, b, h), rand))
        Kartenblatt.GROSS -> listOf(mitten(Rect(0f, 0f, b, h), rand))
        Kartenblatt.VIER -> List(4) { i ->
            val x = (i % 2) * b / 2
            val y = (i / 2) * h / 2
            mitten(Rect(x, y, x + b / 2, y + h / 2), rand)
        }
    }
}

internal fun DrawScope.kartenblatt(bild: ImageBitmap, blatt: Kartenblatt) {
    drawRect(Color.White)
    val hilfslinie = Color(0xFF9AA3A0)
    val b = size.width
    val h = size.height
    when (blatt) {
        // Nur kurze Striche am Rand zeigen den Falz
        Kartenblatt.FALTEN -> listOf(14f to 26f, h - 26f to h - 14f).forEach { (von, bis) -> drawLine(hilfslinie, Offset(b / 2, von), Offset(b / 2, bis), 0.7f) }
        Kartenblatt.VIER -> PathEffect.dashPathEffect(floatArrayOf(5f, 5f)).let { strich ->
            drawLine(hilfslinie, Offset(b / 2, 14f), Offset(b / 2, h - 14f), 0.6f, pathEffect = strich)
            drawLine(hilfslinie, Offset(14f, h / 2), Offset(b - 14f, h / 2), 0.6f, pathEffect = strich)
        }
        Kartenblatt.GROSS -> Unit
    }
    kartenPlaetze(blatt, size).forEach { r ->
        drawImage(
            bild, dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()), dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
            filterQuality = FilterQuality.High,
        )
    }
}
